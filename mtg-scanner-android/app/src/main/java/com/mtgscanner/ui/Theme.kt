package com.mtgscanner.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Indigo-tile identity, matched to the launcher icon (owner decision; supersedes the
 * orange attempt - white-on-#E56F01 measured 2.9:1, the contrast defect reported).
 * White surfaces; deep indigo #1D3498 is the single brand color (10.6:1 on white and
 * for white text on it); violet #513792 secondary (7.8:1); lavender only as decoration
 * on large elements. This file is the ONLY place raw hex lives.
 * Three type steps: readout 11sp / display 18sp / contador 40sp, monospace with
 * instrument tracking (the instrument bones survive; the paint changed).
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
    displaySmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        letterSpacing = 0.02.em,
    ),
)
@Composable
fun MtgTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
/** The corner-radius law of the world: 6dp, once, nowhere else. */
val panelShape = RoundedCornerShape(6.dp)
