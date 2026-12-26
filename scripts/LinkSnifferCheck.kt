// Run: kotlinc android/app/src/main/kotlin/com/abdownloadmanager/android/pages/browser/LinkSniffer.kt scripts/LinkSnifferCheck.kt -include-runtime -d /tmp/c.jar && java -jar /tmp/c.jar
import com.abdownloadmanager.android.pages.browser.*

fun main() {
    val s = LinkSniffer
    check(s.classifyByUrl("https://a.com/x/movie.MP4?token=1") == MediaKind.VIDEO)
    check(s.classifyByUrl("https://a.com/app.apk#f") == MediaKind.APK)
    check(s.classifyByUrl("https://a.com/v/master.m3u8") == MediaKind.STREAM)
    check(s.classifyByUrl("https://a.com/seg001.ts") == null)
    check(s.classifyByUrl("https://a.com/app.js") == null)
    check(s.classifyByUrl("blob:https://a.com/uuid.mp4") == null)
    check(s.classifyByUrl("https://r1.googlevideo.com/videoplayback.mp4") == null)
    check(s.classifyByResponse("video/mp4; codecs=avc1", null, "https://a.com/play") == MediaKind.VIDEO)
    check(s.classifyByResponse("text/html", null, "https://a.com/play") == null)
    check(s.classifyByResponse("application/octet-stream", "attachment; filename=\"a.apk\"", "https://a.com/d") == MediaKind.APK)
    check(s.dispositionName("attachment; filename*=UTF-8''my%20file.zip") == "my file.zip")
    check(s.fileName("https://a.com/a+b%20c.zip?x=/y") == "a+b c.zip")
    check(s.isProbeWorthy("https://a.com/get?id=1", mapOf("Accept" to "*/*")))
    check(s.isProbeWorthy("https://a.com/abc", mapOf("Range" to "bytes=0-")))
    check(!s.isProbeWorthy("https://a.com/style.css", mapOf("Range" to "bytes=0-")))
    check(!s.isProbeWorthy("https://a.com/download", mapOf("Accept" to "text/html")))
    check(s.cleanHeaders(mapOf("range" to "x", "Referer" to "r")) == mapOf("Referer" to "r"))
    val master = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360\nlow/i.m3u8\n" +
        "#EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=1,BANDWIDTH=2000000,RESOLUTION=1280x720\nhttps://c.com/hi.m3u8\n"
    val v = s.parseHlsVariants("https://a.com/v/master.m3u8", master)
    check(v.map { it.url } == listOf("https://a.com/v/low/i.m3u8", "https://c.com/hi.m3u8"))
    check(v[1].label == "720p · 2000 kbps") { v[1].label }
    check(s.parseHlsVariants("https://a.com/a.m3u8", "#EXTM3U\n#EXTINF:4,\n1.ts\n").isEmpty())
    println("all checks passed")
}
