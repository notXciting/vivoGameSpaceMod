# Zipaligns and signs the rebuilt APK with your own keystore (the keystore is NOT part of the repo).
#
# Usage:
#   powershell -File tools\sign.ps1 -Keystore C:\path\my-release.jks -KeyAlias mykey `
#             -StorePass <pass> -KeyPass <pass>
# Defaults: in  = extraction/unsigned_with_helper.apk
#           out = GameSpace-Extracted.apk
param(
    [Parameter(Mandatory = $true)][string]$Keystore,
    [Parameter(Mandatory = $true)][string]$KeyAlias,
    [Parameter(Mandatory = $true)][string]$StorePass,
    [Parameter(Mandatory = $true)][string]$KeyPass,
    [string]$InApk = '',
    [string]$OutApk = ''
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$sdk  = $env:ANDROID_SDK_ROOT
if (-not $sdk) { $sdk = $env:ANDROID_HOME }
if (-not $sdk) { $sdk = 'C:\Android\Sdk' }
$bt   = Join-Path $sdk 'build-tools\35.0.0'

if (-not $InApk)  { $InApk  = Join-Path $repo 'extraction\unsigned_with_helper.apk' }
if (-not $OutApk) { $OutApk = Join-Path $repo 'GameSpace-Extracted.apk' }
$aligned = Join-Path $repo 'extraction\aligned.apk'

& "$bt\zipalign.exe" -f -p 4 $InApk $aligned
& "$bt\apksigner.bat" sign --ks $Keystore --ks-key-alias $KeyAlias `
    --ks-pass "pass:$StorePass" --key-pass "pass:$KeyPass" `
    --out $OutApk $aligned
"Signed: $OutApk (" + (Get-Item $OutApk).Length + " bytes)"
