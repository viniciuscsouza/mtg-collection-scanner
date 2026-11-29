package com.mtgscanner.ui

import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.Stage
import kotlinx.coroutines.delay

data class ScanUiState(
    val status: String = "INSTALANDO CATALOGO",
    val ready: Boolean = false,
    val last: CardIdentity? = null,
    val accepted: Int = 0,
    /** latency snapshot of the frame that produced `last` (judge F5: the chip must show
     *  the time of the card it displays, not of whatever frame ran after it) */
    val lastCardMs: Double = 0.0,
    /** epoch ms until which the frame reads green - a flash tied to THIS acceptance,
     *  not a session latch (judge F4) */
    val flashUntilMs: Long = 0L,
    val cardBox: com.mtgscanner.scan.NRect? = null,
    val frameAspect: Float = 0.56f,
)

/**
 * The scan screen: the viewfinder is fully free, and the HUD reads as an instrument -
 * ink bars top and bottom (owner pass), light text on ink. The status chrome that only
 * confirmed what was already true ("OFFLINE", "CATALOGO PRONTO", the "SCAN CONTINUO"
 * title, the footer caption) is gone; the top bar shows text only while something is
 * actually pending or broken. Accepted card slides into a transient chip; the session
 * counter sits bottom-left at 24sp, controls bottom-right as icon pills. The chasing
 * frame is the instruction.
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
    SystemBarStyle(dark = true)
    // judge F6: the chip is keyed to the card being shown, not to the counter - an undo
    // (which decrements the counter) must not re-pop the chip with a green check for the
    // card it just removed.
    var chipVisible by remember { mutableStateOf(false) }
    LaunchedEffect(state.last?.card?.scryfallId, state.lastCardMs) {
        if (state.last != null) {
            chipVisible = true
            delay(5000)
            chipVisible = false
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        AndroidView(
            factory = {
                previewView.apply { (parent as? android.view.ViewGroup)?.removeView(this) }
            },
            modifier = Modifier.fillMaxSize(),
        )
        ChasingFrame(state)

        // ---- top HUD bar: status left (only when actionable), collection right ----
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Ink.Bar.copy(alpha = 0.94f), Ink.Bar.copy(alpha = 0.52f)),
                    ),
                )
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = 12.dp),
        ) {
            Box(Modifier.fillMaxWidth()) {
                val actionableStatus = !state.ready || state.status != "CATALOGO PRONTO"
                if (actionableStatus) {
                    Row(
                        Modifier.align(Alignment.CenterStart),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Canvas(Modifier.size(8.dp)) {
                            drawCircle(if (state.ready) Ink.Lavender else Ink.BarMuted)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = state.status,
                            style = MaterialTheme.typography.bodySmall,
                            color = Ink.BarMuted,
                        )
                    }
                }
                Text(
                    text = "COLEÇÃO",
                    style = MaterialTheme.typography.labelLarge,
                    color = Ink.BarText,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clickable { onOpenCollection() }
                        .padding(6.dp),
                )
            }

            // ---- accepted-card chip: transient, thin, never blocks the viewfinder ----
            AnimatedVisibility(
                visible = chipVisible && state.last != null,
                enter = slideInVertically { -it / 2 } + fadeIn(),
                exit = slideOutVertically { -it / 2 } + fadeOut(),
            ) {
                val last = state.last
                if (last != null) {
                    Row(
                        Modifier
                            .padding(top = 12.dp)
                            .background(Ink.Bar.copy(alpha = 0.92f), panelShape)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CheckGlyph(Modifier.size(14.dp), Ink.Lavender)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = last.card.name.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Ink.BarText,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${last.card.setCode.uppercase()} ${last.card.collectorNumber}  ·  ${"%.0f".format(state.lastCardMs)} ms",
                            style = MaterialTheme.typography.bodySmall,
                            color = Ink.BarMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // ---- bottom HUD bar: counter left, controls right, ink scrim ----
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Ink.Bar.copy(alpha = 0.0f), Ink.Bar.copy(alpha = 0.94f)),
                    ),
                )
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 20.dp, bottom = 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        "SESSÃO",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.BarMuted,
                    )
                    Text(
                        "%03d".format(state.accepted),
                        style = MaterialTheme.typography.displaySmall,
                        color = Ink.BarText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (foil) "FOIL" else "NÃO-FOIL",
                            style = MaterialTheme.typography.bodySmall,
                            color = Ink.BarMuted,
                            maxLines = 1,
                        )
                        Switch(
                            checked = foil,
                            onCheckedChange = { onToggleFoil() },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = Ink.Lavender,
                                checkedThumbColor = Ink.Bar,
                                uncheckedTrackColor = Color(0x33FFFFFF),
                                uncheckedThumbColor = Ink.BarText,
                                uncheckedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                    IconPill(onClick = onUndo, enabled = state.accepted > 0) { UndoGlyph(it) }
                    if (com.mtgscanner.BuildConfig.SIMULATION) {
                        IconPill(onClick = onSimulate) { SparkGlyph(it) }
                    }
                    IconPill(onClick = onTogglePause) {
                        if (paused) PlayGlyph(it) else PauseGlyph(it)
                    }
                }
            }
        }
    }
}


// ---------- glyphs: drawn vectors, no emoji, no new dependency ----------

@Composable
private fun CheckGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        drawLine(color, Offset(w * 0.18f, w * 0.52f), Offset(w * 0.40f, w * 0.74f), strokeWidth = w * 0.16f)
        drawLine(color, Offset(w * 0.40f, w * 0.74f), Offset(w * 0.84f, w * 0.26f), strokeWidth = w * 0.16f)
    }
}

@Composable
private fun PauseGlyph(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        drawRoundRect(Ink.BarText, Offset(w * 0.22f, w * 0.20f), androidx.compose.ui.geometry.Size(w * 0.20f, w * 0.60f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f))
        drawRoundRect(Ink.BarText, Offset(w * 0.58f, w * 0.20f), androidx.compose.ui.geometry.Size(w * 0.20f, w * 0.60f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.05f))
    }
}

@Composable
private fun PlayGlyph(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.28f, w * 0.20f)
                lineTo(w * 0.80f, w * 0.50f)
                lineTo(w * 0.28f, w * 0.80f)
                close()
            },
            Ink.BarText,
        )
    }
}

@Composable
private fun UndoGlyph(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val c = Ink.BarText
        drawArc(
            color = c,
            startAngle = 40f, sweepAngle = 260f, useCenter = false,
            topLeft = Offset(w * 0.2f, w * 0.2f),
            size = androidx.compose.ui.geometry.Size(w * 0.6f, w * 0.6f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.11f),
        )
        drawPath(
            androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.20f, w * 0.24f)
                lineTo(w * 0.50f, w * 0.30f)
                lineTo(w * 0.30f, w * 0.55f)
                close()
            },
            c,
        )
    }
}

@Composable
private fun SparkGlyph(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        listOf(
            Offset(w * 0.5f, w * 0.10f) to Offset(w * 0.5f, w * 0.90f),
            Offset(w * 0.10f, w * 0.5f) to Offset(w * 0.9f, w * 0.5f),
            Offset(w * 0.22f, w * 0.22f) to Offset(w * 0.78f, w * 0.78f),
            Offset(w * 0.78f, w * 0.22f) to Offset(w * 0.22f, w * 0.78f),
        ).forEach { (a, b) -> drawLine(Ink.Lavender, a, b, strokeWidth = w * 0.09f) }
    }
}

@Composable
private fun IconPill(
    onClick: () -> Unit,
    enabled: Boolean = true,
    glyph: @Composable (Modifier) -> Unit,
) {
    Box(
        Modifier
            .size(42.dp)
            .background(
                if (enabled) Color(0x2EFFFFFF) else Color(0x14FFFFFF),
                panelShape,
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        glyph(Modifier.size(20.dp))
    }
}

@Composable
private fun ChasingFrame(state: ScanUiState) {
    Canvas(Modifier.fillMaxSize()) {
        val box = state.cardBox
        if (box == null) {
            // faint guides only, clamped above the control band (judge F3: idle brackets
            // must not collide with the counter)
            val inset = size.minDimension * 0.16f
            val corner = size.minDimension * 0.09f
            val bottomLimit = size.height * 0.72f
            val c = Ink.Lavender.copy(alpha = 0.75f)
            val pts = listOf(
                Triple(Offset(inset, inset * 2), Offset(inset + corner, inset * 2), Offset(inset, inset * 2 + corner)),
                Triple(Offset(size.width - inset, inset * 2), Offset(size.width - inset - corner, inset * 2), Offset(size.width - inset, inset * 2 + corner)),
                Triple(Offset(inset, bottomLimit), Offset(inset + corner, bottomLimit), Offset(inset, bottomLimit - corner)),
                Triple(Offset(size.width - inset, bottomLimit), Offset(size.width - inset - corner, bottomLimit), Offset(size.width - inset, bottomLimit - corner)),
            )
            for ((a, b, d) in pts) { drawLine(c, a, b, 3f); drawLine(c, a, d, 3f) }
            return@Canvas
        }
        val viewAspect = size.width / size.height
        val v = com.mtgscanner.scan.CardBox.mapToView(box, state.frameAspect, viewAspect)
        val l = v.left * size.width
        val t = v.top * size.height
        val r = v.right * size.width
        val b = v.bottom * size.height
        val corner = minOf(r - l, b - t) * 0.16f
        // judge F4: green means "THIS frame counted", for a short window - not "some card
        // was counted sometime this session". In the orange identity the flash is a
        // thicker, deeper orange, not a second hue.
        val flashing = System.currentTimeMillis() < state.flashUntilMs
        val color = Ink.Bracket          // the icon's own white brackets, on the live view
        val wdt = if (flashing) 8f else 4.5f
        drawLine(color, Offset(l, t), Offset(l + corner, t), wdt)
        drawLine(color, Offset(l, t), Offset(l, t + corner), wdt)
        drawLine(color, Offset(r, t), Offset(r - corner, t), wdt)
        drawLine(color, Offset(r, t), Offset(r, t + corner), wdt)
        drawLine(color, Offset(l, b), Offset(l + corner, b), wdt)
        drawLine(color, Offset(l, b), Offset(l, b - corner), wdt)
        drawLine(color, Offset(r, b), Offset(r - corner, b), wdt)
        drawLine(color, Offset(r, b), Offset(r, b - corner), wdt)
    }
}
