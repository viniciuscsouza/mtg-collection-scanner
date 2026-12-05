package com.mtgscanner.ui

import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mtgscanner.match.CardIdentity
import kotlinx.coroutines.delay

data class ScanUiState(
    val status: String = "Instalando catálogo...",
    val ready: Boolean = false,
    val bootError: String? = null,
    val cameraDenied: Boolean = false,
    val last: CardIdentity? = null,
    val lastFinish: String = "nonfoil",
    val accepted: Int = 0,
    val canUndo: Boolean = false,
    val lastActionIsUndo: Boolean = false,
    val lastActionNotice: String? = null,
    val lastActionSeq: Long = 0L,
    val lastCardMs: Double = 0.0,
    val flashUntilMs: Long = 0L,
    val cardBox: com.mtgscanner.scan.NRect? = null,
    val frameAspect: Float = 0.56f,
)

/**
 * Full-bleed live camera viewfinder bracketed by fixed-height status and control HUD bars.
 * Feedback banners float cleanly below the top bar without stretching its backdrop, and all
 * bottom controls share a single 46.dp horizontal axis.
 */
@Composable
fun ScanScreen(
    state: ScanUiState,
    previewView: PreviewView,
    paused: Boolean,
    foil: Boolean,
    collectionCount: Int,
    onTogglePause: () -> Unit,
    onToggleFoil: () -> Unit,
    onRequestCamera: () -> Unit,
    onSimulate: () -> Unit,
    onUndo: () -> Unit,
    onOpenCollection: () -> Unit,
    onScanVisible: (Boolean) -> Unit,
) {
    SystemBarStyle(dark = true)

    DisposableEffect(Unit) {
        onScanVisible(true)
        onDispose { onScanVisible(false) }
    }

    var feedbackVisible by remember { mutableStateOf(false) }
    LaunchedEffect(state.lastActionSeq) {
        if (state.lastActionSeq > 0L && (state.last != null || state.lastActionNotice != null)) {
            feedbackVisible = true
            delay(3800)
            feedbackVisible = false
        } else {
            feedbackVisible = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink.Bar),
    ) {
        AndroidView(
            factory = {
                previewView.apply { (parent as? android.view.ViewGroup)?.removeView(this) }
            },
            modifier = Modifier.fillMaxSize(),
        )

        ChasingFrame(state = state, paused = paused)

        // ---- Top HUD: fixed height status + collection pill, plus floating feedback toast ----
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Ink.Bar.copy(alpha = 0.94f), Ink.Bar.copy(alpha = 0.72f), Color.Transparent),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatusPill(
                        state = state,
                        paused = paused,
                        foil = foil,
                        onRequestCamera = onRequestCamera,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(10.dp))
                    CollectionNavPill(
                        count = collectionCount,
                        onClick = onOpenCollection,
                    )
                }
            }

            AnimatedVisibility(
                visible = feedbackVisible && (state.last != null || state.lastActionNotice != null),
                enter = slideInVertically { -it / 2 } + fadeIn(),
                exit = slideOutVertically { -it / 2 } + fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                if (state.lastActionIsUndo && state.lastActionNotice != null) {
                    UndoToast(message = state.lastActionNotice)
                } else {
                    state.last?.let { identity ->
                        AcceptedCardToast(
                            identity = identity,
                            finish = state.lastFinish,
                        )
                    }
                }
            }
        }

        // ---- Bottom HUD: session counter on left, single aligned control row on right ----
        Box(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Ink.Bar.copy(alpha = 0.78f), Ink.Bar.copy(alpha = 0.95f)),
                    ),
                )
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 28.dp, bottom = 14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val simModifier = if (com.mtgscanner.BuildConfig.SIMULATION) {
                    Modifier
                        .clip(panelShape)
                        .clickable { onSimulate() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                } else {
                    Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                }

                Column(
                    modifier = simModifier.semantics {
                        contentDescription = "Sessão"
                    },
                ) {
                    Text(
                        text = "Sessão",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.BarMuted,
                    )
                    Text(
                        text = "%03d".format(state.accepted),
                        style = MaterialTheme.typography.displaySmall,
                        color = Ink.BarText,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FoilTogglePill(
                        foil = foil,
                        onToggle = onToggleFoil,
                    )
                    UndoPill(
                        enabled = state.canUndo,
                        onClick = onUndo,
                    )
                    PauseResumePill(
                        paused = paused,
                        onToggle = onTogglePause,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(
    state: ScanUiState,
    paused: Boolean,
    foil: Boolean,
    onRequestCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isError = state.cameraDenied || state.status.startsWith("Falha", ignoreCase = true)
    val dotColor = when {
        isError -> Ink.DangerOnDark
        !state.ready -> Ink.BarMuted
        paused -> Ink.WarningOnDark
        else -> Ink.SuccessOnDark
    }
    val label = when {
        state.cameraDenied -> "Liberar câmera"
        !state.ready -> state.status
        state.status.startsWith("Falha", ignoreCase = true) -> state.status
        paused -> "Scanner pausado"
        foil -> "Escaneando · Foil"
        else -> "Pronto para escanear"
    }

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(pillShape)
            .background(Ink.BarSurface.copy(alpha = 0.88f))
            .border(1.dp, if (isError) Ink.DangerOnDark.copy(alpha = 0.6f) else Ink.BarOutline, pillShape)
            .then(if (state.cameraDenied) Modifier.clickable { onRequestCamera() } else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(8.dp)) {
            drawCircle(dotColor)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = if (isError) Ink.DangerOnDark else Ink.BarText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CollectionNavPill(
    count: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(pillShape)
            .background(Ink.BarSurface.copy(alpha = 0.92f))
            .border(1.dp, Ink.BarOutline, pillShape)
            .clickable { onClick() }
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcons.CollectionCards(color = Ink.BarText, size = 16.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Coleção",
            style = MaterialTheme.typography.labelLarge,
            color = Ink.BarText,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .clip(pillShape)
                .background(Ink.Lavender.copy(alpha = 0.22f))
                .padding(horizontal = 7.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = Ink.BarText,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AcceptedCardToast(
    identity: CardIdentity,
    finish: String,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(Ink.Bar.copy(alpha = 0.95f))
            .border(1.dp, Ink.SuccessOnDark.copy(alpha = 0.45f), panelShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(pillShape)
                .background(Ink.SuccessOnDark.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcons.Check(color = Ink.SuccessOnDark, size = 15.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = identity.card.name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Ink.BarText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(identity.card.setCode.uppercase())
                    append(" · Nº ")
                    append(identity.card.collectorNumber)
                    if (finish == "foil") append(" · Foil")
                },
                style = MaterialTheme.typography.bodySmall,
                color = Ink.BarMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .clip(pillShape)
                .background(Ink.SuccessOnDark.copy(alpha = 0.18f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = "+1",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Ink.SuccessOnDark,
            )
        }
    }
}

@Composable
private fun UndoToast(message: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(panelShape)
            .background(Ink.Bar.copy(alpha = 0.95f))
            .border(1.dp, Ink.BarOutline, panelShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcons.Undo(color = Ink.BarMuted, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Ink.BarText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FoilTogglePill(
    foil: Boolean,
    onToggle: () -> Unit,
) {
    val bg = if (foil) Ink.Lavender else Ink.BarSurface.copy(alpha = 0.88f)
    val fg = if (foil) Ink.Bar else Ink.BarText
    val border = if (foil) Ink.Lavender else Ink.BarOutline
    Row(
        modifier = Modifier
            .height(46.dp)
            .clip(panelShape)
            .background(bg)
            .border(1.dp, border, panelShape)
            .clickable { onToggle() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcons.FoilSparkle(color = fg, size = 16.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Foil",
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun UndoPill(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(panelShape)
            .background(Ink.BarSurface.copy(alpha = 0.88f))
            .border(1.dp, Ink.BarOutline, panelShape)
            .clickable(enabled = enabled) { onClick() }
            .semantics { contentDescription = "Desfazer última carta" },
        contentAlignment = Alignment.Center,
    ) {
        AppIcons.Undo(color = Ink.BarText, size = 20.dp)
    }
}

@Composable
private fun PauseResumePill(
    paused: Boolean,
    onToggle: () -> Unit,
) {
    val bg = if (paused) Ink.BarText else Ink.Brand
    val fg = if (paused) Ink.Bar else Color.White
    Row(
        modifier = Modifier
            .height(46.dp)
            .clip(panelShape)
            .background(bg)
            .clickable { onToggle() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (paused) {
            AppIcons.Play(color = fg, size = 18.dp)
            Spacer(Modifier.width(6.dp))
            Text("Retomar", style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        } else {
            AppIcons.Pause(color = fg, size = 18.dp)
            Spacer(Modifier.width(6.dp))
            Text("Pausar", style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        }
    }
}

@Composable
private fun ChasingFrame(state: ScanUiState, paused: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val box = state.cardBox
        if (box == null) {
            val insetX = size.width * 0.14f
            val topY = size.height * 0.19f
            val bottomY = size.height * 0.72f
            val corner = size.minDimension * 0.085f
            val c = if (paused) Ink.BarMuted.copy(alpha = 0.35f) else Ink.Bracket.copy(alpha = 0.65f)
            val stroke = 4.5f
            val pts = listOf(
                Triple(Offset(insetX, topY), Offset(insetX + corner, topY), Offset(insetX, topY + corner)),
                Triple(Offset(size.width - insetX, topY), Offset(size.width - insetX - corner, topY), Offset(size.width - insetX, topY + corner)),
                Triple(Offset(insetX, bottomY), Offset(insetX + corner, bottomY), Offset(insetX, bottomY - corner)),
                Triple(Offset(size.width - insetX, bottomY), Offset(size.width - insetX - corner, bottomY), Offset(size.width - insetX, bottomY - corner)),
            )
            for ((a, b, d) in pts) {
                drawLine(c, a, b, stroke, cap = StrokeCap.Round)
                drawLine(c, a, d, stroke, cap = StrokeCap.Round)
            }
            return@Canvas
        }
        val viewAspect = size.width / size.height
        val v = com.mtgscanner.scan.CardBox.mapToView(box, state.frameAspect, viewAspect)
        val l = v.left * size.width
        val t = v.top * size.height
        val r = v.right * size.width
        val b = v.bottom * size.height
        val corner = minOf(r - l, b - t) * 0.16f
        val flashing = System.currentTimeMillis() < state.flashUntilMs
        val color = if (flashing) Ink.SuccessOnDark else Ink.Bracket
        val wdt = if (flashing) 9f else 5f
        drawLine(color, Offset(l, t), Offset(l + corner, t), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(l, t), Offset(l, t + corner), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(r, t), Offset(r - corner, t), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(r, t), Offset(r, t + corner), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(l, b), Offset(l + corner, b), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(l, b), Offset(l, b - corner), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(r, b), Offset(r - corner, b), wdt, cap = StrokeCap.Round)
        drawLine(color, Offset(r, b), Offset(r, b - corner), wdt, cap = StrokeCap.Round)
    }
}
