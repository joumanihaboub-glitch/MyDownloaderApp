import SwiftUI

struct SiteLink: Identifiable {
    let id = UUID()
    let name: String
    let subtitle: String
    let url: String
    let systemImage: String
    let tint: Color
}

struct SitesView: View {
    private let sites: [SiteLink] = [
        SiteLink(
            name: "YouTube",
            subtitle: "افتح وابحث عن المقطع اللي يعجبك",
            url: "https://m.youtube.com",
            systemImage: "play.rectangle.fill",
            tint: .red
        )
    ]

    @State private var selectedSite: SiteLink?

    var body: some View {
        NavigationStack {
            List {
                Section("المواقع") {
                    ForEach(sites) { site in
                        Button {
                            selectedSite = site
                        } label: {
                            HStack(spacing: 14) {
                                ZStack {
                                    RoundedRectangle(cornerRadius: 12)
                                        .fill(site.tint.opacity(0.12))
                                        .frame(width: 52, height: 52)
                                    Image(systemName: site.systemImage)
                                        .font(.system(size: 24))
                                        .foregroundStyle(site.tint)
                                }

                                VStack(alignment: .leading, spacing: 4) {
                                    Text(site.name)
                                        .font(.headline)
                                        .foregroundStyle(.primary)
                                    Text(site.subtitle)
                                        .font(.subheadline)
                                        .foregroundStyle(.secondary)
                                }

                                Spacer()
                                Image(systemName: "chevron.left")
                                    .foregroundStyle(.tertiary)
                            }
                            .padding(.vertical, 4)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .navigationTitle("المواقع")
            .fullScreenCover(item: $selectedSite) { site in
                BrowserView(siteName: site.name, initialURL: site.url)
            }
        }
    }
}
