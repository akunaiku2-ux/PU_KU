package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.designsystem.ErrorStateCard
import com.example.core.designsystem.ExpressiveLoadingBlock
import com.example.core.designsystem.Sym
import com.example.core.designsystem.tnum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val InvertColorMatrix = ColorMatrix(
    floatArrayOf(
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PdfReaderScreen(
    eprintId: Int,
    docId: Int,
    itemTitle: String,
    filename: String,
    filePath: String,
    initialPage: Int = 0,
    isPinnedOffline: Boolean,
    onBack: () -> Unit,
    onPinOffline: () -> Unit,
    onPageChanged: (Int, Int) -> Unit,
    onShareError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val pdfFile = remember(filePath) { File(filePath) }

    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var descriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by remember(filePath) { mutableIntStateOf(initialPage.coerceAtLeast(0)) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }

    var nightMode by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var viewportWidth by remember { mutableFloatStateOf(0f) }
    var viewportHeight by remember { mutableFloatStateOf(0f) }
    var showJumpDialog by remember { mutableStateOf(false) }

    val renderMutex = remember { Mutex() }
    val bitmapCache = remember(filePath) {
        // PdfRenderer pages are full-size ARGB bitmaps. Budget by bytes (not page count) to avoid
        // keeping several 15–20 MB pages alive on lower-memory phones.
        val maxCacheBytes = (Runtime.getRuntime().maxMemory() / 12L)
            .coerceIn(4L * 1024L * 1024L, 24L * 1024L * 1024L)
            .toInt()
        object : LruCache<Int, Bitmap>(maxCacheBytes) {
            override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)

            override fun entryRemoved(evicted: Boolean, key: Int?, oldValue: Bitmap?, newValue: Bitmap?) {
                // Avoid recycling while Jetpack Compose may hold a reference during the current frame.
            }
        }
    }

    BackHandler(enabled = showJumpDialog) {
        showJumpDialog = false
    }

    // Open PdfRenderer safely
    DisposableEffect(filePath) {
        var active = true
        val openResult = runCatching {
            if (!pdfFile.exists() || pdfFile.length() == 0L) {
                error("Berkas PDF tidak ditemukan di perangkat.")
            }
            val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val r = PdfRenderer(pfd)
            descriptor = pfd
            renderer = r
            pageCount = r.pageCount
            currentPage = initialPage.coerceIn(0, (r.pageCount - 1).coerceAtLeast(0))
        }
        openResult.onFailure { err ->
            if (active) {
                loadError = err.message ?: "Gagal membuka dokumen PDF."
                isRendering = false
            }
        }

        onDispose {
            active = false
            currentBitmap = null
            bitmapCache.evictAll()
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            renderer = null
            descriptor = null
        }
    }

    // Render current page + preload adjacent page on Dispatchers.IO serialized with renderMutex
    LaunchedEffect(renderer, currentPage, pageCount) {
        val activeRenderer = renderer ?: return@LaunchedEffect
        if (pageCount <= 0) return@LaunchedEffect

        val safePage = currentPage.coerceIn(0, pageCount - 1)
        if (safePage != currentPage) {
            currentPage = safePage
            return@LaunchedEffect
        }

        onPageChanged(safePage + 1, pageCount)
        loadError = null
        val cached = bitmapCache.get(safePage)
        if (cached != null && !cached.isRecycled) {
            currentBitmap = cached
            isRendering = false
        } else {
            currentBitmap = null
            isRendering = true
            val rendered = withContext(Dispatchers.IO) {
                renderPageSafe(activeRenderer, renderMutex, safePage)
            }
            if (rendered != null) {
                bitmapCache.put(safePage, rendered)
                currentBitmap = rendered
            } else {
                loadError = "Halaman gagal dirender."
            }
            isRendering = false
        }

        // Preload next page quietly
        val next = safePage + 1
        if (next < pageCount && bitmapCache.get(next) == null) {
            withContext(Dispatchers.IO) {
                renderPageSafe(activeRenderer, renderMutex, next)?.let { bmp ->
                    bitmapCache.put(next, bmp)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = filename,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = itemTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pdf_back_button")) {
                        Icon(Sym.ArrowBack, contentDescription = "Tutup pembaca PDF")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { nightMode = !nightMode },
                        modifier = Modifier.testTag("pdf_night_mode_button")
                    ) {
                        Icon(
                            imageVector = if (nightMode) Sym.LightMode else Sym.DarkMode,
                            contentDescription = "Mode Baca Malam",
                            tint = if (nightMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { if (!isPinnedOffline) onPinOffline() },
                        modifier = Modifier.testTag("pdf_pin_offline_button")
                    ) {
                        Icon(
                            imageVector = if (isPinnedOffline) Sym.CheckCircle else Sym.Download,
                            contentDescription = if (isPinnedOffline) "Tersimpan Offline" else "Simpan Offline",
                            tint = if (isPinnedOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfFile
                                )
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/pdf")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Buka di Aplikasi Lain"))
                            }.onFailure {
                                onShareError("Tidak ditemukan aplikasi pembaca PDF eksternal.")
                            }
                        },
                        modifier = Modifier.testTag("pdf_open_external_button")
                    ) {
                        Icon(Sym.OpenInNew, contentDescription = "Buka di Aplikasi Lain")
                    }
                }
            )
        },
        bottomBar = {
            if (pageCount > 0) {
                BottomAppBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (currentPage > 0) {
                                        currentPage--
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                },
                                enabled = currentPage > 0,
                                modifier = Modifier.testTag("pdf_prev_page")
                            ) {
                                Icon(Sym.ArrowBack, contentDescription = "Halaman sebelumnya")
                            }
                            Surface(
                                onClick = { showJumpDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.testTag("pdf_page_counter")
                            ) {
                                Text(
                                    text = "${currentPage + 1} / $pageCount",
                                    style = MaterialTheme.typography.labelLarge.tnum(),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (currentPage < pageCount - 1) {
                                        currentPage++
                                        scale = 1f
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                },
                                enabled = currentPage < pageCount - 1,
                                modifier = Modifier.testTag("pdf_next_page")
                            ) {
                                Icon(Sym.ArrowForward, contentDescription = "Halaman berikutnya")
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    scale = (scale - 0.5f).coerceAtLeast(1f)
                                    if (scale <= 1f) {
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        val maxX = ((viewportWidth * (scale - 1f)) / 2f).coerceAtLeast(0f)
                                        val maxY = ((viewportHeight * (scale - 1f)) / 2f).coerceAtLeast(0f)
                                        offsetX = offsetX.coerceIn(-maxX, maxX)
                                        offsetY = offsetY.coerceIn(-maxY, maxY)
                                    }
                                },
                                modifier = Modifier.testTag("pdf_zoom_out")
                            ) {
                                Icon(Sym.ZoomOut, contentDescription = "Perkecil")
                            }
                            Text(
                                text = "${(scale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.tnum()
                            )
                            IconButton(
                                onClick = { scale = (scale + 0.5f).coerceAtMost(4f) },
                                modifier = Modifier.testTag("pdf_zoom_in")
                            ) {
                                Icon(Sym.ZoomIn, contentDescription = "Perbesar")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(if (nightMode) Color(0xFF0A0A0A) else MaterialTheme.colorScheme.surfaceContainerLowest)
                .clipToBounds()
                .onSizeChanged {
                    viewportWidth = it.width.toFloat()
                    viewportHeight = it.height.toFloat()
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                loadError != null -> {
                    Column(modifier = Modifier.padding(20.dp)) {
                        ErrorStateCard(
                            message = loadError!!,
                            onRetry = onBack,
                            retryLabel = "Kembali"
                        )
                    }
                }
                isRendering && currentBitmap == null -> {
                    ExpressiveLoadingBlock("Membuka halaman PDF…")
                }
                currentBitmap != null -> {
                    val bmp = currentBitmap!!
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Halaman ${currentPage + 1} dari $pageCount",
                        contentScale = ContentScale.Fit,
                        colorFilter = if (nightMode) ColorFilter.colorMatrix(InvertColorMatrix) else null,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            scale = 2.2f
                                        }
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    if (newScale > 1.02f) {
                                        val maxX = ((viewportWidth * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                        val maxY = ((viewportHeight * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                        offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                        offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )
                }
            }
        }
    }

    if (showJumpDialog && pageCount > 1) {
        var pageInput by remember { mutableStateOf((currentPage + 1).toString()) }
        var sliderPos by remember { mutableFloatStateOf((currentPage + 1).toFloat()) }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Lompat ke Halaman") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Halaman ${sliderPos.roundToInt()} dari $pageCount",
                        style = MaterialTheme.typography.bodyMedium.tnum()
                    )
                    Slider(
                        value = sliderPos,
                        onValueChange = {
                            sliderPos = it
                            pageInput = it.roundToInt().toString()
                        },
                        valueRange = 1f..pageCount.toFloat()
                    )
                    OutlinedTextField(
                        value = pageInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }
                            pageInput = clean
                            clean.toIntOrNull()?.coerceIn(1, pageCount)?.let {
                                sliderPos = it.toFloat()
                            }
                        },
                        label = { Text("Nomor Halaman (1–$pageCount)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_jump_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = (pageInput.toIntOrNull() ?: sliderPos.roundToInt())
                            .coerceIn(1, pageCount)
                        currentPage = target - 1
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        showJumpDialog = false
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.testTag("pdf_jump_confirm")
                ) {
                    Text("Buka")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

private suspend fun renderPageSafe(
    renderer: PdfRenderer,
    mutex: Mutex,
    pageIndex: Int
): Bitmap? = mutex.withLock {
    runCatching {
        renderer.openPage(pageIndex).use { page ->
            val maxDim = 1800f
            val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
            val width = (page.width * 2).coerceIn(720, maxDim.toInt())
            val height = (width * aspect).roundToInt().coerceIn(400, 2600)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }.getOrNull()
}
