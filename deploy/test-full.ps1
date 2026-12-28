param(
    [string]$BaseUrl = "http://localhost:10010",
    [string]$AdminPhone = "",
    [string]$EmployeePhone = "",
    [string]$Password = "",
    [string]$TenantId = "900000000000010000",
    [string]$DepartmentId = "900000000000040002",
    [string]$PlanId = "900000000000070001"
)

$ErrorActionPreference = "Stop"
$script:Passed = 0
$script:Failed = 0
$runTag = Get-Date -Format "yyyyMMddHHmmss"

. (Join-Path $PSScriptRoot "lib\test-platform.ps1")
$AdminPhone = Get-SaasTestSetting -Value $AdminPhone -EnvironmentName 'SAAS_TEST_ADMIN_PHONE' -ParameterName 'AdminPhone'
$EmployeePhone = Get-SaasTestSetting -Value $EmployeePhone -EnvironmentName 'SAAS_TEST_EMPLOYEE_PHONE' -ParameterName 'EmployeePhone'
$Password = Get-SaasTestSetting -Value $Password -EnvironmentName 'SAAS_TEST_PASSWORD' -ParameterName 'Password'

function Invoke-SaasApi {
    param(
        [string]$Method,
        [string]$Path,
        [hashtable]$Headers = @{},
        [object]$Body = $null
    )
    $params = @{ Method = $Method; Uri = "$BaseUrl$Path"; Headers = $Headers; ErrorAction = "Stop" }
    if ($null -ne $Body) {
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = if ($Body -is [string]) { $Body } else { $Body | ConvertTo-Json -Depth 15 -Compress }
    }
    try {
        $response = Invoke-RestMethod @params
    } catch {
        throw "接口 $Method $Path HTTP 调用失败：$($_.Exception.Message)"
    }
    if ($null -eq $response -or $response.code -ne 200) {
        $message = if ($null -eq $response) { "空响应" } else { "$($response.code): $($response.msg)" }
        throw "接口 $Method $Path 失败：$message"
    }
    return $response.data
}

function Get-SaasStatus {
    param([string]$Method, [string]$Path, [hashtable]$Headers = @{}, [object]$Body = $null)
    $params = @{ Method = $Method; Uri = "$BaseUrl$Path"; Headers = $Headers; SkipHttpErrorCheck = $true }
    if ($null -ne $Body) {
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = if ($Body -is [string]) { $Body } else { $Body | ConvertTo-Json -Depth 15 -Compress }
    }
    $response = Invoke-WebRequest @params
    return [int]$response.StatusCode
}

function Assert-True {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { throw $Message }
}

function Run-Case {
    param([string]$Module, [string]$Name, [scriptblock]$Action)
    try {
        & $Action
        $script:Passed++
        Write-Host "PASS  [$Module] $Name" -ForegroundColor Green
    } catch {
        $script:Failed++
        Write-Host "FAIL  [$Module] $Name -> $($_.Exception.Message)" -ForegroundColor Red
        throw
    }
}

Write-Host "==== SaaS 全链路测试 ====" -ForegroundColor Yellow
Write-Host "BaseUrl=$BaseUrl TenantId=$TenantId RunTag=$runTag" -ForegroundColor DarkGray

$adminLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $AdminPhone; password = $Password }
$employeeLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $EmployeePhone; password = $Password }
$adminId = [string]$adminLogin.userId
$employeeId = [string]$employeeLogin.userId
$adminAuth = @{ Authorization = "Bearer $($adminLogin.token)" }
$employeeAuth = @{ Authorization = "Bearer $($employeeLogin.token)" }
$adminH = @{ Authorization = "Bearer $($adminLogin.token)"; "tenant-id" = $TenantId }
$employeeH = @{ Authorization = "Bearer $($employeeLogin.token)"; "tenant-id" = $TenantId }
$script:baselinePoints = [long](Invoke-SaasApi -Method Get -Path "/ds/dashboard/tenant?recentDays=7" -Headers $adminH).totalPoints

