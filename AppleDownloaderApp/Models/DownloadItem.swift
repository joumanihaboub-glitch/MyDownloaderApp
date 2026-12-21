import Foundation

enum DownloadStatus: String, Codable {
    case queued
    case downloading
    case completed
    case failed
}

struct DownloadItem: Identifiable, Codable, Equatable {
    let id: UUID
    let sourcePage: String
    let fileURLString: String
    var fileName: String
    var status: DownloadStatus
    var progress: Double
    var localFilePath: String?
    var createdAt: Date

    init(
        id: UUID = UUID(),
        sourcePage: String,
        fileURLString: String,
        fileName: String,
        status: DownloadStatus = .queued,
        progress: Double = 0,
        localFilePath: String? = nil,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.sourcePage = sourcePage
        self.fileURLString = fileURLString
        self.fileName = fileName
        self.status = status
        self.progress = progress
        self.localFilePath = localFilePath
        self.createdAt = createdAt
    }
}
