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
    -Body (@{ phone = $phone; password = $testPassword; name = "学习测试" } | ConvertTo-Json)
$login = Invoke-RestMethod -Method Post -Uri "$base/as/auth/login" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword } | ConvertTo-Json)
$token = $login.data.token
$userId = $login.data.userId
Write-Host "登录成功 userId=$userId" -ForegroundColor Green


# 自助建企已关闭，改由平台管理员为测试用户建企
$tenantId = New-TenantForUser -BaseUrl $base -UserId $($login.data.userId) -Name "自动化测试企业"
Write-Host "tenantId=$tenantId" -ForegroundColor Green

$h = @{ Authorization = "Bearer $token"; "tenant-id" = "$tenantId" }

# 建课程 / 章节 / 小节
$course = Invoke-RestMethod -Method Post -Uri "$base/cs/courses" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "安全培训"; intro = "必学" } | ConvertTo-Json)
$courseId = $course.data
$chapter = Invoke-RestMethod -Method Post -Uri "$base/cs/chapters" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; name = "第一章"; sort = 1 } | ConvertTo-Json)
$chapterId = $chapter.data
$section = Invoke-RestMethod -Method Post -Uri "$base/cs/sections" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; chapterId = $chapterId; name = "安全须知"; type = 1; videoUrl = "https://example.com/s1.mp4"; duration = 600; sort = 1 } | ConvertTo-Json)
$sectionId = $section.data
Write-Host "courseId=$courseId sectionId=$sectionId" -ForegroundColor Green

Write-Host "==== 1. 指派学习 ====" -ForegroundColor Cyan
$assign = Invoke-RestMethod -Method Post -Uri "$base/ls/lessons/assign" -Headers $h -ContentType "application/json" `
    -Body (@{ employeeId = $userId; courseId = $courseId } | ConvertTo-Json)
$assign | ConvertTo-Json -Depth 5
$lessonId = $assign.data

Write-Host "==== 2. 我的课表 ====" -ForegroundColor Cyan
$my = Invoke-RestMethod -Method Get -Uri "$base/ls/lessons/my" -Headers $h
$my | ConvertTo-Json -Depth 8

Write-Host "==== 3. 上报学习完成 ====" -ForegroundColor Cyan
$rep = Invoke-RestMethod -Method Post -Uri "$base/ls/learning-records" -Headers $h -ContentType "application/json" `
    -Body (@{ lessonId = $lessonId; sectionId = $sectionId; moment = 600; duration = 600; finished = $true } | ConvertTo-Json)
$rep | ConvertTo-Json -Depth 5

Write-Host "==== 4. 学习记录 ====" -ForegroundColor Cyan
$recs = Invoke-RestMethod -Method Get -Uri "$base/ls/learning-records/lesson/$lessonId" -Headers $h
$recs | ConvertTo-Json -Depth 8

Write-Host "==== 5. 课表进度（learnedSections 应为 1）====" -ForegroundColor Cyan
$detail = Invoke-RestMethod -Method Get -Uri "$base/ls/lessons/$lessonId" -Headers $h
$detail | ConvertTo-Json -Depth 8
if ($detail.data.courseName -ne "安全培训") { throw "课表详情未回填课程名，期望 安全培训，实际 $($detail.data.courseName)" }
if ($my.data.Count -lt 1 -or $my.data[0].courseName -ne "安全培训") { throw "我的课表未回填课程名" }

Write-Host ""
Write-Host "==== 学习测试完成 ====" -ForegroundColor Green
Write-Host "lessonId: $lessonId"
