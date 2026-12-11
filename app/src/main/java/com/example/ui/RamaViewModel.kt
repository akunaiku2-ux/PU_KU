package com.example.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.ThemeMode
import com.example.data.auth.AuthState
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadedPdfEntity
import com.example.data.local.PdfStorageManager
import com.example.data.local.ReadHistoryEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SettingsStore
import com.example.data.local.UserSettings
import com.example.data.remote.AuthRequiredException
import com.example.data.remote.DownloadProgress
import com.example.data.repository.RamaRepository
import com.example.domain.model.AuthorEntry
import com.example.domain.model.DepositItem
import com.example.domain.model.DivisionNode
import com.example.domain.model.DocSecurity
import com.example.domain.model.EprintDocument
import com.example.domain.model.EprintItem
import com.example.domain.model.EprintSummary
import com.example.domain.model.FacultyGroup
import com.example.domain.model.ProgramCatalog
import com.example.domain.model.SearchQuery
import com.example.domain.model.SearchResultPage
import com.example.domain.model.StatAuthorEntry
import com.example.domain.model.StatEprintEntry
import com.example.domain.model.SubjectNode
import com.example.domain.model.UserProfile
import com.example.domain.model.YearBucket
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.io.File
import javax.inject.Inject

enum class BrowsePillar(val label: String) {
    FACULTIES("Fakultas & Prodi"),
    YEARS("Tahun"),
    SUBJECTS("Subjek"),
    AUTHORS("Penulis")
}

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val latestItems: List<EprintItem> = emptyList(),
    val myProgramItems: List<EprintSummary> = emptyList(),
    val isMyProgramLoading: Boolean = false,
    val myProgramError: Boolean = false,
    val topDownloaded: List<StatEprintEntry> = emptyList(),
    val topAuthors: List<StatAuthorEntry> = emptyList(),
    val errorMessage: String? = null
)

@Immutable
data class BrowseUiState(
    val activePillar: BrowsePillar = BrowsePillar.FACULTIES,
    val isSearchMode: Boolean = false,
    val searchQuery: SearchQuery = SearchQuery(),
    val searchResult: SearchResultPage? = null,
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val facultyGroups: List<FacultyGroup> = ProgramCatalog.groupedByFaculty(),
    val years: List<YearBucket> = emptyList(),
    val subjects: List<SubjectNode> = emptyList(),
    val authorLetters: List<Pair<String, String>> = emptyList(),
    val authors: List<AuthorEntry> = emptyList(),
    val selectedAuthorLetter: String = "",
    val drillTitle: String? = null,
    val drillItems: List<EprintSummary> = emptyList(),
    val drillPage: SearchResultPage? = null,
    val activeDrillDivision: DivisionNode? = null,
    val activeDrillDivisionYear: String = "",
    val activeDrillSubject: SubjectNode? = null,
    val activeDrillYear: String? = null,
    val activeDrillAuthor: AuthorEntry? = null,
    val isBrowseLoading: Boolean = false,
    val browseError: String? = null
)

@Immutable
data class DetailUiState(
    val isLoading: Boolean = false,
    val item: EprintItem? = null,
    val errorMessage: String? = null,
    val activeDownloadDocId: Int? = null,
    val downloadProgress: DownloadProgress? = null,
    val eprintId: Int? = null
)

@Immutable
data class AccountUiState(
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val isLoadingDashboard: Boolean = false,
    val dashboardError: String? = null,
    val profile: UserProfile? = null,
    val deposits: List<DepositItem> = emptyList(),
    val tempCacheBytes: Long = 0L,
    val offlineVaultBytes: Long = 0L
)

data class OpenPdfRequest(
    val eprintId: Int,
    val docId: Int,
    val itemTitle: String,
    val filename: String,
    val filePath: String,
    val isRestricted: Boolean,
    val initialPage: Int = 0
)

private data class PendingRestrictedPdf(
    val eprintId: Int,
    val itemTitle: String,
    val doc: EprintDocument,
    val pinOffline: Boolean
)

