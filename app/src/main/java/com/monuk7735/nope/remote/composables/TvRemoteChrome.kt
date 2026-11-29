package com.monuk7735.nope.remote.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.androidtv.protocol.AndroidTvClient
import com.monuk7735.nope.remote.ui.theme.LiveGreen
import com.monuk7735.nope.remote.ui.theme.Mono

/** Transparent top bar that floats over the aurora: back key, title + status line, actions. */
@Composable
fun RemoteTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    status: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = Space.m, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PebbleIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
        )
        Spacer(Modifier.width(Space.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            status()
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Space.s),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

/** "● Connected" / "Connecting…" / "Offline · Tap to reconnect" under the TV's name. */
@Composable
fun ConnectionStatusLine(state: AndroidTvClient.ConnectionState, onReconnect: () -> Unit) {
    AnimatedContent(
        targetState = when (state) {
            is AndroidTvClient.ConnectionState.Connected -> 0
            is AndroidTvClient.ConnectionState.Connecting -> 1
            else -> 2
        },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "connectionStatus",
    ) { kind ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (kind == 2) {
                Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onReconnect)
            } else {
                Modifier
            },
        ) {
            when (kind) {
                0 -> {
                    LiveDot(size = 6.dp)
                    Text(
                        "Connected",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiveGreen,
                    )
                }
                1 -> {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(10.dp),
                        strokeWidth = 1.5.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Connecting…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    LiveDot(size = 6.dp, color = MaterialTheme.colorScheme.error, pulsing = false)
                    Text(
                        "Offline · Tap to reconnect",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

enum class OrbTone { Searching, Error, Idle }

/**
 * Icon in a glowing orb. While [tone] is Searching, rings ripple outwards (like a signal
 * looking for the TV), turning a wait into something that feels alive.
 */
@Composable
fun SignalOrb(icon: ImageVector, tone: OrbTone, modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val color = when (tone) {
        OrbTone.Error -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val transition = rememberInfiniteTransition(label = "orb")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "wave",
    )
    val breathe by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "breathe",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2f)
            .drawBehind {
                val core = size.toPx() / 2
                if (tone == OrbTone.Searching) {
                    repeat(3) { i ->
                        val p = (wave + i / 3f) % 1f
                        drawCircle(
                            color = color.copy(alpha = 0.35f * (1f - p)),
                            radius = core + (this.size.minDimension / 2 - core) * p,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
                drawCircle(
                    color.copy(alpha = 0.10f),
                    radius =
                    core * 1.35f * (if (tone == OrbTone.Searching) breathe else 1f),
                )
            },
    ) {
        Pebble(
            modifier = Modifier.size(size),
            shape = CircleShape,
            style = if (tone == OrbTone.Error) PebbleStyle.Danger else PebbleStyle.Raised,
            elevation = 16.dp,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(size * 0.42f),
            )
        }
    }
}

/** Centered state screen: orb, headline, supporting copy, then actions in the thumb zone. */
@Composable
fun StateMessage(
    orb: @Composable () -> Unit,
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier.padding(horizontal = Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        orb()
        Spacer(Modifier.height(Space.l))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = titleColor,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Spacer(Modifier.height(Space.s))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
        Spacer(Modifier.height(Space.xxl))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s),
            modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
            content = actions,
        )
    }
}

/**
 * Six boxes for the TV's pairing code. Typing fills them left to right; the active box glows.
 * A real (invisible) text field underneath keeps the system keyboard, paste and autofill working.
 */
@Composable
fun PairingCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    BasicTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(input.filter { it.isLetterOrDigit() }.take(length).uppercase())
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
            autoCorrectEnabled = false,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
        modifier = modifier.focusRequester(focus),
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                repeat(length) { i ->
                    val char = value.getOrNull(i)
                    val active = i == value.length
                    val borderColor = when {
                        isError -> MaterialTheme.colorScheme.error
                        active -> MaterialTheme.colorScheme.primary
                        char != null -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 40.dp, height = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            .border(
                                if (active ||
                                    isError
                                ) {
                                    2.dp
                                } else {
                                    1.dp
                                },
                                borderColor,
                                RoundedCornerShape(14.dp),
                            ),
                    ) {
                        Text(
                            text = char?.toString() ?: "",
                            fontFamily = Mono,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
    )
}
