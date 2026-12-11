package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EmptyStateBlock
import com.example.core.designsystem.ErrorStateCard
import com.example.core.designsystem.ExpressiveLoadingBlock
import com.example.core.designsystem.ExpressiveSheet
import com.example.core.designsystem.LocalSheetClose
import com.example.core.designsystem.OrionCtaButton
import com.example.core.designsystem.OrionPolygonIcon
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
import com.example.data.local.SearchHistoryEntity
import com.example.domain.model.AuthorEntry
import com.example.domain.model.DivisionNode
import com.example.domain.model.EprintSummary
import com.example.domain.model.ProgramCatalog
import com.example.domain.model.SearchQuery
import com.example.domain.model.SearchResultPage
import com.example.domain.model.SubjectNode

private val SORT_OPTIONS = listOf(
    "-date/creators_name/title" to "Terbaru",
    "date/creators_name/title" to "Terlama",
    "title" to "Judul A-Z",
    "creators_name" to "Penulis A-Z"
)

private val DIVISION_YEARS = listOf("", "2026", "2025", "2024", "2023", "2022")

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowseAndSearchScreen(
    state: BrowseUiState,
    searchHistory: List<SearchHistoryEntity>,
    scrollToTopTrigger: Int = 0,
    bottomPadding: Dp = 24.dp,
    onSelectPillar: (BrowsePillar) -> Unit,
    onRunSearch: (SearchQuery) -> Unit,
    onExitSearch: () -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenDivision: (DivisionNode, String, Int) -> Unit,
    onOpenYear: (String, Int) -> Unit,
    onOpenSubject: (SubjectNode, Int) -> Unit,
    onSelectAuthorLetter: (String, String) -> Unit,
    onOpenAuthor: (AuthorEntry) -> Unit,
    onPaginateDrill: (Int) -> Unit,
    onRetryDrill: () -> Unit,
    onCloseDrill: () -> Unit,
    onOpenItem: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var keywordInput by remember(state.searchQuery.keyword) { mutableStateOf(state.searchQuery.keyword) }
    var showAdvancedSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = state.isSearchMode || state.drillTitle != null) {
        when {
            state.isSearchMode -> {
                keywordInput = ""
                onExitSearch()
            }
            state.drillTitle != null -> onCloseDrill()
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Search Bar + Advanced Filter Trigger
        Column(
            modifier = Modifier
                .readableWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = keywordInput,
                    onValueChange = { keywordInput = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("browse_search_input"),
                    placeholder = { Text("Cari judul, penulis, kata kunci…") },
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = { Icon(Sym.Search, contentDescription = null) },
                    trailingIcon = {
                        if (keywordInput.isNotBlank() || state.isSearchMode) {
                            IconButton(
                                onClick = {
                                    keywordInput = ""
                                    onExitSearch()
                                },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(Sym.Close, contentDescription = "Bersihkan pencarian")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (keywordInput.isNotBlank()) {
                                onRunSearch(SearchQuery(keyword = keywordInput.trim()))
                            }
                        }
                    )
                )

                FilledTonalIconButton(
                    onClick = { showAdvancedSheet = true },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("advanced_search_button")
                ) {
                    Icon(Sym.Tune, contentDescription = "Pencarian Lanjutan")
                }
            }

            // Recent search history chips + Clear All
            if (!state.isSearchMode && state.drillTitle == null && searchHistory.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pencarian Terakhir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onClearHistory,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("clear_search_history_button")
                        ) {
                            Text("Hapus Semua", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(searchHistory.take(8), key = { it.query }) { hist ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    keywordInput = hist.query
                                    onRunSearch(SearchQuery(keyword = hist.query))
                                },
                                label = { Text(hist.query, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = {
                                    Icon(Sym.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { onDeleteHistory(hist.query) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Sym.Close,
                                            contentDescription = "Hapus ${hist.query}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Active Filter Chips & Sort options when in Search Mode
            if (state.isSearchMode) {
                ActiveSearchFiltersBar(
                    query = state.searchQuery,
                    onUpdateQuery = { onRunSearch(it.copy(offset = 0)) },
                    onClearAll = {
                        keywordInput = ""
                        onExitSearch()
                    }
                )
            }

            // 4-Pillar Segmented Switcher (when not inside search or drill-down)
            if (!state.isSearchMode && state.drillTitle == null) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    BrowsePillar.entries.forEachIndexed { idx, pillar ->
                        SegmentedButton(
                            selected = state.activePillar == pillar,
                            onClick = { onSelectPillar(pillar) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = BrowsePillar.entries.size
                            ),
                            label = {
                                Text(
                                    text = when (pillar) {
                                        BrowsePillar.FACULTIES -> "Prodi"
                                        BrowsePillar.YEARS -> "Tahun"
                                        BrowsePillar.SUBJECTS -> "Subjek"
                                        BrowsePillar.AUTHORS -> "Penulis"
                                    },
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.testTag("browse_pillar_${pillar.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Content Area
        when {
            state.isSearchMode -> {
                SearchResultsContent(
                    state = state,
                    scrollToTopTrigger = scrollToTopTrigger,
                    bottomPadding = bottomPadding,
                    onPageChange = { newOffset ->
                        onRunSearch(state.searchQuery.copy(offset = newOffset))
                    },
                    onOpenItem = onOpenItem,
                    onBackToBrowse = {
                        keywordInput = ""
                        onExitSearch()
                    }
                )
            }
            state.drillTitle != null -> {
                DrillDownContent(
                    state = state,
                    scrollToTopTrigger = scrollToTopTrigger,
                    bottomPadding = bottomPadding,
                    onBack = onCloseDrill,
                    onRetry = onRetryDrill,
                    onDivisionYearSelect = { yr ->
                        state.activeDrillDivision?.let { prog -> onOpenDivision(prog, yr, 0) }
                    },
                    onPageChange = onPaginateDrill,
                    onOpenItem = onOpenItem
                )
            }
            else -> {
                PillarListContent(
                    state = state,
                    scrollToTopTrigger = scrollToTopTrigger,
                    bottomPadding = bottomPadding,
                    onOpenDivision = { prog -> onOpenDivision(prog, "", 0) },
                    onOpenYear = { yr -> onOpenYear(yr, 0) },
                    onOpenSubject = { subj -> onOpenSubject(subj, 0) },
                    onSelectAuthorLetter = onSelectAuthorLetter,
                    onOpenAuthor = onOpenAuthor,
                    onRetry = { onSelectPillar(state.activePillar) }
                )
            }
        }
    }

    if (showAdvancedSheet) {
        AdvancedSearchSheet(
            initial = state.searchQuery,
            onSubmit = { query ->
                keywordInput = query.keyword.ifBlank { query.title }
                showAdvancedSheet = false
                onRunSearch(query)
            },
            onDismiss = { showAdvancedSheet = false }
        )
    }
}

@Composable
private fun ActiveSearchFiltersBar(
    query: SearchQuery,
    onUpdateQuery: (SearchQuery) -> Unit,
    onClearAll: () -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (query.title.isNotBlank()) {
            item {
                FilterChip(
                    selected = true,
                    onClick = { onUpdateQuery(query.copy(title = "")) },
                    label = { Text("Judul: ${query.title}") },
                    trailingIcon = { Icon(Sym.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
        if (query.author.isNotBlank()) {
            item {
                FilterChip(
                    selected = true,
                    onClick = { onUpdateQuery(query.copy(author = "")) },
                    label = { Text("Penulis: ${query.author}") },
                    trailingIcon = { Icon(Sym.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
        if (query.year.isNotBlank()) {
            item {
                FilterChip(
                    selected = true,
                    onClick = { onUpdateQuery(query.copy(year = "")) },
                    label = { Text("Tahun: ${query.year}") },
                    trailingIcon = { Icon(Sym.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
        if (query.departmentFilterValue.isNotBlank()) {
            val prodiName = ProgramCatalog.programs
                .firstOrNull { it.departmentFilterValue == query.departmentFilterValue }?.name
                ?: query.departmentFilterValue
            item {
                FilterChip(
                    selected = true,
                    onClick = { onUpdateQuery(query.copy(departmentFilterValue = "")) },
                    label = { Text(prodiName) },
                    trailingIcon = { Icon(Sym.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
        if (query.subjectCode.isNotBlank()) {
            item {
                FilterChip(
                    selected = true,
                    onClick = { onUpdateQuery(query.copy(subjectCode = "")) },
                    label = { Text("Subjek: ${query.subjectCode}") },
                    trailingIcon = { Icon(Sym.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
        if (query.itemType.isNotBlank()) {
            val lbl = ProgramCatalog.itemTypes.firstOrNull { it.first == query.itemType }?.second ?: query.itemType
            item {
                FilterChip(
                    selected = true,
                    onClick = { onUpdateQuery(query.copy(itemType = "")) },
                    label = { Text(lbl) },
                    trailingIcon = { Icon(Sym.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
            }
        }
        items(SORT_OPTIONS, key = { it.first }) { (orderCode, orderLabel) ->
            FilterChip(
                selected = query.order == orderCode,
                onClick = {
                    if (query.order != orderCode) onUpdateQuery(query.copy(order = orderCode))
                },
                label = { Text(orderLabel) }
            )
        }
        item {
            TextButton(onClick = onClearAll) {
                Text("Keluar Cari")
            }
        }
    }
}

@Composable
private fun PillarListContent(
    state: BrowseUiState,
    scrollToTopTrigger: Int,
    bottomPadding: Dp,
    onOpenDivision: (DivisionNode) -> Unit,
    onOpenYear: (String) -> Unit,
    onOpenSubject: (SubjectNode) -> Unit,
    onSelectAuthorLetter: (String, String) -> Unit,
    onOpenAuthor: (AuthorEntry) -> Unit,
    onRetry: () -> Unit
) {
    if (state.isBrowseLoading) {
        ExpressiveLoadingBlock("Memuat indeks RAMA Unimal…")
        return
    }
    if (state.browseError != null) {
        BoxErrorWrapper(state.browseError, onRetry)
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopTrigger, state.activePillar) {
        if (scrollToTopTrigger > 0) listState.toTop()
    }

    when (state.activePillar) {
        BrowsePillar.FACULTIES -> {
            var expandedFaculty by rememberSaveable { mutableStateOf("FT/") }
            LazyColumn(
                state = listState,
                modifier = Modifier.readableWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.facultyGroups, key = { it.slug }) { fac ->
                    val isExpanded = expandedFaculty == fac.slug
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .springClick(shape = RoundedCornerShape(22.dp)) {
                                    expandedFaculty = if (isExpanded) "" else fac.slug
                                }
                                .testTag("faculty_${fac.slug.trimEnd('/')}"),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TonalCircleIcon(icon = Sym.School, tintSeed = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fac.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${fac.programs.size} Program Studi • ${fac.count} karya",
                                        style = MaterialTheme.typography.bodySmall.tnum(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isExpanded) Sym.ExpandLess else Sym.ExpandMore,
                                    contentDescription = if (isExpanded) "Tutup" else "Buka"
                                )
                            }
                        }

                        if (isExpanded) {
                            SegmentedGroup {
                                fac.programs.forEachIndexed { idx, prog ->
                                    SegmentedRow(
                                        index = idx,
                                        count = fac.programs.size,
                                        title = prog.name,
                                        subtitle = "Kode ${prog.code} • ${prog.count} koleksi",
                                        trailing = { Icon(Sym.ChevronRight, contentDescription = null) },
                                        onClick = { onOpenDivision(prog) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        BrowsePillar.YEARS -> {
            LazyColumn(
                state = listState,
                modifier = Modifier.readableWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Sym.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Tahun dengan >2.000 karya (2024–2026+) otomatis memakai Mesin Bypass Paginasi agar tetap dapat diakses tanpa error batas web.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                itemsIndexed(state.years, key = { _, y -> y.year }) { idx, bucket ->
                    SegmentedRow(
                        index = idx,
                        count = state.years.size,
                        title = "Tahun ${bucket.year}",
                        subtitle = "${bucket.count} karya ilmiah",
                        leading = {
                            TonalCircleIcon(icon = Sym.CalendarMonth, tintSeed = MaterialTheme.colorScheme.primary)
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (bucket.count > 2000) {
                                    StatusPill(
                                        text = "Bypass 2000",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                Icon(Sym.ChevronRight, contentDescription = null)
                            }
                        },
                        onClick = { onOpenYear(bucket.year) },
                        modifier = Modifier.reveal(idx)
                    )
                }
            }
        }

        BrowsePillar.SUBJECTS -> {
            var subjectFilter by rememberSaveable { mutableStateOf("") }
            val filteredSubjects = remember(state.subjects, subjectFilter) {
                if (subjectFilter.isBlank()) state.subjects
                else state.subjects.filter {
                    it.title.contains(subjectFilter, ignoreCase = true) ||
                        it.code.contains(subjectFilter, ignoreCase = true)
                }
            }
            Column(modifier = Modifier.readableWidth().fillMaxSize()) {
                OutlinedTextField(
                    value = subjectFilter,
                    onValueChange = { subjectFilter = it },
                    placeholder = { Text("Saring subjek LoC (mis. Economics, Engineering)…") },
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = { Icon(Sym.Search, contentDescription = null) },
                    trailingIcon = {
                        if (subjectFilter.isNotBlank()) {
                            IconButton(onClick = { subjectFilter = "" }) {
                                Icon(Sym.Close, contentDescription = "Bersihkan")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("subject_filter_input")
                )
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(filteredSubjects, key = { i, s -> "${i}_${s.href}" }) { idx, subj ->
                        SegmentedRow(
                            index = idx,
                            count = filteredSubjects.size,
                            title = subj.title,
                            subtitle = buildString {
                                append("${subj.count} koleksi")
                                if (!subj.isChild) append(" • Kategori Utama")
                            },
                            containerColor = if (subj.isChild) {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            leading = {
                                TonalCircleIcon(
                                    icon = Sym.Category,
                                    tintSeed = if (subj.isChild) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (subj.count > 2000) {
                                        StatusPill(
                                            text = "Bypass 2000",
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                    Icon(Sym.ChevronRight, contentDescription = null)
                                }
                            },
                            onClick = { onOpenSubject(subj) }
                        )
                    }
                }
            }
        }

        BrowsePillar.AUTHORS -> {
            var authorFilter by rememberSaveable(state.selectedAuthorLetter) { mutableStateOf("") }
            val filteredAuthors = remember(state.authors, authorFilter) {
                if (authorFilter.isBlank()) state.authors
                else state.authors.filter { it.name.contains(authorFilter, ignoreCase = true) }
            }
            Column(modifier = Modifier.readableWidth().fillMaxSize()) {
                if (state.authorLetters.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.authorLetters, key = { it.first }) { (label, href) ->
                            FilterChip(
                                selected = state.selectedAuthorLetter.equals(label, ignoreCase = true),
                                onClick = { onSelectAuthorLetter(href, label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = authorFilter,
                    onValueChange = { authorFilter = it },
                    placeholder = { Text("Saring nama penulis huruf ${state.selectedAuthorLetter.ifBlank { "A" }}…") },
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = { Icon(Sym.Search, contentDescription = null) },
                    trailingIcon = {
                        if (authorFilter.isNotBlank()) {
                            IconButton(onClick = { authorFilter = "" }) {
                                Icon(Sym.Close, contentDescription = "Bersihkan")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("author_filter_input")
                )
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPadding),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(filteredAuthors, key = { i, a -> "${i}_${a.href}" }) { idx, author ->
                        SegmentedRow(
                            index = idx,
                            count = filteredAuthors.size,
                            title = author.name,
                            subtitle = "${author.count} karya terdaftar",
                            leading = {
                                TonalCircleIcon(icon = Sym.Person, tintSeed = MaterialTheme.colorScheme.secondary)
                            },
                            trailing = { Icon(Sym.ChevronRight, contentDescription = null) },
                            onClick = { onOpenAuthor(author) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrillDownContent(
    state: BrowseUiState,
    scrollToTopTrigger: Int,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDivisionYearSelect: (String) -> Unit,
    onPageChange: (Int) -> Unit,
    onOpenItem: (Int) -> Unit
) {
    Column(modifier = Modifier.readableWidth().fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("drill_back_button")) {
                Icon(Sym.ArrowBack, contentDescription = "Kembali")
            }
            Text(
                text = state.drillTitle.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // Inline Year Filter Chips inside Division Drill-down
        if (state.activeDrillDivision != null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(DIVISION_YEARS, key = { it }) { yr ->
                    val label = if (yr.isBlank()) "Semua Tahun" else yr
                    FilterChip(
                        selected = state.activeDrillDivisionYear == yr,
                        onClick = { onDivisionYearSelect(yr) },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (state.isBrowseLoading) {
            ExpressiveLoadingBlock("Mengambil daftar karya…")
            return
        }
        if (state.browseError != null) {
            BoxErrorWrapper(state.browseError, onRetry)
            return
        }

        val page = state.drillPage
        if (page != null) {
            if (page.items.isEmpty()) {
                EmptyStateBlock(
                    icon = Sym.Article,
                    title = "Belum ada koleksi",
                    subtitle = "Tidak ditemukan karya ilmiah pada filter kategori ini."
                )
            } else {
                SearchPageList(
                    page = page,
                    currentOffset = (page.startIndex - 1).coerceAtLeast(0),
                    scrollToTopTrigger = scrollToTopTrigger,
                    bottomPadding = bottomPadding,
                    onPageChange = onPageChange,
                    onOpenItem = onOpenItem
                )
            }
        } else if (state.drillItems.isEmpty()) {
            EmptyStateBlock(
                icon = Sym.Article,
                title = "Belum ada koleksi",
                subtitle = "Tidak ditemukan karya ilmiah pada kategori ini."
            )
        } else {
            val listState = rememberLazyListState()
            LaunchedEffect(scrollToTopTrigger) {
                if (scrollToTopTrigger > 0) listState.toTop()
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(state.drillItems, key = { _, it -> it.eprintId }) { idx, summary ->
                    SummarySegmentedRow(summary, idx, state.drillItems.size) {
                        onOpenItem(summary.eprintId)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultsContent(
    state: BrowseUiState,
    scrollToTopTrigger: Int,
    bottomPadding: Dp,
    onPageChange: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBackToBrowse: () -> Unit
) {
    if (state.isSearching) {
        ExpressiveLoadingBlock("Mencari di repositori RAMA Unimal…")
        return
    }
    if (state.searchError != null) {
        BoxErrorWrapper(state.searchError) {
            onPageChange(state.searchQuery.offset)
        }
        return
    }
    val page = state.searchResult
    if (page == null || page.items.isEmpty()) {
        Column(modifier = Modifier.readableWidth().fillMaxSize()) {
            EmptyStateBlock(
                icon = Sym.Search,
                title = "Tidak ditemukan hasil",
                subtitle = "Coba ubah kata kunci, tahun, atau filter Program Studi pada Pencarian Lanjutan.",
                actionLabel = "Kembali ke Penjelajahan",
                onAction = onBackToBrowse
            )
        }
        return
    }

    SearchPageList(
        page = page,
        currentOffset = state.searchQuery.offset,
        scrollToTopTrigger = scrollToTopTrigger,
        bottomPadding = bottomPadding,
        onPageChange = onPageChange,
        onOpenItem = onOpenItem,
        modifier = Modifier.readableWidth()
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchPageList(
    page: SearchResultPage,
    currentOffset: Int,
    scrollToTopTrigger: Int,
    bottomPadding: Dp,
    onPageChange: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(scrollToTopTrigger, currentOffset) {
        if (scrollToTopTrigger > 0 || currentOffset >= 0) {
            listState.scrollToItem(0)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Menampilkan ${page.startIndex}–${page.endIndex} dari ${page.totalCount} hasil",
                    style = MaterialTheme.typography.labelLarge.tnum(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (page.usedBypass2000) {
                    StatusPill(
                        text = "Bypass 2000 Aktif",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        itemsIndexed(page.items, key = { _, it -> it.eprintId }) { idx, summary ->
            SummarySegmentedRow(summary, idx, page.items.size) {
                onOpenItem(summary.eprintId)
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = { onPageChange((currentOffset - 20).coerceAtLeast(0)) },
                    enabled = currentOffset >= 20,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.testTag("pagination_prev_button")
                ) {
                    Icon(Sym.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sebelumnya")
                }
                Button(
                    onClick = { onPageChange(currentOffset + 20) },
                    enabled = page.hasNext,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.testTag("pagination_next_button")
                ) {
                    Text("Berikutnya")
                    Spacer(Modifier.width(6.dp))
                    Icon(Sym.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun SummarySegmentedRow(
    summary: EprintSummary,
    index: Int,
    count: Int,
    onClick: () -> Unit
) {
    val sub = buildString {
        if (summary.authors.isNotEmpty()) append(summary.authors.joinToString(", "))
        if (summary.year.isNotBlank()) append(" (${summary.year})")
        if (summary.typeLabel.isNotBlank()) append(" • ${summary.typeLabel}")
        if (summary.availabilityHint.isNotBlank()) append("\n${summary.availabilityHint}")
    }
    SegmentedRow(
        index = index,
        count = count,
        title = summary.title,
        subtitle = sub,
        titleMaxLines = 3,
        subtitleMaxLines = 3,
        leading = {
            TonalCircleIcon(icon = Sym.Article, tintSeed = MaterialTheme.colorScheme.primary)
        },
        trailing = { Icon(Sym.ChevronRight, contentDescription = null) },
        onClick = onClick
    )
}

@Composable
private fun BoxErrorWrapper(message: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.readableWidth().padding(16.dp)) {
        ErrorStateCard(message = message, onRetry = onRetry)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AdvancedSearchSheet(
    initial: SearchQuery,
    onSubmit: (SearchQuery) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initial.title) }
    var author by remember { mutableStateOf(initial.author) }
    var abstractText by remember { mutableStateOf(initial.abstractText) }
    var year by remember { mutableStateOf(initial.year) }
    var subjectCode by remember { mutableStateOf(initial.subjectCode) }
    var selectedDept by remember { mutableStateOf(initial.departmentFilterValue) }
    var selectedType by remember { mutableStateOf(initial.itemType) }
    var prodiQuery by remember { mutableStateOf("") }

    val filteredProdi = remember(prodiQuery) {
        if (prodiQuery.isBlank()) ProgramCatalog.programs
        else ProgramCatalog.programs.filter {
            it.name.contains(prodiQuery, ignoreCase = true) ||
                it.code.contains(prodiQuery, ignoreCase = true) ||
                it.facultyName.contains(prodiQuery, ignoreCase = true)
        }
    }

    ExpressiveSheet(onDismiss = onDismiss) {
        val close = LocalSheetClose.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SheetTitle(
                title = "Pencarian Lanjutan",
                icon = Sym.Tune,
                subtitle = "Filter presisi judul, penulis, tahun, subjek, & 47 prodi"
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul Karya Ilmiah") },
                modifier = Modifier.fillMaxWidth().testTag("adv_title_input"),
                singleLine = true
            )
            OutlinedTextField(
                value = author,
                onValueChange = { author = it },
                label = { Text("Nama Penulis") },
                modifier = Modifier.fillMaxWidth().testTag("adv_author_input"),
                singleLine = true
            )
            OutlinedTextField(
                value = abstractText,
                onValueChange = { abstractText = it },
                label = { Text("Kata Kunci Abstrak") },
                modifier = Modifier.fillMaxWidth().testTag("adv_abstract_input"),
                singleLine = true
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Tahun (mis. 2026)") },
                    modifier = Modifier.weight(1f).testTag("adv_year_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = subjectCode,
                    onValueChange = { subjectCode = it.uppercase().take(12) },
                    label = { Text("Kode LoC (mis. HB)") },
                    modifier = Modifier.weight(1f).testTag("adv_subject_input"),
                    singleLine = true
                )
            }

            Text(
                text = "Tipe Karya",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ProgramCatalog.itemTypes, key = { it.first }) { (code, label) ->
                    FilterChip(
                        selected = selectedType == code,
                        onClick = { selectedType = code },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                text = "Filter Program Studi (47 Prodi)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                value = prodiQuery,
                onValueChange = { prodiQuery = it },
                placeholder = { Text("Cari nama prodi atau kode (mis. 55201)…") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Sym.Search, contentDescription = null) }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedDept.isBlank(),
                        onClick = { selectedDept = "" },
                        label = { Text("Semua Prodi") }
                    )
                }
                items(filteredProdi, key = { it.departmentFilterValue }) { prog ->
                    FilterChip(
                        selected = selectedDept == prog.departmentFilterValue,
                        onClick = {
                            selectedDept = if (selectedDept == prog.departmentFilterValue) "" else prog.departmentFilterValue
                        },
                        label = { Text("${prog.code} • ${prog.name}") }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        title = ""
                        author = ""
                        abstractText = ""
                        year = ""
                        subjectCode = ""
                        selectedDept = ""
                        selectedType = ""
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).height(56.dp).testTag("reset_advanced_search")
                ) {
                    Text("Reset")
                }
                OrionCtaButton(
                    text = "Terapkan Filter",
                    icon = Sym.Search,
                    onClick = {
                        onSubmit(
                            SearchQuery(
                                title = title.trim(),
                                author = author.trim(),
                                abstractText = abstractText.trim(),
                                year = year.trim(),
                                departmentFilterValue = selectedDept,
                                subjectCode = subjectCode.trim(),
                                itemType = selectedType
                            )
                        )
                        close()
                    },
                    modifier = Modifier
                        .weight(1.7f)
                        .testTag("submit_advanced_search")
                )
            }
        }
    }
}
