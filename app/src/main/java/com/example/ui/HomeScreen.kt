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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateBlock
import com.example.core.designsystem.ErrorStateCard
import com.example.core.designsystem.ExpressiveLoadingBlock
import com.example.core.designsystem.ExpressiveSheet
import com.example.core.designsystem.LocalSheetClose
import com.example.core.designsystem.OrionPolygonIcon
import com.example.core.designsystem.SectionTitle
import com.example.core.designsystem.SegmentedGroup
import com.example.core.designsystem.SegmentedRow
import com.example.core.designsystem.SheetTitle
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.Sym
import com.example.core.designsystem.TonalCircleIcon
import com.example.core.designsystem.readableWidth
import com.example.core.designsystem.reveal
import com.example.core.designsystem.springClick
import com.example.core.designsystem.tnum
import com.example.core.designsystem.toTop
import com.example.data.local.UserSettings
import com.example.domain.model.DivisionNode
import com.example.domain.model.EprintItem
import com.example.domain.model.ProgramCatalog

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    settings: UserSettings,
    scrollToTopTrigger: Int = 0,
    bottomPadding: Dp = 24.dp,
    onSearchClick: () -> Unit,
    onRefresh: () -> Unit,
    onRetryMyProgram: () -> Unit,
    onSeeAllMyProgram: () -> Unit,
    onOpenItem: (Int) -> Unit,
    onOpenGuide: (Int) -> Unit,
    onSelectProgram: (DivisionNode?) -> Unit,
    onOpenAuthorSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showProgramPicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) listState.toTop()
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Orion-Style Header + SearchPill
        item {
            Column(
                modifier = Modifier.readableWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OrionPolygonIcon(
                            icon = Sym.School,
                            polygon = MaterialShapes.Cookie9Sided,
                            size = 46.dp,
                            contentDescription = "Logo RAMA Unimal"
                        )
                        Column {
                            Text(
                                text = "RAMA Unimal",
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Repositori Karya Ilmiah • Univ. Malikussaleh",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FilledTonalIconButton(
                        onClick = onRefresh,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.testTag("home_refresh_button")
                    ) {
                        Icon(Sym.Refresh, contentDescription = "Muat ulang beranda")
                    }
                }

                // Orion SearchPill Trigger
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .springClick(shape = CircleShape, onClick = onSearchClick)
                        .testTag("home_search_bar"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Sym.Search,
                            contentDescription = "Cari",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Cari judul skripsi, penulis, prodi, atau abstrak…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // "Prodi Saya" Personalized Feed Section
        item {
            Column(
                modifier = Modifier.readableWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.myDepartmentLabel.isNotBlank()) {
                                "Terbaru di ${settings.myDepartmentLabel}"
                            } else {
                                "Personalisasi Prodi Anda"
                            },
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (settings.myDepartmentLabel.isNotBlank()) {
                            TextButton(
                                onClick = onSeeAllMyProgram,
                                modifier = Modifier.testTag("see_all_prodi_button")
                            ) {
                                Text("Semua")
                            }
                        }
                        TextButton(
                            onClick = { showProgramPicker = true },
                            modifier = Modifier.testTag("select_prodi_button")
                        ) {
                            Text(if (settings.myDepartmentLabel.isBlank()) "Pilih Prodi" else "Ganti")
                        }
                    }
                }

                when {
                    settings.myDepartmentLabel.isBlank() -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .springClick(shape = RoundedCornerShape(24.dp)) {
                                    showProgramPicker = true
                                },
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OrionPolygonIcon(
                                    icon = Sym.Category,
                                    polygon = MaterialShapes.Cookie6Sided,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pilih Fakultas & Program Studi",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tampilkan skripsi & tesis terbaru langsung dari jurusan Anda di Beranda.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Sym.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                    state.isMyProgramLoading -> {
                        ExpressiveLoadingBlock(message = "Memuat koleksi ${settings.myDepartmentLabel}…")
                    }
                    state.myProgramError -> {
                        ErrorStateCard(
                            message = "Gagal memuat feed terbaru prodi ${settings.myDepartmentLabel}.",
                            onRetry = onRetryMyProgram
                        )
                    }
                    state.myProgramItems.isEmpty() -> {
                        EmptyStateBlock(
                            icon = Sym.Article,
                            title = "Belum ada entri prodi",
                            subtitle = "Tidak ditemukan karya ilmiah pada prodi ini atau coba muat ulang.",
                            actionLabel = "Muat Ulang",
                            onAction = onRetryMyProgram
                        )
                    }
                    else -> {
                        val preview = state.myProgramItems.take(4)
                        SegmentedGroup {
                            preview.forEachIndexed { idx, summary ->
                                SegmentedRow(
                                    index = idx,
                                    count = preview.size,
                                    title = summary.title,
                                    subtitle = buildString {
                                        if (summary.authors.isNotEmpty()) append(summary.authors.joinToString(", "))
                                        if (summary.year.isNotBlank()) append(" • ${summary.year}")
                                    },
                                    leading = {
                                        TonalCircleIcon(
                                            icon = Sym.Article,
                                            tintSeed = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    trailing = { Icon(Sym.ChevronRight, contentDescription = null) },
                                    onClick = { onOpenItem(summary.eprintId) },
                                    modifier = Modifier.reveal(idx)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Official RAMA Guides Quick Access
        item {
            Column(
                modifier = Modifier.readableWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionTitle(
                    title = "Panduan Resmi RAMA",
                    subtitle = "Dokumen PDF resmi UPT TIK Universitas Malikussaleh"
                )
                SegmentedGroup {
                    SegmentedRow(
                        index = 0,
                        count = 2,
                        title = "01 • Panduan Mendaftar Akun RAMA",
                        subtitle = "PDF Resmi UPT TIK Unimal • Buka langsung offline",
                        leading = {
                            TonalCircleIcon(icon = Sym.MenuBook, tintSeed = MaterialTheme.colorScheme.tertiary)
                        },
                        trailing = { Icon(Sym.PictureAsPdf, contentDescription = "Buka PDF Panduan 1") },
                        onClick = { onOpenGuide(1) },
                        modifier = Modifier.testTag("guide_1_row")
                    )
                    SegmentedRow(
                        index = 1,
                        count = 2,
                        title = "02 • Panduan Unggah Mandiri",
                        subtitle = "Alur unggah tugas akhir, skripsi & tesis",
                        leading = {
                            TonalCircleIcon(icon = Sym.MenuBook, tintSeed = MaterialTheme.colorScheme.secondary)
                        },
                        trailing = { Icon(Sym.PictureAsPdf, contentDescription = "Buka PDF Panduan 2") },
                        onClick = { onOpenGuide(2) },
                        modifier = Modifier.testTag("guide_2_row")
                    )
                }
            }
        }

        // Top Downloaded (IRStats2 AJAX)
        if (state.topDownloaded.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.readableWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionTitle(
                        title = "Paling Banyak Diunduh",
                        subtitle = "Statistik IRStats2 real-time repositori"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(state.topDownloaded, key = { _, e -> e.eprintId }) { idx, entry ->
                            Surface(
                                modifier = Modifier
                                    .width(256.dp)
                                    .reveal(idx)
                                    .springClick(shape = RoundedCornerShape(22.dp)) {
                                        onOpenItem(entry.eprintId)
                                    },
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = "#${entry.rank}",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "${entry.downloads} unduhan",
                                            style = MaterialTheme.typography.labelSmall.tnum(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Authors
        if (state.topAuthors.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.readableWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionTitle(title = "Penulis Terpopuler")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.topAuthors, key = { "${it.rank}_${it.name}" }) { author ->
                            Surface(
                                modifier = Modifier.springClick(shape = RoundedCornerShape(20.dp)) {
                                    onOpenAuthorSearch(author.name)
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TonalCircleIcon(
                                        icon = Sym.Person,
                                        tintSeed = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Column {
                                        Text(
                                            text = author.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${author.downloads} unduhan",
                                            style = MaterialTheme.typography.labelSmall.tnum(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Latest Collections
        item {
            SectionTitle(
                title = "Koleksi Terbaru",
                subtitle = "Publikasi termutakhir di RAMA Unimal",
                modifier = Modifier.readableWidth()
            )
        }

        when {
            state.isLoading && state.latestItems.isEmpty() -> {
                item { ExpressiveLoadingBlock("Mengambil koleksi terbaru…") }
            }
            state.errorMessage != null && state.latestItems.isEmpty() -> {
                item {
                    ErrorStateCard(
                        message = state.errorMessage,
                        onRetry = onRefresh,
                        modifier = Modifier.readableWidth()
                    )
                }
            }
            else -> {
                itemsIndexed(
                    items = state.latestItems,
                    key = { _, item -> item.eprintId }
                ) { idx, item ->
                    LatestEprintRow(
                        item = item,
                        index = idx,
                        totalCount = state.latestItems.size,
                        onClick = { onOpenItem(item.eprintId) },
                        modifier = Modifier
                            .readableWidth()
                            .reveal(idx)
                    )
                }
            }
        }
    }

    if (showProgramPicker) {
        ProgramPickerSheet(
            selectedFilter = settings.myDepartmentFilter,
            onSelect = { prog ->
                onSelectProgram(prog)
                showProgramPicker = false
            },
            onDismiss = { showProgramPicker = false }
        )
    }
}

@Composable
private fun LatestEprintRow(
    item: EprintItem,
    index: Int,
    totalCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasRestricted = item.documents.any { it.isRestricted }
    val subtitle = buildString {
        if (item.authors.isNotEmpty()) append(item.authors.joinToString(", "))
        if (item.year.isNotBlank()) append(" • ${item.year}")
        if (item.departmentName.isNotBlank()) append("\n${item.departmentName}")
    }

    SegmentedRow(
        index = index,
        count = totalCount,
        title = item.title,
        subtitle = subtitle,
        titleMaxLines = 3,
        subtitleMaxLines = 3,
        leading = {
            TonalCircleIcon(
                icon = if (item.itemType.equals("book", true)) Sym.MenuBook else Sym.Description,
                tintSeed = MaterialTheme.colorScheme.primary
            )
        },
        trailing = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.year.isNotBlank()) {
                    StatusPill(
                        text = item.year,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (hasRestricted) {
                    Icon(
                        imageVector = Sym.Lock,
                        contentDescription = "Full-text khusus anggota",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        },
        onClick = onClick,
        modifier = modifier.padding(bottom = 2.dp)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProgramPickerSheet(
    selectedFilter: String,
    onSelect: (DivisionNode?) -> Unit,
    onDismiss: () -> Unit
) {
    val groups = remember { ProgramCatalog.groupedByFaculty() }
    ExpressiveSheet(onDismiss = onDismiss) {
        val close = LocalSheetClose.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SheetTitle(
                    title = "Program Studi",
                    icon = Sym.School,
                    subtitle = "47 Program Studi Universitas Malikussaleh",
                    modifier = Modifier.weight(1f)
                )
                if (selectedFilter.isNotBlank()) {
                    FilledTonalButton(
                        onClick = {
                            onSelect(null)
                            close()
                        },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text("Reset")
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.height(440.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(groups, key = { it.slug }) { fac ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = fac.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        SegmentedGroup {
                            fac.programs.forEachIndexed { idx, prog ->
                                val isSelected = prog.departmentFilterValue == selectedFilter
                                SegmentedRow(
                                    index = idx,
                                    count = fac.programs.size,
                                    selected = isSelected,
                                    title = prog.name,
                                    subtitle = "Kode ${prog.code} • ${prog.count} koleksi",
                                    trailing = {
                                        if (isSelected) {
                                            Icon(Sym.CheckCircle, contentDescription = "Terpilih")
                                        }
                                    },
                                    onClick = {
                                        onSelect(prog)
                                        close()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
