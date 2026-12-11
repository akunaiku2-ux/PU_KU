package com.example.data.remote

import android.system.ErrnoException
import android.system.Os
import android.util.Base64
import com.example.data.auth.CredentialStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Singleton

class AuthRequiredException(message: String = "Silakan login akun RAMA Unimal untuk mengakses berkas ini.") :
    IOException(message)

class AuthHeaderInterceptor(
    private val credentialStore: CredentialStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val header = credentialStore.getBasicAuthHeader()
        val req = if (!header.isNullOrBlank() &&
            original.url.isHttps &&
            original.url.host.equals(RamaApiClient.BASE_HOST, ignoreCase = true) &&
            original.header("Authorization") == null
        ) {
            original.newBuilder()
                .header("Authorization", header)
                .build()
        } else {
            original
        }
        return chain.proceed(req)
    }
}

/**
 * Transparently handles HTTP 401 Basic Auth challenges by re-supplying encrypted credentials
 * from Android Keystore (max 1 retry per request to prevent loops).
 */
class AutoReloginAuthenticator(
    private val credentialStore: CredentialStore
) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        // Never re-send credentials after a cross-host or insecure redirect.
        if (!request.url.isHttps || !request.url.host.equals(RamaApiClient.BASE_HOST, ignoreCase = true)) {
            return null
        }
        if (responseCount(response) >= 2) return null
        val freshHeader = credentialStore.getBasicAuthHeader() ?: return null
        if (request.header("Authorization") == freshHeader) return null
        return request.newBuilder()
            .header("Authorization", freshHeader)
            .build()
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }
}

class PersistentMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val existing = store.getOrPut(url.host) { mutableListOf() }
        synchronized(existing) {
            val names = cookies.map { it.name }.toSet()
            existing.removeAll { it.name in names }
            existing.addAll(cookies.filter { it.expiresAt > System.currentTimeMillis() })
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val list = store[url.host] ?: return emptyList()
        val now = System.currentTimeMillis()
        synchronized(list) {
            list.removeAll { it.expiresAt <= now }
            return list.filter { it.matches(url) }
        }
    }

    fun clear() = store.clear()
}

data class DownloadProgress(
    val bytesRead: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else -1f
}

