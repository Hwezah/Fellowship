package com.fellowship.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.fellowship.app.R
import kotlin.math.pow
import kotlin.random.Random

@OptIn(ExperimentalTextApi::class)
private fun flex(weight: Int) = Font(
    R.font.google_sans_flex,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

val Sans: FontFamily = try {
    FontFamily(
        flex(400),
        flex(500),
        flex(600),
        flex(700),
        flex(800)
    )
} catch (_: Throwable) {
    FontFamily.SansSerif
}

object Motion {
    fun <T> spatial() = spring<T>(dampingRatio = 0.85f, stiffness = 600f)
    fun <T> effects() = tween<T>(durationMillis = 180)
    fun <T> press() = tween<T>(durationMillis = 120)
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    AMOLED("AMOLED"),
    LIGHT("Warm Paper")
}

/** WatchHub bottom bar shapes (keeps Fellowship's exact nav icons). */
enum class NavStyle(val label: String) {
    PILL_COMPACT("Pill"),
    PILL_SPLIT("Split Pill"),
    FLAT("Flat")
}

/** WatchHub Tab Bar Look. */
enum class NavGlassStyle(val label: String) {
    FROSTED("Frosted"),
    GLASS("Glass"),
    GRADIENT("Gradient")
}

/** WatchHub Active Tab style (including Mono: pure white/black pill + inverted icon). */
enum class NavActiveStyle(val label: String) {
    FROSTED_GREY("Frosted Grey"),
    SUBTLE("Subtle"),
    ACCENT("Accent"),
    MONO("Mono")
}

/** WatchHub Active Tab Icon tint. */
enum class NavActiveIcon(val label: String) {
    ACCENT("Accent"),
    WHITE("White")
}

enum class BibleLangMode(val label: String) {
    BOTH("Both"),
    ENGLISH("English"),
    LUGANDA("Luganda")
}

data class AccentShade(val name: String, val color: Color)

val ACCENT_SHADES = listOf(
    AccentShade("Red", Color(0xFF781317)),
    AccentShade("Teal", Color(0xFF00897B)),
    AccentShade("Deep Orange", Color(0xFFD84315)),
    AccentShade("Amber", Color(0xFFC77700)),
    AccentShade("Rust", Color(0xFF9A4A2E)),
    AccentShade("Dusty Rose", Color(0xFF9A6B72)),
    AccentShade("Olive", Color(0xFF6B6E3A)),
    AccentShade("Sage", Color(0xFF6E8B74)),
    AccentShade("Slate", Color(0xFF4A5D6E)),
    AccentShade("Grey", Color(0xFF5F6368)),
    AccentShade("Sand", Color(0xFFC8B89A)),
    AccentShade("White", Color(0xFFECECEC))
)

val BG_GRADIENTS = listOf("None", "Blue", "Sunset", "Ocean", "Aurora", "Berry", "Tropical", "Neon", "Solar")

fun bgGradientSwatch(preset: String): List<Color>? = when (preset) {
    "Blue" -> listOf(Color(0xFF0A5A96), Color(0xFF040A12))
    "Sunset" -> listOf(Color(0xFFFF5E3A), Color(0xFFE040FB), Color(0xFFFFB800))
    "Ocean" -> listOf(Color(0xFF00B4FF), Color(0xFF5B5CE6), Color(0xFF00E5B8))
    "Aurora" -> listOf(Color(0xFF00E676), Color(0xFF2979FF), Color(0xFFB388FF))
    "Berry" -> listOf(Color(0xFFFF2D87), Color(0xFF7C4DFF), Color(0xFFFF5252))
    "Tropical" -> listOf(Color(0xFF00F5D4), Color(0xFFFF6D00), Color(0xFFFEE440))
    "Neon" -> listOf(Color(0xFFFF00A8), Color(0xFF00E5FF), Color(0xFF7B2FF7))
    "Solar" -> listOf(Color(0xFFFF3D00), Color(0xFFFFEA00), Color(0xFFFF1744))
    else -> null
}

fun readsDark(color: Color): Boolean {
    fun channel(c: Float): Double =
        if (c <= 0.03928f) (c / 12.92) else ((c + 0.055) / 1.055).pow(2.4)
    val lum = 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    return lum > 0.4
}

data class InkPalette(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val stroke: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    val download: Color,
    val warn: Color,
    val danger: Color,
    val accent: Color,
    val plain: Boolean = false
) {
    val onAccent: Color get() = if (readsDark(accent)) Color(0xFF141414) else Color.White
    val monoSelectedBg: Color get() = if (isDark) Color.White else Color.Black
    val monoSelectedFg: Color get() = if (isDark) Color.Black else Color.White
}

var Ink by mutableStateOf(buildInk(ThemeMode.AMOLED, Color(0xFF781317), plain = true))

fun buildInk(mode: ThemeMode, accent: Color, plain: Boolean): InkPalette = when (mode) {
    ThemeMode.DARK -> InkPalette(
        isDark = true,
        isAmoled = false,
        bg = Color(0xFF0A0A0A),
        surface = Color(0xFF181818),
        surface2 = Color(0xFF262626),
        stroke = Color(0xFF333333),
        text = Color.White,
        muted = Color(0xFFB3B3B3),
        faint = Color(0xFF7A7A7A),
        download = Color(0xFF00F07A),
        warn = Color(0xFFFFB340),
        danger = Color(0xFFFF4B6E),
        accent = accent,
        plain = plain
    )
    ThemeMode.AMOLED -> InkPalette(
        isDark = true,
        isAmoled = true,
        bg = Color(0xFF000000),
        surface = Color(0xFF080808),
        surface2 = Color(0xFF121212),
        stroke = Color(0xFF1E1E1E),
        text = Color.White,
        muted = Color(0xFFCCCCCC),
        faint = Color(0xFF888888),
        download = Color(0xFF00F07A),
        warn = Color(0xFFFFB340),
        danger = Color(0xFFFF4B6E),
        accent = accent,
        plain = plain
    )
    ThemeMode.LIGHT -> InkPalette(
        isDark = false,
        isAmoled = false,
        bg = Color(0xFFEAE5DF),
        surface = Color(0xFFFFFFFF),
        surface2 = Color(0xFFE0D9D2),
        stroke = Color(0xFFDDD5CE),
        text = Color(0xFF141414),
        muted = Color(0xFF575757),
        faint = Color(0xFF8A8A8A),
        download = Color(0xFF13703A),
        warn = Color(0xFFB26A00),
        danger = Color(0xFF781317),
        accent = accent,
        plain = plain
    )
}

object Type {
    val hero: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp, color = Ink.text)
    val display: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp, color = Ink.text)
    val title: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp, color = Ink.text)
    val body: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp, color = Ink.muted)
    val label: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp, color = Ink.text)
    val meta: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, color = Ink.muted)
    val overline: TextStyle get() = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.4.sp, color = Ink.faint)
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentName: String = "Red",
    val bgGradient: String = "Blue",
    val filmGrain: Boolean = false,
    val navStyle: NavStyle = NavStyle.PILL_SPLIT,
    val navGlassStyle: NavGlassStyle = NavGlassStyle.FROSTED,
    val navActiveStyle: NavActiveStyle = NavActiveStyle.MONO,
    val navActiveIcon: NavActiveIcon = NavActiveIcon.WHITE,
    val largeMessageCards: Boolean = true,
    val joinedCards: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val showFeaturedOnHome: Boolean = true,
    val miniPlayerEnabled: Boolean = true,
    val bibleLang: BibleLangMode = BibleLangMode.BOTH,
    val streamingResolution: String = "Auto",
    val downloadResolution: String = "720p",
    val dataSaver: Boolean = false,
    val dataSaverResolution: String = "480p",
    val dataSaverStreaming: Boolean = false,
    val dataSaverStreamingResolution: String = "480p",
    val dataSaverDownloads: Boolean = false,
    val dataSaverDownloadsResolution: String = "720p"
)