@HiltViewModel
class RamaViewModel @Inject constructor(
    private val repository: RamaRepository,
    private val settingsStore: SettingsStore,
    private val pdfStorage: PdfStorageManager
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val authState: StateFlow<AuthState> = repository.authState
    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val downloadedPdfs: StateFlow<List<DownloadedPdfEntity>> = repository.downloadedPdfsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val readHistory: StateFlow<List<ReadHistoryEntity>> = repository.readHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()
    private var homeJob: Job? = null
    private var homeRequestGeneration = 0L
    private var myProgramJob: Job? = null
    private var myProgramRequestGeneration = 0L
    private var topDownloadedJob: Job? = null
    private var topDownloadedGeneration = 0L
    private var topAuthorsJob: Job? = null
    private var topAuthorsGeneration = 0L

    private val _browseState = MutableStateFlow(BrowseUiState())
    val browseState: StateFlow<BrowseUiState> = _browseState.asStateFlow()
    private var searchJob: Job? = null
    private var searchRequestGeneration = 0L
    private var browseJob: Job? = null
    private var browseRequestGeneration = 0L

    private fun startBrowseRequest(): Long {
        browseJob?.cancel()
        browseRequestGeneration += 1
        return browseRequestGeneration
    }

    private fun cancelBrowseRequest() {
        browseRequestGeneration += 1
        browseJob?.cancel()
        browseJob = null
    }

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()
    private var detailLoadJob: Job? = null
    private var detailRequestGeneration = 0L

    private val _accountState = MutableStateFlow(AccountUiState())
    val accountState: StateFlow<AccountUiState> = _accountState.asStateFlow()
    private var dashboardJob: Job? = null
    private var dashboardRequestGeneration = 0L
    private var loginJob: Job? = null
    private val authMutationMutex = kotlinx.coroutines.sync.Mutex()
    private var documentDownloadJob: Job? = null
    private var pinPdfJob: Job? = null

    private val _showLoginSheet = MutableStateFlow(false)
    val showLoginSheet: StateFlow<Boolean> = _showLoginSheet.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val _openPdfEvents = MutableSharedFlow<OpenPdfRequest>(extraBufferCapacity = 4)
    val openPdfEvents = _openPdfEvents.asSharedFlow()

    fun showToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    private var pendingRestrictedPdf: PendingRestrictedPdf? = null

    init {
        refreshHome()
        refreshStorageMetrics()
        viewModelScope.launch {
            settingsStore.settingsFlow
                .map { it.myDepartmentFilter }
                .distinctUntilChanged()
                .collect { dept ->
                    if (dept.isNotBlank()) {
                        loadMyProgramLatest(dept)
                    } else {
                        cancelMyProgramRequest()
                        _homeState.update {
                            it.copy(
                                myProgramItems = emptyList(),
                                isMyProgramLoading = false,
                                myProgramError = false
                            )
                        }
                    }
                }
        }
        viewModelScope.launch {
            authState.collect { st ->
                if (st is AuthState.Authenticated) {
                    loadAccountDashboard()
                } else {
                    dashboardRequestGeneration++
                    dashboardJob?.cancel()
                    dashboardJob = null
                    _accountState.update {
                        it.copy(
                            isLoadingDashboard = false,
                            profile = null,
                            deposits = emptyList(),
                            dashboardError = null
                        )
                    }
                }
            }
        }
    }

    fun refreshHome(force: Boolean = false) {
        val request = ++homeRequestGeneration
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            _homeState.update { it.copy(isLoading = true, errorMessage = null) }
            val latestRes = repository.fetchLatestItems(forceRefresh = force)
            if (request != homeRequestGeneration) return@launch
            latestRes.onSuccess { list ->
                _homeState.update { it.copy(isLoading = false, latestItems = list, errorMessage = null) }
            }.onFailure { err ->
                _homeState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Gagal memuat koleksi terbaru dari RAMA Unimal."
                    )
                }
            }

            if (force) {
                val dept = settings.value.myDepartmentFilter
                if (dept.isNotBlank()) loadMyProgramLatest(dept)
            }
        }
        refreshHomeStats()
    }

    private fun refreshHomeStats() {
        val downloadsRequest = ++topDownloadedGeneration
        topDownloadedJob?.cancel()
        topDownloadedJob = viewModelScope.launch {
            repository.fetchTopDownloaded().onSuccess { stats ->
                if (downloadsRequest == topDownloadedGeneration && stats.isNotEmpty()) {
                    _homeState.update { it.copy(topDownloaded = stats) }
                }
            }
        }

        val authorsRequest = ++topAuthorsGeneration
        topAuthorsJob?.cancel()
        topAuthorsJob = viewModelScope.launch {
            repository.fetchTopAuthors().onSuccess { authors ->
                if (authorsRequest == topAuthorsGeneration && authors.isNotEmpty()) {
                    _homeState.update { it.copy(topAuthors = authors) }
                }
            }
        }
    }

    fun retryMyProgramLatest() {
        val dept = settings.value.myDepartmentFilter
        if (dept.isNotBlank()) loadMyProgramLatest(dept)
    }

    private fun cancelMyProgramRequest() {
        myProgramRequestGeneration++
        myProgramJob?.cancel()
        myProgramJob = null
    }

    private fun loadMyProgramLatest(departmentFilter: String) {
        val request = ++myProgramRequestGeneration
        myProgramJob?.cancel()
        myProgramJob = viewModelScope.launch {
            _homeState.update { it.copy(isMyProgramLoading = true, myProgramError = false) }
            val result = repository.search(
                SearchQuery(
                    departmentFilterValue = departmentFilter,
                    order = "-date/creators_name/title"
                )
            )
            if (request != myProgramRequestGeneration) return@launch
            result.onSuccess { page ->
                _homeState.update {
                    it.copy(isMyProgramLoading = false, myProgramItems = page.items.take(5), myProgramError = false)
                }
            }.onFailure {
                _homeState.update { it.copy(isMyProgramLoading = false, myProgramError = true) }
            }
        }
    }

    fun openGuidePdf(guideNumber: Int) {
        val doc = if (guideNumber == 1) {
            EprintDocument(
                docId = 9001,
                filename = "01-Panduan-Mendaftar-Akun-di-RAMA-Unimal.pdf",
                filesizeBytes = 0L,
                mimeType = "application/pdf",
                url = "https://rama.unimal.ac.id/id/eprint/1/1/01-Panduan-Mendaftar-Akun-di-RAMA-Unimal.pdf",
                security = DocSecurity.PUBLIC,
                pos = 1
            )
        } else {
            EprintDocument(
                docId = 9002,
                filename = "02-Panduan-Unggah-Mandiri-di-RAMA.pdf",
                filesizeBytes = 0L,
                mimeType = "application/pdf",
                url = "https://rama.unimal.ac.id/id/eprint/1/2/02-Panduan-Unggah-Mandiri-di-RAMA.pdf",
                security = DocSecurity.PUBLIC,
                pos = 2
            )
        }
        openOrDownloadDocument(
            eprintId = 1,
            itemTitle = "Panduan Resmi RAMA Unimal",
            doc = doc,
            pinOffline = true,
            isGuide = true
        )
    }

    // --- Browse & Search ---

    fun selectBrowsePillar(pillar: BrowsePillar) {
        cancelBrowseRequest()
        searchRequestGeneration++
        searchJob?.cancel()
        searchJob = null
        _browseState.update {
            it.copy(
                activePillar = pillar,
                isSearchMode = false,
                searchQuery = SearchQuery(),
                searchResult = null,
                isSearching = false,
                searchError = null,
                isBrowseLoading = false,
                drillTitle = null,
                drillItems = emptyList(),
                drillPage = null,
                activeDrillDivision = null,
                activeDrillDivisionYear = "",
                activeDrillSubject = null,
                activeDrillYear = null,
                activeDrillAuthor = null,
                browseError = null
            )
        }
        when (pillar) {
            BrowsePillar.FACULTIES -> loadFacultyCounts()
            BrowsePillar.YEARS -> if (_browseState.value.years.isEmpty()) loadYears()
            BrowsePillar.SUBJECTS -> if (_browseState.value.subjects.isEmpty()) loadSubjects()
            BrowsePillar.AUTHORS -> if (_browseState.value.authors.isEmpty()) loadCreators("")
        }
    }

    private fun loadFacultyCounts() {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            repository.fetchDivisionLiveCounts().onSuccess { counts ->
                if (request == browseRequestGeneration) {
                    _browseState.update { it.copy(facultyGroups = ProgramCatalog.groupedByFaculty(counts)) }
                }
            }
        }
    }

    fun loadYears() {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update { it.copy(isBrowseLoading = true, browseError = null) }
            val result = repository.fetchYears()
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { list -> _browseState.update { it.copy(isBrowseLoading = false, years = list) } }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun loadSubjects() {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update { it.copy(isBrowseLoading = true, browseError = null) }
            val result = repository.fetchSubjects()
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { list -> _browseState.update { it.copy(isBrowseLoading = false, subjects = list) } }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun loadCreators(indexHref: String, label: String = "A") {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update { it.copy(isBrowseLoading = true, browseError = null, selectedAuthorLetter = label) }
            val result = repository.fetchCreators(indexHref)
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { (letters, list) ->
                    _browseState.update {
                        it.copy(
                            isBrowseLoading = false,
                            authorLetters = if (letters.isNotEmpty()) letters else it.authorLetters,
                            authors = list
                        )
                    }
                }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun openDivision(program: DivisionNode, year: String = "", offset: Int = 0) {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update {
                it.copy(
                    drillTitle = "${program.code} • ${program.name}",
                    isBrowseLoading = true,
                    browseError = null,
                    drillItems = emptyList(),
                    drillPage = null,
                    activeDrillDivision = program,
                    activeDrillDivisionYear = year,
                    activeDrillSubject = null,
                    activeDrillYear = null,
                    activeDrillAuthor = null
                )
            }
            val result = repository.fetchDivisionPage(program, year, offset)
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { page -> _browseState.update { it.copy(isBrowseLoading = false, drillPage = page) } }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun openYear(year: String, offset: Int = 0) {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update {
                it.copy(
                    drillTitle = "Koleksi Tahun $year",
                    isBrowseLoading = true,
                    browseError = null,
                    drillItems = emptyList(),
                    drillPage = null,
                    activeDrillDivision = null,
                    activeDrillDivisionYear = "",
                    activeDrillSubject = null,
                    activeDrillYear = year,
                    activeDrillAuthor = null
                )
            }
            val result = repository.fetchItemsByYear(year, offset)
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { page -> _browseState.update { it.copy(isBrowseLoading = false, drillPage = page) } }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun openSubject(node: SubjectNode, offset: Int = 0) {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update {
                it.copy(
                    drillTitle = node.title,
                    isBrowseLoading = true,
                    browseError = null,
                    drillItems = emptyList(),
                    drillPage = null,
                    activeDrillDivision = null,
                    activeDrillDivisionYear = "",
                    activeDrillSubject = node,
                    activeDrillYear = null,
                    activeDrillAuthor = null
                )
            }
            val result = repository.fetchSubjectPage(node, offset)
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { page -> _browseState.update { it.copy(isBrowseLoading = false, drillPage = page) } }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun openAuthor(entry: AuthorEntry) {
        val request = startBrowseRequest()
        browseJob = viewModelScope.launch {
            _browseState.update {
                it.copy(
                    drillTitle = "Karya: ${entry.name}",
                    isBrowseLoading = true,
                    browseError = null,
                    drillItems = emptyList(),
                    drillPage = null,
                    activeDrillDivision = null,
                    activeDrillDivisionYear = "",
                    activeDrillSubject = null,
                    activeDrillYear = null,
                    activeDrillAuthor = entry
                )
            }
            val result = repository.fetchCreatorItems(entry.href)
            if (request != browseRequestGeneration) return@launch
            result
                .onSuccess { items -> _browseState.update { it.copy(isBrowseLoading = false, drillItems = items) } }
                .onFailure { error -> _browseState.update { it.copy(isBrowseLoading = false, browseError = error.message) } }
        }
    }

    fun paginateActiveDrill(newOffset: Int) {
        val st = _browseState.value
        when {
            st.activeDrillDivision != null -> openDivision(st.activeDrillDivision, st.activeDrillDivisionYear, newOffset)
            st.activeDrillSubject != null -> openSubject(st.activeDrillSubject, newOffset)
            st.activeDrillYear != null -> openYear(st.activeDrillYear, newOffset)
        }
    }

    fun retryActiveDrill() {
        val st = _browseState.value
        when {
            st.activeDrillDivision != null -> openDivision(st.activeDrillDivision, st.activeDrillDivisionYear, 0)
            st.activeDrillSubject != null -> openSubject(st.activeDrillSubject, 0)
            st.activeDrillYear != null -> openYear(st.activeDrillYear, 0)
            st.activeDrillAuthor != null -> openAuthor(st.activeDrillAuthor)
        }
    }

    fun closeDrillDown() {
        cancelBrowseRequest()
        _browseState.update {
            it.copy(
                isBrowseLoading = false,
                drillTitle = null,
                drillItems = emptyList(),
                drillPage = null,
                activeDrillDivision = null,
                activeDrillDivisionYear = "",
                activeDrillSubject = null,
                activeDrillYear = null,
                activeDrillAuthor = null,
                browseError = null
            )
        }
    }

    fun runSearch(query: SearchQuery) {
        cancelBrowseRequest()
        val request = ++searchRequestGeneration
        searchJob?.cancel()
        _browseState.update {
            it.copy(
                isSearchMode = true,
                searchQuery = query,
                isSearching = true,
                isBrowseLoading = false,
                searchError = null,
                drillTitle = null,
                drillItems = emptyList(),
                drillPage = null
            )
        }
        searchJob = viewModelScope.launch {
            val hist = query.keyword.ifBlank { query.title }.ifBlank { query.author }
            if (hist.isNotBlank() && query.offset == 0) {
                repository.recordSearchHistory(hist)
            }
            val result = repository.search(query)
            if (request != searchRequestGeneration) return@launch
            result
                .onSuccess { page ->
                    _browseState.update { it.copy(isSearching = false, searchResult = page) }
                }
                .onFailure { error ->
                    _browseState.update {
                        it.copy(
                            isSearching = false,
                            searchError = error.message ?: "Pencarian gagal."
                        )
                    }
                }
        }
    }

    fun exitSearchMode() {
        searchRequestGeneration++
        searchJob?.cancel()
        searchJob = null
        _browseState.update {
            it.copy(
                isSearchMode = false,
                isSearching = false,
                isBrowseLoading = false,
                searchError = null,
                searchResult = null,
                searchQuery = SearchQuery()
            )
        }
    }

    fun deleteSearchHistory(q: String) {
        viewModelScope.launch { repository.deleteSearchQuery(q) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            _toastEvents.tryEmit("Riwayat pencarian dibersihkan.")
        }
    }

    // --- Detail, Bookmarks, & Documents ---

    fun loadItemDetail(eprintId: Int) {
        val request = ++detailRequestGeneration
        detailLoadJob?.cancel()
        _detailState.value = DetailUiState(isLoading = true, eprintId = eprintId)
        detailLoadJob = viewModelScope.launch {
            repository.fetchItemDetail(eprintId)
                .onSuccess { item ->
                    if (request != detailRequestGeneration) return@onSuccess
                    _detailState.value = DetailUiState(isLoading = false, item = item, eprintId = eprintId)
                    repository.recordReadHistory(item)
                }
                .onFailure { error ->
                    if (request != detailRequestGeneration) return@onFailure
                    _detailState.value = DetailUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Gagal memuat detail karya ilmiah.",
                        eprintId = eprintId
                    )
                }
        }
    }

    fun observeIsBookmarked(eprintId: Int) = repository.observeIsBookmarked(eprintId)
    fun observeDownloadedForItem(eprintId: Int) = repository.observeDownloadedForItem(eprintId)

    fun toggleBookmark(item: EprintItem) {
        viewModelScope.launch {
            val saved = repository.toggleBookmark(item)
            _toastEvents.tryEmit(
                if (saved) "Disimpan ke Daftar Bookmark" else "Dihapus dari Bookmark"
            )
        }
    }

    fun removeBookmark(eprintId: Int) {
        viewModelScope.launch {
            repository.removeBookmark(eprintId)
            _toastEvents.tryEmit("Dihapus dari Bookmark")
        }
    }

    fun clearReadHistory() {
        viewModelScope.launch {
            repository.clearReadHistory()
            _toastEvents.tryEmit("Riwayat baca dibersihkan.")
        }
    }

    fun openOrDownloadDocument(
        eprintId: Int,
        itemTitle: String,
        doc: EprintDocument,
        pinOffline: Boolean,
        isGuide: Boolean = false
    ) {
        if (documentDownloadJob?.isActive == true) {
            _toastEvents.tryEmit("Tunggu proses PDF yang sedang berjalan selesai.")
            return
        }

        if (doc.isRestricted && authState.value is AuthState.Guest) {
            pendingRestrictedPdf = PendingRestrictedPdf(eprintId, itemTitle, doc, pinOffline)
            _showLoginSheet.value = true
            _toastEvents.tryEmit("Berkas ini khusus anggota RAMA Unimal. Silakan login terlebih dahulu.")
            return
        }

        documentDownloadJob = viewModelScope.launch {
            try {
                _detailState.update {
                    it.copy(activeDownloadDocId = doc.docId, downloadProgress = DownloadProgress(0L, doc.filesizeBytes))
                }
                val result = repository.preparePdfFile(
                    eprintId = eprintId,
                    itemTitle = itemTitle,
                    doc = doc,
                    pinOffline = pinOffline,
                    isGuide = isGuide,
                    onProgress = { prog ->
                        _detailState.update { it.copy(downloadProgress = prog) }
                    }
                )

                result.onSuccess { file ->
                    refreshStorageMetrics()
                    if (pinOffline) {
                        _toastEvents.tryEmit("${doc.filename} tersimpan untuk baca offline.")
                    }
                    val savedLast = (repository.getSavedLastPage(eprintId) - 1).coerceAtLeast(0)
                    _openPdfEvents.tryEmit(
                        OpenPdfRequest(
                            eprintId = eprintId,
                            docId = doc.docId,
                            itemTitle = itemTitle,
                            filename = doc.filename,
                            filePath = file.absolutePath,
                            isRestricted = doc.isRestricted,
                            initialPage = savedLast
                        )
                    )
                }.onFailure { err ->
                    if (err is AuthRequiredException) {
                        pendingRestrictedPdf = PendingRestrictedPdf(eprintId, itemTitle, doc, pinOffline)
                        _showLoginSheet.value = true
                    }
                    _toastEvents.tryEmit(err.message ?: "Gagal membuka berkas PDF.")
                }
            } finally {
                _detailState.update { it.copy(activeDownloadDocId = null, downloadProgress = null) }
                documentDownloadJob = null
            }
        }
    }

    fun openOfflineEntity(entity: DownloadedPdfEntity) {
        val file = File(entity.localPath)
        if (!file.exists()) {
            _toastEvents.tryEmit("Berkas offline tidak ditemukan di penyimpanan.")
            return
        }
        viewModelScope.launch {
            val savedLast = (repository.getSavedLastPage(entity.eprintId) - 1).coerceAtLeast(0)
            _openPdfEvents.tryEmit(
                OpenPdfRequest(
                    eprintId = entity.eprintId,
                    docId = entity.docId,
                    itemTitle = entity.itemTitle,
                    filename = entity.filename,
                    filePath = entity.localPath,
                    isRestricted = entity.isRestricted,
                    initialPage = savedLast
                )
            )
        }
    }

    fun deleteOfflinePdf(entity: DownloadedPdfEntity) {
        viewModelScope.launch {
            val result = repository.deleteOfflinePdf(entity)
            refreshStorageMetrics()
            result.onSuccess {
                _toastEvents.tryEmit("${entity.filename} dihapus dari brankas offline.")
            }.onFailure { error ->
                _toastEvents.tryEmit(error.message ?: "Gagal menghapus PDF offline.")
            }
        }
    }

    fun pinPdfFromReader(
        eprintId: Int,
        docId: Int,
        itemTitle: String,
        filename: String,
        currentPath: String,
        isRestricted: Boolean
    ) {
        if (pinPdfJob?.isActive == true) {
            _toastEvents.tryEmit("Penyimpanan PDF sedang berlangsung.")
            return
        }

        pinPdfJob = viewModelScope.launch {
            try {
                repository.pinLocalPdfOffline(
                    eprintId = eprintId,
                    docId = docId,
                    itemTitle = itemTitle,
                    filename = filename,
                    currentPath = currentPath,
                    isRestricted = isRestricted
                )
                    .onSuccess {
                        refreshStorageMetrics()
                        _toastEvents.tryEmit("$filename tersimpan di Brankas Offline.")
                    }
                    .onFailure { err ->
                        _toastEvents.tryEmit(err.message ?: "Gagal menyimpan PDF offline.")
                    }
            } finally {
                pinPdfJob = null
            }
        }
    }

    fun updateReadingPage(eprintId: Int, itemTitle: String, page: Int, totalPages: Int) {
        viewModelScope.launch {
            repository.updateReadingProgress(
                eprintId = eprintId,
                fallbackTitle = itemTitle,
                lastPage = page,
                totalPages = totalPages
            )
        }
    }

    // --- Auth, Dashboard, Settings, Cache ---

    fun openLoginSheet() {
        _accountState.update { it.copy(loginError = null) }
        _showLoginSheet.value = true
    }

    fun dismissLoginSheet() {
        _showLoginSheet.value = false
        pendingRestrictedPdf = null
    }

    fun login(username: String, password: String) {
        if (loginJob?.isActive == true || _accountState.value.isLoggingIn) return
        loginJob = viewModelScope.launch {
            _accountState.update { it.copy(isLoggingIn = true, loginError = null) }
            val result = authMutationMutex.withLock { repository.login(username, password) }
            result.onSuccess { profile ->
                _accountState.update { it.copy(isLoggingIn = false, profile = profile, loginError = null) }
                _showLoginSheet.value = false
                _toastEvents.tryEmit("Selamat datang, ${profile.fullName.ifBlank { profile.username }}")
                val pending = pendingRestrictedPdf
                if (pending != null) {
                    pendingRestrictedPdf = null
                    openOrDownloadDocument(
                        eprintId = pending.eprintId,
                        itemTitle = pending.itemTitle,
                        doc = pending.doc,
                        pinOffline = pending.pinOffline
                    )
                }
            }.onFailure { err ->
                val msg = if (err is AuthRequiredException) {
                    "Username atau kata sandi RAMA Unimal salah."
                } else {
                    err.message ?: "Gagal masuk ke RAMA Unimal."
                }
                _accountState.update { it.copy(isLoggingIn = false, loginError = msg) }
            }
        }
    }

    fun logout() {
        loginJob?.cancel()
        viewModelScope.launch {
            authMutationMutex.withLock { repository.logout() }
            pendingRestrictedPdf = null
            _showLoginSheet.value = false
            _accountState.update { it.copy(isLoggingIn = false) }
            _toastEvents.tryEmit("Berhasil keluar. Aplikasi kini berjalan dalam Mode Tamu.")
        }
    }

    fun loadAccountDashboard() {
        if (authState.value is AuthState.Guest) return
        val request = ++dashboardRequestGeneration
        dashboardJob?.cancel()
        dashboardJob = viewModelScope.launch {
            _accountState.update { it.copy(isLoadingDashboard = true, dashboardError = null) }
            val result = repository.fetchUserDashboard()
            if (request != dashboardRequestGeneration || authState.value is AuthState.Guest) return@launch
            result.onSuccess { (profile, deposits) ->
                _accountState.update {
                    it.copy(
                        isLoadingDashboard = false,
                        profile = profile ?: it.profile,
                        deposits = deposits
                    )
                }
            }.onFailure { err ->
                _accountState.update {
                    it.copy(
                        isLoadingDashboard = false,
                        dashboardError = err.message ?: "Gagal memuat status unggah mandiri."
                    )
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDynamicColor(enabled) }
    }

    fun setReduceMotion(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setReduceMotion(enabled) }
    }

    fun setMyProgram(program: DivisionNode?) {
        viewModelScope.launch {
            if (program == null) {
                settingsStore.setMyDepartment("", "")
            } else {
                settingsStore.setMyDepartment(program.departmentFilterValue, program.name)
            }
        }
    }

    fun setMaxPdfCacheMb(limitMb: Int) {
        viewModelScope.launch {
            settingsStore.setMaxPdfCacheMb(limitMb)
            pdfStorage.enforceCacheLimit(limitMb)
            refreshStorageMetrics()
        }
    }

    fun clearTempCache() {
        viewModelScope.launch {
            val freed = pdfStorage.clearTempCache()
            refreshStorageMetrics()
            _toastEvents.tryEmit("Cache sementara dibersihkan (${com.example.domain.model.formatBytes(freed)}). Bookmark & PDF offline tetap aman.")
        }
    }

    fun refreshStorageMetrics() {
        viewModelScope.launch {
            val tempBytes = pdfStorage.getTempCacheSizeBytes()
            val offlineBytes = pdfStorage.getOfflineVaultSizeBytes()
            _accountState.update {
                it.copy(tempCacheBytes = tempBytes, offlineVaultBytes = offlineBytes)
            }
        }
    }
}
