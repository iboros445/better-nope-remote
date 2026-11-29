package com.monuk7735.nope.remote.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.androidtv.proto.remote.Remotemessage
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.session.TvApp
import com.monuk7735.nope.remote.session.TvAppCatalog
import com.monuk7735.nope.remote.ui.theme.Mono
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Spacing between volume key presses when the slider jumps several steps. */
private const val VOLUME_STEP_INTERVAL_MS = 45L
private const val MAX_VOLUME_STEPS = 50

/** Brand-coloured squircle tile with the app's initial (a light top edge makes it look like an icon). */
@Composable
fun TvAppMonogram(app: TvApp, size: Int = 40) {
    val brand = Color(app.color)
    val shape = RoundedCornerShape((size * 0.3f).dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .shadow((size / 8).dp, shape, ambientColor = brand, spotColor = brand)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(lerp(brand, Color.White, 0.18f), lerp(brand, Color.Black, 0.18f)),
                ),
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)),
                shape,
            ),
    ) {
        Text(
            text = app.monogram,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = when {
                size >= 48 -> MaterialTheme.typography.titleLarge
                size >= 40 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.labelLarge
            },
        )
    }
}

/** Brand colour of what's on the TV, or null on the home screen / in standby. */
fun nowPlayingTint(currentApp: String?, isOn: Boolean?): Color? {
    if (isOn == false) return null
    val pkg = currentApp?.takeIf { it.isNotBlank() } ?: return null
    if (TvAppCatalog.isHomeScreen(pkg)) return null
    return Color(TvAppCatalog.resolve(pkg).color)
}

/**
 * What's on the TV right now: foreground app, power state and volume.
 * A hero card tinted with the app's brand colour; volume can be dragged or muted.
 * When [onToggleCollapsed] is set, the card can fold down to one slim line
 * (app + power) so the controls below get more room.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    val onHome = app != null && TvAppCatalog.isHomeScreen(app.packageName)
    val title = when {
        isOn == false -> "Standby"
        app == null -> "Connected"
        onHome -> "Home screen"
        else -> app.label
    }
    val overline = when {
        isOn == false -> "TV IS SLEEPING"
        else -> "NOW ON TV"
    }
    val tint by animateColorAsState(
        nowPlayingTint(currentApp, isOn) ?: MaterialTheme.colorScheme.primary,
        label = "nowPlayingTint",
    )
    val chevronTurn by animateFloatAsState(if (collapsed) 0f else 180f, label = "chevron")

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (collapsed) 24.dp else 32.dp),
        tint = tint,
    ) {
        Column(
            modifier = Modifier.padding(
                start = Space.l,
                end = Space.m,
                top = if (collapsed) Space.s else Space.l,
                bottom = if (collapsed) Space.s else Space.m,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (onToggleCollapsed != null) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onToggleCollapsed)
                } else {
                    Modifier
                },
            ) {
                val tileSize = if (collapsed) 32 else 52
                if (app != null && isOn != false && !onHome) {
                    TvAppMonogram(app, size = tileSize)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(tileSize.dp)
                            .clip(RoundedCornerShape((tileSize * 0.3f).dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size((tileSize * 0.46f).dp),
                        )
                    }
                }
                Spacer(Modifier.width(Space.m))
                Column(modifier = Modifier.weight(1f)) {
                    if (!collapsed) {
                        Text(
                            text = overline,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    AnimatedContent(
                        targetState = title,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "nowPlayingTitle",
                    ) { text ->
                        Text(
                            text = text,
                            style = if (collapsed) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (connectionLabel != null) {
                    Text(
                        text = connectionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onPower != null) {
                    Spacer(Modifier.width(Space.s))
                    PebbleIconButton(
                        icon = Icons.Outlined.PowerSettingsNew,
                        contentDescription = "Power",
                        style = PebbleStyle.Danger,
                        size = if (collapsed) 40.dp else 48.dp,
                        onClick = {
                            onFeedback()
                            onPower()
                        },
                    )
                }
                if (onToggleCollapsed != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(start = Space.xs)
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleCollapsed),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = if (collapsed) "Expand" else "Collapse",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.rotate(chevronTurn),
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !collapsed && volume.reported && volume.max > 0) {
                var dragValue by remember { mutableStateOf<Float?>(null) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.s),
                    modifier = Modifier.padding(top = Space.m),
                ) {
                    PebbleIconButton(
                        icon = if (volume.isMuted) {
                            Icons.AutoMirrored.Outlined.VolumeOff
                        } else {
                            Icons.AutoMirrored.Outlined.VolumeUp
                        },
                        contentDescription = if (volume.isMuted) "Unmute" else "Mute",
                        size = 40.dp,
                        iconSize = 20.dp,
                        tint = if (volume.isMuted) MaterialTheme.colorScheme.error else null,
                        onClick = {
                            onFeedback()
                            client.sendKey(Remotemessage.RemoteKeyCode.KEYCODE_VOLUME_MUTE)
                        },
                    )
                    val trackColors = SliderDefaults.colors(
                        activeTrackColor = MaterialTheme.colorScheme.onSurface,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        thumbColor = MaterialTheme.colorScheme.onSurface,
                    )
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
                        colors = trackColors,
                        thumb = {
                            Box(
                                Modifier
                                    .size(22.dp)
                                    .shadow(6.dp, CircleShape)
                                    .background(Color.White, CircleShape),
                            )
                        },
                        track = { state ->
                            SliderDefaults.Track(
                                sliderState = state,
                                colors = trackColors,
                                thumbTrackGapSize = 0.dp,
                                drawStopIndicator = null,
                                modifier = Modifier.height(10.dp),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${(dragValue?.roundToInt() ?: volume.level)}",
                        fontFamily = Mono,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(32.dp),
                    )
                }
            }
        }
    }
}
