package com.fellowship.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.BuildConfig
import com.fellowship.app.R
import com.fellowship.app.downloads.DownloadHelper
import com.fellowship.app.model.BibleApi
import com.fellowship.app.model.AdminLock
import com.fellowship.app.model.AiAssistant
import com.fellowship.app.model.AiProvider
import com.fellowship.app.model.CloudStorage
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
    CLOUD("Cloud Storage"),
    ADMIN("Admin"),
    ADMIN_LOCK("Admin Lock"),
    APPEARANCE("Appearance"),
    HOME("Home screen"),
    PLAYBACK("Playback"),
    DOWNLOADS("Downloads"),
    BIBLE("Bible"), AI("AI & Transcription"), UPDATES("Updates"), CRASH("Last crash report")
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
    isAdmin: Boolean = false,
    onSetAdmin: (Boolean) -> Unit = {},
    onYouTubeSynced: (List<com.fellowship.app.model.MessageItem>) -> Unit = {},
    onCloudSynced: (List<com.fellowship.app.model.MessageItem>) -> Unit = {},
    onUpdateSettings: (AppSettings) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activePanel by remember { mutableStateOf(SettingsPanel.ROOT) }
    var showDotsMenu by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var signedInEmail by remember { mutableStateOf<String?>(null) }
    var showAuthSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        when {
            showAuthSheet -> showAuthSheet = false
            activePanel != SettingsPanel.ROOT -> activePanel = SettingsPanel.ROOT
            search.isNotEmpty() -> search = ""
            else -> onClose()
        }
    }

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
                        Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 28.dp)
                    }
                }
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = activePanel.title,
                style = Type.hero.copy(fontSize = 34.sp),
                modifier = Modifier.weight(1f)
            )
            com.fellowship.app.ui.components.ColoredDotsButton(
                isOpen = showDotsMenu,
                onClick = { showDotsMenu = !showDotsMenu }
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
                SettingsEntryItem(
                    L.drawable.lucide_ic_user,
                    "Account",
                    if (signedInEmail == null) "Sign in or create a Jehovah Ezer account" else "Signed in: $signedInEmail",
                    SettingsPanel.ACCOUNT
                ),
                SettingsEntryItem(
                    L.drawable.lucide_ic_video,
                    "YouTube Channel",
                    YouTubeChannelSync.getSavedChannelTitle(context).ifBlank {
                        "Connect channel to pull videos into Library"
                    },
                    SettingsPanel.YOUTUBE
                ),
                SettingsEntryItem(
                    L.drawable.lucide_ic_upload,
                    "Cloud Storage",
                    if (CloudStorage.isConfigured(context)) {
                        val u = CloudStorage.loadCachedUsage(context)
                        "Cloudflare R2 · ${u.usedLabel} / ${u.maxLabel}"
                    } else {
                        "Connect Cloudflare R2 (10 GB free, 9.5 GB cap)"
                    },
                    SettingsPanel.CLOUD
                ),
                SettingsEntryItem(
                    L.drawable.lucide_ic_lock,
                    "Admin",
                    if (isAdmin) "Admin mode active · Upload & manage" else "Guest mode · Enter lock to unlock Admin",
                    SettingsPanel.ADMIN
                )
            )
            val group2 = listOf(
                SettingsEntryItem(R.drawable.ic_home_church, "Home screen", "Built-in sections and featured devotional card", SettingsPanel.HOME),
                SettingsEntryItem(L.drawable.lucide_ic_palette, "Appearance", "Theme, accent, nav bar, glass & active tab style", SettingsPanel.APPEARANCE)
            )
            val group3 = listOf(
                SettingsEntryItem(L.drawable.lucide_ic_play, "Playback", if (settings.dataSaverStreaming) "Data Saver ON (${settings.dataSaverStreamingResolution}) · Resolution" else "Streaming resolution & Data Saver", SettingsPanel.PLAYBACK),
                SettingsEntryItem(R.drawable.ic_download, "Downloads", "Quality, Wi-Fi rule and saved notes", SettingsPanel.DOWNLOADS),
                SettingsEntryItem(R.drawable.ic_bible_flat, "Bible", "Default language (English & Luganda)", SettingsPanel.BIBLE),
                SettingsEntryItem(
                    L.drawable.lucide_ic_pencil,
                    "AI & Transcription",
                    if (AiAssistant.isConfigured(context)) "${AiAssistant.getProvider(context).label} · Ready to summarize devotions" else "Bring your own key (Gemini, Claude, ChatGPT)",
                    SettingsPanel.AI
                )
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
                SettingsEntryItem(
                    L.drawable.lucide_ic_refresh_cw,
                    "Check for updates",
                    "You have version ${BuildConfig.VERSION_NAME} (Build #${BuildConfig.VERSION_CODE})",
                    SettingsPanel.UPDATES
                ),
                SettingsEntryItem(L.drawable.lucide_ic_file_text, "Last crash report", "Read or share diagnostic log", SettingsPanel.CRASH)
            )
            EntryGroupCard(filterGroup(group4)) { item ->
                if (item.panel == SettingsPanel.UPDATES) {
                    Toast.makeText(context, "Checking for updates…", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        val fresh = AutoUpdater.checkForUpdate(context)
                        when {
                            fresh == null -> Toast.makeText(context, "Could not reach GitHub", Toast.LENGTH_SHORT).show()
                            fresh.isNewer -> {
                                AutoUpdater.downloadAndPromptInstall(context, fresh)
                                Toast.makeText(context, "Downloading Build #${fresh.buildNumber}…", Toast.LENGTH_SHORT).show()
                            }
                            else -> Toast.makeText(context, "You're on the latest build (#${BuildConfig.VERSION_CODE})", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    activePanel = item.panel
                }
            }
        } else {
            when (activePanel) {
                SettingsPanel.ACCOUNT -> {
                    Section(
                        title = "Jehovah Ezer Account",
                        hint = if (signedInEmail == null) "Sign in to sync messages, notes, and saved Bible verses." else "Signed in as $signedInEmail"
                    ) {
                        val cfg = androidx.compose.ui.platform.LocalConfiguration.current
                        val isPortraitPhone = cfg.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT && cfg.smallestScreenWidthDp < 600
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (isPortraitPhone) Alignment.Center else Alignment.CenterStart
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
                    }
                    if (!youtubeAccount.isNullOrBlank()) {
                        Section(
                            title = "Upload account",
                            hint = "Connected via Upload sheet: $youtubeAccount"
                        ) {}
                    }
                }
                SettingsPanel.YOUTUBE -> {
                    var statusText by remember {
                        mutableStateOf(
                            "${YouTubeChannelSync.DEFAULT_CHANNEL_TITLE} (${YouTubeChannelSync.DEFAULT_CHANNEL_HANDLE}) · ${YouTubeChannelSync.loadCachedMessages(context).size} videos synced into Library."
                        )
                    }
                    var syncing by remember { mutableStateOf(false) }

                    Section(
                        title = "Church YouTube channel",
                        hint = statusText
                    ) {
                        Text(
                            text = "Built into Jehovah Ezer and synced automatically whenever you open the app.",
                            style = Type.meta.copy(color = Ink.faint, fontSize = 12.sp),
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                        Tap(
                            onClick = {
                                if (!syncing) {
                                    syncing = true
                                    statusText = "Syncing ${YouTubeChannelSync.DEFAULT_CHANNEL_HANDLE}…"
                                    scope.launch {
                                        val res = YouTubeChannelSync.connectAndSync(context, YouTubeChannelSync.DEFAULT_CHANNEL_HANDLE)
                                        syncing = false
                                        res.onSuccess { list ->
                                            onYouTubeSynced(list)
                                            statusText = "${YouTubeChannelSync.DEFAULT_CHANNEL_TITLE} (${YouTubeChannelSync.DEFAULT_CHANNEL_HANDLE}) · ${list.size} videos synced into Library."
                                            Toast.makeText(context, "Synced ${list.size} videos", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            statusText = err.message ?: "Could not refresh channel videos right now."
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(Ink.monoSelectedBg)
                                    .padding(horizontal = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (syncing) "Syncing…" else "Sync now",
                                    style = Type.meta.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
                SettingsPanel.CLOUD -> {
                    var workerUrl by remember { mutableStateOf(CloudStorage.getWorkerUrl(context)) }
                    var token by remember { mutableStateOf(CloudStorage.getUploadToken(context)) }
                    var usage by remember { mutableStateOf(CloudStorage.loadCachedUsage(context)) }
                    var checking by remember { mutableStateOf(false) }
                    var cloudStatus by remember {
                        mutableStateOf(
                            if (CloudStorage.isConfigured(context)) {
                                if (usage.atCap) "Safety cap reached — delete old files to stay free."
                                else if (usage.nearCap) "Warning: storage is over 80% of the 9.5 GB cap."
                                else "Connected · Uploads stop automatically at 9.5 GB."
                            } else {
                                "Paste your Cloudflare Worker URL and Admin Upload Token."
                            }
                        )
                    }

                    val pct = (usage.percentUsed / 100.0).coerceIn(0.0, 1.0).toFloat()
                    val barColor = when {
                        usage.atCap -> Color(0xFFE53935)
                        usage.nearCap -> Color(0xFFF59E0B)
                        else -> Ink.accent
                    }

                    Section(
                        title = "Free-Tier Usage (9.5 GB Safety Cap)",
                        hint = "Cloudflare R2 gives 10 GB free with $0 egress. Uploads block automatically at 9.5 GB to help avoid card charges."
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${usage.usedLabel} / ${usage.maxLabel}",
                                    style = Type.label.copy(color = Ink.text)
                                )
                                Text(
                                    "${usage.fileCount} files · ${usage.percentUsed}%",
                                    style = Type.meta.copy(color = barColor)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Ink.text.copy(alpha = 0.12f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Section(
                        title = "Cloudflare Worker Connection",
                        hint = cloudStatus
                    ) {
                        Field(
                            value = workerUrl,
                            onValue = { workerUrl = it.trim() },
                            placeholder = "https://jehovah-ezer-cloud.your-sub.workers.dev",
                            leading = L.drawable.lucide_ic_link
                        )
                        Spacer(Modifier.height(10.dp))
                        Field(
                            value = token,
                            onValue = { token = it.trim() },
                            placeholder = "Admin Upload Token (optional for viewers)",
                            leading = L.drawable.lucide_ic_lock,
                            keyboardType = KeyboardType.Password
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Ink.monoSelectedBg)
                                    .clickable {
                                        if (checking) return@clickable
                                        CloudStorage.saveConfig(context, workerUrl, token)
                                        if (!CloudStorage.isConfigured(context)) {
                                            cloudStatus = "Enter a valid https:// Worker URL."
                                            return@clickable
                                        }
                                        checking = true
                                        cloudStatus = "Checking Cloudflare R2 & syncing…"
                                        scope.launch {
                                            val h = CloudStorage.fetchHealth(context)
                                            h.onSuccess { u ->
                                                usage = u
                                                CloudStorage.syncMessages(context).onSuccess { list ->
                                                    onCloudSynced(list)
                                                    cloudStatus = "Connected · ${u.usedLabel} / ${u.maxLabel} · ${list.size} items synced."
                                                    Toast.makeText(context, "Cloudflare synced", Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    cloudStatus = err.message ?: "Health OK, but message sync failed."
                                                }
                                            }.onFailure { err ->
                                                cloudStatus = err.message ?: "Could not reach Worker."
                                            }
                                            checking = false
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (checking) "Checking…" else "Save & Sync",
                                    style = Type.label.copy(color = Ink.monoSelectedFg)
                                )
                            }
                        }
                    }
                }
                SettingsPanel.APPEARANCE -> AppearancePanel(settings, onUpdateSettings)
                SettingsPanel.ADMIN, SettingsPanel.ADMIN_LOCK -> {
                    Section(
                        title = "Admin mode",
                        hint = if (isAdmin) {
                            "Unlocked on this device — you can upload, edit, and manage church content."
                        } else {
                            "Currently in Guest mode. Enter the admin lock to unlock Admin mode on this device only."
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isAdmin) Ink.surface else Ink.accent)
                                .clickable {
                                    if (isAdmin) {
                                        AdminLock.relock()
                                        onSetAdmin(false)
                                        Toast.makeText(context, "Returned to Guest mode", Toast.LENGTH_SHORT).show()
                                    } else {
                                        AdminLock.requireAdmin("Enter admin password or PIN") {
                                            onSetAdmin(true)
                                            Toast.makeText(context, "Admin mode unlocked", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (isAdmin) "Lock Admin mode" else "Unlock Admin mode",
                                style = Type.meta.copy(
                                    color = if (isAdmin) Ink.text else Ink.onAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    if (!isAdmin) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Admin Lock settings appear here once Admin mode is unlocked.",
                            style = Type.meta.copy(color = Ink.faint)
                        )
                    } else {
                    var pinDraft by remember { mutableStateOf("") }
                    var passDraft by remember { mutableStateOf("") }
                    var lockEnabled by remember { mutableStateOf(AdminLock.isEnabled()) }
                    var hasPass by remember { mutableStateOf(AdminLock.hasPassword()) }

                    Section(
                        title = "Admin PIN",
                        hint = if (lockEnabled) {
                            "Active · Required for + Upload, + Add devotion, and deleting content."
                        } else {
                            "Set a 4-digit PIN so only admins can upload or delete content."
                        }
                    ) {
                        Field(
                            value = pinDraft,
                            onValue = { pinDraft = it.filter(Char::isDigit).take(4) },
                            placeholder = if (lockEnabled) "Enter new 4-digit PIN" else "Create 4-digit PIN",
                            leading = L.drawable.lucide_ic_lock,
                            keyboardType = KeyboardType.NumberPassword
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (lockEnabled) 42.dp else 50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Ink.monoSelectedBg)
                                    .clickable {
                                        if (pinDraft.length == 4) {
                                            AdminLock.setPin(pinDraft)
                                            lockEnabled = true
                                            pinDraft = ""
                                            Toast.makeText(context, "Admin PIN saved", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Enter exactly 4 digits", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (lockEnabled) "Change PIN" else "Enable Lock",
                                    style = Type.meta.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.Bold)
                                )
                            }
                            if (lockEnabled) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Ink.surface2).grain()
                                        .clickable {
                                            AdminLock.requireAdmin("Enter current PIN to disable Admin Lock") {
                                                AdminLock.setPin(null)
                                                lockEnabled = false
                                                Toast.makeText(context, "Admin Lock disabled", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Disable", style = Type.meta.copy(color = Ink.danger, fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }

                    Section(
                        title = "Recovery password",
                        hint = if (hasPass) "Saved (SHA-256 digest) for forgotten PIN recovery." else "Optional backup password if an admin forgets the PIN."
                    ) {
                        Field(
                            value = passDraft,
                            onValue = { passDraft = it },
                            placeholder = if (hasPass) "Enter new password (4+ chars)" else "Backup password (4+ chars)",
                            keyboardType = KeyboardType.Password
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (hasPass) 42.dp else 50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Ink.surface2).grain()
                                    .clickable {
                                        if (passDraft.trim().length >= 4) {
                                            AdminLock.setPassword(passDraft)
                                            hasPass = true
                                            passDraft = ""
                                            Toast.makeText(context, "Recovery password saved", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Use at least 4 characters", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Save password", style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
                            }
                            if (hasPass) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Ink.surface2).grain()
                                        .clickable {
                                            AdminLock.setPassword(null)
                                            hasPass = false
                                            Toast.makeText(context, "Recovery password removed", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Remove", style = Type.meta.copy(color = Ink.muted, fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }

                    val timeoutLabels = AdminLock.TIMEOUTS.map { it.second }
                    val timeoutIdx = AdminLock.TIMEOUTS.indexOfFirst { it.first == AdminLock.timeout }.coerceAtLeast(0)
                    Section(
                        title = "Lock timeout (App & Sheets)",
                        hint = "One timer for both App Lock and protected sheet actions (+ Upload, + Add, Delete)."
                    ) {
                        BarChoices(
                            options = timeoutLabels,
                            selectedIndex = timeoutIdx,
                            onPick = { idx ->
                                val nextMs = AdminLock.TIMEOUTS[idx].first
                                val apply = {
                                    AdminLock.chooseTimeout(nextMs)
                                    Toast.makeText(context, "Lock timeout set to ${AdminLock.TIMEOUTS[idx].second}", Toast.LENGTH_SHORT).show()
                                }
                                if (lockEnabled) {
                                    AdminLock.requireAdmin("Enter admin PIN to change lock timeout") { apply() }
                                } else {
                                    apply()
                                }
                            }
                        )
                    }

                    if (lockEnabled && AdminLock.unlocked) {
                        Section(
                            title = "Session",
                            hint = "Admin access is currently unlocked."
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Ink.surface2).grain()
                                    .clickable {
                                        AdminLock.relock()
                                        Toast.makeText(context, "Admin locked", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Lock now", style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                    }
                }
                SettingsPanel.HOME -> {
                    ToggleSection(
                        title = "Featured this month card",
                        hint = "Show the featured devotional & resources card below Latest Message",
                        checked = settings.showFeaturedOnHome
                    ) { onUpdateSettings(settings.copy(showFeaturedOnHome = it)) }
                }
                SettingsPanel.PLAYBACK -> {
                    val saverOpts = listOf("240p", "360p", "480p", "720p")
                    Text("DATA SAVER", style = Type.overline.copy(color = Color(0xFFFF8C00)), modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                    ToggleSection(
                        title = "Data Saver (Streaming)",
                        hint = "Limits YouTube playback to ${settings.dataSaverStreamingResolution} (unless you manually pick a higher resolution in the player). R2 video and audio play normally until multi-resolution tiers are added. Overrides Streaming resolution below.",
                        checked = settings.dataSaverStreaming
                    ) { onUpdateSettings(settings.copy(dataSaverStreaming = it)) }

                    BarChoices(
                        options = saverOpts,
                        selectedIndex = saverOpts.indexOf(settings.dataSaverStreamingResolution).let { if (it >= 0) it else 2 },
                        onPick = { onUpdateSettings(settings.copy(dataSaverStreamingResolution = saverOpts[it])) }
                    )

                    Spacer(Modifier.height(14.dp))
                    val streamOpts = listOf("Auto", "1080p", "720p", "480p", "360p", "240p")
                    Text("QUALITY & PLAYER", style = Type.overline.copy(color = Color(0xFFFF8C00)), modifier = Modifier.padding(bottom = 6.dp))
                    Section(
                        title = "Streaming resolution",
                        hint = if (settings.dataSaverStreaming)
                            "Overridden by Data Saver (Streaming) — capped at ${settings.dataSaverStreamingResolution}. Turn it off above to change this."
                        else
                            "Preferred YouTube playback quality: ${settings.streamingResolution} (R2 videos & audio play normally)"
                    ) {
                        BarChoices(
                            options = streamOpts,
                            selectedIndex = streamOpts.indexOf(
                                if (settings.dataSaverStreaming) settings.dataSaverStreamingResolution else settings.streamingResolution
                            ).coerceAtLeast(0),
                            enabled = !settings.dataSaverStreaming,
                            onPick = { onUpdateSettings(settings.copy(streamingResolution = streamOpts[it])) }
                        )
                    }
                }
                SettingsPanel.DOWNLOADS -> {
                    val dlSaverOpts = listOf("240p", "360p", "480p", "720p")
                    Text("DATA SAVER", style = Type.overline.copy(color = Color(0xFFFF8C00)), modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                    ToggleSection(
                        title = "Data Saver (Downloads)",
                        hint = "Limits downloads to ${settings.dataSaverDownloadsResolution}. Overrides Download resolution below.",
                        checked = settings.dataSaverDownloads
                    ) { onUpdateSettings(settings.copy(dataSaverDownloads = it)) }

                    BarChoices(
                        options = dlSaverOpts,
                        selectedIndex = dlSaverOpts.indexOf(settings.dataSaverDownloadsResolution).let { if (it >= 0) it else 3 },
                        onPick = { onUpdateSettings(settings.copy(dataSaverDownloadsResolution = dlSaverOpts[it])) }
                    )

                    Spacer(Modifier.height(14.dp))
                    val dlOpts = listOf("1080p", "720p", "480p", "360p", "240p")
                    Text("PREFERRED DOWNLOAD", style = Type.overline.copy(color = Color(0xFFFF8C00)), modifier = Modifier.padding(bottom = 6.dp))
                    Section(
                        title = "Download resolution",
                        hint = if (settings.dataSaverDownloads)
                            "Overridden by Data Saver (Downloads) — capped at ${settings.dataSaverDownloadsResolution}. Turn it off above to change this."
                        else
                            "Current: ${settings.downloadResolution}"
                    ) {
                        BarChoices(
                            options = dlOpts,
                            selectedIndex = dlOpts.indexOf(
                                if (settings.dataSaverDownloads) settings.dataSaverDownloadsResolution else settings.downloadResolution
                            ).coerceAtLeast(1),
                            enabled = !settings.dataSaverDownloads,
                            onPick = { onUpdateSettings(settings.copy(downloadResolution = dlOpts[it])) }
                        )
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
                                Lc(icon = L.drawable.lucide_ic_trash_2, tint = Ink.danger, size = 22.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Clear!", style = Type.label.copy(color = Ink.danger, fontWeight = FontWeight.SemiBold))
                            }
                        }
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
                                Lc(icon = L.drawable.lucide_ic_trash_2, tint = Ink.danger, size = 22.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Clear cache", style = Type.label.copy(color = Ink.danger, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
                SettingsPanel.UPDATES -> {
                    var statusText by remember { mutableStateOf("Tap below to check GitHub for a newer Jehovah Ezer build.") }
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
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .background(Ink.monoSelectedBg)
                                    .padding(horizontal = 18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Check & update", style = Type.meta.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
                SettingsPanel.AI -> {
                    var provider by remember { mutableStateOf(AiAssistant.getProvider(context)) }
                    var keyInput by remember { mutableStateOf(AiAssistant.getApiKey(context, provider)) }
                    var modelInput by remember { mutableStateOf(AiAssistant.getModelOverride(context, provider)) }
                    var statusText by remember { mutableStateOf("") }
                    var testing by remember { mutableStateOf(false) }

                    val providers = AiProvider.values().toList()
                    val selectedIdx = providers.indexOf(provider).coerceAtLeast(0)

                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "Truncate long sermons or transcripts into short, church-ready devotions right inside Add devotion. Bring your own key: requests go straight from this phone to your chosen AI service and are billed to your account there.",
                            style = Type.body.copy(color = Ink.muted, lineHeight = 20.sp)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Service", style = Type.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold))
                            BarChoices(
                                options = providers.map { it.label },
                                selectedIndex = selectedIdx,
                                onPick = { idx ->
                                    val picked = providers[idx]
                                    provider = picked
                                    AiAssistant.setProvider(context, picked)
                                    keyInput = AiAssistant.getApiKey(context, picked)
                                    modelInput = AiAssistant.getModelOverride(context, picked)
                                    statusText = ""
                                }
                            )
                        }

                        if (provider != AiProvider.OFF) {
                            val hasSavedKey = AiAssistant.getApiKey(context, provider).isNotBlank()
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "${provider.label} key",
                                    style = Type.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    if (hasSavedKey) "Saved on this phone. Enter another key to replace it."
                                    else "Paste your ${provider.label} API key to enable AI devotion summaries.",
                                    style = Type.meta.copy(color = Ink.muted, fontSize = 13.sp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.weight(1f)) {
                                        Field(
                                            value = keyInput,
                                            onValue = { keyInput = it },
                                            placeholder = provider.keyHint,
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
                                        )
                                    }
                                    Tap(
                                        onClick = {
                                            AiAssistant.saveApiKey(context, provider, keyInput)
                                            statusText = "Saved ${provider.label} key"
                                            Toast.makeText(context, statusText, Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .background(Ink.surface)
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Lc(L.drawable.lucide_ic_lock, tint = Ink.text, size = 18.dp)
                                            Text("Save", style = Type.label.copy(fontWeight = FontWeight.SemiBold))
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Tap(
                                        onClick = {
                                            if (!testing) {
                                                AiAssistant.saveApiKey(context, provider, keyInput)
                                                testing = true
                                                statusText = "Testing key…"
                                                scope.launch {
                                                    val res = AiAssistant.testKey(context)
                                                    testing = false
                                                    statusText = res.getOrElse { it.message ?: "Test failed" }
                                                    Toast.makeText(context, statusText, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Ink.surface)
                                                .padding(vertical = 12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Lc(L.drawable.lucide_ic_check, tint = Ink.text, size = 18.dp)
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (testing) "Testing…" else "Test Key", style = Type.label.copy(fontWeight = FontWeight.SemiBold))
                                        }
                                    }
                                    Tap(
                                        onClick = {
                                            AiAssistant.removeApiKey(context, provider)
                                            keyInput = ""
                                            statusText = "Removed ${provider.label} key"
                                            Toast.makeText(context, statusText, Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Ink.surface)
                                                .padding(vertical = 12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Lc(L.drawable.lucide_ic_trash_2, tint = Ink.text, size = 18.dp)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Remove Key", style = Type.label.copy(fontWeight = FontWeight.SemiBold))
                                        }
                                    }
                                }

                                if (statusText.isNotBlank()) {
                                    Text(
                                        statusText,
                                        style = Type.meta.copy(
                                            color = if (statusText.startsWith("Key works") || statusText.startsWith("Saved")) Ink.download else Ink.muted
                                        )
                                    )
                                }

                                Spacer(Modifier.height(6.dp))
                                Text("Model", style = Type.title.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold))
                                Text(
                                    "Leave empty to use ${provider.defaultModel}. Type a model name to use that one instead.",
                                    style = Type.meta.copy(color = Ink.muted, fontSize = 13.sp, lineHeight = 19.sp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.weight(1f)) {
                                        Field(
                                            value = modelInput,
                                            onValue = { modelInput = it },
                                            placeholder = provider.defaultModel
                                        )
                                    }
                                    Tap(
                                        onClick = {
                                            AiAssistant.saveModelOverride(context, provider, modelInput)
                                            Toast.makeText(context, "Model saved", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(Ink.surface)
                                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                        ) {
                                            Text("Save", style = Type.label.copy(fontWeight = FontWeight.SemiBold))
                                        }
                                    }
                                }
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
            title = "Sign in to Jehovah Ezer",
            onDismiss = { showAuthSheet = false },
            rail = Ink.accent
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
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

    if (showDotsMenu) {
        BottomSheet(
            title = activePanel.title,
            onDismiss = { showDotsMenu = false },
            contentPadding = 0.dp
        ) {
            if (activePanel != SettingsPanel.ROOT) {
                com.fellowship.app.ui.components.SheetAction(
                    label = "All Settings",
                    hint = "Return to main settings list",
                    icon = L.drawable.lucide_ic_chevron_left,
                    onClick = {
                        activePanel = SettingsPanel.ROOT
                        showDotsMenu = false
                    }
                )
            }
            com.fellowship.app.ui.components.SheetAction(
                label = "Close Settings",
                hint = "Return to Jehovah Ezer",
                icon = L.drawable.lucide_ic_x,
                onClick = {
                    showDotsMenu = false
                    onClose()
                }
            )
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
                Lc(icon = item.icon, tint = Ink.text, size = 26.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.title, style = Type.title.copy(fontSize = 16.sp))
                    Spacer(Modifier.height(2.dp))
                    Text(text = item.subtitle, style = Type.meta.copy(color = Ink.faint))
                }
                Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.muted, size = 28.dp)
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
