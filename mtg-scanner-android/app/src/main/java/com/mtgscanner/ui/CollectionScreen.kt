package com.mtgscanner.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mtgscanner.data.collection.CollectionItem

/**
 * Collection screen:
 * - Compact dark indigo header with back icon, title, live counts, and contextual "Limpar"
 *   (hidden when empty).
 * - Clean white list with inline quantity stepper (-/trash, qty, +) so decrementing 1 -> 0
 *   removes the row instead of silently failing.
 * - Single primary bottom action bar ("Exportar coleção") shown only when items exist.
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
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    SystemBarStyle(dark = true)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // ---- Top App Bar: statusBarsPadding only (no extra bottom system bar gap) ----
        Row(
            Modifier
                .fillMaxWidth()
                .background(Ink.Bar)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(panelShape)
                    .background(Ink.BarSurface)
                    .clickable { onBack() }
                    .semantics { contentDescription = "Voltar ao scanner" },
                contentAlignment = Alignment.Center,
            ) {
                AppIcons.ArrowBack(color = Ink.BarText, size = 20.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Coleção",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink.BarText,
                    maxLines = 1,
                )
                Text(
                    text = if (items.isEmpty()) {
                        "Nenhuma carta adicionada"
                    } else {
                        val uLabel = if (uniques == 1) "única" else "únicas"
                        val cLabel = if (copies == 1) "cópia" else "cópias"
                        "$uniques $uLabel · $copies $cLabel"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.BarMuted,
                    maxLines = 1,
                )
            }
            if (items.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier
                        .height(38.dp)
                        .clip(panelShape)
                        .background(Ink.Danger.copy(alpha = 0.22f))
                        .border(1.dp, Ink.DangerOnDark.copy(alpha = 0.35f), panelShape)
                        .clickable { confirmClear = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcons.Trash(color = Ink.DangerOnDark, size = 16.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Limpar",
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink.DangerOnDark,
                    )
                }
            }
        }

        // ---- Body: Empty State or Card List ----
        if (items.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShapeCompat)
                            .background(Ink.Surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcons.Viewfinder(color = Ink.Brand.copy(alpha = 0.65f), size = 58.dp)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Nenhuma carta na coleção",
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink.Text,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Aponte a câmera para o rodapé das suas cartas para começar a contar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink.TextMuted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    Box(
                        Modifier
                            .clip(panelShape)
                            .background(Ink.Brand)
                            .clickable { onBack() }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Voltar ao scanner",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    val expanded = expandedId == item.id
                    val isFoil = item.finish != "nonfoil"
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { expandedId = if (expanded) null else item.id }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Ink.Text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = buildString {
                                            append(item.setCode.uppercase())
                                            append(" · Nº ")
                                            append(item.collectorNumber)
                                            if (item.language != "en") {
                                                append(" · ").append(item.language.uppercase())
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Ink.TextMuted,
                                    )
                                    if (isFoil) {
                                        Spacer(Modifier.width(8.dp))
                                        Row(
                                            Modifier
                                                .clip(pillShape)
                                                .background(Ink.SurfaceHigh)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AppIcons.FoilSparkle(color = Ink.Brand, size = 12.dp)
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Foil",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = Ink.Brand,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            QuantityStepper(
                                quantity = item.quantity,
                                isFoil = isFoil,
                                onDecrement = {
                                    if (item.quantity <= 1) {
                                        if (expanded) expandedId = null
                                        onRemove(item.id)
                                    } else {
                                        onAdjust(item.id, -1)
                                    }
                                },
                                onIncrement = { onAdjust(item.id, 1) },
                            )
                        }

                        AnimatedVisibility(visible = expanded) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (isFoil) "Acabamento Foil" else "Acabamento normal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink.TextMuted,
                                )
                                Row(
                                    Modifier
                                        .clip(panelShape)
                                        .background(Ink.Danger.copy(alpha = 0.12f))
                                        .clickable {
                                            expandedId = null
                                            onRemove(item.id)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AppIcons.Trash(color = Ink.Danger, size = 15.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Remover carta",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = Ink.Danger,
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Ink.Outline.copy(alpha = 0.6f), thickness = 1.dp)
                    }
                }
            }

            // ---- Bottom CTA Bar: navigationBarsPadding only ----
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Ink.Bar)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(panelShape)
                        .background(Ink.Brand)
                        .clickable { onExport() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    AppIcons.Download(color = Color.White, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Exportar coleção ($copies)",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }

    if (confirmClear) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim)
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .width(312.dp)
                    .clip(panelShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(22.dp),
            ) {
                Text(
                    text = "Limpar coleção?",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink.Text,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Isso removerá todas as $copies cópias ($uniques cartas únicas) desta lista. Essa ação não pode ser desfeita.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink.TextMuted,
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(panelShape)
                            .background(Ink.SurfaceHigh)
                            .clickable { confirmClear = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelLarge,
                            color = Ink.Text,
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(panelShape)
                            .background(Ink.Danger)
                            .clickable {
                                confirmClear = false
                                onClear()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Limpar tudo",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

private val RoundedCornerShapeCompat = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)

@Composable
private fun QuantityStepper(
    quantity: Int,
    isFoil: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        Modifier
            .height(36.dp)
            .clip(panelShape)
            .background(if (isFoil) Ink.SurfaceHigh else Ink.Surface)
            .border(1.dp, if (isFoil) Ink.Brand.copy(alpha = 0.35f) else Ink.Outline, panelShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clickable { onDecrement() }
                .semantics {
                    contentDescription = if (quantity <= 1) "Remover carta" else "Diminuir quantidade"
                },
            contentAlignment = Alignment.Center,
        ) {
            if (quantity <= 1) {
                AppIcons.Trash(color = Ink.Danger, size = 15.dp)
            } else {
                AppIcons.Minus(color = Ink.Text, size = 16.dp)
            }
        }
        Text(
            text = "${quantity}×",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (isFoil) Ink.Brand else Ink.Text,
            modifier = Modifier.width(34.dp),
            textAlign = TextAlign.Center,
        )
        Box(
            Modifier
                .size(36.dp)
                .clickable { onIncrement() }
                .semantics { contentDescription = "Aumentar quantidade" },
            contentAlignment = Alignment.Center,
        ) {
            AppIcons.Plus(color = Ink.Brand, size = 16.dp)
        }
    }
}