Run-Case "auth" "登录、权限树、权限校验、角色分页" {
    Assert-True (-not [string]::IsNullOrWhiteSpace($adminLogin.token)) "管理员登录失败"
    Assert-True (-not [string]::IsNullOrWhiteSpace($employeeLogin.token)) "员工登录失败"
    Assert-True ($adminLogin.realm -eq 'admin' -and $adminLogin.tenants.Count -ge 1) "管理员登录分流失败"
    Assert-True ($adminLogin.roles.Count -ge 1 -and $adminLogin.defaultTenantId) "管理员登录缺少角色或默认企业"
    Assert-True ($adminLogin.platformRole -eq "PLATFORM_ADMIN") "管理员未返回平台超管角色"
    Assert-True ($adminLogin.tenants[0].roleCode -eq 'tenant_admin') "管理员企业角色不正确"
    $adminContext = Invoke-SaasApi -Method Get -Path "/as/auth/context" -Headers $adminH
    Assert-True ($adminContext.defaultRealm -eq 'admin' -and $adminContext.tenants.Count -ge 1) "管理员身份上下文不正确"
    $adminMyTenants = Invoke-SaasApi -Method Get -Path "/as/auth/tenants" -Headers $adminH
    Assert-True (($adminMyTenants | Where-Object { [string]$_.tenantId -eq $TenantId }).Count -eq 1) "管理员我的企业列表缺少当前企业"
    Assert-True ($employeeLogin.realm -eq 'employee' -and $employeeLogin.tenants.Count -ge 1) "员工登录分流失败"
    Assert-True ($employeeLogin.roles.Count -ge 1 -and $employeeLogin.roles[0].code -eq 'member') "员工登录角色不正确"
    Assert-True ($employeeLogin.platformRole -eq "NONE") "员工不应拥有平台角色"
    $employeeMyTenants = Invoke-SaasApi -Method Get -Path "/as/auth/tenants" -Headers $employeeH
    Assert-True ($employeeMyTenants.Count -eq 1 -and [string]$employeeMyTenants[0].tenantId -eq $TenantId) "我的企业列表未按实际成员关系返回"
    $employeeMembershipTenants = Invoke-SaasApi -Method Get -Path "/us/members/my-tenants?userId=1" -Headers $employeeH
    Assert-True ($employeeMembershipTenants.Count -eq 1 -and [string]$employeeMembershipTenants[0].tenantId -eq $TenantId) "成员我的企业接口未忽略外部 userId"
    $employeeMembershipStatus = Get-SaasStatus -Method Get -Path "/us/members/my-tenants" -Headers $employeeH
    Assert-True ($employeeMembershipStatus -eq 200) "员工我的企业接口被 RBAC 误拦截"
    $employeeAdminStatus = Get-SaasStatus -Method Get -Path "/ts/tenants/page?pageNo=1&pageSize=10" -Headers $employeeH
    Assert-True ($employeeAdminStatus -eq 403) "员工访问管理接口未被 RBAC 拦截"
    $employeeLearningStatus = Get-SaasStatus -Method Get -Path "/ls/lessons/my" -Headers $employeeH
    Assert-True ($employeeLearningStatus -eq 200) "员工学习接口应返回 HTTP 200，实际为 $employeeLearningStatus；若为 503，请检查 saas-learning-service 是否启动并注册"
    $roles = Invoke-SaasApi -Method Get -Path "/as/roles/page?pageNo=1&pageSize=50" -Headers $adminH
    Assert-True ([long]$roles.total -ge 2) "角色种子数据缺失"
    $permissions = Invoke-SaasApi -Method Get -Path "/as/permissions/current" -Headers $adminH
    Assert-True ($permissions.Count -ge 1) "当前管理员权限为空"
    $encodedPath = [uri]::EscapeDataString("/cs/**")
    $allowed = Invoke-SaasApi -Method Get -Path "/as/permissions/check?tenantId=$TenantId&userId=$adminId&path=$encodedPath&method=GET" -Headers $adminH
    Assert-True ($allowed -eq $true) "管理员应拥有课程接口权限"
}

Run-Case "tenant" "企业分页、详情、邀请码、订阅查询" {
    $page = Invoke-SaasApi -Method Get -Path "/ts/tenants/page?pageNo=1&pageSize=100" -Headers $adminAuth
    $tenant = $page.list | Where-Object { [string]$_.id -eq $TenantId } | Select-Object -First 1
    Assert-True ($null -ne $tenant) "测试企业未找到"
    $detail = Invoke-SaasApi -Method Get -Path "/ts/tenants/$TenantId" -Headers $adminH
    Assert-True ($detail.code -eq "TEST_TENANT_001") "企业详情编码不正确"
    $tenantUpdate = Invoke-RestMethod -Method Put -Uri "$BaseUrl/ts/tenants/$TenantId" -Headers $adminH -ContentType "application/json; charset=utf-8" -Body (@{ name = $detail.name; code = $detail.code; logo = $detail.logo; domain = $detail.domain; contactName = $detail.contactName; contactPhone = $detail.contactPhone; expireTime = $detail.expireTime } | ConvertTo-Json -Depth 10 -Compress)
    Assert-True ($tenantUpdate.code -eq 200) "平台超管修改企业信息失败"
    $testPlanId = Invoke-SaasApi -Method Post -Path "/ts/plans" -Headers $adminAuth -Body @{ name = "全链路套餐-$runTag"; minSeats = 1; maxSeats = 100; price = 999; months = 12; features = "课程,学习,考试" }
    $planUpdated = Invoke-SaasApi -Method Put -Path "/ts/plans/$testPlanId" -Headers $adminAuth -Body @{ name = "全链路套餐更新-$runTag"; minSeats = 1; maxSeats = 120; price = 1099; months = 12; features = "课程,学习,考试,数据" }
    Assert-True ($planUpdated -eq $true) "套餐更新失败"
    $planDisabled = Invoke-SaasApi -Method Put -Path "/ts/plans/$testPlanId/status?status=0" -Headers $adminAuth -Body @{}
    Assert-True ($planDisabled -eq $true) "套餐停用失败"
    $subscription = Invoke-SaasApi -Method Get -Path "/ts/subscriptions/current?tenantId=$TenantId" -Headers $adminH
    if ($null -eq $subscription) {
        $subscription = Invoke-SaasApi -Method Post -Path "/ts/subscriptions/activate" -Headers $adminH -Body @{ tenantId = $TenantId; planId = $PlanId; seats = 20; months = 12 }
    }
    Assert-True ($null -ne $subscription) "当前订阅不存在"
    $invite = Invoke-SaasApi -Method Post -Path "/ts/invite-codes" -Headers $adminH -Body @{ departmentId = $DepartmentId; maxTimes = 1 }
    Assert-True (-not [string]::IsNullOrWhiteSpace($invite.code)) "邀请码生成失败"
}

