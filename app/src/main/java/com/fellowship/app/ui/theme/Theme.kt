package com.fellowship.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PureBlack = Color(0xFF000000)
val DarkSurface = Color(0xFF121417)
val DarkCard = Color(0xFF181B20)
val DividerGray = Color(0xFF24282F)
val AccentBlue = Color(0xFF0084C9)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF9EA5B0)
val TextOnLight = Color(0xFF111317)
val TextOnLightMuted = Color(0xFF4F5661)

private val FellowshipColors = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = DarkSurface,
    onSurface = TextPrimary,
    surfaceVariant = DarkCard,
    onSurfaceVariant = TextSecondary,
)

@Composable
fun FellowshipTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FellowshipColors,
        content = content
    )
}
