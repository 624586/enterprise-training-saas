[CmdletBinding()]
param(
    [switch]$SkipFrontend
)

$ErrorActionPreference = "Stop"
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$backendDir = Join-Path $projectRoot "backend"
$frontendDir = Join-Path $projectRoot "frontend"
$bundleAppDir = Join-Path $PSScriptRoot "linux\saas-core\app"
$buildId = Get-Date -Format "yyyyMMdd-HHmmss"
$backupAppDir = Join-Path $projectRoot "backups\p1-build-$buildId\app"
$manifestPath = Join-Path $PSScriptRoot "build-output\p1-build-$buildId.txt"

$deployJars = [ordered]@{
    "saas-auth.jar" = "saas-auth\target\saas-auth.jar"
    "saas-user.jar" = "saas-user\target\saas-user.jar"
    "saas-tenant.jar" = "saas-tenant\target\saas-tenant.jar"
    "saas-course.jar" = "saas-course\target\saas-course.jar"
    "saas-learning.jar" = "saas-learning\target\saas-learning.jar"
    "saas-exam.jar" = "saas-exam\target\saas-exam.jar"
    "saas-message.jar" = "saas-message\target\saas-message.jar"
    "saas-platform-ops.jar" = "saas-platform\target\saas-platform-ops.jar"
    "saas-gateway.jar" = "saas-gateway\target\saas-gateway.jar"
}

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "找不到 Maven，请先配置 mvn 命令。"
}
if (-not $SkipFrontend -and -not (Get-Command npm -ErrorAction SilentlyContinue)) {
    throw "找不到 npm，请先安装 Node.js。"
}

$previousMavenOpts = $env:MAVEN_OPTS
$previousNodeOptions = $env:NODE_OPTIONS
try {
    $env:MAVEN_OPTS = "-Xms64m -Xmx512m -XX:MaxMetaspaceSize=384m -XX:ReservedCodeCacheSize=128m -XX:+UseSerialGC"
    $env:NODE_OPTIONS = "--max-old-space-size=768"

    Push-Location $backendDir
    try {
        & mvn --batch-mode -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "后端 Maven 打包失败，退出码：$LASTEXITCODE"
        }
    }
    finally {
        Pop-Location
    }

    if (-not $SkipFrontend) {
        if (-not (Test-Path -LiteralPath (Join-Path $frontendDir "node_modules"))) {
            throw "缺少 frontend/node_modules，请在 frontend 目录运行 npm ci 后重试。"
        }
        Push-Location $frontendDir
        try {
            & npm run build
            if ($LASTEXITCODE -ne 0) {
                throw "前端生产构建失败，退出码：$LASTEXITCODE"
            }
        }
        finally {
            Pop-Location
        }
    }

    $builtJars = [ordered]@{}
    foreach ($entry in $deployJars.GetEnumerator()) {
        $builtPath = Join-Path $backendDir $entry.Value
        if (-not (Test-Path -LiteralPath $builtPath -PathType Leaf)) {
            throw "缺少构建产物：$builtPath"
        }
        $builtJars[$entry.Key] = $builtPath
    }

    New-Item -ItemType Directory -Path $bundleAppDir -Force | Out-Null
    New-Item -ItemType Directory -Path $backupAppDir -Force | Out-Null
    foreach ($fileName in $deployJars.Keys) {
        $existingPath = Join-Path $bundleAppDir $fileName
        if (Test-Path -LiteralPath $existingPath -PathType Leaf) {
            Copy-Item -LiteralPath $existingPath -Destination (Join-Path $backupAppDir $fileName)
        }
    }

    try {
        foreach ($fileName in $deployJars.Keys) {
            Copy-Item -LiteralPath $builtJars[$fileName] -Destination (Join-Path $bundleAppDir $fileName) -Force
        }
    }
    catch {
        foreach ($fileName in $deployJars.Keys) {
            $backupPath = Join-Path $backupAppDir $fileName
            if (Test-Path -LiteralPath $backupPath -PathType Leaf) {
                Copy-Item -LiteralPath $backupPath -Destination (Join-Path $bundleAppDir $fileName) -Force
            }
        }
        throw
    }

    $manifestDir = Split-Path -Parent $manifestPath
    New-Item -ItemType Directory -Path $manifestDir -Force | Out-Null
    $manifest = [System.Collections.Generic.List[string]]::new()
    $manifest.Add("开发环境构建时间：$(Get-Date -Format o)")
    $manifest.Add("后端：mvn --batch-mode -DskipTests package（测试未执行）")
    if ($SkipFrontend) {
        $manifest.Add("前端：本次跳过")
    }
    else {
        $manifest.Add("前端：npm run build")
    }
    $manifest.Add("原部署包 JAR 备份：$backupAppDir")
    foreach ($fileName in $deployJars.Keys) {
        $hash = (Get-FileHash -LiteralPath (Join-Path $bundleAppDir $fileName) -Algorithm SHA256).Hash.ToLowerInvariant()
        $manifest.Add("$hash  $fileName")
    }
    $payJar = Join-Path $backendDir "saas-pay\target\saas-pay.jar"
    if (Test-Path -LiteralPath $payJar -PathType Leaf) {
        $payHash = (Get-FileHash -LiteralPath $payJar -Algorithm SHA256).Hash.ToLowerInvariant()
        $manifest.Add("$payHash  backend/saas-pay/target/saas-pay.jar（本地 IDEA 服务，未部署）")
    }
    Set-Content -LiteralPath $manifestPath -Value $manifest -Encoding utf8

    Write-Host "开发构建完成。部署包已更新：$bundleAppDir" -ForegroundColor Green
    Write-Host "构建清单：$manifestPath" -ForegroundColor Cyan
}
finally {
    $env:MAVEN_OPTS = $previousMavenOpts
    $env:NODE_OPTIONS = $previousNodeOptions
}
