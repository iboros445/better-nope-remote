package com.monuk7735.nope.remote.composables.utils

import kotlin.math.abs
import kotlin.math.sqrt

/** A D-pad step produced by moving the phone through the air. */
enum class AirDirection { UP, DOWN, LEFT, RIGHT }

/**
 * Turns gyroscope readings into D-pad steps for the "air remote".
 *
 * The Android TV remote protocol has no pointer, so instead of a cursor the phone's aim moves
 * the TV's focus: turning the phone left/right by [stepRad] sends one Left/Right, tilting it
 * up/down sends one Up/Down. Faster movements need less rotation per step (acceleration).
 *
 * Left/right is measured around gravity, so it works whether the phone is held flat (top pointing
 * at the TV) or upright (back facing the TV). Up/down is measured around the screen's horizontal
 * axis, which [screenRightAxis] gives in device coordinates (it changes with display rotation).
 *
 * Pure maths, no Android dependencies, so it can be unit-tested.
 */
class AirMotionTracker(
    var stepRad: Float = SENSITIVITY_STEPS[1],
) {
    private var accX = 0f // radians, + = right
    private var accY = 0f // radians, + = up

    /** How far the aim has moved towards the next horizontal step, -1..1 (for the on-screen reticle). */
    val progressX: Float get() = (accX / stepRad).coerceIn(-1f, 1f)

    /** How far the aim has moved towards the next vertical step, -1..1 (+ = up). */
    val progressY: Float get() = (accY / stepRad).coerceIn(-1f, 1f)

    fun reset() {
        accX = 0f
        accY = 0f
    }

    /**
     * @param gyro angular velocity (rad/s) around device x, y, z, as reported by TYPE_GYROSCOPE.
     * @param gravity reading of TYPE_GRAVITY (or a low-passed accelerometer) in device coordinates;
     *   Android reports it pointing up (+z when the phone lies flat, screen up),
     *   null if unknown.
     * @param screenRightAxis unit vector, in device coordinates, pointing to the right of the screen
     *   as the user sees it.
     * @param dt seconds since the previous reading.
     * @return the steps to send, in order (at most [MAX_STEPS_PER_UPDATE]).
     */
    fun update(
        gyro: FloatArray,
        gravity: FloatArray?,
        screenRightAxis: FloatArray,
        dt: Float,
    ): List<AirDirection> {
        if (dt <= 0f || dt > MAX_DT) return emptyList()

        val up = gravity?.let { normalized(it) }

        // Turning around the vertical: positive = counter-clockwise seen from above = aim moves left.
        val yawRate = if (up != null) dot(gyro, up) else gyro[2]

        // Tilting around the screen's horizontal axis (minus any part along gravity):
        // positive = top/back of the phone rises = aim moves up.
        val pitchAxis = if (up != null) {
            val along = dot(screenRightAxis, up)
            val axis = floatArrayOf(
                screenRightAxis[0] - along * up[0],
                screenRightAxis[1] - along * up[1],
                screenRightAxis[2] - along * up[2],
            )
            if (length(axis) > 0.3f) normalized(axis) ?: screenRightAxis else screenRightAxis
        } else {
            screenRightAxis
        }
        val pitchRate = dot(gyro, pitchAxis)

        val h = deadzone(-yawRate)
        val v = deadzone(pitchRate)
        if (h == 0f && v == 0f) return emptyList()

        accX += h * dt
        accY += v * dt

        // Acceleration: a quick flick moves further than a slow sweep through the same angle.
        val speed = sqrt(h * h + v * v)
        val step = stepRad / (1f + speed / ACCEL_SPEED).coerceIn(1f, MAX_ACCEL)

        val out = ArrayList<AirDirection>(2)
        while (out.size < MAX_STEPS_PER_UPDATE && (abs(accX) >= step || abs(accY) >= step)) {
            if (abs(accX) >= abs(accY)) {
                out += if (accX > 0) AirDirection.RIGHT else AirDirection.LEFT
                accX -= step * sign(accX)
                accY *= CROSS_AXIS_DAMPING
            } else {
                out += if (accY > 0) AirDirection.UP else AirDirection.DOWN
                accY -= step * sign(accY)
                accX *= CROSS_AXIS_DAMPING
            }
        }
        if (out.size == MAX_STEPS_PER_UPDATE) {
            // Don't bank a backlog of steps after a violent swing.
            accX = accX.coerceIn(-step, step)
            accY = accY.coerceIn(-step, step)
        }
        return out
    }

    companion object {
        /** Rotation per step for Low / Medium / High sensitivity (about 8°, 5.5°, 4°). */
        val SENSITIVITY_STEPS = floatArrayOf(0.14f, 0.095f, 0.07f)

        /** Hand tremor and gyro drift stay below this (rad/s). */
        const val DEADZONE = 0.06f
        const val ACCEL_SPEED = 2.5f
        const val MAX_ACCEL = 2.5f
        const val MAX_STEPS_PER_UPDATE = 3
        const val CROSS_AXIS_DAMPING = 0.5f
        const val MAX_DT = 0.25f

        /** Screen-right axis in device coordinates for a Surface.ROTATION_* value. */
        fun screenRightAxisFor(rotation: Int): FloatArray = when (rotation) {
            1 -> floatArrayOf(0f, -1f, 0f) // ROTATION_90: top of the phone points left
            2 -> floatArrayOf(-1f, 0f, 0f) // ROTATION_180
            3 -> floatArrayOf(0f, 1f, 0f) // ROTATION_270: top points right
            else -> floatArrayOf(1f, 0f, 0f)
        }

        private fun deadzone(rate: Float): Float =
            if (abs(rate) < DEADZONE) 0f else rate - DEADZONE * sign(rate)

        private fun sign(x: Float) = if (x < 0f) -1f else 1f
        private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        private fun length(a: FloatArray) = sqrt(dot(a, a))
        private fun normalized(a: FloatArray): FloatArray? {
            val l = length(a)
            if (l < 1e-3f) return null
            return floatArrayOf(a[0] / l, a[1] / l, a[2] / l)
        }
    }
}
