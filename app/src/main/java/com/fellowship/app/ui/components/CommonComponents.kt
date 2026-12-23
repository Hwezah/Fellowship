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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
    MESSAGES,
    BIBLE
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
 * WatchHub-inspired 3 colored stripes button (coral, amber, emerald) top-right.
 * Horizontal compact bars when closed (Home), smoothly rotating & spreading outward
 * into 3 spaced vertical stripes when opened (Settings).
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
                            .height(24.dp)
                            .graphicsLayer { alpha = cursorAlpha }
                            .background(Ink.download)
                    )
                }
                Text(
                    text = placeholder,
                    modifier = Modifier.padding(start = if (focused) 2.dp else 6.dp),
                    style = Type.label.copy(color = Ink.faint, fontSize = 16.sp),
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
                fontSize = 16.sp,
                lineHeight = 28.sp,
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
            .background(Ink.surface)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Lc(icon = R.drawable.ic_search_thin, tint = Ink.faint, size = 24.dp)
        Spacer(Modifier.width(12.dp))
        BareInput(
            value = value,
            onValue = onValue,
            placeholder = placeholder,
            modifier = Modifier.weight(1f),
            onSubmit = onSubmit
        )
        if (value.isNotEmpty()) {
            Tap(onClick = { onValue("") }, shape = CircleShape, modifier = Modifier.size(32.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Lc(icon = L.drawable.lucide_ic_x, tint = Ink.muted, size = 18.dp)
                }
            }
        }
    }
}

@Composable
fun Toggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> Ink.accent
            Ink.isDark -> Ink.surface2
            else -> Color(0xFF000000) // Light-mode off switch: solid #000000 track
        },
        animationSpec = Motion.effects(),
        label = "toggleTrack"
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = Motion.spatial(),
        label = "toggleKnob"
    )
    val knobColor = if (checked && readsDark(Ink.accent)) Color(0xFF141414) else Color.White
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .clickable { onChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(24.dp)
                .clip(CircleShape)
                .background(knobColor)
        )
    }
}

