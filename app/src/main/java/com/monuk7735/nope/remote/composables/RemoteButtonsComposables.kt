package com.monuk7735.nope.remote.composables

import android.view.MotionEvent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.monuk7735.nope.remote.composables.utils.tapOrHold
import com.monuk7735.nope.remote.models.database.AndroidTvButtonDBModel
import com.monuk7735.nope.remote.models.database.RemoteButtonDBModel

fun formatButtonLabel(name: String): String = name.replace("_", " ").trim()

@ExperimentalComposeUiApi
@Composable
fun RemoteButtonSingleEditable(
    name: String,
    icon: ImageVector?,
    textIcon: String? = null,
    forceTextOnly: Boolean = false,
    offsetX: Float,
    offsetY: Float,
    layoutLimits: Rect,
    isInvalid: Boolean = false,
    onPosUpdate: (offsetX: Float, offsetY: Float) -> Unit,
    onRemove: () -> Unit,
) {
    var isDragging by remember { mutableStateOf(false) }
    var localOffSetX by remember { mutableStateOf(offsetX) }
    var localOffSetY by remember { mutableStateOf(offsetY) }
    var prevX by remember { mutableStateOf(0f) }
    var prevY by remember { mutableStateOf(0f) }

    LaunchedEffect(offsetX, offsetY) {
        if (!isDragging) {
            localOffSetX = offsetX
            localOffSetY = offsetY
        }
    }

    val size = 72.dp
    val sizeInFloat = LocalDensity.current.run { size.toPx() }

    val containerBgColor = if (isInvalid) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    val borderColor = if (isInvalid) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }

    val borderWidth = if (isInvalid) 2.dp else 1.dp

    val currentDisplayX = if (isDragging) localOffSetX else offsetX
    val currentDisplayY = if (isDragging) localOffSetY else offsetY

    Box(
        modifier =
        Modifier.offset(
            x = with(LocalDensity.current) { currentDisplayX.toDp() },
            y = with(LocalDensity.current) { currentDisplayY.toDp() },
        )
            .size(size)
            .padding(4.dp)
            .background(
                color = containerBgColor,
                shape = RoundedCornerShape(24.dp),
            )
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(24.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
            Modifier.fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors =
                        listOf(
                            MaterialTheme.colorScheme
                                .primary.copy(
                                    alpha = 0.10f,
                                ),
                            Color.Transparent,
                        ),
                    ),
                )
                .pointerInteropFilter { event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            isDragging = true
                            localOffSetX = offsetX
                            localOffSetY = offsetY
                            prevX = event.rawX
                            prevY = event.rawY
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.rawX - prevX
                            val dy = event.rawY - prevY

                            val nextX = localOffSetX + dx
                            val maxX = layoutLimits.right - sizeInFloat - layoutLimits.left
                            if (maxX > 0f) {
                                localOffSetX = nextX.coerceIn(0f, maxX)
                            }

                            val nextY = localOffSetY + dy
                            val maxY = layoutLimits.bottom - sizeInFloat - layoutLimits.top
                            if (maxY > 0f) {
                                localOffSetY = nextY.coerceIn(0f, maxY)
                            }

                            prevX = event.rawX
                            prevY = event.rawY
                        }
                        MotionEvent.ACTION_UP -> {
                            isDragging = false
                            val releasedX = localOffSetX
                            val releasedY = localOffSetY
                            localOffSetX = offsetX
                            localOffSetY = offsetY
                            onPosUpdate(releasedX, releasedY)
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            isDragging = false
                            localOffSetX = offsetX
                            localOffSetY = offsetY
                        }
                    }
                    return@pointerInteropFilter true
                },
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null && !forceTextOnly) {
                    Icon(
                        imageVector = icon,
                        contentDescription = name,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Text(
                        text = textIcon ?: formatButtonLabel(name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }

        Surface(
            modifier =
            Modifier.align(Alignment.TopStart)
                .offset(x = (-4).dp, y = (-4).dp)
                .size(24.dp)
                .clickable { onRemove() },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.error,
            shadowElevation = 4.dp,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove",
                modifier = Modifier.padding(6.dp),
                tint = MaterialTheme.colorScheme.onError,
            )
        }

        if (isInvalid) {
            Surface(
                modifier =
                Modifier.align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(22.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.error,
                shadowElevation = 4.dp,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Misaligned button",
                    modifier = Modifier.padding(3.dp),
                    tint = MaterialTheme.colorScheme.onError,
                )
            }
        }
    }
}

