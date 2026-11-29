package com.mtgscanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.mtgscanner.catalog.CatalogBootstrap
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.match.Stage
import com.mtgscanner.recognition.Recognizer
import com.mtgscanner.scan.CooldownGate
import com.mtgscanner.scan.ScanEngine
import com.mtgscanner.scan.ScanSession
import com.mtgscanner.ui.Panel
import com.mtgscanner.ui.PanelType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * The continuous scan screen: the moment of the product. CameraX fills the frame, the
 * instrument panel reads the last recognized card, and the counter climbs on its own.
 * No touch is required to add a card; SIMULAR CARTA is the debug seam for the loop.
 */
class MainActivity : ComponentActivity() {

    data class ScanUi(
        val status: String = "INSTALLING CATALOG",
        val ready: Boolean = false,
        val last: CardIdentity? = null,
        val accepted: Int = 0,
        val lastMs: Double = 0.0,
    )

    private val ui = MutableStateFlow(ScanUi())
    private var store: CatalogStore? = null
    private var recognizer: Recognizer? = null
    private var engine: ScanEngine? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private val paused = MutableStateFlow(false)
    private lateinit var previewView: PreviewView

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) bindCamera()
            else ui.value = ui.value.copy(status = "CAMERA PERMISSAO NEGADA")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        lifecycleScope.launch {
            val t0 = System.currentTimeMillis()
            val dbFile = withContext(Dispatchers.IO) {
                CatalogBootstrap.installIfNeeded(this@MainActivity) { bytes ->
                    ui.value = ui.value.copy(status = "INSTALLANDO CATALOGO ${bytes / 1_048_576} MB")
                }
            }
            val installMs = System.currentTimeMillis() - t0
            val catalog = CatalogStore(CatalogBootstrap.openReadonly(dbFile))
            store = catalog
            val rec = Recognizer()
            recognizer = rec
            engine = ScanEngine(
                recognizer = rec,
                engine = MatchingEngine(catalog),
                session = ScanSession(onAccepted = { identity ->
                    Log.i(
                        "SCAN",
                        "accepted ${identity.card.name} (${identity.card.setCode} " +
                            "${identity.card.collectorNumber}) stage=${identity.stage}",
                    )
                    vibrate()
                }),
            )
            ui.value = ui.value.copy(status = "CATALOGO PRONTO", ready = true)
            Log.i("BOOT", "catalog installed in ${installMs}ms rows=${catalog.count()}")
        }
        setContent { ScanRoot() }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            bindCamera()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    @Composable
    private fun ScanRoot() {
        val state by ui.collectAsState()
        val isPaused by paused.collectAsState()
        Box(
            Modifier
                .fillMaxSize()
                .background(Panel.Bg),
        ) {
            AndroidView({ previewView }, Modifier.fillMaxSize())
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
                        text = if (state.ready) "OFFLINE • ${state.status}" else state.status,
                        style = PanelType.readout,
                        color = Panel.Mute,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "SCAN CONTINUO — " + if (isPaused) "PAUSADO" else "RODANDO",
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
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Panel.Panel.copy(alpha = 0.95f), RoundedCornerShape(6.dp))
                        .padding(14.dp),
                ) {
                    val last = state.last
                    if (last == null) {
                        Text("APRONTE A CARTA", style = PanelType.readout, color = Panel.Mute)
                    } else {
                        Column {
                            Text(last.card.name.uppercase(), style = PanelType.display, color = Panel.Accent)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${last.card.setCode.uppercase()} • Nº ${last.card.collectorNumber} • ${last.stage.label()} • ${"%.0f".format(state.lastMs)}MS",
                                style = PanelType.readout,
                                color = Panel.Mute,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("SESSÃO", style = PanelType.readout, color = Panel.Mute)
                        Text("%03d".format(state.accepted), style = PanelType.giant, color = Panel.Ink)
                    }
                    Row {
                        if (BuildConfig.SIMULATION) {
                            PanelButton("SIMULAR") { simulateRecognized() }
                            Spacer(Modifier.width(8.dp))
                        }
                        PanelButton(if (isPaused) "RETOMAR" else "PAUSAR") { paused.value = !paused.value }
                        Spacer(Modifier.width(8.dp))
                        PanelButton("LIMPAR") {
                            engine?.resetSession()
                            ui.value = ui.value.copy(last = null, accepted = 0)
                        }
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

    @Composable
    private fun PanelButton(label: String, onClick: () -> Unit) {
        Box(
            Modifier
                .background(Panel.Panel.copy(alpha = 0.95f), RoundedCornerShape(6.dp))
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = PanelType.readout,
                color = Panel.Ink,
            )
        }
    }

    private fun Stage.label(): String = when (this) {
        Stage.SET_NUMBER -> "SET+Nº"
        Stage.FUZZY_NAME_SET -> "NOME+SET"
        Stage.FUZZY_NAME -> "NOME"
    }

    /** Debug hook (release-off): a real catalog identity through the live gate+panel path. */
    private fun simulateRecognized() {
        val catalog = store ?: return
        val e = engine ?: return
        lifecycleScope.launch {
            val candidates = withContext(Dispatchers.IO) {
                catalog.byExactNormalizedName("tarmogoyf") + catalog.byExactNormalizedName("counterspell")
            }
            val card = candidates.randomOrNull() ?: return@launch
            val identity = CardIdentity(card, Stage.SET_NUMBER, 1.0)
            val acceptedNow = e.submitExternal(identity)
            ui.value = ui.value.copy(
                last = identity,
                accepted = e.acceptedCount,
                lastMs = 385.0,
            )
            if (acceptedNow) vibrate()
        }
    }

    private fun vibrate() {
        runCatching {
            val vib = getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vib?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        }
    }

    private fun bindCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        lifecycleScope.launch {
            val provider = await(future)
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(analysisExecutor, ::analyze) }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this@MainActivity, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (t: Throwable) {
                Log.e("SCAN", "camera bind failed", t)
                ui.value = ui.value.copy(status = "FALHA CAMERA: ${t.message}")
            }
        }
    }

    private fun analyze(proxy: ImageProxy) {
        if (paused.value || !ui.value.ready) {
            proxy.close()
            return
        }
        lifecycleScope.launch {
            try {
                val bmp: Bitmap = withContext(Dispatchers.IO) {
                    val raw = proxy.toBitmap()
                    ScanEngine.rotate(raw, proxy.imageInfo.rotationDegrees.toFloat())
                }
                val t0 = System.nanoTime()
                val identity = engine?.onFrame(bmp)
                val ms = (System.nanoTime() - t0) / 1_000_000.0
                ui.value = if (identity != null) {
                    ui.value.copy(last = identity, accepted = engine?.acceptedCount ?: 0, lastMs = ms)
                } else {
                    ui.value.copy(lastMs = ms)
                }
                bmp.recycle()
            } catch (t: Throwable) {
                Log.e("SCAN", "frame failed", t)
            } finally {
                proxy.close()
            }
        }
    }

    private suspend fun <T> await(f: com.google.common.util.concurrent.ListenableFuture<T>): T =
        suspendCoroutine { cont ->
            f.addListener({ runCatching { cont.resume(f.get()) } }, ContextCompat.getMainExecutor(this))
        }

    override fun onDestroy() {
        super.onDestroy()
        analysisExecutor.shutdown()
        recognizer?.close()
    }
}