Run-Case "user/org" "部门增改删、成员分页、邀请码入企、成员更新" {
    $deptId = Invoke-SaasApi -Method Post -Path "/us/departments" -Headers $adminH -Body @{ parentId = $DepartmentId; name = "全链路测试组-$runTag"; sort = 9 }
    $updated = Invoke-SaasApi -Method Put -Path "/us/departments/$deptId" -Headers $adminH -Body @{ parentId = $DepartmentId; name = "全链路测试组更新-$runTag"; sort = 10 }
    Assert-True ($updated -eq $true) "部门更新失败"
    $tree = Invoke-SaasApi -Method Get -Path "/us/departments/tree" -Headers $adminH
    Assert-True ($tree.Count -ge 1) "部门树为空"

    $newPhone = "137" + (Get-Random -Minimum 10000000 -Maximum 99999999)
    $newUserId = Invoke-SaasApi -Method Post -Path "/us/users/register" -Body @{ phone = $newPhone; password = $Password; name = "邀请码测试用户" }
    $newLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $newPhone; password = $Password }
    $newInvite = Invoke-SaasApi -Method Post -Path "/ts/invite-codes" -Headers $adminH -Body @{ departmentId = $DepartmentId; maxTimes = 1 }
    $newMember = Invoke-SaasApi -Method Post -Path "/us/members/join" -Headers @{ Authorization = "Bearer $($newLogin.token)" } -Body @{ inviteCode = $newInvite.code }
    Assert-True ([string]$newMember.userId -eq [string]$newUserId) "邀请码入企失败"

    $members = Invoke-SaasApi -Method Get -Path "/us/members/page?pageNo=1&pageSize=100" -Headers $adminH
    Assert-True ([long]$members.total -ge 3) "成员分页数量不符合预期：total=$($members.total)，listCount=$($members.list.Count)，newUserId=$newUserId"
    $employeeMember = $members.list | Where-Object { [string]$_.userId -eq $employeeId } | Select-Object -First 1
    Assert-True ($null -ne $employeeMember) "固定员工成员不存在"
    $memberUpdated = Invoke-SaasApi -Method Put -Path "/us/members/$($employeeMember.id)" -Headers $adminH -Body @{ departmentId = $DepartmentId; roleId = $employeeMember.roleId; status = 1 }
    Assert-True ($memberUpdated -eq $true) "成员资料更新失败"
    $importPhone = "136" + (Get-Random -Minimum 10000000 -Maximum 99999999)
    $importPhone2 = "135" + (Get-Random -Minimum 10000000 -Maximum 99999999)
    $importResult = Invoke-SaasApi -Method Post -Path "/us/members/import" -Headers $adminH -Body @{ departmentId = $DepartmentId; members = @(@{ name = "批量导入员工-$runTag"; phone = $importPhone; password = $Password }, @{ name = "批量导入员工2-$runTag"; phone = $importPhone2; password = $Password }) }
    Assert-True ($importResult.success -eq 2) "批量导入成员失败"
    # 通过导入员工自己的登录态获取 userId，不再调用已收紧的内部接口 /us/users/phone/**
    $importLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $importPhone; password = $Password }
    $importContext = Invoke-SaasApi -Method Get -Path "/as/auth/context" -Headers @{ Authorization = "Bearer $($importLogin.token)" }
    $importUser = @{ id = $importContext.userId }
    $importLogin2 = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $importPhone2; password = $Password }
    $importContext2 = Invoke-SaasApi -Method Get -Path "/as/auth/context" -Headers @{ Authorization = "Bearer $($importLogin2.token)" }
    $membersAfterImport = Invoke-SaasApi -Method Get -Path "/us/members/page?pageNo=1&pageSize=100" -Headers $adminH
    $importMember = $membersAfterImport.list | Where-Object { [string]$_.userId -eq [string]$importUser.id } | Select-Object -First 1
    Assert-True ($null -ne $importMember) "批量导入成员未写入企业"
    $importMember2 = $membersAfterImport.list | Where-Object { [string]$_.userId -eq [string]$importContext2.userId } | Select-Object -First 1
    Assert-True ($null -ne $importMember2) "第二个批量导入成员未写入企业"
    $resetPassword = "R$([Guid]::NewGuid().ToString('N').Substring(0, 12))a1!"
    $reset = Invoke-SaasApi -Method Post -Path "/us/members/$($importMember.id)/reset-password" -Headers $adminH -Body @{ password = $resetPassword }
    Assert-True ($reset -eq $true) "重置成员密码失败"
    $resetLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $importPhone; password = $resetPassword }
    Assert-True (-not [string]::IsNullOrWhiteSpace($resetLogin.token)) "重置密码后无法登录"
    $deletedImportMember = Invoke-SaasApi -Method Delete -Path "/us/members/$($importMember.id)" -Headers $adminH
    $deletedImportMember2 = Invoke-SaasApi -Method Delete -Path "/us/members/$($importMember2.id)" -Headers $adminH
    Assert-True ($deletedImportMember -eq $true -and $deletedImportMember2 -eq $true) "批量导入测试成员清理失败"
    $deletedMember = Invoke-SaasApi -Method Delete -Path "/us/members/$($newMember.id)" -Headers $adminH
    Assert-True ($deletedMember -eq $true) "测试成员清理失败"
    $deptDeleted = Invoke-SaasApi -Method Delete -Path "/us/departments/$deptId" -Headers $adminH
    Assert-True ($deptDeleted -eq $true) "测试部门清理失败"
}

