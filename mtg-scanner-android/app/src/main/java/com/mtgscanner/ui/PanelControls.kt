package com.mtgscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PanelButton(label: String, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val bg = when {
        !enabled -> Panel.Panel.copy(alpha = 0.45f)
        danger -> Panel.Danger.copy(alpha = 0.85f)
        else -> Panel.Panel.copy(alpha = 0.95f)
    }
    val fg = when {
        !enabled -> Panel.Mute
        danger -> Panel.Bg
        else -> Panel.Ink
    }
    Box(
        Modifier
            .background(bg, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = PanelType.readout,
            color = fg,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun PanelButtonWide(
    label: String,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .background(
                if (danger) Panel.Danger.copy(alpha = 0.85f) else Panel.Panel.copy(alpha = 0.95f),
                RoundedCornerShape(6.dp),
            )
            .clickable { onClick() }
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = PanelType.readout, color = if (danger) Panel.Bg else Panel.Ink)
    }
}

@Composable
fun Modifier.clickableAction(onClick: () -> Unit): Modifier = this.clickable { onClick() }
