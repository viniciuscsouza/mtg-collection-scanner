package com.mtgscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mtgscanner.data.collection.CollectionItem

/**
 * The collection list: name + set + quantity + finish, with the totals the brief asks
 * for at the top. Real numbers straight from the stored rows, never placeholders.
 */
@Composable
fun CollectionScreen(
    itemsFlow: kotlinx.coroutines.flow.Flow<List<CollectionItem>>,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onClear: () -> Unit,
    onAdjust: (Long, Int) -> Unit,
    onRemove: (Long) -> Unit,
) {
    val items by itemsFlow.collectAsState(initial = emptyList())
    val uniques = items.map { it.scryfallId }.distinct().size
    val copies = items.sumOf { it.quantity }
    val editingId = remember { mutableStateOf<Long?>(null) }
    val confirmClear = remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Panel.Bg)
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "< COLECAO",
                style = PanelType.display,
                color = Panel.Accent,
                modifier = Modifier
                    .clickableAction { onBack() }
                    .padding(vertical = 6.dp),
            )
            Spacer(Modifier.width(18.dp))
            Text("UNICOS $uniques • TOTAL $copies", style = PanelType.readout, color = Panel.Mute)
        }
        Spacer(Modifier.height(10.dp))

        if (items.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                Text("VAZIA — ESCANEE ALGUMAS CARTAS", style = PanelType.readout, color = Panel.Mute)
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(items, key = { it.id }) { item ->
                    val editing = editingId.value == item.id
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickableAction { editingId.value = if (editing) null else item.id }
                            .padding(vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "%d×".format(item.quantity),
                                style = PanelType.display,
                                color = if (item.finish == "nonfoil") Panel.Ink else Panel.Accent,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = PanelType.display, color = Panel.Ink)
                                Text(
                                    text = "${item.setCode.uppercase()} • Nº ${item.collectorNumber}" +
                                        if (item.finish != "nonfoil") " • ${item.finish.uppercase()}" else "" +
                                        if (item.language != "en") " • ${item.language.uppercase()}" else "",
                                    style = PanelType.readout,
                                    color = Panel.Mute,
                                )
                            }
                        }
                        if (editing) {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PanelButton("− 1") { onAdjust(item.id, -1) }
                                PanelButton("+ 1") { onAdjust(item.id, 1) }
                                PanelButton("REMOVER", danger = true) {
                                    editingId.value = null
                                    onRemove(item.id)
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        ) {
            PanelButtonWide("EXPORTAR CSV", modifier = Modifier.weight(1f)) { onExport() }
            PanelButtonWide("LIMPAR TUDO", danger = true, modifier = Modifier.weight(1f)) {
                confirmClear.value = true
            }
        }
    }

    if (confirmClear.value) {
        AlertDialog(
            onDismissRequest = { confirmClear.value = false },
            containerColor = Panel.Panel,
            title = { Text("APAGAR TODA A COLECAO?", color = Panel.Ink) },
            text = { Text("$copies cartas em $uniques nomes. Isso nao tem desfazer.", color = Panel.Mute) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear.value = false
                    onClear()
                }) { Text("APAGAR", color = Panel.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear.value = false }) { Text("CANCELAR", color = Panel.Ink) }
            },
        )
    }
}
