# Repair F: NTFS (MFT corruption) - ASCII only to avoid PowerShell 5.1 encoding issues
$logDir = 'C:\ensp-tmp'
New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$log = Join-Path $logDir 'chkdsk-f.log'

try {
    "=== chkdsk F: /f start $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') ===" | Out-File $log -Encoding utf8
    $out = & chkdsk.exe F: /f 2>&1 | Out-String
    $code = $LASTEXITCODE
    $out | Out-File $log -Append -Encoding utf8
    "=== chkdsk exit code: $code ===" | Out-File $log -Append -Encoding utf8

    $vol = Get-Volume -DriveLetter F -ErrorAction SilentlyContinue
    if ($vol) {
        "Volume F: FileSystem=$($vol.FileSystem) SizeGB=$([math]::Round($vol.Size/1GB,1)) FreeGB=$([math]::Round($vol.SizeRemaining/1GB,1))" | Out-File $log -Append -Encoding utf8
    } else {
        "Get-Volume returned nothing for F:" | Out-File $log -Append -Encoding utf8
    }

    if (Test-Path 'F:\') {
        "F:\ is accessible OK" | Out-File $log -Append -Encoding utf8
        $items = Get-ChildItem 'F:\' -ErrorAction SilentlyContinue | Select-Object -First 10 -ExpandProperty Name
        "Root items: $($items -join ', ')" | Out-File $log -Append -Encoding utf8
    } else {
        "F:\ still not accessible" | Out-File $log -Append -Encoding utf8
    }

    Set-Content -Path (Join-Path $logDir 'chkdsk-f.exit') -Value $code -Encoding utf8
}
catch {
    "ERROR: $($_.Exception.Message)" | Out-File $log -Append -Encoding utf8
    Set-Content -Path (Join-Path $logDir 'chkdsk-f.exit') -Value 99 -Encoding utf8
}
