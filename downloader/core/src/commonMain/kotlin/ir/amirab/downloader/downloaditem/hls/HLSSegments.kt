package ir.amirab.downloader.downloaditem.hls

import io.lindstrom.m3u8.model.KeyMethod
import io.lindstrom.m3u8.model.MediaPlaylist
import io.lindstrom.m3u8.model.SegmentKey
import ir.amirab.downloader.part.MediaSegment

/** The fMP4 header is stored as a segment that sorts before every real one. */
private const val INIT_SEGMENT_INDEX = -1L

/**
 * Turns a playlist into the files to download, in order.
 * EXT-X-KEY and EXT-X-MAP stay in force until replaced, so both are carried forward.
 */
fun MediaPlaylist.toDownloadSegments(): List<MediaSegment> {
    var key: SegmentKey? = null
    var mapLink: String? = null
    var header: MediaSegment? = null
    val segments = mediaSegments().mapIndexed { index, segment ->
        segment.segmentKeys().firstOrNull()?.let { key = it }
        val sequence = mediaSequence() + index
        val active = key?.takeIf { it.method() != KeyMethod.NONE }
        if (active != null) {
            // only plain AES-128 with a key the server hands out; DRM systems are not handled
            val format = active.keyFormat().orElse("identity")
            if (active.method() != KeyMethod.AES_128 || format != "identity") {
                throw UnsupportedOperationException("This stream is DRM protected")
            }
        }
        val keyLink = active?.uri()?.orElse(null)
        if (segment.byteRange().isPresent) {
            throw UnsupportedOperationException("Byte-range HLS is not supported yet")
        }
        segment.segmentMap().orElse(null)?.let { map ->
            if (map.byteRange().isPresent || (mapLink != null && mapLink != map.uri())) {
                throw UnsupportedOperationException("This fMP4 playlist layout is not supported yet")
            }
            if (mapLink == null) {
                val iv = active?.iv()?.orElse(null)
                if (active != null && iv == null) {
                    throw UnsupportedOperationException("Encrypted fMP4 header without IV")
                }
                mapLink = map.uri()
                header = MediaSegment(INIT_SEGMENT_INDEX, map.uri(), 0.0, keyLink = keyLink, iv = iv)
            }
        }
        MediaSegment(
            segmentIndex = sequence,
            link = segment.uri(),
            duration = segment.duration(),
            keyLink = keyLink,
            // without an explicit IV the media sequence number is the IV
            iv = keyLink?.let { active?.iv()?.orElse(null) ?: sequence.toString(16) },
        )
    }
    return listOfNotNull(header) + segments
}
