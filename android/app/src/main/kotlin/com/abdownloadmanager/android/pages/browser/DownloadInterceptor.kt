package com.abdownloadmanager.android.pages.browser

import android.webkit.CookieManager
import com.abdownloadmanager.android.ui.widget.WebViewState
import com.abdownloadmanager.shared.pages.adddownload.AddDownloadCredentialsInUiProps
import ir.amirab.downloader.downloaditem.hls.HLSDownloadCredentials
import ir.amirab.downloader.downloaditem.http.HttpDownloadCredentials
import ir.amirab.util.HttpUrlUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

typealias ABDMWebRequestId = String

data class ABDMWebRequest(
    val url: String,
    val headers: Map<String, String>,
    val page: String?,
) {
    val id: ABDMWebRequestId = url
}

interface RequestInterceptor {
    fun interceptRequest(request: ABDMWebRequest)
}

class DownloadInterceptor(
    private val scope: CoroutineScope,
    private val onNewDownload: (newDownloads: List<AddDownloadCredentialsInUiProps>) -> Unit,
) : RequestInterceptor {
    private val requests = mutableMapOf<String, ABDMWebRequest>()

    /** Last page that finished loading in any tab: the backup when a download tab has none. */
    private var lastPage: String? = null

    fun onPageLoaded(url: String?) {
        if (url != null && LinkSniffer.isHttp(url)) lastPage = url
    }

    fun onDownloadStart(
        url: String?,
        userAgent: String?,
        page: String?,
        tab: ABDMBrowserTab,
    ) {
        if (url == null) {
            return
        }
        if (!HttpUrlUtils.isValidUrl(url)) {
            return
        }
        val webRequest = getWebRequestOrDefault(
            url = url,
            userAgent = userAgent,
            page = page,
            webViewState = tab.tabState,
        )
        onNewDownload(
            listOf(
                AddDownloadCredentialsInUiProps(
                    HttpDownloadCredentials(
                        link = webRequest.url,
                        headers = webRequest.headers,
                        downloadPage = webRequest.page,
                    ),
                    AddDownloadCredentialsInUiProps.Configs()
                )
            )
        )
    }

    /** Opens the add-download screen for files picked from the detected list. */
    fun download(links: List<DetectedLink>, pageTitle: String?) {
        if (links.isEmpty()) return
        onNewDownload(
            links.map { link ->
                val request = ABDMWebRequest(link.url, link.headers, link.page)
                    .withCookieManagerCookies()
                if (link.kind == MediaKind.STREAM) {
                    AddDownloadCredentialsInUiProps(
                        HLSDownloadCredentials(
                            link = request.url,
                            headers = request.headers,
                            downloadPage = request.page,
                        ),
                        // the engine joins .ts segments, so name the result accordingly
                        AddDownloadCredentialsInUiProps.Configs(
                            suggestedName = (pageTitle?.takeIf { it.isNotBlank() }
                                ?: link.name.substringBeforeLast('.')).take(100) + ".ts"
                        )
                    )
                } else {
                    AddDownloadCredentialsInUiProps(
                        HttpDownloadCredentials(
                            link = request.url,
                            headers = request.headers,
                            downloadPage = request.page,
                        ),
                        AddDownloadCredentialsInUiProps.Configs()
                    )
                }
            }
        )
    }

    override fun interceptRequest(
        request: ABDMWebRequest,
    ) {
        addToHeaders(request)
    }

    private fun addToHeaders(request: ABDMWebRequest) {
        requests[request.id] = request
        scope.launch {
            delay(REMOVE_REQUESTS_DELAY.milliseconds)
            requests.remove(request.id)
        }
    }

    private fun getWebRequestOrDefault(
        url: String,
        userAgent: String?,
        page: String?,
        webViewState: WebViewState,
    ): ABDMWebRequest {
        val cached = requests[url]
        // the request seen by the browser may name the file itself as its page (a tab opened
        // just for the download), so the page from the download listener comes first
        val source = listOfNotNull(page, cached?.page, getPageUrl(webViewState), lastPage)
            .firstOrNull { it != url && LinkSniffer.isHttp(it) }
        val request = cached?.copy(page = source)
            ?: ABDMWebRequest(url = url, headers = emptyMap(), page = source)
        return request
            .copy(headers = LinkSniffer.cleanHeaders(request.headers))
            .withUserAgent(userAgent)
            .withCookieManagerCookies()
    }

    private fun ABDMWebRequest.withUserAgent(userAgent: String?): ABDMWebRequest {
        val request = this
        if (userAgent == null) {
            return request
        }
        val userAgentKey = "User-Agent"
        if (request.headers.containsKey(userAgentKey)) {
            return request
        }
        return request.copy(
            headers = request.headers.plus(
                userAgentKey to userAgent
            )
        )
    }

    private fun ABDMWebRequest.withCookieManagerCookies(): ABDMWebRequest {
        val request = this
        val cookieFromCookieManager =
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() } ?: return request
        val cookieKey = "Cookie"
        val currentCookie = request.headers[cookieKey]?.takeIf { it.isNotBlank() }
        return request.copy(
            headers = request.headers.plus(
                cookieKey to if (currentCookie != null) {
                    "$currentCookie; $cookieFromCookieManager"
                } else {
                    cookieFromCookieManager
                }
            )
        )
    }

    private fun getPageUrl(state: WebViewState): String? {
        return state.lastLoadedUrl
    }

    companion object {
        private const val REMOVE_REQUESTS_DELAY = 20_000L
    }
}