$courseId = $null
$chapterId = $null
$videoSectionId = $null
$examSectionId = $null
Run-Case "course" "课程、章节、小节、详情、发布" {
    $script:courseId = Invoke-SaasApi -Method Post -Path "/cs/courses" -Headers $adminH -Body @{ name = "全链路测试课程-$runTag"; intro = "全链路自动化测试"; coverUrl = "https://example.com/full-test.png" }
    $script:chapterId = Invoke-SaasApi -Method Post -Path "/cs/chapters" -Headers $adminH -Body @{ courseId = $script:courseId; name = "第一章 自动化"; sort = 1 }
    $script:videoSectionId = Invoke-SaasApi -Method Post -Path "/cs/sections" -Headers $adminH -Body @{ courseId = $script:courseId; chapterId = $script:chapterId; name = "自动化视频"; type = 1; videoUrl = "https://example.com/full.mp4"; duration = 120; sort = 1 }
    $script:examSectionId = Invoke-SaasApi -Method Post -Path "/cs/sections" -Headers $adminH -Body @{ courseId = $script:courseId; chapterId = $script:chapterId; name = "自动化测验"; type = 2; duration = 0; sort = 2 }
    $detail = Invoke-SaasApi -Method Get -Path "/cs/courses/$($script:courseId)" -Headers $adminH
    Assert-True ($detail.name -eq "全链路测试课程-$runTag") "课程详情名称不正确"
    Assert-True ($detail.chapters.Count -eq 1) "课程章节数量不正确"
    $courseUpdated = Invoke-SaasApi -Method Put -Path "/cs/courses/$($script:courseId)" -Headers $adminH -Body @{ name = "全链路测试课程-$runTag"; intro = "更新后的课程简介"; coverUrl = "https://example.com/full-test-v2.png" }
    Assert-True ($courseUpdated -eq $true) "课程编辑失败"
    $chapterUpdated = Invoke-SaasApi -Method Put -Path "/cs/chapters/$($script:chapterId)" -Headers $adminH -Body @{ courseId = $script:courseId; name = "第一章 自动化更新"; sort = 1 }
    Assert-True ($chapterUpdated -eq $true) "章节编辑失败"
    $sectionUpdated = Invoke-SaasApi -Method Put -Path "/cs/sections/$($script:videoSectionId)" -Headers $adminH -Body @{ courseId = $script:courseId; chapterId = $script:chapterId; name = "自动化视频更新"; type = 1; videoUrl = "https://example.com/full-v2.mp4"; duration = 150; sort = 1 }
    Assert-True ($sectionUpdated -eq $true) "小节编辑失败"
    $tempCourseId = Invoke-SaasApi -Method Post -Path "/cs/courses" -Headers $adminH -Body @{ name = "待删除课程-$runTag"; intro = "delete test" }
    $tempDeleted = Invoke-SaasApi -Method Delete -Path "/cs/courses/$tempCourseId" -Headers $adminH
    Assert-True ($tempDeleted -eq $true) "课程删除失败"
    $published = Invoke-SaasApi -Method Put -Path "/cs/courses/$($script:courseId)/publish" -Headers $adminH -Body @{}
    Assert-True ($null -eq $published) "课程发布返回异常"
    $simple = Invoke-SaasApi -Method Get -Path "/cs/courses/simple/list?ids=$($script:courseId)" -Headers $adminH
    Assert-True ($simple.Count -eq 1) "课程简版查询失败"
}

Run-Case "isolation" "跨租户课程数据隔离" {
    $otherUserPhone = "135" + (Get-Random -Minimum 10000000 -Maximum 99999999)
    $null = Invoke-SaasApi -Method Post -Path "/us/users/register" -Body @{ phone = $otherUserPhone; password = $Password; name = "隔离测试管理员" }
    $otherLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $otherUserPhone; password = $Password }
    $otherAuth = @{ Authorization = "Bearer $($otherLogin.token)" }
    $otherTenantId = [long](New-TenantForUser -BaseUrl $BaseUrl -UserId $otherLogin.userId -Name "隔离测试企业-$runTag" -Code "iso-$runTag")
    # 测试辅助函数会重新登录平台超管并轮换其 jti，因此刷新后续用到的平台令牌。
    $script:adminLogin = Invoke-SaasApi -Method Post -Path "/as/auth/login" -Body @{ phone = $AdminPhone; password = $Password }
    $script:adminAuth = @{ Authorization = "Bearer $($script:adminLogin.token)" }
    $script:adminH = @{ Authorization = "Bearer $($script:adminLogin.token)"; "tenant-id" = $TenantId }
    $otherMyTenants = Invoke-SaasApi -Method Get -Path "/as/auth/tenants" -Headers $otherAuth
    Assert-True ($otherMyTenants.Count -eq 1 -and [string]$otherMyTenants[0].tenantId -eq [string]$otherTenantId) "新租户管理员我的企业列表不正确"
    $originalMyTenants = Invoke-SaasApi -Method Get -Path "/as/auth/tenants" -Headers $adminH
    Assert-True (($originalMyTenants | Where-Object { [string]$_.tenantId -eq [string]$otherTenantId }).Count -eq 0) "当前管理员看到了未加入的企业"
    $otherH = @{ Authorization = "Bearer $($otherLogin.token)"; "tenant-id" = [string]$otherTenantId }
    $otherTenant = Invoke-SaasApi -Method Get -Path "/ts/tenants/$otherTenantId" -Headers $otherH
    $tenantAdminUpdate = Invoke-RestMethod -Method Put -Uri "$BaseUrl/ts/tenants/$otherTenantId" -Headers $otherH -ContentType "application/json; charset=utf-8" -Body (@{ name = $otherTenant.name; code = $otherTenant.code; logo = $otherTenant.logo; domain = $otherTenant.domain; contactName = $otherTenant.contactName; contactPhone = $otherTenant.contactPhone; expireTime = $otherTenant.expireTime } | ConvertTo-Json -Depth 10 -Compress)
    Assert-True ($tenantAdminUpdate.code -eq 403) "企业管理员修改企业信息应被拒绝"
    $otherCourseId = Invoke-SaasApi -Method Post -Path "/cs/courses" -Headers $otherH -Body @{ name = "隔离课程-$runTag"; intro = "只在其他租户可见" }
    $otherPage = Invoke-SaasApi -Method Get -Path "/cs/courses/page?pageNo=1&pageSize=100" -Headers $otherH
    Assert-True (($otherPage.list | Where-Object { [string]$_.id -eq [string]$otherCourseId }).Count -eq 1) "其他租户未看到自己的课程"
    $originalPage = Invoke-SaasApi -Method Get -Path "/cs/courses/page?pageNo=1&pageSize=100" -Headers $adminH
    Assert-True (($originalPage.list | Where-Object { [string]$_.id -eq [string]$otherCourseId }).Count -eq 0) "当前租户看到了其他租户课程"
}

