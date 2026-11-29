package com.monuk7735.nope.remote.composables

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.composables.utils.tapOrHold
import com.monuk7735.nope.remote.ui.theme.Ink0
import com.monuk7735.nope.remote.ui.theme.Ink3
import com.monuk7735.nope.remote.ui.theme.Ink4
import com.monuk7735.nope.remote.ui.theme.Ink5
import com.monuk7735.nope.remote.ui.theme.LiveGreen
import com.monuk7735.nope.remote.ui.theme.LocalDarkTheme
import com.monuk7735.nope.remote.ui.theme.Porcelain0
import com.monuk7735.nope.remote.ui.theme.Porcelain2

/*
 * Design kit for the "Midnight" redesign.
 *
 * Everything you press is a *pebble*: a softly raised, rounded key with a faint light edge on
 * top (an inner highlight), a shadow tinted to the background rather than grey, and a quick
 * squish when pressed. Accent pebbles (OK, primary actions) glow in the accent colour.
 */

/** Spacing scale (8-point grid, 4 for tight pairs). */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

enum class PebbleStyle {
    /** Neutral raised key. */
    Raised,

    /** Filled with the accent colour and glowing (OK, primary actions). */
    Accent,

    /** Flat, translucent (secondary actions on cards and bars). */
    Ghost,

    /** Coral, for power and destructive actions. */
    Danger,
}

@Composable
private fun pebbleFill(style: PebbleStyle, pressed: Boolean): Brush {
    val dark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    return when (style) {
        PebbleStyle.Raised -> if (dark) {
            Brush.verticalGradient(
                listOf(
                    if (pressed) Ink4 else Ink5,
                    if (pressed) Ink3 else Ink4,
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    if (pressed) Porcelain2 else Porcelain0,
                    if (pressed) scheme.surfaceContainerHigh else Porcelain2,
                ),
            )
        }
        PebbleStyle.Accent -> Brush.linearGradient(
            listOf(
                lerp(scheme.primary, Color.White, if (pressed) 0.05f else 0.18f),
                lerp(scheme.primary, Color.Black, if (pressed) 0.22f else 0.08f),
            ),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
        PebbleStyle.Danger -> Brush.verticalGradient(
            listOf(
                scheme.error.copy(alpha = if (pressed) 0.28f else 0.18f),
                scheme.error.copy(alpha = if (pressed) 0.22f else 0.12f),
            ),
        )
        PebbleStyle.Ghost -> Brush.verticalGradient(
            listOf(
                scheme.onSurface.copy(alpha = if (pressed) 0.12f else 0.06f),
                scheme.onSurface.copy(alpha = if (pressed) 0.10f else 0.04f),
            ),
        )
    }
}

/** Content colour that goes with a [PebbleStyle]. */
@Composable
fun pebbleContentColor(style: PebbleStyle): Color = when (style) {
    PebbleStyle.Raised -> MaterialTheme.colorScheme.onSurface
    PebbleStyle.Accent -> MaterialTheme.colorScheme.onPrimary
    PebbleStyle.Ghost -> MaterialTheme.colorScheme.onSurface
    PebbleStyle.Danger -> MaterialTheme.colorScheme.error
}

/** The light top edge that makes a key look raised (the "inner white shadow"). */
@Composable
private fun pebbleEdge(style: PebbleStyle): Brush {
    val dark = LocalDarkTheme.current
    val top = when (style) {
        PebbleStyle.Accent -> Color.White.copy(alpha = 0.35f)
        PebbleStyle.Danger -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        else -> if (dark) Color.White.copy(alpha = 0.10f) else Color.White
    }
    val bottom = when (style) {
        PebbleStyle.Accent -> Color.Transparent
        PebbleStyle.Danger -> MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
        else -> if (dark) Color.White.copy(alpha = 0.02f) else Color.Black.copy(alpha = 0.05f)
    }
    return Brush.verticalGradient(listOf(top, bottom))
}

/**
 * A pressable key. Taps call [onClick]; with [onHold], holding sends a long press (see tapOrHold).
 * The key squishes slightly while pressed and its shadow is tinted (never flat grey).
 */
@Composable
fun Pebble(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    style: PebbleStyle = PebbleStyle.Raised,
    elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    onHold: ((pressed: Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh,
        ),
        label = "pebbleScale",
    )
    val dark = LocalDarkTheme.current
    val shadowColor = when (style) {
        PebbleStyle.Accent -> MaterialTheme.colorScheme.primary
        PebbleStyle.Danger -> MaterialTheme.colorScheme.error
        else -> if (dark) Ink0 else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    }
    val effectiveElevation = when (style) {
        PebbleStyle.Ghost, PebbleStyle.Danger -> 0.dp
        else -> if (pressed) elevation / 3 else elevation
    }
    val clickable = if (onClick != null && enabled) {
        Modifier.tapOrHold(onTap = onClick, onHold = onHold, interactionSource = source)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = effectiveElevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
            .background(pebbleFill(style, pressed))
            .border(1.dp, pebbleEdge(style), shape)
            .then(clickable),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides
                pebbleContentColor(style).copy(alpha = if (enabled) 1f else 0.38f),
        ) {
            content()
        }
    }
}

