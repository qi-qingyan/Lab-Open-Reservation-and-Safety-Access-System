$ErrorActionPreference = 'Continue'
$base = 'http://127.0.0.1:8080'
$checks = New-Object System.Collections.ArrayList

function Check($name, $cond, $extra = '') {
    if ($cond) { [void]$checks.Add("  OK  $name") } else { [void]$checks.Add("  FAIL $name  $($extra | Out-String)") }
}

function Login($u, $p) {
    $body = @{ username = $u; password = $p } | ConvertTo-Json
    return (Invoke-RestMethod "$base/api/auth/login" -Method POST -Body $body -ContentType 'application/json; charset=utf-8').data.token
}

function Api($method, $url, $token, $obj) {
    $headers = @{ Authorization = "Bearer $token" }
    try {
        if ($obj -ne $null) {
            $json = $obj | ConvertTo-Json
            $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
            $r = Invoke-RestMethod $url -Method $method -Headers $headers -Body $bytes -ContentType 'application/json; charset=utf-8'
        } else {
            $r = Invoke-RestMethod $url -Method $method -Headers $headers
        }
        return @{ ok = $true; code = 0; data = $r.data; message = $r.message }
    } catch {
        $resp = $_.Exception.Response
        $code = if ($resp) { [int]$resp.StatusCode } else { -1 }
        return @{ ok = $false; code = $code; message = $_.Exception.Message }
    }
}

$admT = Login 'admin' 'admin123'
$teaT = Login 'teacher' 'teacher123'
$class = '计算机应用工程专升本2班'

# 0) 确保 teacher 在 2 班
$users = (Api 'GET' "$base/api/admin/users" $admT $null).data.list
$teacher = $users | Where-Object { $_.username -eq 'teacher' }
$null = Api 'POST' "$base/api/admin/users/$($teacher.id)/dept" $admT @{ dept = $class }

# 1) 教师新增学生（应自动归入本班）
$newUser = @{ username = '202541059999'; realName = '新增测试生'; dept = '随便写的班'; role = 'ADMIN'; password = '' }
$r1 = Api 'POST' "$base/api/admin/users" $teaT $newUser
Check "教师新增学生成功（id=$($r1.data.id)）" ($r1.ok)
$list = (Api 'GET' "$base/api/admin/users?keyword=202541059999" $teaT $null).data.list
$created = $list | Select-Object -First 1
Check "教师新增的学生自动归入本班（$($created.dept)）" ($created -and $created.dept -eq $class)
Check "教师新增时角色被强制为学生（$($created.role)）" ($created -and $created.role -eq 'STUDENT')
$loginNew = Api 'POST' "$base/api/auth/login" $null @{ username = '202541059999'; password = '123456' }
Check "新学生用默认密码 123456 登录成功" ($loginNew.ok)

# 2) 编辑姓名与学号
$edit = @{ username = '202541059998'; realName = '改名后的学生'; dept = $class; role = 'STUDENT'; password = '' }
$r2 = Api 'PUT' "$base/api/admin/users/$($created.id)" $teaT $edit
Check "教师改学号+姓名成功" ($r2.ok)
$after = ((Api 'GET' "$base/api/admin/users?keyword=202541059998" $teaT $null).data.list) | Select-Object -First 1
Check "学号已变更（$($after.username)），姓名已变更（$($after.realName)）" ($after -and $after.username -eq '202541059998' -and $after.realName -eq '改名后的学生')

# 3) 学号重复应被拒
$dup = @{ username = '202541059998'; realName = '另一个'; dept = $class; role = 'STUDENT'; password = '' }
$r3 = Api 'POST' "$base/api/admin/users" $admT $dup
Check "重复学号被拒（$($r3.code)）" ($r3.code -eq 409)
$users2 = (Api 'GET' "$base/api/admin/users" $admT $null).data.list
$other = $users2 | Where-Object { $_.username -eq 'student' } | Select-Object -First 1
$r3b = Api 'PUT' "$base/api/admin/users/$($after.id)" $admT @{ username = $other.username; realName = '撞号'; role = 'STUDENT'; password = '' }
Check "改成别人的学号被拒（$($r3b.code)）" ($r3b.code -eq 409)

# 4) 教师改别班学生被拒
$others = $users2 | Where-Object { $_.role -eq 'STUDENT' -and $_.dept -ne $class }
if ($others) {
    $o = $others | Select-Object -First 1
    $r4 = Api 'PUT' "$base/api/admin/users/$($o.id)" $teaT @{ username = $o.username; realName = '越权改名'; role = 'STUDENT'; password = '' }
    Check "教师改别班学生被拒（$($r4.code)）" ($r4.code -eq 403)
}

# 5) 删除学生
$r5 = Api 'DELETE' "$base/api/admin/users/$($after.id)" $teaT $null
Check "教师删除本班学生成功" ($r5.ok)
$gone = (Api 'GET' "$base/api/admin/users?keyword=202541059998" $teaT $null).data.list
Check "删除后列表中不再出现" ($gone.Count -eq 0)
$loginDeleted = Api 'POST' "$base/api/auth/login" $null @{ username = '202541059998'; password = '123456' }
Check "删除后无法登录（$($loginDeleted.code)）" ($loginDeleted.code -eq 401)

# 6) 管理员删除管理员应被拒、不能删自己
$r6 = Api 'DELETE' "$base/api/admin/users/2" $admT $null
Check "删除管理员账号被拒（$($r6.code)）" ($r6.code -eq 403)

$checks -join "`n"
"通过 $($checks.Where({ $_ -like '*  OK  *' }).Count) / 失败 $($checks.Where({ $_ -like '*FAIL*' }).Count)"
