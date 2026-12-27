package com.abdownloadmanager.android.pages.browser

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Keeps the list of files found on each tab. All public functions are called on the main thread. */
class Detector(private val scope: CoroutineScope) {
    private val _links = MutableStateFlow<Map<ABDMBrowserTabId, List<DetectedLink>>>(emptyMap())
    val links = _links.asStateFlow()

    private val probed = mutableMapOf<ABDMBrowserTabId, MutableSet<String>>()

    // bumped on navigation so a slow probe of the previous page is dropped
    private val generation = mutableMapOf<ABDMBrowserTabId, Int>()
    private val probes = Semaphore(4)

    fun clear(tabId: ABDMBrowserTabId) {
        generation[tabId] = (generation[tabId] ?: 0) + 1
        probed.remove(tabId)
        _links.update { it - tabId }
    }

    fun onRequest(tabId: ABDMBrowserTabId, url: String, headers: Map<String, String>, page: String?) {
        val clean = LinkSniffer.cleanHeaders(headers)
        val kind = LinkSniffer.classifyByUrl(url)
        if (kind != null) {
            // images are page decoration here; linked images are picked up by the page scan
            if (kind != MediaKind.IMAGE) add(tabId, DetectedLink(url, kind, clean, page))
            return
        }
        if (!LinkSniffer.isProbeWorthy(url, headers)) return
        val seen = probed.getOrPut(tabId) { mutableSetOf() }
        if (seen.size >= MAX_PROBES_PER_PAGE || !seen.add(url)) return
        val startedIn = generation[tabId]
        scope.launch {
            val found = probes.withPermit {
                withContext(Dispatchers.IO) { SnifferNet.probe(url, clean, page) }
            }
            if (found != null && found.kind != MediaKind.IMAGE && generation[tabId] == startedIn) {
                add(tabId, found)
            }
        }
    }

    /** [result] is the JSON array returned by [PAGE_SCAN_SCRIPT]. */
    fun onPageScan(
        tabId: ABDMBrowserTabId,
        result: String?,
        page: String?,
        userAgent: String,
        frameOrigin: String? = null,
    ) {
        val items = runCatching { Json.parseToJsonElement(result.orEmpty()).jsonArray }
            .getOrNull() ?: return
        // a frame only tells us its origin, which is also what browsers send cross-site
        val referer = frameOrigin?.let { "${it.trimEnd('/')}/" } ?: page
        val headers = buildMap {
            put("User-Agent", userAgent)
            if (referer != null && LinkSniffer.isHttp(referer)) put("Referer", referer)
        }
        for (item in items) {
            val url = item.jsonObject["u"]?.jsonPrimitive?.content ?: continue
            val source = item.jsonObject["k"]?.jsonPrimitive?.content
            // "s": the body was a playlist, whatever the address looks like
            val kind = if (source == "s") MediaKind.STREAM else LinkSniffer.classifyByUrl(url) ?: when (source) {
                "v" -> MediaKind.VIDEO
                "a" -> MediaKind.AUDIO
                "d" -> MediaKind.OTHER
                else -> null
            }
            if (kind == null || !LinkSniffer.isOfferable(url)) continue
            val origin = frameOrigin?.takeIf { LinkSniffer.isHttp(it) && !url.startsWith("$it/") }
            add(tabId, DetectedLink(url, kind, if (origin != null) headers + ("Origin" to origin) else headers, page))
        }
    }

    private fun add(tabId: ABDMBrowserTabId, link: DetectedLink) {
        _links.update { all ->
            val current = all[tabId].orEmpty()
            val old = current.find { it.url == link.url }
            when {
                // the address looked like something else first, but the body says stream
                old != null && link.kind == MediaKind.STREAM && old.kind != MediaKind.STREAM ->
                    all + (tabId to current - old + old.copy(kind = MediaKind.STREAM))
                old != null || current.size >= MAX_LINKS_PER_PAGE -> all
                else -> all + (tabId to current + link)
            }
        }
    }

    companion object {
        private const val MAX_PROBES_PER_PAGE = 80
        private const val MAX_LINKS_PER_PAGE = 500

        const val PAGE_SCAN_SCRIPT = """
(function () {
  var out = [];
  function add(u, k) { if (u && /^https?:/i.test(u) && out.length < 2000) out.push({u: u, k: k}); }
  document.querySelectorAll('video,audio').forEach(function (m) {
    var k = m.tagName === 'VIDEO' ? 'v' : 'a';
    add(m.currentSrc, k); add(m.src, k);
    m.querySelectorAll('source').forEach(function (s) { add(s.src, k); });
  });
  document.querySelectorAll('meta[property^="og:video"]').forEach(function (m) { add(m.content, 'o'); });
  document.querySelectorAll('a[href]').forEach(function (a) {
    add(String(a.href), a.hasAttribute('download') ? 'd' : 'l');
  });
  return out;
})();
"""
    }
}
