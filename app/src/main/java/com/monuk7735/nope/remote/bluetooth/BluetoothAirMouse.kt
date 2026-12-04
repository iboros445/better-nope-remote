package com.monuk7735.nope.remote.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor

/**
 * Makes the phone a Bluetooth mouse for the TV (Bluetooth HID device profile, Android 9+), so the
 * TV draws its own pointer, exactly like an air-mouse remote's USB dongle. The Android TV remote
 * protocol has no pointer, which is why this goes over Bluetooth instead of Wi-Fi.
 *
 * One-time setup: while the mouse is registered, the TV pairs with the phone as an accessory
 * (TV Settings → Remotes & Accessories → Pair accessory). After that the phone reconnects to that
 * TV by itself. The Bluetooth address that worked is remembered per Wi-Fi TV host.
 *
 * Everything here runs on the main thread except report sending, which goes to its own thread.
 */
@SuppressLint("MissingPermission") // Callers check hasPermission() first.
object BluetoothAirMouse {
    private const val TAG = "BluetoothAirMouse"
    private const val PREFS = "bt_air_mouse"
    private const val REPORT_ID = 1
    private const val MAX_RECONNECTS = 2

    sealed interface State {
        /** Not running. */
        data object Idle : State

        /** This phone can't act as a Bluetooth mouse (no HID device profile). */
        data object Unsupported : State
        data object BluetoothOff : State
        data object NeedsPermission : State
        data object Starting : State

        /** Ready and waiting; no TV paired with the phone as a mouse yet. */
        data object NeedsPairing : State
        data class Connecting(val deviceName: String) : State
        data class Connected(val deviceName: String) : State
        data class Failed(val message: String) : State
    }

    /** A Bluetooth device the phone is paired with. */
    data class PairedDevice(val name: String, val address: String)

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { mainHandler.post(it) }
    private val sendHandler by lazy {
        Handler(HandlerThread("air-mouse-reports").apply { start() }.looper)
    }

    private var appContext: Context? = null
    private var adapter: BluetoothAdapter? = null
    private var hid: BluetoothHidDevice? = null
    private var proxyRequested = false
    private var registered = false
    private var wanted = false
    private var host: String? = null
    private var tvName: String? = null
    private var target: BluetoothDevice? = null
    private var reconnects = 0

    @Volatile private var connected: BluetoothDevice? = null

    @Volatile private var buttons = 0

    /** Standard 3-button relative mouse with a wheel, report ID 1: [buttons, x, y, wheel]. */
    private val DESCRIPTOR = byteArrayOf(
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x02, // Usage (Mouse)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x85.toByte(), REPORT_ID.toByte(), //   Report ID
        0x09, 0x01, //   Usage (Pointer)
        0xA1.toByte(), 0x00, //   Collection (Physical)
        0x05, 0x09, //     Usage Page (Button)
        0x19, 0x01, //     Usage Minimum (1)
        0x29, 0x03, //     Usage Maximum (3)
        0x15, 0x00, //     Logical Minimum (0)
        0x25, 0x01, //     Logical Maximum (1)
        0x95.toByte(), 0x03, //     Report Count (3)
        0x75, 0x01, //     Report Size (1)
        0x81.toByte(), 0x02, //     Input (Data, Var, Abs)
        0x95.toByte(), 0x01, //     Report Count (1)
        0x75, 0x05, //     Report Size (5)
        0x81.toByte(), 0x03, //     Input (Const) padding
        0x05, 0x01, //     Usage Page (Generic Desktop)
        0x09, 0x30, //     Usage (X)
        0x09, 0x31, //     Usage (Y)
        0x09, 0x38, //     Usage (Wheel)
        0x15, 0x81.toByte(), //     Logical Minimum (-127)
        0x25, 0x7F, //     Logical Maximum (127)
        0x75, 0x08, //     Report Size (8)
        0x95.toByte(), 0x03, //     Report Count (3)
        0x81.toByte(), 0x06, //     Input (Data, Var, Rel)
        0xC0.toByte(), //   End Collection
        0xC0.toByte(), // End Collection
    )

