package com.abdownloadmanager.android.pages.browser

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * A script that runs in every frame before the page's own code. It reports playlists by
 * what the response contains, so extension-less and disguised stream links are found too.
 */
object PageHook {
    private const val BRIDGE = "abdmSniffer"

    fun install(webView: WebView, onFound: (items: String, origin: String) -> Unit) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
        ) return
        WebViewCompat.addWebMessageListener(webView, BRIDGE, setOf("*")) { _, message, origin, _, _ ->
            message.data?.let { onFound(it, origin.toString()) }
        }
        WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, setOf("*"))
    }

    const val SCRIPT = """
(function () {
  var bridge = window.abdmSniffer;
  if (!bridge || window.__abdmHooked) return;
  window.__abdmHooked = true;
  var seen = {};
  function send(u, k) {
    try { u = new URL(u, location.href).href; } catch (e) { return; }
    if (!/^https?:/i.test(u) || seen[u]) return;
    seen[u] = 1;
    bridge.postMessage(JSON.stringify([{ u: u, k: k }]));
  }
  function check(u, text) {
    if (/^\uFEFF?\s*#EXTM3U/.test(String(text).slice(0, 64))) send(u, 's');
  }
  function head(buffer) {
    return new TextDecoder().decode(new Uint8Array(buffer, 0, Math.min(64, buffer.byteLength)));
  }

  var realFetch = window.fetch;
  if (realFetch) window.fetch = function () {
    return realFetch.apply(this, arguments).then(function (response) {
      try {
        // read only the first chunk of a copy, then drop it
        var reader = response.clone().body.getReader();
        reader.read().then(function (part) {
          if (part.value) check(response.url, head(part.value.slice().buffer));
          reader.cancel().catch(function () {});
        }).catch(function () {});
      } catch (e) {}
      return response;
    });
  };

  var realOpen = XMLHttpRequest.prototype.open;
  XMLHttpRequest.prototype.open = function () {
    if (!this.__abdm) {
      this.__abdm = true;
      this.addEventListener('load', function () {
        try {
          var type = this.responseType;
          if (type === '' || type === 'text') check(this.responseURL, this.responseText);
          else if (type === 'arraybuffer') check(this.responseURL, head(this.response));
        } catch (e) {}
      });
    }
    return realOpen.apply(this, arguments);
  };

  // players inside iframes, which the page scan cannot reach
  document.addEventListener('loadedmetadata', function (e) {
    var m = e.target;
    send(m.currentSrc, m.tagName === 'AUDIO' ? 'a' : 'v');
  }, true);
})();
"""
}
