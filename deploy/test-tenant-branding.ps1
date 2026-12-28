param(
    [string]$BaseUrl = "http://localhost:10010",
    [Parameter(Mandatory = $true)][string]$TenantId,
    [string]$TestLogo = "/mds/files/branding-smoke-test.png"
)

$ErrorActionPreference = "Stop"
$BaseUrl = $BaseUrl.TrimEnd('/')

Write-Host "输入平台超级管理员令牌（输入内容不会回显）。"
$secureToken = Read-Host "JWT" -AsSecureString
$tokenPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureToken)
try {
    $script:token = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($tokenPointer)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($tokenPointer)
}

function Invoke-SaasApi {
    param(
        [Parameter(Mandatory)][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        [object]$Body
    )

    $request = @{
        Method  = $Method
        Uri     = "$BaseUrl$Path"
        Headers = @{ Authorization = "Bearer $script:token" }
    }
    if ($PSBoundParameters.ContainsKey('Body')) {
        $request.ContentType = 'application/json; charset=utf-8'
        $request.Body = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
    }

    $response = Invoke-RestMethod @request
    if ($response.code -ne 200) {
        throw "接口失败：$($response.msg)"
    }
    return $response.data
}

function Get-TenantById {
    param([Parameter(Mandatory)][string]$Id)

    $pageNo = 1
    do {
        $page = Invoke-SaasApi -Method 'Get' -Path "/ops/tenants/page?pageNo=$pageNo&pageSize=100"
        $tenant = @($page.list | Where-Object { [string]$_.id -eq $Id } | Select-Object -First 1)
        if ($tenant.Count -gt 0) {
            return $tenant[0]
        }
        $pageNo++
    } while ($pageNo -le [Math]::Max(1, [int]$page.pages))

    return $null
}

$updated = $false

try {
    $target = Get-TenantById -Id $TenantId
    if ($null -eq $target) {
        throw "找不到企业 ID：$TenantId"
    }

    $originalName = [string]$target.name
    $originalLogo = $target.logo
    $testName = "品牌检查-$(Get-Date -Format 'MMddHHmmss')"

    # 即使请求发生超时，也先标记以便 finally 尝试恢复原资料。
    $updated = $true
    $null = Invoke-SaasApi -Method 'Put' -Path "/ops/tenants/$TenantId/branding" -Body @{
        name = $testName
        logo = $TestLogo
    }

    $after = Get-TenantById -Id $TenantId
    if ($after.name -ne $testName -or $after.logo -ne $TestLogo) {
        throw '品牌资料写入后回读不一致。'
    }

    Write-Host "品牌资料更新与回读通过：企业 $TenantId。" -ForegroundColor Green
} finally {
    try {
        if ($updated -and $null -ne $target) {
            $null = Invoke-SaasApi -Method 'Put' -Path "/ops/tenants/$TenantId/branding" -Body @{
                name = $originalName
                logo = $originalLogo
            }
            Write-Host '已恢复原企业名称和 Logo。'
        }
    } finally {
        $script:token = $null
    }
}
