package com.abdownloadmanager.android.pages.browser

import java.net.URI

/** Pure logic that decides whether a URL seen by the browser is a downloadable file. */

enum class MediaKind { VIDEO, AUDIO, STREAM, APK, ARCHIVE, DOCUMENT, IMAGE, OTHER }

data class DetectedLink(
    val url: String,
    val kind: MediaKind,
    val headers: Map<String, String> = emptyMap(),
    val page: String? = null,
    val name: String = LinkSniffer.fileName(url),
    val size: Long? = null,
)

data class HlsVariant(val url: String, val label: String)

object LinkSniffer {
    private val extensions: Map<String, MediaKind> = buildMap {
        fun add(kind: MediaKind, list: String) = list.split(' ').forEach { put(it, kind) }
        add(MediaKind.VIDEO, "mp4 mkv webm avi mov flv 3gp m4v wmv mpg mpeg ogv")
        add(MediaKind.AUDIO, "mp3 m4a aac flac wav ogg opus wma amr")
        add(MediaKind.STREAM, "m3u8")
        add(MediaKind.APK, "apk apks xapk apkm aab")
        add(MediaKind.ARCHIVE, "zip rar 7z tar gz bz2 xz zst tgz iso img obb")
        add(MediaKind.DOCUMENT, "pdf doc docx xls xlsx ppt pptx odt epub mobi azw3 csv srt vtt")
        add(MediaKind.IMAGE, "jpg jpeg png gif webp bmp heic")
        add(MediaKind.OTHER, "exe msi dmg deb rpm appimage torrent bin")
    }

    // page assets and stream segments: never worth offering or probing
    private val ignoredExtensions =
        ("js mjs css html htm json xml woff woff2 ttf otf eot svg ico map ts m4s m4f wasm php_asset")
            .split(' ').toSet()

    private val probeHints =
        listOf("download", "video", "audio", "media", "stream", "playback", "attachment", "file", "get")

    fun extensionOf(url: String): String? {
        val path = runCatching { URI(url.substringBefore('#').substringBefore('?')).path }.getOrNull()
            ?: url.substringBefore('#').substringBefore('?')
        val last = path.substringAfterLast('/')
        return last.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() && it.length <= 8 }
    }

    fun fileName(url: String): String {
        val path = url.substringBefore('#').substringBefore('?').trimEnd('/')
        val raw = path.substringAfterLast('/')
        return runCatching { java.net.URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }
            .getOrDefault(raw)
            .ifBlank { "download" }
    }

    fun isHttp(url: String) = url.startsWith("http://", true) || url.startsWith("https://", true)

    // YouTube serves signed, separate audio/video chunks: offering them would save broken files
    private fun isUnsupportedHost(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase()
            ?: url.substringAfter("://").substringBefore('/').lowercase()
        return host == "googlevideo.com" || host.endsWith(".googlevideo.com")
    }

    fun isOfferable(url: String) = isHttp(url) && !isUnsupportedHost(url)

    fun classifyByUrl(url: String): MediaKind? {
        if (!isOfferable(url)) return null
        return extensions[extensionOf(url)]
    }

    fun classifyByResponse(contentType: String?, contentDisposition: String?, url: String): MediaKind? {
        if (!isHttp(url) || isUnsupportedHost(url)) return null
        val type = contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val attachment = contentDisposition?.trim()?.startsWith("attachment", true) == true
        val fromName = dispositionName(contentDisposition)?.substringAfterLast('.', "")?.lowercase()
        return when {
            "mpegurl" in type -> MediaKind.STREAM
            type == "video/mp2t" || type == "video/iso.segment" -> null
            type.startsWith("video/") -> MediaKind.VIDEO
            type.startsWith("audio/") -> MediaKind.AUDIO
            type == "application/vnd.android.package-archive" -> MediaKind.APK
            type == "application/pdf" -> MediaKind.DOCUMENT
            type in setOf("application/zip", "application/x-rar-compressed", "application/x-7z-compressed") ->
                MediaKind.ARCHIVE
            attachment -> extensions[fromName] ?: MediaKind.OTHER
            type == "application/octet-stream" || type == "application/force-download" ->
                extensions[fromName] ?: classifyByUrl(url) ?: MediaKind.OTHER
            else -> null
        }
    }

    fun dispositionName(contentDisposition: String?): String? {
        if (contentDisposition == null) return null
        val extended = Regex("""filename\*\s*=\s*[^']*'[^']*'([^;]+)""", RegexOption.IGNORE_CASE)
            .find(contentDisposition)?.groupValues?.get(1)
        if (extended != null) return fileName("/" + extended.trim().replace("/", "_"))
        return Regex("""filename\s*=\s*"?([^";]+)""", RegexOption.IGNORE_CASE)
            .find(contentDisposition)?.groupValues?.get(1)?.trim()
    }

    /** Is it worth asking the server what this extension-less URL actually is? */
    fun isProbeWorthy(url: String, requestHeaders: Map<String, String>): Boolean {
        if (!isHttp(url) || isUnsupportedHost(url)) return false
        val ext = extensionOf(url)
        if (ext != null && (ext in ignoredExtensions || ext in extensions)) return false
        val headers = requestHeaders.mapKeys { it.key.lowercase() }
        val accept = headers["accept"].orEmpty()
        if (accept.startsWith("text/") || accept.startsWith("image/")) return false
        if ("range" in headers || accept.startsWith("video/") || accept.startsWith("audio/")) return true
        val afterHost = url.substringAfter("://").substringAfter('/', "").lowercase()
        return probeHints.any { it in afterHost }
    }

    /** Headers that belonged to the page's own request and would corrupt or truncate a download. */
    fun cleanHeaders(headers: Map<String, String>): Map<String, String> {
        val drop = setOf("range", "if-range", "if-none-match", "if-modified-since", "accept-encoding")
        return headers.filterKeys { it.lowercase() !in drop }
    }

    /** Quality choices of an HLS master playlist. Empty for a plain media playlist. */
    fun parseHlsVariants(playlistUrl: String, text: String): List<HlsVariant> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val base = runCatching { URI(playlistUrl) }.getOrNull()
        return lines.mapIndexedNotNull { index, line ->
            if (!line.startsWith("#EXT-X-STREAM-INF:")) return@mapIndexedNotNull null
            val target = lines.drop(index + 1).firstOrNull { !it.startsWith("#") }
                ?: return@mapIndexedNotNull null
            val url = runCatching { base!!.resolve(target).toString() }.getOrDefault(target)
            val height = Regex("""RESOLUTION=\d+x(\d+)""").find(line)?.groupValues?.get(1)
            val bandwidth = Regex("""[:,]BANDWIDTH=(\d+)""").find(line)?.groupValues?.get(1)?.toLongOrNull()
            val label = listOfNotNull(
                height?.let { "${it}p" },
                bandwidth?.let { "${it / 1000} kbps" },
            ).joinToString(" · ").ifEmpty { "Variant" }
            HlsVariant(url, label)
        }.distinctBy { it.url }
    }
}
