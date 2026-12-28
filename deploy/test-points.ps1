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
    -Body (@{ phone = $phone; password = $testPassword; name = "积分测试" } | ConvertTo-Json)
$login = Invoke-RestMethod -Method Post -Uri "$base/as/auth/login" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword } | ConvertTo-Json)
$token = $login.data.token
$userId = $login.data.userId

# 自助建企已关闭，改由平台管理员为测试用户建企
$tenantId = New-TenantForUser -BaseUrl $base -UserId $($login.data.userId) -Name "积分自动化企业"
$h = @{ Authorization = "Bearer $token"; "tenant-id" = "$tenantId" }
Write-Host "tenantId=$tenantId userId=$userId" -ForegroundColor Green

# 建立包含视频和测验的课程，再指派为一条完整课表项
$course = Invoke-RestMethod -Method Post -Uri "$base/cs/courses" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "学习任务积分课程" } | ConvertTo-Json)
$courseId = $course.data
$chapter = Invoke-RestMethod -Method Post -Uri "$base/cs/chapters" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; name = "第一章" } | ConvertTo-Json)
$videoSection = Invoke-RestMethod -Method Post -Uri "$base/cs/sections" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; chapterId = $chapter.data; name = "视频课"; type = 1; videoUrl = "https://example.com/v.mp4"; duration = 300; sort = 1 } | ConvertTo-Json)
$examSection = Invoke-RestMethod -Method Post -Uri "$base/cs/sections" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; chapterId = $chapter.data; name = "课后测"; type = 2; sort = 2 } | ConvertTo-Json)

$question = Invoke-RestMethod -Method Post -Uri "$base/es/questions" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "1+1=?"; type = 1; score = 100; options = @("1", "2", "3"); answer = "2" } | ConvertTo-Json)
$exam = Invoke-RestMethod -Method Post -Uri "$base/es/exams" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; sectionId = $examSection.data; name = "课后测"; type = 1; questionIds = @($question.data) } | ConvertTo-Json)

$assign = Invoke-RestMethod -Method Post -Uri "$base/ls/lessons/assign" -Headers $h -ContentType "application/json" `
    -Body (@{ employeeId = $userId; courseId = $courseId } | ConvertTo-Json)
$lessonId = $assign.data

Write-Host "==== 1. 只完成视频，不应获得积分 ====" -ForegroundColor Cyan
$null = Invoke-RestMethod -Method Post -Uri "$base/ls/learning-records" -Headers $h -ContentType "application/json" `
    -Body (@{ lessonId = $lessonId; sectionId = $videoSection.data; moment = 300; duration = 300; finished = $true } | ConvertTo-Json)
$dashboard = Invoke-RestMethod -Method Get -Uri "$base/ds/dashboard/tenant?recentDays=7" -Headers $h
if ([long]$dashboard.data.totalPoints -ne 0) { throw "课表项尚未完成，不应加分；当前企业积分=$($dashboard.data.totalPoints)" }

Write-Host "==== 2. 完成测验并完成课表项，应获得 1 分 ====" -ForegroundColor Cyan
$submit = Invoke-RestMethod -Method Post -Uri "$base/es/exams/$($exam.data)/submit" -Headers $h -ContentType "application/json" `
    -Body (@{ duration = 30; details = @(@{ questionId = $question.data; answer = "2" }) } | ConvertTo-Json -Depth 5)
if (-not $submit.data[0].correct) { throw "测验答案批阅异常" }
$dashboard = Invoke-RestMethod -Method Get -Uri "$base/ds/dashboard/tenant?recentDays=7" -Headers $h
if ([long]$dashboard.data.totalPoints -ne 1) { throw "完成一条课表项应加 1 分，当前企业积分=$($dashboard.data.totalPoints)" }

Write-Host "==== 3. 重复提交完成记录，不应重复加分 ====" -ForegroundColor Cyan
$null = Invoke-RestMethod -Method Post -Uri "$base/ls/learning-records" -Headers $h -ContentType "application/json" `
    -Body (@{ lessonId = $lessonId; sectionId = $videoSection.data; moment = 300; duration = 300; finished = $true } | ConvertTo-Json)
$dashboard = Invoke-RestMethod -Method Get -Uri "$base/ds/dashboard/tenant?recentDays=7" -Headers $h
if ([long]$dashboard.data.totalPoints -ne 1) { throw "重复提交同一课表项导致积分变化：$($dashboard.data.totalPoints)" }

Write-Host ""
Write-Host "==== 企业积分测试完成：本企业总积分为 1 ====" -ForegroundColor Green
