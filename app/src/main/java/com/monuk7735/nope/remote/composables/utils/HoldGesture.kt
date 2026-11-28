package com.monuk7735.nope.remote.composables.utils

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How long a finger must stay down before a press becomes a long press. */
const val HOLD_THRESHOLD_MS = 500L

/**
 * Tap runs [onTap]. If [onHold] is set, keeping the finger down for [HOLD_THRESHOLD_MS]
 * calls `onHold(true)` and lifting it afterwards calls `onHold(false)`, so the TV can
 * receive a real held key (START_LONG ... END_LONG) instead of a fixed-length press.
 * Without [onHold] this is a plain clickable.
 */
fun Modifier.tapOrHold(
    onTap: () -> Unit,
    onHold: ((pressed: Boolean) -> Unit)?,
): Modifier = if (onHold == null) {
    this.clickable(onClick = onTap)
} else {
    composed {
        val currentOnTap by rememberUpdatedState(onTap)
        val currentOnHold by rememberUpdatedState(onHold)
        this.pointerInput(Unit) {
            coroutineScope {
                detectTapGestures(
                    onPress = {
                        var held = false
                        val holdJob = launch {
                            delay(HOLD_THRESHOLD_MS)
                            held = true
                            currentOnHold(true)
                        }
                        val released = tryAwaitRelease()
                        holdJob.cancel()
                        when {
                            held -> currentOnHold(false)
                            released -> currentOnTap()
                        }
                    },
                )
            }
        }
    }
}
