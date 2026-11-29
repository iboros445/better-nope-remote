package com.monuk7735.nope.remote

import com.monuk7735.nope.remote.composables.utils.AirDirection
import com.monuk7735.nope.remote.composables.utils.AirMotionTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AirMotionTrackerTest {
    private val portraitRight = AirMotionTracker.screenRightAxisFor(0)
    private val flat = floatArrayOf(0f, 0f, 9.81f) // screen up, top pointing at the TV
    private val upright = floatArrayOf(0f, 9.81f, 0f) // screen facing the user

    /** Rotates at [rate] rad/s around [axis] for [seconds], in 10 ms sensor ticks. */
    private fun AirMotionTracker.spin(
        axis: FloatArray,
        rate: Float,
        seconds: Float,
        gravity: FloatArray?,
        right: FloatArray = portraitRight,
    ): List<AirDirection> {
        val gyro = floatArrayOf(axis[0] * rate, axis[1] * rate, axis[2] * rate)
        val out = mutableListOf<AirDirection>()
        repeat((seconds / 0.01f).toInt()) { out += update(gyro, gravity, right, 0.01f) }
        return out
    }

    @Test
    fun turningLeftWhileFlatSendsLeft() {
        val t = AirMotionTracker()
        val steps = t.spin(floatArrayOf(0f, 0f, 1f), 1f, 0.5f, flat)
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.all { it == AirDirection.LEFT })
    }

    @Test
    fun turningRightWhileUprightSendsRight() {
        val t = AirMotionTracker()
        val steps = t.spin(floatArrayOf(0f, 1f, 0f), -1f, 0.5f, upright)
        assertTrue(steps.isNotEmpty())
        assertTrue(steps.all { it == AirDirection.RIGHT })
    }

    @Test
    fun tiltingUpSendsUpInBothHolds() {
        for (g in listOf(flat, upright)) {
            val steps = AirMotionTracker().spin(floatArrayOf(1f, 0f, 0f), 1f, 0.5f, g)
            assertTrue(steps.isNotEmpty())
            assertTrue(steps.all { it == AirDirection.UP })
        }
        val down = AirMotionTracker().spin(floatArrayOf(1f, 0f, 0f), -1f, 0.5f, flat)
        assertTrue(down.isNotEmpty() && down.all { it == AirDirection.DOWN })
    }

    @Test
    fun landscapeUsesTheRotatedAxes() {
        // ROTATION_90: top of the phone points left, so device +x points up.
        val right = AirMotionTracker.screenRightAxisFor(1)
        val g = floatArrayOf(9.81f, 0f, 0f)
        val up = AirMotionTracker().spin(floatArrayOf(0f, -1f, 0f), 1f, 0.5f, g, right)
        assertTrue(up.isNotEmpty() && up.all { it == AirDirection.UP })
        val left = AirMotionTracker().spin(floatArrayOf(1f, 0f, 0f), 1f, 0.5f, g, right)
        assertTrue(left.isNotEmpty() && left.all { it == AirDirection.LEFT })
    }

    @Test
    fun stepCountMatchesTheAngleForSlowMoves() {
        val t = AirMotionTracker(stepRad = 0.1f)
        // 0.5 rad at 0.3 rad/s (0.24 rad/s after the dead zone → 0.4 rad): about 4 steps.
        val steps = t.spin(floatArrayOf(0f, 0f, 1f), -0.3f, 1.6667f, flat)
        assertEquals(4, steps.size)
    }

    @Test
    fun handTremorDoesNothing() {
        val t = AirMotionTracker()
        val steps = t.spin(floatArrayOf(0.6f, 0f, 0.8f), 0.04f, 5f, flat)
        assertTrue(steps.isEmpty())
    }

    @Test
    fun fastFlicksGoFurtherThanSlowSweeps() {
        val angle = 0.6f
        val slow = AirMotionTracker().spin(floatArrayOf(0f, 0f, 1f), -0.5f, angle / 0.5f, flat).size
        val fast = AirMotionTracker().spin(floatArrayOf(0f, 0f, 1f), -4f, angle / 4f, flat).size
        assertTrue("fast=$fast slow=$slow", fast > slow)
    }

    @Test
    fun worksWithoutGravity() {
        val steps = AirMotionTracker().spin(floatArrayOf(0f, 0f, 1f), -1f, 0.5f, null)
        assertTrue(steps.isNotEmpty() && steps.all { it == AirDirection.RIGHT })
    }
}
