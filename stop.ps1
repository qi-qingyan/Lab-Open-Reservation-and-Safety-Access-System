# 停止本项目的前后端进程
$jar = Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'lab-reservation' }
foreach ($p in $jar) { Stop-Process -Id $p.ProcessId -Force; Write-Host "已停止后端 PID $($p.ProcessId)" }
$node = Get-CimInstance Win32_Process -Filter "Name='node.exe'" | Where-Object { $_.CommandLine -match 'vite' }
foreach ($p in $node) { Stop-Process -Id $p.ProcessId -Force; Write-Host "已停止前端 PID $($p.ProcessId)" }
Write-Host '已停止' -ForegroundColor Green