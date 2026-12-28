param(
    [string]$BaseUrl = "http://localhost:10010"
)

$ErrorActionPreference = "Stop"
$base = $BaseUrl

. (Join-Path $PSScriptRoot "lib\test-platform.ps1")
$testPassword = Get-SaasTestSetting -Value $env:SAAS_TEST_PASSWORD -EnvironmentName 'SAAS_TEST_PASSWORD' -ParameterName 'Password'
function New-TestUser([string]$name) {
    $phone = "138" + (Get-Random -Minimum 10000000 -Maximum 99999999)
    $null = Invoke-RestMethod -Method Post -Uri "$base/us/users/register" -ContentType "application/json" `
        -Body (@{ phone = $phone; password = $testPassword; name = $name } | ConvertTo-Json)
    $login = Invoke-RestMethod -Method Post -Uri "$base/as/auth/login" -ContentType "application/json" `
        -Body (@{ phone = $phone; password = $testPassword } | ConvertTo-Json)
    return @{ token = $login.data.token; userId = $login.data.userId; phone = $phone }
}

function New-Enterprise([hashtable]$user, [string]$name) {
    # Enterprise creation now goes through the platform admin path
    $tenantId = [long](New-TenantForUser -BaseUrl $base -UserId $user.userId -Name $name)
    return @{ tenantId = $tenantId; headers = @{ Authorization = "Bearer $($user.token)"; "tenant-id" = "$tenantId" } }
}
Write-Host "==== 0. 创建测试企业与员工 ====" -ForegroundColor Yellow
$user = New-TestUser "消息测试员工"
$auth = @{ Authorization = "Bearer $($user.token)" }
$tenant = New-Enterprise $user "消息测试企业"
$tenantId = $tenant.tenantId
$h = $tenant.headers
Write-Host "tenantId=$tenantId userId=$($user.userId)" -ForegroundColor Green

Write-Host "==== 1. 发送学习提醒 ====" -ForegroundColor Cyan
$remind = Invoke-RestMethod -Method Post -Uri "$base/ms/notices/remind" -Headers $h -ContentType "application/json" `
    -Body (@{ type = 2; targetType = 3; employeeIds = @($user.userId); title = "学习提醒"; content = "请完成待学课程" } | ConvertTo-Json)
$remind | ConvertTo-Json -Depth 5
if ($remind.data.total -ne 1) { throw "学习提醒生成消息数异常：$($remind.data.total)" }

Write-Host "==== 2. 发送考试提醒 ====" -ForegroundColor Cyan
$examRemind = Invoke-RestMethod -Method Post -Uri "$base/ms/notices/remind" -Headers $h -ContentType "application/json" `
    -Body (@{ type = 3; targetType = 3; employeeIds = @($user.userId); title = "考试提醒"; content = "请参加课后考试" } | ConvertTo-Json)
$examRemind | ConvertTo-Json -Depth 5
if ($examRemind.data.total -ne 1) { throw "考试提醒生成消息数异常：$($examRemind.data.total)" }

Write-Host "==== 3. 消息中心与未读数 ====" -ForegroundColor Cyan
$unread = Invoke-RestMethod -Method Get -Uri "$base/ms/messages/unread/count" -Headers $h
if ($unread.data -ne 2) { throw "未读数异常，期望 2，实际 $($unread.data)" }
$page = Invoke-RestMethod -Method Get -Uri "$base/ms/messages?pageNo=1&pageSize=10" -Headers $h
$page | ConvertTo-Json -Depth 8
if ($page.data.total -ne 2) { throw "消息总数异常，期望 2，实际 $($page.data.total)" }
$learningPage = Invoke-RestMethod -Method Get -Uri "$base/ms/messages?type=2&pageNo=1&pageSize=10" -Headers $h
if ($learningPage.data.total -ne 1) { throw "学习提醒筛选异常" }
$messageId = $learningPage.data.list[0].id

Write-Host "==== 4. 标记单条消息已读 ====" -ForegroundColor Cyan
$read = Invoke-RestMethod -Method Put -Uri "$base/ms/messages/$messageId/read" -Headers $h
if (-not $read.data) { throw "标记消息已读失败" }
$unreadAfterOne = Invoke-RestMethod -Method Get -Uri "$base/ms/messages/unread/count" -Headers $h
if ($unreadAfterOne.data -ne 1) { throw "单条已读后未读数异常：$($unreadAfterOne.data)" }

Write-Host "==== 5. 发送系统消息并全部已读 ====" -ForegroundColor Cyan
$send = Invoke-RestMethod -Method Post -Uri "$base/ms/messages" -Headers $h -ContentType "application/json" `
    -Body (@{ userId = $user.userId; title = "系统消息"; content = "欢迎使用消息中心"; type = 1 } | ConvertTo-Json)
if (-not $send.data) { throw "发送站内信失败" }
$readAll = Invoke-RestMethod -Method Put -Uri "$base/ms/messages/read-all" -Headers $h
$readAll | ConvertTo-Json
$unreadAfterAll = Invoke-RestMethod -Method Get -Uri "$base/ms/messages/unread/count" -Headers $h
if ($unreadAfterAll.data -ne 0) { throw "全部已读后未读数异常：$($unreadAfterAll.data)" }

Write-Host "==== 6. 创建公告并校验公告消息 ====" -ForegroundColor Cyan
$notice = Invoke-RestMethod -Method Post -Uri "$base/ms/notices" -Headers $h -ContentType "application/json" `
    -Body (@{ title = "企业培训公告"; content = "本周完成安全培训"; targetType = 2; employeeIds = @($user.userId) } | ConvertTo-Json)
if (-not $notice.data) { throw "创建公告失败" }
$noticePage = Invoke-RestMethod -Method Get -Uri "$base/ms/notices/page" -Headers $h
if ($noticePage.data.total -ne 1) { throw "公告列表异常" }
$noticeMessages = Invoke-RestMethod -Method Get -Uri "$base/ms/messages?type=4&pageNo=1&pageSize=10" -Headers $h
if ($noticeMessages.data.total -ne 1) { throw "公告未生成站内信" }

Write-Host "==== 7. 跨租户消息隔离 ====" -ForegroundColor Cyan
$other = New-TestUser "隔离测试员工"
$otherAuth = @{ Authorization = "Bearer $($other.token)" }
$otherTenant = New-Enterprise $other "隔离测试企业"
$otherTenantId = $otherTenant.tenantId
$otherH = $otherTenant.headers
$otherPage = Invoke-RestMethod -Method Get -Uri "$base/ms/messages?pageNo=1&pageSize=10" -Headers $otherH
if ($otherPage.data.total -ne 0) { throw "跨租户消息隔离失败，其他企业看到了 $($otherPage.data.total) 条消息" }

Write-Host ""
Write-Host "==== 消息测试完成 ====" -ForegroundColor Green
Write-Host "tenantId=$tenantId userId=$($user.userId)"
Write-Host "noticeId=$($notice.data)"
