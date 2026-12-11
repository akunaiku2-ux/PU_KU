package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.ErrorStateCard
import com.example.core.designsystem.ExpressiveLoadingBlock
import com.example.core.designsystem.ExpressiveSheet
import com.example.core.designsystem.LocalSheetClose
import com.example.core.designsystem.MonoFontFamily
import com.example.core.designsystem.OrionCtaButton
import com.example.core.designsystem.SectionTitle
import com.example.core.designsystem.SegmentedGroup
import com.example.core.designsystem.SegmentedRow
import com.example.core.designsystem.SheetTitle
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.Sym
import com.example.core.designsystem.TonalCircleIcon
import com.example.core.designsystem.readableWidth
import com.example.core.designsystem.reveal
import com.example.core.designsystem.tnum
import com.example.data.local.DownloadedPdfEntity
import com.example.domain.CitationFormatter
import com.example.domain.model.CitationFormat
import com.example.domain.model.EprintDocument
import com.example.domain.model.EprintItem

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ItemDetailScreen(
    eprintId: Int,
    state: DetailUiState,
    isBookmarked: Boolean,
    downloadedDocs: List<DownloadedPdfEntity>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleBookmark: (EprintItem) -> Unit,
    onOpenDocument: (EprintItem, EprintDocument, Boolean) -> Unit,
    onAuthorClick: (String) -> Unit,
    onKeywordClick: (String) -> Unit,
    onCitationCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val displayState = if (
        state.eprintId == eprintId ||
        (state.eprintId == null && state.item?.eprintId == eprintId)
    ) {
        state
    } else {
        DetailUiState(isLoading = true, eprintId = eprintId)
    }
    var showCitationSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 80
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Box(contentAlignment = Alignment.CenterStart) {
                        AnimatedVisibility(
                            visible = !scrolled || displayState.item == null,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = "Detail Karya #$eprintId",
                                style = MaterialTheme.typography.titleMedium.tnum(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        AnimatedVisibility(
                            visible = scrolled && displayState.item != null,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Text(
                                text = displayState.item?.title.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Sym.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    displayState.item?.let { item ->
                        IconButton(
                            onClick = { onToggleBookmark(item) },
                            modifier = Modifier.testTag("detail_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Sym.BookmarkFilled else Sym.Bookmark,
                                contentDescription = if (isBookmarked) "Hapus bookmark" else "Simpan bookmark",
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, "${item.title}\n${item.uri}")
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Tautan RAMA"))
                            },
                            modifier = Modifier.testTag("detail_share_button")
                        ) {
                            Icon(Sym.Share, contentDescription = "Bagikan tautan permanen")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            displayState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .readableWidth()
                ) {
                    ExpressiveLoadingBlock(message = "Memuat metadata & daftar dokumen…")
                }
            }
            displayState.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .readableWidth()
                        .padding(16.dp)
                ) {
                    ErrorStateCard(message = displayState.errorMessage, onRetry = onRetry)
                }
            }
            displayState.item != null -> {
                val item = displayState.item
                val downloadedIds = remember(downloadedDocs) { downloadedDocs.map { it.docId }.toSet() }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Badges & Title
                    item {
                        Column(
                            modifier = Modifier
                                .readableWidth()
                                .reveal(0),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (item.year.isNotBlank()) {
                                    StatusPill(
                                        text = item.year,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                StatusPill(
                                    text = item.thesisType.ifBlank { item.itemType }.uppercase(),
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (item.departmentName.isNotBlank()) {
                                Text(
                                    text = item.departmentName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Clickable Authors & Primary Action Buttons
                    item {
                        Column(
                            modifier = Modifier
                                .readableWidth()
                                .reveal(1),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (item.authors.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item.authors.forEach { author ->
                                        AssistChip(
                                            onClick = { onAuthorClick(author) },
                                            label = { Text(author) },
                                            leadingIcon = {
                                                Icon(Sym.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showCitationSheet = true },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cite_button")
                                ) {
                                    Icon(Sym.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Kutip / Sitasi", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onToggleBookmark(item) },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        if (isBookmarked) Sym.BookmarkFilled else Sym.Bookmark,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isBookmarked) "Tersimpan" else "Bookmark", maxLines = 1)
                                }
                            }
                        }
                    }

                    // PDF Documents Segmented Card
                    item {
                        Column(
                            modifier = Modifier
                                .readableWidth()
                                .reveal(2),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionTitle(
                                title = "Berkas Dokumen PDF (${item.documents.size})",
                                subtitle = if (item.documents.isNotEmpty()) {
                                    "Ketuk baris untuk membaca offline • Ikon unduh untuk Brankas PDF"
                                } else null
                            )
                            if (item.documents.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Tidak ada berkas PDF terlampir pada item ini.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                SegmentedGroup {
                                    item.documents.forEachIndexed { idx, doc ->
                                        val isOffline = doc.docId in downloadedIds
                                        val isDownloading = displayState.activeDownloadDocId == doc.docId
                                        Column {
                                            SegmentedRow(
                                                index = idx,
                                                count = item.documents.size,
                                                title = doc.filename,
                                                subtitle = buildString {
                                                    append(doc.formattedSize)
                                                    append(" • ")
                                                    append(if (doc.isRestricted) "Khusus Anggota RAMA" else "Akses Publik")
                                                    if (isOffline) append(" • Tersimpan Offline")
                                                },
                                                leading = {
                                                    TonalCircleIcon(
                                                        icon = if (doc.isRestricted) Sym.Lock else Sym.PictureAsPdf,
                                                        tintSeed = if (doc.isRestricted) {
                                                            MaterialTheme.colorScheme.tertiary
                                                        } else {
                                                            MaterialTheme.colorScheme.primary
                                                        }
                                                    )
                                                },
                                                trailing = {
                                                    IconButton(
                                                        onClick = { onOpenDocument(item, doc, true) },
                                                        modifier = Modifier.testTag("download_doc_${doc.docId}")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isOffline) Sym.CheckCircle else Sym.Download,
                                                            contentDescription = if (isOffline) "Tersimpan offline" else "Simpan offline",
                                                            tint = if (isOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                },
                                                onClick = { onOpenDocument(item, doc, false) },
                                                modifier = Modifier.testTag("open_doc_${doc.docId}")
                                            )
                                            if (isDownloading) {
                                                val frac = displayState.downloadProgress?.fraction ?: -1f
                                                if (frac >= 0f) {
                                                    LinearWavyProgressIndicator(
                                                        progress = { frac },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                                    )
                                                } else {
                                                    LinearWavyProgressIndicator(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Abstract Card
                    if (item.abstractText.isNotBlank()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .readableWidth()
                                    .reveal(3)
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Abstrak",
                                        style = MaterialTheme.typography.titleMediumEmphasized
                                    )
                                    Text(
                                        text = item.abstractText,
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Keywords
                    if (item.keywords.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .readableWidth()
                                    .reveal(4),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SectionTitle(title = "Kata Kunci")
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item.keywords.forEach { kw ->
                                        AssistChip(
                                            onClick = { onKeywordClick(kw) },
                                            label = { Text(kw) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Metadata Segmented Table
                    item {
                        val metaRows = buildList {
                            if (item.advisors.isNotEmpty()) add("Pembimbing" to item.advisors.joinToString(", "))
                            if (item.subjects.isNotEmpty()) add("Subjek LoC" to item.subjects.joinToString(" • "))
                            if (item.divisions.isNotEmpty()) add("Divisi" to item.divisions.joinToString(" › "))
                            if (item.dateDeposited.isNotBlank()) add("Tanggal Deposit" to item.dateDeposited)
                            if (item.lastModified.isNotBlank()) add("Pembaruan Terakhir" to item.lastModified)
                            add("URI Permanen" to item.uri)
                        }
                        Column(
                            modifier = Modifier
                                .readableWidth()
                                .reveal(5),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionTitle(title = "Metadata Repositori")
                            SegmentedGroup {
                                metaRows.forEachIndexed { idx, (label, value) ->
                                    val isUri = label == "URI Permanen"
                                    SegmentedRow(
                                        index = idx,
                                        count = metaRows.size,
                                        title = label,
                                        subtitle = value,
                                        subtitleMaxLines = 3,
                                        trailing = if (isUri) {
                                            {
                                                Icon(
                                                    imageVector = Sym.ContentCopy,
                                                    contentDescription = "Salin URI Permanen",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = if (isUri) {
                                            {
                                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cb.setPrimaryClip(ClipData.newPlainText("URI RAMA Unimal", value))
                                                onCitationCopied("URI permanen disalin ke clipboard.")
                                            }
                                        } else null,
                                        modifier = if (isUri) Modifier.testTag("copy_uri_row") else Modifier
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showCitationSheet && displayState.item != null) {
        CitationBottomSheet(
            item = displayState.item,
            onCopy = { fmtLabel ->
                onCitationCopied("Sitasi $fmtLabel disalin ke clipboard.")
            },
            onDismiss = { showCitationSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CitationBottomSheet(
    item: EprintItem,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(CitationFormat.APA) }
    val formatted = remember(item, selectedFormat) {
        CitationFormatter.format(item, selectedFormat)
    }

    ExpressiveSheet(onDismiss = onDismiss) {
        val close = LocalSheetClose.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SheetTitle(
                title = "Ekspor Sitasi 1-Klik",
                icon = Sym.FormatQuote,
                subtitle = "Format standar akademik siap tempel untuk skripsi & jurnal"
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CitationFormat.entries.forEachIndexed { idx, fmt ->
                    SegmentedButton(
                        selected = selectedFormat == fmt,
                        onClick = { selectedFormat = fmt },
                        shape = SegmentedButtonDefaults.itemShape(idx, CitationFormat.entries.size),
                        label = { Text(fmt.label, maxLines = 1) },
                        modifier = Modifier.testTag("citation_tab_${fmt.name.lowercase()}")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formatted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = if (selectedFormat == CitationFormat.BIBTEX || selectedFormat == CitationFormat.RIS) {
                            MonoFontFamily
                        } else {
                            MaterialTheme.typography.bodyMedium.fontFamily
                        },
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(16.dp)
                        .testTag("citation_preview_text")
                )
            }

            OrionCtaButton(
                text = "Salin Format ${selectedFormat.label}",
                icon = Sym.ContentCopy,
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Sitasi RAMA", formatted))
                    onCopy(selectedFormat.label)
                    close()
                },
                modifier = Modifier.testTag("copy_citation_button")
            )
        }
    }
}
