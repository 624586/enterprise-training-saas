# 测试辅助：通过平台管理员为指定用户建企。
# 自助建企接口已关闭，所有测试企业统一走这条平台通道。

$saasTestEnvFile = Join-Path (Split-Path $PSScriptRoot -Parent) "test.env"
if (Test-Path -LiteralPath $saasTestEnvFile -PathType Leaf) {
    foreach ($rawLine in Get-Content -LiteralPath $saasTestEnvFile) {
        $line = $rawLine.Trim()
        if (-not $line -or $line.StartsWith('#')) { continue }
        $separatorIndex = $line.IndexOf('=')
        if ($separatorIndex -lt 1) {
            throw "测试环境变量文件格式无效：$saasTestEnvFile"
        }
        $name = $line.Substring(0, $separatorIndex).Trim()
        $value = $line.Substring($separatorIndex + 1)
        if ($name -notmatch '^SAAS_TEST_[A-Z0-9_]+$') {
            throw "测试环境变量文件格式无效：$saasTestEnvFile"
        }
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name, 'Process'))) {
            [Environment]::SetEnvironmentVariable($name, $value, 'Process')
        }
    }
}

function Get-SaasTestSetting {
    param(
        [string]$Value,
        [Parameter(Mandatory = $true)][string]$EnvironmentName,
        [Parameter(Mandatory = $true)][string]$ParameterName
    )
    if ([string]::IsNullOrWhiteSpace($Value)) {
        $Value = [Environment]::GetEnvironmentVariable($EnvironmentName, 'Process')
    }
    if ([string]::IsNullOrWhiteSpace($Value)) {
        throw "缺少测试配置：请在 deploy/test.env 设置 $EnvironmentName，或通过 -$ParameterName 传入。"
    }
    return $Value
}

function New-TenantForUser {
    param(
        [Parameter(Mandatory = $true)][string]$BaseUrl,
        [Parameter(Mandatory = $true)][string]$UserId,
        [string]$Name = "自动化测试企业",
        [string]$Code = "",
        [string]$PlatformPhone = "",
        [string]$PlatformPassword = ""
    )
    $PlatformPhone = Get-SaasTestSetting -Value $PlatformPhone -EnvironmentName 'SAAS_TEST_ADMIN_PHONE' -ParameterName 'PlatformPhone'
    $PlatformPassword = Get-SaasTestSetting -Value $PlatformPassword -EnvironmentName 'SAAS_TEST_PASSWORD' -ParameterName 'PlatformPassword'
    if ([string]::IsNullOrWhiteSpace($Code)) {
        $Code = "auto" + (Get-Random -Minimum 100000 -Maximum 999999)
    }
    $login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/as/auth/login" -ContentType "application/json" `
        -Body (@{ phone = $PlatformPhone; password = $PlatformPassword } | ConvertTo-Json)
    $headers = @{ Authorization = "Bearer $($login.data.token)" }
    $url = "$BaseUrl/ops/tenants/create-for-user?userId=$UserId&name=$([uri]::EscapeDataString($Name))&code=$Code"
    $result = Invoke-RestMethod -Method Post -Uri $url -Headers $headers
    if ($result.code -ne 200) { throw "平台建企失败: $($result.msg)" }
    return [string]$result.data
}
