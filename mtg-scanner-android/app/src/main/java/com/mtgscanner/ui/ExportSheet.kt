package com.mtgscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The export bottom area of the brief: choose ManaBox or Moxfield, then share. */
@Composable
fun ExportSheet(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel.Bg)
            .padding(20.dp),
    ) {
        Text("EXPORTAR COLECAO", style = PanelType.display, color = Panel.Ink)
        Spacer(Modifier.height(4.dp))
        Text("UM ARQUIVO POR VEZ, PRONTO PARA IMPORTAR", style = PanelType.readout, color = Panel.Mute)
        Spacer(Modifier.height(16.dp))
        PanelButtonWide("MANABOX • CSV") { onPick("manabox") }
        Spacer(Modifier.height(10.dp))
        PanelButtonWide("MOXFIELD • LISTA") { onPick("moxfield") }
        Spacer(Modifier.height(10.dp))
        PanelButton("CANCELAR") { onDismiss() }
    }
}