@Composable
fun UpdateBanner(
    info: UpdateInfo,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Ink.accent)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Lc(icon = R.drawable.ic_download_tray, tint = Ink.onAccent, size = 22.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "New build ready",
                style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            )
            Text(
                text = info.releaseName,
                style = Type.meta.copy(color = Ink.onAccent.copy(alpha = 0.88f), fontSize = 11.sp),
                maxLines = 1
            )
        }
        TextButton(onClick = onDismiss) {
            Text("Later", style = Type.meta.copy(color = Ink.onAccent.copy(alpha = 0.85f)))
        }
        Button(
            onClick = onUpdateClick,
            colors = ButtonDefaults.buttonColors(containerColor = Ink.onAccent, contentColor = Ink.accent),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp)
        ) {
            Text("Update", style = Type.meta.copy(color = Ink.accent, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
fun VideoThumbnailCard(
    @DrawableRes thumbnailRes: Int,
    modifier: Modifier = Modifier,
    duration: String? = null,
    playButtonSize: Dp = 56.dp,
    cornerRadius: Dp = 12.dp,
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
        Box(
            modifier = Modifier
                .size(playButtonSize)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .border(width = 1.5.dp, color = Color.White, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Lc(icon = R.drawable.ic_play_thin, tint = Color.White, size = playButtonSize * 0.48f)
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
    }
}

internal val NAV_DARK = Color(0xFF0E0E0E)

private fun Modifier.evenShadow(cornerDp: Float?, dark: Boolean): Modifier = this.drawBehind {
    val baseRadius = if (cornerDp == null) size.height / 2f else cornerDp.dp.toPx()
    val layers = if (dark) listOf(10f to 0.05f, 7f to 0.06f, 4f to 0.08f, 2f to 0.10f)
    else (12 downTo 1).map { i ->
        val spread = 22f * (i / 12f)
        val t = 1f - (i - 1) / 12f
        spread to (0.002f + 0.0055f * t * t)
    }
    for ((spreadDp, alpha) in layers) {
        val sp = spreadDp.dp.toPx()
        drawRoundRect(
            color = Color.Black.copy(alpha = alpha),
            topLeft = Offset(-sp, -sp),
            size = Size(size.width + sp * 2f, size.height + sp * 2f),
            cornerRadius = CornerRadius(baseRadius + sp, baseRadius + sp)
        )
    }
}

@Composable
fun FellowshipBottomNav(
    navStyle: NavStyle,
    selectedTab: NavTab,
    isSettingsOpen: Boolean,
    onSelectTab: (NavTab) -> Unit,
    onOpenUpload: () -> Unit
) {
    val face = if (Ink.isDark) Color(0xFF171717) else Ink.surface2
    val activeFill = if (Ink.isDark) NAV_DARK else Ink.surface

    when (navStyle) {
        NavStyle.FLAT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ink.bg)
                    .navigationBarsPadding()
                    .height(60.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.HOME, icon = L.drawable.lucide_ic_home, activeFill = Color.Transparent, big = true) { onSelectTab(NavTab.HOME) }
                NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.MESSAGES, icon = R.drawable.ic_play_thin, activeFill = Color.Transparent, big = true) { onSelectTab(NavTab.MESSAGES) }
                NavPlusButton(onOpenUpload, size = 46.dp)
                NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.BIBLE, icon = R.drawable.ic_bible_flat, activeFill = Color.Transparent, big = true) { onSelectTab(NavTab.BIBLE) }
            }
        }
        NavStyle.GRADIENT -> {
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
                    NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.HOME, icon = L.drawable.lucide_ic_home, activeFill = Color.Transparent, big = true) { onSelectTab(NavTab.HOME) }
                    NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.MESSAGES, icon = R.drawable.ic_play_thin, activeFill = Color.Transparent, big = true) { onSelectTab(NavTab.MESSAGES) }
                    NavPlusButton(onOpenUpload, size = 48.dp)
                    NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.BIBLE, icon = R.drawable.ic_bible_flat, activeFill = Color.Transparent, big = true) { onSelectTab(NavTab.BIBLE) }
                }
            }
        }
        NavStyle.PILL_SPLIT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(66.dp)
                        .evenShadow(null, Ink.isDark)
                        .clip(RoundedCornerShape(50))
                        .background(face)
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.HOME, icon = L.drawable.lucide_ic_home, activeFill = activeFill, big = true) { onSelectTab(NavTab.HOME) }
                    NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.MESSAGES, icon = R.drawable.ic_play_thin, activeFill = activeFill, big = true) { onSelectTab(NavTab.MESSAGES) }
                    NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.BIBLE, icon = R.drawable.ic_bible_flat, activeFill = activeFill, big = true) { onSelectTab(NavTab.BIBLE) }
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .evenShadow(null, Ink.isDark)
                        .clip(CircleShape)
                        .background(Ink.accent)
                        .clickable(onClick = onOpenUpload),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(icon = L.drawable.lucide_ic_plus, tint = Ink.onAccent, size = 34.dp)
                }
            }
        }
        NavStyle.PILL_COMPACT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = 6.dp)
                    .height(66.dp)
                    .evenShadow(null, Ink.isDark)
                    .clip(RoundedCornerShape(50))
                    .background(face)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.HOME, icon = L.drawable.lucide_ic_home, activeFill = activeFill, big = true) { onSelectTab(NavTab.HOME) }
                NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.MESSAGES, icon = R.drawable.ic_play_thin, activeFill = activeFill, big = true) { onSelectTab(NavTab.MESSAGES) }
                NavPlusButton(onOpenUpload, size = 48.dp)
                NavIconSlot(selected = !isSettingsOpen && selectedTab == NavTab.BIBLE, icon = R.drawable.ic_bible_flat, activeFill = activeFill, big = true) { onSelectTab(NavTab.BIBLE) }
            }
        }
    }
}

@Composable
private fun NavIconSlot(
    selected: Boolean,
    @DrawableRes icon: Int,
    activeFill: Color,
    big: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) activeFill else Color.Transparent
    val tint = if (selected) Ink.accent else Ink.text.copy(alpha = 0.85f)
    Tap(onClick = onClick, shape = RoundedCornerShape(50)) {
        Box(
            modifier = Modifier
                .width(if (big) 62.dp else 52.dp)
                .height(if (big) 48.dp else 42.dp)
                .clip(RoundedCornerShape(50))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Lc(icon = icon, tint = tint, size = if (big) 28.dp else 22.dp)
        }
    }
}

@Composable
private fun NavPlusButton(onClick: () -> Unit, size: Dp) {
    Tap(onClick = onClick, shape = CircleShape) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Ink.accent),
            contentAlignment = Alignment.Center
        ) {
            Lc(icon = L.drawable.lucide_ic_plus, tint = Ink.onAccent, size = 30.dp)
        }
    }
}
