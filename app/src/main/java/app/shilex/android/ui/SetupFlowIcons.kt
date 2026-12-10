package app.shilex.android.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** App-matched Cyan & Obsidian color palette for the 3-step Setup / Onboarding Flow. */
internal object SetupPalette {
    val Background = Color(0xFF0A0E15)
    val CardSurface = Color(0xFF111723).copy(alpha = 0.90f)
    val CardSolid = Color(0xFF151C28)
    val InputFill = Color(0xFF0D131F)
    val Gold = Color(0xFF4CD3EE)          // App primary cyan accent
    val GoldBorder = Color(0xFF4CD3EE).copy(alpha = 0.24f)
    val Amber = Color(0xFFB8EEFA)         // App primaryContainer bright cyan highlight
    val Orange = Color(0xFFFFB454)        // App tertiary warning/pending accent
    val SuccessGreen = Color(0xFF34D399)  // Crisp emerald granted/connected green
    val ErrorRed = Color(0xFFFF8A80)      // App error tint

    val TextPrimary = Color(0xFFE7ECF3)
    val TextSecondary = Color(0xFF9DB0C8)
    val TextMuted = Color(0xFF8E9AAE)
    val OnGold = Color(0xFF00222B)        // App onPrimary dark teal-navy
}

private val SetupDarkColorScheme = darkColorScheme(
    primary = SetupPalette.Gold,
    onPrimary = SetupPalette.OnGold,
    primaryContainer = Color(0xFF0D3440),
    onPrimaryContainer = SetupPalette.Amber,
    secondary = SetupPalette.TextSecondary,
    onSecondary = SetupPalette.OnGold,
    tertiary = SetupPalette.Orange,
    background = SetupPalette.Background,
    onBackground = SetupPalette.TextPrimary,
    surface = SetupPalette.CardSolid,
    onSurface = SetupPalette.TextPrimary,
    surfaceVariant = SetupPalette.CardSolid,
    onSurfaceVariant = SetupPalette.TextMuted,
    outline = Color(0xFF2A3445),
    outlineVariant = Color(0xFF1F2836),
    error = SetupPalette.ErrorRed,
)

private val SetupTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
internal fun SetupFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SetupDarkColorScheme,
        typography = SetupTypography,
    ) {
        Surface(
            color = SetupPalette.Background,
            contentColor = SetupPalette.TextPrimary,
            modifier = Modifier.fillMaxSize(),
            content = content,
        )
    }
}

// ============================================================================
// Exact Material Vector Glyphs (avoids heavy material-icons-extended APK bloat)
// ============================================================================

