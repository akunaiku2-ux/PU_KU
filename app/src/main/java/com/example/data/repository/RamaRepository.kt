package com.example.data.repository

import com.example.data.auth.AuthState
import com.example.data.auth.CredentialStore
import com.example.data.local.BookmarkDao
import com.example.data.local.BookmarkEntity
import com.example.data.local.CachedPayloadDao
import com.example.data.local.CachedPayloadEntity
import com.example.data.local.DownloadedPdfDao
import com.example.data.local.DownloadedPdfEntity
import com.example.data.local.PdfStorageManager
import com.example.data.local.ReadHistoryDao
import com.example.data.local.ReadHistoryEntity
import com.example.data.local.SearchHistoryDao
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SettingsStore
import com.example.data.remote.DownloadProgress
import com.example.data.remote.RamaApiClient
import com.example.data.remote.RamaParsers
import com.example.domain.model.AuthorEntry
import com.example.domain.model.DepositItem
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class SavedDocDto(
    val docId: Int,
    val filename: String,
    val filesizeBytes: Long,
    val mimeType: String,
    val url: String,
    val isRestricted: Boolean,
    val pos: Int
)

/** Preserve coroutine cancellation instead of turning it into an ordinary Result.failure. */
private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (error: Throwable) {
    Result.failure(error)
}

