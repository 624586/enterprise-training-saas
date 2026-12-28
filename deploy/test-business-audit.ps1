param(
    [string]$BaseUrl = "http://localhost:10010",
    [string]$AdminPhone = "",
    [string]$Password = "",
    [string]$TenantId = "900000000000010000",
    [string]$ProbeCourseId = "999999999999999999"
)

$ErrorActionPreference = "Stop"
. (Join-Path $PSScriptRoot "lib\test-platform.ps1")
$AdminPhone = Get-SaasTestSetting -Value $AdminPhone -EnvironmentName 'SAAS_TEST_ADMIN_PHONE' -ParameterName 'AdminPhone'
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

Write-Host "==== 企业业务审计测试 ====" -ForegroundColor Yellow
Write-Host "BaseUrl=$BaseUrl TenantId=$TenantId" -ForegroundColor DarkGray

$login = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $AdminPhone; password = $Password }
$headers = @{
    Authorization = "Bearer $($login.token)"
    "tenant-id" = $TenantId
    "user-info" = "999999999999999999"
    "platform-role" = "NONE"
}

# 使用不存在的课程 ID 和无害表单内容，验证失败变更也会留痕且不记录正文。
$probeUri = "$BaseUrl/cs/courses/$ProbeCourseId"
$probe = Invoke-WebRequest -Method Put -Uri $probeUri -Headers $headers `
    -ContentType "application/json; charset=utf-8" `
    -Body '{"name":"AUDIT_BODY_SHOULD_NOT_BE_STORED","intro":"probe"}' `
    -SkipHttpErrorCheck
$probeResult = $probe.Content | ConvertFrom-Json
if ($null -eq $probeResult -or $probeResult.code -eq 200) {
    throw "不存在的课程更新请求应失败，实际 HTTP=$($probe.StatusCode)"
}
Write-Host "PASS  失败的企业课程变更请求已提交" -ForegroundColor Green

$found = $false
for ($attempt = 0; $attempt -lt 10 -and -not $found; $attempt++) {
    $page = Invoke-SaasApi -Method Get `
        -Path "/ops/audit-logs/page?pageNo=1&pageSize=50&tenantId=$TenantId&operatorId=$($login.userId)&action=business.cs.put&resourceId=$ProbeCourseId" `
        -Headers @{ Authorization = "Bearer $($login.token)" }
    $audit = $page.list | Where-Object {
        [string]$_.tenantId -eq $TenantId -and
        [string]$_.operatorId -eq [string]$login.userId -and
        $_.action -eq "business.cs.put" -and
        [string]$_.resourceId -eq $ProbeCourseId -and
        $_.status -eq 2
    } | Select-Object -First 1
    if ($null -ne $audit) { $found = $true; break }
    Start-Sleep -Milliseconds 500
}

if (-not $found) {
    throw "没有找到失败请求对应的企业审计记录"
}
if ($audit.operatorRole -ne $login.platformRole) {
    throw "审计记录中的操作人角色没有采用令牌校验后的真实角色"
}
if ($audit.summary -match "AUDIT_BODY_SHOULD_NOT_BE_STORED") {
    throw "审计记录不应保存请求正文"
}
Write-Host "PASS  审计包含操作者、租户、接口和失败结果，且未保存请求正文" -ForegroundColor Green
Write-Host "==== 企业业务审计测试完成 ====" -ForegroundColor Green
