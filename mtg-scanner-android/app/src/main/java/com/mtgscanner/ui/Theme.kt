package com.mtgscanner.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mtgscanner.R

/**
 * Indigo HUD identity paired with standard Google/Android mobile typography:
 * - Noto Sans Display for screen titles, card names, and session counters.
 * - Roboto (with tabular numerals) for UI controls, body copy, and metadata.
 *
 * Raw hex colors live exclusively in this file.
 */
object Ink {
    val Brand = Color(0xFF1D3498)          // primary accent on light surfaces
    val BrandDeep = Color(0xFF16277A)      // pressed primary
    val Violet = Color(0xFF513792)         // secondary
    val Lavender = Color(0xFFA99AF0)       // active accent on dark HUD
    val Bracket = Color(0xFFFFFFFF)        // live viewfinder brackets
    val Bg = Color(0xFFFFFFFF)
    val Surface = Color(0xFFF6F4FC)        // soft tinted container
    val SurfaceHigh = Color(0xFFEAE6F8)    // selected rows, chips
    val Outline = Color(0xFFD8D2EC)        // subtle dividers & borders
    val Text = Color(0xFF171233)           // primary dark indigo text (15:1 on white)
    val TextMuted = Color(0xFF5F5773)      // secondary muted text (6.4:1 on white)
    val Bar = Color(0xFF171233)            // HUD top/bottom ink band
    val BarSurface = Color(0xFF251E4B)     // elevated surface on Bar
    val BarOutline = Color(0xFF3D3373)     // subtle border on Bar
    val BarText = Color(0xFFF3F0FB)        // primary text on Bar (15.9:1)
    val BarMuted = Color(0xFFB9AEF5)       // secondary text on Bar (8.9:1)
    val Success = Color(0xFF0E9F6E)        // confirmation state on light
    val SuccessOnDark = Color(0xFF34D399)  // confirmation state on Bar / live camera
    val WarningOnDark = Color(0xFFFBBF24)  // paused / pending attention on Bar
    val DangerOnDark = Color(0xFFFF8A80)   // destructive label on Bar (7.9:1)
    val Accent = Brand
    val Signal = Brand
    val Danger = Color(0xFFC62828)
}

val DisplayFontFamily = FontFamily(
    Font(R.font.noto_sans_display_regular, FontWeight.Normal),
    Font(R.font.noto_sans_display_medium, FontWeight.Medium),
    Font(R.font.noto_sans_display_semibold, FontWeight.SemiBold),
    Font(R.font.noto_sans_display_bold, FontWeight.Bold),
)

val UiFontFamily = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

private val scheme = lightColorScheme(
    primary = Ink.Brand,
    onPrimary = Color.White,
    secondary = Ink.Violet,
    onSecondary = Color.White,
    background = Ink.Bg,
    onBackground = Ink.Text,
    surface = Ink.Bg,
    onSurface = Ink.Text,
    surfaceVariant = Ink.SurfaceHigh,
    onSurfaceVariant = Ink.TextMuted,
    outline = Ink.Outline,
    error = Ink.Danger,
    onError = Color.White,
    scrim = Color(0x99171233),
)

private val type = Typography(
    // Session counter & hero metric
    displaySmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    ),
    // Screen & sheet titles (step 1: 18sp)
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.01).em,
    ),
    // Card names & row headings (step 1: 18sp, medium/semibold weight distinction)
    titleMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.01).em,
    ),
    // Body copy (step 2: 15sp)
    bodyMedium = TextStyle(
        fontFamily = UiFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = "tnum",
    ),
    // Buttons, primary pills, action labels (step 2: 15sp medium)
    labelLarge = TextStyle(
        fontFamily = UiFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.em,
        fontFeatureSettings = "tnum",
    ),
    // Metadata, counts, set/collector lines (step 3: 13sp minimum)
    bodySmall = TextStyle(
        fontFamily = UiFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.01.em,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun MtgTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}

val panelShape = RoundedCornerShape(10.dp)
val pillShape = RoundedCornerShape(50)

/**
 * Owns the system-bar look for one screen: dark = light icons over the ink HUD;
 * light = dark icons over the white splash.
 */
@Composable
fun SystemBarStyle(dark: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = (if (dark) Ink.Bar else Ink.Bg).toArgb()
            window.navigationBarColor = (if (dark) Ink.Bar else Ink.Bg).toArgb()
        }
    }
}
