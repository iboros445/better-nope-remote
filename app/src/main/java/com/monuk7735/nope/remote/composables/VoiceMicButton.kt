package com.monuk7735.nope.remote.composables

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.composables.utils.VoiceStreamer

/** Presses shorter than this start "tap mode": keep listening until the next tap. */
private const val TAP_MAX_MS = 400L

/**
 * Push-to-talk mic for Android TV voice search / Assistant.
 * Hold to talk (release to send), or tap to start and tap again to send.
 */
@Composable
fun VoiceMicButton(
    client: AndroidTvClient,
    bigEndian: Boolean,
    onFeedback: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val streamer = remember(client) { VoiceStreamer(client, scope) }
    val state by streamer.state.collectAsState()
    val currentBigEndian by rememberUpdatedState(bigEndian)
    val currentOnFeedback by rememberUpdatedState(onFeedback)
    var tapMode by remember { mutableStateOf(false) }

    DisposableEffect(streamer) {
        onDispose { streamer.stop() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val msg = if (granted) {
            "Microphone allowed. Hold the mic to talk to your TV."
        } else {
            "Voice search needs microphone access."
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(state) {
        when (val s = state) {
            is VoiceStreamer.State.Failed -> {
                tapMode = false
                Toast.makeText(context, s.message, Toast.LENGTH_SHORT).show()
                streamer.clearError()
            }
            is VoiceStreamer.State.Idle -> tapMode = false
            else -> {}
        }
    }

    val listening = state is VoiceStreamer.State.Listening
    val starting = state is VoiceStreamer.State.Starting
    val level = (state as? VoiceStreamer.State.Listening)?.level ?: 0f
    val pulse by animateFloatAsState(
        targetValue = if (listening) 1f + (level * 2.5f).coerceAtMost(0.35f) else 1f,
        label = "micPulse",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .scale(pulse)
            .clip(CircleShape)
            .background(
                if (listening || starting) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f)
                },
            )
            .pointerInput(streamer) {
                detectTapGestures(
                    onPress = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            return@detectTapGestures
                        }
                        if (tapMode && streamer.isActive) {
                            // Second tap in tap mode: send.
                            tapMode = false
                            streamer.stop()
                            tryAwaitRelease()
                            return@detectTapGestures
                        }
                        currentOnFeedback()
                        val pressedAt = System.currentTimeMillis()
                        streamer.start(currentBigEndian)
                        tryAwaitRelease()
                        if (System.currentTimeMillis() - pressedAt >= TAP_MAX_MS) {
                            streamer.stop() // hold-to-talk: release sends
                        } else {
                            tapMode = true // quick tap: keep listening until next tap
                        }
                    },
                )
            },
    ) {
        if (starting) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = if (listening) "Listening, release or tap to send" else "Voice search (hold to talk)",
                tint = if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
