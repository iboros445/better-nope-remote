package com.monuk7735.nope.remote

import com.monuk7735.nope.remote.composables.utils.AirMouseTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AirMouseTrackerTest {
    private val portraitRight = AirMouseTracker.screenRightAxisFor(0)
    private val flat = floatArrayOf(0f, 0f, 9.81f) // screen up, top pointing at the TV
    private val upright = floatArrayOf(0f, 9.81f, 0f) // screen facing the user

    /** Rotates at [rate] rad/s around [axis] for [seconds] in 10 ms ticks; returns total (dx, dy). */
    private fun AirMouseTracker.spin(
        axis: FloatArray,
        rate: Float,
        seconds: Float,
        gravity: FloatArray?,
        right: FloatArray = portraitRight,
    ): IntArray {
        val gyro = floatArrayOf(axis[0] * rate, axis[1] * rate, axis[2] * rate)
        var x = 0
        var y = 0
        repeat((seconds / 0.01f).toInt()) {
            update(gyro, gravity, right, 0.01f)?.let { x += it[0]; y += it[1] }
        }
        return intArrayOf(x, y)
    }

    @Test
    fun turningLeftWhileFlatMovesLeft() {
        val (dx, dy) = AirMouseTracker().spin(floatArrayOf(0f, 0f, 1f), 1f, 0.3f, flat)
        assertTrue("dx=$dx", dx < -100)
        assertEquals(0, dy)
    }

    @Test
    fun turningRightWhileUprightMovesRight() {
        val (dx, dy) = AirMouseTracker().spin(floatArrayOf(0f, 1f, 0f), -1f, 0.3f, upright)
        assertTrue("dx=$dx", dx > 100)
        assertEquals(0, dy)
    }

    @Test
    fun tiltingUpMovesUp() {
        // Flat phone, top edge rising = rotation around +x.
        val (dx, dy) = AirMouseTracker().spin(floatArrayOf(1f, 0f, 0f), 1f, 0.3f, flat)
        assertEquals(0, dx)
        assertTrue("dy=$dy", dy < -100)
    }

    @Test
    fun landscapeUsesTheScreensAxes() {
        // ROTATION_90: screen-right is device -y. Tilting the top of the screen up = around -y.
        val right = AirMouseTracker.screenRightAxisFor(1)
        val (dx, dy) = AirMouseTracker().spin(floatArrayOf(0f, -1f, 0f), 1f, 0.3f, flat, right)
        assertEquals(0, dx)
        assertTrue("dy=$dy", dy < -100)
    }

    @Test
    fun tremorDoesNotMoveThePointer() {
        val t = AirMouseTracker()
        val (dx, dy) = t.spin(floatArrayOf(0.6f, 0.8f, 0f), 0.02f, 2f, flat)
        assertEquals(0, dx)
        assertEquals(0, dy)
    }

    @Test
    fun slowMovesStillAddUp() {
        // Barely above the deadzone: sub-count moves must accumulate rather than vanish.
        val (dx, _) = AirMouseTracker().spin(floatArrayOf(0f, 0f, 1f), -0.05f, 1f, flat)
        assertTrue("dx=$dx", dx > 10)
    }

    @Test
    fun fasterTurnsTravelFurtherPerDegree() {
        // Same 0.5 rad turn, slow vs fast.
        val slow = AirMouseTracker().spin(floatArrayOf(0f, 0f, 1f), -0.5f, 1f, flat)[0]
        val fast = AirMouseTracker().spin(floatArrayOf(0f, 0f, 1f), -5f, 0.1f, flat)[0]
        assertTrue("slow=$slow fast=$fast", fast > slow * 1.5f)
    }

    @Test
    fun higherSpeedSettingMovesFurther() {
        val low = AirMouseTracker(AirMouseTracker.SENSITIVITY_GAINS[0])
            .spin(floatArrayOf(0f, 0f, 1f), -1f, 0.3f, flat)[0]
        val high = AirMouseTracker(AirMouseTracker.SENSITIVITY_GAINS[2])
            .spin(floatArrayOf(0f, 0f, 1f), -1f, 0.3f, flat)[0]
        assertTrue("low=$low high=$high", high > low)
    }

    @Test
    fun ignoresBadTimesteps() {
        val t = AirMouseTracker()
        assertEquals(null, t.update(floatArrayOf(0f, 0f, 5f), flat, portraitRight, 0f))
        assertEquals(null, t.update(floatArrayOf(0f, 0f, 5f), flat, portraitRight, 1f))
    }

    @Test
    fun withoutGravityUsesDeviceZ() {
        val (dx, _) = AirMouseTracker().spin(floatArrayOf(0f, 0f, 1f), -1f, 0.3f, null)
        assertTrue(abs(dx) > 100 && dx > 0)
    }
}
