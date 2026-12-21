import Foundation
import SwiftUI

@MainActor
final class DownloadManager: NSObject, ObservableObject {
    @Published private(set) var items: [DownloadItem] = []
    @Published var lastError: String?

    private let storageKey = "focus.downloads.v1"
    private lazy var session: URLSession = {
        let config = URLSessionConfiguration.default
        config.waitsForConnectivity = true
        return URLSession(configuration: config, delegate: self, delegateQueue: nil)
    }()

    private var taskMap: [Int: UUID] = [:] // URLSessionTask.taskIdentifier -> DownloadItem.id

    override init() {
        super.init()
        load()
    }

    func enqueueDownload(pageURL: String, mediaURL: String, suggestedName: String? = nil) {
        guard let url = URL(string: mediaURL) else {
            lastError = "الرابط غير صالح"
            return
        }

        let name = sanitizeFileName(
            suggestedName?.isEmpty == false ? suggestedName! : url.lastPathComponent.isEmpty ? "video-\(Int(Date().timeIntervalSince1970)).mp4" : url.lastPathComponent
        )

        if items.contains(where: { $0.fileURLString == mediaURL && ($0.status == .downloading || $0.status == .queued) }) {
            lastError = "هذا الملف قيد التحميل بالفعل"
            return
        }

        let item = DownloadItem(sourcePage: pageURL, fileURLString: mediaURL, fileName: name, status: .queued, progress: 0)
        items.insert(item, at: 0)
        save()

        var request = URLRequest(url: url)
        request.setValue("Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1", forHTTPHeaderField: "User-Agent")
        if let page = URL(string: pageURL) {
            request.setValue(page.absoluteString, forHTTPHeaderField: "Referer")
        }

        let task = session.downloadTask(with: request)
        taskMap[task.taskIdentifier] = item.id
        update(itemID: item.id) { $0.status = .downloading; $0.progress = 0.01 }
        task.resume()
    }

    func delete(at offsets: IndexSet) {
        let toDelete = offsets.map { items[$0] }
        for item in toDelete {
            if let path = item.localFilePath {
                try? FileManager.default.removeItem(atPath: path)
            }
        }
        items.remove(atOffsets: offsets)
        save()
    }

    func clearAll() {
        for item in items {
            if let path = item.localFilePath {
                try? FileManager.default.removeItem(atPath: path)
            }
        }
        items.removeAll()
        save()
    }

    func localURL(for item: DownloadItem) -> URL? {
        guard let path = item.localFilePath else { return nil }
        return URL(fileURLWithPath: path)
    }

    func documentsDirectory() -> URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    }

    func downloadsFolder() -> URL {
        let dir = documentsDirectory().appendingPathComponent("Downloads", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    private func update(itemID: UUID, mutate: (inout DownloadItem) -> Void) {
        guard let idx = items.firstIndex(where: { $0.id == itemID }) else { return }
        mutate(&items[idx])
        save()
    }

    private func sanitizeFileName(_ name: String) -> String {
        let cleaned = name
            .replacingOccurrences(of: "/", with: "-")
            .replacingOccurrences(of: ":", with: "-")
            .replacingOccurrences(of: "?", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if cleaned.isEmpty { return "video-\(UUID().uuidString.prefix(6)).mp4" }
        if cleaned.contains(".") { return cleaned }
        return cleaned + ".mp4"
    }

    private func save() {
        do {
            let data = try JSONEncoder().encode(items)
            UserDefaults.standard.set(data, forKey: storageKey)
        } catch {
            // Keep in-memory state.
        }
    }

    private func load() {
        guard let data = UserDefaults.standard.data(forKey: storageKey) else { return }
        do {
            items = try JSONDecoder().decode([DownloadItem].self, from: data)
        } catch {
            items = []
        }
    }
}

extension DownloadManager: URLSessionDownloadDelegate {
    nonisolated func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask,
                                didFinishDownloadingTo location: URL) {
        let taskID = downloadTask.taskIdentifier
        let suggested = downloadTask.response?.suggestedFilename

        Task { @MainActor in
            guard let itemID = self.taskMap[taskID],
                  let idx = self.items.firstIndex(where: { $0.id == itemID }) else { return }

            let fm = FileManager.default
            let docs = self.downloadsFolder()

            let baseName = self.sanitizeFileName(suggested ?? self.items[idx].fileName)
            let dest = docs.appendingPathComponent(baseName)
            let finalDest = self.uniqueDestination(for: dest)

            do {
                if fm.fileExists(atPath: finalDest.path) {
                    try fm.removeItem(at: finalDest)
                }
                try fm.moveItem(at: location, to: finalDest)
                self.items[idx].fileName = finalDest.lastPathComponent
                self.items[idx].localFilePath = finalDest.path
                self.items[idx].status = .completed
                self.items[idx].progress = 1.0
            } catch {
                self.items[idx].status = .failed
                self.lastError = "فشل حفظ الملف"
            }
            self.taskMap.removeValue(forKey: taskID)
            self.save()
        }
    }

    nonisolated func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask,
                                didWriteData bytesWritten: Int64,
                                totalBytesWritten: Int64,
                                totalBytesExpectedToWrite: Int64) {
        let taskID = downloadTask.taskIdentifier
        let progress: Double = totalBytesExpectedToWrite > 0
            ? Double(totalBytesWritten) / Double(totalBytesExpectedToWrite)
            : 0

        Task { @MainActor in
            guard let itemID = self.taskMap[taskID],
                  let idx = self.items.firstIndex(where: { $0.id == itemID }) else { return }
            self.items[idx].progress = max(0.01, progress)
            self.items[idx].status = .downloading
        }
    }

    nonisolated func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard let error else { return }
        let taskID = task.taskIdentifier
        Task { @MainActor in
            guard let itemID = self.taskMap[taskID],
                  let idx = self.items.firstIndex(where: { $0.id == itemID }) else { return }
            self.items[idx].status = .failed
            self.lastError = error.localizedDescription
            self.taskMap.removeValue(forKey: taskID)
            self.save()
        }
    }

    private func uniqueDestination(for url: URL) -> URL {
        let fm = FileManager.default
        if !fm.fileExists(atPath: url.path) { return url }
        let base = url.deletingPathExtension().lastPathComponent
        let ext = url.pathExtension
        let dir = url.deletingLastPathComponent()
        for i in 1...999 {
            let candidate = dir.appendingPathComponent("\(base)-\(i)").appendingPathExtension(ext)
            if !fm.fileExists(atPath: candidate.path) { return candidate }
        }
        return dir.appendingPathComponent("\(base)-\(UUID().uuidString.prefix(4))").appendingPathExtension(ext)
    }
}