object SettingsStore {
    private const val PREFS = "fellowship_settings"

    fun load(context: Context): AppSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppSettings(
            themeMode = runCatching { ThemeMode.valueOf(p.getString("themeMode", ThemeMode.AMOLED.name)!!) }.getOrDefault(ThemeMode.AMOLED),
            accentName = p.getString("accentName", "Red") ?: "Red",
            bgGradient = p.getString("bgGradient", "Blue") ?: "Blue",
            filmGrain = p.getBoolean("filmGrain", false),
            navStyle = runCatching { NavStyle.valueOf(p.getString("navStyle", NavStyle.PILL_SPLIT.name)!!) }.getOrDefault(NavStyle.PILL_SPLIT),
            navGlassStyle = runCatching { NavGlassStyle.valueOf(p.getString("navGlassStyle", NavGlassStyle.FROSTED.name)!!) }.getOrDefault(NavGlassStyle.FROSTED),
            navActiveStyle = runCatching { NavActiveStyle.valueOf(p.getString("navActiveStyle", NavActiveStyle.MONO.name)!!) }.getOrDefault(NavActiveStyle.MONO),
            navActiveIcon = runCatching { NavActiveIcon.valueOf(p.getString("navActiveIcon", NavActiveIcon.WHITE.name)!!) }.getOrDefault(NavActiveIcon.WHITE),
            largeMessageCards = p.getBoolean("largeMessageCards", true),
            joinedCards = p.getBoolean("joinedCards", false),
            wifiOnlyDownloads = p.getBoolean("wifiOnlyDownloads", true),
            showFeaturedOnHome = p.getBoolean("showFeaturedOnHome", true),
            miniPlayerEnabled = p.getBoolean("miniPlayerEnabled", true),
            bibleLang = runCatching { BibleLangMode.valueOf(p.getString("bibleLang", BibleLangMode.BOTH.name)!!) }.getOrDefault(BibleLangMode.BOTH),
            streamingResolution = p.getString("streamingResolution", "Auto") ?: "Auto",
            downloadResolution = p.getString("downloadResolution", "720p") ?: "720p",
            dataSaver = p.getBoolean("dataSaver", false),
            dataSaverResolution = p.getString("dataSaverResolution", "480p") ?: "480p",
            dataSaverStreaming = p.getBoolean("dataSaverStreaming", p.getBoolean("dataSaver", false)),
            dataSaverStreamingResolution = p.getString("dataSaverStreamingResolution", p.getString("dataSaverResolution", "480p")) ?: "480p",
            dataSaverDownloads = p.getBoolean("dataSaverDownloads", p.getBoolean("dataSaver", false)),
            dataSaverDownloadsResolution = p.getString("dataSaverDownloadsResolution", "720p") ?: "720p"
        )
    }

    fun save(context: Context, s: AppSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("themeMode", s.themeMode.name)
            .putString("accentName", s.accentName)
            .putString("bgGradient", s.bgGradient)
            .putBoolean("filmGrain", s.filmGrain)
            .putString("navStyle", s.navStyle.name)
            .putString("navGlassStyle", s.navGlassStyle.name)
            .putString("navActiveStyle", s.navActiveStyle.name)
            .putString("navActiveIcon", s.navActiveIcon.name)
            .putBoolean("largeMessageCards", s.largeMessageCards)
            .putBoolean("joinedCards", s.joinedCards)
            .putBoolean("wifiOnlyDownloads", s.wifiOnlyDownloads)
            .putBoolean("showFeaturedOnHome", s.showFeaturedOnHome)
            .putBoolean("miniPlayerEnabled", s.miniPlayerEnabled)
            .putString("bibleLang", s.bibleLang.name)
            .putString("streamingResolution", s.streamingResolution)
            .putString("downloadResolution", s.downloadResolution)
            .putBoolean("dataSaver", s.dataSaverStreaming || s.dataSaverDownloads)
            .putString("dataSaverResolution", s.dataSaverStreamingResolution)
            .putBoolean("dataSaverStreaming", s.dataSaverStreaming)
            .putString("dataSaverStreamingResolution", s.dataSaverStreamingResolution)
            .putBoolean("dataSaverDownloads", s.dataSaverDownloads)
            .putString("dataSaverDownloadsResolution", s.dataSaverDownloadsResolution)
            .apply()
    }
}

