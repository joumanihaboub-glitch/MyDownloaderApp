import SwiftUI
import QuickLook

struct DownloadsView: View {
    @EnvironmentObject private var dm: DownloadManager
    @State private var manualURL: String = ""
    @State private var previewItem: PreviewItem?

    var body: some View {
        NavigationStack {
            VStack(spacing: 10) {
                manualBar
                downloadsList
            }
            .navigationTitle("التحميلات")
            .toolbar { EditButton() }
            .alert("تنبيه", isPresented: Binding(
                get: { dm.lastError != nil },
                set: { if !$0 { dm.lastError = nil } }
            )) {
                Button("حسنًا", role: .cancel) { dm.lastError = nil }
            } message: {
                Text(dm.lastError ?? "")
            }
            .sheet(item: $previewItem) { item in
                QuickLookPreview(url: item.url)
            }
        }
    }

    private var manualBar: some View {
        HStack(spacing: 8) {
            TextField("الصق رابط فيديو مباشر...", text: $manualURL)
                .textFieldStyle(.roundedBorder)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
            Button("تنزيل") {
                let url = manualURL.trimmingCharacters(in: .whitespacesAndNewlines)
                guard !url.isEmpty else { return }
                dm.enqueueDownload(pageURL: url, mediaURL: url)
                manualURL = ""
            }
            .buttonStyle(.borderedProminent)
        }
        .padding(.horizontal)
        .padding(.top, 8)
    }

    private var downloadsList: some View {
        List {
            if dm.items.isEmpty {
                VStack(spacing: 8) {
                    Image(systemName: "arrow.down.circle")
                        .font(.system(size: 40))
                        .foregroundStyle(.secondary)
                    Text("ما فيه تحميلات")
                        .font(.headline)
                    Text("افتح YouTube من تبويب المواقع وحمّل مقطع")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity, minHeight: 160)
            } else {
                ForEach(dm.items) { item in
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text(item.fileName)
                                .font(.headline)
                                .lineLimit(1)
                            Spacer()
                            statusBadge(item.status)
                        }

                        if item.status == .downloading || item.status == .queued {
                            ProgressView(value: item.progress)
                            Text("\(Int(item.progress * 100))%")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }

                        if item.status == .completed, let local = dm.localURL(for: item) {
                            HStack {
                                Text(local.lastPathComponent)
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                                Spacer()
                                Button("فتح") { previewItem = PreviewItem(url: local) }
                                    .buttonStyle(.bordered)
                            }
                        }

                        if item.status == .failed {
                            Text(item.fileURLString)
                                .font(.caption2)
                                .foregroundStyle(.secondary)
                                .lineLimit(1)
                        }
                    }
                    .padding(.vertical, 4)
                }
                .onDelete(perform: dm.delete)
            }
        }
        .listStyle(.plain)
    }

    private func statusBadge(_ status: DownloadStatus) -> some View {
        let (text, color): (String, Color) = {
            switch status {
            case .queued: return ("بالانتظار", .orange)
            case .downloading: return ("جاري التحميل", .blue)
            case .completed: return ("مكتمل", .green)
            case .failed: return ("فشل", .red)
            }
        }()
        return Text(text)
            .font(.caption)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(color.opacity(0.12))
            .foregroundStyle(color)
            .clipShape(Capsule())
    }
}

private struct QuickLookPreview: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context: Context) -> QLPreviewController {
        let controller = QLPreviewController()
        controller.dataSource = context.coordinator
        return controller
    }

    func updateUIViewController(_ uiViewController: QLPreviewController, context: Context) {}

    func makeCoordinator() -> Coordinator {
        Coordinator(url: url)
    }

    final class Coordinator: NSObject, QLPreviewControllerDataSource {
        let url: URL
        init(url: URL) { self.url = url }
        func numberOfPreviewItems(in controller: QLPreviewController) -> Int { 1 }
        func previewController(_ controller: QLPreviewController, previewItemAt index: Int) -> QLPreviewItem {
            url as NSURL
        }
    }
}

private struct PreviewItem: Identifiable {
    let url: URL
    var id: String { url.absoluteString }
}