@Composable
fun RemoteButtonSingle(
    name: String,
    icon: ImageVector?,
    textIcon: String? = null,
    forceTextOnly: Boolean = false,
    offsetX: Float,
    offsetY: Float,
    containerColor: Color? = null,
    contentColor: Color? = null,
    onClick: () -> Unit,
    onHold: ((pressed: Boolean) -> Unit)? = null,
    size: Dp = 72.dp,
) {
    val isDanger = contentColor != null && contentColor == MaterialTheme.colorScheme.error
    Pebble(
        modifier = Modifier
            .offset(
                x = with(LocalDensity.current) { offsetX.toDp() },
                y = with(LocalDensity.current) { offsetY.toDp() },
            )
            .size(size)
            .padding(5.dp),
        shape = RoundedCornerShape(size * 0.34f),
        style = if (isDanger) PebbleStyle.Danger else PebbleStyle.Raised,
        onClick = onClick,
        onHold = onHold,
    ) {
        val tint = if (isDanger) {
            LocalContentColor.current
        } else {
            contentColor
                ?: LocalContentColor.current
        }
        if (icon != null && !forceTextOnly) {
            Icon(
                imageVector = icon,
                contentDescription = name,
                modifier = Modifier.size(size * 0.36f),
                tint = tint,
            )
        } else {
            val label = textIcon ?: formatButtonLabel(name)
            Text(
                text = label,
                style = if (label.length <=
                    3
                ) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.labelLarge
                },
                color = tint,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(4.dp),
            )
        }
    }
}

/** Key that opens a sheet (numbers, extra buttons): accent-tinted icon so it reads as "more". */
@Composable
private fun SheetTriggerKey(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Pebble(
        modifier = modifier.size(size).padding(5.dp),
        shape = RoundedCornerShape(size * 0.34f),
        onClick = onClick,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(size * 0.36f),
        )
    }
}

