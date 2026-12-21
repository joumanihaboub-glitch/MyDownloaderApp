import SwiftUI

struct MainTabView: View {
    var body: some View {
        TabView {
            DownloadsView()
                .tabItem {
                    Label("التحميلات", systemImage: "arrow.down.circle.fill")
                }

            SitesView()
                .tabItem {
                    Label("المواقع", systemImage: "globe")
                }

            SettingsView()
                .tabItem {
                    Label("الإعدادات", systemImage: "gearshape.fill")
                }
        }
    }
}
