param(
    [string]$Repo = 'Viciy2023/mpv-android',
    [string]$Tag = 'onefilm-mpv-native',
    [switch]$VerifyOnly
)

# 下载 FongMi libmpv 内置原生依赖（通过 GitHub Actions 交叉编译，非 OneFilm APK 发版产物），
# 解压到 media3compat/src/main/jniLibs/<abi>/ 并校验 build-info.json 的 SHA-256。
# 说明：.so 文件不入 git（已在 .gitignore 忽略 media3compat/src/main/jniLibs/），克隆分支后先运行本脚本拉取。
$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$tmpDir = Join-Path $env:TEMP ("onefilm-mpv-native-" + (Get-Date -Format 'yyyyMMddHHmmss'))
New-Item -ItemType Directory -Force -Path $tmpDir | Out-Null

function Find-LlvmStrip {
    $candidates = @()
    if ($env:ANDROID_HOME) { $candidates += Join-Path $env:ANDROID_HOME 'ndk' }
    $candidates += 'D:\android_sdk\ndk'
    foreach ($dir in $candidates) {
        if (Test-Path $dir) {
            $found = Get-ChildItem $dir -Filter 'llvm-strip.exe' -Recurse -ErrorAction SilentlyContinue |
                Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
            if ($found) { return $found }
        }
    }
    return $null
}

try {
    Push-Location $tmpDir
    Write-Host "Downloading native bundle from $Repo release $Tag ..."
    gh release download $Tag --repo $Repo --pattern 'libmpv-fongmi-native.zip' --pattern 'build-info.json' --clobber
    if ($LASTEXITCODE -ne 0) { throw "gh release download failed ($LASTEXITCODE)" }

    $info = Get-Content (Join-Path $tmpDir 'build-info.json') -Raw -Encoding UTF8 | ConvertFrom-Json
    $hash = (Get-FileHash (Join-Path $tmpDir 'libmpv-fongmi-native.zip') -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($info.sha256 -and $hash -ne $info.sha256.ToLowerInvariant()) {
        throw "SHA-256 mismatch: expected $($info.sha256), got $hash"
    }
    Write-Host "SHA-256 OK: $hash"
    Write-Host "mpv commit: $($info.mpvCommit), android API: $($info.androidPlatform)"

    if ($VerifyOnly) { return }

    $extract = Join-Path $tmpDir 'extract'
    Expand-Archive -Path (Join-Path $tmpDir 'libmpv-fongmi-native.zip') -DestinationPath $extract -Force

    $stripTool = Find-LlvmStrip
    $destJni = Join-Path $repoRoot 'media3compat\src\main\jniLibs'
    foreach ($abi in @('arm64-v8a', 'armeabi-v7a')) {
        $srcAbi = Join-Path $extract "jniLibs\$abi"
        if (-not (Test-Path $srcAbi)) { throw "zip missing ABI folder $abi" }
        $dstAbi = Join-Path $destJni $abi
        if (Test-Path $dstAbi) { Remove-Item $dstAbi -Recurse -Force }
        New-Item -ItemType Directory -Force -Path $dstAbi | Out-Null
        Copy-Item (Join-Path $srcAbi '*.so') $dstAbi -Force

        # 旧包里的 libc++_shared.so 带调试段（约 9MB），脱壳后约 1.3MB（新包服务端已脱壳，此处幂等）
        $cxxSo = Join-Path $dstAbi 'libc++_shared.so'
        if ($stripTool -and (Test-Path $cxxSo)) {
            & $stripTool --strip-unneeded $cxxSo
        }
        Write-Host ("[$abi] " + ((Get-ChildItem $dstAbi -Filter '*.so').Name -join ', '))
    }

    Copy-Item (Join-Path $tmpDir 'build-info.json') (Join-Path $destJni 'mpv-build-info.json') -Force
    Write-Host "Native libraries installed to $destJni"
}
finally {
    Pop-Location -ErrorAction SilentlyContinue
    if (Test-Path $tmpDir) { Remove-Item $tmpDir -Recurse -Force -ErrorAction SilentlyContinue }
}
