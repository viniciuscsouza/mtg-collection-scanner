package com.mtgscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The export area of the brief: pick a format, pick save or share. Save defaults - the
 * owner asked to keep the file on the device, not only to hand it to another app.
 */
@Composable
fun ExportSheet(onDismiss: () -> Unit, onPick: (format: String, save: Boolean) -> Unit) {
    val save = remember { mutableStateOf(true) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel.Bg)
            .padding(20.dp),
    ) {
        Text("EXPORTAR COLECAO", style = PanelType.display, color = Panel.Ink)
        Spacer(Modifier.height(4.dp))
        Text("UM ARQUIVO POR VEZ", style = PanelType.readout, color = Panel.Mute)
        Spacer(Modifier.height(16.dp))
        Row {
            PanelButton(if (save.value) "● SALVAR" else "○ SALVAR") { save.value = true }
            Spacer(Modifier.width(10.dp))
            PanelButton(if (!save.value) "● COMPARTILHAR" else "○ COMPARTILHAR") { save.value = false }
        }
        Spacer(Modifier.height(14.dp))
        PanelButtonWide("MANABOX • CSV") { onPick("manabox", save.value) }
        Spacer(Modifier.height(10.dp))
        PanelButtonWide("MOXFIELD • LISTA") { onPick("moxfield", save.value) }
        Spacer(Modifier.height(10.dp))
        PanelButton("CANCELAR") { onDismiss() }
    }
}
