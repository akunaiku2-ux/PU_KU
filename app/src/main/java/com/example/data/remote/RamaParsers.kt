package com.example.data.remote

import android.net.Uri
import android.util.Xml
import com.example.domain.model.AuthorEntry
import com.example.domain.model.DepositItem
import com.example.domain.model.DocSecurity
import com.example.domain.model.EprintDocument
import com.example.domain.model.EprintItem
import com.example.domain.model.EprintSummary
import com.example.domain.model.SearchResultPage
import com.example.domain.model.StatAuthorEntry
import com.example.domain.model.StatEprintEntry
import com.example.domain.model.SubjectNode
import com.example.domain.model.UserProfile
import com.example.domain.model.YearBucket
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

object RamaParsers {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private const val BASE_URL = "https://rama.unimal.ac.id"

    private fun JsonElement?.asText(): String = when (this) {
        is JsonPrimitive -> contentOrNull?.trim().orEmpty()
        else -> ""
    }

    private fun JsonElement?.asIntOrZero(): Int = when (this) {
        is JsonPrimitive -> intOrNull ?: contentOrNull?.toIntOrNull() ?: 0
        else -> 0
    }

    private fun JsonElement?.asLongOrZero(): Long = when (this) {
        is JsonPrimitive -> longOrNull ?: contentOrNull?.toLongOrNull() ?: 0L
        else -> 0L
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> ""
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("/") -> "$BASE_URL$trimmed"
            else -> "$BASE_URL/$trimmed"
        }
    }

    private fun unescapeClean(raw: String): String {
        return Parser.unescapeEntities(raw, false)
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("[ \\t]+"), " ")
            .trim()
    }

    fun parseLatestJson(jsonText: String): List<EprintItem> {
        val root = runCatching { json.parseToJsonElement(jsonText) }.getOrNull() ?: return emptyList()
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> JsonArray(listOf(root))
            else -> return emptyList()
        }
        return array.mapNotNull { el ->
            runCatching { parseEprintJsonObject(el.jsonObject) }
                .getOrNull()
                ?.takeIf { it.eprintId > 0 }
        }
    }

    fun parseSingleEprintJson(jsonText: String): EprintItem? {
        val root = runCatching { json.parseToJsonElement(jsonText) }.getOrNull() ?: return null
        val obj = when (root) {
            is JsonObject -> root
            is JsonArray -> root.firstOrNull()?.jsonObject
            else -> null
        } ?: return null
        return runCatching { parseEprintJsonObject(obj) }
            .getOrNull()
            ?.takeIf { it.eprintId > 0 }
    }

    private fun parseEprintJsonObject(obj: JsonObject): EprintItem {
        val eprintId = obj["eprintid"].asIntOrZero()
        val title = unescapeClean(obj["title"].asText())
        val abstractText = unescapeClean(obj["abstract"].asText())
        val dateRaw = obj["date"].asText()
        val year = Regex("\\d{4}").find(dateRaw)?.value ?: dateRaw.take(4)

        val creators = (obj["creators"] as? JsonArray).orEmpty().mapNotNull { c ->
            val cObj = c as? JsonObject ?: return@mapNotNull null
            val nameObj = cObj["name"] as? JsonObject ?: return@mapNotNull null
            val given = nameObj["given"].asText()
            val family = nameObj["family"].asText()
            listOf(given, family).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
        }

        val advisors = (obj["contributors"] as? JsonArray).orEmpty().mapNotNull { c ->
            val cObj = c as? JsonObject ?: return@mapNotNull null
            val nameObj = cObj["name"] as? JsonObject ?: return@mapNotNull null
            val given = nameObj["given"].asText()
            val family = nameObj["family"].asText()
            listOf(given, family).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
        }

        val keywordsRaw = obj["keywords"].asText()
        val keywords = keywordsRaw
            .split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val divisions = (obj["divisions"] as? JsonArray).orEmpty().mapNotNull {
            it.asText().ifBlank { null }
        }
        val subjects = (obj["subjects"] as? JsonArray).orEmpty().mapNotNull {
            it.asText().ifBlank { null }
        }
        val deptRaw = obj["department"].asText()
        val deptName = if (deptRaw.contains('#')) {
            deptRaw.substringAfter('#').replace('_', ' ')
        } else {
            deptRaw
        }

        val usedDocIds = mutableSetOf<Int>()
        val docs = (obj["documents"] as? JsonArray).orEmpty().mapIndexedNotNull { idx, d ->
            val dObj = d as? JsonObject ?: return@mapIndexedNotNull null
            val rawDocId = dObj["docid"].asIntOrZero()
            var docId = rawDocId
            if (docId <= 0 || docId in usedDocIds) {
                docId = (idx + 1).coerceAtLeast(1)
                while (docId in usedDocIds) docId++
            }
            usedDocIds += docId
            val pos = dObj["pos"].asIntOrZero().let { if (it > 0) it else idx + 1 }
            val files = (dObj["files"] as? JsonArray).orEmpty()
            val firstFile = files.firstOrNull() as? JsonObject
            val filename = firstFile?.get("filename").asText().ifBlank { dObj["main"].asText() }
            val filesize = firstFile?.get("filesize").asLongOrZero()
            val mime = firstFile?.get("mime_type").asText().ifBlank { "application/pdf" }
            val fileUri = firstFile?.get("uri").asText()
                .ifBlank {
                    "$BASE_URL/id/eprint/$eprintId/$pos/${Uri.encode(filename)}"
                }
            val secStr = dObj["security"].asText()
            val security = if (secStr.equals("validuser", true) || secStr.equals("staffonly", true)) {
                DocSecurity.VALID_USER
            } else {
                DocSecurity.PUBLIC
            }
            if (filename.isBlank()) null else EprintDocument(
                docId = docId,
                filename = filename,
                filesizeBytes = filesize,
                mimeType = mime,
                url = normalizeUrl(fileUri),
                security = security,
                pos = pos
            )
        }

        return EprintItem(
            eprintId = eprintId,
            title = title.ifBlank { "Karya Ilmiah #$eprintId" },
            authors = creators,
            advisors = advisors,
            year = year,
            date = dateRaw,
            abstractText = abstractText,
            keywords = keywords,
            itemType = obj["type"].asText().ifBlank { "thesis" },
            thesisType = obj["thesis_type"].asText(),
            divisions = divisions,
            departmentCode = deptRaw,
            departmentName = deptName,
            subjects = subjects,
            uri = normalizeUrl(obj["uri"].asText().ifBlank { "$BASE_URL/id/eprint/$eprintId/" }),
            dateDeposited = obj["datestamp"].asText(),
            lastModified = obj["lastmod"].asText(),
            documents = docs
        )
    }

    fun parseItemHtml(html: String, eprintId: Int): EprintItem {
        val doc = Jsoup.parse(html, BASE_URL)
        val metaMap = mutableMapOf<String, String>()
        doc.select("tr").forEach { tr ->
            val th = tr.selectFirst("th")?.text()?.trim()?.trimEnd(':') ?: return@forEach
            val td = tr.selectFirst("td")?.text()?.trim() ?: return@forEach
            if (th.isNotBlank() && td.isNotBlank()) metaMap[th] = td
        }

        val title = doc.selectFirst("meta[name=eprints.title]")?.attr("content")
            ?.ifBlank { null }
            ?: metaMap["Title"]
            ?: doc.selectFirst("h1.ep_tm_pagetitle")?.text()
            ?: doc.title().substringBefore(" - RAMA")

        val metaAuthors = doc.select("meta[name=eprints.creators_name]")
            .map { it.attr("content").trim() }
            .filter { it.isNotBlank() }
        val tableAuthors = doc.select("tr:has(th:matchesOwn(^Creators?:?$)) span.person_name")
            .map { unescapeClean(it.text()) }
            .filter { it.isNotBlank() }
        val authors = metaAuthors.ifEmpty { tableAuthors }.ifEmpty {
            metaMap["Creators"]?.split(';')?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
        }

        val abstractText = doc.selectFirst("meta[name=eprints.abstract]")?.attr("content")
            ?.ifBlank { null }
            ?: metaMap["Abstract"]
            ?: doc.select("h2:contains(Abstract) + p, div.ep_summary_content_main p")
                .firstOrNull { it.text().length > 40 }?.text().orEmpty()
        val dateRaw = doc.selectFirst("meta[name=eprints.date]")?.attr("content")
            ?.ifBlank { null }
            ?: metaMap["Date"]
            ?: ""
        val year = Regex("\\d{4}").find(dateRaw)?.value.orEmpty()
        val keywords = doc.selectFirst("meta[name=eprints.keywords]")?.attr("content")
            ?.ifBlank { null }
            ?.split(',', ';')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: metaMap["Keywords"]?.split(',', ';')?.map { it.trim() }?.filter { it.isNotBlank() }
            ?: emptyList()

        val documents = mutableListOf<EprintDocument>()
        val seenUrls = mutableSetOf<String>()
        doc.select("a[href*=/id/eprint/$eprintId/]").forEachIndexed { idx, a ->
            val href = normalizeUrl(a.attr("href"))
            if (!href.endsWith(".pdf", ignoreCase = true)) return@forEachIndexed
            if (!seenUrls.add(href)) return@forEachIndexed
            val rowText = a.closest("tr")?.text().orEmpty()
            val fname = href.substringAfterLast('/').replace("%20", " ")
            val isRestricted = rowText.contains("Restricted", ignoreCase = true) ||
                rowText.contains("Registered users", ignoreCase = true) ||
                fname.contains("Full", ignoreCase = true)
            val sizeBytes = parseHumanSizeToBytes(rowText)
            documents += EprintDocument(
                docId = idx + 1,
                filename = fname,
                filesizeBytes = sizeBytes,
                mimeType = "application/pdf",
                url = href,
                security = if (isRestricted) DocSecurity.VALID_USER else DocSecurity.PUBLIC,
                pos = idx + 1
            )
        }

        return EprintItem(
            eprintId = eprintId,
            title = unescapeClean(title).ifBlank { "Karya Ilmiah #$eprintId" },
            authors = authors,
            year = year,
            date = dateRaw,
            abstractText = unescapeClean(abstractText),
            keywords = keywords,
            itemType = metaMap["Item Type"] ?: "Thesis",
            divisions = metaMap["Divisions"]?.split('>')?.map { it.trim() } ?: emptyList(),
            departmentName = metaMap["Divisions"]?.substringAfterLast('>')?.trim().orEmpty(),
            subjects = metaMap["Subjects"]?.split('>')?.map { it.trim() } ?: emptyList(),
            uri = metaMap["URI"]?.let(::normalizeUrl) ?: "$BASE_URL/id/eprint/$eprintId/",
            depositingUser = metaMap["Depositing User"].orEmpty(),
            dateDeposited = metaMap["Date Deposited"].orEmpty(),
            lastModified = metaMap["Last Modified"].orEmpty(),
            documents = documents
        )
    }

    fun isMaxItemsLimitError(html: String): Boolean {
        return html.contains("exceeded system limits", ignoreCase = true) ||
            html.contains("max_items", ignoreCase = true) ||
            html.contains("limits (2000)", ignoreCase = true)
    }

    fun parseSearchResultsHtml(
        html: String,
        offset: Int = 0,
        usedBypass2000: Boolean = false
    ): SearchResultPage {
        val doc = Jsoup.parse(html, BASE_URL)
        val numbers = doc.select("span.ep_search_number")
            .mapNotNull { it.text().replace(Regex("[^0-9]"), "").toIntOrNull() }
        val startIdx = numbers.getOrNull(0) ?: (offset + 1)
        val endIdx = numbers.getOrNull(1) ?: offset
        val totalCount = numbers.getOrNull(2) ?: 0

        val items = doc.select("tr.ep_search_result").mapNotNull { tr ->
            val link = tr.selectFirst("a[href*=/id/eprint/]") ?: return@mapNotNull null
            val url = normalizeUrl(link.attr("href"))
            val id = Regex("/id/eprint/(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.takeIf { it > 0 }
                ?: return@mapNotNull null
            val title = unescapeClean(link.text())
            val authors = tr.select("span.person_name").map { unescapeClean(it.text()) }.filter { it.isNotBlank() }
            val fullText = tr.text()
            val year = Regex("\\((\\d{4})\\)").find(fullText)?.groupValues?.getOrNull(1).orEmpty()
            val restrictedHint = if (fullText.contains("restricted", ignoreCase = true)) {
                "Sebagian berkas terbatas anggota"
            } else {
                ""
            }
            val typeMatch = Regex("(S1 thesis|S2 thesis|D3 thesis|Book|Article|Monograph|Conference Item)", RegexOption.IGNORE_CASE)
                .find(fullText)?.value.orEmpty()

            EprintSummary(
                eprintId = id,
                title = title,
                authors = authors,
                year = year,
                typeLabel = typeMatch,
                availabilityHint = restrictedHint,
                url = url
            )
        }

        val hasNext = doc.select("span.ep_search_control a").any {
            it.text().trim().equals("Next", ignoreCase = true)
        } || (totalCount > 0 && endIdx < totalCount)

        return SearchResultPage(
            items = items,
            totalCount = totalCount.coerceAtLeast(items.size),
            startIndex = if (items.isEmpty()) 0 else startIdx,
            endIndex = if (items.isEmpty()) 0 else endIdx.coerceAtLeast(offset + items.size),
            hasNext = hasNext,
            usedBypass2000 = usedBypass2000
        )
    }

    fun parseDivisionLiveCounts(html: String): Map<String, Int> {
        val doc = Jsoup.parse(html, BASE_URL)
        val counts = mutableMapOf<String, Int>()
        doc.select("div.ep_view_menu li").forEach { li ->
            val a = li.selectFirst("> a") ?: return@forEach
            val href = a.attr("href").trim()
            if (href.startsWith("http") || href.startsWith("/cgi") || href == "divisions/") return@forEach
            val ownText = li.ownText()
            val count = Regex("\\((\\d+)\\)").find(ownText)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (count != null) {
                counts[href] = count
            }
        }
        return counts
    }

    fun parseYearsHtml(html: String): List<YearBucket> {
        val doc = Jsoup.parse(html, BASE_URL)
        val buckets = mutableListOf<YearBucket>()
        doc.select("td[class*=ep_view_col] li").forEach { li ->
            val a = li.selectFirst("a[href]") ?: return@forEach
            val year = a.text().trim()
            if (!year.matches(Regex("\\d{4}"))) return@forEach
            val yrInt = year.toIntOrNull() ?: 0
            if (yrInt < 1990) return@forEach // skip dirty legacy typo years like 0024
            val count = Regex("\\((\\d+)\\)").find(li.text())?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            buckets += YearBucket(year = year, count = count, href = a.attr("href").trim())
        }
        return buckets.sortedByDescending { it.year }
    }

    fun parseSubjectsHtml(html: String): List<SubjectNode> {
        val doc = Jsoup.parse(html, BASE_URL)
        val nodes = mutableListOf<SubjectNode>()
        val topList = doc.select("div.ep_view_menu > ul > li > ul > li")
        topList.forEach { topLi ->
            val topLink = topLi.selectFirst("> a[href]")
            if (topLink != null) {
                val label = unescapeClean(topLink.text())
                val code = label.substringBefore(' ').trim()
                val cnt = Regex("\\((\\d+)\\)").find(topLi.ownText())?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                nodes += SubjectNode(code = code, title = label, count = cnt, href = topLink.attr("href"), isChild = false)
            }
            topLi.select("> ul > li").forEach { childLi ->
                val cl = childLi.selectFirst("> a[href]") ?: return@forEach
                val label = unescapeClean(cl.text())
                val code = label.substringBefore(' ').trim()
                val cnt = Regex("\\((\\d+)\\)").find(childLi.ownText())?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                nodes += SubjectNode(code = code, title = label, count = cnt, href = cl.attr("href"), isChild = true)
            }
        }
        return nodes
    }

    fun parseCreatorsHtml(html: String): Pair<List<Pair<String, String>>, List<AuthorEntry>> {
        val doc = Jsoup.parse(html, BASE_URL)
        val toolbox = doc.selectFirst("div.ep_toolbox_content") ?: doc.selectFirst("div.ep_view_bar")
        val indexLinks = if (toolbox != null) {
            toolbox.children().mapNotNull { el ->
                val label = el.text().trim()
                if (label.length !in 1..3) return@mapNotNull null
                when (el.tagName().lowercase()) {
                    "a" -> label to el.attr("href").trim()
                    "b", "strong" -> label to (if (label.equals("A", true)) "" else "index.${label.uppercase()}.html")
                    else -> null
                }
            }.distinctBy { it.first }
        } else {
            val rawLinks = doc.select("div.ep_view_bar a[href], div.ep_view_menu a[href^=index.]")
                .map { it.text().trim() to it.attr("href").trim() }
                .filter { it.first.isNotBlank() }
                .distinctBy { it.second }
            if (rawLinks.isNotEmpty() && rawLinks.none { it.first.equals("A", true) }) {
                listOf("A" to "") + rawLinks
            } else {
                rawLinks
            }
        }

        val authors = doc.select("div.ep_view_menu li").mapNotNull { li ->
            val a = li.selectFirst("a[href$=.html]") ?: return@mapNotNull null
            val span = a.selectFirst("span.person_name") ?: return@mapNotNull null
            val name = unescapeClean(span.text())
            val count = Regex("\\((\\d+)\\)").find(li.text())?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
            AuthorEntry(name = name, count = count, href = a.attr("href").trim())
        }
        return indexLinks to authors
    }

    fun parseViewItemsHtml(html: String): List<EprintSummary> {
        val doc = Jsoup.parse(html, BASE_URL)
        return doc.select("p").mapNotNull { p ->
            val link = p.selectFirst("a[href*=/id/eprint/]") ?: return@mapNotNull null
            val url = normalizeUrl(link.attr("href"))
            val id = Regex("/id/eprint/(\\d+)").find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.takeIf { it > 0 }
                ?: return@mapNotNull null
            val authors = p.select("span.person_name").map { unescapeClean(it.text()) }.filter { it.isNotBlank() }
            val year = Regex("\\((\\d{4})\\)").find(p.text())?.groupValues?.getOrNull(1).orEmpty()
            EprintSummary(
                eprintId = id,
                title = unescapeClean(link.text()),
                authors = authors,
                year = year,
                url = url
            )
        }.distinctBy { it.eprintId }
    }

    fun parseIrStatsEprintsHtml(html: String): List<StatEprintEntry> {
        val doc = Jsoup.parse(html, BASE_URL)
        return doc.select("table.irstats2_table tr").mapNotNull { tr ->
            val orderText = tr.selectFirst("td.irstats2_table_cell_order")?.text()
                ?.replace(".", "")?.trim()?.toIntOrNull() ?: return@mapNotNull null
            val link = tr.selectFirst("td.irstats2_table_cell_object a[href*=/id/eprint/]") ?: return@mapNotNull null
            val id = Regex("/id/eprint/(\\d+)").find(link.attr("href"))?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.takeIf { it > 0 }
                ?: return@mapNotNull null
            val count = tr.selectFirst("td.irstats2_table_cell_count span")?.text()?.trim()?.toIntOrNull() ?: 0
            StatEprintEntry(
                rank = orderText,
                eprintId = id,
                title = unescapeClean(link.text()),
                downloads = count
            )
        }
    }

    fun parseIrStatsAuthorsHtml(html: String): List<StatAuthorEntry> {
        val doc = Jsoup.parse(html, BASE_URL)
        return doc.select("table.irstats2_table tr").mapNotNull { tr ->
            val orderText = tr.selectFirst("td.irstats2_table_cell_order")?.text()
                ?.replace(".", "")?.trim()?.toIntOrNull() ?: return@mapNotNull null
            val name = tr.selectFirst("td.irstats2_table_cell_object")?.text()?.trim() ?: return@mapNotNull null
            val count = tr.selectFirst("td.irstats2_table_cell_count span")?.text()?.trim()?.toIntOrNull() ?: 0
            StatAuthorEntry(
                rank = orderText,
                name = unescapeClean(name),
                downloads = count
            )
        }
    }

    fun parseOaiPmhRecordsXml(xml: String): Pair<List<EprintSummary>, String?> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(StringReader(xml))

        val records = mutableListOf<EprintSummary>()
        var resumptionToken: String? = null

        var inRecord = false
        var eprintId = 0
        var title = ""
        val creators = mutableListOf<String>()
        var date = ""
        var type = ""
        var relationUrl = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    when (name) {
                        "record" -> {
                            inRecord = true
                            eprintId = 0
                            title = ""
                            creators.clear()
                            date = ""
                            type = ""
                            relationUrl = ""
                        }
                        "identifier" -> if (inRecord) {
                            val txt = parser.nextText().trim()
                            if (txt.startsWith("oai::")) {
                                eprintId = txt.removePrefix("oai::").toIntOrNull() ?: eprintId
                            }
                        }
                        "relation" -> if (inRecord) {
                            val txt = parser.nextText().trim()
                            if (txt.contains("/id/eprint/")) {
                                relationUrl = normalizeUrl(txt)
                                eprintId = Regex("/id/eprint/(\\d+)").find(txt)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: eprintId
                            }
                        }
                        "title" -> if (inRecord) title = unescapeClean(parser.nextText())
                        "creator" -> if (inRecord) creators += unescapeClean(parser.nextText())
                        "date" -> if (inRecord && date.isBlank()) date = parser.nextText().trim()
                        "type" -> if (inRecord && type.isBlank()) type = parser.nextText().trim()
                        "resumptionToken" -> resumptionToken = parser.nextText().trim().ifBlank { null }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "record" && inRecord) {
                        inRecord = false
                        if (eprintId > 0 && title.isNotBlank()) {
                            records += EprintSummary(
                                eprintId = eprintId,
                                title = title,
                                authors = creators.toList(),
                                year = Regex("\\d{4}").find(date)?.value.orEmpty(),
                                typeLabel = type,
                                url = relationUrl.ifBlank { "$BASE_URL/id/eprint/$eprintId/" }
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return records to resumptionToken
    }

    fun parseAtomFeedXml(xml: String): List<EprintSummary> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(StringReader(xml))

        val entries = mutableListOf<EprintSummary>()
        var inEntry = false
        var inAuthor = false
        var title = ""
        val authors = mutableListOf<String>()
        var idUrl = ""
        var updated = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "entry" -> {
                        inEntry = true
                        title = ""
                        authors.clear()
                        idUrl = ""
                        updated = ""
                    }
                    "author" -> if (inEntry) inAuthor = true
                    "name" -> if (inEntry && inAuthor) authors += unescapeClean(parser.nextText())
                    "title" -> if (inEntry) title = unescapeClean(parser.nextText())
                    "id" -> if (inEntry) idUrl = parser.nextText().trim()
                    "updated" -> if (inEntry && updated.isBlank()) updated = parser.nextText().trim()
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "author" -> inAuthor = false
                    "entry" -> if (inEntry) {
                        inEntry = false
                        val eid = Regex("/id/eprint/(\\d+)").find(idUrl)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                        if (eid > 0 && title.isNotBlank()) {
                            entries += EprintSummary(
                                eprintId = eid,
                                title = title,
                                authors = authors.toList(),
                                year = Regex("\\d{4}").find(updated)?.value.orEmpty(),
                                url = normalizeUrl(idUrl)
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }
        return entries
    }

    fun parseManageDepositsHtml(html: String): List<DepositItem> {
        val doc = Jsoup.parse(html, BASE_URL)
        val table = doc.selectFirst("table.ep_columns") ?: return emptyList()
        val results = mutableListOf<DepositItem>()
        table.select("tr").forEach { tr ->
            val cells = tr.select("td.ep_columns_cell")
            if (cells.isEmpty()) return@forEach
            val lastMod = tr.selectFirst("td.ep_columns_cell_lastmod")?.text()?.trim().orEmpty()
            val titleCell = tr.selectFirst("td.ep_columns_cell_title")
            val titleText = titleCell?.text()?.trim().orEmpty()
            val href = titleCell?.selectFirst("a[href]")?.attr("href").orEmpty()
            val eid = Regex("eprintid=(\\d+)|/id/eprint/(\\d+)").find(href)
                ?.let { it.groupValues[1].ifBlank { it.groupValues[2] }.toIntOrNull() }
                ?: 0
            val typeText = tr.selectFirst("td.ep_columns_cell_type")?.text()?.trim().orEmpty()
            val statusText = tr.selectFirst("td.ep_columns_cell_eprint_status")?.text()?.trim()
                ?: when {
                    tr.html().contains("cell_archive") -> "Live Archive"
                    tr.html().contains("cell_buffer") -> "Under Review"
                    tr.html().contains("cell_inbox") -> "Inbox"
                    tr.html().contains("cell_deletion") -> "Deletion"
                    else -> "Draft"
                }
            if (titleText.isNotBlank()) {
                results += DepositItem(
                    eprintId = eid,
                    title = unescapeClean(titleText),
                    itemType = typeText,
                    status = statusText,
                    lastModified = lastMod
                )
            }
        }
        return results
    }

    fun parseUserProfileHtml(html: String): UserProfile {
        val doc = Jsoup.parse(html, BASE_URL)
        val map = mutableMapOf<String, String>()
        doc.select("tr").forEach { tr ->
            val th = tr.selectFirst("th")?.text()?.trim()?.trimEnd(':') ?: return@forEach
            val td = tr.selectFirst("td")?.text()?.trim() ?: return@forEach
            if (th.isNotBlank() && td.isNotBlank()) map[th] = td
        }
        return UserProfile(
            username = map["Username"].orEmpty(),
            fullName = map["Name"].orEmpty(),
            email = map["Email address"].orEmpty(),
            userType = map["User Type"].orEmpty(),
            userIdNumber = map["User ID Number"].orEmpty()
        )
    }

    private fun parseHumanSizeToBytes(text: String): Long {
        val m = Regex("(\\d+(?:\\.\\d+)?)\\s*(kB|KB|MB|GB|B)", RegexOption.IGNORE_CASE).find(text)
            ?: return 0L
        val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
        return when (m.groupValues[2].uppercase()) {
            "GB" -> (num * 1024 * 1024 * 1024).toLong()
            "MB" -> (num * 1024 * 1024).toLong()
            "KB" -> (num * 1024).toLong()
            else -> num.toLong()
        }
    }
}
