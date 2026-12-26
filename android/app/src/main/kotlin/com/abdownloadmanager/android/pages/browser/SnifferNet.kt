package com.abdownloadmanager.android.pages.browser

import android.webkit.CookieManager
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Small blocking requests used by the sniffer. Call from Dispatchers.IO. */
object SnifferNet {
    private const val MAX_TEXT_BYTES = 2 * 1024 * 1024

    /**
     * Follows redirects by hand so cookies are taken per host from the browser
     * and credentials never travel to a different host.
     */
    private fun <T> request(
        url: String,
        method: String,
        headers: Map<String, String>,
        read: (HttpURLConnection, finalUrl: String) -> T,
    ): T? = runCatching {
        var current = url
        repeat(6) {
            val connection = URL(current).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.requestMethod = method
                val sameHost = URI(url).host.equals(URI(current).host, true)
                headers.forEach { (key, value) ->
                    val isCredential = key.equals("Authorization", true)
                    if (!key.equals("Cookie", true) && (sameHost || !isCredential)) {
                        connection.setRequestProperty(key, value)
                    }
                }
                CookieManager.getInstance().getCookie(current)
                    ?.let { connection.setRequestProperty("Cookie", it) }
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: return@runCatching null
                    current = URI(current).resolve(location).toString()
                } else {
                    return@runCatching if (code in 200..299) read(connection, current) else null
                }
            } finally {
                connection.disconnect()
            }
        }
        null
    }.getOrNull()

    fun probe(url: String, headers: Map<String, String>, page: String?): DetectedLink? =
        request(url, "HEAD", headers) { connection, finalUrl ->
            val disposition = connection.getHeaderField("Content-Disposition")
            val kind = LinkSniffer.classifyByResponse(connection.contentType, disposition, finalUrl)
                ?: return@request null
            DetectedLink(
                url = url,
                kind = kind,
                headers = headers,
                page = page,
                name = LinkSniffer.dispositionName(disposition) ?: LinkSniffer.fileName(finalUrl),
                size = connection.contentLengthLong.takeIf { it > 0 },
            )
        }

    /** Returns the body and the address it finally came from. */
    fun fetchText(url: String, headers: Map<String, String>): Pair<String, String>? =
        request(url, "GET", headers) { connection, finalUrl ->
            val bytes = connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (out.size() <= MAX_TEXT_BYTES) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
            if (bytes.size > MAX_TEXT_BYTES) null else bytes.decodeToString() to finalUrl
        }
}