/** Round icon pebble (44dp+ tap target), e.g. for top-bar actions. */
@Composable
fun PebbleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PebbleStyle = PebbleStyle.Ghost,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    Pebble(
        modifier = modifier.size(size),
        shape = CircleShape,
        style = style,
        elevation = 4.dp,
        onClick = onClick,
        enabled = enabled,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: LocalContentColor.current,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Accent call-to-action pill. */
@Composable
fun PrimaryPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: PebbleStyle = PebbleStyle.Accent,
    enabled: Boolean = true,
) {
    Pebble(
        modifier = modifier.padding(vertical = Space.xs),
        shape = CircleShape,
        style = style,
        elevation = 10.dp,
        onClick = onClick,
        enabled = enabled,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Space.xl, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(Space.s))
            }
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A horizontal group of keys joined into one pebble, split by hairlines. */
@Composable
fun PebbleBar(
    modifier: Modifier = Modifier,
    style: PebbleStyle = PebbleStyle.Raised,
    content: @Composable RowScope.() -> Unit,
) {
    Pebble(modifier = modifier, shape = CircleShape, style = style) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** A tappable segment inside a [PebbleBar] (ripple + long-press, no extra background). */
@Composable
fun RowScope.PebbleSegment(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onHold: ((pressed: Boolean) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val highlight by animateColorAsState(
        if (pressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
        label = "segment",
    )
    Box(
        modifier = modifier
            .weight(1f)
            .fillMaxSize()
            .background(highlight)
            .tapOrHold(onTap = onClick, onHold = onHold, interactionSource = source),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** Thin divider between [PebbleSegment]s. */
@Composable
fun PebbleHairline(vertical: Boolean = true) {
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Box(
        modifier = if (vertical) {
            Modifier
                .width(1.dp)
                .fillMaxHeight(0.4f)
                .background(color)
        } else {
            Modifier
                .fillMaxWidth(0.4f)
                .height(1.dp)
                .background(color)
        },
    )
}

/**
 * Ambient background: two soft glows on the base colour. [tint] (e.g. the brand colour of the
 * app playing on the TV) drifts in smoothly, so the remote quietly takes on what you're watching.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalDarkTheme.current
    val base = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val glowA by animateColorAsState(
        targetValue = (tint ?: primary).copy(alpha = if (dark) 0.22f else 0.12f),
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "auroraA",
    )
    val glowB = MaterialTheme.colorScheme.secondary.copy(alpha = if (dark) 0.07f else 0.05f)
    Box(
        modifier = modifier
            .background(base)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glowA, Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.02f),
                        radius = size.maxDimension * 0.6f,
                    ),
                    radius = size.maxDimension * 0.6f,
                    center = Offset(size.width * 0.15f, size.height * 0.02f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glowB, Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.9f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.95f, size.height * 0.9f),
                )
            },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground,
        ) {
            content()
        }
    }
}

/** Small dot that breathes while something is live (connected TV, listening mic). */
@Composable
fun LiveDot(
    modifier: Modifier = Modifier,
    color: Color = LiveGreen,
    pulsing: Boolean = true,
    size: Dp = 8.dp,
) {
    val transition = rememberInfiniteTransition(label = "liveDot")
    val halo by transition.animateFloat(
        initialValue = 1f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(
            tween(1400, easing = FastOutSlowInEasing),
            RepeatMode.Restart,
        ),
        label = "halo",
    )
    Box(
        modifier = modifier
            .size(size * 2.4f)
            .drawBehind {
                val r = size.toPx() / 2
                if (pulsing) {
                    val progress = (halo - 1f) / 1.4f
                    drawCircle(color.copy(alpha = 0.35f * (1f - progress)), radius = r * halo)
                }
                drawCircle(color, radius = r)
            },
    )
}

/** Overline-style section header with an optional trailing action. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Space.l, bottom = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = MaterialTheme.typography.labelMedium.letterSpacing * 4,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** Flat card used for grouped content (settings groups, info cards). */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val top = tint?.copy(alpha = if (dark) 0.22f else 0.14f) ?: scheme.surfaceContainerLow
    val bottom = scheme.surfaceContainerLow
    Box(
        modifier = modifier
            .shadow(
                elevation = if (dark) 0.dp else 8.dp,
                shape = shape,
                ambientColor = scheme.primary.copy(alpha = 0.25f),
                spotColor = scheme.primary.copy(alpha = 0.25f),
            )
            .clip(shape)
            .background(
                if (tint != null) {
                    Brush.linearGradient(listOf(top.compositeOver(bottom), bottom))
                } else {
                    Brush.verticalGradient(listOf(bottom, bottom))
                },
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        if (dark) Color.White.copy(alpha = 0.08f) else Color.White,
                        if (dark) {
                            Color.White.copy(
                                alpha = 0.02f,
                            )
                        } else {
                            scheme.outlineVariant.copy(alpha = 0.6f)
                        },
                    ),
                ),
                shape,
            ),
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
            content()
        }
    }
}

/** Uppercase status chip ("Saved", "Live", ...). */
@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    leading: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}