$lessonId = $null
Run-Case "learning" "指派、课表课程名、学习上报、记录、进度" {
    $script:lessonId = Invoke-SaasApi -Method Post -Path "/ls/lessons/assign" -Headers $adminH -Body @{ employeeId = $employeeId; courseId = $script:courseId; deadline = "2027-06-30 23:59:59" }
    $my = Invoke-SaasApi -Method Get -Path "/ls/lessons/my" -Headers $employeeH
    $lesson = $my | Where-Object { [string]$_.courseId -eq [string]$script:courseId } | Select-Object -First 1
    Assert-True ($null -ne $lesson) "员工课表缺少新指派课程"
    Assert-True ([string]$lesson.courseName -eq "全链路测试课程-$runTag") "我的课表未回填课程名"
    $lessonDetail = Invoke-SaasApi -Method Get -Path "/ls/lessons/$($script:lessonId)" -Headers $employeeH
    Assert-True ([string]$lessonDetail.courseName -eq "全链路测试课程-$runTag") "getLessonVO 未回填课程名"
    $null = Invoke-SaasApi -Method Post -Path "/ls/learning-records" -Headers $employeeH -Body @{ lessonId = $script:lessonId; sectionId = $script:videoSectionId; moment = 120; duration = 120; finished = $true }
    $records = Invoke-SaasApi -Method Get -Path "/ls/learning-records/lesson/$($script:lessonId)" -Headers $employeeH
    Assert-True ($records.Count -eq 1 -and $records[0].finished -eq $true) "学习记录未完成"
    $progress = Invoke-SaasApi -Method Get -Path "/ls/lessons/$($script:lessonId)" -Headers $employeeH
    Assert-True ([long]$progress.learnedSections -ge 1) "课表进度未更新"
}

Run-Case "points" "学习任务未全部完成时不计企业积分" {
    $dashboard = Invoke-SaasApi -Method Get -Path "/ds/dashboard/tenant?recentDays=7" -Headers $adminH
    Assert-True ([long]$dashboard.totalPoints -eq $script:baselinePoints) "学习任务未全部完成前不应新增积分，基线=$script:baselinePoints，当前=$($dashboard.totalPoints)"
}

$questionId = $null
$examId = $null
$examRecordId = $null
Run-Case "exam" "题库、组卷、答题、自动批阅、成绩、统计" {
    $script:questionId = Invoke-SaasApi -Method Post -Path "/es/questions" -Headers $adminH -Body @{ name = "全链路测试题-$runTag"; type = 1; difficulty = 1; score = 10; options = @("正确项", "错误项"); answer = "1"; analysis = "选择正确项" }
    $script:examId = Invoke-SaasApi -Method Post -Path "/es/exams" -Headers $adminH -Body @{ courseId = $script:courseId; sectionId = $script:examSectionId; name = "全链路测试测验-$runTag"; type = 2; duration = 600; questionIds = @($script:questionId) }
    $take = Invoke-SaasApi -Method Get -Path "/es/exams/section/$($script:examSectionId)" -Headers $employeeH
    Assert-True ($take.id -eq $script:examId) "按小节获取考试失败"
    $submit = Invoke-SaasApi -Method Post -Path "/es/exams/$($script:examId)/submit" -Headers $employeeH -Body @{ duration = 30; details = @(@{ questionId = $script:questionId; answer = "1" }) }
    Assert-True ($submit.Count -eq 1 -and $submit[0].correct -eq $true) "考试自动批阅失败"
    $dashboard = Invoke-SaasApi -Method Get -Path "/ds/dashboard/tenant?recentDays=7" -Headers $adminH
    Assert-True ([long]$dashboard.totalPoints -eq ($script:baselinePoints + 1)) "整条学习任务完成后企业总积分应增加 1 分，基线=$script:baselinePoints，当前=$($dashboard.totalPoints)"
    $null = Invoke-SaasApi -Method Post -Path "/ls/learning-records" -Headers $employeeH -Body @{ lessonId = $script:lessonId; sectionId = $script:videoSectionId; moment = 120; duration = 120; finished = $true }
    $dashboardAfterRepeat = Invoke-SaasApi -Method Get -Path "/ds/dashboard/tenant?recentDays=7" -Headers $adminH
    Assert-True ([long]$dashboardAfterRepeat.totalPoints -eq ($script:baselinePoints + 1)) "重复提交同一课表项不应重复加分，基线=$script:baselinePoints，当前=$($dashboardAfterRepeat.totalPoints)"
    $records = Invoke-SaasApi -Method Get -Path "/es/exams/records/my?pageNo=1&pageSize=20" -Headers $employeeH
    $record = $records.list | Where-Object { [string]$_.examId -eq [string]$script:examId } | Select-Object -First 1
    Assert-True ($null -ne $record) "考试记录未生成"
    $script:examRecordId = [string]$record.id
    $detail = Invoke-SaasApi -Method Get -Path "/es/exams/records/$($script:examRecordId)" -Headers $employeeH
    Assert-True ($detail.Count -eq 1) "考试记录详情为空"
    $stats = Invoke-SaasApi -Method Get -Path "/es/exams/stats?tenantId=$TenantId&examId=$($script:examId)" -Headers $adminH
    Assert-True ([long]$stats.participantCount -ge 1) "考试统计参与人数不正确"
    $certificates = Invoke-SaasApi -Method Get -Path "/es/certificates/my" -Headers $employeeH
    Assert-True ($certificates.Count -ge 1) "正式考试通过后未签发证书"
}

