# 构建最新版便携包，并把学习文档一并打包
# 用法：powershell -ExecutionPolicy Bypass -File build-portable.ps1
$ErrorActionPreference = 'Stop'

$proj    = 'C:\Users\孔子聪\projects\lab-reservation'
$javaHome = 'C:\dev\extract\jdk17\jdk-17.0.21.1+2'
$mvnCmd  = 'C:\dev\extract\maven\apache-maven-3.9.16\bin\mvn.cmd'
$outRoot = 'F:\github\便携版'
$work    = Join-Path $outRoot '_build'
$appName = 'LabReservation'
$finalDir = Join-Path $outRoot '实验室预约系统-便携版'

Write-Host '=== 1/6 打包后端 jar（含最新前端） ===' -ForegroundColor Cyan
Push-Location (Join-Path $proj 'backend')
& $mvnCmd -q -B -DskipTests clean package
if ($LASTEXITCODE -ne 0) { throw 'mvn package 失败' }
Pop-Location
$jar = Join-Path $proj 'backend\target\lab-reservation-1.0.0.jar'
if (-not (Test-Path $jar)) { throw "找不到 jar: $jar" }
Write-Host ("  jar: {0:N1} MB" -f ((Get-Item $jar).Length / 1MB))

Write-Host '=== 2/6 准备 jlink 精简运行时 ===' -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path $work | Out-Null
$runtime = Join-Path $work 'runtime-min'
if (Test-Path $runtime) { Remove-Item $runtime -Recurse -Force }
& (Join-Path $javaHome 'bin\jlink.exe') `
    --add-modules java.base,java.sql,java.naming,java.desktop,java.management,java.instrument,java.security.jgss,jdk.unsupported,java.xml,java.net.http,jdk.crypto.ec,jdk.zipfs `
    --output $runtime --strip-debug --no-header-files --no-man-pages --compress=2
Write-Host ("  runtime: {0:N1} MB" -f (((Get-ChildItem $runtime -Recurse -File | Measure-Object Length -Sum).Sum) / 1MB))

