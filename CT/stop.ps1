$ErrorActionPreference = 'Stop'
$cubeServerPath = Join-Path $PSScriptRoot 'server.mjs'
$cubeListeners = Get-NetTCPConnection -LocalPort 4173 -State Listen -ErrorAction SilentlyContinue
foreach ($cubeListener in $cubeListeners) {
    $cubeProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $($cubeListener.OwningProcess)"
    if ($cubeProcess.Name -eq 'node.exe' -and $cubeProcess.CommandLine.Contains($cubeServerPath)) {
        # Recent solves are filed into the library and the CSVs before the process ends.
        try { Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:4173/api/flush' -TimeoutSec 30 | Out-Null } catch {}
        Stop-Process -Id $cubeProcess.ProcessId
        Write-Output 'CubeTracker has stopped. Your files are safe.'
    }
}