Run-Case "push" "创建推送、异步执行、进度、员工课表" {
    $taskId = Invoke-SaasApi -Method Post -Path "/push/tasks" -Headers $adminH -Body @{ title = "全链路推送-$runTag"; courseId = $script:courseId; targetType = 3; employeeIds = @($employeeId); deadline = "2027-06-30 23:59:59"; required = $true }
    $progress = $null
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Seconds 1
        $progress = Invoke-SaasApi -Method Get -Path "/push/tasks/$taskId/progress" -Headers $adminH
        if ($progress.status -eq 2 -or $progress.status -eq 3) { break }
    }
    Assert-True ($progress.status -eq 2) "推送任务未执行成功，status=$($progress.status)"
    Assert-True ([long]$progress.success -ge 1) "推送成功数应至少为 1"
    $page = Invoke-SaasApi -Method Get -Path "/push/tasks/page?pageNo=1&pageSize=20" -Headers $adminH
    Assert-True ([long]$page.total -ge 1) "推送任务分页为空"
    $retried = Invoke-SaasApi -Method Post -Path "/push/tasks/$taskId/retry" -Headers $adminH -Body @{}
    Assert-True ($retried -eq 0) "已完成且无失败明细时不应重复投递"
}

Run-Case "message" "提醒、站内信、未读、已读、公告" {
    $remind = Invoke-SaasApi -Method Post -Path "/ms/notices/remind" -Headers $adminH -Body @{ type = 2; targetType = 3; employeeIds = @($employeeId); title = "学习提醒-$runTag"; content = "请完成全链路测试课程" }
    Assert-True ([long]$remind.total -ge 1) "学习提醒未生成"
    $noticeId = Invoke-SaasApi -Method Post -Path "/ms/notices" -Headers $adminH -Body @{ title = "测试公告-$runTag"; content = "全链路公告测试"; targetType = 2; employeeIds = @($employeeId) }
    Assert-True ($null -ne $noticeId) "公告创建失败"
    $messages = Invoke-SaasApi -Method Get -Path "/ms/messages?pageNo=1&pageSize=20" -Headers $employeeH
    Assert-True ([long]$messages.total -ge 1) "员工消息中心为空"
    $unread = Invoke-SaasApi -Method Get -Path "/ms/messages/unread/count" -Headers $employeeH
    Assert-True ([long]$unread -ge 1) "未读消息数不正确"
    $messageId = [string]$messages.list[0].id
    $read = Invoke-SaasApi -Method Put -Path "/ms/messages/$messageId/read" -Headers $employeeH -Body @{}
    Assert-True ($read -eq $true) "单条消息已读失败"
    $readAll = Invoke-SaasApi -Method Put -Path "/ms/messages/read-all" -Headers $employeeH -Body @{}
    Assert-True ([long]$readAll -ge 0) "全部已读失败"
    $unreadAfter = Invoke-SaasApi -Method Get -Path "/ms/messages/unread/count" -Headers $employeeH
    Assert-True ($unreadAfter -eq 0) "全部已读后仍有未读消息"
    $noticePage = Invoke-SaasApi -Method Get -Path "/ms/notices/page?pageNo=1&pageSize=20" -Headers $adminH
    Assert-True ([long]$noticePage.total -ge 1) "公告列表为空"
}

Run-Case "promotion" "优惠券发券、平台兑换码生成与企业核销" {
    $couponId = Invoke-SaasApi -Method Post -Path "/prs/coupons" -Headers $adminH -Body @{ name = "全链路满减券-$runTag"; type = 1; discount = 10.00; threshold = 0; totalNum = 20; perLimit = 1; beginTime = "2026-01-01 00:00:00"; endTime = "2027-12-31 23:59:59" }
    $issued = Invoke-SaasApi -Method Post -Path "/prs/coupons/$couponId/issue" -Headers $adminH -Body @{ userIds = @($adminId) }
    Assert-True ([long]$issued -ge 1) "发券失败"
    $mine = Invoke-SaasApi -Method Get -Path "/prs/coupons/my" -Headers $adminH
    $userCoupon = $mine | Where-Object { [string]$_.couponId -eq [string]$couponId -and $_.status -eq 0 } | Select-Object -First 1
    Assert-True ($null -ne $userCoupon) "我的优惠券缺少可用券"
    $script:userCouponId = [string]$userCoupon.id
    $exchangeCodes = Invoke-SaasApi -Method Post -Path "/ops/exchange-codes/batch" -Headers $adminAuth -Body @{ count = 2; targetId = $script:courseId; expireTime = "2027-12-31 23:59:59" }
    Assert-True ($exchangeCodes.Count -eq 2) "批量兑换码生成失败"
    $redeemedTarget = Invoke-SaasApi -Method Post -Path "/prs/exchange-codes/redeem" -Headers $adminH -Body @{ code = $exchangeCodes[0] }
    Assert-True ([string]$redeemedTarget -eq [string]$script:courseId) "兑换码核销结果不正确"
}

