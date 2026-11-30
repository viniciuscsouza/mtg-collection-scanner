package com.mtgscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Export bottom sheet: format selector with proper radio rings, full-width destination
 * segmented toggle (Save vs Share), and clear primary CTA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(onDismiss: () -> Unit, onPick: (format: String, save: Boolean) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var format by remember { mutableStateOf("manabox") }
    var save by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Exportar coleção",
                style = MaterialTheme.typography.titleLarge,
                color = Ink.Text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Arquivo CSV pronto para importar no seu gerenciador",
                style = MaterialTheme.typography.bodySmall,
                color = Ink.TextMuted,
            )
            Spacer(Modifier.height(18.dp))

            FormatRow(
                title = "ManaBox",
                sub = "Colunas: Name, Quantity, Set code, Collector number, Foil, Language",
                selected = format == "manabox",
            ) { format = "manabox" }
            Spacer(Modifier.height(10.dp))
            FormatRow(
                title = "Moxfield",
                sub = "Colunas: Count, Name, Edition, Condition, Language, Foil, Collector Number",
                selected = format == "moxfield",
            ) { format = "moxfield" }

            Spacer(Modifier.height(18.dp))

            // Full-width connected segmented toggle
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(panelShape)
                    .background(Ink.Surface)
                    .border(1.dp, Ink.Outline, panelShape),
            ) {
                SegButton(
                    label = "Salvar arquivo",
                    selected = save,
                    modifier = Modifier.weight(1f),
                    icon = { color -> AppIcons.Download(color = color, size = 16.dp) },
                ) { save = true }
                Box(
                    Modifier
                        .width(1.dp)
                        .height(46.dp)
                        .background(Ink.Outline),
                )
                SegButton(
                    label = "Compartilhar",
                    selected = !save,
                    modifier = Modifier.weight(1f),
                    icon = { color -> AppIcons.Share(color = color, size = 16.dp) },
                ) { save = false }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(panelShape)
                    .background(Ink.Brand)
                    .clickable { onPick(format, save) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (save) {
                    AppIcons.Download(color = Color.White, size = 18.dp)
                } else {
                    AppIcons.Share(color = Color.White, size = 18.dp)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (save) "Salvar CSV no aparelho" else "Compartilhar arquivo CSV",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun FormatRow(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(if (selected) Ink.SurfaceHigh else Ink.Surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Ink.Brand else Ink.Outline,
                shape = panelShape,
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Outlined radio ring + inner selection dot
        Box(
            Modifier
                .size(20.dp)
                .border(
                    width = 2.dp,
                    color = if (selected) Ink.Brand else Ink.TextMuted,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(Ink.Brand, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Ink.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = Ink.TextMuted,
            )
        }
    }
}

@Composable
private fun SegButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit,
    onClick: () -> Unit,
) {
    val fg = if (selected) Ink.Brand else Ink.TextMuted
    Row(
        modifier = modifier
            .height(46.dp)
            .background(if (selected) Ink.SurfaceHigh else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        icon(fg)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
        )
    }
}
