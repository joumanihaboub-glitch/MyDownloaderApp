import SwiftUI

struct BrowserView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var dm: DownloadManager

    let siteName: String
    let initialURL: String

    @State private var currentURLString: String = ""
    @State private var pageTitle: String = ""
    @State private var canGoBack = false
    @State private var canGoForward = false
    @State private var isLoading = false
    @State private var detectedMedia: DetectedMedia?

    @State private var reloadToken = UUID()
    @State private var goBackToken = UUID()
    @State private var goForwardToken = UUID()

    @State private var showDownloadPrompt = false
    @State private var promptMedia: DetectedMedia?
    @State private var showSavedBanner = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                progressBar
                BrowserWebView(
                    initialURL: URL(string: initialURL) ?? URL(string: "https://m.youtube.com")!,
                    currentURLString: $currentURLString,
                    pageTitle: $pageTitle,
                    canGoBack: $canGoBack,
                    canGoForward: $canGoForward,
                    isLoading: $isLoading,
                    detectedMedia: $detectedMedia,
                    reloadToken: reloadToken,
                    goBackToken: goBackToken,
                    goForwardToken: goForwardToken
                )

                if let media = detectedMedia {
                    downloadBar(media: media)
                }
            }
            .navigationTitle(pageTitle.isEmpty ? siteName : pageTitle)
            .navigationBarTitleDisplayMode(.inline)
            .safeAreaInset(edge: .top) {
                HStack {
                    Spacer()
                    Button("إغلاق") { dismiss() }
                        .buttonStyle(.borderedProminent)
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 6)
                .background(.ultraThinMaterial)
            }
            .safeAreaInset(edge: .bottom) {
                HStack(spacing: 12) {
                    Button { goBackToken = UUID() } label: {
                        Image(systemName: "chevron.backward")
                    }
                    .disabled(!canGoBack)

                    Button { goForwardToken = UUID() } label: {
                        Image(systemName: "chevron.forward")
                    }
                    .disabled(!canGoForward)

                    Spacer()

                    Button { reloadToken = UUID() } label: {
                        Image(systemName: "arrow.clockwise")
                    }

                    if detectedMedia != nil {
                        Button {
                            promptMedia = detectedMedia
                            showDownloadPrompt = true
                        } label: {
                            Image(systemName: "arrow.down.circle.fill")
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(.ultraThinMaterial)
            }
            .onAppear { currentURLString = initialURL }
            .onReceive(NotificationCenter.default.publisher(for: .focusMediaDoubleTapped)) { note in
                guard let media = note.object as? DetectedMedia else { return }
                promptMedia = media
                showDownloadPrompt = true
            }
            .onChange(of: detectedMedia) { _, newValue in
                // When a YouTube watch page is opened and media is detected, ask.
                if let media = newValue, isYouTubeWatchPage(currentURLString) {
                    promptMedia = media
                    showDownloadPrompt = true
                }
            }
            .alert("تحميل المقطع؟", isPresented: $showDownloadPrompt) {
                Button("تحميل") {
                    if let media = promptMedia ?? detectedMedia {
                        let name = suggestedName(for: media)
                        dm.enqueueDownload(pageURL: media.pageURL, mediaURL: media.url, suggestedName: name)
                        showSavedBanner = true
                        DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                            showSavedBanner = false
                        }
                    }
                }
                Button("إلغاء", role: .cancel) {}
            } message: {
                Text(promptMedia?.title.isEmpty == false ? (promptMedia?.title ?? "") : "تبي تحفظ هذا المقطع في التحميلات؟")
            }
            .overlay(alignment: .top) {
                if showSavedBanner {
                    Text("تمت إضافة التحميل ✅")
                        .font(.subheadline.bold())
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(.ultraThinMaterial)
                        .clipShape(Capsule())
                        .padding(.top, 8)
                        .transition(.move(edge: .top).combined(with: .opacity))
                }
            }
            .animation(.easeInOut, value: showSavedBanner)
        }
    }

    private var progressBar: some View {
        Group {
            if isLoading {
                ProgressView()
                    .progressViewStyle(.linear)
            } else {
                Color.clear.frame(height: 2)
            }
        }
        .frame(height: 2)
    }

    private func downloadBar(media: DetectedMedia) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "film")
                .foregroundStyle(.blue)
            VStack(alignment: .leading, spacing: 2) {
                Text("تم العثور على مقطع")
                    .font(.subheadline.bold())
                Text(media.url)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer()
            Button("تحميل") {
                promptMedia = media
                showDownloadPrompt = true
            }
            .buttonStyle(.borderedProminent)
        }
        .padding(12)
        .background(Color(.secondarySystemBackground))
    }

    private func isYouTubeWatchPage(_ url: String) -> Bool {
        let lower = url.lowercased()
        return lower.contains("youtube.com/watch") || lower.contains("youtu.be/") || lower.contains("m.youtube.com/shorts/")
    }

    private func suggestedName(for media: DetectedMedia) -> String {
        let base = media.title.isEmpty ? "youtube-video" : media.title
        let cleaned = base
            .replacingOccurrences(of: "/", with: "-")
            .replacingOccurrences(of: ":", with: "-")
            .replacingOccurrences(of: "|", with: "-")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return cleaned.isEmpty ? "video.mp4" : cleaned + ".mp4"
    }
}
