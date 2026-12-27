package ir.amirab.downloader.downloaditem.hls

import io.lindstrom.m3u8.model.MediaPlaylist
import io.lindstrom.m3u8.parser.MediaPlaylistParser
import io.lindstrom.m3u8.parser.ParsingMode
import ir.amirab.downloader.connection.Connection
import ir.amirab.downloader.connection.IResponseInfo
import ir.amirab.downloader.connection.response.HttpResponseInfo
import ir.amirab.downloader.connection.response.expectSuccess
import okio.buffer
import java.io.IOException

data class HLSResponseInfo(
    val httpResponseInfo: HttpResponseInfo,
    val hlsManifest: MediaPlaylist
) : IResponseInfo {
    val name: String?
        get() = httpResponseInfo.fileName
    val duration = hlsManifest.mediaSegments()
        .sumOf { it.duration() }
        .takeIf { it > 0 }

    override val isSuccessFul: Boolean
        get() = httpResponseInfo.isSuccessFul
    override val requiresAuth: Boolean
        get() = httpResponseInfo.requireBasicAuth
    override val requireBasicAuth: Boolean
        get() = httpResponseInfo.requireBasicAuth
    override val isWebPage: Boolean
        get() = httpResponseInfo.isWebPage
    override val resumeSupport: Boolean
        get() = true
    override val unsuccessFullException: Throwable?
        get() = httpResponseInfo.unsuccessFullException

    companion object {
        fun fromConnection(connection: Connection<HttpResponseInfo>): HLSResponseInfo {
            expectSuccess(connection)
            // servers label playlists in all sorts of ways, so trust the body, not Content-Type
            val data = connection.source.buffer().use {
                if (it.request(MAXIMUM_ALLOWED_SIZE + 1L)) {
                    throw BadHLSResponseException("too big for an HLS playlist")
                }
                it.readUtf8()
            }
            if (!data.trimStart('\uFEFF', ' ', '\r', '\n').startsWith("#EXTM3U")) {
                throw BadHLSResponseException("not an HLS playlist")
            }
            val playlist = try {
                parseHLSAsMediaPlaylist(data)
            } catch (e: Exception) {
                throw BadHLSResponseException("can't parse HLS playlist", e)
            }
            if (playlist.mediaSegments().isEmpty()) {
                throw UnsupportedOperationException(
                    "playlist has no segments"
                )
            }
            playlist.toDownloadSegments() // fail early on layouts we can't save
            return HLSResponseInfo(
                connection.responseInfo,
                playlist,
            )
        }

        private fun parseHLSAsMediaPlaylist(data: String): MediaPlaylist {
            val playlistParser = MediaPlaylistParser(ParsingMode.LENIENT)
            return playlistParser.readPlaylist(data)
        }

        private const val MAXIMUM_ALLOWED_SIZE = 2 * 1024 * 1024 // 2MiB
        private fun expectSuccess(connection: Connection<HttpResponseInfo>) {
            connection.responseInfo.expectSuccess()
        }
    }
}

class BadHLSResponseException(
    message: String, cause: Throwable? = null
) : IOException(message, cause)
