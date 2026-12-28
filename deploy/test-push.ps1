param(
    [string]$BaseUrl = "http://localhost:10010"
)

$ErrorActionPreference = "Stop"
$base = $BaseUrl

. (Join-Path $PSScriptRoot "lib\test-platform.ps1")
$phone = "138" + (Get-Random -Minimum 10000000 -Maximum 99999999)
$testPassword = Get-SaasTestSetting -Value $env:SAAS_TEST_PASSWORD -EnvironmentName 'SAAS_TEST_PASSWORD' -ParameterName 'Password'
Write-Host "==== 0. 手机号: $phone ====" -ForegroundColor Yellow

$null = Invoke-RestMethod -Method Post -Uri "$base/us/users/register" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword; name = "推送测试员工" } | ConvertTo-Json)
$login = Invoke-RestMethod -Method Post -Uri "$base/as/auth/login" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword } | ConvertTo-Json)
$token = $login.data.token
$userId = $login.data.userId
$auth = @{ Authorization = "Bearer $token" }


# 自助建企已关闭，改由平台管理员为测试用户建企
$tenantId = New-TenantForUser -BaseUrl $base -UserId $($login.data.userId) -Name "自动化测试企业"
$h = @{ Authorization = "Bearer $token"; "tenant-id" = "$tenantId" }
Write-Host "tenantId=$tenantId userId=$userId" -ForegroundColor Green

# 自助开户后当前用户已经是企业管理员和成员
# 建课程
$course = Invoke-RestMethod -Method Post -Uri "$base/cs/courses" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "推送课程-消防安全"; intro = "必学" } | ConvertTo-Json)
$courseId = $course.data
$chapter = Invoke-RestMethod -Method Post -Uri "$base/cs/chapters" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; name = "第一章"; sort = 1 } | ConvertTo-Json)
$null = Invoke-RestMethod -Method Post -Uri "$base/cs/sections" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; chapterId = $chapter.data; name = "灭火器使用"; type = 1; videoUrl = "https://example.com/fire.mp4"; duration = 300; sort = 1 } | ConvertTo-Json)
Write-Host "courseId=$courseId" -ForegroundColor Green

Write-Host "==== 1. 创建推送任务（全员）====" -ForegroundColor Cyan
$push = Invoke-RestMethod -Method Post -Uri "$base/push/tasks" -Headers $h -ContentType "application/json" `
    -Body (@{ title = "消防安全培训"; courseId = $courseId; targetType = 1; required = $true } | ConvertTo-Json)
$push | ConvertTo-Json -Depth 5
$taskId = $push.data

Write-Host "==== 2. 轮询推送进度 ====" -ForegroundColor Cyan
for ($i = 1; $i -le 20; $i++) {
    Start-Sleep -Seconds 1
    $p = Invoke-RestMethod -Method Get -Uri "$base/push/tasks/$taskId/progress" -Headers $h
    Write-Host ("  第$i 次: " + ($p.data | ConvertTo-Json -Compress)) -ForegroundColor DarkGray
    if ($p.data.status -eq 2 -or $p.data.status -eq 3) { break }
}
$p = Invoke-RestMethod -Method Get -Uri "$base/push/tasks/$taskId/progress" -Headers $h
$p | ConvertTo-Json -Depth 5

Write-Host "==== 3. 员工课表（应出现被推送的课程）====" -ForegroundColor Cyan
$my = Invoke-RestMethod -Method Get -Uri "$base/ls/lessons/my" -Headers $h
$my | ConvertTo-Json -Depth 8

Write-Host "==== 4. 推送任务列表 ====" -ForegroundColor Cyan
$page = Invoke-RestMethod -Method Get -Uri "$base/push/tasks/page" -Headers $h
$page | ConvertTo-Json -Depth 8

Write-Host ""
Write-Host "==== 推送测试完成 ====" -ForegroundColor Green
Write-Host "taskId: $taskId"
