import SwiftUI
import WebKit

struct DetectedMedia: Equatable {
    let url: String
    let pageURL: String
    let title: String
}

struct BrowserWebView: UIViewRepresentable {
    let initialURL: URL
    @Binding var currentURLString: String
    @Binding var pageTitle: String
    @Binding var canGoBack: Bool
    @Binding var canGoForward: Bool
    @Binding var isLoading: Bool
    @Binding var detectedMedia: DetectedMedia?

    let reloadToken: UUID
    let goBackToken: UUID
    let goForwardToken: UUID

    func makeCoordinator() -> Coordinator {
        Coordinator(parent: self)
    }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        config.allowsInlineMediaPlayback = true
        config.mediaTypesRequiringUserActionForPlayback = []

        let controller = WKUserContentController()
        let js = Self.mediaSnifferJS
        let script = WKUserScript(source: js, injectionTime: .atDocumentEnd, forMainFrameOnly: false)
        controller.addUserScript(script)
        controller.add(context.coordinator, name: "mediaDetected")
        config.userContentController = controller

        let webView = WKWebView(frame: .zero, configuration: config)
        webView.navigationDelegate = context.coordinator
        webView.uiDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true
        webView.customUserAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
        context.coordinator.webView = webView
        webView.load(URLRequest(url: initialURL))
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        if context.coordinator.lastReloadToken != reloadToken {
            context.coordinator.lastReloadToken = reloadToken
            webView.reload()
        }
        if context.coordinator.lastGoBackToken != goBackToken {
            context.coordinator.lastGoBackToken = goBackToken
            if webView.canGoBack { webView.goBack() }
        }
        if context.coordinator.lastGoForwardToken != goForwardToken {
            context.coordinator.lastGoForwardToken = goForwardToken
            if webView.canGoForward { webView.goForward() }
        }
    }

    static let mediaSnifferJS = """
    (function() {
      if (window.__focusSnifferInstalled) return;
      window.__focusSnifferInstalled = true;

      function post(payload) {
        try { window.webkit.messageHandlers.mediaDetected.postMessage(payload); } catch (e) {}
      }

      function abs(u) {
        try { return new URL(u, window.location.href).href; } catch (e) { return u; }
      }

      function scan() {
        const videos = Array.from(document.querySelectorAll('video'));
        for (const v of videos) {
          const src = v.currentSrc || v.src || (v.querySelector('source') && (v.querySelector('source').src || v.querySelector('source').getAttribute('src'))) || '';
          if (src && !src.startsWith('blob:')) {
            post({ type: 'media', url: abs(src), page: window.location.href, title: document.title || '' });
          }

          if (!v.__focusBound) {
            v.__focusBound = true;
            v.addEventListener('dblclick', function() {
              const s = v.currentSrc || v.src || '';
              if (s && !s.startsWith('blob:')) {
                post({ type: 'double', url: abs(s), page: window.location.href, title: document.title || '' });
              }
            });
            v.addEventListener('play', function() {
              const s = v.currentSrc || v.src || '';
              if (s && !s.startsWith('blob:')) {
                post({ type: 'media', url: abs(s), page: window.location.href, title: document.title || '' });
              }
            });
          }
        }

        // Capture anchor links to media files.
        const anchors = Array.from(document.querySelectorAll('a[href]'));
        for (const a of anchors) {
          const href = a.getAttribute('href') || '';
          if (/\\.(mp4|m4v|mov|mp3|m4a)(\\?|#|$)/i.test(href)) {
            post({ type: 'media', url: abs(href), page: window.location.href, title: document.title || '' });
          }
        }
      }

      scan();
      const obs = new MutationObserver(function() { scan(); });
      obs.observe(document.documentElement || document.body, { childList: true, subtree: true, attributes: true });
      setInterval(scan, 2000);
      document.addEventListener('click', function() { setTimeout(scan, 500); }, true);
    })();
    """

    final class Coordinator: NSObject, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
        let parent: BrowserWebView
        weak var webView: WKWebView?
        var lastReloadToken: UUID = .init()
        var lastGoBackToken: UUID = .init()
        var lastGoForwardToken: UUID = .init()

        init(parent: BrowserWebView) {
            self.parent = parent
        }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
            parent.isLoading = true
            syncState(webView)
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            parent.isLoading = false
            syncState(webView)
            // Re-scan after load.
            webView.evaluateJavaScript("if (window.__focusSnifferInstalled) { /* installed */ }") { _, _ in }
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            parent.isLoading = false
            syncState(webView)
        }

        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            parent.isLoading = false
            syncState(webView)
        }

        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction,
                     decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if let url = navigationAction.request.url?.absoluteString {
                // Detect direct media links by extension.
                if Self.looksLikeMedia(url) {
                    let page = webView.url?.absoluteString ?? parent.currentURLString
                    let title = webView.title ?? parent.pageTitle
                    parent.detectedMedia = DetectedMedia(url: url, pageURL: page, title: title)
                }
            }
            decisionHandler(.allow)
        }

        func userContentController(_ userContentController: WKUserContentController, didReceive message: WKScriptMessage) {
            guard message.name == "mediaDetected",
                  let dict = message.body as? [String: Any],
                  let url = dict["url"] as? String,
                  !url.isEmpty else { return }

            let page = (dict["page"] as? String) ?? (webView?.url?.absoluteString ?? "")
            let title = (dict["title"] as? String) ?? (webView?.title ?? "")
            let type = (dict["type"] as? String) ?? "media"

            let media = DetectedMedia(url: url, pageURL: page, title: title)
            // Double-click is a stronger signal; always update.
            if type == "double" || parent.detectedMedia == nil || parent.detectedMedia?.url != media.url {
                parent.detectedMedia = media
            }
            if type == "double" {
                NotificationCenter.default.post(name: .focusMediaDoubleTapped, object: media)
            }
        }

        private func syncState(_ webView: WKWebView) {
            parent.currentURLString = webView.url?.absoluteString ?? parent.currentURLString
            parent.pageTitle = webView.title ?? parent.pageTitle
            parent.canGoBack = webView.canGoBack
            parent.canGoForward = webView.canGoForward
        }

        static func looksLikeMedia(_ url: String) -> Bool {
            let lower = url.lowercased()
            let exts = [".mp4", ".m4v", ".mov", ".mp3", ".m4a", ".ts", ".m3u8"]
            return exts.contains(where: { lower.contains($0) })
        }
    }
}

extension Notification.Name {
    static let focusMediaDoubleTapped = Notification.Name("focusMediaDoubleTapped")
}
