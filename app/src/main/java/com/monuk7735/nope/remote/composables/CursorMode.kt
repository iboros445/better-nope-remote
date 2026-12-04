package com.monuk7735.nope.remote.composables

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.bluetooth.BluetoothAirMouse
import com.monuk7735.nope.remote.composables.utils.AirMouseTracker
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/** True if the phone has the gyroscope the air mouse needs. */
fun hasAirRemoteSensors(context: Context): Boolean {
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
    return sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
}

/**
 * While [enabled], listens to the gyroscope and reports pointer movement (mouse counts) to
 * [onMove], like an air-mouse remote: point the phone and the TV's cursor follows.
 */
@Composable
fun AirMouseSensorEffect(
    enabled: Boolean,
    sensitivity: Int,
    onMove: (dx: Int, dy: Int) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val currentOnMove by rememberUpdatedState(onMove)
    val gain = AirMouseTracker.SENSITIVITY_GAINS[sensitivity.coerceIn(0, 2)]
    val rotation = view.display?.rotation ?: 0

    DisposableEffect(enabled, gain, rotation) {
        if (!enabled) return@DisposableEffect onDispose { }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (sm == null || gyro == null) return@DisposableEffect onDispose { }
        val gravitySensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val accel = if (gravitySensor == null) sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null

        val tracker = AirMouseTracker(gain)
        val screenRight = AirMouseTracker.screenRightAxisFor(rotation)
        var gravity: FloatArray? = null
        var lastTimestamp = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GRAVITY -> gravity = event.values.copyOf(3)
                    Sensor.TYPE_ACCELEROMETER -> {
                        // No gravity sensor: low-pass the accelerometer instead.
                        val g = gravity
                        gravity = if (g == null) {
                            event.values.copyOf(3)
                        } else {
                            FloatArray(3) { i -> g[i] * 0.85f + event.values[i] * 0.15f }
                        }
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        val last = lastTimestamp
                        lastTimestamp = event.timestamp
                        if (last == 0L) return
                        val dt = (event.timestamp - last) / 1_000_000_000f
                        tracker.update(event.values, gravity, screenRight, dt)?.let { (dx, dy) ->
                            currentOnMove(dx, dy)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        // ~100 Hz keeps the pointer smooth.
        sm.registerListener(listener, gyro, 10_000)
        gravitySensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        onDispose { sm.unregisterListener(listener) }
    }
}

/**
 * The touchpad while the cursor is on: a laptop-style trackpad for the TV's pointer.
 * Drag moves, tap clicks, hold then drag drags, two fingers scroll, two-finger tap is Back.
 */
@Composable
fun CursorTrackpad(
    onMove: (dx: Int, dy: Int) -> Unit,
    onClick: () -> Unit,
    onButton: (pressed: Boolean) -> Unit,
    onScroll: (steps: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    var touched by remember { mutableStateOf(false) }
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnButton by rememberUpdatedState(onButton)
    val currentOnScroll by rememberUpdatedState(onScroll)
    val currentOnBack by rememberUpdatedState(onBack)

    Box(
        modifier = modifier
            .fillMaxWidth(0.85f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(36.dp))
            .background(
                Brush.verticalGradient(
                    listOf(primary.copy(alpha = 0.10f), primary.copy(alpha = 0.03f)),
                ),
            )
            .border(
                width = if (touched) 1.5.dp else 1.dp,
                brush = Brush.verticalGradient(
                    listOf(primary.copy(alpha = if (touched) 0.7f else 0.35f), primary.copy(alpha = 0.1f)),
                ),
                shape = RoundedCornerShape(36.dp),
            )
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                val scrollStep = 28.dp.toPx()
                // Finger pixels → mouse counts; faster swipes go further.
                val baseGain = 1.4f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touched = true
                    val downTime = down.uptimeMillis
                    var last = down.position
                    var lastTime = downTime
                    var moved = 0f
                    var twoFinger = false
                    var scrollAcc = 0f
                    var lastCentroidY: Float? = null
                    var dragging = false
                    var remX = 0f
                    var remY = 0f

                    while (true) {
                        // Holding still for a moment presses the button (then drag to drag).
                        val event = if (!dragging && !twoFinger && moved < slop) {
                            withTimeoutOrNull(450L) { awaitPointerEvent(PointerEventPass.Main) }
                        } else {
                            awaitPointerEvent(PointerEventPass.Main)
                        }
                        if (event == null) {
                            dragging = true
                            currentOnButton(true)
                            continue
                        }
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            val duration = event.changes.first().uptimeMillis - downTime
                            when {
                                dragging -> currentOnButton(false)
                                twoFinger && scrollAcc == 0f && abs(moved) < slop * 2 -> currentOnBack()
                                !twoFinger && moved < slop && duration < 450 -> currentOnClick()
                            }
                            event.changes.forEach { it.consume() }
                            break
                        }
                        if (pressed.size >= 2 && !dragging) {
                            twoFinger = true
                            val cy = pressed.map { it.position.y }.average().toFloat()
                            val prev = lastCentroidY
                            lastCentroidY = cy
                            if (prev != null) {
                                val d = cy - prev
                                moved += abs(d)
                                scrollAcc += d
                                val steps = (scrollAcc / scrollStep).toInt()
                                if (steps != 0) {
                                    // Natural scrolling: content follows the fingers.
                                    currentOnScroll(steps)
                                    scrollAcc -= steps * scrollStep
                                }
                            }
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        if (twoFinger) {
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        val c = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                        val delta = c.position - last
                        val dt = (c.uptimeMillis - lastTime).coerceAtLeast(1L)
                        last = c.position
                        lastTime = c.uptimeMillis
                        moved += delta.getDistance()
                        if (moved < slop && !dragging) continue
                        val speed = delta.getDistance() / dt // px per ms
                        val gain = baseGain * (1f + speed / 1.5f).coerceAtMost(3f)
                        val fx = delta.x * gain + remX
                        val fy = delta.y * gain + remY
                        val ix = fx.roundToInt()
                        val iy = fy.roundToInt()
                        remX = fx - ix
                        remY = fy - iy
                        if (ix != 0 || iy != 0) currentOnMove(ix, iy)
                        c.consume()
                    }
                    touched = false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.Mouse,
                contentDescription = null,
                tint = primary.copy(alpha = 0.55f),
                modifier = Modifier.size(36.dp),
            )
            Spacer(Modifier.size(8.dp))
            Text(
                "Point the phone or drag here\nTap to click · two fingers scroll",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Slim strip under the now-playing card while the cursor is on. */
@Composable
fun CursorStatusStrip(
    state: BluetoothAirMouse.State,
    hasGyro: Boolean,
    onFix: () -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (text, busy, needsFix) = when (state) {
        is BluetoothAirMouse.State.Connected ->
            Triple(
                if (hasGyro) "Cursor on · point the phone · OK clicks" else "Cursor on · drag the touchpad · OK clicks",
                false,
                false,
            )
        is BluetoothAirMouse.State.Connecting -> Triple("Connecting to ${state.deviceName} over Bluetooth…", true, false)
        BluetoothAirMouse.State.Starting, BluetoothAirMouse.State.Idle ->
            Triple("Starting Bluetooth mouse…", true, false)
        BluetoothAirMouse.State.NeedsPairing -> Triple("Cursor needs a one-time Bluetooth pairing", false, true)
        BluetoothAirMouse.State.BluetoothOff -> Triple("Turn on Bluetooth for the cursor", false, true)
        BluetoothAirMouse.State.NeedsPermission -> Triple("Allow Bluetooth for the cursor", false, true)
        BluetoothAirMouse.State.Unsupported -> Triple("This phone can't be a Bluetooth mouse", false, true)
        is BluetoothAirMouse.State.Failed -> Triple("Cursor not connected", false, true)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .clickable(enabled = needsFix, onClick = onFix)
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                Icons.Outlined.Mouse,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (needsFix) {
            TextButton(onClick = onFix) { Text("Set up") }
        }
        PebbleIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = "Turn cursor off",
            onClick = onTurnOff,
            size = 32.dp,
            iconSize = 16.dp,
        )
    }
}

/**
 * One-time setup / troubleshooting for the cursor: explains that the phone becomes a Bluetooth
 * mouse, makes it visible so the TV can pair it as an accessory, or lets the user pick a TV the
 * phone is already paired with.
 */
@Composable
fun CursorSetupDialog(
    state: BluetoothAirMouse.State,
    tvName: String,
    pairedDevices: List<BluetoothAirMouse.PairedDevice>,
    onMakeVisible: () -> Unit,
    onTurnOnBluetooth: () -> Unit,
    onAllow: () -> Unit,
    onRetry: () -> Unit,
    onChoose: (BluetoothAirMouse.PairedDevice) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Mouse, contentDescription = null) },
        title = { Text("TV cursor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (state) {
                    BluetoothAirMouse.State.Unsupported -> Text(
                        "This phone can't act as a Bluetooth mouse (it needs Android 9 or newer with " +
                            "the Bluetooth HID profile), so the cursor isn't available.",
                    )
                    BluetoothAirMouse.State.BluetoothOff -> Text(
                        "The cursor works like an air-mouse remote: your phone becomes a Bluetooth " +
                            "mouse for the TV. Turn on Bluetooth to use it.",
                    )
                    BluetoothAirMouse.State.NeedsPermission -> Text(
                        "The cursor makes your phone a Bluetooth mouse for the TV, so it needs the " +
                            "Nearby devices (Bluetooth) permission.",
                    )
                    is BluetoothAirMouse.State.Failed -> Text(state.message)
                    else -> Text(
                        "The cursor works like an air-mouse remote: your phone becomes a Bluetooth " +
                            "mouse, and $tvName shows its own pointer. Pair once:",
                    )
                }
                if (state == BluetoothAirMouse.State.NeedsPairing || state is BluetoothAirMouse.State.Failed) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SetupStep("1", "Keep this screen open and tap Make phone visible.")
                        SetupStep(
                            "2",
                            "On $tvName open Settings → Remotes & Accessories → Pair accessory " +
                                "(or Add accessory).",
                        )
                        SetupStep("3", "Pick this phone on the TV and accept the pairing on both.")
                    }
                    PrimaryPill(
                        text = "Make phone visible",
                        icon = Icons.Outlined.Bluetooth,
                        onClick = onMakeVisible,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pairedDevices.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            "Already paired? Choose your TV:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column {
                            pairedDevices.take(6).forEach { dev ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onChoose(dev) }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Outlined.Tv,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(dev.name, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (state) {
                BluetoothAirMouse.State.BluetoothOff ->
                    TextButton(onClick = onTurnOnBluetooth) { Text("Turn on Bluetooth") }
                BluetoothAirMouse.State.NeedsPermission ->
                    TextButton(onClick = onAllow) { Text("Allow") }
                is BluetoothAirMouse.State.Failed ->
                    TextButton(onClick = onRetry) { Text("Try again") }
                else -> TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = if (state is BluetoothAirMouse.State.Failed ||
            state == BluetoothAirMouse.State.BluetoothOff ||
            state == BluetoothAirMouse.State.NeedsPermission
        ) {
            { TextButton(onClick = onDismiss) { Text("Not now") } }
        } else {
            null
        },
    )
}

@Composable
private fun SetupStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
