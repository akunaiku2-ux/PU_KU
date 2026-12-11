package com.example

import com.example.data.auth.AuthState
import com.example.data.auth.CredentialStore
import com.example.data.local.PdfCacheEviction
import com.example.data.remote.AuthHeaderInterceptor
import com.example.data.remote.AutoReloginAuthenticator
import com.example.domain.CitationFormatter
import com.example.domain.model.CitationFormat
import com.example.domain.model.EprintItem
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream

class CitationAndNetworkTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val sampleItem = EprintItem(
        eprintId = 99001,
        title = "Implementasi Sistem Informasi Akademik Terpadu",
        authors = listOf("Budi Santoso"),
        year = "2026",
        thesisType = "S1",
        departmentName = "Teknik Informatika",
        keywords = listOf("Android", "Repositori"),
        uri = "https://rama.unimal.ac.id/id/eprint/99001/"
    )

    @Test
    fun `CitationFormatter produces valid APA, IEEE, BibTeX, and RIS outputs`() {
        val apa = CitationFormatter.format(sampleItem, CitationFormat.APA)
        assertTrue(apa.contains("Santoso, B. (2026)."))
        assertTrue(apa.contains("RAMA Universitas Malikussaleh"))

        val ieee = CitationFormatter.format(sampleItem, CitationFormat.IEEE)
        assertTrue(ieee.contains("B. Santoso, \"Implementasi Sistem Informasi Akademik Terpadu,\""))
        assertTrue(ieee.contains("2026."))

        val bib = CitationFormatter.format(sampleItem, CitationFormat.BIBTEX)
        assertTrue(bib.startsWith("@mastersthesis{rama_unimal_99001,"))
        assertTrue(bib.contains("author = {Budi Santoso},"))

        val ris = CitationFormatter.format(sampleItem, CitationFormat.RIS)
        assertTrue(ris.contains("TY  - THES"))
        assertTrue(ris.contains("AU  - Budi Santoso"))
        assertTrue(ris.contains("KW  - Android"))
        assertTrue(ris.trimEnd().endsWith("ER  -"))
    }

    @Test
    fun `AutoReloginAuthenticator retries once with fresh Basic auth header and stops loop`() {
        val fakeStore = object : CredentialStore {
            override val authState: StateFlow<AuthState> = MutableStateFlow(AuthState.Guest)
            override fun getBasicAuthHeader(): String = "Basic Y29udG9oOnBhc3M="
            override fun saveCredentials(username: String, password: String, profile: UserProfile?) {}
            override fun updateProfile(profile: UserProfile) {}
            override fun clear() {}
        }
        val authenticator = AutoReloginAuthenticator(fakeStore)

        val initialReq = Request.Builder().url("https://rama.unimal.ac.id/id/eprint/1/full.pdf").build()
        val resp401 = Response.Builder()
            .request(initialReq)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()

        val retried = authenticator.authenticate(null, resp401)
        assertNotNull(retried)
        assertEquals("Basic Y29udG9oOnBhc3M=", retried!!.header("Authorization"))

        // Second consecutive 401 with same header must stop retrying
        val second401 = Response.Builder()
            .request(retried)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .priorResponse(resp401)
            .build()

        assertNull(authenticator.authenticate(null, second401))
    }

    @Test
    fun `Basic auth is never attached or retried for a non-RAMA host or insecure URL`() {
        val fakeStore = object : CredentialStore {
            override val authState: StateFlow<AuthState> = MutableStateFlow(AuthState.Authenticated(
                UserProfile("contoh", "Contoh", "", "user")
            ))
            override fun getBasicAuthHeader(): String = "Basic Y29udG9oOnBhc3M="
            override fun saveCredentials(username: String, password: String, profile: UserProfile?) {}
            override fun updateProfile(profile: UserProfile) {}
            override fun clear() {}
        }

        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("ok"))
            OkHttpClient.Builder()
                .addInterceptor(AuthHeaderInterceptor(fakeStore))
                .build()
                .newCall(Request.Builder().url(server.url("/public")).build())
                .execute()
                .use { assertEquals(200, it.code) }
            assertNull(server.takeRequest().getHeader("Authorization"))
        }

        val authenticator = AutoReloginAuthenticator(fakeStore)
        listOf(
            "https://example.com/private.pdf",
            "http://rama.unimal.ac.id/private.pdf"
        ).forEach { url ->
            val request = Request.Builder().url(url).build()
            val response = Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .build()
            assertNull("Credentials must not be forwarded to $url", authenticator.authenticate(null, response))
        }
    }

    @Test
    fun `PdfCacheEviction evicts oldest temp files while leaving offline vault untouched`() {
        val tempDir = tempFolder.newFolder("pdf_cache")
        val offlineDir = tempFolder.newFolder("pdfs")

        val oldFile = File(tempDir, "old.pdf").apply {
            writeBytes(ByteArray(600))
            setLastModified(1_000L)
        }
        val newerFile = File(tempDir, "newer.pdf").apply {
            writeBytes(ByteArray(600))
            setLastModified(2_000L)
        }
        val pinnedOffline = File(offlineDir, "pinned.pdf").apply {
            writeBytes(ByteArray(1024))
        }

        val removed = PdfCacheEviction.evictToLimit(tempDir, maxBytes = 700L)
        assertEquals(1, removed)
        assertFalse(oldFile.exists())
        assertTrue(newerFile.exists())
        assertTrue(pinnedOffline.exists())
    }

    @Test
    fun `PdfCacheEviction does not remove an active download temp file`() {
        val tempDir = tempFolder.newFolder("pdf_cache_active_download")
        val cachedPdf = File(tempDir, "cached.pdf").apply {
            writeBytes(ByteArray(400))
            setLastModified(1_000L)
        }
        val activePart = File(tempDir, "incoming.pdf.123.part").apply {
            writeBytes(ByteArray(900))
        }

        val removed = PdfCacheEviction.evictToLimit(tempDir, maxBytes = 200L)

        assertEquals(1, removed)
        assertFalse(cachedPdf.exists())
        assertTrue(activePart.exists())
    }

    @Test
    fun `PdfCacheEviction preserves a stale but locked active download part`() {
        val tempDir = tempFolder.newFolder("pdf_cache_locked_part")
        val cachedPdf = File(tempDir, "cached.pdf").apply {
            writeBytes(ByteArray(400))
            setLastModified(1_000L)
        }
        val activePart = File(tempDir, "incoming.pdf.123.part").apply {
            writeBytes(ByteArray(900))
            setLastModified(1_000L)
        }

        FileOutputStream(activePart, true).use { output ->
            val lock = output.channel.lock()
            try {
                val removed = PdfCacheEviction.evictToLimit(tempDir, maxBytes = 200L)
                assertEquals(1, removed)
                assertFalse(cachedPdf.exists())
                assertTrue(activePart.exists())
            } finally {
                lock.release()
            }
        }
    }

    @Test
    fun `PdfCacheEviction preserves the PDF currently being opened even when it exceeds the cap`() {
        val tempDir = tempFolder.newFolder("pdf_cache_preserve")
        val oldFile = File(tempDir, "old.pdf").apply {
            writeBytes(ByteArray(400))
            setLastModified(1_000L)
        }
        val currentPdf = File(tempDir, "current.pdf").apply {
            writeBytes(ByteArray(900))
            setLastModified(2_000L)
        }

        val removed = PdfCacheEviction.evictToLimit(tempDir, maxBytes = 700L, preserve = currentPdf)

        assertEquals(1, removed)
        assertFalse(oldFile.exists())
        assertTrue(currentPdf.exists())
    }
}
