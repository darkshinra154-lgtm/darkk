package com.digitalchat.admin.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.digitalchat.admin.R

// Shared Electric Indigo Social executive tokens (compatible symbol names)
val EmeraldPrimary = Color(0xFF818CF8)      // Electric Indigo primary
val EmeraldDeep = Color(0xFF4F46E5)         // Deep Indigo (light primary)
val IndigoStart = Color(0xFF4F46E5)
val IndigoEnd = Color(0xFF7C3AED)
val GoldAccent = Color(0xFFFBBF24)          // Executive Amber/Gold highlight
val DangerRed = Color(0xFFFB7185)           // Coral Rose destructive
val WarningAmber = Color(0xFFF59E0B)
val InfoBlue = Color(0xFF38BDF8)            // Sky Cyan telemetry
val SuccessGreen = Color(0xFF22C55E)

private val AdminDarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF0E1236),
    primaryContainer = Color(0xFF1E2552),
    onPrimaryContainer = Color(0xFFC7D2FE),
    secondary = InfoBlue,
    onSecondary = Color(0xFF06253A),
    secondaryContainer = Color(0xFF12304A),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = GoldAccent,
    onTertiary = Color(0xFF2C1B00),
    background = Color(0xFF090C16),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0F1423),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF171E33),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF06080F),
    surfaceContainerLow = Color(0xFF111628),
    surfaceContainer = Color(0xFF161D32),
    surfaceContainerHigh = Color(0xFF1D2640),
    surfaceContainerHighest = Color(0xFF263152),
    outline = Color(0xFF2E3A5C),
    outlineVariant = Color(0xFF1D2640),
    error = DangerRed,
    onError = Color(0xFF320512),
    errorContainer = Color(0xFF451624),
    onErrorContainer = Color(0xFFFFD4DF),
)

private val AdminLightColors = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    background = Color(0xFFF5F7FC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFECEFF7),
    onSurfaceVariant = Color(0xFF64748B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFEEF1F8),
    surfaceContainerHigh = Color(0xFFE3E8F4),
    surfaceContainerHighest = Color(0xFFD6DDF0),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE4E9F4),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF4C0519),
)

private val AdminShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

private fun isFontLoadable(context: Context, resId: Int): Boolean =
    runCatching { ResourcesCompat.getFont(context, resId) != null }.getOrDefault(false)

private fun buildAdminTypography(context: Context): Typography {
    val heading = if (isFontLoadable(context, R.font.readex_pro)) {
        FontFamily(
            Font(R.font.readex_pro, FontWeight.Normal),
            Font(R.font.readex_pro, FontWeight.Medium),
            Font(R.font.readex_pro, FontWeight.SemiBold),
            Font(R.font.readex_pro, FontWeight.Bold),
        )
    } else FontFamily.SansSerif
    val body = if (isFontLoadable(context, R.font.ibm_plex_sans_arabic)) {
        FontFamily(
            Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
            Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
            Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
            Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold),
        )
    } else FontFamily.SansSerif

    return Typography(
        headlineSmall = TextStyle(fontFamily = heading, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
        titleLarge = TextStyle(fontFamily = heading, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = heading, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = heading, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = heading, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 18.sp),
        labelMedium = TextStyle(fontFamily = heading, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 10.5.sp, lineHeight = 14.sp),
    )
}

@Composable
fun DigitalChatAdminTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val typography = remember(context) { buildAdminTypography(context) }
    MaterialTheme(
        colorScheme = if (darkTheme) AdminDarkColors else AdminLightColors,
        typography = typography,
        shapes = AdminShapes,
        content = content,
    )
}
