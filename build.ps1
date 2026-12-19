$ErrorActionPreference = "Stop"

$Root = $PSScriptRoot
$Sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
$BuildTools = Join-Path $Sdk "build-tools\34.0.0"
$PlatformJar = Join-Path $Sdk "platforms\android-34\android.jar"

$Aapt2 = Join-Path $BuildTools "aapt2.exe"
$D8 = Join-Path $BuildTools "d8.bat"
$Zipalign = Join-Path $BuildTools "zipalign.exe"
$Apksigner = Join-Path $BuildTools "apksigner.bat"

$ManifestPath = Join-Path $Root "AndroidManifest.xml"
$ManifestText = Get-Content $ManifestPath -Raw
if ($ManifestText -match 'android:versionName="([^"]+)"') {
  $Version = $Matches[1]
} else {
  $Version = "1.0.0"
}

$BuildDir = Join-Path $Root "build"
$ResCompiledZip = Join-Path $BuildDir "res.zip"
$ObjDir = Join-Path $BuildDir "obj"
$DexDir = Join-Path $BuildDir "dex"
$KeystoreDir = Join-Path $Root "keystore"
$Keystore = Join-Path $KeystoreDir "har-browser-release.jks"
$UnalignedApk = Join-Path $BuildDir "app-unaligned.apk"
$AlignedApk = Join-Path $BuildDir "app-aligned.apk"
$VersionedApk = Join-Path $Root "traceweb-v$Version.apk"

if (Test-Path $BuildDir) { Remove-Item $BuildDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $ObjDir, $DexDir, $KeystoreDir | Out-Null

Write-Host "Building TraceWeb v$Version..."
Write-Host "1. Compiling & linking manifest + icons with aapt2..."
$ResDir = Join-Path $Root "res"
if (Test-Path $ResDir) {
  & $Aapt2 compile --dir $ResDir -o $ResCompiledZip
  if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }
  & $Aapt2 link --manifest $ManifestPath -I $PlatformJar -R $ResCompiledZip -o $UnalignedApk --auto-add-overlay
} else {
  & $Aapt2 link --manifest $ManifestPath -I $PlatformJar -o $UnalignedApk --auto-add-overlay
}
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "2. Compiling Java sources..."
$JavaFiles = Get-ChildItem -Path (Join-Path $Root "src") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 --release 11 -classpath $PlatformJar -d $ObjDir @JavaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "3. Converting classes to DEX with d8..."
$ClassFiles = Get-ChildItem -Path $ObjDir -Recurse -Filter "*.class" | ForEach-Object { $_.FullName }
& $D8 --lib $PlatformJar --min-api 24 --output $DexDir @ClassFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "4. Adding classes.dex to APK..."
Push-Location $DexDir
try {
  & jar uf $UnalignedApk classes.dex
  if ($LASTEXITCODE -ne 0) { throw "jar uf failed" }
} finally {
  Pop-Location
}

Write-Host "5. Aligning APK with zipalign..."
& $Zipalign -f 4 $UnalignedApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

Write-Host "6. Signing APK with persistent keystore ($Keystore)..."
if (-not (Test-Path $Keystore)) {
  & keytool -genkeypair -v -keystore $Keystore -alias harbrowser -keyalg RSA -keysize 2048 -validity 10000 -storepass harbrowser123 -keypass harbrowser123 -dname "CN=HAR Browser,O=FS,C=US" | Out-Null
}
& $Apksigner sign --ks $Keystore --ks-pass pass:harbrowser123 --key-pass pass:harbrowser123 --out $VersionedApk $AlignedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed" }

& $Apksigner verify --print-certs $VersionedApk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

Get-Item $VersionedApk | Select-Object Name, Length
