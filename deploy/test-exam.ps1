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
    -Body (@{ phone = $phone; password = $testPassword; name = "测评测试" } | ConvertTo-Json)
$login = Invoke-RestMethod -Method Post -Uri "$base/as/auth/login" -ContentType "application/json" `
    -Body (@{ phone = $phone; password = $testPassword } | ConvertTo-Json)
$token = $login.data.token
$auth = @{ Authorization = "Bearer $token" }


# 自助建企已关闭，改由平台管理员为测试用户建企
$tenantId = New-TenantForUser -BaseUrl $base -UserId $($login.data.userId) -Name "自动化测试企业"
$h = @{ Authorization = "Bearer $token"; "tenant-id" = "$tenantId" }
Write-Host "tenantId=$tenantId" -ForegroundColor Green

# 建课程 + 考试小节
$course = Invoke-RestMethod -Method Post -Uri "$base/cs/courses" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "测评课程" } | ConvertTo-Json)
$courseId = $course.data
$chapter = Invoke-RestMethod -Method Post -Uri "$base/cs/chapters" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; name = "第一章" } | ConvertTo-Json)
$section = Invoke-RestMethod -Method Post -Uri "$base/cs/sections" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; chapterId = $chapter.data; name = "课后小测"; type = 2; sort = 1 } | ConvertTo-Json)
$sectionId = $section.data
Write-Host "courseId=$courseId sectionId=$sectionId" -ForegroundColor Green

Write-Host "==== 1. 创建题目 ====" -ForegroundColor Cyan
$q1 = Invoke-RestMethod -Method Post -Uri "$base/es/questions" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "Java 基本数据类型有几种？"; type = 1; score = 5; options = @("6","7","8","9"); answer = "3"; analysis = "共 8 种" } | ConvertTo-Json)
$q1 | ConvertTo-Json -Depth 5
$q2 = Invoke-RestMethod -Method Post -Uri "$base/es/questions" -Headers $h -ContentType "application/json" `
    -Body (@{ name = "以下哪些是线程安全的？"; type = 2; score = 5; options = @("HashMap","ConcurrentHashMap","StringBuffer","StringBuilder"); answer = "2,3"; analysis = "CHM 和 StringBuffer 线程安全" } | ConvertTo-Json)
$q2 | ConvertTo-Json -Depth 5

Write-Host "==== 2. 创建考试 ====" -ForegroundColor Cyan
$exam = Invoke-RestMethod -Method Post -Uri "$base/es/exams" -Headers $h -ContentType "application/json" `
    -Body (@{ courseId = $courseId; sectionId = $sectionId; name = "课后小测"; type = 1; duration = 600; questionIds = @($q1.data, $q2.data) } | ConvertTo-Json)
$exam | ConvertTo-Json -Depth 5
$examId = $exam.data

Write-Host "==== 3. 获取考试题目（不含答案）====" -ForegroundColor Cyan
$take = Invoke-RestMethod -Method Get -Uri "$base/es/exams/section/$sectionId" -Headers $h
$take | ConvertTo-Json -Depth 10

Write-Host "==== 4. 提交答案（第1题选3，第2题选2,3）====" -ForegroundColor Cyan
$body = @{
    duration = 120
    details = @(
        @{ questionId = $q1.data; answer = "3" },
        @{ questionId = $q2.data; answer = "3,2" }
    )
} | ConvertTo-Json -Depth 5
$submit = Invoke-RestMethod -Method Post -Uri "$base/es/exams/$examId/submit" -Headers $h -ContentType "application/json" -Body $body
$submit | ConvertTo-Json -Depth 10

Write-Host "==== 5. 我的考试记录 ====" -ForegroundColor Cyan
$records = Invoke-RestMethod -Method Get -Uri "$base/es/exams/records/my?pageNo=1&pageSize=10" -Headers $h
$records | ConvertTo-Json -Depth 8
$recordId = $records.data.list[0].id

Write-Host "==== 6. 考试记录详情 ====" -ForegroundColor Cyan
$detail = Invoke-RestMethod -Method Get -Uri "$base/es/exams/records/$recordId" -Headers $h
$detail | ConvertTo-Json -Depth 10

Write-Host ""
Write-Host "==== 测评测试完成 ====" -ForegroundColor Green
