package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateBlock
import com.example.core.designsystem.OrionPolygonIcon
import com.example.core.designsystem.SegmentedRow
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.Sym
import com.example.core.designsystem.TonalCircleIcon
import com.example.core.designsystem.readableWidth
import com.example.core.designsystem.reveal
import com.example.core.designsystem.toTop
import com.example.core.designsystem.tnum
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadedPdfEntity
import com.example.data.local.ReadHistoryEntity
import com.example.domain.model.formatBytes

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SavedLibraryScreen(
    bookmarks: List<BookmarkEntity>,
    downloadedPdfs: List<DownloadedPdfEntity>,
    readHistory: List<ReadHistoryEntity>,
    offlineVaultBytes: Long,
    scrollToTopTrigger: Int = 0,
    bottomPadding: Dp = 24.dp,
    onOpenItem: (Int) -> Unit,
    onRemoveBookmark: (Int) -> Unit,
    onOpenOfflinePdf: (DownloadedPdfEntity) -> Unit,
    onDeleteOfflinePdf: (DownloadedPdfEntity) -> Unit,
    onClearReadHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var filterQuery by remember { mutableStateOf("") }
    var pendingDeletePdf by remember { mutableStateOf<DownloadedPdfEntity?>(null) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val bookmarksListState = rememberLazyListState()
    val pdfsListState = rememberLazyListState()
    val historyListState = rememberLazyListState()

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            when (selectedTab) {
                0 -> bookmarksListState.toTop()
                1 -> pdfsListState.toTop()
                else -> historyListState.toTop()
            }
        }
    }

    val tabLabels = listOf(
        "Bookmark (${bookmarks.size})",
        "Brankas PDF (${downloadedPdfs.size})",
        "Riwayat (${readHistory.size})"
    )

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .readableWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    OrionPolygonIcon(
                        icon = Sym.FolderFilled,
                        polygon = MaterialShapes.Cookie6Sided,
                        size = 42.dp
                    )
                    Column {
                        Text(
                            text = "Pustaka Tersimpan",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${bookmarks.size} bookmark • ${downloadedPdfs.size} PDF offline",
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusPill(
                    text = formatBytes(offlineVaultBytes),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabLabels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, tabLabels.size),
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.tnum(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("saved_subtab_$idx")
                    )
                }
            }

            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text("Saring koleksi tersimpan…") },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                leadingIcon = { Icon(Sym.Search, contentDescription = null) },
                trailingIcon = {
                    if (filterQuery.isNotBlank()) {
                        IconButton(onClick = { filterQuery = "" }) {
                            Icon(Sym.Close, contentDescription = "Bersihkan saringan")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("saved_filter_input")
            )
        }

        when (selectedTab) {
            0 -> {
                val filtered = remember(bookmarks, filterQuery) {
                    if (filterQuery.isBlank()) bookmarks
                    else bookmarks.filter {
                        it.title.contains(filterQuery, true) ||
                            it.authorsJoined.contains(filterQuery, true) ||
                            it.departmentName.contains(filterQuery, true)
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyStateBlock(
                        icon = Sym.Bookmark,
                        title = if (filterQuery.isBlank()) "Belum ada bookmark" else "Tidak ditemukan bookmark",
                        subtitle = if (filterQuery.isBlank()) {
                            "Tandai skripsi, tesis, atau buku di halaman detail agar dapat dibaca kembali kapan saja meski tanpa internet."
                        } else {
                            "Coba ubah kata kunci penyaring Anda."
                        },
                        modifier = Modifier.readableWidth()
                    )
                } else {
                    LazyColumn(
                        state = bookmarksListState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, b -> b.eprintId }) { idx, bm ->
                            val sub = buildString {
                                if (bm.authorsJoined.isNotBlank()) {
                                    append(bm.authorsJoined.replace(" | ", ", "))
                                }
                                if (bm.year.isNotBlank()) append(" (${bm.year})")
                                if (bm.departmentName.isNotBlank()) append("\n${bm.departmentName}")
                            }
                            SegmentedRow(
                                index = idx,
                                count = filtered.size,
                                title = bm.title,
                                subtitle = sub,
                                titleMaxLines = 3,
                                subtitleMaxLines = 3,
                                leading = {
                                    TonalCircleIcon(
                                        icon = Sym.BookmarkFilled,
                                        tintSeed = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailing = {
                                    IconButton(
                                        onClick = { onRemoveBookmark(bm.eprintId) },
                                        modifier = Modifier.testTag("remove_bookmark_${bm.eprintId}")
                                    ) {
                                        Icon(
                                            imageVector = Sym.Delete,
                                            contentDescription = "Hapus bookmark",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = { onOpenItem(bm.eprintId) },
                                modifier = Modifier
                                    .readableWidth()
                                    .reveal(idx)
                                    .testTag("bookmark_item_${bm.eprintId}")
                            )
                        }
                    }
                }
            }

            1 -> {
                val filtered = remember(downloadedPdfs, filterQuery) {
                    if (filterQuery.isBlank()) downloadedPdfs
                    else downloadedPdfs.filter {
                        it.filename.contains(filterQuery, true) ||
                            it.itemTitle.contains(filterQuery, true)
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyStateBlock(
                        icon = Sym.Folder,
                        title = if (filterQuery.isBlank()) "Brankas PDF Offline kosong" else "PDF tidak ditemukan",
                        subtitle = if (filterQuery.isBlank()) {
                            "Tekan ikon unduh pada dokumen PDF di halaman detail untuk menyimpannya secara permanen di perangkat."
                        } else {
                            "Coba ubah kata kunci penyaring Anda."
                        },
                        modifier = Modifier.readableWidth()
                    )
                } else {
                    LazyColumn(
                        state = pdfsListState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, d -> d.docKey }) { idx, pdf ->
                            val sub = buildString {
                                append(pdf.itemTitle)
                                append("\n")
                                append(formatBytes(pdf.filesizeBytes))
                                append(" • ")
                                append(if (pdf.isRestricted) "Terbatas Anggota" else "Publik")
                            }
                            SegmentedRow(
                                index = idx,
                                count = filtered.size,
                                title = pdf.filename,
                                subtitle = sub,
                                titleMaxLines = 2,
                                subtitleMaxLines = 3,
                                leading = {
                                    TonalCircleIcon(
                                        icon = if (pdf.isRestricted) Sym.Lock else Sym.PictureAsPdf,
                                        tintSeed = if (pdf.isRestricted) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                },
                                trailing = {
                                    IconButton(
                                        onClick = { pendingDeletePdf = pdf },
                                        modifier = Modifier.testTag("delete_offline_${pdf.docKey}")
                                    ) {
                                        Icon(
                                            imageVector = Sym.Delete,
                                            contentDescription = "Hapus PDF offline",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                },
                                onClick = { onOpenOfflinePdf(pdf) },
                                modifier = Modifier
                                    .readableWidth()
                                    .reveal(idx)
                                    .testTag("offline_pdf_${pdf.docKey}")
                            )
                        }
                    }
                }
            }

            else -> {
                val filtered = remember(readHistory, filterQuery) {
                    if (filterQuery.isBlank()) readHistory
                    else readHistory.filter {
                        it.title.contains(filterQuery, true) ||
                            it.authorsJoined.contains(filterQuery, true)
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyStateBlock(
                        icon = Sym.History,
                        title = if (filterQuery.isBlank()) "Belum ada riwayat baca" else "Riwayat tidak ditemukan",
                        subtitle = if (filterQuery.isBlank()) {
                            "Karya ilmiah yang Anda buka akan tercatat otomatis beserta progres halaman terakhir."
                        } else {
                            "Coba ubah kata kunci penyaring Anda."
                        },
                        modifier = Modifier.readableWidth()
                    )
                } else {
                    LazyColumn(
                        state = historyListState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier
                                    .readableWidth()
                                    .padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { showClearHistoryDialog = true },
                                    modifier = Modifier.testTag("clear_read_history_button")
                                ) {
                                    Icon(Sym.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bersihkan Riwayat")
                                }
                            }
                        }
                        itemsIndexed(filtered, key = { _, h -> h.eprintId }) { idx, hist ->
                            val hasProgress = hist.lastPage > 0 && hist.totalPages > 0
                            val sub = buildString {
                                if (hist.authorsJoined.isNotBlank()) append(hist.authorsJoined)
                                if (hist.year.isNotBlank()) append(" (${hist.year})")
                                if (hasProgress) {
                                    append(" • Hal. ${hist.lastPage}/${hist.totalPages}")
                                }
                            }
                            Column(modifier = Modifier.readableWidth().reveal(idx)) {
                                SegmentedRow(
                                    index = idx,
                                    count = filtered.size,
                                    title = hist.title,
                                    subtitle = sub,
                                    titleMaxLines = 2,
                                    subtitleMaxLines = 2,
                                    leading = {
                                        TonalCircleIcon(
                                            icon = Sym.History,
                                            tintSeed = MaterialTheme.colorScheme.secondary
                                        )
                                    },
                                    trailing = {
                                        if (hasProgress) {
                                            StatusPill(
                                                text = "${((hist.lastPage * 100f) / hist.totalPages.coerceAtLeast(1)).toInt()}%",
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        } else {
                                            Icon(Sym.ChevronRight, contentDescription = null)
                                        }
                                    },
                                    onClick = { onOpenItem(hist.eprintId) },
                                    modifier = Modifier.testTag("history_item_${hist.eprintId}")
                                )
                                if (hasProgress) {
                                    LinearWavyProgressIndicator(
                                        progress = { (hist.lastPage.toFloat() / hist.totalPages.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeletePdf?.let { pdf ->
        AlertDialog(
            onDismissRequest = { pendingDeletePdf = null },
            title = { Text("Hapus PDF Offline?") },
            text = {
                Text("Berkas \"${pdf.filename}\" akan dihapus dari penyimpanan offline perangkat.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteOfflinePdf(pdf)
                        pendingDeletePdf = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_offline_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePdf = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Bersihkan Riwayat Baca?") },
            text = {
                Text("Seluruh catatan karya ilmiah dan posisi halaman baca terakhir akan dihapus dari perangkat ini.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearReadHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text("Bersihkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