@Singleton
class RamaApiClient @Inject constructor(
    private val credentialStore: CredentialStore
) {
    val cookieJar = PersistentMemoryCookieJar()
    // A bounded stripe set serializes same-target downloads without retaining one Mutex per PDF.
    private val downloadLocks = Array(DOWNLOAD_LOCK_STRIPES) { Mutex() }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor(AuthHeaderInterceptor(credentialStore))
        .authenticator(AutoReloginAuthenticator(credentialStore))
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun getText(url: String, customBasicAuth: String? = null): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
        val request = builder.build()
        val authenticatedRequest = if (!customBasicAuth.isNullOrBlank() &&
            request.url.isHttps && request.url.host.equals(BASE_HOST, ignoreCase = true)
        ) {
            request.newBuilder().header("Authorization", customBasicAuth).build()
        } else {
            request
        }
        okHttpClient.newCall(authenticatedRequest).execute().use { resp ->
            if (resp.code == 401) throw AuthRequiredException()
            if (!resp.isSuccessful) throw IOException("Server RAMA merespons HTTP ${resp.code}")
            resp.body?.string() ?: throw IOException("Respons kosong dari server")
        }
    }

    suspend fun verifyCredentialsAndFetchProfileHtml(username: String, password: String): String =
        withContext(Dispatchers.IO) {
            val header = "Basic " + Base64.encodeToString(
                "${username.trim()}:$password".toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            // Read-Only GET verification against User::View
            getText("$BASE_URL/cgi/users/home?screen=User::View", customBasicAuth = header)
        }

    /** Reads only the header window to decide whether a cached file is safe to reuse. */
    suspend fun hasPdfHeader(file: File): Boolean = withContext(Dispatchers.IO) {
        if (!file.isFile) return@withContext false
        runCatching {
            file.inputStream().buffered().use { input ->
                val prefix = ByteArray(PDF_HEADER_SCAN_BYTES)
                val count = readPdfPrefix(input, prefix)
                count > 0 && containsPdfHeader(prefix, count)
            }
        }.getOrDefault(false)
    }

    /**
     * Streams and validates a PDF before atomically publishing it at [targetFile]. Downloads to the
     * same destination are serialized so a double tap cannot corrupt the target or its temp file.
     */
    suspend fun downloadPdfToFile(
        url: String,
        targetFile: File,
        onProgress: (DownloadProgress) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val targetPath = targetFile.absolutePath
        val lock = downloadLocks[(targetPath.hashCode() and Int.MAX_VALUE) % downloadLocks.size]
        lock.withLock {
            val parent = targetFile.parentFile
                ?: throw IOException("Lokasi penyimpanan PDF tidak valid.")
            if (!parent.exists() && !parent.mkdirs() && !parent.isDirectory) {
                throw IOException("Tidak dapat membuat folder penyimpanan PDF.")
            }
            val tempFile = File(parent, "${targetFile.name}.${UUID.randomUUID()}.part")

            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    if (resp.code == 401) throw AuthRequiredException()
                    if (!resp.isSuccessful) throw IOException("Gagal mengunduh PDF (HTTP ${resp.code})")

                    val body = resp.body ?: throw IOException("Berkas PDF kosong")
                    val contentType = resp.header("Content-Type").orEmpty()
                    val total = body.contentLength()

                    body.byteStream().use { input ->
                        val prefix = ByteArray(PDF_HEADER_SCAN_BYTES)
                        val prefixSize = readPdfPrefix(input, prefix)
                        if (prefixSize == 0) throw IOException("Berkas PDF tidak memiliki data")
                        if (!containsPdfHeader(prefix, prefixSize)) {
                            val preview = String(prefix, 0, prefixSize, Charsets.ISO_8859_1)
                            if (looksLikeLoginOrHtml(preview, contentType)) {
                                throw AuthRequiredException("Akses berkas memerlukan login akun RAMA Unimal.")
                            }
                            throw IOException("Server RAMA tidak mengirim berkas PDF yang valid.")
                        }

                        FileOutputStream(tempFile).use { output ->
                            val partLock = output.channel.lock()
                            try {
                                output.write(prefix, 0, prefixSize)
                                var readSoFar = prefixSize.toLong()
                                onProgress(DownloadProgress(readSoFar, total))

                                val buffer = ByteArray(8192)
                                while (true) {
                                    val n = input.read(buffer)
                                    if (n == -1) break
                                    output.write(buffer, 0, n)
                                    readSoFar += n
                                    onProgress(DownloadProgress(readSoFar, total))
                                }
                                output.flush()
                                output.fd.sync()
                            } finally {
                                partLock.release()
                            }
                        }
                    }
                }

                publishDownloadedPdf(tempFile, targetFile)
                targetFile
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    private fun publishDownloadedPdf(tempFile: File, targetFile: File) {
        if (!tempFile.exists() || tempFile.length() == 0L) {
            throw IOException("PDF gagal disimpan ke penyimpanan perangkat.")
        }

        // POSIX rename atomically replaces the destination. The temp is deliberately created beside
        // the target so both paths are on the same filesystem; minSdk 24 supports android.system.Os.
        var renameFailure: Exception? = null
        try {
            Os.rename(tempFile.absolutePath, targetFile.absolutePath)
        } catch (error: ErrnoException) {
            renameFailure = error
        } catch (error: SecurityException) {
            renameFailure = error
        }

        // Some JVM filesystem shims report Os.rename success without moving the file. If the source
        // remains, retry via same-filesystem File.renameTo; never delete the current target first.
        if (tempFile.exists() && !tempFile.renameTo(targetFile)) {
            throw IOException("Tidak dapat menyimpan PDF secara aman.", renameFailure)
        }
        if (tempFile.exists() || !targetFile.isFile || targetFile.length() == 0L) {
            throw IOException("PDF gagal disimpan ke penyimpanan perangkat.", renameFailure)
        }
        targetFile.setLastModified(System.currentTimeMillis())
    }

    private fun readPdfPrefix(input: InputStream, buffer: ByteArray): Int {
        var count = 0
        while (count < buffer.size) {
            val read = input.read(buffer, count, buffer.size - count)
            if (read < 0) break
            if (read == 0) continue
            count += read
            if (containsPdfHeader(buffer, count)) break
        }
        return count
    }

    private fun containsPdfHeader(bytes: ByteArray, length: Int): Boolean {
        if (length < PDF_MAGIC.size) return false
        for (start in 0..(length - PDF_MAGIC.size)) {
            var matches = true
            for (i in PDF_MAGIC.indices) {
                if (bytes[start + i] != PDF_MAGIC[i]) {
                    matches = false
                    break
                }
            }
            if (matches) return true
        }
        return false
    }

    private fun looksLikeLoginOrHtml(preview: String, contentType: String): Boolean {
        val normalized = preview.trimStart('\uFEFF', ' ', '\t', '\r', '\n').lowercase(Locale.ROOT)
        return contentType.contains("text/html", ignoreCase = true) ||
            normalized.contains("<html") ||
            normalized.startsWith("<!doctype html") ||
            normalized.contains("unauthorized") ||
            normalized.contains("please log in")
    }

    companion object {
        const val BASE_HOST = "rama.unimal.ac.id"
        const val BASE_URL = "https://$BASE_HOST"
        private const val DOWNLOAD_LOCK_STRIPES = 32
        private const val PDF_HEADER_SCAN_BYTES = 1024
        private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)
        private const val USER_AGENT = "RAMA-Unimal-Android/1.0"

        fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
    }
}