@Singleton
class RamaRepository @Inject constructor(
    private val api: RamaApiClient,
    private val credentialStore: CredentialStore,
    private val bookmarkDao: BookmarkDao,
    private val downloadedPdfDao: DownloadedPdfDao,
    private val readHistoryDao: ReadHistoryDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val cachedPayloadDao: CachedPayloadDao,
    private val settingsStore: SettingsStore,
    private val pdfStorage: PdfStorageManager
) {
    private val json = Json { ignoreUnknownKeys = true }

    val authState = credentialStore.authState
    val bookmarksFlow: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val downloadedPdfsFlow: Flow<List<DownloadedPdfEntity>> = downloadedPdfDao.observeAll()
    val readHistoryFlow: Flow<List<ReadHistoryEntity>> = readHistoryDao.observeRecent()
    val searchHistoryFlow: Flow<List<SearchHistoryEntity>> = searchHistoryDao.observeRecent()

    fun observeIsBookmarked(eprintId: Int): Flow<Boolean> = bookmarkDao.observeIsBookmarked(eprintId)
    fun observeDownloadedForItem(eprintId: Int): Flow<List<DownloadedPdfEntity>> =
        downloadedPdfDao.observeForItem(eprintId)

    suspend fun fetchLatestItems(forceRefresh: Boolean = false): Result<List<EprintItem>> {
        val primary = runCatchingCancellable {
            val cacheKey = "latest_json"
            if (!forceRefresh) {
                cachedPayloadDao.get(cacheKey)?.let { cached ->
                    if (System.currentTimeMillis() - cached.updatedAt < 10 * 60_000L) {
                        val parsed = RamaParsers.parseLatestJson(cached.payload)
                        if (parsed.isNotEmpty()) return@runCatchingCancellable parsed
                    }
                }
            }
            val body = api.getText("${RamaApiClient.BASE_URL}/cgi/latest_tool?output=JSON")
            val items = RamaParsers.parseLatestJson(body)
            if (items.isNotEmpty()) {
                cachedPayloadDao.put(CachedPayloadEntity(cacheKey, body))
                items
            } else {
                // Atom XML fallback if JSON tool temporarily unavailable
                val atom = api.getText("${RamaApiClient.BASE_URL}/cgi/latest_tool?output=Atom")
                RamaParsers.parseAtomFeedXml(atom).map {
                    EprintItem(eprintId = it.eprintId, title = it.title, authors = it.authors, year = it.year)
                }
            }
        }
        if (primary.isSuccess) return primary

        val originalError = primary.exceptionOrNull() ?: IOException("Gagal memuat koleksi terbaru.")
        val cached = runCatchingCancellable {
            cachedPayloadDao.get("latest_json")?.payload?.let(RamaParsers::parseLatestJson)
        }.getOrNull()
        return if (!cached.isNullOrEmpty()) Result.success(cached) else Result.failure(originalError)
    }

    suspend fun fetchTopDownloaded(): Result<List<StatEprintEntry>> = runCatchingCancellable {
        val html = api.getText(
            "${RamaApiClient.BASE_URL}/cgi/stats/get?datatype=downloads&range=_ALL_&top=eprint&view=Table&limit=10"
        )
        RamaParsers.parseIrStatsEprintsHtml(html)
    }

    suspend fun fetchTopAuthors(): Result<List<StatAuthorEntry>> = runCatchingCancellable {
        val html = api.getText(
            "${RamaApiClient.BASE_URL}/cgi/stats/get?datatype=downloads&range=_ALL_&top=authors&view=Table&limit=10"
        )
        RamaParsers.parseIrStatsAuthorsHtml(html)
    }

    suspend fun fetchDivisionLiveCounts(): Result<Map<String, Int>> = runCatchingCancellable {
        val html = api.getText("${RamaApiClient.BASE_URL}/view/divisions/")
        RamaParsers.parseDivisionLiveCounts(html)
    }

    suspend fun fetchDivisionItems(divisionSlug: String, year: String? = null): Result<List<EprintSummary>> =
        runCatchingCancellable {
            val cleanSlug = divisionSlug.trimEnd('/')
            val url = if (year.isNullOrBlank()) {
                "${RamaApiClient.BASE_URL}/view/divisions/$cleanSlug/"
            } else {
                "${RamaApiClient.BASE_URL}/view/divisions/$cleanSlug/$year.html"
            }
            val html = api.getText(url)
            if (RamaParsers.isMaxItemsLimitError(html)) {
                val matched = ProgramCatalog.programs.firstOrNull { it.slug.trimEnd('/') == cleanSlug }
                val res = search(
                    SearchQuery(
                        year = year.orEmpty(),
                        departmentFilterValue = matched?.departmentFilterValue.orEmpty()
                    )
                ).getOrThrow()
                return@runCatchingCancellable res.items
            }
            val directItems = RamaParsers.parseViewItemsHtml(html)
            if (directItems.isNotEmpty()) return@runCatchingCancellable directItems
            val firstYear = Regex("href=[\"'](\\d{4})\\.html[\"']").find(html)?.groupValues?.getOrNull(1)
            if (firstYear != null && year.isNullOrBlank()) {
                val yrHtml = api.getText("${RamaApiClient.BASE_URL}/view/divisions/$cleanSlug/$firstYear.html")
                if (RamaParsers.isMaxItemsLimitError(yrHtml)) {
                    val matched = ProgramCatalog.programs.firstOrNull { it.slug.trimEnd('/') == cleanSlug }
                    search(
                        SearchQuery(
                            year = firstYear,
                            departmentFilterValue = matched?.departmentFilterValue.orEmpty()
                        )
                    ).getOrThrow().items
                } else {
                    RamaParsers.parseViewItemsHtml(yrHtml)
                }
            } else {
                emptyList()
            }
        }

    /**
     * Paginated browse for any Program Studi (supports optional year filter & bypasses EPrints 2000 limit).
     */
    suspend fun fetchDivisionPage(
        program: DivisionNode,
        year: String = "",
        offset: Int = 0
    ): Result<SearchResultPage> = runCatchingCancellable {
        if (program.departmentFilterValue.isNotBlank()) {
            return@runCatchingCancellable search(
                SearchQuery(
                    year = year,
                    departmentFilterValue = program.departmentFilterValue,
                    order = "-date/creators_name/title",
                    offset = offset
                )
            ).getOrThrow()
        }
        val items = fetchDivisionItems(program.slug, year.ifBlank { null }).getOrThrow()
        SearchResultPage(
            items = items,
            totalCount = items.size,
            startIndex = if (items.isEmpty()) 0 else 1,
            endIndex = items.size,
            hasNext = false,
            usedBypass2000 = false
        )
    }

    suspend fun fetchYears(): Result<List<YearBucket>> = runCatchingCancellable {
        val html = api.getText("${RamaApiClient.BASE_URL}/view/year/")
        RamaParsers.parseYearsHtml(html)
    }

    /**
     * Browse by Year with automatic 2000-item system limit bypass engine:
     * If /view/year/<year>.html triggers EPrints max_items (2000) or offset > 0,
     * transparently switches to paginated Advanced Search API.
     */
    suspend fun fetchItemsByYear(year: String, offset: Int = 0): Result<SearchResultPage> = runCatchingCancellable {
        if (offset == 0) {
            val viewHtml = api.getText("${RamaApiClient.BASE_URL}/view/year/$year.html")
            if (!RamaParsers.isMaxItemsLimitError(viewHtml)) {
                val items = RamaParsers.parseViewItemsHtml(viewHtml)
                if (items.isNotEmpty()) {
                    return@runCatchingCancellable SearchResultPage(
                        items = items,
                        totalCount = items.size,
                        startIndex = 1,
                        endIndex = items.size,
                        hasNext = false,
                        usedBypass2000 = false
                    )
                }
            }
        }
        val bypassed = search(
            SearchQuery(
                year = year,
                order = "-date/creators_name/title",
                offset = offset
            )
        ).getOrThrow()
        bypassed.copy(usedBypass2000 = true)
    }

    suspend fun fetchSubjects(): Result<List<SubjectNode>> = runCatchingCancellable {
        val html = api.getText("${RamaApiClient.BASE_URL}/view/subjects/")
        RamaParsers.parseSubjectsHtml(html)
    }

    suspend fun fetchSubjectPage(node: SubjectNode, offset: Int = 0): Result<SearchResultPage> = runCatchingCancellable {
        // Use paginated Advanced Search `subjects=` directly when large, parent category, or paging
        if (offset > 0 || node.count > 200 || !node.isChild) {
            val res = search(
                SearchQuery(
                    subjectCode = node.code,
                    order = "-date/creators_name/title",
                    offset = offset
                )
            ).getOrThrow()
            return@runCatchingCancellable res.copy(usedBypass2000 = node.count > 2000)
        }
        val url = if (node.href.startsWith("http")) node.href else "${RamaApiClient.BASE_URL}/view/subjects/${node.href}"
        val html = api.getText(url)
        if (!RamaParsers.isMaxItemsLimitError(html)) {
            val items = RamaParsers.parseViewItemsHtml(html)
            if (items.isNotEmpty()) {
                return@runCatchingCancellable SearchResultPage(
                    items = items,
                    totalCount = items.size,
                    startIndex = 1,
                    endIndex = items.size,
                    hasNext = false,
                    usedBypass2000 = false
                )
            }
        }
        search(
            SearchQuery(
                subjectCode = node.code,
                order = "-date/creators_name/title",
                offset = offset
            )
        ).getOrThrow().copy(usedBypass2000 = node.count > 2000)
    }

    suspend fun fetchSubjectItems(href: String): Result<List<EprintSummary>> = runCatchingCancellable {
        val url = if (href.startsWith("http")) href else "${RamaApiClient.BASE_URL}/view/subjects/$href"
        val html = api.getText(url)
        if (RamaParsers.isMaxItemsLimitError(html)) {
            val code = href.removeSuffix(".html")
            return@runCatchingCancellable search(SearchQuery(subjectCode = code)).getOrThrow().items
        }
        RamaParsers.parseViewItemsHtml(html)
    }

    suspend fun fetchCreators(indexHref: String = ""): Result<Pair<List<Pair<String, String>>, List<AuthorEntry>>> =
        runCatchingCancellable {
            val clean = if (indexHref == "index.A.html") "" else indexHref
            val html = api.getText("${RamaApiClient.BASE_URL}/view/creators/$clean")
            RamaParsers.parseCreatorsHtml(html)
        }

    suspend fun fetchCreatorItems(href: String): Result<List<EprintSummary>> = runCatchingCancellable {
        val url = if (href.startsWith("http")) href else "${RamaApiClient.BASE_URL}/view/creators/$href"
        val html = api.getText(url)
        RamaParsers.parseViewItemsHtml(html)
    }

    suspend fun search(query: SearchQuery): Result<SearchResultPage> = runCatchingCancellable {
        val hasAdvancedCriteria = query.title.isNotBlank() ||
            query.author.isNotBlank() ||
            query.abstractText.isNotBlank() ||
            query.year.isNotBlank() ||
            query.departmentFilterValue.isNotBlank() ||
            query.subjectCode.isNotBlank() ||
            query.itemType.isNotBlank()

        val url = if (!hasAdvancedCriteria && query.keyword.isNotBlank()) {
            buildString {
                append("${RamaApiClient.BASE_URL}/cgi/search/simple?screen=Search&dataset=archive&_action_search=Search")
                append("&q=${RamaApiClient.urlEncode(query.keyword.trim())}")
                append("&order=${RamaApiClient.urlEncode(query.order)}")
                if (query.offset > 0) append("&search_offset=${query.offset}")
            }
        } else {
            buildString {
                append("${RamaApiClient.BASE_URL}/cgi/search/advanced?screen=Search&dataset=archive&_action_search=Search")
                val titleVal = query.title.ifBlank { "" }
                val absVal = query.abstractText.ifBlank { query.keyword.takeIf { hasAdvancedCriteria && titleVal.isBlank() }.orEmpty() }
                if (titleVal.isNotBlank()) append("&title=${RamaApiClient.urlEncode(titleVal.trim())}")
                if (query.author.isNotBlank()) append("&creators_name=${RamaApiClient.urlEncode(query.author.trim())}")
                if (absVal.isNotBlank()) append("&abstract=${RamaApiClient.urlEncode(absVal.trim())}")
                if (query.keyword.isNotBlank() && titleVal.isBlank() && absVal.isBlank()) {
                    append("&keywords=${RamaApiClient.urlEncode(query.keyword.trim())}")
                }
                if (query.year.isNotBlank()) append("&date=${RamaApiClient.urlEncode(query.year.trim())}")
                if (query.departmentFilterValue.isNotBlank()) {
                    append("&department=${RamaApiClient.urlEncode(query.departmentFilterValue)}")
                }
                if (query.subjectCode.isNotBlank()) {
                    append("&subjects=${RamaApiClient.urlEncode(query.subjectCode.trim())}")
                }
                if (query.itemType.isNotBlank()) {
                    append("&type=${RamaApiClient.urlEncode(query.itemType)}")
                }
                append("&satisfyall=${if (query.satisfyAll) "ALL" else "ANY"}")
                append("&order=${RamaApiClient.urlEncode(query.order)}")
                if (query.offset > 0) append("&search_offset=${query.offset}")
            }
        }

        val html = api.getText(url)
        val bypass = query.year.toIntOrNull()?.let { it >= 2024 } == true
        RamaParsers.parseSearchResultsHtml(html, offset = query.offset, usedBypass2000 = bypass)
    }

    suspend fun fetchItemDetail(eprintId: Int): Result<EprintItem> {
        val remote = runCatchingCancellable {
            // Primary: official fast JSON export endpoint
            val jsonResult = runCatchingCancellable {
                val jsonText = api.getText("${RamaApiClient.BASE_URL}/cgi/export/eprint/$eprintId/JSON/rama-eprint-$eprintId.js")
                RamaParsers.parseSingleEprintJson(jsonText)
            }.getOrNull()

            if (jsonResult != null) return@runCatchingCancellable jsonResult

            // Fallback 1: Public HTML detail page parser
            val publicHtmlResult = runCatchingCancellable {
                val html = api.getText("${RamaApiClient.BASE_URL}/id/eprint/$eprintId/")
                RamaParsers.parseItemHtml(html, eprintId)
            }.getOrNull()
            if (publicHtmlResult != null && publicHtmlResult.title.isNotBlank()) {
                return@runCatchingCancellable publicHtmlResult
            }

            // Fallback 2 (Read-Only GET): Authenticated deposit view for Inbox/Under Review/Draft items
            if (authState.value is AuthState.Authenticated) {
                val depositHtml = api.getText("${RamaApiClient.BASE_URL}/cgi/users/home?screen=EPrint::View&eprintid=$eprintId")
                return@runCatchingCancellable RamaParsers.parseItemHtml(depositHtml, eprintId)
            }

            error("Detail karya #$eprintId tidak tersedia atau belum dipublikasikan.")
        }
        if (remote.isSuccess) return remote

        val error = remote.exceptionOrNull() ?: IOException("Detail karya #$eprintId tidak tersedia.")
        val saved = runCatchingCancellable { bookmarkDao.getById(eprintId) }.getOrNull()
        return if (saved != null) Result.success(saved.toDomain()) else Result.failure(error)
    }

    suspend fun toggleBookmark(item: EprintItem): Boolean {
        val existing = bookmarkDao.getById(item.eprintId)
        return if (existing != null) {
            bookmarkDao.deleteById(item.eprintId)
            false
        } else {
            val docsDto = item.documents.map {
                SavedDocDto(
                    docId = it.docId,
                    filename = it.filename,
                    filesizeBytes = it.filesizeBytes,
                    mimeType = it.mimeType,
                    url = it.url,
                    isRestricted = it.isRestricted,
                    pos = it.pos
                )
            }
            bookmarkDao.upsert(
                BookmarkEntity(
                    eprintId = item.eprintId,
                    title = item.title,
                    authorsJoined = item.authors.joinToString(" | "),
                    year = item.year,
                    itemType = item.itemType,
                    departmentName = item.departmentName,
                    abstractText = item.abstractText,
                    keywordsJoined = item.keywords.joinToString(" | "),
                    uri = item.uri,
                    documentsJson = json.encodeToString(docsDto)
                )
            )
            true
        }
    }

    suspend fun removeBookmark(eprintId: Int) = bookmarkDao.deleteById(eprintId)

    suspend fun recordReadHistory(item: EprintItem, lastPage: Int = 0, totalPages: Int = 0) {
        val existing = readHistoryDao.getById(item.eprintId)
        val preservedLast = if (lastPage > 0) lastPage else (existing?.lastPage ?: 0)
        val preservedTotal = if (totalPages > 0) totalPages else (existing?.totalPages ?: 0)
        readHistoryDao.upsert(
            ReadHistoryEntity(
                eprintId = item.eprintId,
                title = item.title,
                authorsJoined = item.authors.joinToString(", "),
                year = item.year,
                lastPage = preservedLast,
                totalPages = preservedTotal
            )
        )
    }

    suspend fun updateReadingProgress(
        eprintId: Int,
        fallbackTitle: String,
        lastPage: Int,
        totalPages: Int
    ) {
        val updated = readHistoryDao.updateProgress(
            eprintId = eprintId,
            lastPage = lastPage,
            totalPages = totalPages
        )
        if (updated == 0) {
            readHistoryDao.upsert(
                ReadHistoryEntity(
                    eprintId = eprintId,
                    title = fallbackTitle.ifBlank { "Dokumen #$eprintId" },
                    authorsJoined = "",
                    year = "",
                    lastPage = lastPage,
                    totalPages = totalPages
                )
            )
        }
    }

    suspend fun getSavedLastPage(eprintId: Int): Int {
        return readHistoryDao.getById(eprintId)?.lastPage ?: 0
    }

    suspend fun clearReadHistory() = readHistoryDao.clearAll()

    suspend fun recordSearchHistory(query: String) {
        val clean = query.trim()
        if (clean.isNotBlank()) {
            searchHistoryDao.upsert(SearchHistoryEntity(query = clean))
        }
    }

    suspend fun deleteSearchQuery(query: String) = searchHistoryDao.delete(query)
    suspend fun clearSearchHistory() = searchHistoryDao.clearAll()

    /**
     * Prepares a PDF for viewing in the built-in native PdfRenderer.
     * Reuses offline vault file if already pinned, otherwise streams into temp cache (respecting LRU limit)
     * or directly into offline vault if `pinOffline == true`.
     */
    suspend fun preparePdfFile(
        eprintId: Int,
        itemTitle: String,
        doc: EprintDocument,
        pinOffline: Boolean,
        isGuide: Boolean = false,
        onProgress: (DownloadProgress) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val docKey = "${eprintId}_${doc.docId}"
            val savedEntity = downloadedPdfDao.getByKey(docKey)
            if (savedEntity != null) {
                val savedFile = File(savedEntity.localPath)
                if (api.hasPdfHeader(savedFile)) {
                    downloadedPdfDao.touchOpened(docKey)
                    return@runCatchingCancellable savedFile
                }
                // Remove stale library records so a deleted/missing local file cannot keep appearing
                // as an offline document after a fresh temporary download.
                downloadedPdfDao.deleteByKey(docKey)
                if (savedFile.exists()) savedFile.delete()
            }

            val targetFile = if (pinOffline) {
                pdfStorage.offlineFileFor(eprintId, doc.docId, doc.filename)
            } else {
                pdfStorage.tempCacheFileFor(eprintId, doc.docId, doc.filename)
            }

            if (!pinOffline && api.hasPdfHeader(targetFile)) {
                targetFile.setLastModified(System.currentTimeMillis())
                return@runCatchingCancellable targetFile
            }

            api.downloadPdfToFile(doc.url, targetFile, onProgress)

            if (pinOffline) {
                downloadedPdfDao.upsert(
                    DownloadedPdfEntity(
                        docKey = docKey,
                        eprintId = eprintId,
                        docId = doc.docId,
                        itemTitle = itemTitle,
                        filename = doc.filename,
                        localPath = targetFile.absolutePath,
                        filesizeBytes = targetFile.length(),
                        isRestricted = doc.isRestricted,
                        isGuide = isGuide
                    )
                )
            } else {
                val maxMb = settingsStore.settingsFlow.first().maxPdfCacheMb
                pdfStorage.enforceCacheLimit(maxMb, preserve = targetFile)
            }

            targetFile
        }
    }

    suspend fun deleteOfflinePdf(entity: DownloadedPdfEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val file = File(entity.localPath)
            if (file.exists() && !file.delete()) {
                throw IOException("Tidak dapat menghapus berkas ${entity.filename} dari penyimpanan.")
            }
            downloadedPdfDao.deleteByKey(entity.docKey)
        }
    }

    suspend fun pinLocalPdfOffline(
        eprintId: Int,
        docId: Int,
        itemTitle: String,
        filename: String,
        currentPath: String,
        isRestricted: Boolean = false
    ): Result<File> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatchingCancellable {
            val source = File(currentPath)
            require(source.exists() && source.length() > 0L) { "Berkas PDF sumber tidak ditemukan." }
            val dest = pdfStorage.offlineFileFor(eprintId, docId, filename)
            if (source.absolutePath != dest.absolutePath) {
                source.copyTo(dest, overwrite = true)
            }
            val docKey = "${eprintId}_${docId}"
            downloadedPdfDao.upsert(
                DownloadedPdfEntity(
                    docKey = docKey,
                    eprintId = eprintId,
                    docId = docId,
                    itemTitle = itemTitle,
                    filename = filename,
                    localPath = dest.absolutePath,
                    filesizeBytes = dest.length(),
                    isRestricted = isRestricted,
                    isGuide = eprintId == 1
                )
            )
            dest
        }
    }

    suspend fun login(username: String, password: String): Result<UserProfile> = runCatchingCancellable {
        val cleanUser = username.trim()
        require(cleanUser.isNotBlank() && password.isNotBlank()) {
            "Username dan kata sandi wajib diisi."
        }
        val profileHtml = api.verifyCredentialsAndFetchProfileHtml(cleanUser, password)
        val profile = RamaParsers.parseUserProfileHtml(profileHtml).let {
            if (it.username.isBlank()) it.copy(username = cleanUser, fullName = it.fullName.ifBlank { cleanUser }) else it
        }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            credentialStore.saveCredentials(cleanUser, password, profile)
        }
        profile
    }

    suspend fun logout() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        api.cookieJar.clear()
        credentialStore.clear()
    }

    suspend fun fetchUserDashboard(): Result<Pair<UserProfile?, List<DepositItem>>> = runCatchingCancellable {
        val depositsHtml = api.getText("${RamaApiClient.BASE_URL}/cgi/users/home")
        val deposits = RamaParsers.parseManageDepositsHtml(depositsHtml)
        val profileHtml = runCatchingCancellable {
            api.getText("${RamaApiClient.BASE_URL}/cgi/users/home?screen=User::View")
        }.getOrNull()
        val profile = profileHtml?.let { RamaParsers.parseUserProfileHtml(it) }
        if (profile != null && profile.username.isNotBlank()) {
            credentialStore.updateProfile(profile)
        }
        profile to deposits
    }

    private fun BookmarkEntity.toDomain(): EprintItem {
        val docs = runCatchingCancellable {
            json.decodeFromString<List<SavedDocDto>>(documentsJson).map {
                EprintDocument(
                    docId = it.docId,
                    filename = it.filename,
                    filesizeBytes = it.filesizeBytes,
                    mimeType = it.mimeType,
                    url = it.url,
                    security = if (it.isRestricted) DocSecurity.VALID_USER else DocSecurity.PUBLIC,
                    pos = it.pos
                )
            }
        }.getOrDefault(emptyList())
        return EprintItem(
            eprintId = eprintId,
            title = title,
            authors = authorsJoined.split(" | ").filter { it.isNotBlank() },
            year = year,
            itemType = itemType,
            departmentName = departmentName,
            abstractText = abstractText,
            keywords = keywordsJoined.split(" | ").filter { it.isNotBlank() },
            uri = uri,
            documents = docs
        )
    }
}
