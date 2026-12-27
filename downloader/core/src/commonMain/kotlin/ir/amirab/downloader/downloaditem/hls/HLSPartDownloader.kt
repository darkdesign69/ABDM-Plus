package ir.amirab.downloader.downloaditem.hls

import ir.amirab.downloader.connection.Connection
import ir.amirab.downloader.connection.HttpDownloaderClient
import ir.amirab.downloader.connection.response.HttpResponseInfo
import ir.amirab.downloader.destination.DestWriter
import ir.amirab.downloader.downloaditem.http.HttpDownloadCredentials
import ir.amirab.downloader.part.MediaSegment
import ir.amirab.downloader.part.PartDownloader
import ir.amirab.downloader.downloaditem.http.IHttpBasedDownloadCredentials
import ir.amirab.util.HttpUrlUtils
import java.io.IOException
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import okio.buffer
import okio.source
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import ir.amirab.downloader.utils.speedlimiter.SpeedLimiter
import kotlin.coroutines.cancellation.CancellationException

class HLSPartDownloader(
    part: MediaSegment,
    getDestWriter: () -> DestWriter,
    private val item: IHttpBasedDownloadCredentials,
    private val keys: MutableMap<String, ByteArray>,
    private val client: HttpDownloaderClient,
    private val speedLimiters: List<SpeedLimiter>,
) : PartDownloader<
        MediaSegment
        >(
    part = part,
    getDestWriter = getDestWriter,
) {
    override fun howMuchCanRead(maxAllowed: Long): Long {
        return maxAllowed
    }

    override suspend fun connectAndVerify(): Connection<HttpResponseInfo> {
        val cipher = part.keyLink?.let { decryptor(it, requireNotNull(part.iv)) }
        val connect = open(part.link)
        if (stop || !currentCoroutineContext().isActive) {
            connect.close()
            throw CancellationException()
        }
        part.length = connect.responseInfo.contentLength
        val plain = if (cipher == null) {
            connect.source
        } else {
            CipherInputStream(connect.source.buffer().inputStream(), cipher).source()
        }
        return connect.copy(
            source = speedLimiters.fold(plain) { acc, thr ->
                thr.source(acc)
            }
        )
    }

    /** Segments and keys need the same headers as the playlist, or many servers answer 403. */
    private suspend fun open(link: String): Connection<HttpResponseInfo> {
        val url = link
            .takeIf { HttpUrlUtils.isValidUrl(it) }
            ?.let(HttpUrlUtils::createURL)
            ?: HttpUrlUtils.createURL(item.link).resolve(link)
        requireNotNull(url) { "link is incorrect! $link" }
        // cookies and passwords belong to the playlist host only
        val sameHost = url.host == HttpUrlUtils.createURL(item.link).host
        val connection = client.connect(
            HttpDownloadCredentials(
                link = url.toString(),
                headers = if (sameHost) item.headers else item.headers?.filterKeys {
                    !it.equals("Cookie", true) && !it.equals("Authorization", true)
                },
                username = item.username.takeIf { sameHost },
                password = item.password.takeIf { sameHost },
                downloadPage = item.downloadPage,
                userAgent = item.userAgent,
            ),
            null, null,
        )
        if (!connection.responseInfo.isSuccessFul) {
            val code = connection.responseInfo.statusCode
            connection.close()
            // an IOException is retried; a cancellation would silently drop the segment
            throw IOException("HTTP $code for $url")
        }
        return connection
    }

    private suspend fun decryptor(keyLink: String, iv: String): Cipher {
        val key = keys[keyLink] ?: open(keyLink).use { connection ->
            connection.source.buffer().readByteArray()
        }.also {
            if (it.size != 16) throw IOException("Bad HLS key (${it.size} bytes)")
            keys[keyLink] = it
        }
        val ivBytes = iv.removePrefix("0x").removePrefix("0X").padStart(32, '0')
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ivBytes))
        }
    }

    override fun onCanceled(e: Throwable) {
        if (!part.isCompleted) {
            // we should restart failed parts
            part.resetCurrent()
        }
        super.onCanceled(e)
    }

    override fun onFinish() {
        part.isCompleted = true
        super.onFinish()
    }
}
