param(
    [string]$BaseUrl = "http://localhost:10010",
    [string]$AdminPhone = "",
    [string]$EmployeePhone = "",
    [string]$Password = "",
    [string]$TenantId = "900000000000010000"
)

$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "lib\test-platform.ps1")
$AdminPhone = Get-SaasTestSetting -Value $AdminPhone -EnvironmentName 'SAAS_TEST_ADMIN_PHONE' -ParameterName 'AdminPhone'
$EmployeePhone = Get-SaasTestSetting -Value $EmployeePhone -EnvironmentName 'SAAS_TEST_EMPLOYEE_PHONE' -ParameterName 'EmployeePhone'
$Password = Get-SaasTestSetting -Value $Password -EnvironmentName 'SAAS_TEST_PASSWORD' -ParameterName 'Password'

function Invoke-SaasApi {
    param([string]$Method, [string]$Path, [hashtable]$Headers = @{}, [object]$Body = $null)
    $params = @{ Method = $Method; Uri = "$BaseUrl$Path"; Headers = $Headers; ErrorAction = "Stop" }
    if ($null -ne $Body) {
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = $Body | ConvertTo-Json -Depth 10 -Compress
    }
    $response = Invoke-RestMethod @params
    if ($null -eq $response -or $response.code -ne 200) {
        $message = if ($null -eq $response) { "空响应" } else { "$($response.code): $($response.msg)" }
        throw "接口 $Method $Path 失败：$message"
    }
    return $response.data
}

function Get-SaasStatus {
    param([string]$Path, [hashtable]$Headers)
    $response = Invoke-WebRequest -Method Get -Uri "$BaseUrl$Path" -Headers $Headers -SkipHttpErrorCheck
    return [int]$response.StatusCode
}

Write-Host "==== 平台操作审计测试 ====" -ForegroundColor Yellow
Write-Host "BaseUrl=$BaseUrl TenantId=$TenantId" -ForegroundColor DarkGray

$adminLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $AdminPhone; password = $Password }
if ($adminLogin.platformRole -ne "PLATFORM_ADMIN") {
    throw "测试管理员账号没有 PLATFORM_ADMIN 角色"
}
$adminHeaders = @{ Authorization = "Bearer $($adminLogin.token)" }

$tenantPage = Invoke-SaasApi -Method Get -Path "/ops/tenants/page?pageNo=1&pageSize=100" -Headers $adminHeaders
$tenant = $tenantPage.list | Where-Object { [string]$_.id -eq $TenantId } | Select-Object -First 1
if ($null -eq $tenant) {
    throw "测试企业 $TenantId 不存在"
}

# 用当前状态执行一次同值更新，验证审计落库而不改变测试企业状态。
$updated = Invoke-SaasApi -Method Put -Path "/ops/tenants/$TenantId/status?status=$($tenant.status)" `
    -Headers $adminHeaders -Body @{}
if ($updated -ne $true) {
    throw "企业同值状态更新失败"
}

$auditPage = Invoke-SaasApi -Method Get `
    -Path "/ops/audit-logs/page?pageNo=1&pageSize=20&tenantId=$TenantId&operatorId=$($adminLogin.userId)&action=tenant.status.update" `
    -Headers $adminHeaders
$audit = $auditPage.list | Where-Object {
    [string]$_.tenantId -eq $TenantId -and
    [string]$_.operatorId -eq [string]$adminLogin.userId -and
    $_.action -eq "tenant.status.update" -and
    $_.status -eq 1
} | Select-Object -First 1
if ($null -eq $audit) {
    throw "成功的企业状态更新没有出现在审计记录中"
}
Write-Host "PASS  平台管理操作已记录执行人、企业、操作类型和结果" -ForegroundColor Green

$employeeLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $EmployeePhone; password = $Password }
$employeeHeaders = @{ Authorization = "Bearer $($employeeLogin.token)" }
$employeeStatus = Get-SaasStatus -Path "/ops/audit-logs/page?pageNo=1&pageSize=20" -Headers $employeeHeaders
if ($employeeStatus -ne 403) {
    throw "非平台账号访问审计记录应返回 403，实际为 $employeeStatus"
}
Write-Host "PASS  非平台账号被拒绝访问审计记录" -ForegroundColor Green
Write-Host "==== 平台操作审计测试完成 ====" -ForegroundColor Green
