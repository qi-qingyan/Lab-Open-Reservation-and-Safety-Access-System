$ErrorActionPreference = 'Continue'
$base = 'http://127.0.0.1:8080'
$checks = New-Object System.Collections.ArrayList

function Check($name, $cond, $extra = '') {
    if ($cond) { [void]$checks.Add("  OK  $name") } else { [void]$checks.Add("  FAIL $name  $($extra | Out-String)") }
}

function Api($method, $url, $token, $obj) {
    $headers = @{}
    if ($token) { $headers['Authorization'] = "Bearer $token" }
    try {
        if ($obj -ne $null) {
            $bytes = [System.Text.Encoding]::UTF8.GetBytes(($obj | ConvertTo-Json))
            $r = Invoke-RestMethod $url -Method $method -Headers $headers -Body $bytes -ContentType 'application/json; charset=utf-8'
        } else {
            $r = Invoke-RestMethod $url -Method $method -Headers $headers
        }
        return @{ ok = $true; code = 0; data = $r.data; message = $r.message }
    } catch {
        $resp = $_.Exception.Response
        $code = if ($resp) { [int]$resp.StatusCode } else { -1 }
        $msg = ''
        if ($resp) {
            $sr = New-Object IO.StreamReader($resp.GetResponseStream())
            $body = $sr.ReadToEnd()
            try { $msg = ($body | ConvertFrom-Json).message } catch { $msg = $body }
        }
        return @{ ok = $false; code = $code; message = $msg }
    }
}

$adm = Api 'POST' "$base/api/auth/login" $null @{ username = 'admin'; password = 'admin123' }
$adminToken = $adm.data.token

# 1) 教师注册 -> 待审核，无 token
$suffix = Get-Random -Maximum 9999
$regUser = "newteacher$suffix"
$reg = Api 'POST' "$base/api/auth/register" $null @{ username = $regUser; password = 'abc123456'; realName = '新注册教师'; role = 'TEACHER' }
Check "教师注册返回 needApproval=$($reg.data.needApproval)" ($reg.data.needApproval -eq $true)
Check "教师注册不返回 token" ([string]::IsNullOrEmpty($reg.data.token))
Check "提示信息：$($reg.data.message)" ([bool]$reg.data.message)
$regId = $reg.data.id

# 2) 待审核账号不能登录
$loginPending = Api 'POST' "$base/api/auth/login" $null @{ username = $regUser; password = 'abc123456' }
Check "待审核账号登录被拒（$($loginPending.code)）：$($loginPending.message)" ($loginPending.code -eq 403 -and $loginPending.message -like '*审核*')

# 3) 管理员能看到待审核列表
$pending = Api 'GET' "$base/api/admin/audit/pending" $adminToken $null
$found = @($pending.data | Where-Object { $_.username -eq $regUser })
Check "管理员待审核列表包含该账号" ($found.Count -eq 1)
$count = Api 'GET' "$base/api/admin/audit/pending/count" $adminToken $null
Check "待审核数量角标：$($count.data.count)" ($count.data.count -ge 1)

# 4) 审核通过后可以登录
$approve = Api 'POST' "$base/api/admin/audit/$regId/approve" $adminToken @{}
Check "审核通过" ($approve.ok)
$loginOk = Api 'POST' "$base/api/auth/login" $null @{ username = $regUser; password = 'abc123456' }
Check "审核通过后可登录（角色 $($loginOk.data.role)）" ($loginOk.ok -and $loginOk.data.role -eq 'TEACHER')

# 5) 学生注册无需审核
$stuUser = "newstu$suffix"
$regStu = Api 'POST' "$base/api/auth/register" $null @{ username = $stuUser; password = 'abc123456'; realName = '新注册学生'; role = 'STUDENT' }
Check "学生注册直接返回 token（无需审核）" (-not [string]::IsNullOrEmpty($regStu.data.token))

# 6) 驳回流程
$regUser2 = "rejectteacher$suffix"
$reg2 = Api 'POST' "$base/api/auth/register" $null @{ username = $regUser2; password = 'abc123456'; realName = '待驳回教师'; role = 'TEACHER' }
$reject = Api 'POST' "$base/api/admin/audit/$($reg2.data.id)/reject" $adminToken @{}
Check "审核驳回成功" ($reject.ok)
$loginRejected = Api 'POST' "$base/api/auth/login" $null @{ username = $regUser2; password = 'abc123456' }
Check "驳回后无法登录（$($loginRejected.code)）" ($loginRejected.code -eq 403)

# 7) 非管理员不能审核
$teaToken = (Api 'POST' "$base/api/auth/login" $null @{ username = 'teacher'; password = 'teacher123' }).data.token
$denied = Api 'GET' "$base/api/admin/audit/pending" $teaToken $null
Check "教师访问审核接口被拒（$($denied.code)）" ($denied.code -eq 403)

$checks -join "`n"
"通过 $($checks.Where({ $_ -like '*  OK  *' }).Count) / 失败 $($checks.Where({ $_ -like '*FAIL*' }).Count)"
