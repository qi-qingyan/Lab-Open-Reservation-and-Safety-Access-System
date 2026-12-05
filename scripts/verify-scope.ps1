$ErrorActionPreference = 'Continue'
$base = 'http://127.0.0.1:8080'
$checks = New-Object System.Collections.ArrayList

function Check($name, $cond, $extra = '') {
    if ($cond) { [void]$checks.Add("  OK  $name") } else { [void]$checks.Add("  FAIL $name  $($extra | Out-String)") }
}

function Login($u, $p) {
    $body = @{ username = $u; password = $p } | ConvertTo-Json
    $r = Invoke-RestMethod "$base/api/auth/login" -Method POST -Body $body -ContentType 'application/json; charset=utf-8'
    return $r.data.token
}

function PostJson($url, $token, $obj) {
    $body = $obj | ConvertTo-Json
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($body)
    try {
        $r = Invoke-RestMethod $url -Method POST -Headers @{ Authorization = "Bearer $token" } -Body $bytes -ContentType 'application/json; charset=utf-8'
        return @{ ok = $true; code = 0; data = $r.data; message = $r.message }
    } catch {
        $resp = $_.Exception.Response
        $code = if ($resp) { [int]$resp.StatusCode } else { -1 }
        return @{ ok = $false; code = $code; message = $_.Exception.Message }
    }
}

$admT = Login 'admin' 'admin123'
$teaT = Login 'teacher' 'teacher123'
$stuT = Login 'student' 'student123'
$AH = @{ Authorization = "Bearer $admT" }
$TH = @{ Authorization = "Bearer $teaT" }

# 0) 修复数据：把 student(id=4) 归回本班，teacher 班级设为同班
$class = '计算机应用工程专升本2班'
$null = PostJson "$base/api/admin/users/4/dept" $admT @{ dept = $class }
$null = PostJson "$base/api/admin/users/3/dept" $admT @{ dept = $class }

# 1) 管理员看全部
$all = (Invoke-RestMethod "$base/api/admin/users" -Headers $AH).data
Check "管理员范围=$($all.scope)，可见 $($all.list.Count) 人" ($all.scope -eq 'ALL' -and $all.list.Count -ge 5)

# 2) 教师只看本班
$mine = (Invoke-RestMethod "$base/api/admin/users" -Headers $TH).data
Check "教师范围=$($mine.scope)，班级「$($mine.teacherDept)」，可见 $($mine.list.Count) 人" ($mine.scope -eq 'CLASS')
$outOfScope = @($mine.list | Where-Object { $_.role -eq 'STUDENT' -and $_.dept -ne $mine.teacherDept })
Check "教师列表里没有别班学生" ($outOfScope.Count -eq 0)

# 3) 姓名搜索
$k1 = (Invoke-RestMethod "$base/api/admin/users?keyword=赵" -Headers $AH).data
Check "管理员按姓名搜「赵」→ $($k1.list.Count) 条" ($k1.list.Count -ge 1)
$k2 = (Invoke-RestMethod "$base/api/admin/users?keyword=赵" -Headers $TH).data
Check "教师搜本班学生「赵」→ $($k2.list.Count) 条" ($k2.list.Count -ge 1)
$k3 = (Invoke-RestMethod "$base/api/admin/users?keyword=钱" -Headers $TH).data
Check "教师搜别班学生「钱」→ 0 条（范围外不可见）" ($k3.list.Count -eq 0)
$k4 = (Invoke-RestMethod "$base/api/admin/users?keyword=202541059901" -Headers $AH).data
Check "按用户名搜索也能命中 → $($k4.list.Count) 条" ($k4.list.Count -ge 1)

# 4) 教师改别班学生 → 403
$other = @($all.list | Where-Object { $_.role -eq 'STUDENT' -and $_.dept -ne $class }) | Select-Object -First 1
if ($other) {
    $r = PostJson "$base/api/admin/users/$($other.id)/dept" $teaT @{ dept = 'x' }
    Check "教师改别班学生（$($other.realName)）被拒：$($r.code)" ($r.code -eq 403)
} else {
    Check "需要一条别班学生数据用于测试" $false
}

# 5) 教师改本班学生 → 允许
$own = @($mine.list | Where-Object { $_.role -eq 'STUDENT' }) | Select-Object -First 1
$r2 = PostJson "$base/api/admin/users/$($own.id)/dept" $teaT @{ dept = $class }
Check "教师改本班学生（$($own.realName)）成功" ($r2.ok)

# 6) 学生无权
try {
    Invoke-RestMethod "$base/api/admin/users" -Headers @{ Authorization = "Bearer $stuT" } | Out-Null
    Check "学生访问用户列表被拒" $false
} catch {
    Check "学生访问用户列表被拒（$([int]$_.Exception.Response.StatusCode)）" ([int]$_.Exception.Response.StatusCode -eq 403)
}

$checks -join "`n"
"通过 $($checks.Where({ $_ -like '*  OK  *' }).Count) / 失败 $($checks.Where({ $_ -like '*FAIL*' }).Count)"
