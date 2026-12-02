param(
    [string]$JdkHome = $env:JAVA_HOME,
    [string]$ForgeJar = "",
    [string]$AsmJar = "",
    [string]$GsonJar = "",
    [string]$Output = ""
)

$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path

if (-not $JdkHome) { throw "请用 -JdkHome 指定 JDK 8 或更高版本目录，或先设置 JAVA_HOME。" }
if (-not $ForgeJar) { $ForgeJar = Join-Path $env:USERPROFILE ".lunarclient\offline\multiver\Forge_v1_8.jar" }
if (-not $AsmJar) { $AsmJar = Join-Path $Root "libs\asm-9.7.1.jar" }
if (-not $GsonJar) { $GsonJar = Join-Path $Root "libs\gson-2.8.9.jar" }
if (-not $Output) { $Output = Join-Path $Root "build\LunarChinese.jar" }

foreach ($p in @($JdkHome, $ForgeJar, $AsmJar, $GsonJar)) {
    if (-not (Test-Path -LiteralPath $p)) { throw "找不到依赖：$p" }
}
$javac = Join-Path $JdkHome "bin\javac.exe"
if (-not (Test-Path -LiteralPath $javac)) { throw "JDK 目录里没有 javac.exe：$JdkHome" }

$Build = Join-Path $Root "build"
$StubOut = Join-Path $Build "stubs"
$ClassOut = Join-Path $Build "classes"
$AsmTmp = Join-Path $Build "asm"
$Stage = Join-Path $Build "stage"
foreach ($d in @($Build, $StubOut, $ClassOut, $AsmTmp, $Stage)) {
    if (Test-Path -LiteralPath $d) { Remove-Item -LiteralPath $d -Recurse -Force }
}
New-Item -ItemType Directory -Force -Path $StubOut, $ClassOut, $AsmTmp, $Stage | Out-Null

# 1. 编译只用于编译期的空签名，不打包
$stubFiles = (Get-ChildItem -Path (Join-Path $Root "stubs\src") -Recurse -Filter *.java).FullName
$ErrorActionPreference = "Continue"
& $javac -encoding UTF-8 -source 8 -target 8 -Xlint:none -proc:none -d $StubOut $stubFiles 2>&1 | ForEach-Object { Write-Host $_ }
$stubCode = $LASTEXITCODE
$ErrorActionPreference = "Stop"
if ($stubCode -ne 0) { throw "stubs 编译失败" }

# 2. 编译模组和 agent
$srcFiles = (Get-ChildItem -Path (Join-Path $Root "src\main\java") -Recurse -Filter *.java).FullName
$cp = "$StubOut;$ForgeJar;$AsmJar;$GsonJar"
$ErrorActionPreference = "Continue"
& $javac -encoding UTF-8 -source 8 -target 8 -Xlint:none -proc:none -cp $cp -sourcepath (Join-Path $Root "src\main\java") -d $ClassOut $srcFiles 2>&1 | ForEach-Object { Write-Host $_ }
$srcCode = $LASTEXITCODE
$ErrorActionPreference = "Stop"
if ($srcCode -ne 0) { throw "源码编译失败" }

# 3. 资源
Copy-Item -Path (Join-Path $Root "src\main\resources\*") -Destination $Stage -Recurse -Force

# 4. 只复制运行时类；stubs 不进入 jar
New-Item -ItemType Directory -Force -Path (Join-Path $Stage "lunarzh") | Out-Null
Copy-Item -Path (Join-Path $ClassOut "lunarzh\*") -Destination (Join-Path $Stage "lunarzh") -Recurse -Force
$bridgeDir = Join-Path $Stage "com\moonsworth\lunar\client\l\f\c"
New-Item -ItemType Directory -Force -Path $bridgeDir | Out-Null
Copy-Item -LiteralPath (Join-Path $ClassOut "com\moonsworth\lunar\client\l\f\c\LunarZhBridge.class") -Destination $bridgeDir -Force

# 5. 把 ASM 解进 jar，运行期不依赖游戏自带 ASM 版本
Add-Type -AssemblyName System.IO.Compression.FileSystem
[System.IO.Compression.ZipFile]::ExtractToDirectory($AsmJar, $AsmTmp)
Copy-Item -Path (Join-Path $AsmTmp "org") -Destination (Join-Path $Stage "org") -Recurse -Force

# 6. 元数据
$mcmod = @'
[{"modid":"lunarzh","name":"LunarChinese","description":"Native Simplified Chinese localization for Lunar Client 1.8.9 (language table injection, web UI translation and CFont replacement).","version":"3.3.1Beta7","mcversion":"1.8.9","authorList":["Trusler, Xi_mizuiro"],"credits":"Trusler / Xi_mizuiro (XXXi)","clientSideOnly":true,"logoFile":"logo.png"}]
'@
[IO.File]::WriteAllText((Join-Path $Stage "mcmod.info"), $mcmod, (New-Object System.Text.UTF8Encoding($false)))

$manifest = "Manifest-Version: 1.0`r`nPremain-Class: lunarzh.agent.LunarZhAgent`r`nAgent-Class: lunarzh.agent.LunarZhAgent`r`nCan-Retransform-Classes: true`r`nCan-Redefine-Classes: true`r`n`r`n"
$metaInf = Join-Path $Stage "META-INF"
New-Item -ItemType Directory -Force -Path $metaInf | Out-Null
[IO.File]::WriteAllText((Join-Path $metaInf "MANIFEST.MF"), $manifest, (New-Object System.Text.UTF8Encoding($false)))
Copy-Item -LiteralPath (Join-Path $Root "LICENSE") -Destination (Join-Path $metaInf "LICENSE.txt") -Force
Copy-Item -LiteralPath (Join-Path $Root "licenses\ASM.txt") -Destination (Join-Path $metaInf "ASM-LICENSE.txt") -Force
Copy-Item -LiteralPath (Join-Path $Root "THIRD_PARTY_NOTICES.md") -Destination (Join-Path $metaInf "THIRD_PARTY_NOTICES.txt") -Force

# 7. 打包（手动写 zip，保证条目分隔符是 / ，PowerShell 5 的 CreateFromDirectory 会写成 \ 导致 jar 损坏）
if (Test-Path -LiteralPath $Output) { Remove-Item -LiteralPath $Output -Force }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Output) | Out-Null
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($Output, [System.IO.Compression.ZipArchiveMode]::Create)
try {
    $base = (Resolve-Path -LiteralPath $Stage).Path
    Get-ChildItem -LiteralPath $Stage -Recurse -File | ForEach-Object {
        $rel = $_.FullName.Substring($base.Length + 1).Replace('\', '/')
        $entry = $zip.CreateEntry($rel, [System.IO.Compression.CompressionLevel]::Optimal)
        $es = $entry.Open()
        $fs = [System.IO.File]::OpenRead($_.FullName)
        try { $fs.CopyTo($es) } finally { $fs.Close(); $es.Close() }
    }
} finally {
    $zip.Dispose()
}

$f = Get-Item -LiteralPath $Output
$h = (Get-FileHash -LiteralPath $Output -Algorithm SHA256).Hash
Write-Host ""
Write-Host "构建完成：$($f.FullName)" -ForegroundColor Green
Write-Host "大小：$($f.Length) 字节"
Write-Host "SHA-256：$h"