private val grainBrushCache: ShaderBrush by lazy {
    val n = 192
    val r = Random(42)
    val px = IntArray(n * n) {
        val v = if (r.nextBoolean()) 255 else 0
        android.graphics.Color.argb(r.nextInt(0, 22), v, v, v)
    }
    val bmp = Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
    ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

fun Modifier.grain(force: Boolean = false): Modifier = this.drawBehind {
    if (force || !Ink.plain) {
        drawRect(brush = grainBrushCache)
    }
}

fun Modifier.ambientBg(preset: String): Modifier = this.drawBehind {
    drawRect(color = Ink.bg)
    val swatch = bgGradientSwatch(preset) ?: return@drawBehind
    val a1 = if (Ink.isDark) 0.20f else 0.14f
    val a2 = if (Ink.isDark) 0.09f else 0.06f
    val aTail = if (Ink.isDark) 0.025f else 0.015f
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to swatch[0].copy(alpha = a1),
                0.35f to swatch[1].copy(alpha = a2),
                0.68f to swatch[1].copy(alpha = aTail),
                1.00f to Color.Transparent
            ),
            endY = size.height * 0.92f
        )
    )
}

@Composable
fun FellowshipTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val accent = ACCENT_SHADES.find { it.name == settings.accentName }?.color ?: Color(0xFF781317)
    Ink = buildInk(settings.themeMode, accent, plain = !settings.filmGrain)

    val colors = if (Ink.isDark) {
        darkColorScheme(
            primary = Ink.accent,
            onPrimary = Ink.onAccent,
            background = Ink.bg,
            onBackground = Ink.text,
            surface = Ink.surface,
            onSurface = Ink.text,
            surfaceVariant = Ink.surface2,
            onSurfaceVariant = Ink.muted
        )
    } else {
        lightColorScheme(
            primary = Ink.accent,
            onPrimary = Ink.onAccent,
            background = Ink.bg,
            onBackground = Ink.text,
            surface = Ink.surface,
            onSurface = Ink.text,
            surfaceVariant = Ink.surface2,
            onSurfaceVariant = Ink.muted
        )
    }

    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
