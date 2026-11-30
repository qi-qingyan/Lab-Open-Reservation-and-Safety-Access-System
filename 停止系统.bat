@echo off
echo Stopping lab-reservation...
wmic process where "name='javaw.exe' and commandline like '%%lab-reservation%%'" delete >nul 2>&1
wmic process where "name='java.exe' and commandline like '%%lab-reservation%%'" delete >nul 2>&1
powershell -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='node.exe'\" | Where-Object { $_.CommandLine -match 'vite' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }" >nul 2>&1
echo Done.
timeout /t 2 >nul