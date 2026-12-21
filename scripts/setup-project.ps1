# setup-project.ps1
# Prepares the iOS app source into a folder/zip you can move to a Mac for Xcode build.
# Run from PowerShell in project root:
#   powershell -ExecutionPolicy Bypass -File .\scripts\setup-project.ps1

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$src = Join-Path $root "AppleDownloaderApp"
$destRoot = Join-Path $root "MyDownloaderApp-Xcode"
$appDest = Join-Path $destRoot "MyDownloaderApp"

if (-not (Test-Path $src)) {
    throw "AppleDownloaderApp folder not found: $src"
}

if (Test-Path $destRoot) {
    Remove-Item -Recurse -Force $destRoot
}

New-Item -ItemType Directory -Force -Path $appDest | Out-Null
Copy-Item -Path (Join-Path $src "*") -Destination $appDest -Recurse -Force

$readme = @"
PUT THIS ON A MAC, THEN:
1) Xcode > Create New Project > iOS App
2) Product Name: MyDownloaderApp | Interface: SwiftUI | Language: Swift
3) Delete template ContentView.swift and template app file
4) Drag all files from MyDownloaderApp/ into Xcode project (Copy items if needed)
5) Check Signing & Capabilities (Apple ID team)
6) Connect iPhone and press Run
"@
Set-Content -Path (Join-Path $destRoot "PUT_ON_MAC_README.txt") -Value $readme -Encoding UTF8

$zipPath = Join-Path $root "MyDownloaderApp-Xcode.zip"
if (Test-Path $zipPath) { Remove-Item -Force $zipPath }
Compress-Archive -Path $destRoot -DestinationPath $zipPath -Force

Write-Host "Done." -ForegroundColor Green
Write-Host "Folder: $destRoot"
Write-Host "Zip:    $zipPath"
