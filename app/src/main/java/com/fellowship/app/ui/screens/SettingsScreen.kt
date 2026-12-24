package com.fellowship.app.ui.screens

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.downloads.DownloadHelper
import com.fellowship.app.model.BibleApi
import com.fellowship.app.model.YouTubeChannelSync
import com.fellowship.app.update.AutoUpdater
import kotlinx.coroutines.launch
import com.fellowship.app.ui.components.BarChoices
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Field
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.Option
import com.fellowship.app.ui.components.SearchPill
import com.fellowship.app.ui.components.Sheet
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.components.Toggle
import com.fellowship.app.ui.theme.*

private enum class SettingsPanel(val title: String) {
    ROOT("Settings"),
    ACCOUNT("Account"),
    YOUTUBE("YouTube Channel"),
    APPEARANCE("Appearance"),
    HOME("Home screen"),
    PLAYBACK("Playback"),
    DOWNLOADS("Downloads"),
    BIBLE("Bible"), UPDATES("Updates"), CRASH("Last crash report")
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
    onYouTubeSynced: (List<com.fellowship.app.model.MessageItem>) -> Unit = {},
    onUpdateSettings: (AppSettings) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activePanel by remember { mutableStateOf(SettingsPanel.ROOT) }
    var search by remember { mutableStateOf("") }
    var signedInEmail by remember { mutableStateOf<String?>(null) }
    var showAuthSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.bg).grain()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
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

        Spacer(Modifier.height(16.dp))

        if (activePanel == SettingsPanel.ROOT) {
            SearchPill(
                value = search,
                onValue = { search = it },
                placeholder = "Search settings"
            )
            Spacer(Modifier.height(20.dp))

            val group1 = listOf(
                SettingsEntryItem(
                    L.drawable.lucide_ic_user,
                    "Account",
                    if (signedInEmail == null) "Sign in or create a Fellowship account" else "Signed in: $signedInEmail",
                    SettingsPanel.ACCOUNT
                ),
                SettingsEntryItem(
                    L.drawable.lucide_ic_video,
                    "YouTube Channel",
                    YouTubeChannelSync.getSavedChannelTitle(context).ifBlank {
                        "Connect channel to pull videos into Library"
                    },
                    SettingsPanel.YOUTUBE
                )
            )
            val group2 = listOf(
                SettingsEntryItem(L.drawable.lucide_ic_house, "Home screen", "Built-in sections and featured devotional card", SettingsPanel.HOME),
                SettingsEntryItem(L.drawable.lucide_ic_palette, "Appearance", "Theme, accent, nav bar, glass & active tab style", SettingsPanel.APPEARANCE)
            )
            val group3 = listOf(
                SettingsEntryItem(L.drawable.lucide_ic_play, "Playback", if (settings.dataSaver) "Data Saver ON (${settings.dataSaverResolution}) · Resolution" else "Streaming resolution & Data Saver", SettingsPanel.PLAYBACK),
                SettingsEntryItem(R.drawable.ic_download, "Downloads", "Quality, Wi-Fi rule and saved notes", SettingsPanel.DOWNLOADS),
                SettingsEntryItem(R.drawable.ic_bible_flat, "Bible", "Default language (English & Luganda)", SettingsPanel.BIBLE)
            )

            val q = search.trim().lowercase()
            fun filterGroup(items: List<SettingsEntryItem>) =
                if (q.isEmpty()) items else items.filter { it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q) }

            EntryGroupCard(filterGroup(group1)) { activePanel = it.panel }
            Spacer(Modifier.height(14.dp))
            EntryGroupCard(filterGroup(group2)) { activePanel = it.panel }
            Spacer(Modifier.height(14.dp))
            EntryGroupCard(filterGroup(group3)) { activePanel = it.panel }
            Spacer(Modifier.height(14.dp))
            val group4 = listOf(
                SettingsEntryItem(L.drawable.lucide_ic_refresh_cw, "Check for updates", "Auto-download latest phone build", SettingsPanel.UPDATES),
                SettingsEntryItem(L.drawable.lucide_ic_file_text, "Last crash report", "Read or share diagnostic log", SettingsPanel.CRASH)
            )
            EntryGroupCard(filterGroup(group4)) { activePanel = it.panel }
        } else {
            when (activePanel) {
                SettingsPanel.ACCOUNT -> {
                    Section(
                        title = "Fellowship Account",
                        hint = if (signedInEmail == null) "Sign in to sync messages, notes, and saved Bible verses." else "Signed in as $signedInEmail"
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Ink.accent)
                                .clickable {
                                    if (signedInEmail == null) showAuthSheet = true
                                    else signedInEmail = null
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = if (signedInEmail == null) "Sign in / Create account" else "Sign out",
                                style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                    if (!youtubeAccount.isNullOrBlank()) {
                        Section(
                            title = "Upload account",
                            hint = "Connected via Upload sheet: $youtubeAccount"
                        ) {}
                    }
                }
                SettingsPanel.YOUTUBE -> {
                    var channelInput by remember { mutableStateOf(YouTubeChannelSync.getSavedChannelInput(context)) }
                    var statusText by remember {
                        mutableStateOf(
                            YouTubeChannelSync.getSavedChannelTitle(context).let { ch ->
                                if (ch.isNotBlank()) "Connected to $ch · ${YouTubeChannelSync.loadCachedMessages(context).size} videos synced into Library."
                                else "Paste your church YouTube channel URL, @handle, or UC... ID to pull videos straight into Library → All messages."
                            }
                        )
                    }
                    var syncing by remember { mutableStateOf(false) }

                    Section(
                        title = "Sign into YouTube channel",
                        hint = statusText
                    ) {
                        Field(
                            value = channelInput,
                            onValue = { channelInput = it },
                            placeholder = "@yourchurch or https://youtube.com/@...",
                            leading = L.drawable.lucide_ic_link
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Tap(
                                onClick = {
                                    if (!syncing) {
                                        syncing = true
                                        statusText = "Connecting to YouTube & syncing videos…"
                                        scope.launch {
                                            val res = YouTubeChannelSync.connectAndSync(context, channelInput)
                                            syncing = false
                                            res.onSuccess { list ->
                                                onYouTubeSynced(list)
                                                val title = YouTubeChannelSync.getSavedChannelTitle(context)
                                                statusText = "Connected to $title · ${list.size} videos pulled into Library."
                                                Toast.makeText(context, "Synced ${list.size} videos", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                statusText = err.message ?: "Could not load channel videos."
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(44.dp)
                                        .background(Ink.monoSelectedBg)
                                        .padding(horizontal = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (syncing) "Syncing…" else "Connect & sync",
                                        style = Type.meta.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }

                            if (YouTubeChannelSync.getSavedChannelId(context).isNotBlank()) {
                                Tap(
                                    onClick = {
                                        YouTubeChannelSync.disconnect(context)
                                        onYouTubeSynced(emptyList())
                                        channelInput = ""
                                        statusText = "Disconnected. Local Fellowship messages remain available."
                                        Toast.makeText(context, "YouTube channel disconnected", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(44.dp)
                                            .background(Ink.surface2).grain()
                                            .padding(horizontal = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("Disconnect", style = Type.meta.copy(color = Ink.danger, fontWeight = FontWeight.SemiBold))
                                    }
                                }
                            }
                        }
                    }
                }
                SettingsPanel.APPEARANCE -> AppearancePanel(settings, onUpdateSettings)
                SettingsPanel.HOME -> {
                    ToggleSection(
                        title = "Featured this month card",
                        hint = "Show the featured devotional & resources card below Latest Message",
                        checked = settings.showFeaturedOnHome
                    ) { onUpdateSettings(settings.copy(showFeaturedOnHome = it)) }
                }
                SettingsPanel.PLAYBACK -> {
                    var showStreamRes by remember { mutableStateOf(false) }
                    ToggleSection(
                        title = "Data Saver mode",
                        hint = "Caps streaming and downloads to save mobile data.",
                        checked = settings.dataSaver
                    ) { onUpdateSettings(settings.copy(dataSaver = it)) }

                    val saverOpts = listOf("360p", "480p", "720p")
                    Section(
                        title = "Data Saver resolution",
                        hint = "Maximum quality used when Data Saver is on: ${settings.dataSaverResolution}"
                    ) {
                        BarChoices(
                            options = saverOpts,
                            selectedIndex = saverOpts.indexOf(settings.dataSaverResolution).coerceAtLeast(1),
                            onPick = { onUpdateSettings(settings.copy(dataSaverResolution = saverOpts[it])) }
                        )
                    }
                    Section(
                        title = "Streaming resolution",
                        hint = "Current: ${settings.streamingResolution}"
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Ink.surface2).grain()
                                .clickable { showStreamRes = true }
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                        ) {
                            Text("Choose quality", style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
                        }
                    }
                    if (showStreamRes) {
                        Sheet(
                            title = "Streaming resolution",
                            options = listOf("Auto", "1080p", "720p", "480p", "360p").map {
                                Option(it, it, tag = if (it == "1080p") "HD" else if (it == "Auto") "Best" else null)
                            },
                            selected = settings.streamingResolution,
                            onPick = { onUpdateSettings(settings.copy(streamingResolution = it)) },
                            onDismiss = { showStreamRes = false }
                        )
                    }
                }
                SettingsPanel.DOWNLOADS -> {
                    var showDlRes by remember { mutableStateOf(false) }
                    Section(
                        title = "Preferred download resolution",
                        hint = if (settings.dataSaver) "Capped by Data Saver: ${settings.dataSaverResolution} (default: ${settings.downloadResolution})" else "Current: ${settings.downloadResolution}"
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Ink.surface2).grain()
                                .clickable { showDlRes = true }
                                .padding(horizontal = 16.dp, vertical = 11.dp)
                        ) {
                            Text("Choose quality", style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
                        }
                    }
                    ToggleSection(
                        title = "Download on Wi-Fi only",
                        hint = "Pause message downloads until connected to Wi-Fi",
                        checked = settings.wifiOnlyDownloads
                    ) { onUpdateSettings(settings.copy(wifiOnlyDownloads = it)) }

                    Section(
                        title = "Clear cached notes",
                        hint = "Removes saved text summaries from offline storage"
                    ) {
                        Tap(
                            onClick = {
                                DownloadHelper.clearNotesCache(context)
                                Toast.makeText(context, "Cleared cached notes", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Lc(icon = L.drawable.lucide_ic_trash_2, tint = Ink.danger, size = 18.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Clear!", style = Type.label.copy(color = Ink.danger, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }

                    if (showDlRes) {
                        Sheet(
                            title = "Download resolution",
                            options = listOf("1080p", "720p", "480p", "360p", "Audio only").map {
                                Option(it, it, tag = if (it == "1080p") "HD" else if (it == "Audio only") "Saver" else null)
                            },
                            selected = settings.downloadResolution,
                            onPick = { onUpdateSettings(settings.copy(downloadResolution = it)) },
                            onDismiss = { showDlRes = false }
                        )
                    }
                }
                SettingsPanel.BIBLE -> {
                    val modes = BibleLangMode.entries
                    var bibleCacheCount by remember { mutableIntStateOf(BibleApi.cachedChapterCount(context)) }
                    Section(
                        title = "Default Scripture language",
                        hint = "Choose which language shows first: ${settings.bibleLang.label}"
                    ) {
                        BarChoices(
                            options = modes.map { it.label },
                            selectedIndex = modes.indexOf(settings.bibleLang).coerceAtLeast(0),
                            onPick = { onUpdateSettings(settings.copy(bibleLang = modes[it])) }
                        )
                    }
                    Section(
                        title = "Offline Bible cache",
                        hint = "$bibleCacheCount chapter${if (bibleCacheCount == 1) "" else "s"} cached on this phone for instant offline reading."
                    ) {
                        Tap(
                            onClick = {
                                val removed = BibleApi.clearCache(context)
                                bibleCacheCount = 0
                                Toast.makeText(context, "Cleared $removed cached chapters", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Lc(icon = L.drawable.lucide_ic_trash_2, tint = Ink.danger, size = 18.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Clear cache", style = Type.label.copy(color = Ink.danger, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
                SettingsPanel.UPDATES -> {
                    var statusText by remember { mutableStateOf("Tap below to check GitHub for a newer Fellowship build.") }
                    Section(
                        title = "Phone auto-updates",
                        hint = statusText
                    ) {
                        Tap(
                            onClick = {
                                statusText = "Checking for a newer build…"
                                scope.launch {
                                    val fresh = AutoUpdater.checkForUpdate(context)
                                    when {
                                        fresh == null -> statusText = "Could not reach GitHub. Check your connection."
                                        fresh.isNewer -> {
                                            statusText = "Downloading ${fresh.releaseName}…"
                                            AutoUpdater.downloadAndPromptInstall(context, fresh)
                                        }
                                        else -> statusText = "You're already on the latest build (${fresh.releaseName})."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Ink.monoSelectedBg)
                                    .padding(horizontal = 18.dp, vertical = 11.dp)
                            ) {
                                Text("Check & update", style = Type.meta.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
                SettingsPanel.CRASH -> {
                    val crashFile = remember { java.io.File(context.filesDir, "last_crash.txt") }
                    val crashText = remember { if (crashFile.exists()) crashFile.readText().take(2500) else "" }
                    Section(
                        title = "Diagnostic log",
                        hint = if (crashText.isBlank()) "Nothing has gone wrong on this device." else crashText
                    ) {}
                }
                SettingsPanel.ROOT -> {}
            }
        }

        Spacer(Modifier.height(30.dp))
    }

    if (showAuthSheet) {
        var emailInput by remember { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        BottomSheet(
            title = "Sign in to Fellowship",
            onDismiss = { showAuthSheet = false },
            rail = Ink.accent
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Demo Auth — real backend sign-in will plug in here later.", style = Type.meta.copy(color = Ink.faint))
                Spacer(Modifier.height(14.dp))
                Field(value = emailInput, onValue = { emailInput = it }, placeholder = "Email address", leading = L.drawable.lucide_ic_user)
                Spacer(Modifier.height(10.dp))
                Field(value = passwordInput, onValue = { passwordInput = it }, placeholder = "Password", leading = L.drawable.lucide_ic_lock)
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.accent)
                        .clickable {
                            signedInEmail = emailInput.trim().ifEmpty { "member@fellowship.church" }
                            showAuthSheet = false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Continue", style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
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
            .background(Ink.surface).grain()
    ) {
        items.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick(item) }
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Lc(icon = item.icon, tint = Ink.text, size = 24.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.title, style = Type.title.copy(fontSize = 16.sp))
                    Spacer(Modifier.height(2.dp))
                    Text(text = item.subtitle, style = Type.meta.copy(color = Ink.faint))
                }
                Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.faint, size = 18.dp)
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
    val themes = ThemeMode.entries
    Section(title = "Theme", hint = "Dark, AMOLED black, or Warm Paper: ${settings.themeMode.label}.") {
        BarChoices(
            options = themes.map { it.label },
            selectedIndex = themes.indexOf(settings.themeMode).coerceAtLeast(0),
            onPick = { onUpdateSettings(settings.copy(themeMode = themes[it])) }
        )
    }

    Section(title = "Accent shade", hint = "Applies to active icons, buttons, and highlights.") {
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
                            .clip(CircleShape)
                            .background(if (on) Ink.text.copy(alpha = 0.16f) else Color.Transparent)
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

    Section(title = "Ambient background", hint = "Soft gradient wash behind content pages.") {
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
                            .clip(CircleShape)
                            .background(if (on) Ink.text.copy(alpha = 0.16f) else Color.Transparent)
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

    val navStyles = NavStyle.entries
    Section(title = "Navigation bar", hint = "Shape of the bottom bar: ${settings.navStyle.label}.") {
        BarChoices(
            options = navStyles.map { it.label },
            selectedIndex = navStyles.indexOf(settings.navStyle).coerceAtLeast(0),
            onPick = { onUpdateSettings(settings.copy(navStyle = navStyles[it])) }
        )
    }

    val glassStyles = NavGlassStyle.entries
    Section(title = "Tab Bar Look", hint = "Frosted: solid with grain. Glass: translucent. Gradient: icons over a soft fade.") {
        BarChoices(
            options = glassStyles.map { it.label },
            selectedIndex = glassStyles.indexOf(settings.navGlassStyle).coerceAtLeast(0),
            onPick = { onUpdateSettings(settings.copy(navGlassStyle = glassStyles[it])) }
        )
    }

    val activeStyles = NavActiveStyle.entries
    Section(title = "Active Tab", hint = "The chosen tab in the bottom bar: ${settings.navActiveStyle.label}.") {
        BarChoices(
            options = activeStyles.map { it.label },
            selectedIndex = activeStyles.indexOf(settings.navActiveStyle).coerceAtLeast(0),
            onPick = { onUpdateSettings(settings.copy(navActiveStyle = activeStyles[it])) }
        )
    }

    val activeIcons = NavActiveIcon.entries
    Section(title = "Active Tab Icon", hint = "The chosen tab's icon: in the button colour, or plain white.") {
        BarChoices(
            options = activeIcons.map { it.label },
            selectedIndex = activeIcons.indexOf(settings.navActiveIcon).coerceAtLeast(0),
            onPick = { onUpdateSettings(settings.copy(navActiveIcon = activeIcons[it])) }
        )
    }

    ToggleSection(
        title = "Large message cards",
        hint = "Show full-width 16:9 YouTube-style thumbnails on Messages instead of compact rows.",
        checked = settings.largeMessageCards
    ) { onUpdateSettings(settings.copy(largeMessageCards = it)) }

    ToggleSection(
        title = "Joined cards",
        hint = "Merge message rows with 18.dp outer corners and subtle hairlines.",
        checked = settings.joinedCards
    ) { onUpdateSettings(settings.copy(joinedCards = it)) }

    ToggleSection(
        title = "Film grain texture",
        hint = "Subtle monochrome noise across dark surfaces.",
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
