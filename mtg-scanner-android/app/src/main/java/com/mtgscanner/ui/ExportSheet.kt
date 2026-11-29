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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Export redesigned as a bottom sheet: format radios with a one-line description of what
 * each file is for, then the save/share segment. Everything in theme type and colors.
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
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("EXPORTAR COLEÇÃO", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text("UM ARQUIVO, PRONTO PARA IMPORTAR", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(18.dp))

            FormatRow(
                title = "MANABOX",
                sub = "CSV: Nome, Quantidade, Set code, Nº coletor, Foil, Idioma",
                selected = format == "manabox",
            ) { format = "manabox" }
            Spacer(Modifier.height(8.dp))
            FormatRow(
                title = "MOXFIELD",
                sub = "CSV de coleção: Count, Name, Edition, Condition, Language, Foil",
                selected = format == "moxfield",
            ) { format = "moxfield" }

            Spacer(Modifier.height(18.dp))
            Row(
                Modifier
                    .border(1.dp, MaterialTheme.colorScheme.outline, panelShape),
            ) {
                SegButton("SALVAR", selected = save) { save = true }
                Box(Modifier.width(1.dp).height(40.dp).background(MaterialTheme.colorScheme.outline))
                SegButton("COMPARTILHAR", selected = !save) { save = false }
            }

            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Ink.Accent, panelShape)
                    .clickable { onPick(format, save) }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (save) "GERAR E SALVAR" else "GERAR E COMPARTILHAR",
                    style = MaterialTheme.typography.labelLarge,
                    color = Ink.Bg,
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
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                panelShape,
            )
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(16.dp)
                    .background(MaterialTheme.colorScheme.outline, shape = androidx.compose.foundation.shape.CircleShape),
            )
            if (selected) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(Ink.Accent, shape = androidx.compose.foundation.shape.CircleShape),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SegButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
            )
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 11.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
