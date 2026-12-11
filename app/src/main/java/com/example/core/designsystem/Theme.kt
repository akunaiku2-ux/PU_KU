package com.example.core.designsystem

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap"),
    DUSK("Senja"),
    OLED("Pure OLED")
}

val LocalReduceMotion = compositionLocalOf { false }

private val AcademicLightScheme = lightColorScheme(
    primary = Color(0xFF0F5E55),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA2F2E4),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E2),
    onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF7D5700),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDEA8),
    onTertiaryContainer = Color(0xFF271900),
    background = Color(0xFFF5FAF8),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF5FAF8),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDAE5E1),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF5F2),
    surfaceContainer = Color(0xFFE9EFEC),
    surfaceContainerHigh = Color(0xFFE3E9E7),
    surfaceContainerHighest = Color(0xFFDDE4E1),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val AcademicDarkScheme = darkColorScheme(
    primary = Color(0xFF86D6C8),
    onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005048),
    onPrimaryContainer = Color(0xFFA2F2E4),
    secondary = Color(0xFFB1CCC5),
    onSecondary = Color(0xFF1C3530),
    secondaryContainer = Color(0xFF334B46),
    onSecondaryContainer = Color(0xFFCCE8E2),
    tertiary = Color(0xFFF6BE49),
    onTertiary = Color(0xFF422C00),
    tertiaryContainer = Color(0xFF5F4100),
    onTertiaryContainer = Color(0xFFFFDEA8),
    background = Color(0xFF0E1513),
    onBackground = Color(0xFFDDE4E1),
    surface = Color(0xFF0E1513),
    onSurface = Color(0xFFDDE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceContainerLowest = Color(0xFF090F0E),
    surfaceContainerLow = Color(0xFF171D1B),
    surfaceContainer = Color(0xFF1B211F),
    surfaceContainerHigh = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF303634),
    outline = Color(0xFF89938F),
    outlineVariant = Color(0xFF3F4946),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private fun ColorScheme.dusk(): ColorScheme {
    fun lift(c: Color, k: Float) = lerp(c, onSurface, k)
    return copy(
        background = lift(surface, 0.07f),
        surface = lift(surface, 0.07f),
        surfaceDim = lift(surface, 0.07f),
        surfaceContainerLowest = lift(surfaceContainerLowest, 0.05f),
        surfaceContainerLow = lift(surfaceContainerLow, 0.08f),
        surfaceContainer = lift(surfaceContainer, 0.08f),
        surfaceContainerHigh = lift(surfaceContainerHigh, 0.09f),
        surfaceContainerHighest = lift(surfaceContainerHighest, 0.10f),
        surfaceVariant = lift(surfaceVariant, 0.10f),
        surfaceBright = lift(surfaceBright, 0.10f)
    )
}

private fun ColorScheme.oled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0E0D),
    surfaceContainer = Color(0xFF111615),
    surfaceContainerHigh = Color(0xFF19201E),
    surfaceContainerHighest = Color(0xFF222A28)
)

val ColorScheme.isLight: Boolean
    get() = background.luminance() > 0.5f

val DisplayFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val BodyFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val MonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun ramaTypography(): Typography = Typography().run {
    Typography(
        displayLarge = displayLarge.copy(fontFamily = DisplayFontFamily),
        displayMedium = displayMedium.copy(fontFamily = DisplayFontFamily),
        displaySmall = displaySmall.copy(fontFamily = DisplayFontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = BodyFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = BodyFontFamily),
        bodySmall = bodySmall.copy(fontFamily = BodyFontFamily),
        labelLarge = labelLarge.copy(fontFamily = BodyFontFamily, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = BodyFontFamily, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = BodyFontFamily, fontWeight = FontWeight.Medium),
        displayLargeEmphasized = displayLargeEmphasized.copy(fontFamily = DisplayFontFamily),
        displayMediumEmphasized = displayMediumEmphasized.copy(fontFamily = DisplayFontFamily),
        displaySmallEmphasized = displaySmallEmphasized.copy(fontFamily = DisplayFontFamily),
        headlineLargeEmphasized = headlineLargeEmphasized.copy(fontFamily = DisplayFontFamily),
        headlineMediumEmphasized = headlineMediumEmphasized.copy(fontFamily = DisplayFontFamily),
        headlineSmallEmphasized = headlineSmallEmphasized.copy(fontFamily = DisplayFontFamily),
        titleLargeEmphasized = titleLargeEmphasized.copy(fontFamily = DisplayFontFamily),
        titleMediumEmphasized = titleMediumEmphasized.copy(fontFamily = DisplayFontFamily),
        titleSmallEmphasized = titleSmallEmphasized.copy(fontFamily = DisplayFontFamily),
        bodyLargeEmphasized = bodyLargeEmphasized.copy(fontFamily = BodyFontFamily),
        bodyMediumEmphasized = bodyMediumEmphasized.copy(fontFamily = BodyFontFamily),
        bodySmallEmphasized = bodySmallEmphasized.copy(fontFamily = BodyFontFamily),
        labelLargeEmphasized = labelLargeEmphasized.copy(fontFamily = BodyFontFamily),
        labelMediumEmphasized = labelMediumEmphasized.copy(fontFamily = BodyFontFamily),
        labelSmallEmphasized = labelSmallEmphasized.copy(fontFamily = BodyFontFamily),
    )
}

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private object InstantMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RamaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.DUSK, ThemeMode.OLED -> true
    }

    val context = LocalContext.current
    val baseScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (useDark) AcademicDarkScheme else AcademicLightScheme
    }

    val finalScheme = when (themeMode) {
        ThemeMode.DUSK -> baseScheme.dusk()
        ThemeMode.OLED -> baseScheme.oled()
        else -> baseScheme
    }

    val motion = if (reduceMotion) InstantMotion else MotionScheme.expressive()

    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialExpressiveTheme(
            colorScheme = finalScheme,
            motionScheme = motion,
            typography = ramaTypography(),
            content = content
        )
    }
}
