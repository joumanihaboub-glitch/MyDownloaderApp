import SwiftUI

@main
struct MyDownloaderApp: App {
    @StateObject private var downloadManager = DownloadManager()

    var body: some Scene {
        WindowGroup {
            MainTabView()
                .environmentObject(downloadManager)
        }
    }
}
