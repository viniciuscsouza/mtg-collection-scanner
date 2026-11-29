package com.mtgscanner.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Instrument panel world: precise, calm, a little dangerous.
// One rule broken on purpose: the recognized card name is printed in accent amber
// instead of ink, because it is the only thing the scanner says.
object Panel {
    val Bg = Color(0xFF0B1220)
    val Panel = Color(0xFF142238)
    val Ink = Color(0xFFE8EEF8)
    val Mute = Color(0xFF8FA3BF)
    val Accent = Color(0xFFD4A72C)
    val Signal = Color(0xFF4ADE80)
    val Hairline = Color(0xFF24364F)
    val Danger = Color(0xFFE05252)
}

object PanelType {
    val display = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        letterSpacing = 0.08.em,
    )
    val readout = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        letterSpacing = 0.12.em,
    )
    val giant = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 56.sp,
        letterSpacing = 0.02.em,
    )
}
