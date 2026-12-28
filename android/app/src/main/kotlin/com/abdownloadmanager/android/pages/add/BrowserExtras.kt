package com.abdownloadmanager.android.pages.add

import android.content.Intent
import android.os.Bundle
import com.abdownloadmanager.shared.pages.adddownload.AddDownloadCredentialsInUiProps
import ir.amirab.downloader.downloaditem.http.HttpDownloadCredentials

/**
 * Browsers hand a download over with the page address, cookies and user agent in intent extras.
 * There is no standard, so the names that common download managers accept are all read.
 */
class BrowserExtras(val headers: Map<String, String>) {
    val referer get() = headers["Referer"]

    fun applyTo(props: AddDownloadCredentialsInUiProps): AddDownloadCredentialsInUiProps {
        val credentials = props.credentials as? HttpDownloadCredentials ?: return props
        if (headers.isEmpty()) return props
        // what came with the link itself wins over the extras
        val own = credentials.headers.orEmpty()
        val added = headers.filterKeys { name -> own.keys.none { it.equals(name, true) } }
        return props.copy(
            credentials = credentials.copy(
                headers = own + added,
                downloadPage = credentials.downloadPage?.takeIf { it.isNotBlank() } ?: referer,
            )
        )
    }

    companion object {
        private val headerBundles = listOf(
            "headers", "extra_headers",
            "com.android.browser.headers", "android.media.intent.extra.HTTP_HEADERS",
        )

        fun from(intent: Intent): BrowserExtras {
            val extras = intent.extras ?: return BrowserExtras(emptyMap())
            val values = extras.keySet().associate {
                @Suppress("DEPRECATION")
                it.lowercase() to extras.get(it)
            }
            val result = mutableMapOf<String, String>()

            fun put(name: String, value: Any?) {
                val text = value?.toString()?.trim().orEmpty()
                if (text.isEmpty() || '\n' in text || '\r' in text) return
                val header = when (name.trim().lowercase()) {
                    "referer", "referrer" -> "Referer"
                    "cookie", "cookies" -> "Cookie"
                    "user-agent", "useragent" -> "User-Agent"
                    else -> return
                }
                if (header == "Referer" && !text.startsWith("http", true)) return
                result.putIfAbsent(header, text)
            }

            for (name in listOf("referer", "referrer", "cookie", "cookies", "user-agent", "useragent")) {
                put(name, values["extra_$name"])
                put(name, values[name])
            }
            put("referer", values["android.intent.extra.referrer"])
            for (key in headerBundles) {
                when (val value = values[key.lowercase()]) {
                    is Bundle -> value.keySet().forEach { put(it, value.getString(it)) }
                    is Map<*, *> -> value.forEach { (k, v) -> put(k.toString(), v) }
                    is Array<*> -> value.forEach { put(it.toString().substringBefore(':'), it.toString().substringAfter(':')) }
                    is String -> value.lines().forEach { put(it.substringBefore(':'), it.substringAfter(':')) }
                }
            }
            return BrowserExtras(result)
        }
    }
}