Run-Case "trade/pay" "订单、优惠券抵扣、预支付、回调、订阅、退款" {
    $currentSubscription = Invoke-SaasApi -Method Get -Path "/ts/subscriptions/current?tenantId=$TenantId" -Headers $adminH
    Assert-True ($null -ne $currentSubscription -and [int]$currentSubscription.seats -gt 0) "创建支付测试订单前需要有效订阅"
    $targetSeats = [int]$currentSubscription.seats + 5
    $orderId = Invoke-SaasApi -Method Post -Path "/trs/orders" -Headers $adminH -Body @{ planId = $PlanId; seats = $targetSeats; months = 1; userCouponId = $script:userCouponId }
    $order = Invoke-SaasApi -Method Get -Path "/trs/orders/$orderId" -Headers $adminH
    Assert-True ([decimal]$order.discountAmount -gt 0) "优惠券未抵扣订单金额"
    $prepay = Invoke-SaasApi -Method Post -Path "/ps/pay/prepay" -Headers $adminH -Body @{ orderId = $orderId; channel = "mock" }
    Assert-True (-not [string]::IsNullOrWhiteSpace($prepay.tradeNo)) "预支付交易号为空"
    $paid = Invoke-SaasApi -Method Post -Path "/ps/pay/mock/callback" -Headers $adminH -Body @{ tradeNo = $prepay.tradeNo }
    Assert-True ($paid.status -eq 1) "模拟支付未成功"
    $orderPaid = $null
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Seconds 1
        $orderPaid = Invoke-SaasApi -Method Get -Path "/trs/orders/$orderId" -Headers $adminH
        if ($orderPaid.status -eq 4) { break }
    }
    Assert-True ($orderPaid.status -eq 4) "支付回调未在期限内更新订单状态，status=$($orderPaid.status)"
    $subscription = Invoke-SaasApi -Method Get -Path "/ts/subscriptions/current?tenantId=$TenantId" -Headers $adminH
    Assert-True ($null -ne $subscription) "支付后订阅未生效"
    Assert-True ([int]$subscription.seats -eq $targetSeats) "增席支付后订阅席位数不正确"
    $idempotent = Invoke-SaasApi -Method Post -Path "/ps/pay/mock/callback" -Headers $adminH -Body @{ tradeNo = $prepay.tradeNo }
    Assert-True ($idempotent.status -eq 1) "重复支付回调不幂等"
    $refundAmount = [decimal]::Parse([string]$orderPaid.realAmount, [System.Globalization.CultureInfo]::InvariantCulture)
    $refundId = Invoke-SaasApi -Method Post -Path "/ps/pay/refund" -Headers $adminH -Body @{ orderId = $orderId; amount = $refundAmount; reason = "全链路退款测试" }
    Assert-True ($null -ne $refundId) "退款申请失败"
    $refundDone = Invoke-SaasApi -Method Put -Path "/ps/pay/refund/$refundId/audit" -Headers $adminH -Body @{ approved = $true }
    Assert-True ($refundDone -eq $true) "退款审核失败"
    $orderRefunded = $null
    for ($i = 0; $i -lt 20; $i++) {
        Start-Sleep -Seconds 1
        $orderRefunded = Invoke-SaasApi -Method Get -Path "/trs/orders/$orderId" -Headers $adminH
        if ($orderRefunded.status -eq 5) { break }
    }
    Assert-True ($orderRefunded.status -eq 5) "退款回调未在期限内更新订单状态，status=$($orderRefunded.status)"
    $subscriptionAfterRefund = Invoke-SaasApi -Method Get -Path "/ts/subscriptions/current?tenantId=$TenantId" -Headers $adminH
    Assert-True ([int]$subscriptionAfterRefund.seats -eq [int]$currentSubscription.seats) "增席订单退款后未恢复原席位数"
    $bills = Invoke-SaasApi -Method Get -Path "/ts/subscriptions/bills/page?tenantId=$TenantId&pageNo=1&pageSize=20" -Headers $adminH
    Assert-True ($null -ne $bills.list) "账单分页查询失败"
}

