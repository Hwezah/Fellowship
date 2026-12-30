package com.fellowship.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.theme.*
import kotlin.math.roundToInt

val LocalSheetGradient = compositionLocalOf { false }

val SHEET_FACE: Color
    get() = if (Ink.isDark) Ink.surface else lerp(Ink.bg, Color.White, 0.9f)

object OpenSheets {
    var count by mutableIntStateOf(0)
}

@Composable
fun BottomSheet(
    title: String,
    onDismiss: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    tight: Boolean = false,
    rail: Color? = null,
    subtitle: String? = null,
    centerTitle: Boolean = false,
    contentPadding: Dp = 20.dp,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.8f).dp
    val dismissThresholdPx = with(density) { 110.dp.toPx() }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var visible by remember { mutableStateOf(false) }
    val showGradient = LocalSheetGradient.current

    DisposableEffect(Unit) {
        OpenSheets.count++
        visible = true
        onDispose { OpenSheets.count = (OpenSheets.count - 1).coerceAtLeast(0) }
    }

    BackHandler(onBack = onDismiss)

    val nestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && dragOffset > 0f) {
                    val consumed = available.y.coerceAtLeast(-dragOffset)
                    dragOffset += consumed
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f) {
                    dragOffset += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        dragOffset = (dragOffset + delta).coerceAtLeast(0f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim backdrop (0.55f black)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(Motion.spatial()) { it } + fadeIn(Motion.effects()),
            exit = slideOutVertically { it } + fadeOut(Motion.effects()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .offset { IntOffset(0, dragOffset.roundToInt()) }
                    .nestedScroll(nestedScroll)
                    .clip(shape)
                    .background(SHEET_FACE)
                    .then(
                        if (showGradient && Ink.isDark) {
                            Modifier.background(
                                Brush.verticalGradient(
                                    listOf(Ink.accent.copy(alpha = 0.14f), Color.Transparent)
                                )
                            )
                        } else Modifier
                    )
                    .grain()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            ) {
                // Grab handle + title act as swipe-to-dismiss header so body scrolls freely
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            state = dragState,
                            orientation = Orientation.Vertical,
                            onDragStopped = {
                                if (dragOffset > dismissThresholdPx) onDismiss()
                                else dragOffset = 0f
                            }
                        )
                ) {
                // Grab handle (36.dp x 4.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Ink.stroke)
                    )
                }

                if (title.isEmpty()) {
                    Spacer(Modifier.height(14.dp))
                } else {
                    val hasSide = trailing != null || leading != null || rail != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (tight) 11.dp else 20.dp,
                                end = if (tight) 11.dp else 14.dp,
                                top = 14.dp,
                                bottom = 8.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (leading != null) {
                            leading()
                            Spacer(Modifier.width(8.dp))
                        }
                        if (rail != null) {
                            Lc(icon = L.drawable.lucide_ic_asterisk, tint = rail, size = 28.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        val align = if (centerTitle || !hasSide) TextAlign.Center else TextAlign.Start
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = if (centerTitle || !hasSide) Alignment.CenterHorizontally else Alignment.Start
                        ) {
                            Text(
                                text = title,
                                style = Type.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = align
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = Type.meta.copy(color = Ink.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = align
                                )
                            }
                        }
                        if (trailing != null) {
                            Spacer(Modifier.width(8.dp))
                            trailing()
                        }
                    }
                }

                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = contentPadding)
                ) {
                    content()
                }
            }
        }
    }
}

data class Option<T>(
    val value: T,
    val label: String,
    val hint: String? = null,
    val tag: String? = null,
    @DrawableRes val icon: Int? = null,
    val iconTint: Color? = null
)

@Composable
fun <T> Sheet(
    title: String,
    options: List<Option<T>>,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    empty: String? = null,
    busy: Boolean = false,
    rail: Color? = null,
    header: (@Composable () -> Unit)? = null
) {
    BottomSheet(title = title, onDismiss = onDismiss, tight = true, rail = rail, contentPadding = 0.dp) {
        if (header != null) {
            Box(Modifier.padding(horizontal = 11.dp, vertical = 4.dp)) { header() }
        }
        when {
            busy && options.isEmpty() -> {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(40.dp), color = Ink.accent, strokeWidth = 3.dp)
                }
            }
            options.isEmpty() -> {
                Text(
                    text = empty ?: "Nothing here yet.",
                    style = Type.meta.copy(color = Ink.faint),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                    textAlign = TextAlign.Center
                )
            }
            else -> {
                Column() {
                    options.forEach { opt ->
                        val isSelected = selected != null && opt.value == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPick(opt.value)
                                    onDismiss()
                                }
                                .padding(horizontal = 11.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (opt.icon != null) {
                                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                                    Lc(icon = opt.icon, tint = opt.iconTint ?: if (isSelected) Ink.accent else Ink.muted, size = 20.dp)
                                }
                                Spacer(Modifier.width(10.dp))
                            } else {
                                // 8.dp solid Ink.accent dot when selected (never a checkmark tick)
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Ink.accent else Color.Transparent)
                                )
                                Spacer(Modifier.width(12.dp))
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = opt.label,
                                    style = Type.label.copy(
                                        color = if (isSelected) Ink.text else Ink.muted,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!opt.hint.isNullOrBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = opt.hint,
                                        style = Type.meta.copy(color = Ink.faint),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!opt.tag.isNullOrBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Ink.text.copy(alpha = 0.1f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(text = opt.tag, style = Type.overline.copy(color = Ink.text))
                                }
                            }
                        }
                    }
                    if (busy) {
                        Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Ink.accent, strokeWidth = 2.5.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SheetAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    hint: String? = null,
    tint: Color? = null,
    enabled: Boolean = true,
    horizontalPadding: Dp = 20.dp,
    trailing: (@Composable () -> Unit)? = null
) {
    val labelColor = tint ?: Ink.text
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Lc(icon = icon, tint = labelColor, size = 24.dp)
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = Type.label.copy(color = labelColor, fontWeight = FontWeight.Medium),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!hint.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = hint,
                    style = Type.meta.copy(color = Ink.faint),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun SheetToggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    hint: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                Lc(icon = icon, tint = Ink.text, size = 24.dp)
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = Type.label.copy(color = Ink.text, fontWeight = FontWeight.Medium),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!hint.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = hint,
                    style = Type.meta.copy(color = Ink.faint),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Toggle(checked = checked, onChange = onChange)
    }
}
