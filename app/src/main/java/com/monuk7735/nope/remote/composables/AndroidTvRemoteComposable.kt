package com.monuk7735.nope.remote.composables

import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.outlined.KeyboardAlt
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Gamepad
import androidx.compose.material.icons.outlined.Mouse
import android.bluetooth.BluetoothAdapter
import com.monuk7735.nope.remote.bluetooth.BluetoothAirMouse
import androidx.compose.material.icons.outlined.Link
import com.monuk7735.nope.remote.ui.theme.LiveGreen
import com.monuk7735.nope.remote.service.TvRemoteTileService
import android.provider.Settings
import android.content.Intent
import android.content.ComponentName
import android.app.StatusBarManager
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import com.monuk7735.nope.remote.service.TvLiveRemoteService
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PushPin
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.monuk7735.nope.remote.session.TvAppCatalog
import com.monuk7735.nope.remote.session.TvAppsStore
import com.monuk7735.nope.remote.session.TvSessionManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.rememberUpdatedState
import com.monuk7735.nope.remote.composables.utils.HOLD_THRESHOLD_MS
import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.R
import com.monuk7735.nope.remote.androidtv.pairing.AndroidTvPairingManager
import com.monuk7735.nope.remote.androidtv.proto.remote.Remotemessage
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.database.RemoteDatabase
import com.monuk7735.nope.remote.models.database.SavedTvDeviceDBModel
import com.monuk7735.nope.remote.utils.VibrationHelper
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AUTO_RECONNECT_DELAY_MS = 3000L
private const val PREF_TILE_OFFERED = "pref_quick_settings_tile_offered"

/** Touchpad: rest the finger this long after a swipe to start repeating that direction. */
private const val TOUCHPAD_REPEAT_DELAY_MS = 350L
private const val TOUCHPAD_REPEAT_INTERVAL_MS = 120L

/** Swipe speed (px/ms) at which a step needs half the distance. */
private const val TOUCHPAD_SPEED_FOR_DOUBLE = 1.2f
private const val TOUCHPAD_MAX_STEPS_PER_EVENT = 4

