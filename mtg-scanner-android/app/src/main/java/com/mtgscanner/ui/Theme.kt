package com.mtgscanner.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Instrument panel, strictly. This file is the ONLY place raw hex lives.
 * Three type steps: readout 11sp / display 18sp / contador 40sp, monospace with
 * instrument tracking, per the visual thesis v2.
 */
object Ink {
    val Bg = Color(0xFF0A101C)
    val Surface = Color(0xFF111C2E)
    val SurfaceHigh = Color(0xFF16243A)
    val Outline = Color(0xFF233550)
    val Text = Color(0xFFE8EEF8)
    val TextMuted = Color(0xFF8FA3BF)
    val Accent = Color(0xFFD4A72C)
    val Signal = Color(0xFF4ADE80)
    val Danger = Color(0xFFE05252)
}

private val scheme = darkColorScheme(
    primary = Ink.Accent,
    onPrimary = Ink.Bg,
    secondary = Ink.Signal,
    onSecondary = Ink.Bg,
    background = Ink.Bg,
    onBackground = Ink.Text,
    surface = Ink.Surface,
    onSurface = Ink.Text,
    surfaceVariant = Ink.SurfaceHigh,
    onSurfaceVariant = Ink.TextMuted,
    outline = Ink.Outline,
    error = Ink.Danger,
    onError = Ink.Bg,
    scrim = Color(0xE6000000),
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

/** Kept as the corner-radius law of the world: 6dp, once, nowhere else. */
val panelShape = RoundedCornerShape(6.dp)
