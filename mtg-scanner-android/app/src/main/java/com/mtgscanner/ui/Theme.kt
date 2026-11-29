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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Indigo-tile identity with HUD bars (owner decision; supersedes the all-white chrome
 * of the redesign, which itself superseded the orange attempt). White content
 * surfaces; deep indigo #1D3498 stays the single brand accent (10.5:1 on white);
 * the top/bottom bands move to ink #171233 so the viewfinder HUD reads as an
 * instrument over the camera. Bar contrasts measured: BarText 15.9:1, BarMuted
 * 8.9:1, DangerOnDark 7.9:1. This file is the ONLY place raw hex lives.
 * Three type steps: readout 11/13sp / display 18sp / contador 24sp (shrunk from
 * 40sp, owner pass), monospace with instrument tracking.
 */
object Ink {
    val Brand = Color(0xFF1D3498)        // primary: CTAs, names, links, LED ok, check
    val BrandDeep = Color(0xFF16277A)    // pressed
    val Violet = Color(0xFF513792)       // secondary
    val Lavender = Color(0xFFA99AF0)     // decoration/large only - loading LED, idle guides
    val Bracket = Color(0xFFFFFFFF)      // the viewfinder brackets ARE the brand - on camera
    val Bg = Color(0xFFFFFFFF)
    val Surface = Color(0xFFF6F4FC)      // cool off-white chips/sheets
    val SurfaceHigh = Color(0xFFEAE6F8)  // selected rows, pills
    val Outline = Color(0xFFD8D2EC)      // hairlines in pale violet-gray
    val Text = Color(0xFF171233)         // near-black indigo, 15:1 on white
    val TextMuted = Color(0xFF5F5773)    // 6.4:1 on white
    val Bar = Color(0xFF171233)          // HUD band ink: scrims, page header, page footer
    val BarText = Color(0xFFF3F0FB)      // primary text on Bar - 15.9:1 measured
    val BarMuted = Color(0xFFB9AEF5)     // secondary text on Bar - 8.9:1 measured
    val DangerOnDark = Color(0xFFFF8A80) // danger label on Bar - 7.9:1 measured
    val Accent = Brand
    val Signal = Brand
    val Danger = Color(0xFFC62828)
}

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
    scrim = Color(0x99FFFFFF),
)

private val type = Typography(
    // display: card names, screen titles
    titleLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 0.08.em,
    ),
    // readout: labels, metadata
    bodySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 0.12.em,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        letterSpacing = 0.08.em,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.10.em,
    ),
    // row titles: the primary datum of the collection list sits between metadata
    // (11sp) and screen titles (18sp) - judge F1
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = 0.06.em,
    ),
    // contador: session readout. 40sp competed with the cards; 24sp keeps it the
    // loudest datum on the HUD without covering the viewfinder (owner pass)
    displaySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = 0.02.em,
    ),
)
@Composable
fun MtgTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
/** The corner-radius law of the world: 6dp, once, nowhere else. */
val panelShape = RoundedCornerShape(6.dp)

/**
 * Owns the system-bar look for one screen: dark = light icons, the bars sit over the
 * ink HUD; light = dark icons, the white splash. API 35+ ignores the colors (edge-to-
 * edge is forced and the scrims draw behind the bars); on API 26..34 the window bars
 * take the same ink/white so the bands stay continuous with the HUD.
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