enum class PairingStatus {
    IDLE,
    PAIRING,
    CANCELLED,
    FAILED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidTvRemoteScreen(
    host: String,
    deviceName: String,
    onBack: () -> Unit,
    onRegisterVolumeHandler: (((KeyEvent) -> Boolean)?) -> Unit = {},
    startLiveRemote: Boolean = false,
) {
    val context = LocalContext.current
    var session by remember { mutableStateOf<TvSessionManager.Session?>(null) }

    LaunchedEffect(host) {
        // Shared with the live status-bar remote, so both use the same connection.
        session = withContext(Dispatchers.IO) { TvSessionManager.get(context, host) }
    }

    val currentSession = session

    if (currentSession == null) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                RemoteTopBar(title = deviceName, onBack = onBack)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    StateMessage(
                        orb = { SignalOrb(icon = Icons.Outlined.Tv, tone = OrbTone.Searching) },
                        title = "Waking up the remote",
                        message = null,
                    )
                }
            }
        }
    } else {
        AndroidTvRemoteContent(
            host = host,
            deviceName = deviceName,
            onBack = onBack,
            session = currentSession,
            onRegisterVolumeHandler = onRegisterVolumeHandler,
            startLiveRemote = startLiveRemote,
        )
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class,
)
@Composable
private fun AndroidTvRemoteContent(
    host: String,
    deviceName: String,
    onBack: () -> Unit,
    session: TvSessionManager.Session,
    onRegisterVolumeHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    startLiveRemote: Boolean = false,
) {
    val client = session.client
    val pairingManager = session.pairingManager
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { RemoteDatabase.getDatabase(context) }
    val tvDeviceState by db.wifiRemoteDao().getWifiRemoteByHostFlow(host).collectAsState(
        initial = null,
    )
    val baseTvDevice = tvDeviceState ?: remember(host, deviceName) {
        SavedTvDeviceDBModel(name = deviceName, host = host)
    }

    val prefs = remember {
        context.getSharedPreferences(
            context.getString(R.string.shared_pref_app_settings),
            Context.MODE_PRIVATE,
        )
    }

    var dpadMode by remember {
        mutableStateOf(prefs.getInt("pref_android_tv_dpad_mode", 0))
    }

    var isEditingLayout by remember { mutableStateOf(false) }
    var localTvDevice by remember { mutableStateOf<SavedTvDeviceDBModel?>(null) }
    var gridHCount by remember { mutableIntStateOf(baseTvDevice.gridHCount) }
    var gridVCount by remember { mutableIntStateOf(baseTvDevice.gridVCount) }
    var showGridSettings by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showValidationErrorDialog by remember { mutableStateOf(false) }
    var validationErrorMessage by remember { mutableStateOf("") }
    var layoutLimits by remember { mutableStateOf(Rect(Offset.Zero, 0f)) }
    var showTouchpad by remember(dpadMode) { mutableStateOf(dpadMode == 1) }
    // Cursor: like an air-mouse remote's cursor button. The phone becomes a Bluetooth mouse, so
    // the TV shows a real pointer; pointing the phone (gyroscope) or the touchpad moves it.
    val cursorSupported = remember(context) { BluetoothAirMouse.isPlatformSupported(context) }
    val hasAirSensors = remember(context) { hasAirRemoteSensors(context) }
    var airSensitivity by remember {
        mutableIntStateOf(prefs.getInt("pref_android_tv_air_sensitivity", 1))
    }
    var cursorOn by remember { mutableStateOf(false) }
    // Keep the Bluetooth link up while this screen is open once the cursor was used,
    // so turning it back on is instant.
    var cursorLink by remember { mutableStateOf(false) }
    var cursorAttempt by remember { mutableIntStateOf(0) }
    var showCursorSetup by remember { mutableStateOf(false) }
    val mouseState by BluetoothAirMouse.state.collectAsState()
    val cursorReady = cursorOn && mouseState is BluetoothAirMouse.State.Connected
    var headerCollapsed by remember {
        mutableStateOf(prefs.getBoolean("pref_android_tv_header_collapsed", false))
    }

    val hasChanges = isEditingLayout &&
        (
            localTvDevice != baseTvDevice ||
                gridHCount != baseTvDevice.gridHCount ||
                gridVCount != baseTvDevice.gridVCount
            )

    BackHandler(enabled = isEditingLayout) {
        if (hasChanges) {
            showDiscardDialog = true
        } else {
            isEditingLayout = false
            localTvDevice = null
        }
    }

    DisposableEffect(prefs) {
        val listener =
            SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
                if (key == "pref_android_tv_dpad_mode") {
                    dpadMode = sp.getInt("pref_android_tv_dpad_mode", 0)
                }
                if (key == "pref_android_tv_air_sensitivity") {
                    airSensitivity = sp.getInt("pref_android_tv_air_sensitivity", 1)
                }
            }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val vibrator = remember(context) {
        VibrationHelper.getVibrator(context)
    }

    fun vibrate() {
        VibrationHelper.vibrate(context, vibrator, 35)
    }

    fun sendKey(key: Remotemessage.RemoteKeyCode) {
        vibrate()
        // With the cursor on, OK clicks where the pointer is (like an air mouse).
        if (cursorReady && key == Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER) {
            BluetoothAirMouse.click()
            return
        }
        client.sendKey(key)
    }

    // Long-press: START_LONG when the hold begins, END_LONG when the finger lifts.
    fun sendKeyHold(key: Remotemessage.RemoteKeyCode, pressed: Boolean) {
        if (cursorReady && key == Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER) {
            // Holding OK holds the mouse button, so pointing while holding drags.
            if (pressed) vibrate()
            BluetoothAirMouse.setLeftButton(pressed)
            return
        }
        if (pressed) {
            vibrate()
            client.sendKey(key, Remotemessage.RemoteDirection.START_LONG)
        } else {
            client.sendKey(key, Remotemessage.RemoteDirection.END_LONG)
        }
    }

    val connectionState by client.connectionState.collectAsState()

    DisposableEffect(connectionState) {
        onRegisterVolumeHandler { event ->
            val volumeKeysEnabled = prefs.getBoolean("pref_android_tv_volume_keys", true)
            if (!volumeKeysEnabled ||
                connectionState !is AndroidTvClient.ConnectionState.Connected
            ) {
                return@onRegisterVolumeHandler false
            }

            if (event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_UP)
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_DOWN)
                    }
                }
            }
            true
        }
        onDispose {
            onRegisterVolumeHandler(null)
        }
    }

    var isPaired by remember { mutableStateOf(false) }
    var pairingStatus by remember { mutableStateOf(PairingStatus.IDLE) }
    var pairingErrorMessage by remember { mutableStateOf<String?>(null) }

    var showKeyboardDialog by remember { mutableStateOf(false) }

    // Live status-bar remote ("Live Update" on Android 16+).
    val liveHost by TvLiveRemoteService.activeHost.collectAsState()
    val isLiveRemote = liveHost == host
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            TvLiveRemoteService.start(context, host, deviceName)
        } else {
            Toast.makeText(context, "Allow notifications to show the remote in the status bar", Toast.LENGTH_LONG).show()
        }
    }
    fun toggleLiveRemote() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (isLiveRemote) {
            TvLiveRemoteService.stop(context)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            TvLiveRemoteService.start(context, host, deviceName)
        }
    }
    LaunchedEffect(startLiveRemote) {
        if (startLiveRemote && !isLiveRemote) toggleLiveRemote()
    }

    // Explain when the pinned remote can't be a Live Update, and offer the Quick Settings tile.
    val liveStatus by TvLiveRemoteService.liveStatus.collectAsState()
    var liveStatusHandled by remember { mutableStateOf<TvLiveRemoteService.LiveStatus?>(null) }
    var liveProblem by remember { mutableStateOf<TvLiveRemoteService.LiveStatus?>(null) }
    fun offerQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (prefs.getBoolean(PREF_TILE_OFFERED, false)) return
        prefs.edit().putBoolean(PREF_TILE_OFFERED, true).apply()
        context.getSystemService(StatusBarManager::class.java)?.requestAddTileService(
            ComponentName(context, TvRemoteTileService::class.java),
            "TV Remote",
            android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_stat_tv_remote),
            context.mainExecutor,
        ) { }
    }
    LaunchedEffect(liveStatus, isLiveRemote) {
        val status = liveStatus
        if (!isLiveRemote || status == null) {
            if (!isLiveRemote) liveStatusHandled = null
            return@LaunchedEffect
        }
        if (status == liveStatusHandled) return@LaunchedEffect
        liveStatusHandled = status
        when (status) {
            TvLiveRemoteService.LiveStatus.PROMOTED -> {
                Toast.makeText(
                    context,
                    "Pinned. The live remote shows in the status bar when you leave the app.",
                    Toast.LENGTH_LONG,
                ).show()
                offerQuickSettingsTile()
            }
            TvLiveRemoteService.LiveStatus.UNSUPPORTED -> {
                Toast.makeText(
                    context,
                    "Pinned as a notification (Live Updates need Android 16).",
                    Toast.LENGTH_LONG,
                ).show()
                offerQuickSettingsTile()
            }
            else -> liveProblem = status
        }
    }
    liveProblem?.let { problem ->
        val (message, settingsAction) = when (problem) {
            TvLiveRemoteService.LiveStatus.NOT_ALLOWED ->
                "Live Updates are turned off for Better Nope Remote, so the remote shows as a normal " +
                    "notification. Turn on live notifications for the app to get the status-bar chip." to
                    (if (Build.VERSION.SDK_INT >= 36) Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS else null)
            TvLiveRemoteService.LiveStatus.NOTIFICATIONS_OFF ->
                "Notifications are blocked for Better Nope Remote (or its \"Live TV remote\" channel), so " +
                    "the pinned remote isn't visible." to Settings.ACTION_APP_NOTIFICATION_SETTINGS
            else ->
                "This phone says the remote's notification doesn't qualify as a Live Update, so it shows " +
                    "as a normal notification in the shade. Please report this with your phone model." to null
        }
        AlertDialog(
            onDismissRequest = { liveProblem = null },
            title = { Text("No Live Update") },
            text = { Text(message) },
            confirmButton = {
                if (settingsAction != null) {
                    TextButton(onClick = {
                        liveProblem = null
                        context.startActivity(
                            Intent(settingsAction)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }) { Text("Open settings") }
                } else {
                    TextButton(onClick = { liveProblem = null }) { Text("OK") }
                }
            },
            dismissButton = if (settingsAction != null) {
                { TextButton(onClick = { liveProblem = null }) { Text("Not now") } }
            } else {
                null
            },
        )
    }

    // App launcher: favourites, or apps learned from what the TV reports in the foreground.
    val appsStore = remember(context) { TvAppsStore(context) }
    var launcherApps by remember(host) { mutableStateOf(appsStore.launcherApps(host)) }
    var seenApps by remember(host) {
        mutableStateOf(appsStore.seen(host).map { TvAppCatalog.resolve(it) })
    }
    val tvCurrentApp by client.currentApp.collectAsState()
    LaunchedEffect(tvCurrentApp) {
        val pkg = tvCurrentApp ?: return@LaunchedEffect
        appsStore.recordSeen(host, pkg)
        seenApps = appsStore.seen(host).map { TvAppCatalog.resolve(it) }
        if (appsStore.favourites(host) == null) launcherApps = appsStore.launcherApps(host)
    }
    // Text field the TV last asked us to type into (prefills the keyboard sheet).
    val imeRequest by client.imeRequest.collectAsState()
    var keyboardField by remember { mutableStateOf<AndroidTvClient.ImeField?>(null) }
    var lastAutoOpenedRequest by remember { mutableStateOf(0) }

    // Pairing dialog state
    var showPairingDialog by remember { mutableStateOf(false) }
    var showPairedCelebration by remember { mutableStateOf(false) }
    var isPairingLoading by remember { mutableStateOf(false) }
    var pairingPin by remember { mutableStateOf("") }
    var pairingError by remember { mutableStateOf<String?>(null) }
    var activePairingSession by remember {
        mutableStateOf<AndroidTvPairingManager.ActivePairingSession?>(null)
    }

    DisposableEffect(session) {
        TvSessionManager.acquire(session, TvSessionManager.HOLDER_SCREEN)
        onDispose {
            // Stays connected if the live status-bar remote also holds this TV.
            TvSessionManager.release(session, TvSessionManager.HOLDER_SCREEN)
            activePairingSession?.close()
        }
    }

    // Auto-reconnect: the TV drops the socket shortly after the app goes to the
    // background, so disconnect cleanly when the screen is hidden and reconnect as
    // soon as it is visible again, instead of leaving the user on "Reconnect".
    val lifecycleOwner = LocalLifecycleOwner.current
    var isInForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner, host) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isInForeground = true
                    if (pairingStatus == PairingStatus.IDLE) {
                        TvSessionManager.acquire(session, TvSessionManager.HOLDER_SCREEN)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    isInForeground = false
                    if (pairingStatus != PairingStatus.PAIRING) {
                        TvSessionManager.release(session, TvSessionManager.HOLDER_SCREEN)
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Cursor (Bluetooth air mouse) lifecycle: up while this screen is visible and the cursor
    // has been used; down when the screen goes away or the app is in the background.
    val bluetoothPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        if (result.values.all { it }) {
            cursorOn = true
            cursorLink = true
            cursorAttempt++
        } else {
            Toast.makeText(context, "Allow Nearby devices to use the TV cursor", Toast.LENGTH_LONG).show()
        }
    }
    val enableBluetooth = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { cursorAttempt++ }
    val makeDiscoverable = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { }
    fun toggleCursor() {
        vibrate()
        if (cursorOn) {
            cursorOn = false
            return
        }
        if (!BluetoothAirMouse.hasPermission(context)) {
            bluetoothPermission.launch(BluetoothAirMouse.permissions)
            return
        }
        cursorOn = true
        cursorLink = true
        cursorAttempt++
    }
    LaunchedEffect(cursorLink, isInForeground, cursorAttempt) {
        if (cursorLink && isInForeground) {
            BluetoothAirMouse.start(context, host, deviceName)
        } else if (!isInForeground) {
            BluetoothAirMouse.stop()
        }
    }
    DisposableEffect(Unit) {
        onDispose { BluetoothAirMouse.stop() }
    }
    // Ask for setup when the cursor is on but can't connect by itself.
    LaunchedEffect(mouseState, cursorOn) {
        if (!cursorOn) return@LaunchedEffect
        when (mouseState) {
            is BluetoothAirMouse.State.Connected -> {
                showCursorSetup = false
                BluetoothAirMouse.nudge() // Shows the TV's pointer straight away.
            }
            BluetoothAirMouse.State.NeedsPairing,
            BluetoothAirMouse.State.BluetoothOff,
            BluetoothAirMouse.State.NeedsPermission,
            BluetoothAirMouse.State.Unsupported,
            is BluetoothAirMouse.State.Failed,
            -> showCursorSetup = true
            else -> {}
        }
    }
    // Point the phone: the gyroscope moves the TV's pointer while the cursor is on.
    AirMouseSensorEffect(
        enabled = cursorReady && isInForeground && hasAirSensors,
        sensitivity = airSensitivity,
        onMove = { dx, dy -> BluetoothAirMouse.move(dx, dy) },
    )
    if (showCursorSetup && cursorOn) {
        CursorSetupDialog(
            state = mouseState,
            tvName = deviceName,
            pairedDevices = remember(mouseState) { BluetoothAirMouse.pairedDevices(context) },
            onMakeVisible = {
                makeDiscoverable.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                        .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 180),
                )
            },
            onTurnOnBluetooth = {
                showCursorSetup = false
                enableBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            },
            onAllow = {
                showCursorSetup = false
                bluetoothPermission.launch(BluetoothAirMouse.permissions)
            },
            onRetry = {
                showCursorSetup = false
                cursorAttempt++
            },
            onChoose = { dev ->
                showCursorSetup = false
                BluetoothAirMouse.connectTo(context, dev.address)
            },
            onDismiss = { showCursorSetup = false },
        )
    }

    // While the remote is on screen, keep retrying a dropped connection every few
    // seconds (e.g. Wi-Fi blip, TV rebooting) rather than giving up after 3 tries.
    LaunchedEffect(connectionState, isInForeground, pairingStatus) {
        if (isInForeground &&
            pairingStatus == PairingStatus.IDLE &&
            (
                connectionState is AndroidTvClient.ConnectionState.Error ||
                    connectionState is AndroidTvClient.ConnectionState.Disconnected
                )
        ) {
            delay(AUTO_RECONNECT_DELAY_MS)
            client.connect(host)
        }
    }

    // Auto keyboard: when the TV focuses a text field, open the phone keyboard for it.
    LaunchedEffect(imeRequest, isInForeground) {
        val request = imeRequest ?: return@LaunchedEffect
        if (isInForeground &&
            request.requestId != lastAutoOpenedRequest &&
            prefs.getBoolean("pref_android_tv_auto_keyboard", true)
        ) {
            lastAutoOpenedRequest = request.requestId
            keyboardField = request
            showKeyboardDialog = true
        }
    }

    fun startPairing() {
        client.disconnect()
        pairingStatus = PairingStatus.PAIRING
        isPairingLoading = true
        pairingError = null
        showPairingDialog = true
        pairingPin = ""
        scope.launch {
            try {
                val session = pairingManager.startPairing(host)
                activePairingSession = session
                isPairingLoading = false
            } catch (e: Exception) {
                isPairingLoading = false
                pairingStatus = PairingStatus.FAILED
                val (_, desc) = AndroidTvClient.formatConnectionError(e, host)
                pairingErrorMessage = desc
                showPairingDialog = false
            }
        }
    }

    fun submitPin(pin: String) {
        val session = activePairingSession ?: return
        isPairingLoading = true
        pairingError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    session.submitPin(pin)
                    true
                } catch (e: Exception) {
                    pairingError = e.message ?: "Incorrect pairing code"
                    false
                }
            }
            isPairingLoading = false
            if (result) {
                session.close()
                activePairingSession = null
                showPairingDialog = false
                pairingStatus = PairingStatus.IDLE
                isPaired = true
                vibrate()
                showPairedCelebration = true
                client.connect(host)
            } else {
                pairingStatus = PairingStatus.FAILED
                pairingErrorMessage = pairingError ?: "Pairing failed"
            }
        }
    }

    LaunchedEffect(connectionState) {
        when (connectionState) {
            is AndroidTvClient.ConnectionState.Connected -> {
                isPaired = true
                pairingStatus = PairingStatus.IDLE
                showPairingDialog = false
            }
            is AndroidTvClient.ConnectionState.NeedsPairing -> {
                isPaired = false
                if (pairingStatus != PairingStatus.CANCELLED &&
                    pairingStatus != PairingStatus.FAILED
                ) {
                    startPairing()
                }
            }
            else -> {}
        }
    }

    if (showGridSettings) {
        AndroidTvGridSettingsDialog(
            hCount = gridHCount,
            vCount = gridVCount,
            onHCountChange = { gridHCount = it },
            onVCountChange = { gridVCount = it },
            onDismissRequest = { showGridSettings = false },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard Changes?") },
            text = { Text("Are you sure? You'll lose all your unsaved layout changes.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        isEditingLayout = false
                        localTvDevice = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing")
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    if (showValidationErrorDialog) {
        AlertDialog(
            onDismissRequest = { showValidationErrorDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("Cannot Save Layout") },
            text = { Text(validationErrorMessage) },
            confirmButton = {
                TextButton(onClick = { showValidationErrorDialog = false }) {
                    Text("OK")
                }
            },
            shape = RoundedCornerShape(28.dp),
        )
    }

    fun saveLayout() {
        val currentDevice = localTvDevice ?: baseTvDevice
        val onScreen = currentDevice.getEffectiveOnScreenButtons()

        val outOfBoundsButtons = onScreen.filter {
            it.gridCol == null ||
                it.gridCol !in 0 until gridHCount ||
                it.gridRow == null ||
                it.gridRow !in 0 until gridVCount
        }

        val collidingSlots = onScreen.filter {
            it.gridCol != null &&
                it.gridRow != null &&
                it.gridCol in 0 until gridHCount &&
                it.gridRow in 0 until gridVCount
        }.groupBy { it.gridCol to it.gridRow }
            .filter { it.value.size > 1 }

        val reservedCornerButtons = onScreen.filter {
            it.gridCol != null &&
                it.gridRow != null &&
                (
                    (it.gridCol == 0 && it.gridRow == gridVCount - 1) ||
                        (
                            it.gridCol == gridHCount - 1 &&
                                it.gridRow == gridVCount - 1
                            )
                    )
        }

        if (outOfBoundsButtons.isNotEmpty() ||
            collidingSlots.isNotEmpty() ||
            reservedCornerButtons.isNotEmpty()
        ) {
            val message = buildString {
                if (outOfBoundsButtons.isNotEmpty()) {
                    val names = outOfBoundsButtons.take(3)
                        .joinToString { it.name }
                    val extra = if (outOfBoundsButtons.size > 3) {
                        " and ${outOfBoundsButtons.size - 3} more"
                    } else {
                        ""
                    }
                    val btnCount = outOfBoundsButtons.size
                    append(
                        "$btnCount button(s) ($names$extra) " +
                            "are outside the current " +
                            "${gridHCount}x$gridVCount grid. ",
                    )
                }
                if (collidingSlots.isNotEmpty()) {
                    append(
                        "Some buttons are overlapping " +
                            "in the same grid cell. ",
                    )
                }
                if (reservedCornerButtons.isNotEmpty()) {
                    append(
                        "Bottom-left and bottom-right corners are reserved for Number and More Buttons. ",
                    )
                }
                append(
                    "Please place all buttons into " +
                        "valid, empty grid cells or remove " +
                        "them before saving.",
                )
            }
            validationErrorMessage = message
            showValidationErrorDialog = true
        } else {
            val deviceToSave = currentDevice.copy(
                onScreenButtons =
                currentDevice.getEffectiveOnScreenButtons(),
                offScreenButtons =
                currentDevice.getEffectiveOffScreenButtons(),
                gridHCount = gridHCount,
                gridVCount = gridVCount,
            )
            scope.launch(Dispatchers.IO) {
                db.wifiRemoteDao().insertOrUpdate(deviceToSave)
            }
            isEditingLayout = false
            localTvDevice = null
            vibrate()
            Toast.makeText(context, "Layout saved", Toast.LENGTH_SHORT).show()
        }
    }

    fun startEditingLayout() {
        localTvDevice = baseTvDevice.copy(
            onScreenButtons = baseTvDevice.getEffectiveOnScreenButtons(),
            offScreenButtons = baseTvDevice.getEffectiveOffScreenButtons(),
        )
        gridHCount = baseTvDevice.gridHCount
        gridVCount = baseTvDevice.gridVCount
        isEditingLayout = true
    }

    val voiceSupported by client.voiceSupported.collectAsState()
    val canTalk = isPaired && voiceSupported &&
        connectionState is AndroidTvClient.ConnectionState.Connected
    val micKey: (@Composable () -> Unit)? = if (canTalk) {
        {
            VoiceMicButton(
                client = client,
                bigEndian = prefs.getBoolean("pref_android_tv_voice_big_endian", true),
                onFeedback = { vibrate() },
                size = 60.dp,
            )
        }
    } else {
        null
    }
    // The mic sits with Back/Home on the built-in layouts; custom grids keep it in the top bar.
    val micInControls = baseTvDevice.onScreenButtons == null || showTouchpad

    // The remote quietly takes on the colour of what's playing.
    val tvIsOn by client.isOn.collectAsState()
    val ambientTint = nowPlayingTint(tvCurrentApp, tvIsOn)

    AuroraBackground(modifier = Modifier.fillMaxSize(), tint = if (isPaired) ambientTint else null) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            RemoteTopBar(
                title = if (isEditingLayout) "Edit layout" else deviceName,
                onBack = {
                    if (isEditingLayout) {
                        if (hasChanges) {
                            showDiscardDialog = true
                        } else {
                            isEditingLayout = false
                            localTvDevice = null
                        }
                    } else {
                        onBack()
                    }
                },
                status = {
                    if (isEditingLayout) {
                        Text(
                            text = "Drag keys into place",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (isPaired) {
                        ConnectionStatusLine(
                            state = connectionState,
                            onReconnect = { client.connect(host) },
                        )
                    }
                },
                actions = {
                    if (isEditingLayout) {
                        PebbleIconButton(
                            icon = Icons.Outlined.GridOn,
                            contentDescription = "Grid Settings",
                            onClick = { showGridSettings = true },
                        )
                        PebbleIconButton(
                            icon = Icons.Outlined.Check,
                            contentDescription = "Save",
                            style = PebbleStyle.Accent,
                            onClick = { saveLayout() },
                        )
                    } else {
                        if (micKey != null && !micInControls) {
                            VoiceMicButton(
                                client = client,
                                bigEndian = prefs.getBoolean("pref_android_tv_voice_big_endian", true),
                                onFeedback = { vibrate() },
                                size = 44.dp,
                            )
                        }
                        if (cursorSupported && isPaired) {
                            PebbleIconButton(
                                icon = Icons.Outlined.Mouse,
                                contentDescription = if (cursorOn) "Turn cursor off" else "Cursor",
                                style = if (cursorOn) PebbleStyle.Accent else PebbleStyle.Ghost,
                                onClick = { toggleCursor() },
                            )
                        }
                        if (isPaired) {
                            PebbleIconButton(
                                icon = if (showTouchpad) Icons.Outlined.Gamepad else Icons.Outlined.TouchApp,
                                contentDescription = if (showTouchpad) "Show D-pad" else "Show touchpad",
                                onClick = {
                                    vibrate()
                                    showTouchpad = !showTouchpad
                                },
                            )
                        }
                        if (isPaired) {
                            var menuOpen by remember { mutableStateOf(false) }
                            Box {
                                PebbleIconButton(
                                    icon = Icons.Outlined.MoreHoriz,
                                    contentDescription = "More options",
                                    onClick = { menuOpen = true },
                                )
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    shape = RoundedCornerShape(20.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (isLiveRemote) "Unpin from status bar" else "Pin to status bar")
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    if (isLiveRemote) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                    contentDescription = null,
                                                    tint = if (isLiveRemote) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                vibrate()
                                                toggleLiveRemote()
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Edit layout") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.Edit,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            startEditingLayout()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Keyboard") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.KeyboardAlt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            showKeyboardDialog = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
    ) { paddingValues ->
        if (isPaired) {
            val isLandscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val remoteHeader: @Composable () -> Unit = {
                NowPlayingBar(
                    client = client,
                    connectionLabel = null,
                    onFeedback = { vibrate() },
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
                        .animateContentSize(),
                    onPower = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_POWER) },
                    // Folding only matters in portrait, where the header steals D-pad space.
                    collapsed = headerCollapsed && !isLandscape,
                    onToggleCollapsed = if (isLandscape) {
                        null
                    } else {
                        {
                            vibrate()
                            headerCollapsed = !headerCollapsed
                            prefs.edit().putBoolean("pref_android_tv_header_collapsed", headerCollapsed).apply()
                        }
                    },
                )
                AnimatedVisibility(visible = cursorOn) {
                    CursorStatusStrip(
                        state = mouseState,
                        hasGyro = hasAirSensors,
                        onFix = { showCursorSetup = true },
                        onTurnOff = { toggleCursor() },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                    )
                }
                AnimatedVisibility(visible = !(headerCollapsed && !isLandscape)) {
                    AppLauncherRow(
                        apps = launcherApps,
                        seenApps = seenApps,
                        onLaunch = { app ->
                            vibrate()
                            client.launchApp(app.link)
                        },
                        onSave = { apps ->
                            appsStore.setFavourites(host, apps)
                            launcherApps = apps
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
            val remoteControls: @Composable BoxScope.() -> Unit = {
                if (isEditingLayout) {
                    localTvDevice?.let { dev ->
                        AndroidTvEditableRemote(
                            tvDevice = dev,
                            onUpdate = { updated -> localTvDevice = updated },
                            layoutLimits = layoutLimits,
                            hCount = gridHCount,
                            vCount = gridVCount,
                        )
                    }
                } else if (showTouchpad) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    ) {
                        // Gesture touchpad: takes the free space (Power lives in the now-playing card).
                        // With the cursor on it becomes a trackpad for the TV's pointer.
                        if (cursorReady) {
                            CursorTrackpad(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .heightIn(min = 160.dp, max = 400.dp),
                                onMove = { dx, dy -> BluetoothAirMouse.move(dx, dy) },
                                onClick = {
                                    vibrate()
                                    BluetoothAirMouse.click()
                                },
                                onButton = { pressed ->
                                    if (pressed) vibrate()
                                    BluetoothAirMouse.setLeftButton(pressed)
                                },
                                onScroll = { BluetoothAirMouse.scroll(it) },
                                onBack = { sendKey(Remotemessage.RemoteKeyCode.KEYCODE_BACK) },
                            )
                        } else {
                            AndroidTvTouchpad(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .heightIn(min = 160.dp, max = 400.dp),
                                onSendKey = { sendKey(it) },
                                onHoldCenter = { pressed ->
                                    sendKeyHold(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER, pressed)
                                },
                            )
                        }
                        AndroidTvRemoteKeys(
                            tvDevice = baseTvDevice,
                            onSendKey = { sendKey(it) },
                            onOpenKeyboard = { showKeyboardDialog = true },
                            onSendKeyHold = { key, pressed -> sendKeyHold(key, pressed) },
                            micKey = micKey,
                        )
                    }
                } else {
                    AndroidTvUniversalRemote(
                        tvDevice = baseTvDevice,
                        layoutLimits = layoutLimits,
                        onSendKey = { sendKey(it) },
                        onOpenKeyboard = { showKeyboardDialog = true },
                        onSendKeyHold = { key, pressed -> sendKeyHold(key, pressed) },
                        micKey = micKey,
                    )
                }
            }
            val controlsModifier = Modifier.onGloballyPositioned { coordinates ->
                layoutLimits = coordinates.boundsInWindow()
            }

            if (isLandscape && !isEditingLayout) {
                // Landscape: info + apps on the left, controls on the right.
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        remoteHeader()
                    }
                    Box(
                        modifier = controlsModifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        content = remoteControls,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                ) {
                    if (!isEditingLayout) remoteHeader()
                    Box(
                        modifier = controlsModifier
                            .fillMaxWidth()
                            .weight(1f),
                        content = remoteControls,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                when (pairingStatus) {
                    PairingStatus.PAIRING -> StateMessage(
                        orb = { SignalOrb(icon = Icons.Outlined.Tv, tone = OrbTone.Searching) },
                        title = "Pairing with $deviceName",
                        message = "Look at your TV: a 6-character code will appear on the screen.",
                    )
                    PairingStatus.CANCELLED -> StateMessage(
                        orb = { SignalOrb(icon = Icons.Outlined.Tv, tone = OrbTone.Idle) },
                        title = "Pair once, control forever",
                        message = "This TV needs a one-time pairing before your phone can control it.",
                    ) {
                        PrimaryPill(
                            text = "Pair TV",
                            icon = Icons.Outlined.Link,
                            onClick = { startPairing() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PrimaryPill(
                            text = "Go back",
                            style = PebbleStyle.Ghost,
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PairingStatus.FAILED -> {
                        val isNotFound = pairingErrorMessage
                            ?.contains("find or reach", ignoreCase = true) == true
                        StateMessage(
                            orb = { SignalOrb(icon = Icons.Outlined.ErrorOutline, tone = OrbTone.Error) },
                            title = if (isNotFound) "Can't find this TV" else "Pairing didn't work",
                            message = pairingErrorMessage
                                ?: "Could not pair with the TV. Please try again.",
                        ) {
                            PrimaryPill(
                                text = "Try again",
                                icon = Icons.Outlined.Refresh,
                                onClick = { startPairing() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            PrimaryPill(
                                text = "Go back",
                                style = PebbleStyle.Ghost,
                                onClick = onBack,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    PairingStatus.IDLE -> {
                        val state = connectionState
                        if (state is AndroidTvClient.ConnectionState.Error) {
                            StateMessage(
                                orb = { SignalOrb(icon = Icons.Outlined.ErrorOutline, tone = OrbTone.Error) },
                                title = state.title,
                                message = state.message,
                            ) {
                                PrimaryPill(
                                    text = "Retry",
                                    icon = Icons.Outlined.Refresh,
                                    onClick = { client.connect(host) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                PrimaryPill(
                                    text = "Go back",
                                    style = PebbleStyle.Ghost,
                                    onClick = onBack,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            StateMessage(
                                orb = { SignalOrb(icon = Icons.Outlined.Tv, tone = OrbTone.Searching) },
                                title = "Connecting to $deviceName",
                                message = "Make sure the TV is on and on the same network as this phone.",
                            )
                        }
                    }
                }
            }
        }
    }
    }

    // Keyboard sheet: opened by the Keyboard button, or automatically when the TV
    // focuses a text field. Typing is mirrored to the TV live.
    if (showKeyboardDialog) {
        val field = keyboardField ?: imeRequest
        TvKeyboardSheet(
            initialText = field?.text.orEmpty(),
            label = field?.label,
            onEdit = { deleteCount, insert -> client.editImeText(deleteCount, insert) },
            onSubmit = {
                vibrate()
                client.sendImeSubmit()
            },
            onDismiss = {
                showKeyboardDialog = false
                keyboardField = null
            },
        )
    }

    // Pairing Dialog
    if (showPairingDialog) {
        AlertDialog(
            onDismissRequest = {
                activePairingSession?.close()
                activePairingSession = null
                showPairingDialog = false
                pairingStatus = PairingStatus.CANCELLED
            },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Tv,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("Enter the code on your TV", textAlign = TextAlign.Center) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (isPairingLoading && activePairingSession == null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Asking the TV for a code…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = "Type the 6 characters shown on $deviceName.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        PairingCodeField(
                            value = pairingPin,
                            onValueChange = {
                                pairingPin = it
                                pairingError = null
                            },
                            isError = pairingError != null,
                            onDone = { if (pairingPin.length == 6 && !isPairingLoading) submitPin(pairingPin) },
                        )
                        if (pairingError != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = pairingError ?: "",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (activePairingSession != null) {
                    Button(
                        onClick = { submitPin(pairingPin) },
                        enabled = pairingPin.length == 6 && !isPairingLoading,
                        shape = CircleShape,
                    ) {
                        if (isPairingLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Pair")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        activePairingSession?.close()
                        activePairingSession = null
                        showPairingDialog = false
                        pairingStatus = PairingStatus.CANCELLED
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    // Peak moment: pairing worked. A short, bouncy confirmation instead of a toast.
    if (showPairedCelebration) {
        LaunchedEffect(Unit) {
            delay(1600)
            showPairedCelebration = false
        }
        PairedCelebration(deviceName = deviceName)
    }
}

@Composable
private fun PairedCelebration(deviceName: String) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (visible) 1f else 0.4f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow,
        ),
        label = "pairedScale",
    )
    androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(36.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 40.dp, vertical = 32.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(88.dp)
                    .scale(scale)
                    .shadow(24.dp, CircleShape, ambientColor = LiveGreen, spotColor = LiveGreen)
                    .clip(CircleShape)
                    .background(LiveGreen),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color(0xFF00281E),
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("Paired", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                "Your phone is now a remote for $deviceName.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AndroidTvButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier.size(56.dp),
        tonalElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

private enum class TouchpadDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT,
}

@Composable
private fun AndroidTvTouchpad(
    onSendKey: (Remotemessage.RemoteKeyCode) -> Unit,
    modifier: Modifier = Modifier,
    onHoldCenter: ((pressed: Boolean) -> Unit)? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val currentOnHoldCenter by rememberUpdatedState(onHoldCenter)
    var isTouched by remember { mutableStateOf(false) }
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var activeDirection by remember { mutableStateOf<TouchpadDirection?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val gridDot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)

    Box(
        modifier = modifier
            .fillMaxWidth(0.85f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(36.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f),
                    ),
                ),
            )
            .drawBehind {
                // Faint dot grid: reads as a surface you can swipe on.
                val step = 22.dp.toPx()
                val r = 1.dp.toPx()
                var y = step / 2
                while (y < size.height) {
                    var x = step / 2
                    while (x < size.width) {
                        drawCircle(gridDot, radius = r, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            .border(
                width = if (isTouched) 1.5.dp else 1.dp,
                brush = if (isTouched) {
                    Brush.verticalGradient(listOf(primaryColor.copy(alpha = 0.7f), primaryColor.copy(alpha = 0.2f)))
                } else {
                    Brush.verticalGradient(listOf(outlineColor.copy(alpha = 0.9f), outlineColor.copy(alpha = 0.2f)))
                },
                shape = RoundedCornerShape(36.dp),
            )
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                val swipeThreshold = 36.dp.toPx()
                val continuousStep = 52.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()
                    val startPos = down.position
                    var lastTriggerPos = down.position
                    var lastPos = down.position
                    var lastEventTime = downTime
                    var lastMoveTime = downTime
                    var lastRepeatTime = 0L
                    var lastDirectionKey: Remotemessage.RemoteKeyCode? = null
                    var totalMoved = 0f
                    var isSwipeTriggered = false
                    var isMultiTouch = false

                    touchPos = down.position
                    isTouched = true

                    fun sendDirection(key: Remotemessage.RemoteKeyCode, times: Int = 1) {
                        repeat(times) { onSendKey(key) }
                        activeDirection = when (key) {
                            Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP -> TouchpadDirection.UP
                            Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN -> TouchpadDirection.DOWN
                            Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT -> TouchpadDirection.LEFT
                            else -> TouchpadDirection.RIGHT
                        }
                        coroutineScope.launch {
                            delay(200)
                            activeDirection = null
                        }
                    }

                    // Holding still on the pad sends a real long-press of OK:
                    // START_LONG once the hold threshold passes, END_LONG on release.
                    var isHolding = false
                    try {
                        while (true) {
                            val now = System.currentTimeMillis()
                            // When to wake up without a pointer event: to start a long OK,
                            // or to auto-repeat the last swipe direction while the finger rests.
                            val timeout: Long? = when {
                                currentOnHoldCenter != null && !isHolding && !isSwipeTriggered &&
                                    !isMultiTouch && totalMoved < touchSlop ->
                                    HOLD_THRESHOLD_MS - (now - downTime)
                                isSwipeTriggered && lastDirectionKey != null && !isMultiTouch ->
                                    if (lastRepeatTime == 0L) {
                                        TOUCHPAD_REPEAT_DELAY_MS - (now - lastMoveTime)
                                    } else {
                                        TOUCHPAD_REPEAT_INTERVAL_MS - (now - lastRepeatTime)
                                    }
                                else -> null
                            }
                            val event = when {
                                timeout == null -> awaitPointerEvent(PointerEventPass.Main)
                                timeout > 0 -> withTimeoutOrNull(timeout) {
                                    awaitPointerEvent(PointerEventPass.Main)
                                }
                                else -> null
                            }
                            if (event == null) {
                                if (!isSwipeTriggered) {
                                    isHolding = true
                                    currentOnHoldCenter?.invoke(true)
                                } else {
                                    lastDirectionKey?.let { sendDirection(it) }
                                    lastRepeatTime = System.currentTimeMillis()
                                }
                                continue
                            }

                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2 && !isSwipeTriggered && !isHolding) {
                                isMultiTouch = true
                            }

                            if (pressed.isEmpty()) {
                                // All fingers lifted.
                                val duration = System.currentTimeMillis() - downTime
                                if (isMultiTouch && !isSwipeTriggered) {
                                    onSendKey(Remotemessage.RemoteKeyCode.KEYCODE_BACK)
                                } else if (!isHolding && !isSwipeTriggered && totalMoved < touchSlop &&
                                    duration < 600
                                ) {
                                    onSendKey(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER)
                                }
                                event.changes.forEach { it.consume() }
                                break
                            }

                            val current = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                            val currentPos = current.position
                            touchPos = currentPos

                            if (isHolding || isMultiTouch) {
                                // No swiping during a long-press or a two-finger tap.
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            val nowEvent = System.currentTimeMillis()
                            val moved = (currentPos - lastPos).getDistance()
                            val speed = moved / (nowEvent - lastEventTime).coerceAtLeast(1L) // px per ms
                            if (moved > touchSlop / 2) {
                                lastMoveTime = nowEvent
                                lastRepeatTime = 0L
                            }
                            lastPos = currentPos
                            lastEventTime = nowEvent

                            val dxTotal = currentPos.x - startPos.x
                            val dyTotal = currentPos.y - startPos.y
                            val distTotal = sqrt(dxTotal * dxTotal + dyTotal * dyTotal)
                            if (distTotal > totalMoved) totalMoved = distTotal

                            val dxStep = currentPos.x - lastTriggerPos.x
                            val dyStep = currentPos.y - lastTriggerPos.y

                            // Faster swipes need less distance per step (acceleration).
                            val speedFactor = (1f + speed / TOUCHPAD_SPEED_FOR_DOUBLE).coerceIn(1f, 3f)
                            val step = if (!isSwipeTriggered) swipeThreshold else continuousStep / speedFactor

                            if (abs(dxStep) >= step || abs(dyStep) >= step) {
                                val horizontal = abs(dxStep) > abs(dyStep)
                                val key = when {
                                    horizontal && dxStep > 0 -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_RIGHT
                                    horizontal -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT
                                    dyStep > 0 -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN
                                    else -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP
                                }
                                val distance = if (horizontal) abs(dxStep) else abs(dyStep)
                                val times = (distance / step).toInt().coerceIn(1, TOUCHPAD_MAX_STEPS_PER_EVENT)
                                sendDirection(key, times)
                                lastDirectionKey = key
                                isSwipeTriggered = true
                                lastTriggerPos = currentPos
                                current.consume()
                            }
                        }
                    } finally {
                        if (isHolding) currentOnHoldCenter?.invoke(false)
                    }

                    isTouched = false
                    touchPos = null
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Visual touch indicator / trail
        Canvas(modifier = Modifier.fillMaxSize()) {
            touchPos?.let { pos ->
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(primaryColor.copy(alpha = 0.30f), Color.Transparent),
                        center = pos,
                        radius = 56.dp.toPx(),
                    ),
                    radius = 56.dp.toPx(),
                    center = pos,
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.5f),
                    radius = 8.dp.toPx(),
                    center = pos,
                )
            }
        }

        // Top Chevron (Up)
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowUp,
            contentDescription = "Up",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.UP) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Bottom Chevron (Down)
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = "Down",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.DOWN) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Left Chevron (Left)
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "Left",
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 12.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.LEFT) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Right Chevron (Right)
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Right",
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .size(32.dp),
            tint = if (activeDirection == TouchpadDirection.RIGHT) {
                primaryColor
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            },
        )

        // Center Hint / Status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(
                        if (isTouched) {
                            primaryColor.copy(alpha = 0.2f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                    )
                    .border(
                        1.dp,
                        if (isTouched) {
                            primaryColor
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        },
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.TouchApp,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint =
                    if (isTouched) {
                        primaryColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Swipe to move · Tap for OK · Two fingers for Back",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
    }
}