/** Material Psychology brain glyph. */
internal val PsychologyBrainIcon: ImageVector by lazy {
    ImageVector.Builder("Psychology", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(13f, 8.57f)
            curveToRelative(-0.79f, 0f, -1.43f, 0.64f, -1.43f, 1.43f)
            reflectiveCurveToRelative(0.64f, 1.43f, 1.43f, 1.43f)
            reflectiveCurveToRelative(1.43f, -0.64f, 1.43f, -1.43f)
            reflectiveCurveTo(13.79f, 8.57f, 13f, 8.57f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(13f, 3f)
            curveTo(9.25f, 3f, 6.2f, 5.94f, 6.02f, 9.64f)
            lineTo(4.1f, 12.2f)
            curveTo(3.85f, 12.53f, 4.09f, 13f, 4.5f, 13f)
            horizontalLineTo(6f)
            verticalLineToRelative(3f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(3f)
            horizontalLineToRelative(7f)
            verticalLineToRelative(-4.68f)
            curveToRelative(2.36f, -1.12f, 4f, -3.53f, 4f, -6.32f)
            curveTo(20f, 6.13f, 16.87f, 3f, 13f, 3f)
            close()
            moveTo(16f, 10f)
            curveToRelative(0f, 0.13f, -0.01f, 0.26f, -0.02f, 0.39f)
            lineToRelative(0.83f, 0.66f)
            curveToRelative(0.08f, 0.06f, 0.1f, 0.16f, 0.05f, 0.25f)
            lineToRelative(-0.8f, 1.39f)
            curveToRelative(-0.05f, 0.09f, -0.16f, 0.12f, -0.24f, 0.09f)
            lineToRelative(-0.99f, -0.4f)
            curveToRelative(-0.21f, 0.16f, -0.43f, 0.29f, -0.67f, 0.39f)
            lineTo(14f, 13.83f)
            curveToRelative(-0.01f, 0.1f, -0.1f, 0.17f, -0.2f, 0.17f)
            horizontalLineToRelative(-1.6f)
            curveToRelative(-0.1f, 0f, -0.18f, -0.07f, -0.2f, -0.17f)
            lineToRelative(-0.15f, -1.06f)
            curveToRelative(-0.25f, -0.1f, -0.47f, -0.23f, -0.68f, -0.39f)
            lineToRelative(-0.99f, 0.4f)
            curveToRelative(-0.09f, 0.03f, -0.2f, 0f, -0.25f, -0.09f)
            lineToRelative(-0.8f, -1.39f)
            curveToRelative(-0.05f, -0.08f, -0.03f, -0.19f, 0.05f, -0.25f)
            lineToRelative(0.84f, -0.66f)
            curveTo(10.01f, 10.26f, 10f, 10.13f, 10f, 10f)
            curveToRelative(0f, -0.13f, 0.02f, -0.27f, 0.04f, -0.39f)
            lineTo(9.19f, 8.95f)
            curveToRelative(-0.08f, -0.06f, -0.1f, -0.16f, -0.05f, -0.26f)
            lineToRelative(0.8f, -1.38f)
            curveToRelative(0.05f, -0.09f, 0.15f, -0.12f, 0.24f, -0.09f)
            lineToRelative(1f, 0.4f)
            curveToRelative(0.2f, -0.15f, 0.43f, -0.29f, 0.67f, -0.39f)
            lineTo(12f, 6.17f)
            curveTo(12.02f, 6.07f, 12.1f, 6f, 12.2f, 6f)
            horizontalLineToRelative(1.6f)
            curveToRelative(0.1f, 0f, 0.18f, 0.07f, 0.2f, 0.17f)
            lineToRelative(0.15f, 1.06f)
            curveToRelative(0.24f, 0.1f, 0.46f, 0.23f, 0.67f, 0.39f)
            lineToRelative(0.99f, -0.4f)
            curveToRelative(0.09f, -0.03f, 0.2f, 0f, 0.25f, 0.09f)
            lineToRelative(0.8f, 1.38f)
            curveToRelative(0.05f, 0.09f, 0.03f, 0.2f, -0.05f, 0.26f)
            lineToRelative(-0.85f, 0.66f)
            curveTo(15.99f, 9.73f, 16f, 9.86f, 16f, 10f)
            close()
        }
    }.build()
}

internal val VisibilityEyeIcon: ImageVector by lazy {
    ImageVector.Builder("Visibility", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 4.5f)
            curveTo(7f, 4.5f, 2.73f, 7.61f, 1f, 12f)
            curveToRelative(1.73f, 4.39f, 6f, 7.5f, 11f, 7.5f)
            reflectiveCurveToRelative(9.27f, -3.11f, 11f, -7.5f)
            curveToRelative(-1.73f, -4.39f, -6f, -7.5f, -11f, -7.5f)
            close()
            moveTo(12f, 17f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
            reflectiveCurveToRelative(2.24f, -5f, 5f, -5f)
            reflectiveCurveToRelative(5f, 2.24f, 5f, 5f)
            reflectiveCurveToRelative(-2.24f, 5f, -5f, 5f)
            close()
            moveTo(12f, 9f)
            curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f)
            reflectiveCurveToRelative(1.34f, 3f, 3f, 3f)
            reflectiveCurveToRelative(3f, -1.34f, 3f, -3f)
            reflectiveCurveToRelative(-1.34f, -3f, -3f, -3f)
            close()
        }
    }.build()
}

