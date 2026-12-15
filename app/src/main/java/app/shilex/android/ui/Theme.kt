package app.shilex.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shilex.android.assistant.AssistantPersona

private val Dark = darkColorScheme(
    primary = Color(0xFF4CD3EE),
    onPrimary = Color(0xFF00222B),
    primaryContainer = Color(0xFF0D3440),
    onPrimaryContainer = Color(0xFFB8EEFA),
    secondary = Color(0xFF9DB0C8),
    tertiary = Color(0xFFFFB454),
    background = Color(0xFF0A0E15),
    onBackground = Color(0xFFE7ECF3),
    surface = Color(0xFF0A0E15),
    onSurface = Color(0xFFE7ECF3),
    surfaceVariant = Color(0xFF151C28),
    onSurfaceVariant = Color(0xFF8E9AAE),
    surfaceContainer = Color(0xFF111723),
    outline = Color(0xFF2A3445),
    outlineVariant = Color(0xFF1F2836),
    error = Color(0xFFFF8A80),
)

private val Light = lightColorScheme(
    primary = Color(0xFF00708A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD4F3FA),
    onPrimaryContainer = Color(0xFF00313D),
    secondary = Color(0xFF52627A),
    tertiary = Color(0xFFA35F00),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF111722),
    surface = Color(0xFFF5F7FA),
    onSurface = Color(0xFF111722),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF5B677A),
    surfaceContainer = Color(0xFFFFFFFF),
    outline = Color(0xFFD5DCE6),
    outlineVariant = Color(0xFFE4E9F0),
    error = Color(0xFFB3261E),
)

private val RafelDark = darkColorScheme(
    primary = Color(0xFFFFCA58),
    onPrimary = Color(0xFF231600),
    primaryContainer = Color(0xFF3A2906),
    onPrimaryContainer = Color(0xFFFFE5A8),
    secondary = Color(0xFFFF7EB6),
    tertiary = Color(0xFFFF9E44),
    background = Color(0xFF07060A),
    onBackground = Color(0xFFFBF5E8),
    surface = Color(0xFF0B0910),
    onSurface = Color(0xFFFBF5E8),
    surfaceVariant = Color(0xFF17131E),
    onSurfaceVariant = Color(0xFFC6B28D),
    surfaceContainer = Color(0xFF120F18),
    outline = Color(0xFF3D301A),
    outlineVariant = Color(0xFF282012),
    error = Color(0xFFFF8A80),
)

val LocalAssistantPersona = staticCompositionLocalOf { AssistantPersona.Jarvis }

val isRafel: Boolean
    @Composable
    @ReadOnlyComposable
    get() = LocalAssistantPersona.current == AssistantPersona.Rafel

private val Type = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
)

private val Corners = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/** Follows the phone's light or dark setting in JARVIS mode, and obsidian-gold luxury theme in RAFEL mode. */
@Composable
fun ShilexTheme(
    persona: AssistantPersona = AssistantPersona.Jarvis,
    content: @Composable () -> Unit,
) {
    val scheme = when (persona) {
        AssistantPersona.Rafel -> RafelDark
        AssistantPersona.Jarvis -> if (isSystemInDarkTheme()) Dark else Light
    }
    CompositionLocalProvider(LocalAssistantPersona provides persona) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Type,
            shapes = Corners,
            content = content,
        )
    }
}

// Short names the screens use; they follow light/dark mode and active persona.
val Accent: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
val Background: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
val Surface: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
val Muted: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Warning: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.tertiary
