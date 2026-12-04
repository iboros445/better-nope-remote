package com.monuk7735.nope.remote.composables.utils

import kotlin.math.sqrt

/**
 * Turns gyroscope readings into relative mouse movement for the air-mouse cursor, like a G20S
 * remote: turning the phone left/right moves the TV's pointer sideways, tilting it up/down moves
 * it vertically. Faster movements travel further per degree (acceleration), slow ones stay precise.
 *
 * Left/right is measured around gravity, so it works whether the phone is held flat (top pointing
 * at the TV) or upright (back facing the TV). Up/down is measured around the screen's horizontal
 * axis, which [screenRightAxis] gives in device coordinates (it changes with display rotation).
 *
 * Pure maths, no Android dependencies, so it can be unit-tested.
 */
class AirMouseTracker(
    /** Mouse counts per radian at slow speed. */
    var gain: Float = SENSITIVITY_GAINS[1],
) {
    private var remX = 0f
    private var remY = 0f
    private var smoothH = 0f
    private var smoothV = 0f

    fun reset() {
        remX = 0f
        remY = 0f
        smoothH = 0f
        smoothV = 0f
    }

    /**
     * @param gyro angular velocity (rad/s) around device x, y, z, as reported by TYPE_GYROSCOPE.
     * @param gravity reading of TYPE_GRAVITY (or a low-passed accelerometer) in device coordinates;
     *   Android reports it pointing up (+z when the phone lies flat, screen up), null if unknown.
     * @param screenRightAxis unit vector, in device coordinates, pointing to the right of the screen
     *   as the user sees it.
     * @param dt seconds since the previous reading.
     * @return whole mouse counts to move (x right, y down), or null if the pointer should stay put.
     */
    fun update(
        gyro: FloatArray,
        gravity: FloatArray?,
        screenRightAxis: FloatArray,
        dt: Float,
    ): IntArray? {
        if (dt <= 0f || dt > MAX_DT) return null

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

        // Light smoothing takes the edge off hand tremor without adding noticeable lag.
        smoothH += (-yawRate - smoothH) * SMOOTHING
        smoothV += (pitchRate - smoothV) * SMOOTHING

        // Deadzone on the combined speed, so slow diagonal moves don't stick to one axis.
        val speed = sqrt(smoothH * smoothH + smoothV * smoothV)
        if (speed < DEADZONE) {
            remX = 0f
            remY = 0f
            return null
        }
        val keep = (speed - DEADZONE) / speed
        val accel = (1f + speed / ACCEL_SPEED).coerceAtMost(MAX_ACCEL)
        val scale = keep * gain * accel * dt

        val fx = smoothH * scale + remX
        val fy = -smoothV * scale + remY // mouse y grows downwards
        val ix = fx.toInt()
        val iy = fy.toInt()
        remX = fx - ix
        remY = fy - iy
        return if (ix == 0 && iy == 0) null else intArrayOf(ix, iy)
    }

    companion object {
        /** Counts per radian for Low / Medium / High speed. */
        val SENSITIVITY_GAINS = floatArrayOf(900f, 1300f, 1850f)

        /** Hand tremor and gyro drift stay below this (rad/s, about 1.7°/s). */
        const val DEADZONE = 0.03f
        const val ACCEL_SPEED = 2.5f
        const val MAX_ACCEL = 2.5f
        const val SMOOTHING = 0.5f
        const val MAX_DT = 0.25f

        /** Screen-right axis in device coordinates for a Surface.ROTATION_* value. */
        fun screenRightAxisFor(rotation: Int): FloatArray = when (rotation) {
            1 -> floatArrayOf(0f, -1f, 0f) // ROTATION_90: top of the phone points left
            2 -> floatArrayOf(-1f, 0f, 0f) // ROTATION_180
            3 -> floatArrayOf(0f, 1f, 0f) // ROTATION_270: top points right
            else -> floatArrayOf(1f, 0f, 0f)
        }

        private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        private fun length(a: FloatArray) = sqrt(dot(a, a))
        private fun normalized(a: FloatArray): FloatArray? {
            val l = length(a)
            if (l < 1e-3f) return null
            return floatArrayOf(a[0] / l, a[1] / l, a[2] / l)
        }
    }
}
