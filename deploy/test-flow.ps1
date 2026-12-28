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
    return @{ token = $login.data.token; userId = $login.data.userId; phone = $phone; login = $login }
}

Write-Host "==== 1. 创建企业管理员 ====" -ForegroundColor Cyan
$admin = New-TestUser "测试管理员"
$adminAuth = @{ Authorization = "Bearer $($admin.token)" }
if ($admin.login.data.realm -ne "onboarding") { throw "新用户初始身份应为企业待绑定状态" }
$tenantId = [long](New-TenantForUser -BaseUrl $base -UserId $admin.userId -Name "测试企业" -Code ("testco" + (Get-Random -Maximum 99999)))
$adminH = @{ Authorization = "Bearer $($admin.token)"; "tenant-id" = "$tenantId" }
$subscription = Invoke-RestMethod -Method Post -Uri "$base/ts/subscriptions/activate" -Headers $adminH -ContentType "application/json" `
    -Body (@{ tenantId = $tenantId; planId = "900000000000070001"; seats = 10; months = 12 } | ConvertTo-Json -Compress)
if ($subscription.code -ne 200) { throw "测试企业订阅激活失败: $($subscription.msg)" }
$context = Invoke-RestMethod -Method Get -Uri "$base/as/auth/context" -Headers $adminH
if ($context.data.defaultRealm -ne "admin") { throw "自助开户用户应获得管理员身份" }
if ($context.data.tenants[0].roleCode -ne "tenant_admin") { throw "自助开户用户角色应为 tenant_admin" }

Write-Host "==== 2. 生成邀请码 ====" -ForegroundColor Cyan
$invite = Invoke-RestMethod -Method Post -Uri "$base/ts/invite-codes" -Headers $adminH -ContentType "application/json" `
    -Body (@{ maxTimes = 1 } | ConvertTo-Json)
if (-not $invite.data.code) { throw "邀请码生成失败" }

Write-Host "==== 3. 员工用邀请码入企 ====" -ForegroundColor Cyan
$employee = New-TestUser "测试员工"
$employeeAuth = @{ Authorization = "Bearer $($employee.token)" }
$join = Invoke-RestMethod -Method Post -Uri "$base/us/members/join" -Headers $employeeAuth -ContentType "application/json" `
    -Body (@{ inviteCode = $invite.data.code } | ConvertTo-Json)
$employeeH = @{ Authorization = "Bearer $($employee.token)"; "tenant-id" = "$tenantId" }
$employeeContext = Invoke-RestMethod -Method Get -Uri "$base/as/auth/context" -Headers $employeeH
if ($employeeContext.data.defaultRealm -ne "employee") { throw "邀请码入企用户应为员工身份" }
if ($employeeContext.data.tenants[0].roleCode -ne "member") { throw "邀请码入企用户角色应为 member" }

Write-Host "==== 4. 校验成员列表 ====" -ForegroundColor Cyan
$members = Invoke-RestMethod -Method Get -Uri "$base/us/members/page?pageNo=1&pageSize=20" -Headers $adminH
if (-not ($members.data.list | Where-Object { [string]$_.userId -eq [string]$employee.userId })) {
    throw "管理员成员列表缺少新入企员工"
}

Write-Host ""
Write-Host "==== 流程测试完成 ====" -ForegroundColor Green
Write-Host "adminPhone: $($admin.phone)"
Write-Host "employeePhone: $($employee.phone)"
Write-Host "tenantId: $tenantId"
Write-Host "inviteCode: $($invite.data.code)"
