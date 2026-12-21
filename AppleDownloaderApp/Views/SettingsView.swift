import SwiftUI

struct SettingsView: View {
    @EnvironmentObject private var dm: DownloadManager
    @State private var showClearConfirm = false

    var body: some View {
        NavigationStack {
            List {
                Section("التخزين") {
                    LabeledContent("عدد الملفات", value: "\(dm.items.count)")
                    VStack(alignment: .leading, spacing: 6) {
                        Text("مسار الحفظ")
                            .font(.subheadline)
                        Text(dm.downloadsFolder().path)
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                            .textSelection(.enabled)
                    }
                    .padding(.vertical, 4)
                }

                Section("إدارة") {
                    Button(role: .destructive) {
                        showClearConfirm = true
                    } label: {
                        Label("مسح كل التحميلات", systemImage: "trash")
                    }
                }

                Section("ملاحظة") {
                    Text("التطبيق يفتح YouTube داخل المتصفح المدمج، ويكتشف روابط الفيديو المباشرة (mp4/m3u8/mov...) ويعرض زر التحميل. للروابط المباشرة الصقها في خانة التحميلات.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("الإعدادات")
            .confirmationDialog("مسح كل التحميلات؟", isPresented: $showClearConfirm, titleVisibility: .visible) {
                Button("مسح الكل", role: .destructive) {
                    dm.clearAll()
                }
                Button("إلغاء", role: .cancel) {}
            } message: {
                Text("سيتم حذف السجل والملفات المحفوظة.")
            }
        }
    }
}
