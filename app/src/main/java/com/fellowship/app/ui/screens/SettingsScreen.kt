package com.fellowship.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.ui.components.ColoredStripesButton
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.SearchPill
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.components.Toggle
import com.fellowship.app.ui.theme.*

private enum class SettingsPanel(val title: String) {
    ROOT("Settings"),
    APPEARANCE("Appearance"),
    HOME("Home screen"),
    PLAYBACK("Playback"),
    DOWNLOADS("Downloads"),
    YOUTUBE("YouTube"),
    BIBLE("Bible")
}

private data class SettingsEntryItem(
    @DrawableRes val icon: Int,
    val title: String,
    val subtitle: String,
    val panel: SettingsPanel
)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    youtubeAccount: String?,
    onUpdateSettings: (AppSettings) -> Unit,
    onClose: () -> Unit
) {
    var activePanel by remember { mutableStateOf(SettingsPanel.ROOT) }
    var search by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.bg)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (activePanel != SettingsPanel.ROOT) {
                    Tap(onClick = { activePanel = SettingsPanel.ROOT }, modifier = Modifier.size(38.dp), shape = CircleShape) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 24.dp)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(text = activePanel.title, style = Type.hero.copy(fontSize = 34.sp))
            }
            ColoredStripesButton(
                isOpen = true,
                onClick = onClose
            )
        }

        Spacer(Modifier.height(16.dp))

        if (activePanel == SettingsPanel.ROOT) {
            SearchPill(
                value = search,
                onValue = { search = it },
                placeholder = "Search settings"
            )
            Spacer(Modifier.height(20.dp))

            val group1 = listOf(
                SettingsEntryItem(L.drawable.lucide_ic_user, "Account", "Profile, Fellowship ID and sign-in", SettingsPanel.ROOT),
                SettingsEntryItem(L.drawable.lucide_ic_users, "Switch profile", "Change to a different household member", SettingsPanel.ROOT)
            )
            val group2 = listOf(
                SettingsEntryItem(L.drawable.lucide_ic_home, "Home screen", "Built-in rows and featured devotional cards", SettingsPanel.HOME),
                SettingsEntryItem(L.drawable.lucide_ic_palette, "Appearance", "Theme, accent color, navigation and grain", SettingsPanel.APPEARANCE)
            )
            val group3 = listOf(
                SettingsEntryItem(R.drawable.ic_play_thin, "Playback", "Video resolution, captions and defaults", SettingsPanel.PLAYBACK),
                SettingsEntryItem(R.drawable.ic_download_tray, "Downloads", "Network, queue order and offline storage", SettingsPanel.DOWNLOADS),
                SettingsEntryItem(L.drawable.lucide_ic_video, "YouTube", if (youtubeAccount.isNullOrBlank()) "Sign-in and mini player" else "Connected: $youtubeAccount", SettingsPanel.YOUTUBE),
                SettingsEntryItem(R.drawable.ic_bible_flat, "Bible", "Default language (English & Luganda)", SettingsPanel.BIBLE)
            )

            val q = search.trim().lowercase()
            fun filterGroup(items: List<SettingsEntryItem>) =
                if (q.isEmpty()) items else items.filter { it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) }

            EntryGroupCard(filterGroup(group1)) { }
            Spacer(Modifier.height(14.dp))
            EntryGroupCard(filterGroup(group2)) { item -> activePanel = item.panel }
            Spacer(Modifier.height(14.dp))
            EntryGroupCard(filterGroup(group3)) { item -> activePanel = item.panel }
        } else {
            when (activePanel) {
                SettingsPanel.APPEARANCE -> AppearancePanel(settings, onUpdateSettings)
                SettingsPanel.HOME -> {
                    ToggleSection(
                        title = "Featured this month card",
                        hint = "Show the white devotional & resources card below Latest Message",
                        checked = settings.showFeaturedOnHome
                    ) { onUpdateSettings(settings.copy(showFeaturedOnHome = it)) }
                }
                SettingsPanel.PLAYBACK -> {
                    ToggleSection(
                        title = "Mini player",
                        hint = "Keep YouTube messages playing in a compact bar when browsing",
                        checked = settings.miniPlayerEnabled
                    ) { onUpdateSettings(settings.copy(miniPlayerEnabled = it)) }
                }
                SettingsPanel.DOWNLOADS -> {
                    ToggleSection(
                        title = "Download on Wi-Fi only",
                        hint = "Pause sermon downloads until connected to Wi-Fi",
                        checked = settings.wifiOnlyDownloads
                    ) { onUpdateSettings(settings.copy(wifiOnlyDownloads = it)) }
                }
                SettingsPanel.YOUTUBE -> {
                    Section(
                        title = "Connected YouTube account",
                        hint = if (youtubeAccount.isNullOrBlank()) "Not connected yet — tap the + upload button to add one." else youtubeAccount
                    ) {}
                }
                SettingsPanel.BIBLE -> {
                    Section(
                        title = "Default Scripture language",
                        hint = "Choose which language shows first when opening or searching the Bible"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BibleLangMode.entries.forEach { mode ->
                                val on = settings.bibleLang == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (on) Ink.monoSelectedBg else Ink.surface2)
                                        .clickable { onUpdateSettings(settings.copy(bibleLang = mode)) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(mode.label, style = Type.meta.copy(color = if (on) Ink.monoSelectedFg else Ink.text, fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }
                }
                SettingsPanel.ROOT -> {}
            }
        }

        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun EntryGroupCard(
    items: List<SettingsEntryItem>,
    onClick: (SettingsEntryItem) -> Unit
) {
    if (items.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Ink.surface)
    ) {
        items.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick(item) }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Ink.surface2),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(icon = item.icon, tint = Ink.text, size = 21.dp)
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.title, style = Type.title.copy(fontSize = 16.sp))
                    Spacer(Modifier.height(2.dp))
                    Text(text = item.subtitle, style = Type.meta.copy(color = Ink.faint))
                }
            }
            if (idx < items.lastIndex) {
                HorizontalDivider(
                    color = Ink.text.copy(alpha = 0.08f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun AppearancePanel(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit
) {
    Section(title = "Theme", hint = "Switch between Dark, AMOLED black, and Warm Paper") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val on = settings.themeMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) Ink.monoSelectedBg else Ink.surface2)
                        .clickable { onUpdateSettings(settings.copy(themeMode = mode)) }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(mode.label, style = Type.meta.copy(color = if (on) Ink.monoSelectedFg else Ink.text, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }

    Section(title = "Accent shade", hint = "Applies to active icons, buttons, and highlights") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ACCENT_SHADES.forEach { shade ->
                val on = settings.accentName == shade.name
                Tap(onClick = { onUpdateSettings(settings.copy(accentName = shade.name)) }, shape = CircleShape) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .border(2.dp, if (on) Ink.text else Color.Transparent, CircleShape)
                            .padding(4.dp)
                            .background(shade.color, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) {
                            Lc(
                                icon = L.drawable.lucide_ic_check,
                                tint = if (readsDark(shade.color)) Color(0xFF141414) else Color.White,
                                size = 16.dp
                            )
                        }
                    }
                }
            }
        }
    }

    Section(title = "Ambient background", hint = "Soft gradient wash behind content pages") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BG_GRADIENTS.forEach { preset ->
                val on = settings.bgGradient == preset
                val swatch = bgGradientSwatch(preset) ?: listOf(Ink.surface2, Ink.surface2)
                Tap(onClick = { onUpdateSettings(settings.copy(bgGradient = preset)) }, shape = CircleShape) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .border(2.dp, if (on) Ink.text else Color.Transparent, CircleShape)
                            .padding(4.dp)
                            .background(Brush.linearGradient(swatch), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (on) {
                            Lc(
                                icon = L.drawable.lucide_ic_check,
                                tint = if (preset == "Tropical" || preset == "Solar") Color(0xFF141414) else Color.White,
                                size = 16.dp
                            )
                        }
                    }
                }
            }
        }
    }

    Section(title = "Navigation bar", hint = "Choose how the bottom navigation looks") {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NavStyle.entries.forEach { style ->
                val on = settings.navStyle == style
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) Ink.monoSelectedBg else Ink.surface2)
                        .clickable { onUpdateSettings(settings.copy(navStyle = style)) }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Text(style.label, style = Type.meta.copy(color = if (on) Ink.monoSelectedFg else Ink.text, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }

    ToggleSection(
        title = "Joined cards",
        hint = "Merge message rows with 18.dp outer corners and subtle hairlines",
        checked = settings.joinedCards
    ) { onUpdateSettings(settings.copy(joinedCards = it)) }

    ToggleSection(
        title = "Film grain texture",
        hint = "Subtle monochrome noise across dark surfaces",
        checked = settings.filmGrain
    ) { onUpdateSettings(settings.copy(filmGrain = it)) }
}

@Composable
private fun ToggleSection(
    title: String,
    hint: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = Type.title.copy(fontSize = 16.sp))
            Text(text = hint, modifier = Modifier.padding(top = 4.dp), style = Type.meta.copy(color = Ink.faint))
        }
        Toggle(checked, onChange)
    }
}

@Composable
private fun Section(
    title: String,
    hint: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 22.dp)) {
        Text(text = title, style = Type.title.copy(fontSize = 16.sp))
        Text(text = hint, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp), style = Type.meta.copy(color = Ink.faint))
        content()
    }
}
