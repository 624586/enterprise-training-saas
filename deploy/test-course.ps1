param(
    [string]$BaseUrl = "http://localhost:10010"
)

$ErrorActionPreference = "Stop"
$base = $BaseUrl

. (Join-Path $PSScriptRoot "lib\test-platform.ps1")
$phone = "138" + (Get-Random -Minimum 10000000 -Maximum 99999999)
$testPassword = Get-SaasTestSetting -Value $env:SAAS_TEST_PASSWORD -EnvironmentName 'SAAS_TEST_PASSWORD' -ParameterName 'Password'
Write-Host "==== 0. 手机号: $phone ====" -ForegroundColor Yellow

# 注册 + 登录
$null = Invoke-RestMethod -Method Post -Uri "$base/us/users/register" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword; name = "课程测试" } | ConvertTo-Json)
$login = Invoke-RestMethod -Method Post -Uri "$base/as/auth/login" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword } | ConvertTo-Json)
$token = $login.data.token
Write-Host "登录成功" -ForegroundColor Green

# 建企业

# 自助建企已关闭，改由平台管理员为测试用户建企
$tenantId = New-TenantForUser -BaseUrl $base -UserId $($login.data.userId) -Name "自动化测试企业"
Write-Host "tenantId: $tenantId" -ForegroundColor Green

$h = @{ Authorization = "Bearer $token"; "tenant-id" = "$tenantId" }

# 建课程
Write-Host "==== 1. 创建课程 ====" -ForegroundColor Cyan
$course = Invoke-RestMethod -Method Post -Uri "$base/cs/courses" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "新员工入职培训"; coverUrl = "https://example.com/cover.png"; intro = "入职必修" } | ConvertTo-Json)
$course | ConvertTo-Json -Depth 5
$courseId = $course.data

# 建章节
Write-Host "==== 2. 创建章节 ====" -ForegroundColor Cyan
$chapter = Invoke-RestMethod -Method Post -Uri "$base/cs/chapters" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; name = "第一章 公司介绍"; sort = 1 } | ConvertTo-Json)
$chapter | ConvertTo-Json -Depth 5
$chapterId = $chapter.data

# 建小节（视频）
Write-Host "==== 3. 创建视频小节 ====" -ForegroundColor Cyan
$section = Invoke-RestMethod -Method Post -Uri "$base/cs/sections" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; chapterId = $chapterId; name = "公司发展史"; type = 1; videoUrl = "https://example.com/v1.mp4"; duration = 600; sort = 1 } | ConvertTo-Json)
$section | ConvertTo-Json -Depth 5

# 详情
Write-Host "==== 4. 课程详情 ====" -ForegroundColor Cyan
$detail = Invoke-RestMethod -Method Get -Uri "$base/cs/courses/$courseId" -Headers $h
$detail | ConvertTo-Json -Depth 10

# 发布
Write-Host "==== 5. 发布课程 ====" -ForegroundColor Cyan
$pub = Invoke-RestMethod -Method Put -Uri "$base/cs/courses/$courseId/publish" -Headers $h
$pub | ConvertTo-Json -Depth 5

Write-Host ""
Write-Host "==== 课程测试完成 ====" -ForegroundColor Green
Write-Host "courseId: $courseId"
