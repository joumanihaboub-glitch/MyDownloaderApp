# package-for-mac.ps1
# يضغط المشروع للنقل (للإيميل/سحابة/USB)
# تشغيل:
#   powershell -ExecutionPolicy Bypass -File .\scripts\package-for-mac.ps1

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$zipPath = Join-Path $root "AppleDownloaderApp-source.zip"
if (Test-Path $zipPath) { Remove-Item -Force $zipPath }
Compress-Archive -Path (Join-Path $root "AppleDownloaderApp") -DestinationPath $zipPath -Force
Write-Host "تم إنشاء: $zipPath" -ForegroundColor Green
