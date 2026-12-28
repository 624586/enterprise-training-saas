param(
    [Parameter(Mandatory = $true)][string]$SshUser,
    [Parameter(Mandatory = $true)][string]$Server,
    [string]$RemoteDir
)

$ErrorActionPreference = "Stop"
$bundleDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$bundle = Join-Path $bundleDir "saas-core"
$target = "${SshUser}@${Server}"

if ($SshUser -notmatch '^[A-Za-z0-9._-]+$') {
    throw "SshUser contains unsupported characters."
}
if ($Server -notmatch '^[A-Za-z0-9.-]+$') {
    throw "Server must be an IPv4 address or host name."
}
if ([string]::IsNullOrWhiteSpace($RemoteDir)) {
    $RemoteDir = "/tmp/saas-core-deploy-$([Guid]::NewGuid().ToString('N'))"
}
if ($RemoteDir -notmatch '^/tmp/saas-core-deploy-[a-f0-9]{32}$') {
    throw "RemoteDir must be a generated /tmp/saas-core-deploy-<guid> path."
}
if (-not (Test-Path -LiteralPath (Join-Path $bundle "scripts/install.sh"))) {
    throw "部署包不完整，缺少 scripts/install.sh：$bundle"
}
if (-not (Get-ChildItem -LiteralPath (Join-Path $bundle "app") -Filter "*.jar" -File -ErrorAction SilentlyContinue)) {
    throw "部署包 app 目录中没有 JAR：$bundle"
}
$bundleBytes = [int64](Get-ChildItem -LiteralPath $bundle -File -Recurse | Measure-Object -Property Length -Sum).Sum
$minimumFreeKb = [int64][Math]::Ceiling($bundleBytes / 1024.0) + (256 * 1024)

Write-Host "检查远端根分区空间，部署包约 $([Math]::Ceiling($bundleBytes / 1MB)) MB。" -ForegroundColor Cyan
$freeKbOutput = & ssh $target "df -Pk / | tail -n 1"
if ($LASTEXITCODE -ne 0) { throw "无法读取远端根分区剩余空间。" }
$freeFields = (($freeKbOutput -join "").Trim() -split '\s+')
if ($freeFields.Length -lt 4 -or $freeFields[3] -notmatch '^\d+$') { throw "远端返回了无法识别的可用空间。" }
$freeKb = [int64]$freeFields[3]
if ($freeKb -lt $minimumFreeKb) {
    $freeMb = [Math]::Floor($freeKb / 1024)
    $requiredMb = [Math]::Ceiling($minimumFreeKb / 1024)
    throw "远端根分区仅剩约 $freeMb MB；本次安全部署至少需要 $requiredMb MB。先扩容或释放空间。"
}

Write-Host "上传目录: $bundle" -ForegroundColor Cyan
Write-Host "远端临时目录: $RemoteDir" -ForegroundColor Cyan

& ssh $target "mkdir -m 700 -- '$RemoteDir'"
if ($LASTEXITCODE -ne 0) { throw "无法在远端创建临时部署目录。" }

& scp -r "$bundle/." "${SshUser}@${Server}:${RemoteDir}/"
if ($LASTEXITCODE -ne 0) { throw "上传部署包失败；远端暂存目录保留以便排查：$RemoteDir" }

& ssh -t $target "cd '$RemoteDir' && sudo bash scripts/stop-all.sh && sudo bash scripts/install.sh && sudo bash scripts/start-all.sh && sudo bash scripts/status.sh"
if ($LASTEXITCODE -ne 0) { throw "远端安装或服务状态检查失败；暂存目录保留以便排查：$RemoteDir" }

& ssh $target "rm -r -- '$RemoteDir'"
if ($LASTEXITCODE -ne 0) {
    Write-Warning "服务已启动，但未能清理本次生成的临时目录：$RemoteDir"
}
