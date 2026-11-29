package com.mtgscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mtgscanner.data.collection.CollectionItem

/**
 * Collection screen: an ink header band (back, title, totals) and an ink footer band
 * (export/clear) bracket a light list - the same HUD frame as the scan screen, so the
 * white middle belongs to the data. Rows keep the quantity chip and instrument
 * metadata, hairlines between them, and the designed empty state that echoes the
 * viewfinder frame. Row tap opens the inline +/- editor.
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
    var editingId by remember { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    SystemBarStyle(dark = true)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Ink.Bar.copy(alpha = 0.97f))
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onBack() }) {
                Text("‹", style = MaterialTheme.typography.titleLarge, color = Ink.Lavender)
                Spacer(Modifier.width(6.dp))
                Text("COLEÇÃO", style = MaterialTheme.typography.titleLarge, color = Ink.BarText)
            }
            Text(
                text = "$uniques ÚNICAS · $copies CÓPIAS",
                style = MaterialTheme.typography.bodySmall,
                color = Ink.BarMuted,
            )
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyFrame(Modifier.size(88.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("NADA CONTADO AINDA", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text("VOLTAR À CÂMERA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clickable { onBack() })
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
                items(items, key = { it.id }) { item ->
                    val editing = editingId == item.id
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { editingId = if (editing) null else item.id }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            QtyChip(item.quantity, item.finish != "nonfoil")
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                                Text(
                                    text = buildString {
                                        append(item.setCode.uppercase()).append(" Nº ").append(item.collectorNumber)
                                        if (item.finish != "nonfoil") append("  ·  ").append(item.finish.uppercase())
                                        if (item.language != "en") append("  ·  ").append(item.language.uppercase())
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (editing) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniButton("− 1") { onAdjust(item.id, -1) }
                                MiniButton("+ 1") { onAdjust(item.id, 1) }
                                MiniButton("REMOVER", danger = true) {
                                    editingId = null
                                    onRemove(item.id)
                                }
                            }
                        }
                        HorizontalDivider(color = Ink.Outline.copy(alpha = 0.5f), thickness = 1.dp)
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(Ink.Bar.copy(alpha = 0.97f))
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WideButton("EXPORTAR CSV", onDark = true, modifier = Modifier.weight(1f)) { onExport() }
            WideButton("LIMPAR", danger = true, onDark = true, modifier = Modifier.weight(1f)) { confirmClear = true }
        }
    }

    if (confirmClear) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .width(300.dp)
                    .background(MaterialTheme.colorScheme.surface, panelShape)
                    .padding(20.dp),
            ) {
                Text("APAGAR TODA A COLEÇÃO?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(6.dp))
                Text("$copies cartas em $uniques únicas. Sem desfazer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WideButton("CANCELAR", modifier = Modifier.weight(1f)) { confirmClear = false }
                    WideButton("APAGAR", danger = true, modifier = Modifier.weight(1f)) {
                        confirmClear = false
                        onClear()
                    }
                }
            }
        }
    }
}

@Composable
private fun QtyChip(quantity: Int, foiled: Boolean) {
    Box(
        Modifier
            .width(48.dp)
            .height(34.dp)
            .background(
                if (foiled) Ink.Accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                panelShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "%d×".format(quantity),
            style = MaterialTheme.typography.labelLarge,
            color = if (foiled) Ink.Accent else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MiniButton(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .background(
                if (danger) Ink.Danger.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                panelShape,
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (danger) Ink.Danger else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun WideButton(
    label: String,
    danger: Boolean = false,
    onDark: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg = when {
        onDark && danger -> Ink.Danger.copy(alpha = 0.38f)
        onDark -> Color(0x2EFFFFFF)
        danger -> Ink.Danger.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        onDark && danger -> Ink.DangerOnDark
        onDark -> Ink.BarText
        danger -> Ink.Danger
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier
            .background(bg, panelShape)
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

/** empty-state echo of the viewfinder corners. */
@Composable
private fun EmptyFrame(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val c = Ink.Outline
        val w = size.width
        val m = w * 0.14f
        val k = w * 0.26f
        val pts = listOf(
            Triple(androidx.compose.ui.geometry.Offset(m, m), androidx.compose.ui.geometry.Offset(m + k, m), androidx.compose.ui.geometry.Offset(m, m + k)),
            Triple(androidx.compose.ui.geometry.Offset(w - m, m), androidx.compose.ui.geometry.Offset(w - m - k, m), androidx.compose.ui.geometry.Offset(w - m, m + k)),
            Triple(androidx.compose.ui.geometry.Offset(m, w - m), androidx.compose.ui.geometry.Offset(m + k, w - m), androidx.compose.ui.geometry.Offset(m, w - m - k)),
            Triple(androidx.compose.ui.geometry.Offset(w - m, w - m), androidx.compose.ui.geometry.Offset(w - m - k, w - m), androidx.compose.ui.geometry.Offset(w - m, w - m - k)),
        )
        for ((a, b, d) in pts) { drawLine(c, a, b, 4f); drawLine(c, a, d, 4f) }
    }
}
