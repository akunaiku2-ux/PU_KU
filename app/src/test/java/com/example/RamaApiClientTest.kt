package com.example

import com.example.data.auth.AuthState
import com.example.data.auth.CredentialStore
import com.example.data.remote.AuthRequiredException
import com.example.data.remote.RamaApiClient
import com.example.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RamaApiClientTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun client() = RamaApiClient(object : CredentialStore {
        override val authState: StateFlow<AuthState> = MutableStateFlow(AuthState.Guest)
        override fun getBasicAuthHeader(): String? = null
        override fun saveCredentials(username: String, password: String, profile: UserProfile?) = Unit
        override fun updateProfile(profile: UserProfile) = Unit
        override fun clear() = Unit
    })

    private val validPdf = (
        "%PDF-1.7\n%${"x".repeat(20_000)}\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF\n"
    ).toByteArray(Charsets.US_ASCII)

    @Test
    fun `download streams valid PDF and reports progress`() {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/pdf")
                    .setBody(Buffer().write(validPdf))
            )
            val target = File(tempFolder.root, "sample.pdf").apply { writeText("stale file") }
            val progress = mutableListOf<com.example.data.remote.DownloadProgress>()
            val api = client()

            val result = kotlinx.coroutines.runBlocking {
                api.downloadPdfToFile(server.url("/sample.pdf").toString(), target) {
                    progress += it
                }
            }

            assertEquals(target, result)
            assertArrayEquals(validPdf, target.readBytes())
            assertTrue(kotlinx.coroutines.runBlocking { api.hasPdfHeader(target) })
            assertTrue(progress.size > 1)
            assertEquals(1f, progress.last().fraction, 0f)
            assertTrue(tempFolder.root.listFiles().orEmpty().none { it.name.endsWith(".part") })
        }
    }

    @Test
    fun `concurrent downloads to the same target publish only complete PDFs`() {
        MockWebServer().use { server ->
            val alternatePdf = "%PDF-1.7\n2 0 obj\n<< /Type /Page >>\nendobj\n%%EOF\n".toByteArray()
            server.enqueue(MockResponse().setBody(Buffer().write(validPdf)))
            server.enqueue(MockResponse().setBody(Buffer().write(alternatePdf)))
            val target = File(tempFolder.root, "shared.pdf")
            val api = client()
            val url = server.url("/shared.pdf").toString()

            val results = kotlinx.coroutines.runBlocking {
                listOf(
                    async(Dispatchers.IO) { api.downloadPdfToFile(url, target) },
                    async(Dispatchers.IO) { api.downloadPdfToFile(url, target) }
                ).awaitAll()
            }

            assertEquals(2, results.size)
            assertTrue(target.readBytes().contentEquals(validPdf) || target.readBytes().contentEquals(alternatePdf))
            assertTrue(tempFolder.root.listFiles().orEmpty().none { it.name.endsWith(".part") })
        }
    }

    @Test
    fun `HTML login response does not replace an existing good PDF`() {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "text/html; charset=utf-8")
                    .setBody("<html><body>Silakan login untuk mengakses dokumen</body></html>")
            )
            val target = File(tempFolder.root, "existing.pdf").apply { writeBytes(validPdf) }

            val error = runCatching {
                kotlinx.coroutines.runBlocking {
                    client().downloadPdfToFile(server.url("/restricted.pdf").toString(), target)
                }
            }.exceptionOrNull()

            assertTrue(error is AuthRequiredException)
            assertArrayEquals(validPdf, target.readBytes())
            assertTrue(tempFolder.root.listFiles().orEmpty().none { it.name.endsWith(".part") })
        }
    }

    @Test
    fun `non-PDF response is rejected and no partial target is left behind`() {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/octet-stream")
                    .setBody("not a PDF")
            )
            val target = File(tempFolder.root, "invalid.pdf")
            val corruptCache = File(tempFolder.root, "old-login-page.pdf").apply { writeText("<html>login</html>") }
            val api = client()
            assertFalse(kotlinx.coroutines.runBlocking { api.hasPdfHeader(corruptCache) })

            val error = runCatching {
                kotlinx.coroutines.runBlocking {
                    api.downloadPdfToFile(server.url("/invalid.pdf").toString(), target)
                }
            }.exceptionOrNull()

            assertTrue(error is IOException)
            assertFalse(target.exists())
            assertTrue(tempFolder.root.listFiles().orEmpty().none { it.name.endsWith(".part") })
        }
    }
}
