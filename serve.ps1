# 单进程启动：一个 jar 同时提供页面和接口（不需要 Node、不需要我）
# 用法：双击 启动系统.bat  =>  自动打开 http://127.0.0.1:8080
$ErrorActionPreference = 'SilentlyContinue'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$jar  = Join-Path $root 'backend\target\lab-reservation-1.0.0.jar'
$javaHome = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
if (-not $javaHome) { $javaHome = 'C:\dev\extract\jdk17\jdk-17.0.21.1+2' }
$javaW = Join-Path $javaHome 'bin\javaw.exe'
$url   = 'http://127.0.0.1:8080'

function Test-Running {
    return $null -ne (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)
}

if (-not (Test-Path $javaW)) {
    Write-Host "未找到 Java：$javaW" -ForegroundColor Red
    Start-Sleep -Seconds 5
    exit 1
}
if (-not (Test-Path $jar)) {
    Write-Host "未找到程序包：$jar" -ForegroundColor Red
    Write-Host "请先在 backend 目录执行：mvn -DskipTests package"
    Start-Sleep -Seconds 5
    exit 1
}

if (Test-Running) {
    Write-Host '程序已在运行，直接打开页面…' -ForegroundColor Yellow
} else {
    Write-Host '正在启动实验室预约系统…' -ForegroundColor Cyan
    Start-Process -FilePath $javaW -ArgumentList @(
        '-jar', "`"$jar`"",
        '--spring.profiles.active=local',
        '--server.port=8080'
    ) -WorkingDirectory (Join-Path $root 'backend') -WindowStyle Hidden

    $ok = $false
    for ($i = 0; $i -lt 45; $i++) {
        Start-Sleep -Seconds 2
        if (Test-Running) {
            try { Invoke-WebRequest "$url/api/health" -UseBasicParsing -TimeoutSec 3 | Out-Null; $ok = $true; break } catch {}
        }
    }
    if (-not $ok) {
        Write-Host '启动超时，请查看 backend\run.log' -ForegroundColor Red
        Start-Sleep -Seconds 5
        exit 1
    }
    Write-Host '启动完成' -ForegroundColor Green
}

Start-Process $url
Write-Host ''
Write-Host '访问地址：http://127.0.0.1:8080' -ForegroundColor Green
Write-Host '账号：admin/admin123  teacher/teacher123  student/student123  dept/dept123'
Write-Host '停止：双击 停止系统.bat'
Start-Sleep -Seconds 3
