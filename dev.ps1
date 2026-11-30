# Start backend (8080) + frontend (5173), then open the browser.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$javaHome = [Environment]::GetEnvironmentVariable('JAVA_HOME', 'User')
if (-not $javaHome) { $javaHome = 'C:\dev\extract\jdk17\jdk-17.0.21.1+2' }
$nodeDir = 'C:\dev\extract\node\node-v22.9.0-win-x64'
$mvnCmd  = 'C:\dev\extract\maven\apache-maven-3.9.16\bin\mvn.cmd'

if (-not (Test-Path "$javaHome\bin\java.exe")) { Write-Host "JDK not found: $javaHome" -ForegroundColor Red; exit 1 }
if (-not (Test-Path "$nodeDir\node.exe"))     { Write-Host "Node not found: $nodeDir" -ForegroundColor Red; exit 1 }

function Test-Port($p) {
    return $null -ne (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue)
}

if (Test-Port 8080) {
    Write-Host '[backend] already running on 8080'
} else {
    $jar = Join-Path $root 'backend\target\lab-reservation-1.0.0.jar'
    if (-not (Test-Path $jar)) {
        Write-Host '[backend] building jar...' -ForegroundColor Cyan
        Push-Location (Join-Path $root 'backend')
        & $mvnCmd -q -B -DskipTests package
        Pop-Location
    }
    Write-Host '[backend] starting http://127.0.0.1:8080' -ForegroundColor Cyan
    Start-Process -FilePath "$javaHome\bin\java.exe" -ArgumentList @('-jar', $jar, '--spring.profiles.active=local', '--server.port=8080') -RedirectStandardOutput (Join-Path $root 'backend\run.log') -RedirectStandardError (Join-Path $root 'backend\run.err') -WindowStyle Hidden
    for ($i = 0; $i -lt 45; $i++) {
        Start-Sleep -Seconds 2
        try { Invoke-WebRequest 'http://127.0.0.1:8080/api/health' -UseBasicParsing -TimeoutSec 3 | Out-Null; break } catch {}
    }
}

if (Test-Port 5173) {
    Write-Host '[frontend] already running on 5173'
} else {
    Write-Host '[frontend] starting http://127.0.0.1:5173' -ForegroundColor Cyan
    Start-Process -FilePath "$nodeDir\node.exe" -ArgumentList @('node_modules\vite\bin\vite.js', '--port', '5173', '--strictPort', '--host', '127.0.0.1') -WorkingDirectory (Join-Path $root 'frontend') -RedirectStandardOutput (Join-Path $root 'frontend\vite.log') -RedirectStandardError (Join-Path $root 'frontend\vite.err') -WindowStyle Hidden
    for ($i = 0; $i -lt 25; $i++) {
        Start-Sleep -Seconds 2
        try { Invoke-WebRequest 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 3 | Out-Null; break } catch {}
    }
}

Start-Sleep -Seconds 1
Start-Process 'http://127.0.0.1:5173'
Write-Host ''
Write-Host 'App is running:' -ForegroundColor Green
Write-Host '  frontend  http://127.0.0.1:5173'
Write-Host '  backend   http://127.0.0.1:8080'
Write-Host '  accounts  admin/admin123  teacher/teacher123  student/student123'
Write-Host '  stop      run stop.ps1'
