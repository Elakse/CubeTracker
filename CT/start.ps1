$ErrorActionPreference = 'Stop'
$cubeRoot = $PSScriptRoot
$cubeUrl = 'http://127.0.0.1:4173'
# What the page needs from the server. A process that lacks one of these is an old version still in memory.
$cubeNeeds = @{ video = 1; environments = 14; surfaces = 2; environmentTuning = 2; patch = 1; database = 1; backup = 1 }
function Test-CubeServer {
    # /api/status is a few bytes; the library itself is many megabytes, too slow to parse here.
    try { $cubeStatus = Invoke-RestMethod -Uri "$cubeUrl/api/status" -TimeoutSec 2 } catch { return $false }
    foreach ($cubeName in $cubeNeeds.Keys) { if ($cubeStatus.capabilities.$cubeName -ne $cubeNeeds[$cubeName]) { return $false } }
    return $cubeStatus.version -eq 1
}
$cubeReady = Test-CubeServer
if (-not $cubeReady) {
    # The page can update while a previous Node process keeps the old server
    # code in memory. Replace only the local CubeTracker listener.
    $cubePage = $null
    # -UseBasicParsing, or Windows PowerShell 5.1 hands the response to the IE
    # engine, and on a machine where IE first-run was never completed that stops
    # the script on a "Script Execution Risk" prompt waiting for a keypress. The
    # window is hidden behind the browser it never opened, so the launcher looks
    # like it did nothing at all, and this is the one branch that retires a
    # stale server, so it is the branch nobody exercises until it matters.
    try { $cubePage = Invoke-WebRequest -Uri "$cubeUrl/" -TimeoutSec 2 -UseBasicParsing } catch {}
    if ($cubePage.Content -match '<title>(CubeTracker|QBo)</title>') {
        # Let it finish filing recent solves; an older version has nothing to file and answers 404.
        try { Invoke-RestMethod -Method Post -Uri "$cubeUrl/api/flush" -TimeoutSec 30 | Out-Null } catch {}
        $cubeListeners = Get-NetTCPConnection -LocalPort 4173 -State Listen -ErrorAction SilentlyContinue
        foreach ($cubeListener in $cubeListeners) {
            $cubeProcess = Get-CimInstance Win32_Process -Filter "ProcessId = $($cubeListener.OwningProcess)"
            if ($cubeProcess.Name -eq 'node.exe') { Stop-Process -Id $cubeProcess.ProcessId }
        }
        Start-Sleep -Milliseconds 300
    }
    # The solves are kept with the SQLite that comes with Node. The flag is for 22.5 to 22.12, where it is still optional.
    $cubeNode = try { [version]((& node --version) -replace '^v') } catch { $null }
    if ($null -eq $cubeNode -or $cubeNode -lt [version]'22.5.0') {
        Write-Host ''
        Write-Host 'QBo needs a newer Node.js to keep your solves. Install it from https://nodejs.org and open QBo again.'
        Write-Host 'Your solves have not been touched.'
        Read-Host 'Press Enter to close'
        exit 1
    }
    Start-Process -FilePath 'node' -ArgumentList ('--experimental-sqlite "' + (Join-Path $cubeRoot 'server.mjs') + '"') -WorkingDirectory $cubeRoot -WindowStyle Hidden
    for ($cubeAttempt = 0; $cubeAttempt -lt 60 -and -not $cubeReady; $cubeAttempt++) {
        Start-Sleep -Milliseconds 100
        $cubeReady = Test-CubeServer
    }
}
if ($cubeReady) { Start-Process $cubeUrl } else { Write-Error 'QBo could not start. Run node server.mjs in this folder to see details.' }
