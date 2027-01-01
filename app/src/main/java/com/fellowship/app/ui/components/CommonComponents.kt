package com.fellowship.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.ui.theme.*
import com.fellowship.app.update.UpdateInfo

enum class NavTab {
    HOME,
    LIBRARY,
    BIBLE,
    GIVE,
    SEARCH,
    MESSAGES
}

@Composable
fun Lc(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    tint: Color = Ink.text,
    size: Dp = 20.dp
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tint
    )
}

@Composable
fun Tap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, Motion.press(), label = "tapScale")
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        content = content
    )
}

/**
 * Animated 3 colored stripes button (coral, amber, emerald) for Settings — kept as Fellowship's signature nav icon.
 */
@Composable
fun ColoredStripesButton(
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(if (isOpen) 90f else 0f, Motion.spatial(), label = "stripesRot")
    val spread by animateDpAsState(if (isOpen) 8.dp else 5.dp, Motion.spatial(), label = "stripesSpread")
    val length by animateDpAsState(if (isOpen) 26.dp else 24.dp, Motion.spatial(), label = "stripesLen")

    val colors = listOf(
        Color(0xFFFF4B6E), // Coral / Red
        Color(0xFFFFB800), // Amber / Gold
        Color(0xFF00C896)  // Emerald / Teal
    )

    Tap(onClick = onClick, shape = CircleShape, modifier = modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotation },
            contentAlignment = Alignment.Center
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(spread),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                colors.forEach { barColor ->
                    Box(
                        modifier = Modifier
                            .width(length)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(barColor)
                    )
                }
            }
        }
    }
}


@Composable
fun ColoredDotsButton(
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(if (isOpen) 90f else 0f, Motion.spatial(), label = "dotsRot")
    val spread by animateDpAsState(if (isOpen) 7.dp else 5.dp, Motion.spatial(), label = "dotsSpread")
    val size by animateDpAsState(if (isOpen) 7.5.dp else 6.5.dp, Motion.spatial(), label = "dotsSize")

    val colors = listOf(
        Color(0xFFFF4B6E), // Coral / Red
        Color(0xFFFFB800), // Amber / Gold
        Color(0xFF00C896)  // Emerald / Teal
    )

    Tap(onClick = onClick, shape = CircleShape, modifier = modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = rotation },
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spread),
                verticalAlignment = Alignment.CenterVertically
            ) {
                colors.forEach { dotColor ->
                    Box(
                        modifier = Modifier
                            .size(size)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
fun BareInput(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Search,
    onFocus: (Boolean) -> Unit = {},
    onSubmit: () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val blink = rememberInfiniteTransition(label = "cursor")
    val cursorAlpha by blink.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            tween(530, easing = { if (it < 0.5f) 0f else 1f }),
            RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!focused) {
                    Box(
                        Modifier
                            .width(2.dp)
                            .height(20.dp)
                            .graphicsLayer { alpha = cursorAlpha }
                            .background(Ink.download)
                    )
                }
                Text(
                    text = placeholder,
                    modifier = Modifier.padding(start = if (focused) 2.dp else 6.dp),
                    style = Type.label.copy(color = Ink.faint, fontSize = 15.sp),
                    maxLines = 1
                )
            }
        }
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            textStyle = Type.label.copy(
                color = Ink.text,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
            ),
            cursorBrush = SolidColor(Ink.download),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onAny = { onSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
        )
    }
}

/**
 * WatchHub standard 48.dp borderless input field (used for URLs, account forms, and text entry).
 */
@Composable
private fun watchHubFieldBg(): Color = when {
    !Ink.isDark -> Ink.text.copy(alpha = 0.05f)
    Ink.isAmoled -> Ink.text.copy(alpha = 0.03f)
    else -> Ink.text.copy(alpha = 0.05f)
}

/**
 * Fellowship Field: 48.dp default (matches red Continue button); 58.dp full pill for search.
 */
