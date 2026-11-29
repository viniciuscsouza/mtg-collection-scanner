package com.mtgscanner.ui

import android.view.View
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.Stage

data class ScanUiState(
    val status: String = "INSTALANDO CATALOGO",
    val ready: Boolean = false,
    val last: CardIdentity? = null,
    val accepted: Int = 0,
    val lastMs: Double = 0.0,
)

/**
 * The continuous scan screen: the moment of the product. CameraX fills the frame, the
 * instrument panel reads the last recognized card, and the counter climbs on its own.
 */
@Composable
fun ScanScreen(
    state: ScanUiState,
    previewView: PreviewView,
    paused: Boolean,
    foil: Boolean,
    onTogglePause: () -> Unit,
    onToggleFoil: () -> Unit,
    onSimulate: () -> Unit,
    onUndo: () -> Unit,
    onOpenCollection: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Panel.Bg),
    ) {
        AndroidView(
            factory = {
                previewView.apply { (parent as? android.view.ViewGroup)?.removeView(this) }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Reticle(Modifier.fillMaxSize())

        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Panel.Bg.copy(alpha = 0.90f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(10.dp)) {
                    drawCircle(if (state.ready) Panel.Signal else Panel.Accent)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = (if (state.ready) "OFFLINE • " else "") + state.status,
                    style = PanelType.readout,
                    color = Panel.Mute,
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "COLECAO >",
                    style = PanelType.readout,
                    color = Panel.Accent,
                    modifier = Modifier
                        .clickableAction { onOpenCollection() }
                        .padding(4.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "SCAN CONTINUO — " + if (paused) "PAUSADO" else "RODANDO",
                style = PanelType.display,
                color = Panel.Ink,
            )
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            val last = state.last
            val flash = remember { androidx.compose.runtime.mutableStateOf(false) }
            LaunchedEffect(state.accepted) {
                if (state.accepted > 0) {
                    flash.value = true
                    kotlinx.coroutines.delay(450)
                    flash.value = false
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Panel.Panel.copy(alpha = 0.95f), RoundedCornerShape(6.dp))
                    .border(3.dp, if (flash.value) Panel.Signal else Color.Transparent, RoundedCornerShape(6.dp))
                    .padding(14.dp),
            ) {
                if (last == null) {
                    Text("APRONTE A CARTA", style = PanelType.readout, color = Panel.Mute)
                } else {
                    Column {
                        Text(last.card.name.uppercase(), style = PanelType.display, color = Panel.Accent)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${last.card.setCode.uppercase()} • Nº ${last.card.collectorNumber} • " +
                                "${last.card.lang.uppercase()} • ${last.stage.label()} • ${"%.0f".format(state.lastMs)}MS",
                            style = PanelType.readout,
                            color = Panel.Mute,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("SESSÃO", style = PanelType.readout, color = Panel.Mute)
                    Text("%03d".format(state.accepted), style = PanelType.giant, color = Panel.Ink)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (foil) "FOIL" else "NÃO-FOIL", style = PanelType.readout, color = Panel.Mute)
                        Switch(
                            checked = foil,
                            onCheckedChange = { onToggleFoil() },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = Panel.Accent,
                                checkedThumbColor = Panel.Bg,
                            ),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    if (state.accepted > 0) {
                        PanelButton("UNDO -1") { onUndo() }
                        Spacer(Modifier.width(8.dp))
                    }
                    if (com.mtgscanner.BuildConfig.SIMULATION) {
                        PanelButton("SIMULAR") { onSimulate() }
                        Spacer(Modifier.width(8.dp))
                    }
                    PanelButton(if (paused) "RETOMAR" else "PAUSAR") { onTogglePause() }
                }
            }
        }
    }
}

@Composable
private fun Reticle(modifier: Modifier) {
    Canvas(modifier) {
        val corner = size.minDimension * 0.11f
        val inset = size.minDimension * 0.15f
        val c = Color.White.copy(alpha = 0.5f)
        val w = 5f
        val top = inset
        val bottom = size.height - inset
        val left = inset
        val right = size.width - inset
        drawLine(c, Offset(left, top), Offset(left + corner, top), w)
        drawLine(c, Offset(left, top), Offset(left, top + corner), w)
        drawLine(c, Offset(right, top), Offset(right - corner, top), w)
        drawLine(c, Offset(right, top), Offset(right, top + corner), w)
        drawLine(c, Offset(left, bottom), Offset(left + corner, bottom), w)
        drawLine(c, Offset(left, bottom), Offset(left, bottom - corner), w)
        drawLine(c, Offset(right, bottom), Offset(right - corner, bottom), w)
        drawLine(c, Offset(right, bottom), Offset(right, bottom - corner), w)
    }
}

private fun Stage.label(): String = when (this) {
    Stage.SET_NUMBER -> "SET+Nº"
    Stage.FUZZY_NAME_SET -> "NOME+SET"
    Stage.FUZZY_NAME -> "NOME"
}