Write-Host '=== 3/6 jpackage 生成 app-image ===' -ForegroundColor Cyan
$inputDir = Join-Path $work 'input'
if (Test-Path $inputDir) { Remove-Item $inputDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $inputDir | Out-Null
Copy-Item $jar $inputDir

$dest = Join-Path $work 'dist'
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
& (Join-Path $javaHome 'bin\jpackage.exe') `
    --type app-image `
    --name $appName `
    --app-version '1.0.0' `
    --input $inputDir `
    --main-jar 'lab-reservation-1.0.0.jar' `
    --main-class 'org.springframework.boot.loader.launch.JarLauncher' `
    --runtime-image $runtime `
    --dest $dest `
    --java-options '-Dfile.encoding=UTF-8' `
    --description '实验室开放预约与安全准入系统'
if ($LASTEXITCODE -ne 0) { throw 'jpackage 失败' }

Write-Host '=== 4/6 组装最终目录（含启动脚本与文档） ===' -ForegroundColor Cyan
if (Test-Path $finalDir) { Remove-Item $finalDir -Recurse -Force }
Copy-Item (Join-Path $dest $appName) $finalDir -Recurse

# ---- 启动 / 停止脚本 ----
$startBat = @"
@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo 正在启动实验室预约系统，请稍候 10 秒...
start "" "%~dp0LabReservation.exe" --spring.profiles.active=local --server.port=8080
timeout /t 12 >nul
start "" http://127.0.0.1:8080
echo.
echo 已启动：http://127.0.0.1:8080
echo 账号：admin/admin123  teacher/teacher123  student/student123
echo 文档在「文档」文件夹里
echo 关闭：双击 停止.bat
timeout /t 8 >nul
"@
[IO.File]::WriteAllText((Join-Path $finalDir '启动.bat'), $startBat, [Text.Encoding]::Default)

$stopBat = @"
@echo off
chcp 65001 >nul
taskkill /f /im LabReservation.exe >nul 2>&1
echo 已停止
timeout /t 2 >nul
"@
[IO.File]::WriteAllText((Join-Path $finalDir '停止.bat'), $stopBat, [Text.Encoding]::Default)

# ---- 一键清空数据 ----
$clearSrc = Join-Path $proj 'scripts\清空数据.bat'
if (Test-Path $clearSrc) {
    $clearTxt = [IO.File]::ReadAllText($clearSrc, [Text.Encoding]::UTF8)
    [IO.File]::WriteAllText((Join-Path $finalDir '清空数据.bat'), $clearTxt, [Text.Encoding]::GetEncoding(936))
    Write-Host '  + 清空数据.bat'
}

# ---- 文档 ----

$docDir = Join-Path $finalDir '文档'
New-Item -ItemType Directory -Force -Path $docDir | Out-Null

function Copy-Doc($srcRel, $dstName) {
    $src = Join-Path $proj $srcRel
    if (Test-Path $src) {
        Copy-Item $src (Join-Path $docDir $dstName) -Force
        Write-Host "  + $dstName"
    } else {
        Write-Host "  ! 缺失: $srcRel" -ForegroundColor Yellow
    }
}

Copy-Doc 'docs\实验室预约系统-项目介绍.pdf'  '01-项目介绍.pdf'
Copy-Doc 'docs\答辩演示脚本.docx'            '02-答辩演示脚本.docx'
Copy-Doc 'docs\答辩演示脚本.md'              '02-答辩演示脚本.md'
Copy-Doc 'docs\03-代码导读.pdf'              '03-代码导读.pdf'
Copy-Doc 'docs\03-代码导读.docx'             '03-代码导读.docx'
Copy-Doc 'docs\03-代码导读.md'               '03-代码导读.md'
Copy-Doc 'docs\04-答辩题库.pdf'              '04-答辩题库.pdf'
Copy-Doc 'docs\04-答辩题库.docx'             '04-答辩题库.docx'
Copy-Doc 'docs\04-答辩题库.md'               '04-答辩题库.md'

New-Item -ItemType Directory -Force -Path (Join-Path $docDir '05-调用链图') | Out-Null
Get-ChildItem (Join-Path $proj 'docs\diagrams') -File | ForEach-Object {
    Copy-Item $_.FullName (Join-Path $docDir '05-调用链图') -Force
}
Write-Host "  + 05-调用链图/（3 张 PNG + 3 个源文件）"

New-Item -ItemType Directory -Force -Path (Join-Path $docDir '06-逐行注释') | Out-Null
Get-ChildItem (Join-Path $proj 'docs\annotated') -File | ForEach-Object {
    Copy-Item $_.FullName (Join-Path $docDir '06-逐行注释') -Force
}
Write-Host "  + 06-逐行注释/"

# ---- 使用说明 ----
$readme = @"
实验室开放预约与安全准入系统 · 便携版（最新版）
=================================================

【怎么用】
1. 整个文件夹复制到目标电脑（U 盘/网盘均可）
2. 双击 启动.bat
3. 浏览器自动打开 http://127.0.0.1:8080
4. 关闭：双击 停止.bat

【账号】
admin   / admin123    管理员
teacher / teacher123  教师
student / student123  学生
dept    / dept123     院系管理员

【环境要求】
- Windows 10/11 64 位
- 不需要安装 Java / MySQL / Node，也不需要联网
- 端口 8080 不能被占用；被占用时改 启动.bat 里的 --server.port

【数据在哪】
- 本目录下 data 文件夹（H2 数据库，首次启动自动生成）
- 想清空重来：关闭程序 → 删除 data 文件夹 → 重新启动

【文档文件夹里有什么】
01-项目介绍.pdf          系统功能介绍（8 页，可打印）
02-答辩演示脚本.docx      答辩 14 分钟演示流程（含 8 分钟精简版）
03-代码导读.pdf          ★ 怎么读懂这套代码（架构地图 + 三天速成读法）
04-答辩题库.pdf          ★ 30 个答辩问题 + 标准答案
05-调用链图/             ★ 预约 / 门禁 / 登录鉴权 三张时序图
06-逐行注释/             ★ 核心代码逐行注释版（对照阅读用）

【本机开发（可选）】
开源仓库：https://github.com/qi-qingyan/Lab-Open-Reservation-and-Safety-Access-System
"@
[IO.File]::WriteAllText((Join-Path $finalDir '使用说明.txt'), $readme, (New-Object Text.UTF8Encoding($true)))

Write-Host '=== 5/6 打包 zip ===' -ForegroundColor Cyan
$zip = Join-Path $outRoot '实验室预约系统-便携版.zip'
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path (Join-Path $finalDir '*') -DestinationPath $zip -CompressionLevel Optimal
Write-Host ("  zip: {0:N1} MB" -f ((Get-Item $zip).Length / 1MB))

Write-Host '=== 6/6 汇总 ===' -ForegroundColor Cyan
$files = Get-ChildItem $finalDir -Recurse -File
Write-Host ("  解压后: {0:N1} MB / {1} 个文件" -f (($files | Measure-Object Length -Sum).Sum / 1MB), $files.Count)
Get-ChildItem $finalDir | Select-Object Name | ForEach-Object { Write-Host "    - $($_.Name)" }
Write-Host '完成。' -ForegroundColor Green
