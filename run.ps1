# 一键启动：后端(8080) + 前端(5173) + 浏览器
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$javaHome = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
$nodeDir  = 'C:\dev\extract\node\node-v22.9.0-win-x64'

if (-not $javaHome -or -not (Test-Path "$javaHome\bin\java.exe")) {
    Write-Host '找不到 JAVA_HOME，请先确认 JDK 17 已安装' -ForegroundColor Red; exit 1
}
if (-not (Test-Path "$nodeDir\node.exe")) {
    Write-Host "找不到 Node：$nodeDir" -ForegroundColor Red; exit 1
}

function Test-Port($p) {
    $null -ne (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue)
}

# 后端
if (Test-Port 8080) {
    Write-Host '后端 8080 已在运行，跳过' -ForegroundColor Yellow
} else {
    $jar = "$root\backend\target\lab-reservation-1.0.0.jar"
    if (-not (Test-Path $jar)) {
        Write-Host '正在打包后端…' -ForegroundColor Cyan
        Push-Location "$root\backend"
        & "$javaHome\..\..\maven\apache-maven-3.9.16\bin\mvn.cmd" -q -B -DskipTests package
        Pop-Location
    }
    Write-Host '启动后端 http://127.0.0.1:8080' -ForegroundColor Cyan
    Start-Process -FilePath "$javaHome\bin\java.exe" -ArgumentList @('-jar', $jar, '--spring.profiles.active=local', '--server.port=8080') -RedirectStandardOutput "$root\backend\run.log" -RedirectStandardError "$root\backend\run.err" -WindowStyle Hidden
    for ($i = 0; $i -lt 45; $i++) {
        Start-Sleep -Seconds 2
        try { Invoke-WebRequest 'http://127.0.0.1:8080/api/health' -UseBasicParsing -TimeoutSec 3 | Out-Null; break } catch {}
    }
}

# 前端
if (Test-Port 5173) {
    Write-Host '前端 5173 已在运行，跳过' -ForegroundColor Yellow
} else {
    Write-Host '启动前端 http://127.0.0.1:5173' -ForegroundColor Cyan
    Start-Process -FilePath "$nodeDir\node.exe" -ArgumentList @('node_modules\vite\bin\vite.js', '--port', '5173', '--strictPort', '--host', '127.0.0.1') -WorkingDirectory "$root\frontend" -RedirectStandardOutput "$root\frontend\vite.log" -RedirectStandardError "$root\frontend\vite.err" -WindowStyle Hidden
    for ($i = 0; $i -lt 25; $i++) {
        Start-Sleep -Seconds 2
        try { Invoke-WebRequest 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 3 | Out-Null; break } catch {}
    }
}

Start-Sleep -Seconds 1
Start-Process 'http://127.0.0.1:5173'
Write-Host ''
Write-Host '系统已启动：' -ForegroundColor Green
Write-Host '  前端  http://127.0.0.1:5173'
Write-Host '  后端  http://127.0.0.1:8080'
Write-Host '  账号  admin/admin123 · teacher/teacher123 · student/student123 · dept/dept123'
Write-Host '停止：运行 stop.ps1'