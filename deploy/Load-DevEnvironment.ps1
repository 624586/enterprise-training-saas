$ErrorActionPreference = 'Stop'

$envFile = Join-Path $env:USERPROFILE '.saas-dev.env'
if (-not (Test-Path -LiteralPath $envFile -PathType Leaf)) {
    throw "缺少开发环境密钥文件：$envFile"
}

$identity = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name
& icacls.exe $envFile /inheritance:r /grant:r "$($identity):(F)" | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw '无法限制开发环境密钥文件的访问权限。'
}

$values = @{}
foreach ($rawLine in Get-Content -LiteralPath $envFile) {
    $line = $rawLine.Trim()
    if (-not $line -or $line.StartsWith('#')) {
        continue
    }

    $parts = $line.Split('=', 2)
    if ($parts.Count -ne 2) {
        throw '开发环境密钥文件包含无效行。'
    }
    $values[$parts[0]] = $parts[1]
}

$required = @(
    'SAAS_VM_BIND_IP',
    'SAAS_MYSQL_ROOT_PASSWORD',
    'SAAS_DB_APP_PASSWORD',
    'SAAS_DB_ADMIN_PASSWORD',
    'SAAS_REDIS_PASSWORD',
    'SAAS_RABBITMQ_PASSWORD',
    'SAAS_NACOS_AUTH_TOKEN',
    'SAAS_NACOS_AUTH_IDENTITY_VALUE',
    'SAAS_NACOS_ADMIN_PASSWORD',
    'SAAS_JWT_SECRET'
)
foreach ($key in $required) {
    if (-not $values.ContainsKey($key) -or [string]::IsNullOrWhiteSpace($values[$key])) {
        throw "开发环境密钥文件缺少必填项：$key"
    }
}

$variables = @{}
foreach ($key in $values.Keys) {
    $variables[$key] = $values[$key]
}
$variables['SPRING_DATASOURCE_USERNAME'] = 'saas_app'
$variables['SPRING_DATASOURCE_PASSWORD'] = $values['SAAS_DB_APP_PASSWORD']
$variables['SPRING_REDIS_PASSWORD'] = $values['SAAS_REDIS_PASSWORD']
$variables['SPRING_RABBITMQ_USERNAME'] = 'saas'
$variables['SPRING_RABBITMQ_PASSWORD'] = $values['SAAS_RABBITMQ_PASSWORD']
$variables['SPRING_CLOUD_NACOS_DISCOVERY_USERNAME'] = 'nacos'
$variables['SPRING_CLOUD_NACOS_DISCOVERY_PASSWORD'] = $values['SAAS_NACOS_ADMIN_PASSWORD']
$nacosServerHost = [string]$values['SAAS_VM_BIND_IP']
if ([string]::IsNullOrWhiteSpace($nacosServerHost)) {
    throw '开发环境密钥文件缺少 SAAS_VM_BIND_IP，无法定位 VM 服务和中间件。'
}
$route = Find-NetRoute -RemoteIPAddress $nacosServerHost -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -and $_.IPAddress -ne '127.0.0.1' } |
    Select-Object -First 1
if (-not $route) {
    throw "无法确定连接开发 VM $nacosServerHost 时使用的本机网卡地址。"
}
$localServiceIp = [string]$route.IPAddress
$variables['SAAS_MYSQL_HOST'] = $nacosServerHost
$variables['SPRING_REDIS_HOST'] = $nacosServerHost
$variables['SPRING_RABBITMQ_HOST'] = $nacosServerHost
$variables['SPRING_CLOUD_NACOS_DISCOVERY_SERVER_ADDR'] = "$($nacosServerHost):8848"
$variables['SPRING_CLOUD_NACOS_DISCOVERY_IP'] = $localServiceIp
$variables['SERVER_ADDRESS'] = $localServiceIp

foreach ($entry in $variables.GetEnumerator()) {
    [System.Environment]::SetEnvironmentVariable($entry.Key, $entry.Value, 'User')
    [System.Environment]::SetEnvironmentVariable($entry.Key, $entry.Value, 'Process')
}

if (-not ('Saas.EnvironmentBroadcast' -as [type])) {
    Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
namespace Saas {
    public static class EnvironmentBroadcast {
        [DllImport("user32.dll", CharSet = CharSet.Auto)]
        public static extern IntPtr SendMessageTimeout(IntPtr hWnd, uint msg, IntPtr wParam, string lParam, uint flags, uint timeout, out IntPtr result);
    }
}
'@
}
$broadcastResult = [IntPtr]::Zero
[void][Saas.EnvironmentBroadcast]::SendMessageTimeout([IntPtr]0xffff, 0x001A, [IntPtr]::Zero, 'Environment', 0x0002, 5000, [ref]$broadcastResult)

Write-Output "开发环境变量已加载：VM 中间件地址 $nacosServerHost，本机 IDEA 服务地址 $localServiceIp。完全退出并重新启动 IDEA 后生效。"