internal val VisibilityOffEyeIcon: ImageVector by lazy {
    ImageVector.Builder("VisibilityOff", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 7f)
            curveToRelative(2.76f, 0f, 5f, 2.24f, 5f, 5f)
            curveToRelative(0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
            lineToRelative(2.92f, 2.92f)
            curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
            curveToRelative(-1.73f, -4.39f, -6f, -7.5f, -11f, -7.5f)
            curveToRelative(-1.4f, 0f, -2.74f, 0.25f, -3.98f, 0.7f)
            lineToRelative(2.16f, 2.16f)
            curveTo(10.74f, 7.13f, 11.35f, 7f, 12f, 7f)
            close()
            moveTo(2f, 4.27f)
            lineToRelative(2.28f, 2.28f)
            lineToRelative(0.46f, 0.46f)
            curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1f, 12f)
            curveToRelative(1.73f, 4.39f, 6f, 7.5f, 11f, 7.5f)
            curveToRelative(1.55f, 0f, 3.03f, -0.3f, 4.38f, -0.84f)
            lineToRelative(0.42f, 0.42f)
            lineTo(19.73f, 22f)
            lineTo(21f, 20.73f)
            lineTo(3.27f, 3f)
            lineTo(2f, 4.27f)
            close()
            moveTo(7.53f, 9.8f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            curveToRelative(0.22f, 0f, 0.44f, -0.03f, 0.65f, -0.08f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
            curveToRelative(0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f)
            close()
        }
    }.build()
}

internal val SmsGlyph: ImageVector by lazy {
    ImageVector.Builder("Sms", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(20f, 2f)
            horizontalLineTo(4f)
            curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
            lineTo(2f, 22f)
            lineToRelative(4f, -4f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(9f, 11f)
            horizontalLineTo(7f)
            verticalLineTo(9f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            close()
            moveTo(13f, 11f)
            horizontalLineToRelative(-2f)
            verticalLineTo(9f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            close()
            moveTo(17f, 11f)
            horizontalLineToRelative(-2f)
            verticalLineTo(9f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            close()
        }
    }.build()
}

internal val GalleryPhotoGlyph: ImageVector by lazy {
    ImageVector.Builder("PhotoLibrary", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(21f, 19f)
            verticalLineTo(5f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineTo(5f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            close()
            moveTo(8.5f, 13.5f)
            lineToRelative(2.5f, 3.01f)
            lineTo(14.5f, 12f)
            lineToRelative(4.5f, 6f)
            horizontalLineTo(5f)
            lineToRelative(3.5f, -4.5f)
            close()
        }
    }.build()
}

internal val BluetoothGlyph: ImageVector by lazy {
    ImageVector.Builder("Bluetooth", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(17.71f, 7.71f)
            lineTo(12f, 2f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(7.59f)
            lineTo(6.41f, 5f)
            lineTo(5f, 6.41f)
            lineTo(10.59f, 12f)
            lineTo(5f, 17.59f)
            lineTo(6.41f, 19f)
            lineTo(11f, 14.41f)
            verticalLineTo(22f)
            horizontalLineToRelative(1f)
            lineToRelative(5.71f, -5.71f)
            lineToRelative(-4.3f, -4.29f)
            lineToRelative(4.3f, -4.29f)
            close()
            moveTo(13f, 5.83f)
            lineToRelative(1.88f, 1.88f)
            lineTo(13f, 9.59f)
            verticalLineTo(5.83f)
            close()
            moveTo(14.88f, 16.29f)
            lineTo(13f, 18.17f)
            verticalLineToRelative(-3.76f)
            lineToRelative(1.88f, 1.88f)
            close()
        }
    }.build()
}

internal val AccessibilityGlyph: ImageVector by lazy {
    ImageVector.Builder("Accessibility", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f)
            reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f)
            reflectiveCurveToRelative(-2f, -0.9f, -2f, -2f)
            reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            close()
            moveTo(21f, 9f)
            horizontalLineToRelative(-6f)
            verticalLineToRelative(13f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(-6f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(6f)
            horizontalLineTo(9f)
            verticalLineTo(9f)
            horizontalLineTo(3f)
            verticalLineTo(7f)
            horizontalLineToRelative(18f)
            verticalLineToRelative(2f)
            close()
        }
    }.build()
}
