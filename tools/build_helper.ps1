# Builds the mod helper dex (com.gamespace.helper.*), bundling the Shizuku API jars.
#
# Requirements:
#   - JDK 17 (javac)
#   - Android SDK: platforms/android-35/android.jar and build-tools/35.0.0/d8.bat
# Usage:
#   $env:JAVA_HOME      = 'C:\Program Files\Eclipse Adoptium\jdk-17...'
#   $env:ANDROID_SDK_ROOT = 'C:\Android\Sdk'
#   powershell -File tools\build_helper.ps1
# Output: helper/dex/classes.dex (merged into the APK as classes8.dex)

$ErrorActionPreference = 'Continue'
$repo = Split-Path -Parent $PSScriptRoot
$jdk  = $env:JAVA_HOME
$sdk  = $env:ANDROID_SDK_ROOT
if (-not $sdk) { $sdk = $env:ANDROID_HOME }
if (-not $sdk) { $sdk = 'C:\Android\Sdk' }

$src    = Join-Path $repo 'helper\src'
$libs   = Join-Path $repo 'helper\shizuku_libs'
$out    = Join-Path $repo 'helper\classes'
$dexout = Join-Path $repo 'helper\dex'
$aj     = Join-Path $sdk 'platforms\android-35\android.jar'
$d8     = Join-Path $sdk 'build-tools\35.0.0\d8.bat'

Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $out | Out-Null

$cp = "$aj;$libs\api.jar;$libs\aidl.jar;$libs\shared.jar;$libs\provider.jar"
$srcFiles = Get-ChildItem $src -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
$javacLog = & "$jdk\bin\javac.exe" -source 8 -target 8 -encoding UTF-8 -bootclasspath $aj -classpath $cp -d $out $srcFiles 2>&1
$jc = $LASTEXITCODE
$javacLog | Where-Object { $_ -match 'error' } | Select-Object -First 10 | ForEach-Object { $_ }
"javac=$jc"
if ($jc -ne 0) { exit 1 }

Remove-Item $dexout -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $dexout | Out-Null

$cls = Get-ChildItem $out -Recurse -Filter *.class | Select-Object -ExpandProperty FullName
$all = @($cls) + @("$libs\api.jar", "$libs\aidl.jar", "$libs\shared.jar", "$libs\provider.jar")
$d8Log = & $d8 --min-api 26 --lib $aj --output $dexout $all 2>&1
$dk = $LASTEXITCODE
$d8Log | Select-Object -First 8 | ForEach-Object { $_ }
"d8=$dk"
if ($dk -ne 0) { exit 1 }
Get-ChildItem $dexout | Select-Object Name, Length, LastWriteTime