@Composable
fun Field(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    @DrawableRes leading: Int? = null,
    height: Dp = 48.dp,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onSubmit: () -> Unit = {}
) {
    val isSearch = leading == L.drawable.lucide_ic_search || leading == R.drawable.ic_search_thin
    val boxH = if (isSearch && height < 58.dp) 58.dp else height
    val boxShape = if (isSearch) RoundedCornerShape(50) else RoundedCornerShape(12.dp)
    val hPad = if (isSearch) 18.dp else 14.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(boxH)
            .clip(boxShape)
            .background(watchHubFieldBg())
            .padding(horizontal = hPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Lc(icon = leading, tint = Ink.faint, size = if (isSearch) 25.dp else 18.dp)
            Spacer(Modifier.width(if (isSearch) 12.dp else 10.dp))
        }
        BareInput(
            value = value,
            onValue = onValue,
            placeholder = placeholder,
            modifier = Modifier.weight(1f),
            keyboardType = keyboardType,
            imeAction = imeAction,
            onSubmit = onSubmit
        )
        if (value.isNotEmpty()) {
            Tap(onClick = { onValue("") }, shape = CircleShape, modifier = Modifier.size(28.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Lc(icon = L.drawable.lucide_ic_x, tint = Ink.muted, size = 20.dp)
                }
            }
        }
    }
}

/**
 * Exact WatchHub SearchPill: 58.dp height, full pill shape, 18.dp horizontal padding, subtle fill.
 */
@Composable
fun SearchPill(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSubmit: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(50))
            .background(watchHubFieldBg())
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Lc(icon = R.drawable.ic_search_thin, tint = Ink.faint, size = 25.dp)
        Spacer(Modifier.width(12.dp))
        BareInput(
            value = value,
            onValue = onValue,
            placeholder = placeholder,
            modifier = Modifier.weight(1f),
            onSubmit = onSubmit
        )
        if (value.isNotEmpty()) {
            Tap(onClick = { onValue("") }, shape = CircleShape, modifier = Modifier.size(28.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Lc(icon = L.drawable.lucide_ic_x, tint = Ink.muted, size = 20.dp)
                }
            }
        }
    }
}

/**
 * WatchHub's signature pipe-separated Settings choice row (• Selected | Unselected).
 */
@Composable
fun BarChoices(
    options: List<String>,
    selectedIndex: Int,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val scroll = options.size > 5
    val barMod = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.42f }.then(if (enabled && options.size > 1) Modifier.swipeTabs(selectedIndex, options.size, onPick) else Modifier)
    Row(
        modifier = if (scroll) {
            barMod.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
        } else {
            barMod.fillMaxWidth().padding(vertical = 4.dp)
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (scroll) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween
    ) {
        options.forEachIndexed { idx, label ->
            val on = idx == selectedIndex
            Tap(
                onClick = { if (enabled) onPick(idx) },
                shape = RoundedCornerShape(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (on) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Ink.text)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = label,
                        style = Type.meta.copy(
                            color = if (on) Ink.text else Ink.muted,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp
                        ),
                        maxLines = 1
                    )
                }
            }
            if (idx < options.lastIndex) {
                val pipeColor = if (idx % 2 == 0) Ink.accent else Ink.download
                Box(
                    Modifier
                        .width(2.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pipeColor.copy(alpha = 0.88f))
                )
            }
        }
    }
}


/**
 * Makes any tab row or screen container swappable left and right by horizontal swipe.
 */
fun Modifier.swipeTabs(
    currentIndex: Int,
    tabCount: Int,
    onSelect: (Int) -> Unit
): Modifier = this.pointerInput(currentIndex, tabCount) {
    var totalDrag = 0f
    detectHorizontalDragGestures(
        onDragStart = { totalDrag = 0f },
        onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
        onDragEnd = {
            if (totalDrag < -90f && currentIndex < tabCount - 1) {
                onSelect(currentIndex + 1)
            } else if (totalDrag > 90f && currentIndex > 0) {
                onSelect(currentIndex - 1)
            }
            totalDrag = 0f
        }
    )
}

