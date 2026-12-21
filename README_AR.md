# MyDownloaderApp (iOS)

تطبيق iOS بأسلوب DManager:
- تبويب **التحميلات**: يعرض الملفات المحملة + شريط تقدم + فتح الملف.
- تبويب **المواقع**: فيه YouTube، يفتح داخل التطبيق.
- تبويب **الإعدادات**: مسار الحفظ ومسح الملفات.
- داخل المتصفح: يلتقط روابط الفيديو المباشرة ويعرض سؤال "تحميل المقطع؟" عند الضغط المزدوج/اكتشاف المقطع.

## وين أحط الملفات (مهم)

المشروع جاهز هنا:
- `AppleDownloaderApp/` = كل ملفات السورس (Swift/SwiftUI).

داخل Xcode لازم تكون البنية كذا:

```text
MyDownloaderApp (اسم مشروع Xcode)
└── MyDownloaderApp (مجلد الملفات)
    ├── MyDownloaderApp.swift
    ├── Info.plist
    ├── Models/
    │   └── DownloadItem.swift
    ├── Store/
    │   └── DownloadManager.swift
    ├── Views/
    │   ├── MainTabView.swift
    │   ├── DownloadsView.swift
    │   ├── SitesView.swift
    │   ├── BrowserView.swift
    │   └── SettingsView.swift
    └── Web/
        └── BrowserWebView.swift
```

## الطريقة الأسهل من Windows (عشان تنقله لجوالك)

أنت على Windows، وبناء تطبيق iOS يحتاج Xcode (على Mac). الطريق العملي:

### 1) جهّز ملف النقل
شغّل السكربت هذا في PowerShell داخل مجلد المشروع:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup-project.ps1
```

هذا يعطيك:
- `MyDownloaderApp-Xcode.zip` (جاهز للنقل)

### 2) انقله إلى Mac (أو Mac سحابي)
انقل ملف `MyDownloaderApp-Xcode.zip` (USB / Google Drive / أي طريقة).

### 3) ابنِ التطبيق على Mac (Xcode)
1. افتح Xcode > **Create New Project** > **iOS App**.
2. الإعدادات:
   - Product Name: `MyDownloaderApp`
   - Interface: `SwiftUI`
   - Language: `Swift`
3. احذف ملفات القالب الافتراضية (مثل `ContentView.swift` والـ App الافتراضي) من المشروع.
4. اسحب محتويات مجلد `MyDownloaderApp` (من داخل zip) إلى Xcode.
5. في نافذة الإضافة:
   - فعّل **Copy items if needed**
   - فعّل **Create groups**
   - اختر Target: `MyDownloaderApp`
6. افتح إعدادات Target > Info وتأكد من وجود مفاتيح `Info.plist` (أو استخدم الملف المرفق).
7. وصّل iPhone بالـ USB.
8. من Signing & Capabilities:
   - فعّل Automatically manage signing
   - اختر Team (Apple ID مجاني يكفي للتجربة على جهازك)
9. اختر جهاز iPhone من أعلى Xcode واضغط **Run**.

### 4) التثبيت على الجوال
- أسهل شيء: تشغيل مباشر من Xcode على iPhone (Developer Mode مفعّل على iOS).
- بديل: عمل Archive ثم توزيع/TestFlight (يحتاج حساب Apple Developer مدفوع للتوزيع العام).

## ملاحظات سريعة
- المتصفح المدمج يلتقط الروابط المباشرة (mp4/m3u8/mov...). اضغط زر التحميل أو اضغط دبل على الفيديو لما يطلع لك تنبيه.
- إذا عندك رابط مباشر، الصقه في خانة "الصق رابط فيديو مباشر..." بتبويب التحميلات.
- زر "فتح" يفتح الملف المحفوظ داخل التطبيق. الملفات تنحفظ في Documents/Downloads.
