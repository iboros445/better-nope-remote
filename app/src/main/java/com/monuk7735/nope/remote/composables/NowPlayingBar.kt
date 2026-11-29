package com.monuk7735.nope.remote.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.androidtv.proto.remote.Remotemessage
import com.monuk7735.nope.remote.session.TvApp
import com.monuk7735.nope.remote.session.TvAppCatalog
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Spacing between volume key presses when the slider jumps several steps. */
private const val VOLUME_STEP_INTERVAL_MS = 45L
private const val MAX_VOLUME_STEPS = 50

/** Brand-coloured round monogram for a TV app. */
@Composable
fun TvAppMonogram(app: TvApp, size: Int = 40) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(app.color)),
    ) {
        Text(
            text = app.monogram,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = if (size >= 40) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * What's on the TV right now: foreground app, power state and volume.
 * Shown at the top of the remote; volume can be dragged or muted.
 * When [onToggleCollapsed] is set, the card can fold down to a single slim line
 * (app + power) so the controls below get more room.
 */
@Composable
fun NowPlayingBar(
    client: AndroidTvClient,
    connectionLabel: String?,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    onPower: (() -> Unit)? = null,
    collapsed: Boolean = false,
    onToggleCollapsed: (() -> Unit)? = null,
) {
    val currentApp by client.currentApp.collectAsState()
    val isOn by client.isOn.collectAsState()
    val volume by client.volumeState.collectAsState()
    val scope = rememberCoroutineScope()

    val app = currentApp?.takeIf { it.isNotBlank() }?.let { TvAppCatalog.resolve(it) }
    val title = when {
        isOn == false -> "TV is in standby"
        app == null -> "Connected"
        TvAppCatalog.isHomeScreen(app.packageName) -> "Home screen"
        else -> app.label
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        val monogramSize = if (collapsed) 28 else 40
        Column(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (collapsed) 2.dp else 12.dp,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (onToggleCollapsed != null) {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleCollapsed)
                } else {
                    Modifier
                },
            ) {
                if (app != null && isOn != false) {
                    TvAppMonogram(app, size = monogramSize)
                } else {
                    Box(
                        modifier = Modifier
                            .size(monogramSize.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    if (!collapsed) {
                        Text(
                            text = if (isOn == false) "Standby" else "Now on TV",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = title,
                        style = if (collapsed) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (connectionLabel != null) {
                    Text(
                        text = connectionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onPower != null) {
                    IconButton(onClick = {
                        onFeedback()
                        onPower()
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.PowerSettingsNew,
                            contentDescription = "Power",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (onToggleCollapsed != null) {
                    IconButton(onClick = onToggleCollapsed) {
                        Icon(
                            imageVector = if (collapsed) {
                                Icons.Outlined.KeyboardArrowDown
                            } else {
                                Icons.Outlined.KeyboardArrowUp
                            },
                            contentDescription = if (collapsed) "Expand" else "Collapse",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !collapsed && volume.reported && volume.max > 0) {
                var dragValue by remember { mutableStateOf<Float?>(null) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    IconButton(onClick = {
                        onFeedback()
                        client.sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_MUTE)
                    }) {
                        Icon(
                            imageVector = if (volume.isMuted) {
                                Icons.AutoMirrored.Outlined.VolumeOff
                            } else {
                                Icons.AutoMirrored.Outlined.VolumeUp
                            },
                            contentDescription = if (volume.isMuted) "Unmute" else "Mute",
                        )
                    }
                    Slider(
                        value = dragValue ?: volume.level.toFloat(),
                        onValueChange = { dragValue = it },
                        onValueChangeFinished = {
                            val target = dragValue?.roundToInt() ?: return@Slider
                            val steps = (target - volume.level).coerceIn(-MAX_VOLUME_STEPS, MAX_VOLUME_STEPS)
                            dragValue = null
                            if (steps == 0) return@Slider
                            onFeedback()
                            val key = if (steps > 0) {
                                Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_UP
                            } else {
                                Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_DOWN
                            }
                            scope.launch {
                                repeat(abs(steps)) {
                                    client.sendKey(key)
                                    delay(VOLUME_STEP_INTERVAL_MS)
                                }
                            }
                        },
                        valueRange = 0f..volume.max.toFloat(),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(dragValue?.roundToInt() ?: volume.level)}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(28.dp),
                    )
                }
            }
        }
    }
}