    /** Permissions to ask for before [start] (Android 12+ has runtime Bluetooth permissions). */
    val permissions: Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        } else {
            emptyArray()
        }

    /** True if this phone could be a Bluetooth mouse (Android 9+ with Bluetooth). */
    fun isPlatformSupported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)

    fun hasPermission(context: Context): Boolean = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    val isConnected: Boolean get() = connected != null

    /**
     * Registers the phone as a mouse and connects to the TV at Wi-Fi [tvHost] (by remembered
     * address, by matching [tvDisplayName], or whichever host last used the phone as a mouse).
     * Safe to call again, e.g. to retry after a failure.
     */
    fun start(context: Context, tvHost: String, tvDisplayName: String) {
        val ctx = context.applicationContext
        appContext = ctx
        if (host != tvHost) {
            // Different TV: drop the old link.
            connected?.let { dev -> hid?.disconnect(dev) }
            connected = null
            target = null
        }
        host = tvHost
        tvName = tvDisplayName
        wanted = true
        reconnects = 0

        if (!isPlatformSupported(ctx)) return setState(State.Unsupported)
        if (!hasPermission(ctx)) return setState(State.NeedsPermission)
        val a = ctx.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return setState(State.Unsupported)
        adapter = a
        if (!a.isEnabled) return setState(State.BluetoothOff)

        val proxy = hid
        when {
            proxy != null && registered -> connectPreferred(null)
            proxy != null -> register(proxy)
            !proxyRequested -> {
                setState(State.Starting)
                proxyRequested = a.getProfileProxy(ctx, profileListener, BluetoothProfile.HID_DEVICE)
                if (!proxyRequested) setState(State.Unsupported)
            }
            else -> setState(State.Starting)
        }
    }

    /** Disconnects and unregisters; the TV's pointer stops responding. */
    fun stop() {
        wanted = false
        buttons = 0
        val proxy = hid
        if (proxy != null) {
            try {
                if (registered) proxy.unregisterApp()
            } catch (e: Exception) {
                Log.w(TAG, "unregisterApp failed", e)
            }
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
        }
        hid = null
        proxyRequested = false
        registered = false
        connected = null
        target = null
        setState(State.Idle)
    }

    /** Devices the phone is paired with, TV-looking ones first. */
    fun pairedDevices(context: Context): List<PairedDevice> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasPermission(context)) return emptyList()
        val a = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return try {
            a.bondedDevices.orEmpty()
                .sortedByDescending { looksLikeTv(it) }
                .map { PairedDevice(it.name ?: it.address, it.address) }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /** Use (and remember) a specific paired device for the current TV. */
    fun connectTo(context: Context, address: String) {
        val tvHost = host ?: return
        prefs(context).edit().putString(tvHost, address).apply()
        val dev = adapter?.bondedDevices?.firstOrNull { it.address == address } ?: return
        connected?.let { if (it.address != address) hid?.disconnect(it) }
        reconnects = 0
        connect(dev)
    }

    /** Moves the pointer by (dx, dy) counts; large moves are split into several reports. */
    fun move(dx: Int, dy: Int) {
        var x = dx
        var y = dy
        var guard = 0
        while ((x != 0 || y != 0) && guard++ < 16) {
            val sx = x.coerceIn(-127, 127)
            val sy = y.coerceIn(-127, 127)
            send(sx, sy, 0)
            x -= sx
            y -= sy
        }
    }

    /** Scrolls the wheel; positive scrolls up. */
    fun scroll(steps: Int) {
        if (steps != 0) send(0, 0, steps.coerceIn(-127, 127))
    }

    /** Presses or releases the left button (hold + move = drag). */
    fun setLeftButton(pressed: Boolean) {
        buttons = if (pressed) buttons or 1 else buttons and 1.inv()
        send(0, 0, 0)
    }

    fun click() {
        setLeftButton(true)
        setLeftButton(false)
    }

    /** Wakes the TV's pointer up without really moving it. */
    fun nudge() {
        send(1, 0, 0)
        send(-1, 0, 0)
    }

    private fun send(dx: Int, dy: Int, wheel: Int) {
        val dev = connected ?: return
        val report = byteArrayOf(buttons.toByte(), dx.toByte(), dy.toByte(), wheel.toByte())
        sendHandler.post {
            try {
                hid?.sendReport(dev, REPORT_ID, report)
            } catch (e: Exception) {
                Log.w(TAG, "sendReport failed", e)
            }
        }
    }

    private fun setState(s: State) {
        _state.value = s
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            val p = proxy as BluetoothHidDevice
            if (!wanted) {
                adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, p)
                proxyRequested = false
                return
            }
            hid = p
            register(p)
        }

        override fun onServiceDisconnected(profile: Int) {
            hid = null
            proxyRequested = false
            registered = false
            connected = null
            if (wanted) setState(State.Failed("Bluetooth stopped. Tap Try again."))
        }
    }

    private fun register(proxy: BluetoothHidDevice) {
        setState(State.Starting)
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Better Nope Remote",
            "Air mouse",
            "Better Nope Remote",
            BluetoothHidDevice.SUBCLASS1_MOUSE,
            DESCRIPTOR,
        )
        val ok = try {
            proxy.registerApp(sdp, null, null, mainExecutor, hidCallback)
        } catch (e: Exception) {
            Log.w(TAG, "registerApp failed", e)
            false
        }
        if (!ok) {
            setState(
                State.Failed(
                    "The phone wouldn't become a Bluetooth mouse. Another app may be using it as a " +
                        "Bluetooth keyboard or mouse; close that app and try again.",
                ),
            )
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, isRegistered: Boolean) {
            registered = isRegistered
            if (!wanted) return
            if (isRegistered) {
                connectPreferred(pluggedDevice)
            } else {
                connected = null
                setState(State.Failed("Bluetooth mouse was switched off. Tap Try again."))
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            if (!wanted) return
            val name = device.name ?: device.address
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connected = device
                    target = device
                    reconnects = 0
                    host?.let { h -> appContext?.let { prefs(it).edit().putString(h, device.address).apply() } }
                    setState(State.Connected(name))
                }
                BluetoothProfile.STATE_CONNECTING -> setState(State.Connecting(name))
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val wasConnected = connected?.address == device.address
                    if (wasConnected) connected = null
                    if (target?.address != device.address) return
                    if (reconnects < MAX_RECONNECTS) {
                        reconnects++
                        connect(device)
                    } else {
                        setState(
                            State.Failed(
                                if (wasConnected) {
                                    "Lost the Bluetooth link to $name."
                                } else {
                                    "$name didn't accept the phone as a mouse. On the TV, forget this " +
                                        "phone under Remotes & Accessories (if it's listed), then pair it again."
                                },
                            ),
                        )
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            hid?.replyReport(device, type, REPORT_ID.toByte(), byteArrayOf(buttons.toByte(), 0, 0, 0))
        }

        override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray) {
            hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            if (connected?.address == device.address) connected = null
        }
    }

    private fun connectPreferred(plugged: BluetoothDevice?) {
        val proxy = hid ?: return
        connected?.let { dev ->
            if (proxy.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED) {
                setState(State.Connected(dev.name ?: dev.address))
                return
            }
        }
        val bonded = adapter?.bondedDevices.orEmpty()
        val saved = host?.let { h -> appContext?.let { prefs(it).getString(h, null) } }
            ?.let { addr -> bonded.firstOrNull { it.address == addr } }
        val byName = tvName?.let { n -> bonded.firstOrNull { namesMatch(it.name, n) } }
        val dev = saved ?: byName ?: plugged?.takeIf { p -> bonded.any { it.address == p.address } }
        if (dev == null) {
            setState(State.NeedsPairing)
        } else {
            connect(dev)
        }
    }

    private fun connect(dev: BluetoothDevice) {
        val proxy = hid ?: return
        target = dev
        val name = dev.name ?: dev.address
        if (proxy.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED) {
            connected = dev
            setState(State.Connected(name))
            return
        }
        setState(State.Connecting(name))
        if (!proxy.connect(dev)) {
            setState(State.Failed("Couldn't start a Bluetooth connection to $name."))
        }
    }

    private fun looksLikeTv(dev: BluetoothDevice): Boolean {
        if (tvName?.let { namesMatch(dev.name, it) } == true) return true
        val major = try {
            dev.bluetoothClass?.majorDeviceClass
        } catch (e: Exception) {
            null
        }
        return major == android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO ||
            major == android.bluetooth.BluetoothClass.Device.Major.COMPUTER
    }

    /** Loose name match: "Living Room TV" ≈ "living-room tv". */
    internal fun namesMatch(btName: String?, tvName: String): Boolean {
        fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val a = norm(btName ?: return false)
        val b = norm(tvName)
        if (a.isEmpty() || b.isEmpty()) return false
        return a == b || (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a)))
    }
}