/**
 * WatchHub's crisp 28.dp green circular download progress ring (no outer halo).
 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    strokeWidth: Dp = 3.dp,
    color: Color = Ink.download
) {
    val pct = progress.coerceIn(0f, 1f)
    Canvas(modifier.size(size)) {
        val stroke = strokeWidth.toPx()
        drawCircle(
            color = Color.White.copy(alpha = if (Ink.isDark) 0.14f else 0.22f),
            style = Stroke(width = stroke)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * pct,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun Toggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    // Exact WatchHub Toggle dimensions: 34 × 20 dp track, 14 dp thumb, 3 dp padding.
    val accentLuma = 0.299f * Ink.accent.red + 0.587f * Ink.accent.green + 0.114f * Ink.accent.blue
    val whiteAccent = checked && accentLuma > 0.7f
    val trackColor by animateColorAsState(
        targetValue = when {
            whiteAccent -> Color(0xFF1A1A1A)
            checked -> Ink.accent
            Ink.isDark -> Ink.text.copy(alpha = 0.18f)
            else -> Color.Black
        },
        animationSpec = Motion.effects(),
        label = "toggleTrack"
    )
    val travel by animateDpAsState(
        targetValue = if (checked) 14.dp else 0.dp,
        animationSpec = Motion.spatial(),
        label = "toggleKnob"
    )
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 20.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable { onChange(!checked) }
            .padding(3.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = travel)
                .size(14.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
/**
 * Sleek WatchHub-style updater strip: subtle neutral surface (no gimmicky red slab),
 * plain white download icon, live downloading/ready states, and crisp Mono action pill.
 */
fun UpdateBanner(
    info: UpdateInfo,
    isDownloading: Boolean = false,
    isReady: Boolean = false,
    progress: Float = 0f,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.surface2).grain()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
        Lc(icon = R.drawable.ic_download, tint = if (isReady) Ink.download else Ink.text, size = 23.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    isReady -> "Update ready to install"
                    isDownloading -> "Downloading update…"
                    else -> "Update available"
                },
                style = Type.label.copy(color = Ink.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                maxLines = 1
            )
            val baseLabel = if (info.buildNumber > 0) "Build #${info.buildNumber}" else info.releaseName
            val pctLabel = if (isDownloading && progress > 0f) " · ${(progress * 100).toInt()}%" else ""
            Text(
                text = baseLabel + pctLabel,
                style = Type.meta.copy(color = Ink.muted, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (!isDownloading) {
            Tap(onClick = onUpdateClick, shape = RoundedCornerShape(50)) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .background(Ink.monoSelectedBg)
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isReady) "Install" else "Update",
                        style = Type.meta.copy(
                            color = Ink.monoSelectedFg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        Tap(onClick = onDismiss, shape = CircleShape, modifier = Modifier.size(28.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Lc(icon = L.drawable.lucide_ic_x, tint = Ink.muted, size = 19.dp)
            }
        }
        }
        if (isDownloading) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Ink.surface)
            ) {
                val fillFraction = if (progress > 0f) progress.coerceIn(0.03f, 1f) else 0.12f
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fillFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(Ink.download)
                )
            }
        }
    }
}

@Composable
fun VideoThumbnailCard(
    @DrawableRes thumbnailRes: Int,
    modifier: Modifier = Modifier,
    duration: String? = null,
    playButtonSize: Dp = 56.dp,
    cornerRadius: Dp = 10.dp,
    progress: Float = 0f,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = thumbnailRes),
            contentDescription = "Message video thumbnail",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.16f))
        )
        // Borderless WatchHub-style play button (no white outline ring).
        Box(
            modifier = Modifier
                .size(playButtonSize)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Lc(icon = L.drawable.lucide_ic_play, tint = Color.White, size = playButtonSize * 0.48f)
        }
        if (!duration.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = duration,
                    style = Type.meta.copy(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                )
            }
        }
        // WatchHub Batch 17 raised 98%-width rounded watch progress bar inside the thumbnail.
        if (progress > 0.02f && progress < 0.98f) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (cornerRadius >= 10.dp) 7.dp else 4.dp)
                    .fillMaxWidth(0.98f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.30f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(Ink.accent)
                )
            }
        }
    }
}

