package com.joumani.mydownloaderapp

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

data class DetectedMedia(
    val url: String,
    val page: String,
    val title: String
)

class BrowserView(
    context: Context,
    private val store: DownloadStore,
    private val siteName: String,
    private val initialUrl: String,
    private val onClose: () -> Unit
) : LinearLayout(context) {

    private val snifferJs = """
    (function() {
      if (window.__focusSnifferInstalled) return;
      window.__focusSnifferInstalled = true;

      function post(payload) {
        try { AndroidMedia.mediaDetected(JSON.stringify(payload)); } catch (e) {}
      }

      function abs(u) {
        try { return new URL(u, window.location.href).href; } catch (e) { return u; }
      }

      function looks(u) {
        if (!u) return false;
        var s = String(u).toLowerCase();
        if (s.indexOf('blob:') === 0) return false;
        if (/\.(mp4|m4v|mov|mp3|m4a|ts|m3u8)(\?|#|$)/.test(s)) return true;
        if (s.indexOf('googlevideo.com/videoplayback') >= 0) return true;
        if (s.indexOf('/videoplayback') >= 0 && s.indexOf('youtube') >= 0) return true;
        return false;
      }

      function emit(u, type) {
        var src = abs(u);
        if (!looks(src)) return;
        post({ type: type || 'media', url: src, page: window.location.href, title: document.title || '' });
      }

      function scan() {
        var videos = document.querySelectorAll('video');
        for (var i = 0; i < videos.length; i++) {
          var v = videos[i];
          var src = v.currentSrc || v.src || '';
          emit(src, 'media');
          var source = v.querySelector('source');
          if (source) emit(source.getAttribute('src') || source.src, 'media');

          if (!v.__focusBound) {
            v.__focusBound = true;
            v.addEventListener('dblclick', function() {
              emit(this.currentSrc || this.src || '', 'double');
            });
            v.addEventListener('play', function() {
              emit(this.currentSrc || this.src || '', 'media');
            });
          }
        }

        var sourceTags = document.querySelectorAll('source[src]');
        for (var s = 0; s < sourceTags.length; s++) emit(sourceTags[s].getAttribute('src'), 'media');

        var anchors = document.querySelectorAll('a[href]');
        for (var a = 0; a < anchors.length; a++) emit(anchors[a].getAttribute('href'), 'media');

        try {
          var entries = performance.getEntriesByType('resource') || [];
          for (var e = 0; e < entries.length; e++) emit(entries[e].name, 'media');
        } catch (err) {}
      }

      scan();
      try {
        var observer = new MutationObserver(function() { scan(); });
        observer.observe(document.documentElement || document.body, {
          childList: true, subtree: true, attributes: true
        });
      } catch (err) {}
      setInterval(scan, 1500);
      document.addEventListener('click', function() { setTimeout(scan, 400); }, true);
    })();
    """

    private var detected: DetectedMedia? = null
    private var currentUrl: String = initialUrl
    private var pageTitle: String = siteName
    private val promptedUrls = mutableSetOf<String>()

    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private lateinit var detectedBar: LinearLayout
    private lateinit var detectedText: TextView
    private lateinit var downloadButton: Button
    private lateinit var backButton: Button
    private lateinit var forwardButton: Button

    init {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.WHITE)

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(30, 60, 110))
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

        val close = Button(context).apply {
            text = "إغلاق"
            textSize = 14f
            setOnClickListener { onClose() }
        }

        statusText = TextView(context).apply {
            text = siteName
            textSize = 16f
            setTextColor(Color.WHITE)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        header.addView(close)
        header.addView(statusText)
        addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }
        addView(progressBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        webView = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    currentUrl = url
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = 20
                    statusText.text = "جاري التحميل..."
                }

                override fun onPageFinished(view: WebView, url: String) {
                    currentUrl = url
                    pageTitle = view.title ?: siteName
                    statusText.text = pageTitle
                    progressBar.progress = 100
                    progressBar.visibility = View.GONE
                    evaluateJavascript(snifferJs, null)
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url.toString()
                    if (looksLikeMedia(url)) {
                        setDetected(DetectedMedia(url, currentUrl, pageTitle), forcePrompt = true)
                        return true
                    }
                    return false
                }

                override fun onLoadResource(view: WebView, url: String) {
                    super.onLoadResource(view, url)
                    if (looksLikeMedia(url)) {
                        setDetected(DetectedMedia(url, view.url ?: currentUrl, view.title ?: pageTitle))
                    }
                }
            }

            addJavascriptInterface(
                object : Any() {
                    @JavascriptInterface
                    fun mediaDetected(json: String) {
                        handleJs(json)
                    }
                },
                "AndroidMedia"
            )
        }
        addView(
            webView,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        detectedBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setBackgroundColor(Color.rgb(238, 244, 255))
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        detectedText = TextView(context).apply {
            textSize = 13f
            setTextColor(Color.rgb(30, 90, 180))
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        downloadButton = Button(context).apply {
            text = "تحميل"
            textSize = 13f
            setOnClickListener { detected?.let { showDownloadPrompt(it) } }
        }

        detectedBar.addView(detectedText)
        detectedBar.addView(downloadButton)
        addView(
            detectedBar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(248, 248, 248))
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        backButton = Button(context).apply {
            text = "⟵"
            textSize = 18f
            setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        }
        forwardButton = Button(context).apply {
            text = "⟶"
            textSize = 18f
            setOnClickListener { if (webView.canGoForward()) webView.goForward() }
        }
        val reload = Button(context).apply {
            text = "⟳"
            textSize = 18f
            setOnClickListener { webView.reload() }
        }

        controls.addView(backButton)
        controls.addView(forwardButton)
        controls.addView(reload)
        addView(
            controls,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        webView.loadUrl(initialUrl)
    }

    fun handleBack(): Boolean {
        if (webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return false
    }

    private fun handleJs(json: String) {
        try {
            val o = JSONObject(json)
            val url = o.optString("url")
            if (url.isBlank()) return
            val type = o.optString("type", "media")
            val media = DetectedMedia(
                url = url,
                page = o.optString("page", currentUrl),
                title = o.optString("title", pageTitle)
            )
            post { setDetected(media, type == "double") }
        } catch (_: Exception) {
        }
    }

    private fun setDetected(media: DetectedMedia, forcePrompt: Boolean = false) {
        if (!looksLikeMedia(media.url)) return
        post {
            if (detected?.url == media.url && !forcePrompt) return@post
            detected = media
            detectedText.text = "تم العثور على مقطع: " + media.url.take(72)
            detectedBar.visibility = View.VISIBLE

            val watchPage = isWatchPage(currentUrl) || isWatchPage(media.page)
            if ((forcePrompt || watchPage) && !promptedUrls.contains(media.url)) {
                promptedUrls.add(media.url)
                showDownloadPrompt(media)
            }
        }
    }

    private fun showDownloadPrompt(media: DetectedMedia) {
        AlertDialog.Builder(context)
            .setTitle("تحميل المقطع؟")
            .setMessage(if (media.title.isNotBlank()) media.title else "تبي تحفظ هذا المقطع في التحميلات؟")
            .setPositiveButton("تحميل") { _, _ ->
                store.enqueue(
                    context = context,
                    pageUrl = media.page.ifBlank { currentUrl },
                    mediaUrl = media.url,
                    suggestedName = suggestedName(media)
                )
                Toast.makeText(context, "تمت إضافة التحميل", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun isWatchPage(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com/watch") ||
            lower.contains("youtu.be/") ||
            lower.contains("m.youtube.com/shorts/")
    }

    private fun suggestedName(media: DetectedMedia): String {
        val cleaned = (if (media.title.isBlank()) "youtube-video" else media.title)
            .replace(Regex("""[\\/:*?"<>|]"""), "-")
            .trim()
        return if (cleaned.isBlank()) "video.mp4" else "$cleaned.mp4"
    }

    companion object {
        fun looksLikeMedia(raw: String): Boolean {
            val lower = raw.lowercase()
            if (lower.startsWith("blob:")) return false
            val mediaExtensions = listOf(".mp4", ".m4v", ".mov", ".mp3", ".m4a", ".ts", ".m3u8")
            return mediaExtensions.any { lower.contains(it) } ||
                lower.contains("googlevideo.com/videoplayback") ||
                (lower.contains("/videoplayback") && lower.contains("youtube"))
        }
    }
}
