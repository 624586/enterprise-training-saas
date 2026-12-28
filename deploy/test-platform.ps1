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
$runTag = Get-Date -Format "yyyyMMddHHmmss"
$script:Passed = 0
$script:Failed = 0

function Assert-True {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { throw $Message }
}

function Invoke-Api {
    param([string]$Method, [string]$Path, [hashtable]$Headers = @{}, [object]$Body = $null)
    $params = @{ Method = $Method; Uri = "$BaseUrl$Path"; Headers = $Headers; ErrorAction = "Stop" }
    if ($null -ne $Body) {
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = ($Body | ConvertTo-Json -Depth 20 -Compress)
    }
    $response = Invoke-RestMethod @params
    if ($response.code -ne 200) { throw "接口 $Path 失败：$($response.code) $($response.msg)" }
    return $response.data
}

function Get-Status {
    param([string]$Method, [string]$Path, [hashtable]$Headers = @{})
    (Invoke-WebRequest -Method $Method -Uri "$BaseUrl$Path" -Headers $Headers -SkipHttpErrorCheck).StatusCode
}

function Run-Case {
    param([string]$Name, [scriptblock]$Action)
    try {
        & $Action
        $script:Passed++
        Write-Host "PASS  $Name" -ForegroundColor Green
    } catch {
        $script:Failed++
        Write-Host "FAIL  $Name -> $($_.Exception.Message)" -ForegroundColor Red
        throw
    }
}

$adminLogin = Invoke-Api -Method Post -Path "/as/auth/login" -Body @{ phone = $AdminPhone; password = $Password }
$adminH = @{ Authorization = "Bearer $($adminLogin.token)"; "tenant-id" = $TenantId }
$adminPlatformH = @{ Authorization = "Bearer $($adminLogin.token)" }

Run-Case "平台登录角色与看板" {
    Assert-True ($adminLogin.platformRole -eq "PLATFORM_ADMIN") "管理员未获得平台超管角色"
    $dashboard = Invoke-Api -Method Get -Path "/ops/dashboard" -Headers $adminPlatformH
    Assert-True ($dashboard.totalTenants -ge 1) "平台企业总数不正确"
}

Run-Case "平台运营角色只读边界" {
    $phone = "134" + (Get-Random -Minimum 10000000 -Maximum 99999999)
    $userId = Invoke-Api -Method Post -Path "/us/users/register" -Body @{ phone = $phone; password = $Password; name = "平台运营测试-$runTag" }
    $null = Invoke-Api -Method Put -Path "/ops/operators/$userId/role?role=PLATFORM_OPS" -Headers $adminPlatformH -Body @{}
    $login = Invoke-Api -Method Post -Path "/as/auth/login" -Body @{ phone = $phone; password = $Password }
    Assert-True ($login.platformRole -eq "PLATFORM_OPS") "平台运营角色未写入登录上下文"
    $h = @{ Authorization = "Bearer $($login.token)" }
    Assert-True ((Get-Status -Method Get -Path "/ops/dashboard" -Headers $h) -eq 200) "平台运营无法查看看板"
    Assert-True ((Get-Status -Method Get -Path "/ops/tenants/page?pageNo=1&pageSize=20" -Headers $h) -eq 200) "平台运营无法查看企业列表"
    $null = Invoke-Api -Method Put -Path "/ops/operators/$userId/role?role=NONE" -Headers $adminPlatformH -Body @{}
}

Run-Case "普通员工拒绝平台端" {
    $employee = Invoke-Api -Method Post -Path "/as/auth/login" -Body @{ phone = $EmployeePhone; password = $Password }
    Assert-True ($employee.platformRole -eq "NONE") "普通员工不应有平台角色"
    $h = @{ Authorization = "Bearer $($employee.token)" }
    Assert-True ((Get-Status -Method Get -Path "/ops/dashboard" -Headers $h) -eq 403) "普通员工访问平台看板未被拒绝"
}

Write-Host "平台运营测试完成：通过 $script:Passed，失败 $script:Failed" -ForegroundColor Yellow
