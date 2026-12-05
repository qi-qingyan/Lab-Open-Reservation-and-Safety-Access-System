@echo off
chcp 65001 >nul
title 清空数据 - 实验室预约系统
cd /d "%~dp0"

echo ================================================
echo    实验室预约系统 - 一键清空数据
echo ================================================
echo.
echo  1. 停止正在运行的程序
echo  2. 把 data 文件夹改名备份（不删除，可回滚）
echo  3. 重新启动即为全新初始数据
echo.
echo  当前目录: %CD%
echo.

if not exist "data" (
  echo [提示] 没有 data 文件夹，本来就是干净的。
  echo        直接双击 启动.bat 即可生成初始数据。
  echo.
  pause
  exit /b 0
)

if /i "%~1"=="/y" goto :doit

echo [确认] 将清空 data 文件夹里的所有数据。
choice /c YN /n /m "        确认执行吗？[Y=是 / N=取消] "
if errorlevel 2 goto :cancel
echo.

:doit
echo [1/3] 停止程序...
taskkill /f /im LabReservation.exe >nul 2>&1
if errorlevel 1 (echo       程序未在运行，跳过) else (echo       已停止)
ping -n 3 127.0.0.1 >nul

echo [2/3] 备份并清空 data ...
set "STAMP="
for /f "usebackq delims=" %%i in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd_HHmmss"`) do set "STAMP=%%i"
if not defined STAMP set "STAMP=backup"
set "BACKUP=data_backup_%STAMP%"

if exist "%BACKUP%" rmdir /s /q "%BACKUP%"
ren "data" "%BACKUP%" >nul 2>&1
if exist "data" (
  echo       [失败] data 文件夹被占用，请关闭程序后再试。
  echo.
  pause
  exit /b 1
)
echo       已备份为 %BACKUP%

echo [3/3] 完成。
echo.
echo ================================================
echo   数据已清空，重新启动即为初始状态
echo   旧数据在: %BACKUP%  （确认不需要可手动删除）
echo ================================================
echo.
if /i "%~1"=="/y" goto :eof
echo 按任意键退出（之后双击 启动.bat 开始使用）
pause >nul
exit /b 0

:cancel
echo.
echo 已取消，数据未改动。
echo.
pause
exit /b 0