@ExperimentalMaterial3Api
@ExperimentalFoundationApi
@Composable
fun RemoteButtonExtra(
    extraButtons: List<RemoteButtonDBModel>?,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    onClick: (remoteButtonDBModel: RemoteButtonDBModel) -> Unit,
    onDelete: ((remoteButtonDBModel: RemoteButtonDBModel) -> Unit)? = null,
) {
    var dialogVisible by remember { mutableStateOf(false) }

    if (extraButtons?.isNotEmpty() == true) {
        val baseMod = if (offsetX != 0.dp || offsetY != 0.dp) {
            modifier.offset(x = offsetX, y = offsetY)
        } else {
            modifier
        }

        SheetTriggerKey(
            icon = Icons.Outlined.MoreVert,
            contentDescription = "Extras",
            size = size,
            modifier = baseMod,
            onClick = { dialogVisible = true },
        )
    }

    if (dialogVisible) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { dialogVisible = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier =
                Modifier.fillMaxWidth()
                    .padding(bottom = 32.dp),
            ) {
                Text(
                    text = "Extra Buttons",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(120.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(max = 400.dp),
                ) {
                    extraButtons?.let { buttons ->
                        items(buttons.size) { index ->
                            RemoteButtonOverflow(
                                remoteButtonModel = buttons[index],
                                onClick = {
                                    onClick(buttons[index])
                                },
                                onDelete = onDelete?.let { del ->
                                    { del(buttons[index]) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemoteButtonOverflow(
    modifier: Modifier = Modifier,
    remoteButtonModel: RemoteButtonDBModel,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    RemoteButtonOverflow(
        modifier = modifier,
        name = remoteButtonModel.name,
        onClick = onClick,
        onDelete = onDelete,
    )
}

@Composable
fun RemoteButtonOverflow(
    modifier: Modifier = Modifier,
    name: String,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors =
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 10.dp,
                vertical = 10.dp,
            ).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatButtonLabel(name),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@ExperimentalMaterial3Api
@ExperimentalFoundationApi
@Composable
fun RemoteButtonDigits(
    digitButtons: List<RemoteButtonDBModel>?,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    onClick: (remoteButtonDBModel: RemoteButtonDBModel) -> Unit,
) {
    var dialogVisible by remember { mutableStateOf(false) }

    if (digitButtons?.isNotEmpty() == true) {
        val baseMod = if (offsetX != 0.dp || offsetY != 0.dp) {
            modifier.offset(x = offsetX, y = offsetY)
        } else {
            modifier
        }

        SheetTriggerKey(
            icon = Icons.Outlined.Numbers,
            contentDescription = "Digits",
            size = size,
            modifier = baseMod,
            onClick = { dialogVisible = true },
        )
    }

    if (dialogVisible) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { dialogVisible = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Numbers",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier =
                    Modifier.widthIn(max = 300.dp)
                        .padding(bottom = 16.dp),
                ) {
                    digitButtons?.let { buttons ->
                        items(buttons.size - 1) { index ->
                            RemoteButtonSingle(
                                name = buttons[index + 1].name,
                                icon = buttons[index + 1].getIcon(),
                                textIcon =
                                buttons[index + 1]
                                    .getTextIcon(),
                                offsetX = 0f,
                                offsetY = 0f,
                                onClick = {
                                    onClick(buttons[index + 1])
                                },
                            )
                        }
                        item { }
                        item {
                            RemoteButtonSingle(
                                name = buttons[0].name,
                                icon = buttons[0].getIcon(),
                                textIcon = buttons[0].getTextIcon(),
                                offsetX = 0f,
                                offsetY = 0f,
                                onClick = { onClick(buttons[0]) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidTvButtonExtra(
    extraButtons: List<AndroidTvButtonDBModel>?,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    onClick: (AndroidTvButtonDBModel) -> Unit,
    onDelete: ((AndroidTvButtonDBModel) -> Unit)? = null,
) {
    var dialogVisible by remember { mutableStateOf(false) }

    if (extraButtons?.isNotEmpty() == true) {
        val baseMod = if (offsetX != 0.dp || offsetY != 0.dp) {
            modifier.offset(x = offsetX, y = offsetY)
        } else {
            modifier
        }

        SheetTriggerKey(
            icon = Icons.Outlined.MoreVert,
            contentDescription = "Extras",
            size = size,
            modifier = baseMod,
            onClick = { dialogVisible = true },
        )
    }

    if (dialogVisible) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { dialogVisible = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier =
                Modifier.fillMaxWidth()
                    .padding(bottom = 32.dp),
            ) {
                Text(
                    text = "Available Buttons",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(120.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(max = 400.dp),
                ) {
                    extraButtons?.let { buttons ->
                        items(buttons.size) { index ->
                            RemoteButtonOverflow(
                                name = buttons[index].name,
                                onClick = {
                                    dialogVisible = false
                                    onClick(buttons[index])
                                },
                                onDelete = onDelete?.let { del ->
                                    { del(buttons[index]) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidTvButtonDigits(
    digitButtons: List<AndroidTvButtonDBModel>?,
    offsetX: Dp = 0.dp,
    offsetY: Dp = 0.dp,
    size: Dp = 72.dp,
    modifier: Modifier = Modifier,
    onClick: (AndroidTvButtonDBModel) -> Unit,
) {
    var dialogVisible by remember { mutableStateOf(false) }

    if (digitButtons?.isNotEmpty() == true) {
        val baseMod = if (offsetX != 0.dp || offsetY != 0.dp) {
            modifier.offset(x = offsetX, y = offsetY)
        } else {
            modifier
        }

        SheetTriggerKey(
            icon = Icons.Outlined.Numbers,
            contentDescription = "Digits",
            size = size,
            modifier = baseMod,
            onClick = { dialogVisible = true },
        )
    }

    if (dialogVisible) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { dialogVisible = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Numbers",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier =
                    Modifier.widthIn(max = 300.dp)
                        .padding(bottom = 16.dp),
                ) {
                    digitButtons?.let { buttons ->
                        items(buttons.size - 1) { index ->
                            RemoteButtonSingle(
                                name = buttons[index + 1].name,
                                icon = buttons[index + 1].getIcon(),
                                textIcon = buttons[index + 1].getTextIcon(),
                                offsetX = 0f,
                                offsetY = 0f,
                                onClick = {
                                    onClick(buttons[index + 1])
                                },
                            )
                        }
                        item { }
                        item {
                            RemoteButtonSingle(
                                name = buttons[0].name,
                                icon = buttons[0].getIcon(),
                                textIcon = buttons[0].getTextIcon(),
                                offsetX = 0f,
                                offsetY = 0f,
                                onClick = { onClick(buttons[0]) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Volume rocker: one wide pebble, "−" on the left and "+" on the right with the speaker in the
 * middle. Horizontal so it sits in the thumb zone next to the other bottom keys.
 */
@Composable
fun RemoteVolumePill(
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PebbleBar(
        modifier = modifier
            .width(176.dp)
            .height(64.dp)
            .padding(4.dp),
    ) {
        PebbleSegment(onClick = onVolumeDown) {
            Icon(
                imageVector = Icons.Outlined.Remove,
                contentDescription = "Volume Down",
                modifier = Modifier.size(24.dp),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        PebbleSegment(onClick = onVolumeUp) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Volume Up",
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private enum class DPadPart { UP, DOWN, LEFT, RIGHT }

/**
 * Round D-pad: a raised ring with a glowing accent OK in the middle. The pressed direction
 * lights up as an arc on the ring, so you can feel where your thumb is without looking.
 */
@Composable
fun RemoteDPadCluster(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onCenter: () -> Unit,
    onCenterHold: ((pressed: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    onUpHold: ((pressed: Boolean) -> Unit)? = null,
    onDownHold: ((pressed: Boolean) -> Unit)? = null,
    onLeftHold: ((pressed: Boolean) -> Unit)? = null,
    onRightHold: ((pressed: Boolean) -> Unit)? = null,
) {
    val sources = remember { DPadPart.entries.associateWith { MutableInteractionSource() } }
    val upPressed by sources.getValue(DPadPart.UP).collectIsPressedAsState()
    val downPressed by sources.getValue(DPadPart.DOWN).collectIsPressedAsState()
    val leftPressed by sources.getValue(DPadPart.LEFT).collectIsPressedAsState()
    val rightPressed by sources.getValue(DPadPart.RIGHT).collectIsPressedAsState()
    val pressedPart = when {
        upPressed -> DPadPart.UP
        downPressed -> DPadPart.DOWN
        leftPressed -> DPadPart.LEFT
        rightPressed -> DPadPart.RIGHT
        else -> null
    }
    val glow by animateFloatAsState(if (pressedPart != null) 1f else 0f, label = "dpadGlow")
    var lastPart by remember { mutableStateOf(DPadPart.UP) }
    if (pressedPart != null) lastPart = pressedPart
    val accent = MaterialTheme.colorScheme.primary
    val groove = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val chevron = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)

    Pebble(
        modifier = modifier
            .size(size)
            .padding(6.dp),
        shape = CircleShape,
        elevation = 14.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val ringWidth = this.size.minDimension * 0.30f
                    val inset = ringWidth / 2
                    // Groove between the ring and OK.
                    drawCircle(
                        color = groove,
                        radius = this.size.minDimension * 0.5f - ringWidth,
                    )
                    if (glow > 0f) {
                        val start = when (lastPart) {
                            DPadPart.RIGHT -> -45f
                            DPadPart.DOWN -> 45f
                            DPadPart.LEFT -> 135f
                            DPadPart.UP -> 225f
                        }
                        drawArc(
                            brush = Brush.radialGradient(
                                listOf(
                                    accent.copy(alpha = 0.35f * glow),
                                    accent.copy(
                                        alpha =
                                        0.05f * glow,
                                    ),
                                ),
                                center = center,
                                radius = this.size.minDimension / 2,
                            ),
                            startAngle = start,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = androidx.compose.ui.geometry.Size(
                                this.size.width - ringWidth,
                                this.size.height - ringWidth,
                            ),
                            style = Stroke(width = ringWidth),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val part = size * 0.34f

            @Composable
            fun Arrow(
                which: DPadPart,
                align: Alignment,
                icon: ImageVector,
                label: String,
                onTap: () -> Unit,
                onHold: ((Boolean) -> Unit)?,
            ) {
                val vertical = which == DPadPart.UP || which == DPadPart.DOWN
                Box(
                    modifier = Modifier
                        .align(align)
                        .then(
                            if (vertical) {
                                Modifier.fillMaxWidth(0.42f).height(part)
                            } else {
                                Modifier.fillMaxHeight(0.42f).width(part)
                            },
                        )
                        .clip(RoundedCornerShape(part / 2))
                        .tapOrHold(
                            onTap = onTap,
                            onHold = onHold,
                            interactionSource = sources.getValue(which),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (pressedPart == which) accent else chevron,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Arrow(
                DPadPart.UP,
                Alignment.TopCenter,
                Icons.Outlined.KeyboardArrowUp,
                "Up",
                onUp,
                onUpHold,
            )
            Arrow(
                DPadPart.DOWN,
                Alignment.BottomCenter,
                Icons.Outlined.KeyboardArrowDown,
                "Down",
                onDown,
                onDownHold,
            )
            Arrow(
                DPadPart.LEFT,
                Alignment.CenterStart,
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                "Left",
                onLeft,
                onLeftHold,
            )
            Arrow(
                DPadPart.RIGHT,
                Alignment.CenterEnd,
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                "Right",
                onRight,
                onRightHold,
            )

            // OK: the accent orb (the one strong colour on the remote).
            Pebble(
                modifier = Modifier.size(size * 0.36f),
                shape = CircleShape,
                style = PebbleStyle.Accent,
                elevation = 16.dp,
                onClick = onCenter,
                onHold = onCenterHold,
            ) {
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * Back · Home · Menu as round keys, evenly spaced under the D-pad. [middle] (e.g. the voice
 * mic) goes between Home and Menu, right under the thumb.
 */
@Composable
fun RemoteSystemButtonsRow(
    onBack: () -> Unit,
    onHome: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    onBackHold: ((pressed: Boolean) -> Unit)? = null,
    onHomeHold: ((pressed: Boolean) -> Unit)? = null,
    middle: (@Composable () -> Unit)? = null,
) {
    @Composable
    fun Key(icon: ImageVector, label: String, onTap: () -> Unit, onHold: ((Boolean) -> Unit)?) {
        Pebble(
            modifier = Modifier.size(60.dp),
            shape = CircleShape,
            onClick = onTap,
            onHold = onHold,
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(24.dp))
        }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Key(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack, onBackHold)
        Key(Icons.Outlined.Home, "Home", onHome, onHomeHold)
        middle?.invoke()
        Key(Icons.Outlined.Menu, "Menu", onMenu, null)
    }
}

/** Joined pill with media transport keys: Previous | Play/Pause | Next. */
@Composable
fun RemoteMediaRow(
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PebbleBar(modifier = modifier.height(52.dp), style = PebbleStyle.Ghost) {
        PebbleSegment(onClick = onPrevious) {
            Icon(
                Icons.Outlined.SkipPrevious,
                contentDescription = "Previous",
                modifier = Modifier.size(22.dp),
            )
        }
        PebbleSegment(onClick = onPlayPause) {
            Icon(
                Icons.Outlined.PlayArrow,
                contentDescription = "Play / Pause",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        PebbleSegment(onClick = onNext) {
            Icon(
                Icons.Outlined.SkipNext,
                contentDescription = "Next",
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