Run-Case "remark" "评论、回复、点赞、举报审核、私信" {
    $commentId = Invoke-SaasApi -Method Post -Path "/rs/comments" -Headers $employeeH -Body @{ bizType = "course"; bizId = $script:courseId; parentId = 0; content = "全链路评论-$runTag" }
    $replyId = Invoke-SaasApi -Method Post -Path "/rs/comments" -Headers $adminH -Body @{ bizType = "course"; bizId = $script:courseId; parentId = $commentId; content = "管理员回复-$runTag" }
    Assert-True ($null -ne $replyId) "评论回复失败"
    $comments = Invoke-SaasApi -Method Get -Path "/rs/comments/page?bizType=course&bizId=$($script:courseId)&pageNo=1&pageSize=20" -Headers $adminH
    Assert-True ([long]$comments.total -ge 2) "评论分页数量不正确"
    $liked = Invoke-SaasApi -Method Post -Path "/rs/likes/toggle" -Headers $employeeH -Body @{ bizType = "course"; bizId = $script:courseId }
    Assert-True ($liked -eq $true) "点赞失败"
    $likeCount = Invoke-SaasApi -Method Get -Path "/rs/likes/count?bizType=course&bizId=$($script:courseId)" -Headers $employeeH
    Assert-True ([long]$likeCount -ge 1) "点赞数不正确"
    $reportId = Invoke-SaasApi -Method Post -Path "/rs/reports" -Headers $employeeH -Body @{ bizType = "comment"; bizId = $commentId; reason = "举报测试-$runTag" }
    $audited = Invoke-SaasApi -Method Put -Path "/rs/reports/$reportId/audit" -Headers $adminH -Body @{ status = 1 }
    Assert-True ($audited -eq $true) "举报审核失败"
    $privateId = Invoke-SaasApi -Method Post -Path "/rs/private-messages" -Headers $adminH -Body @{ toUserId = $employeeId; content = "全链路私信-$runTag" }
    Assert-True ($null -ne $privateId) "私信发送失败"
    $unread = Invoke-SaasApi -Method Get -Path "/rs/private-messages/unread/count" -Headers $employeeH
    Assert-True ([long]$unread -ge 1) "私信未读数不正确"
    $conversation = Invoke-SaasApi -Method Get -Path "/rs/private-messages/conversation?peerUserId=$adminId&pageNo=1&pageSize=20" -Headers $employeeH
    Assert-True ([long]$conversation.total -ge 1) "私信会话为空"
    $read = Invoke-SaasApi -Method Put -Path "/rs/private-messages/read?peerUserId=$adminId" -Headers $employeeH -Body @{}
    Assert-True ([long]$read -ge 0) "私信已读失败"
}

Run-Case "search" "课程与知识小节检索" {
    $keyword = [uri]::EscapeDataString("全链路测试课程-$runTag")
    $results = Invoke-SaasApi -Method Get -Path "/ss/search/knowledge?keyword=$keyword&limit=20" -Headers $employeeH
    Assert-True ($results.Count -ge 1) "搜索结果为空"
    Assert-True (($results | Where-Object { [string]$_.courseId -eq [string]$script:courseId }).Count -ge 1) "搜索结果缺少目标课程"
}

Run-Case "media" "上传、分页、详情、删除" {
    $tmpFile = Join-Path $env:TEMP "saas-full-test-$runTag.txt"
    Set-Content -LiteralPath $tmpFile -Value "SaaS media test $runTag" -Encoding UTF8
    try {
        $upload = Invoke-RestMethod -Method Post -Uri "$BaseUrl/mds/media/upload" -Headers $adminH -Form @{ file = Get-Item -LiteralPath $tmpFile; type = "text/plain"; duration = 0 }
        Assert-True ($upload.code -eq 200) "媒体上传失败"
        $mediaId = [string]$upload.data.id
        $page = Invoke-SaasApi -Method Get -Path "/mds/media/page?pageNo=1&pageSize=20&type=text/plain" -Headers $adminH
        Assert-True ([long]$page.total -ge 1) "媒体分页为空"
        $detail = Invoke-SaasApi -Method Get -Path "/mds/media/$mediaId" -Headers $adminH
        Assert-True ($detail.name -like "saas-full-test-*") "媒体详情不正确"
        $deleted = Invoke-SaasApi -Method Delete -Path "/mds/media/$mediaId" -Headers $adminH
        Assert-True ($deleted -eq $true) "媒体删除失败"
    } finally {
        if (Test-Path -LiteralPath $tmpFile) { Remove-Item -LiteralPath $tmpFile -Force }
    }
}

Run-Case "data" "企业看板、完课率、成绩、员工进度" {
    $dashboard = Invoke-SaasApi -Method Get -Path "/ds/dashboard/tenant?recentDays=7" -Headers $adminH
    Assert-True ([long]$dashboard.totalMembers -ge 2) "看板成员数不正确"
    $completion = Invoke-SaasApi -Method Get -Path "/ds/reports/completion?recentDays=7" -Headers $adminH
    Assert-True ($null -ne $completion.byCourse) "完课率报表缺少课程维度"
    $examReport = Invoke-SaasApi -Method Get -Path "/ds/reports/exam?examId=$($script:examId)" -Headers $adminH
    Assert-True ([long]$examReport.participantCount -ge 1) "成绩报表参与人数不正确"
    $employees = Invoke-SaasApi -Method Get -Path "/ds/reports/employees?pageNo=1&pageSize=20" -Headers $adminH
    Assert-True ([long]$employees.total -ge 2) "员工进度报表为空"
}

Run-Case "auth/logout" "退出登录并使 JWT 失效" {
    $null = Invoke-SaasApi -Method Post -Path "/as/auth/logout" -Headers $employeeH -Body @{}
    $failed = $false
    try { $null = Invoke-SaasApi -Method Get -Path "/ls/lessons/my" -Headers $employeeH } catch { $failed = $true }
    Assert-True ($failed) "退出登录后旧 token 仍然可用"
}

Write-Host ""
Write-Host "==== 全链路测试完成 ====" -ForegroundColor Green
Write-Host "通过：$script:Passed，失败：$script:Failed" -ForegroundColor Green
Write-Host "数据标记：$runTag"
