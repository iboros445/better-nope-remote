package com.monuk7735.nope.remote.composables

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.androidtv.proto.remote.Remotemessage
import com.monuk7735.nope.remote.composables.utils.AirDirection
import com.monuk7735.nope.remote.composables.utils.AirMotionTracker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Taps shorter than this (with no aim steps) send OK. */
private const val AIR_TAP_MAX_MS = 400L

/** True if the phone has the gyroscope the air remote needs. */
fun hasAirRemoteSensors(context: Context): Boolean {
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
    return sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
}

/** Sensor state shared between the sensor callback and the gesture handler (both on the main thread). */
private class AirSensorState(stepRad: Float) {
    val tracker = AirMotionTracker(stepRad)
    var aiming = false
    var stepsThisHold = 0
    var lastGyroTimestamp = 0L
    var gravity: FloatArray? = null
    var screenRight: FloatArray = floatArrayOf(1f, 0f, 0f)
}

/**
 * Air remote: hold the pad and point the phone. Turning it left/right or tilting it up/down moves
 * the TV's focus (see [AirMotionTracker]); a quick tap is OK, a two-finger tap is Back.
 * Sensors are only listened to while this pad is on screen.
 */
@Composable
fun AirRemotePad(
    onSendKey: (Remotemessage.RemoteKeyCode) -> Unit,
    modifier: Modifier = Modifier,
    sensitivity: Int = 1,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val currentOnSendKey by rememberUpdatedState(onSendKey)

    val stepRad = AirMotionTracker.SENSITIVITY_STEPS[sensitivity.coerceIn(0, 2)]
    val state = remember { AirSensorState(stepRad) }
    state.tracker.stepRad = stepRad
    state.screenRight = AirMotionTracker.screenRightAxisFor(view.display?.rotation ?: 0)

    var isAiming by remember { mutableStateOf(false) }
    var activeDirection by remember { mutableStateOf<AirDirection?>(null) }
    var flashJob by remember { mutableStateOf<Job?>(null) }
    var reticleX by remember { mutableFloatStateOf(0f) }
    var reticleY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val gravitySensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val accel = if (gravitySensor == null) sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) else null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GRAVITY -> state.gravity = event.values.copyOf(3)
                    Sensor.TYPE_ACCELEROMETER -> {
                        // No gravity sensor: low-pass the accelerometer instead.
                        val g = state.gravity
                        state.gravity = if (g == null) {
                            event.values.copyOf(3)
                        } else {
                            FloatArray(3) { i -> g[i] * 0.85f + event.values[i] * 0.15f }
                        }
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        val last = state.lastGyroTimestamp
                        state.lastGyroTimestamp = event.timestamp
                        if (!state.aiming || last == 0L) return
                        val dt = (event.timestamp - last) / 1_000_000_000f
                        val steps = state.tracker.update(event.values, state.gravity, state.screenRight, dt)
                        reticleX = state.tracker.progressX
                        reticleY = state.tracker.progressY
                        if (steps.isEmpty()) return
                        state.stepsThisHold += steps.size
                        steps.forEach { dir -> currentOnSendKey(dir.keyCode()) }
                        activeDirection = steps.last()
                        flashJob?.cancel()
                        flashJob = scope.launch {
                            delay(180)
                            activeDirection = null
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sm != null && gyro != null) {
            sm.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
            (gravitySensor ?: accel)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        onDispose {
            sm?.unregisterListener(listener)
            state.aiming = false
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val ringColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val idleTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)

    Box(
        modifier = modifier
            .fillMaxWidth(0.85f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(36.dp))
            .background(
                Brush.radialGradient(
                    listOf(
                        if (isAiming) {
                            primaryColor.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                        },
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f),
                    ),
                ),
            )
            .border(
                width = if (isAiming) 1.5.dp else 1.dp,
                brush = if (isAiming) {
                    Brush.verticalGradient(listOf(primaryColor.copy(alpha = 0.7f), primaryColor.copy(alpha = 0.2f)))
                } else {
                    Brush.verticalGradient(listOf(outlineColor.copy(alpha = 0.9f), outlineColor.copy(alpha = 0.2f)))
                },
                shape = RoundedCornerShape(36.dp),
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()
                    var multiTouch = false
                    state.tracker.reset()
                    state.stepsThisHold = 0
                    state.aiming = true
                    isAiming = true
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) multiTouch = true
                            event.changes.forEach { it.consume() }
                            if (pressed == 0) break
                        }
                    } finally {
                        state.aiming = false
                        isAiming = false
                        state.tracker.reset()
                        reticleX = 0f
                        reticleY = 0f
                    }
                    if (state.stepsThisHold == 0) {
                        if (multiTouch) {
                            currentOnSendKey(Remotemessage.RemoteKeyCode.KEYCODE_BACK)
                        } else if (System.currentTimeMillis() - downTime < AIR_TAP_MAX_MS) {
                            currentOnSendKey(Remotemessage.RemoteKeyCode.KEYCODE_DPAD_CENTER)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Target rings + a reticle that leans towards the next step while aiming.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val maxR = size.minDimension / 2f - 44.dp.toPx()
            for (i in 1..3) {
                drawCircle(
                    color = ringColor,
                    radius = maxR * i / 3f,
                    center = c,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            if (isAiming) {
                val pos = Offset(c.x + reticleX * maxR, c.y - reticleY * maxR)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(primaryColor.copy(alpha = 0.32f), Color.Transparent),
                        center = pos,
                        radius = 56.dp.toPx(),
                    ),
                    radius = 56.dp.toPx(),
                    center = pos,
                )
                drawCircle(color = primaryColor.copy(alpha = 0.85f), radius = 7.dp.toPx(), center = pos)
                drawCircle(
                    color = primaryColor.copy(alpha = 0.5f),
                    radius = 14.dp.toPx(),
                    center = pos,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }

        AirChevron(Icons.Outlined.KeyboardArrowUp, "Up", Alignment.TopCenter, Modifier.padding(top = 10.dp),
            if (activeDirection == AirDirection.UP) primaryColor else idleTint)
        AirChevron(Icons.Outlined.KeyboardArrowDown, "Down", Alignment.BottomCenter, Modifier.padding(bottom = 10.dp),
            if (activeDirection == AirDirection.DOWN) primaryColor else idleTint)
        AirChevron(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Left", Alignment.CenterStart,
            Modifier.padding(start = 12.dp), if (activeDirection == AirDirection.LEFT) primaryColor else idleTint)
        AirChevron(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Right", Alignment.CenterEnd,
            Modifier.padding(end = 12.dp), if (activeDirection == AirDirection.RIGHT) primaryColor else idleTint)

        if (!isAiming) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Sensors,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
        Text(
            text = if (isAiming) {
                "Point the phone to move"
            } else {
                "Hold and point the phone · Tap for OK · Two fingers for Back"
            },
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            color = if (isAiming) {
                primaryColor.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 40.dp, end = 40.dp, bottom = 46.dp),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.AirChevron(
    icon: ImageVector,
    description: String,
    alignment: Alignment,
    modifier: Modifier,
    tint: Color,
) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        modifier = Modifier
            .align(alignment)
            .then(modifier)
            .size(32.dp),
        tint = tint,
    )
}

private fun AirDirection.keyCode(): Remotemessage.RemoteKeyCode = when (this) {
    AirDirection.UP -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_UP
    AirDirection.DOWN -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_DOWN
    AirDirection.LEFT -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_LEFT
    AirDirection.RIGHT -> Remotemessage.RemoteKeyCode.KEYCODE_DPAD_RIGHT
}
