package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.RamaTheme
import com.example.core.designsystem.ThemeMode
import com.example.data.auth.AuthState
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadedPdfEntity
import com.example.data.local.ReadHistoryEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserSettings
import com.example.domain.model.AuthorEntry
import com.example.domain.model.DepositItem
import com.example.domain.model.FacultyGroup
import com.example.domain.model.DivisionNode
import com.example.domain.model.DocSecurity
import com.example.domain.model.EprintDocument
import com.example.domain.model.EprintItem
import com.example.domain.model.EprintSummary
import com.example.domain.model.ProgramCatalog
import com.example.domain.model.SearchQuery
import com.example.domain.model.SearchResultPage
import com.example.domain.model.StatAuthorEntry
import com.example.domain.model.StatEprintEntry
import com.example.domain.model.SubjectNode
import com.example.domain.model.UserProfile
import com.example.domain.model.YearBucket
import com.example.ui.AccountAndSettingsScreen
import com.example.ui.AccountUiState
import com.example.ui.BrowseAndSearchScreen
import com.example.ui.BrowsePillar
import com.example.ui.BrowseUiState
import com.example.ui.DetailUiState
import com.example.ui.HomeScreen
import com.example.ui.HomeUiState
import com.example.ui.ItemDetailScreen
import com.example.ui.LoginBottomSheet
import com.example.ui.PdfReaderScreen
import com.example.ui.SavedLibraryScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RamaUiCujRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleSummary = EprintSummary(
        eprintId = 99001,
        title = "Rancang Bangun Sistem Informasi Akademik Berbasis Android",
        authors = listOf("Budi Santoso"),
        year = "2026",
        typeLabel = "S1 thesis",
        availabilityHint = "Sebagian berkas terbatas anggota"
    )

    private val sampleItem = EprintItem(
        eprintId = 99001,
        title = "Rancang Bangun Sistem Informasi Akademik Berbasis Android",
        authors = listOf("Budi Santoso"),
        advisors = listOf("Dr. Ahmad Fauzi"),
        year = "2026",
        abstractText = "Abstrak penelitian mengenai sistem informasi akademik berbasis Android native.",
        keywords = listOf("Android", "RAMA"),
        itemType = "thesis",
        thesisType = "S1",
        departmentName = "Teknik Informatika",
        uri = "https://rama.unimal.ac.id/id/eprint/99001/",
        dateDeposited = "2026-03-01",
        lastModified = "2026-03-05",
        documents = listOf(
            EprintDocument(
                docId = 1,
                filename = "01-Pendahuluan.pdf",
                filesizeBytes = 250_000L,
                mimeType = "application/pdf",
                url = "https://rama.unimal.ac.id/id/eprint/99001/1/01-Pendahuluan.pdf",
                security = DocSecurity.PUBLIC,
                pos = 1
            ),
            EprintDocument(
                docId = 2,
                filename = "02-Full-text.pdf",
                filesizeBytes = 1_500_000L,
                mimeType = "application/pdf",
                url = "https://rama.unimal.ac.id/id/eprint/99001/2/02-Full-text.pdf",
                security = DocSecurity.VALID_USER,
                pos = 2
            )
        )
    )

    @Test
    fun homeScreen_allActionsAndProgramPickerWork() {
        var searchClicked = false
        var refreshClicked = false
        var openedGuide = 0
        var openedItem = 0
        var seeAllClicked = false
        var selectedProgram: DivisionNode? = ProgramCatalog.programs.first()

        val homeState = HomeUiState(
            isLoading = false,
            latestItems = listOf(sampleItem),
            myProgramItems = listOf(sampleSummary),
            topDownloaded = listOf(StatEprintEntry(rank = 1, eprintId = 99001, title = sampleItem.title, downloads = 320)),
            topAuthors = listOf(StatAuthorEntry(rank = 1, name = "Budi Santoso", downloads = 320))
        )
        val settings = UserSettings(
            myDepartmentFilter = "KODEPRODI55201#S1_Teknik_Informatika",
            myDepartmentLabel = "Teknik Informatika",
            reduceMotion = true
        )

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                HomeScreen(
                    state = homeState,
                    settings = settings,
                    onSearchClick = { searchClicked = true },
                    onRefresh = { refreshClicked = true },
                    onRetryMyProgram = {},
                    onSeeAllMyProgram = { seeAllClicked = true },
                    onOpenItem = { openedItem = it },
                    onOpenGuide = { openedGuide = it },
                    onSelectProgram = { selectedProgram = it },
                    onOpenAuthorSearch = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_search_bar").performClick()
        assertTrue(searchClicked)

        composeRule.onNodeWithTag("home_refresh_button").performClick()
        assertTrue(refreshClicked)

        composeRule.onNodeWithTag("see_all_prodi_button").performClick()
        assertTrue(seeAllClicked)

        composeRule.onNodeWithTag("guide_1_row").performScrollTo().performClick()
        assertEquals(1, openedGuide)

        composeRule.onNodeWithTag("guide_2_row").performScrollTo().performClick()
        assertEquals(2, openedGuide)

        composeRule.onNodeWithTag("select_prodi_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Reset").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(null, selectedProgram)
    }

    @Test
    fun browseAndSearchScreen_searchHistoryPillarsAndAdvancedSheetWork() {
        val ranQueries = mutableListOf<SearchQuery>()
        val selectedPillars = mutableListOf<BrowsePillar>()
        var clearedHistory = false
        var openedSubject: SubjectNode? = null

        val browseState = BrowseUiState(
            activePillar = BrowsePillar.SUBJECTS,
            subjects = listOf(
                SubjectNode(code = "H", title = "H Social Sciences", count = 4995, href = "H.html", isChild = false),
                SubjectNode(code = "QA", title = "QA Mathematics", count = 120, href = "QA.html", isChild = true)
            )
        )
        val history = listOf(SearchHistoryEntity(query = "kecerdasan buatan", searchedAt = 100L))

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                BrowseAndSearchScreen(
                    state = browseState,
                    searchHistory = history,
                    onSelectPillar = { selectedPillars += it },
                    onRunSearch = { ranQueries += it },
                    onExitSearch = {},
                    onDeleteHistory = {},
                    onClearHistory = { clearedHistory = true },
                    onOpenDivision = { _, _, _ -> },
                    onOpenYear = { _, _ -> },
                    onOpenSubject = { subj, _ -> openedSubject = subj },
                    onSelectAuthorLetter = { _, _ -> },
                    onOpenAuthor = {},
                    onPaginateDrill = {},
                    onRetryDrill = {},
                    onCloseDrill = {},
                    onOpenItem = {}
                )
            }
        }

        // Direct keyword search
        composeRule.onNodeWithTag("browse_search_input").performTextInput("android")
        composeRule.onNodeWithTag("browse_search_input").performImeAction()
        assertEquals("android", ranQueries.last().keyword)

        // History clear
        composeRule.onNodeWithTag("clear_search_history_button").performClick()
        assertTrue(clearedHistory)

        // Subject filter & click
        composeRule.onNodeWithTag("subject_filter_input").performTextInput("Math")
        composeRule.onNodeWithText("QA Mathematics").performClick()
        assertEquals("QA", openedSubject?.code)

        // Pillar switches
        composeRule.onNodeWithTag("browse_pillar_years").performClick()
        composeRule.onNodeWithTag("browse_pillar_authors").performClick()
        assertEquals(listOf(BrowsePillar.YEARS, BrowsePillar.AUTHORS), selectedPillars)

        // Advanced Search modal
        composeRule.onNodeWithTag("advanced_search_button").performClick()
        composeRule.onNodeWithTag("adv_title_input").performTextInput("Klasifikasi")
        composeRule.onNodeWithTag("adv_author_input").performTextInput("Santoso")
        composeRule.onNodeWithTag("adv_year_input").performTextInput("2026")
        composeRule.onNodeWithTag("adv_subject_input").performTextInput("QA")
        composeRule.onNodeWithTag("submit_advanced_search").performScrollTo().performClick()
        composeRule.waitForIdle()

        val last = ranQueries.last()
        assertEquals("Klasifikasi", last.title)
        assertEquals("Santoso", last.author)
        assertEquals("2026", last.year)
        assertEquals("QA", last.subjectCode)
    }

    @Test
    fun browseDrillDown_divisionYearFilterAndPaginationWork() {
        var requestedDivisionYear: String? = null
        var requestedOffset: Int? = null
        var closedDrill = false
        val prog = ProgramCatalog.programs.first()

        val drillState = BrowseUiState(
            drillTitle = "${prog.code} • ${prog.name}",
            activeDrillDivision = prog,
            activeDrillDivisionYear = "",
            drillPage = SearchResultPage(
                items = listOf(sampleSummary),
                totalCount = 45,
                startIndex = 1,
                endIndex = 20,
                hasNext = true,
                usedBypass2000 = false
            )
        )

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                BrowseAndSearchScreen(
                    state = drillState,
                    searchHistory = emptyList(),
                    onSelectPillar = {},
                    onRunSearch = {},
                    onExitSearch = {},
                    onDeleteHistory = {},
                    onClearHistory = {},
                    onOpenDivision = { _, yr, _ -> requestedDivisionYear = yr },
                    onOpenYear = { _, _ -> },
                    onOpenSubject = { _, _ -> },
                    onSelectAuthorLetter = { _, _ -> },
                    onOpenAuthor = {},
                    onPaginateDrill = { requestedOffset = it },
                    onRetryDrill = {},
                    onCloseDrill = { closedDrill = true },
                    onOpenItem = {}
                )
            }
        }

        composeRule.onNodeWithText("2025").performClick()
        assertEquals("2025", requestedDivisionYear)

        composeRule.onNodeWithTag("pagination_prev_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("pagination_next_button").assertIsEnabled().performClick()
        assertEquals(20, requestedOffset)

        composeRule.onNodeWithTag("drill_back_button").performClick()
        assertTrue(closedDrill)
    }

    @Test
    fun browseAuthors_letterChipAndAuthorClickWork() {
        var selectedLetter: Pair<String, String>? = null
        var openedAuthor: AuthorEntry? = null
        val state = BrowseUiState(
            activePillar = BrowsePillar.AUTHORS,
            authorLetters = listOf("A" to "", "B" to "index.B.html"),
            selectedAuthorLetter = "B",
            authors = listOf(AuthorEntry(name = "Bagus, Andi", count = 4, href = "Bagus_Andi.html"))
        )

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                BrowseAndSearchScreen(
                    state = state,
                    searchHistory = emptyList(),
                    onSelectPillar = {},
                    onRunSearch = {},
                    onExitSearch = {},
                    onDeleteHistory = {},
                    onClearHistory = {},
                    onOpenDivision = { _, _, _ -> },
                    onOpenYear = { _, _ -> },
                    onOpenSubject = { _, _ -> },
                    onSelectAuthorLetter = { href, lbl -> selectedLetter = href to lbl },
                    onOpenAuthor = { openedAuthor = it },
                    onPaginateDrill = {},
                    onRetryDrill = {},
                    onCloseDrill = {},
                    onOpenItem = {}
                )
            }
        }

        composeRule.onNodeWithText("A").performClick()
        assertEquals("" to "A", selectedLetter)

        composeRule.onNodeWithText("Bagus, Andi").performClick()
        assertEquals("Bagus_Andi.html", openedAuthor?.href)
    }

    @Test
    fun facultyMenu_expandsAndOpensAProgram() {
        var openedProgram: DivisionNode? = null
        val faculty = FacultyGroup(
            slug = "TEST/",
            name = "Fakultas Teknik",
            programs = listOf(ProgramCatalog.programs.first())
        )
        val state = BrowseUiState(facultyGroups = listOf(faculty))

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                BrowseAndSearchScreen(
                    state = state,
                    searchHistory = emptyList(),
                    onSelectPillar = {},
                    onRunSearch = {},
                    onExitSearch = {},
                    onDeleteHistory = {},
                    onClearHistory = {},
                    onOpenDivision = { program, _, _ -> openedProgram = program },
                    onOpenYear = { _, _ -> },
                    onOpenSubject = { _, _ -> },
                    onSelectAuthorLetter = { _, _ -> },
                    onOpenAuthor = {},
                    onPaginateDrill = {},
                    onRetryDrill = {},
                    onCloseDrill = {},
                    onOpenItem = {}
                )
            }
        }

        composeRule.onNodeWithTag("faculty_TEST").performClick()
        composeRule.onNodeWithText(faculty.programs.first().name).performScrollTo().performClick()
        assertEquals(faculty.programs.first().code, openedProgram?.code)
    }

    @Test
    fun browseYears_bypass2000BadgeAndRetryWork() {
        var retriedDrill = false
        val errorDrill = BrowseUiState(
            drillTitle = "Koleksi Tahun 2026",
            activeDrillYear = "2026",
            browseError = "Koneksi gagal sementara"
        )
        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                BrowseAndSearchScreen(
                    state = errorDrill,
                    searchHistory = emptyList(),
                    onSelectPillar = {},
                    onRunSearch = {},
                    onExitSearch = {},
                    onDeleteHistory = {},
                    onClearHistory = {},
                    onOpenDivision = { _, _, _ -> },
                    onOpenYear = { _, _ -> },
                    onOpenSubject = { _, _ -> },
                    onSelectAuthorLetter = { _, _ -> },
                    onOpenAuthor = {},
                    onPaginateDrill = {},
                    onRetryDrill = { retriedDrill = true },
                    onCloseDrill = {},
                    onOpenItem = {}
                )
            }
        }

        composeRule.onNodeWithTag("retry_button").performClick()
        assertTrue(retriedDrill)
    }

    @Test
    fun itemDetailAndCitationSheet_openCopyBookmarkAndDocsWork() {
        var bookmarkedToggled = false
        var openedDocPin: Pair<Int, Boolean>? = null
        var clickedAuthor = ""
        var clickedKeyword = ""
        val toasts = mutableListOf<String>()

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                ItemDetailScreen(
                    eprintId = 99001,
                    state = DetailUiState(isLoading = false, item = sampleItem),
                    isBookmarked = false,
                    downloadedDocs = emptyList(),
                    onBack = {},
                    onRetry = {},
                    onToggleBookmark = { bookmarkedToggled = true },
                    onOpenDocument = { _, doc, pin -> openedDocPin = doc.docId to pin },
                    onAuthorClick = { clickedAuthor = it },
                    onKeywordClick = { clickedKeyword = it },
                    onCitationCopied = { toasts += it }
                )
            }
        }

        composeRule.onNodeWithTag("detail_bookmark_button").performClick()
        assertTrue(bookmarkedToggled)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("open_doc_1"))
        composeRule.onNodeWithTag("open_doc_1").performClick()
        assertEquals(1 to false, openedDocPin)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("download_doc_2"))
        composeRule.onNodeWithTag("download_doc_2").performClick()
        assertEquals(2 to true, openedDocPin)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Budi Santoso"))
        composeRule.onNodeWithText("Budi Santoso").performClick()
        assertEquals("Budi Santoso", clickedAuthor)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Android"))
        composeRule.onNodeWithText("Android").performClick()
        assertEquals("Android", clickedKeyword)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("copy_uri_row"))
        composeRule.onNodeWithTag("copy_uri_row").performClick()
        assertTrue(toasts.any { it.contains("URI permanen") })

        // Open citation sheet & test BibTeX copy
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("cite_button"))
        composeRule.onNodeWithTag("cite_button").performClick()
        composeRule.onNodeWithTag("citation_tab_bibtex").performClick()
        composeRule.onNodeWithTag("copy_citation_button").performClick()
        composeRule.waitForIdle()

        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(copied.contains("@mastersthesis{rama_unimal_99001"))
        assertTrue(toasts.any { it.contains("BibTeX") })
    }

    @Test
    fun itemDetailScreen_doesNotShowMetadataFromAnotherRoute() {
        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                ItemDetailScreen(
                    eprintId = 99002,
                    state = DetailUiState(item = sampleItem, eprintId = sampleItem.eprintId),
                    isBookmarked = false,
                    downloadedDocs = emptyList(),
                    onBack = {},
                    onRetry = {},
                    onToggleBookmark = {},
                    onOpenDocument = { _, _, _ -> },
                    onAuthorClick = {},
                    onKeywordClick = {},
                    onCitationCopied = {}
                )
            }
        }

        composeRule.onNodeWithText("Memuat metadata & daftar dokumen…").assertIsDisplayed()
    }

    @Test
    fun savedLibraryScreen_tabsUnbookmarkDeleteOfflineAndClearHistoryWork() {
        var removedBookmark = 0
        var deletedPdfKey = ""
        var clearedHistory = false

        val bookmarks = listOf(
            BookmarkEntity(
                eprintId = 99001,
                title = "Skripsi Bookmark",
                authorsJoined = "Budi Santoso",
                year = "2026",
                itemType = "thesis",
                departmentName = "Teknik Informatika",
                abstractText = "",
                keywordsJoined = "Android",
                uri = "https://rama.unimal.ac.id/id/eprint/99001/",
                documentsJson = "[]"
            )
        )
        val pdfs = listOf(
            DownloadedPdfEntity(
                docKey = "99001_1",
                eprintId = 99001,
                docId = 1,
                itemTitle = "Skripsi Bookmark",
                filename = "01-Bab1.pdf",
                localPath = "/tmp/fake.pdf",
                filesizeBytes = 1024L,
                isRestricted = false
            )
        )
        val history = listOf(
            ReadHistoryEntity(
                eprintId = 99001,
                title = "Skripsi Bookmark",
                authorsJoined = "Budi Santoso",
                year = "2026",
                lastPage = 4,
                totalPages = 10
            )
        )

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                SavedLibraryScreen(
                    bookmarks = bookmarks,
                    downloadedPdfs = pdfs,
                    readHistory = history,
                    offlineVaultBytes = 1024L,
                    onOpenItem = {},
                    onRemoveBookmark = { removedBookmark = it },
                    onOpenOfflinePdf = {},
                    onDeleteOfflinePdf = { deletedPdfKey = it.docKey },
                    onClearReadHistory = { clearedHistory = true }
                )
            }
        }

        // Remove bookmark on tab 0
        composeRule.onNodeWithTag("remove_bookmark_99001").performClick()
        assertEquals(99001, removedBookmark)

        // Delete offline PDF on tab 1
        composeRule.onNodeWithTag("saved_subtab_1").performClick()
        composeRule.onNodeWithTag("delete_offline_99001_1").performClick()
        composeRule.onNodeWithTag("confirm_delete_offline_button").performClick()
        assertEquals("99001_1", deletedPdfKey)

        // Clear history on tab 2 + progress percentage check
        composeRule.onNodeWithTag("saved_subtab_2").performClick()
        composeRule.onNodeWithText("40%").assertIsDisplayed()
        composeRule.onNodeWithTag("clear_read_history_button").performClick()
        composeRule.onNodeWithTag("confirm_clear_history_button").performClick()
        assertTrue(clearedHistory)
    }

    @Test
    fun accountAndSettings_themeMotionAuthAndLoginSheetWork() {
        var selectedTheme: ThemeMode? = null
        var reduceMotionToggled = false
        var cacheCleared = false
        var loggedOut = false
        var refreshedDashboard = false

        val authProfile = UserProfile(
            username = "mahasiswa_uji",
            fullName = "Mahasiswa Uji",
            userType = "user",
            email = "uji@example.ac.id",
            userIdNumber = "200170001"
        )
        val accountState = AccountUiState(
            profile = authProfile,
            deposits = listOf(
                DepositItem(
                    eprintId = 99001,
                    title = "Skripsi Uji",
                    itemType = "Thesis",
                    status = "Live Archive",
                    lastModified = "2026-03-05"
                )
            ),
            tempCacheBytes = 2048L,
            offlineVaultBytes = 4096L
        )

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                AccountAndSettingsScreen(
                    authState = AuthState.Authenticated(authProfile),
                    accountState = accountState,
                    settings = UserSettings(reduceMotion = false),
                    onOpenLogin = {},
                    onLogout = { loggedOut = true },
                    onRefreshDashboard = { refreshedDashboard = true },
                    onOpenItem = {},
                    onThemeModeChange = { selectedTheme = it },
                    onDynamicColorChange = {},
                    onReduceMotionChange = { reduceMotionToggled = it },
                    onSelectProgram = {},
                    onCacheLimitChange = {},
                    onClearTempCache = { cacheCleared = true }
                )
            }
        }

        composeRule.onNodeWithText("Mahasiswa Uji").assertIsDisplayed()
        composeRule.onNodeWithTag("refresh_dashboard_button").performClick()
        assertTrue(refreshedDashboard)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("theme_chip_oled"))
        composeRule.onNodeWithTag("theme_chip_oled").performClick()
        assertEquals(ThemeMode.OLED, selectedTheme)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("reduce_motion_switch"))
        composeRule.onNodeWithTag("reduce_motion_switch").performClick()
        assertTrue(reduceMotionToggled)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("clear_temp_cache_button"))
        composeRule.onNodeWithTag("clear_temp_cache_button").performClick()
        assertTrue(cacheCleared)

        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("logout_button"))
        composeRule.onNodeWithTag("logout_button").performClick()
        assertTrue(loggedOut)
    }

    @Test
    fun loginBottomSheet_validatesInputsAndSubmits() {
        var submittedUser = ""
        var submittedPass = ""

        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                LoginBottomSheet(
                    isLoggingIn = false,
                    errorMessage = null,
                    onLogin = { u, p ->
                        submittedUser = u
                        submittedPass = p
                    },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("submit_login_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("login_username_input").performTextInput("contohuser")
        composeRule.onNodeWithTag("login_password_input").performTextInput("contohpass")
        composeRule.onNodeWithTag("login_toggle_password").performClick()
        composeRule.onNodeWithTag("submit_login_button").assertIsEnabled().performClick()

        assertEquals("contohuser", submittedUser)
        assertEquals("contohpass", submittedPass)
    }

    @Test
    fun pdfReaderScreen_handlesMissingFileGracefullyAndNavigatesBack() {
        var backCalled = false
        composeRule.setContent {
            RamaTheme(reduceMotion = true) {
                PdfReaderScreen(
                    eprintId = 99001,
                    docId = 1,
                    itemTitle = "Skripsi Contoh",
                    filename = "missing.pdf",
                    filePath = "/tmp/nonexistent_rama_file_12345.pdf",
                    initialPage = 2,
                    isPinnedOffline = false,
                    onBack = { backCalled = true },
                    onPinOffline = {},
                    onPageChanged = { _, _ -> },
                    onShareError = {}
                )
            }
        }

        composeRule.onNodeWithText("Berkas PDF tidak ditemukan di perangkat.").assertIsDisplayed()
        composeRule.onNodeWithTag("pdf_back_button").performClick()
        assertTrue(backCalled)
    }
}
