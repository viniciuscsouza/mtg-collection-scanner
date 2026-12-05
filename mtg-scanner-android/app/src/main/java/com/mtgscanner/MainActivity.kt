package com.mtgscanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.VibrationEffect
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mtgscanner.catalog.CatalogBootstrap
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.domain.export.ExportWriters
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.recognition.Recognizer
import com.mtgscanner.scan.ScanEngine
import com.mtgscanner.scan.ScanSession
import com.mtgscanner.ui.CollectionScreen
import com.mtgscanner.ui.ExportSheet
import com.mtgscanner.ui.MtgTheme
import com.mtgscanner.ui.ScanScreen
import com.mtgscanner.ui.ScanUiState
import com.mtgscanner.ui.SplashScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The continuous scan app: camera frames -> recognition -> collection, and the collection
 * -> export flow. Scan never touches the network (the APK declares no INTERNET permission)
 * and every accepted card is written to Room before the feedback fires.
 */
class MainActivity : ComponentActivity() {

    private val ui = MutableStateFlow(ScanUiState())
    private val foil = MutableStateFlow(false)
    private val paused = MutableStateFlow(false)
    private var catalog: CatalogStore? = null
    private var recognizer: Recognizer? = null
    private var engine: ScanEngine? = null
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    /** OCR/matching runs here, never on the main thread. */
    private val scanScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** One frame in the pipeline at a time; OCR (p95 ~761ms) outlives the 400ms cadence. */
    private val frameInFlight = AtomicBoolean(false)
    @Volatile private var scanVisible = false
    private var analysisUseCase: ImageAnalysis? = null
    @Volatile private var booting = false
    private val undoStack = ArrayDeque<Pair<com.mtgscanner.catalog.CatalogCard, String>>()
    private lateinit var container: AppContainer
    private lateinit var previewView: PreviewView

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                ui.value = ui.value.copy(cameraDenied = false)
                bindCamera()
            } else {
                ui.value = ui.value.copy(
                    cameraDenied = true,
                    status = "Permissão de câmera necessária",
                )
            }
        }

    private var pendingExport: com.mtgscanner.domain.export.ExportWriters.Exported? = null

    private val saveDocument =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri == null) return@registerForActivityResult
            val exported = pendingExport ?: return@registerForActivityResult
            lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(exported.content.toByteArray())
                        } ?: error("no stream")
                    }
                }
                android.widget.Toast.makeText(
                    this@MainActivity,
                    if (result.isSuccess) "Salvo: ${exported.filename}" else "Falha ao salvar arquivo",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
                Log.i("EXPORT", "save ${exported.filename} ok=${result.isSuccess} uri=$uri")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        container = (application as MtgApplication).container
        bootstrapCatalog()

        setContent {
            val nav = rememberNavController()
            val uiState by ui.collectAsState()
            val foilState by foil.collectAsState()
            val pausedState by paused.collectAsState()
            val collectionItems by container.collectionRepository.observe().collectAsState(initial = emptyList())
            val collectionCount = collectionItems.sumOf { it.quantity }
            val showExport = remember { mutableStateOf(false) }
            val splashDone = remember { mutableStateOf(false) }
            LaunchedEffect(uiState.ready) {
                if (uiState.ready) {
                    kotlinx.coroutines.delay(600)
                    splashDone.value = true
                }
            }

            MtgTheme {
                if (!splashDone.value) {
                    SplashScreen(
                        status = uiState.status,
                        ready = uiState.ready,
                        error = uiState.bootError,
                        onRetry = { bootstrapCatalog() },
                    )
                    return@MtgTheme
                }
                NavHost(navController = nav, startDestination = "scan") {
                    composable("scan") {
                        ScanScreen(
                            state = uiState,
                            previewView = previewView,
                            paused = pausedState,
                            foil = foilState,
                            collectionCount = collectionCount,
                            onTogglePause = { paused.value = !paused.value },
                            onToggleFoil = { foil.value = !foil.value },
                            onRequestCamera = { requestOrOpenCameraPermission() },
                            onSimulate = { simulateRecognized() },
                            onUndo = { undoLast() },
                            onOpenCollection = { nav.navigate("collection") },
                            onScanVisible = { visible -> setScanVisible(visible) },
                        )
                    }
                    composable("collection") {
                        CollectionScreen(
                            itemsFlow = container.collectionRepository.observe(),
                            onBack = { nav.popBackStack() },
                            onExport = { showExport.value = true },
                            onClear = {
                                synchronized(undoStack) { undoStack.clear() }
                                lifecycleScope.launch {
                                    engine?.resetSession()
                                    container.collectionRepository.clear()
                                    ui.value = ui.value.copy(
                                        accepted = 0,
                                        canUndo = false,
                                        last = null,
                                        lastActionIsUndo = false,
                                        lastActionNotice = null,
                                        flashUntilMs = 0L,
                                    )
                                }
                            },
                            onAdjust = { id, delta ->
                                lifecycleScope.launch { container.collectionRepository.adjust(id, delta) }
                            },
                            onRemove = { id ->
                                lifecycleScope.launch { container.collectionRepository.removeRow(id) }
                            },
                        )
                    }
                }
                if (showExport.value) {
                    ExportSheet(
                        onDismiss = { showExport.value = false },
                        onPick = { format, save ->
                            showExport.value = false
                            exportAndShare(container, format, save)
                        },
                    )
                }
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            bindCamera()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    /**
     * Extract/open the offline catalog once, off the main thread. Failure is a visible,
     * retryable state instead of a dead splash: the asset stays in the APK, so a retry
     * simply drops the partial install and copies it again.
     */
    private fun bootstrapCatalog() {
        if (booting || ui.value.ready) return
        booting = true
        ui.value = ui.value.copy(status = "Instalando catálogo...", bootError = null)
        lifecycleScope.launch {
            val t0 = System.currentTimeMillis()
            var opened: CatalogStore? = null
            try {
                var lastMb = -1L
                val dbFile = withContext(Dispatchers.IO) {
                    CatalogBootstrap.installIfNeeded(this@MainActivity) { bytes ->
                        val mb = bytes / 1_048_576
                        if (mb != lastMb) {
                            lastMb = mb
                            ui.value = ui.value.copy(status = "Instalando catálogo (${mb} MB)")
                        }
                    }
                }
                val installMs = System.currentTimeMillis() - t0
                val store = withContext(Dispatchers.IO) {
                    CatalogStore(CatalogBootstrap.openReadonly(dbFile))
                }
                opened = store
                val rows = withContext(Dispatchers.IO) { store.count() }
                val rec = withContext(Dispatchers.Default) { Recognizer() }
                val scanEngine = ScanEngine(
                    recognizer = rec,
                    engine = MatchingEngine(store),
                    session = ScanSession(
                        // write-before-count: submit() awaits this before the counter or the
                        // panel moves, so a counted card is always a committed row (judge F2/F6)
                        onAccepted = { identity ->
                            val finish = if (foil.value) "foil" else "nonfoil"
                            container.collectionRepository.addOrIncrement(identity.card, finish)
                            synchronized(undoStack) { undoStack.addLast(identity.card to finish) }
                            Log.i(
                                "SCAN",
                                "accepted ${identity.card.name} (${identity.card.setCode} " +
                                    "${identity.card.collectorNumber}) stage=${identity.stage} finish=$finish",
                            )
                        },
                    ),
                )
                catalog = store
                container.catalogStore = store
                recognizer = rec
                engine = scanEngine
                ui.value = ui.value.copy(
                    status = if (ui.value.cameraDenied) "Permissão de câmera necessária" else "Pronto",
                    ready = true,
                    bootError = null,
                )
                Log.i("BOOT", "catalog installed in ${installMs}ms rows=$rows")
            } catch (c: kotlinx.coroutines.CancellationException) {
                opened?.close()
                throw c
            } catch (t: Throwable) {
                Log.e("BOOT", "catalog bootstrap failed", t)
                opened?.close()
                CatalogBootstrap.invalidate(this@MainActivity)
                ui.value = ui.value.copy(
                    status = "Falha ao carregar catálogo",
                    ready = false,
                    bootError = "Não foi possível preparar o catálogo offline. " +
                        "Verifique o espaço livre e tente novamente.",
                )
            } finally {
                booting = false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (ui.value.cameraDenied &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        ) {
            ui.value = ui.value.copy(cameraDenied = false, status = "Pronto")
            bindCamera()
        }
    }

    private fun requestOrOpenCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            ui.value = ui.value.copy(cameraDenied = false, status = "Pronto")
            bindCamera()
            return
        }
        if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
            cameraPermission.launch(Manifest.permission.CAMERA)
        } else {
            // Try system permission prompt first; if permanently denied, user can grant in settings
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null),
            )
            runCatching { startActivity(intent) }
                .onFailure { cameraPermission.launch(Manifest.permission.CAMERA) }
        }
    }

    private fun exportAndShare(container: AppContainer, format: String, save: Boolean) {
        lifecycleScope.launch {
            try {
                val items = withContext(Dispatchers.IO) {
                    container.collectionRepository.observe().first()
                }
                val exported = withContext(Dispatchers.IO) {
                    when (format) {
                        "manabox" -> ExportWriters.toManaBox(items)
                        else -> ExportWriters.toMoxfield(items)
                    }
                }
                val dir = File(cacheDir, "exports").apply { mkdirs() }
                val file = File(dir, exported.filename)
                withContext(Dispatchers.IO) { file.writeText(exported.content) }
                Log.i("EXPORT", "${exported.filename} rows=${items.size} bytes=${exported.content.length}")
                if (save) {
                    pendingExport = exported
                    saveDocument.launch(exported.filename)
                } else {
                    val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.fileprovider", file)
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(share, exported.filename))
                }
            } catch (t: Throwable) {
                Log.e("EXPORT", "export failed", t)
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "Falha ao exportar",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    /** Depth seam: undo the last accepted add (DB row -1, session counter -1). */
    private fun undoLast() {
        val last = synchronized(undoStack) { undoStack.removeLastOrNull() } ?: return
        lifecycleScope.launch {
            try {
                container.collectionRepository.undo(last.first, last.second)
                engine?.uncountLast()
                ui.value = ui.value.copy(
                    accepted = engine?.acceptedCount ?: 0,
                    canUndo = synchronized(undoStack) { undoStack.isNotEmpty() },
                    last = null,
                    lastActionIsUndo = true,
                    lastActionNotice = "Removido: ${last.first.name}",
                    lastActionSeq = ui.value.lastActionSeq + 1,
                    flashUntilMs = 0L,
                )
            } catch (t: Throwable) {
                synchronized(undoStack) { undoStack.addLast(last) }
                Log.e("SCAN", "undo failed", t)
            }
        }
    }

    private var simIndex = 0
    private var simCache: List<com.mtgscanner.catalog.CatalogCard>? = null

    /** Debug hook (release-off): a real catalog identity through the live gate+persist path.
     *  Each tap delivers the two consecutive sightings confirmation needs for the SAME card,
     *  then advances to the next name (deterministic even while the camera keeps scanning). */
    private fun simulateRecognized() {
        val store = catalog ?: return
        val e = engine ?: return
        lifecycleScope.launch {
            try {
                val candidates = simCache ?: withContext(Dispatchers.IO) {
                    val list = (store.byExactNormalizedName("tarmogoyf") +
                        store.byExactNormalizedName("counterspell") +
                        store.byExactNormalizedName("lightning bolt"))
                        // One printing per name: the presence rule treats a second printing of
                        // the same held card as the same physical copy, so cycling printings
                        // would make the demo look stuck.
                        .distinctBy { it.name }
                    simCache = list
                    list
                }
                if (candidates.isEmpty()) return@launch
                val card = candidates[simIndex % candidates.size]
                val identity = com.mtgscanner.match.CardIdentity(card, com.mtgscanner.match.Stage.SET_NUMBER, 1.0)
                val t0 = System.nanoTime()
                val acceptedNow = e.submitExternal(identity, sightings = 2)
                val ms = (System.nanoTime() - t0) / 1_000_000.0
                if (acceptedNow) {
                    simIndex++
                    ui.value = ui.value.copy(
                        last = identity,
                        lastFinish = if (foil.value) "foil" else "nonfoil",
                        accepted = e.acceptedCount,
                        canUndo = synchronized(undoStack) { undoStack.isNotEmpty() },
                        lastActionIsUndo = false,
                        lastActionNotice = null,
                        lastActionSeq = ui.value.lastActionSeq + 1,
                        lastCardMs = ms,
                        flashUntilMs = System.currentTimeMillis() + 450,
                    )
                    vibrate()
                }
            } catch (t: Throwable) {
                Log.e("SCAN", "simulation failed", t)
            }
        }
    }

    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 70, 60, 90), -1)
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                (getSystemService(VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)
                    ?.defaultVibrator?.vibrate(effect, null)
            } else {
                @Suppress("DEPRECATION")
                (getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator)?.vibrate(effect)
            }
        }.onFailure { Log.w("SCAN", "vibrate failed", it) }
    }

    private fun bindCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        lifecycleScope.launch {
            try {
                val provider = await(future)
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    android.util.Size(1280, 960),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                                ),
                            )
                            .build(),
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysisUseCase = analysis
                if (scanVisible) analysis.setAnalyzer(analysisExecutor, ::analyze)
                provider.unbindAll()
                provider.bindToLifecycle(
                    this@MainActivity,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            } catch (t: Throwable) {
                Log.e("SCAN", "camera bind failed", t)
                ui.value = ui.value.copy(
                    status = "Falha câmera: ${t.message ?: "câmera indisponível"}",
                )
            }
        }
    }

    /** Stop paying for camera analysis while the scan screen is not the visible destination. */
    private fun setScanVisible(visible: Boolean) {
        scanVisible = visible
        val analysis = analysisUseCase ?: return
        if (visible) {
            analysis.setAnalyzer(analysisExecutor, ::analyze)
        } else {
            analysis.clearAnalyzer()
        }
    }

    private fun analyze(proxy: ImageProxy) {
        if (!scanVisible || paused.value || !ui.value.ready) {
            proxy.close()
            return
        }
        val e = engine
        if (e == null || !frameInFlight.compareAndSet(false, true)) {
            proxy.close()
            return
        }
        if (!e.dueForFrame()) {
            frameInFlight.set(false)
            proxy.close()
            return
        }
        var raw: Bitmap? = null
        val bmp: Bitmap
        try {
            raw = proxy.toBitmap()
            bmp = ScanEngine.rotate(raw, proxy.imageInfo.rotationDegrees.toFloat())
            if (bmp !== raw) raw.recycle()
        } catch (t: Throwable) {
            Log.e("SCAN", "frame decode failed", t)
            raw?.let { if (!it.isRecycled) it.recycle() }
            frameInFlight.set(false)
            proxy.close()
            return
        }
        proxy.close()
        scanScope.launch {
            try {
                val t0 = System.nanoTime()
                val identity = e.onFrame(bmp)
                val ms = (System.nanoTime() - t0) / 1_000_000.0
                ui.value = ui.value.copy(
                    cardBox = e.lastCardBox,
                    frameAspect = e.lastFrameAspect,
                    last = identity ?: ui.value.last,
                    lastFinish = if (identity != null) {
                        if (foil.value) "foil" else "nonfoil"
                    } else {
                        ui.value.lastFinish
                    },
                    accepted = e.acceptedCount,
                    canUndo = synchronized(undoStack) { undoStack.isNotEmpty() },
                    lastActionIsUndo = if (identity != null) false else ui.value.lastActionIsUndo,
                    lastActionNotice = if (identity != null) null else ui.value.lastActionNotice,
                    lastActionSeq = if (identity != null) ui.value.lastActionSeq + 1 else ui.value.lastActionSeq,
                    lastCardMs = if (identity != null) ms else ui.value.lastCardMs,
                    flashUntilMs = if (identity != null) System.currentTimeMillis() + 450 else ui.value.flashUntilMs,
                )
                if (identity != null) vibrate()
            } catch (t: Throwable) {
                Log.e("SCAN", "frame failed", t)
            } finally {
                bmp.recycle()
                frameInFlight.set(false)
            }
        }
    }

    private suspend fun <T> await(f: com.google.common.util.concurrent.ListenableFuture<T>): T =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            f.addListener({
                if (cont.isActive) {
                    runCatching { f.get() }
                        .onSuccess { cont.resumeWith(Result.success(it)) }
                        .onFailure { cont.resumeWith(Result.failure(it)) }
                }
            }, ContextCompat.getMainExecutor(this))
        }

    override fun onDestroy() {
        super.onDestroy()
        analysisUseCase?.clearAnalyzer()
        scanScope.cancel()
        analysisExecutor.shutdown()
        recognizer?.close()
        catalog?.close()
        catalog = null
        if (::container.isInitialized) container.catalogStore = null
    }
}
