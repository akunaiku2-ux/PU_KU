package com.example

import com.example.data.remote.RamaParsers
import com.example.domain.model.DocSecurity
import com.example.domain.model.ProgramCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RamaParsersTest {

    private fun readFixture(name: String): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("fixtures/$name")
            ?: error("Fixture not found: fixtures/$name")
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun `parseSingleEprintJson parses metadata and public vs restricted documents`() {
        val item = RamaParsers.parseSingleEprintJson(readFixture("eprint_single.json"))
        assertNotNull(item)
        item!!
        assertEquals(99001, item.eprintId)
        assertEquals("2026", item.year)
        assertEquals(listOf("Budi Santoso"), item.authors)
        assertEquals(listOf("Dr. Ahmad Fauzi"), item.advisors)
        assertEquals("Teknik Informatika", item.departmentName)
        assertEquals(2, item.documents.size)

        val publicDoc = item.documents[0]
        assertEquals(DocSecurity.PUBLIC, publicDoc.security)
        assertFalse(publicDoc.isRestricted)
        assertTrue(publicDoc.url.startsWith("https://"))

        val restrictedDoc = item.documents[1]
        assertEquals(DocSecurity.VALID_USER, restrictedDoc.security)
        assertTrue(restrictedDoc.isRestricted)
        assertEquals("02-Full-text.pdf", restrictedDoc.filename)
    }

    @Test
    fun `isMaxItemsLimitError detects 2026 view 2000 limit failure`() {
        val errHtml = readFixture("view_year_2026_limit.html")
        assertTrue(RamaParsers.isMaxItemsLimitError(errHtml))

        val normalHtml = readFixture("search_results_page.html")
        assertFalse(RamaParsers.isMaxItemsLimitError(normalHtml))
    }

    @Test
    fun `parseSearchResultsHtml extracts items total count and pagination`() {
        val page = RamaParsers.parseSearchResultsHtml(
            html = readFixture("search_results_page.html"),
            offset = 0,
            usedBypass2000 = true
        )
        assertTrue(page.usedBypass2000)
        assertEquals(3264, page.totalCount)
        assertEquals(1, page.startIndex)
        assertEquals(2, page.endIndex)
        assertTrue(page.hasNext)
        assertEquals(2, page.items.size)
        assertEquals(99001, page.items[0].eprintId)
        assertEquals("Santoso, Budi", page.items[0].authors.first())
        assertTrue(page.items[0].availabilityHint.contains("terbatas", ignoreCase = true))
    }

    @Test
    fun `parseDivisionLiveCounts extracts faculty and study program counts`() {
        val counts = RamaParsers.parseDivisionLiveCounts(readFixture("view_divisions.html"))
        assertEquals(3500, counts["FT/"])
        assertEquals(950, counts["Informatika/"])
        assertEquals(620, counts["Sipil/"])
    }

    @Test
    fun `parseYearsHtml sorts descending and skips legacy typo year 0024`() {
        val years = RamaParsers.parseYearsHtml(readFixture("view_years.html"))
        assertEquals(listOf("2026", "2025", "2023"), years.map { it.year })
        assertEquals(3264, years.first().count)
    }

    @Test
    fun `parseSubjectsHtml parses top-level and child subject nodes`() {
        val subjects = RamaParsers.parseSubjectsHtml(readFixture("view_subjects.html"))
        assertEquals(2, subjects.size)
        assertFalse(subjects[0].isChild)
        assertEquals("Q", subjects[0].code)
        assertTrue(subjects[1].isChild)
        assertEquals("QA", subjects[1].code)
    }

    @Test
    fun `parseCreatorsHtml includes A index and parses creator entries`() {
        val (letters, creators) = RamaParsers.parseCreatorsHtml(readFixture("view_creators.html"))
        assertEquals("A", letters.first().first)
        assertTrue(letters.any { it.first == "B" && it.second == "index.B.html" })
        assertEquals(2, creators.size)
        assertEquals("Santoso, Budi", creators[0].name)
        assertEquals(2, creators[0].count)
    }

    @Test
    fun `IRStats2 parsers extract top downloads and top authors`() {
        val eprints = RamaParsers.parseIrStatsEprintsHtml(readFixture("irstats_downloads.html"))
        assertEquals(2, eprints.size)
        assertEquals(1, eprints[0].rank)
        assertEquals(99001, eprints[0].eprintId)
        assertEquals(425, eprints[0].downloads)

        val authors = RamaParsers.parseIrStatsAuthorsHtml(readFixture("irstats_authors.html"))
        assertEquals(1, authors.size)
        assertEquals("Santoso, Budi", authors[0].name)
        assertEquals(425, authors[0].downloads)
    }

    @Test
    fun `OAI-PMH and Atom XML pull parsers parse records and resumptionToken`() {
        val (oaiRecords, token) = RamaParsers.parseOaiPmhRecordsXml(readFixture("oai_pmh_records.xml"))
        assertEquals("token_page_2", token)
        assertEquals(1, oaiRecords.size)
        assertEquals(99001, oaiRecords[0].eprintId)
        assertEquals("2026", oaiRecords[0].year)

        val atomEntries = RamaParsers.parseAtomFeedXml(readFixture("atom_feed.xml"))
        assertEquals(1, atomEntries.size)
        assertEquals(99005, atomEntries[0].eprintId)
        assertEquals("Pratama, Andi", atomEntries[0].authors.first())
    }

    @Test
    fun `sanitized Manage Deposits and User Profile HTML parse accurately`() {
        val deposits = RamaParsers.parseManageDepositsHtml(readFixture("manage_deposits_sanitized.html"))
        assertEquals(2, deposits.size)
        assertEquals(99001, deposits[0].eprintId)
        assertEquals("Live Archive", deposits[0].status)
        assertEquals("Under Review", deposits[1].status)

        val profile = RamaParsers.parseUserProfileHtml(readFixture("user_profile_sanitized.html"))
        assertEquals("contohuser", profile.username)
        assertEquals("Mahasiswa Contoh", profile.fullName)
        assertEquals("contoh@unimal.ac.id", profile.email)
        assertEquals("200170000", profile.userIdNumber)
    }

    @Test
    fun `ProgramCatalog contains 8 faculties and 47 study programs`() {
        val groups = ProgramCatalog.groupedByFaculty()
        assertEquals(8, groups.size)
        assertEquals(47, ProgramCatalog.programs.size)
        assertTrue(ProgramCatalog.programs.all { it.departmentFilterValue.startsWith("KODEPRODI") })
    }

    @Test
    fun `parseCreatorsHtml preserves active bold letter B and A in ep_toolbox_content`() {
        val html = """
            <html><body>
              <div class="ep_toolbox_content">
                <a href="index.A.html">A</a> |
                <b>B</b> |
                <a href="index.C.html">C</a>
              </div>
              <div class="ep_view_menu">
                <ul>
                  <li><a href="Bagus_Andi.html"><span class="person_name">Bagus, Andi</span></a> (3)</li>
                </ul>
              </div>
            </body></html>
        """.trimIndent()

        val (letters, authors) = RamaParsers.parseCreatorsHtml(html)
        assertEquals(listOf("A", "B", "C"), letters.map { it.first })
        assertEquals("index.B.html", letters[1].second)
        assertEquals(1, authors.size)
        assertEquals("Bagus, Andi", authors.first().name)
        assertEquals(3, authors.first().count)
    }

    @Test
    fun `parseItemHtml parses EPrint View table fallback without meta tags`() {
        val html = """
            <html><head><title>Preview Deposit - RAMA Unimal</title></head><body>
              <table>
                <tr><th>Title:</th><td>Analisis Sistem Pakar Diagnosa Penyakit Tanaman</td></tr>
                <tr><th>Creators:</th><td><span class="person_name">Sari, Dewi Kartika</span></td></tr>
                <tr><th>Abstract:</th><td>Penelitian ini merancang sistem pakar berbasis mobile untuk membantu petani.</td></tr>
                <tr><th>Date:</th><td>2026-04-12</td></tr>
                <tr><th>Keywords:</th><td>Sistem Pakar, Diagnosa, Mobile</td></tr>
                <tr><th>Item Type:</th><td>Thesis</td></tr>
                <tr><th>Divisions:</th><td>Fakultas Teknik > Teknik Informatika</td></tr>
                <tr><th>Documents:</th><td><a href="/id/eprint/99888/1/01-Cover.pdf">01-Cover.pdf</a> (150kB) Restricted to Registered users only</td></tr>
              </table>
            </body></html>
        """.trimIndent()

        val item = RamaParsers.parseItemHtml(html, 99888)
        assertEquals("Analisis Sistem Pakar Diagnosa Penyakit Tanaman", item.title)
        assertEquals(listOf("Sari, Dewi Kartika"), item.authors)
        assertEquals("2026", item.year)
        assertEquals(listOf("Sistem Pakar", "Diagnosa", "Mobile"), item.keywords)
        assertEquals("Teknik Informatika", item.departmentName)
        assertEquals(1, item.documents.size)
        assertTrue(item.documents.first().isRestricted)
    }

    @Test
    fun `search results ignore nonpositive eprint IDs`() {
        val html = """
            <table>
              <tr class="ep_search_result"><td><a href="/id/eprint/0/">Invalid result</a></td></tr>
              <tr class="ep_search_result"><td><a href="/id/eprint/99002/">Valid result</a></td></tr>
            </table>
        """.trimIndent()

        val page = RamaParsers.parseSearchResultsHtml(html)

        assertEquals(listOf(99002), page.items.map { it.eprintId })
    }

    @Test
    fun `JSON parser rejects invalid eprint IDs and assigns unique document IDs`() {
        val item = RamaParsers.parseSingleEprintJson(
            """{"eprintid":99002,"documents":[{"docid":0,"pos":1,"main":"a b#1.pdf"},{"docid":1,"pos":2,"main":"second.pdf"}]}"""
        )

        assertNotNull(item)
        assertEquals(listOf(1, 2), item!!.documents.map { it.docId })
        assertTrue(item.documents[0].url.endsWith("/a%20b%231.pdf"))
        assertEquals(null, RamaParsers.parseSingleEprintJson("""{"eprintid":0,"title":"Invalid"}"""))
    }

    @Test
    fun `parseSearchResultsHtml handles comma-formatted numbers cleanly`() {
        val html = """
            <html><body>
              <div class="ep_search_results">
                Displaying results <span class="ep_search_number">1</span> to
                <span class="ep_search_number">20</span> of
                <span class="ep_search_number">4,995</span>.
                <table>
                  <tr class="ep_search_result">
                    <td>1.</td>
                    <td><span class="person_name">Hidayat, Rahmat</span> (2025)
                      <a href="https://rama.unimal.ac.id/id/eprint/55123/">Rancang Bangun Aplikasi Perpustakaan</a>
                      S1 thesis, Fakultas Teknik.
                    </td>
                  </tr>
                </table>
              </div>
            </body></html>
        """.trimIndent()

        val page = RamaParsers.parseSearchResultsHtml(html, offset = 0, usedBypass2000 = false)
        assertEquals(4995, page.totalCount)
        assertEquals(1, page.startIndex)
        assertEquals(20, page.endIndex)
        assertTrue(page.hasNext)
        assertEquals(1, page.items.size)
        assertEquals(55123, page.items.first().eprintId)
    }
}