internal val NAV_DARK = Color(0xFF0E0E0E)

/**
 * Fellowship bottom nav rebuilt with WatchHub's exact visual system:
 * - No drop-shadow halo or outline borders
 * - Frosted / Glass / Gradient surface
 * - Frosted Grey / Subtle / Accent / Mono active pill
 * - Accent / White active icon tint
 * - Keeps Fellowship's exact nav icons (`lucide_ic_house`, `lucide_ic_library`, `lucide_ic_plus`, `ic_bible_flat`, `ColoredStripesButton`).
 */
@Composable
fun FellowshipBottomNav(
    settings: AppSettings,
    selectedTab: NavTab,
    isSettingsOpen: Boolean,
    onSelectTab: (NavTab) -> Unit,
    onOpenUpload: () -> Unit,
    onToggleSettings: () -> Unit,
    showUpload: Boolean = true
) {
    val activeStyle = settings.navActiveStyle
    val glassStyle = settings.navGlassStyle
    val isGlass = glassStyle == NavGlassStyle.GLASS
    val isGradient = glassStyle == NavGlassStyle.GRADIENT

    val baseFace = when {
        activeStyle == NavActiveStyle.FROSTED_GREY && Ink.isAmoled -> Color(0xFF0F0F0F)
        activeStyle == NavActiveStyle.FROSTED_GREY && Ink.isDark -> Color(0xFF171717)
        Ink.isAmoled -> Color(0xFF0A0A0A)
        Ink.isDark -> NAV_DARK
        else -> Ink.surface2
    }
    val barFace = when {
        isGlass -> baseFace.copy(alpha = if (Ink.isDark) 0.56f else 0.44f)
        else -> baseFace
    }

    val activeFill = when (activeStyle) {
        NavActiveStyle.MONO -> if (Ink.isDark) Color.White else Color.Black
        NavActiveStyle.ACCENT -> if (isGlass) Ink.accent.copy(alpha = 0.78f) else Ink.accent
        NavActiveStyle.SUBTLE -> if (Ink.isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.045f)
        NavActiveStyle.FROSTED_GREY -> when {
            isGlass -> if (Ink.isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.10f)
            Ink.isAmoled -> Color(0xFF242424)
            Ink.isDark -> Color(0xFF2C2C2C)
            else -> Ink.surface
        }
    }

    val activeTint = when {
        activeStyle == NavActiveStyle.ACCENT -> Ink.onAccent
        activeStyle == NavActiveStyle.MONO -> if (Ink.isDark) Color.Black else Color.White
        settings.navActiveIcon == NavActiveIcon.ACCENT -> Ink.accent
        else -> Ink.text
    }

    val applyGrain = activeStyle == NavActiveStyle.FROSTED_GREY && !isGlass && !isGradient

    val activeHome = !isSettingsOpen && selectedTab == NavTab.HOME
    val activeLib = !isSettingsOpen && (selectedTab == NavTab.LIBRARY || selectedTab == NavTab.MESSAGES)
    val activeBible = !isSettingsOpen && selectedTab == NavTab.BIBLE
    val activeGive = !isSettingsOpen && selectedTab == NavTab.GIVE

    when {
        isGradient -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Ink.bg.copy(alpha = 0.92f))))
                    .navigationBarsPadding()
                    .padding(top = 18.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavIconSlot(activeHome, R.drawable.ic_home_church, Color.Transparent, activeTint, false, big = true) { onSelectTab(NavTab.HOME) }
                    NavIconSlot(activeLib, L.drawable.lucide_ic_library, Color.Transparent, activeTint, false, big = true) { onSelectTab(NavTab.LIBRARY) }
                    if (showUpload) NavIconSlot(false, L.drawable.lucide_ic_plus, Color.Transparent, activeTint, false, big = true) { onOpenUpload() }
                    NavIconSlot(activeBible, R.drawable.ic_bible_flat, Color.Transparent, activeTint, false, big = true) { onSelectTab(NavTab.BIBLE) }
                    if (!showUpload) NavIconSlot(activeGive, R.drawable.ic_give_heart, Color.Transparent, activeTint, false, big = true) { onSelectTab(NavTab.GIVE) }
                    ColoredStripesButton(isOpen = isSettingsOpen, onClick = onToggleSettings)
                }
            }
        }
        settings.navStyle == NavStyle.FLAT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(barFace)
                    .then(if (!isGlass) Modifier.grain(force = true) else Modifier)
                    .navigationBarsPadding()
                    .height(60.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavIconSlot(activeHome, R.drawable.ic_home_church, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.HOME) }
                NavIconSlot(activeLib, L.drawable.lucide_ic_library, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.LIBRARY) }
                if (showUpload) NavIconSlot(false, L.drawable.lucide_ic_plus, Color.Transparent, activeTint, false, big = true) { onOpenUpload() }
                NavIconSlot(activeBible, R.drawable.ic_bible_flat, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.BIBLE) }
                    if (!showUpload) NavIconSlot(activeGive, R.drawable.ic_give_heart, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.GIVE) }
                ColoredStripesButton(isOpen = isSettingsOpen, onClick = onToggleSettings)
            }
        }
        settings.navStyle == NavStyle.PILL_COMPACT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 10.dp, end = 10.dp, bottom = 12.dp, top = 6.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(50))
                    .background(barFace)
                    .then(if (!isGlass) Modifier.grain(force = true) else Modifier)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavIconSlot(activeHome, R.drawable.ic_home_church, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.HOME) }
                NavIconSlot(activeLib, L.drawable.lucide_ic_library, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.LIBRARY) }
                if (showUpload) NavIconSlot(false, L.drawable.lucide_ic_plus, Color.Transparent, activeTint, false, big = true) { onOpenUpload() }
                NavIconSlot(activeBible, R.drawable.ic_bible_flat, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.BIBLE) }
                    if (!showUpload) NavIconSlot(activeGive, R.drawable.ic_give_heart, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.GIVE) }
                ColoredStripesButton(isOpen = isSettingsOpen, onClick = onToggleSettings)
            }
        }
        else -> {
            // Exact WatchHub Split Pill (no shadow halo, borderless)
            val barHeight = 66.dp
            val settingsMonoBg = barFace
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 10.dp, end = 10.dp, bottom = 12.dp, top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(50))
                        .background(barFace)
                        .then(if (!isGlass) Modifier.grain(force = true) else Modifier)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavIconSlot(activeHome, R.drawable.ic_home_church, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.HOME) }
                    NavIconSlot(activeLib, L.drawable.lucide_ic_library, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.LIBRARY) }
                    if (showUpload) NavIconSlot(false, L.drawable.lucide_ic_plus, Color.Transparent, activeTint, false, big = true) { onOpenUpload() }
                    NavIconSlot(activeBible, R.drawable.ic_bible_flat, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.BIBLE) }
                    if (!showUpload) NavIconSlot(activeGive, R.drawable.ic_give_heart, activeFill, activeTint, applyGrain, big = true) { onSelectTab(NavTab.GIVE) }
                }
                Box(
                    modifier = Modifier
                        .size(barHeight)
                        .clip(CircleShape)
                        .background(settingsMonoBg)
                        .then(if (!isGlass) Modifier.grain(force = true) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    ColoredStripesButton(isOpen = isSettingsOpen, onClick = onToggleSettings)
                }
            }
        }
    }
}

@Composable
private fun NavIconSlot(
    selected: Boolean,
    @DrawableRes icon: Int,
    activeFill: Color,
    activeTint: Color,
    grainOnActive: Boolean,
    big: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) activeFill else Color.Transparent
    val tint = if (selected) activeTint else Ink.muted
    Tap(onClick = onClick, shape = RoundedCornerShape(50)) {
        Box(
            modifier = Modifier
                .width(if (big) 58.dp else 50.dp)
                .height(if (big) 48.dp else 42.dp)
                .clip(RoundedCornerShape(50))
                .background(bg)
                .then(if (selected && grainOnActive) Modifier.grain(force = true) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Lc(icon = icon, tint = tint, size = if (big) 32.dp else 22.dp)
        }
    }
}

