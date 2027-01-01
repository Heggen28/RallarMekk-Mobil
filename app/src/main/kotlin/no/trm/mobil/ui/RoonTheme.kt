package no.trm.mobil.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object RoonColors {
    val Background = Color(0xFF121316)
    val Surface = Color(0xFF191B20)
    val SurfaceElevated = Color(0xFF21242C)
    val FooterBg = Color(0xFF15171C)
    val Hairline = Color(0xFF282C36)

    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)

    val Accent = Color(0xFFE5E7EB)
    val RoonGold = Color(0xFFC9A46B)
    val BrandMarkRed = Color(0xFF8E3422)
    val SignalViolet = Color(0xFFA78BFA)
    val TunnelCyan = Color(0xFF38BDF8)
    val LosslessGreen = Color(0xFF4ADE80)
    val WarningAmber = Color(0xFFFBBF24)
    val ErrorRed = Color(0xFFF87171)

    // Diskrete tjeneste-aksenter inne i hver fane
    val TidalCyan = Color(0xFF2DD4BF)
    val SpotifyGreen = Color(0xFF1DB954)
    val YouTubeRed = Color(0xFFFF4E45)
    val NrkBlue = Color(0xFF00B7FF)
    val StorytelOrange = Color(0xFFFF5A1F)
    val PocketCoral = Color(0xFFF43E37)
}

private val RoonDarkScheme = darkColorScheme(
    primary = RoonColors.Accent,
    onPrimary = Color(0xFF111215),
    secondary = RoonColors.SignalViolet,
    onSecondary = Color(0xFF111215),
    background = RoonColors.Background,
    onBackground = RoonColors.TextPrimary,
    surface = RoonColors.Surface,
    onSurface = RoonColors.TextPrimary,
    surfaceVariant = RoonColors.SurfaceElevated,
    onSurfaceVariant = RoonColors.TextSecondary,
    outline = RoonColors.Hairline
)

private val RoonTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = RoonColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        color = RoonColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = RoonColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = RoonColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = RoonColors.TextSecondary
    )
)

@Composable
fun RallarMekkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RoonDarkScheme,
        typography = RoonTypography,
        content = content
    )
}
