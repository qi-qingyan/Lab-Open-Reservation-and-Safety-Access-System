# CI 用的便携版构建脚本（GitHub Actions 也用它）
# 用法：pwsh -File scripts/ci-build-portable.ps1 -OutDir dist
param(
    [string]$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path,
    [string]$OutDir   = (Join-Path $PSScriptRoot '..' 'dist')
)

$ErrorActionPreference = 'Stop'
$appName  = 'LabReservation'
$finalDir = Join-Path $OutDir 'LabReservation-portable'
$work     = Join-Path $OutDir '_work'

Write-Host "== 1/5 构建后端 jar =="
Push-Location (Join-Path $RepoRoot 'backend')
& mvn -B -q -DskipTests clean package
if ($LASTEXITCODE -ne 0) { throw 'mvn package 失败' }
Pop-Location
$jar = Join-Path $RepoRoot 'backend\target\lab-reservation-1.0.0.jar'
if (-not (Test-Path $jar)) { throw "找不到 jar：$jar" }

Write-Host "== 2/5 jlink 精简运行时 =="
New-Item -ItemType Directory -Force -Path $work | Out-Null
$runtime = Join-Path $work 'runtime-min'
if (Test-Path $runtime) { Remove-Item $runtime -Recurse -Force }
& jlink --add-modules java.base,java.sql,java.naming,java.desktop,java.management,java.instrument,java.security.jgss,jdk.unsupported,java.xml,java.net.http,jdk.crypto.ec,jdk.zipfs `
    --output $runtime --strip-debug --no-header-files --no-man-pages --compress=2
if ($LASTEXITCODE -ne 0) { throw 'jlink 失败' }

Write-Host "== 3/5 jpackage app-image =="
$inputDir = Join-Path $work 'input'
if (Test-Path $inputDir) { Remove-Item $inputDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $inputDir | Out-Null
Copy-Item $jar $inputDir
$dest = Join-Path $work 'jpackage-out'
if (Test-Path $dest) { Remove-Item $dest -Recurse -Force }
& jpackage --type app-image --name $appName --app-version '1.0.0' `
    --input $inputDir --main-jar 'lab-reservation-1.0.0.jar' `
    --main-class 'org.springframework.boot.loader.launch.JarLauncher' `
    --runtime-image $runtime --dest $dest --java-options '-Dfile.encoding=UTF-8' `
    --description '实验室开放预约与安全准入系统'
if ($LASTEXITCODE -ne 0) { throw 'jpackage 失败' }

Write-Host "== 4/5 组装（启动脚本 + 文档）=="
if (Test-Path $finalDir) { Remove-Item $finalDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
Copy-Item (Join-Path $dest $appName) $finalDir -Recurse

$startBat = @"
@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo 正在启动实验室预约系统，请稍候...
start "" "%~dp0LabReservation.exe" --spring.profiles.active=local --server.port=8080
timeout /t 12 >nul
start "" http://127.0.0.1:8080
echo 已启动：http://127.0.0.1:8080
echo 账号：admin/admin123  teacher/teacher123  student/student123
timeout /t 8 >nul
"@
[IO.File]::WriteAllText((Join-Path $finalDir '启动.bat'), $startBat, [Text.Encoding]::GetEncoding(936))

$stopBat = @"
@echo off
chcp 65001 >nul
taskkill /f /im LabReservation.exe >nul 2>&1
echo 已停止
timeout /t 2 >nul
"@
[IO.File]::WriteAllText((Join-Path $finalDir '停止.bat'), $stopBat, [Text.Encoding]::GetEncoding(936))

$clearSrc = Join-Path $RepoRoot 'scripts\清空数据.bat'
if (Test-Path $clearSrc) {
    $clearTxt = [IO.File]::ReadAllText($clearSrc, [Text.Encoding]::UTF8)
    [IO.File]::WriteAllText((Join-Path $finalDir '清空数据.bat'), $clearTxt, [Text.Encoding]::GetEncoding(936))
}

# 文档
$docSrc = Join-Path $RepoRoot 'docs'
$docDir = Join-Path $finalDir '文档'
New-Item -ItemType Directory -Force -Path $docDir | Out-Null
$map = @{
    '实验室预约系统-项目介绍.pdf' = '01-项目介绍.pdf'
    '答辩演示脚本.docx'           = '02-答辩演示脚本.docx'
    '03-代码导读.pdf'             = '03-代码导读.pdf'
    '03-代码导读.docx'            = '03-代码导读.docx'
    '04-答辩题库.pdf'             = '04-答辩题库.pdf'
    '04-答辩题库.docx'            = '04-答辩题库.docx'
}
foreach ($k in $map.Keys) {
    $src = Join-Path $docSrc $k
    if (Test-Path $src) { Copy-Item $src (Join-Path $docDir $map[$k]) -Force }
}
foreach ($sub in @('diagrams', 'annotated')) {
    $s = Join-Path $docSrc $sub
    if (Test-Path $s) {
        $targetName = if ($sub -eq 'diagrams') { '05-调用链图' } else { '06-逐行注释' }
        $target = Join-Path $docDir $targetName
        New-Item -ItemType Directory -Force -Path $target | Out-Null
        Get-ChildItem $s -File | ForEach-Object { Copy-Item $_.FullName $target -Force }
    }
}

$readme = @"
实验室开放预约与安全准入系统 · 便携版
=====================================

【怎么用】
1. 解压到任意目录（建议放到 D 盘或 U 盘）
2. 双击 启动.bat
3. 浏览器自动打开 http://127.0.0.1:8080
4. 关闭：双击 停止.bat
5. 重置数据：双击 清空数据.bat

【账号】
admin   / admin123    管理员
teacher / teacher123  教师
student / student123  学生
dept    / dept123     院系管理员

【环境要求】
- Windows 10/11 64 位
- 不需要安装 Java / MySQL / Node，也不需要联网
- 端口 8080 不能被占用

【文档】
01-项目介绍.pdf / 02-答辩演示脚本 / 03-代码导读 / 04-答辩题库
05-调用链图（预约、门禁、登录时序图）
06-逐行注释（核心代码注释版）

开源仓库：https://github.com/qi-qingyan/Lab-Open-Reservation-and-Safety-Access-System
"@
[IO.File]::WriteAllText((Join-Path $finalDir '使用说明.txt'), $readme, (New-Object Text.UTF8Encoding($true)))

Write-Host "== 5/5 打包 zip =="
$zip = Join-Path $OutDir 'LabReservation-portable.zip'
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path (Join-Path $finalDir '*') -DestinationPath $zip -CompressionLevel Optimal
Write-Host ("完成：{0}（{1:N1} MB）" -f $zip, ((Get-Item $zip).Length / 1MB))
