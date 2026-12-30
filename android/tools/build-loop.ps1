# Builds the Android app on this computer.
#
#   Compilar CubeTracker.cmd          waits for requests in .loop\steps.txt (one step per line)
#   Compilar CubeTracker.cmd -Once    builds dist\CubeTracker.apk and stops
#
# Only the steps listed in $Steps can run. Results go to .loop\build.log.
param([switch]$Once, [double]$Hours = 10, [string]$Do = '')

$ErrorActionPreference = 'Continue'
$root = Split-Path $PSScriptRoot -Parent
$loop = Join-Path $root '.loop'
$dist = Join-Path $root 'dist'
$log = Join-Path $loop 'build.log'
$request = Join-Path $loop 'steps.txt'
$work = Join-Path $env:LOCALAPPDATA 'CubeTracker'
$package = 'com.elakse.cube'
New-Item -ItemType Directory -Force $loop, $dist, $work | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding $false

function Say([string]$text) {
    Write-Host $text
    [IO.File]::AppendAllText($log, $text + "`n", $utf8)
}

# ---- Tools already on this computer ----
function Find-Java {
    $places = @($env:JAVA_HOME, "$env:ProgramFiles\Android\Android Studio\jbr", "$env:LOCALAPPDATA\Programs\Android Studio\jbr", "$work\jdk")
    foreach ($folder in @("$env:USERPROFILE\.jdks", "$env:USERPROFILE\.gradle\jdks", "$env:ProgramFiles\Java", "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Microsoft", "$work\jdk")) {
        if (Test-Path $folder) { $places += Get-ChildItem $folder -Directory | ForEach-Object { $_.FullName } }
    }
    foreach ($place in $places) {
        if (-not $place -or -not (Test-Path "$place\bin\javac.exe") -or -not (Test-Path "$place\release")) { continue }
        $version = (Select-String -Path "$place\release" -Pattern 'JAVA_VERSION="(\d+)').Matches[0].Groups[1].Value
        if ([int]$version -ge 17 -and [int]$version -le 24) { return $place }
    }
    Say 'No Java 17+ found: downloading Temurin 17 (about 190 MB)'
    $zip = "$work\jdk.zip"
    Invoke-WebRequest -UseBasicParsing 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile $zip
    Expand-Archive $zip "$work\jdk" -Force
    Remove-Item $zip
    return (Get-ChildItem "$work\jdk" -Directory | Select-Object -First 1).FullName
}
function Find-Sdk {
    foreach ($place in @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk")) {
        if ($place -and (Test-Path "$place\platform-tools\adb.exe")) { return $place }
    }
    return $null
}

# Runs a program with a time limit, so a stuck emulator never hangs the loop.
function Run([string]$exe, [string]$arguments, [int]$seconds, [switch]$Quiet) {
    $info = New-Object Diagnostics.ProcessStartInfo $exe, $arguments
    $info.WorkingDirectory = $root
    $info.UseShellExecute = $false
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $process = [Diagnostics.Process]::Start($info)
    $out = $process.StandardOutput.ReadToEndAsync()
    $err = $process.StandardError.ReadToEndAsync()
    if (-not $process.WaitForExit($seconds * 1000)) {
        & taskkill /PID $process.Id /T /F 2>$null | Out-Null
        Say "TIMEOUT after $seconds s: $arguments"
        $script:lastExit = 124
        return ''
    }
    $script:lastExit = $process.ExitCode
    # adb can leave its server behind holding the output open: do not wait for it for ever.
    [Threading.Tasks.Task]::WaitAll([Threading.Tasks.Task[]]@($out, $err), 5000) | Out-Null
    $text = (@($out, $err) | Where-Object { $_.IsCompleted } | ForEach-Object { $_.Result }) -join ''
    $text = $text.Trim()
    if (-not $Quiet -and $text) { Say $text }
    return $text
}
function Gradle([string]$tasks) {
    Run "$env:ComSpec" "/c gradlew.bat --console=plain --project-cache-dir `"$work\gradle-cache`" $tasks" 2400 | Out-Null
    if ($script:lastExit -ne 0) { throw "Gradle failed: $tasks" }
}

# ---- Emulator (never a connected phone) ----
function Adb([string]$arguments, [int]$seconds = 60, [switch]$Quiet) { Run "$sdk\platform-tools\adb.exe" $arguments $seconds -Quiet:$Quiet }
function Emulator-Serial {
    # Only this app's own one: another project may have its virtual phone open.
    foreach ($match in [regex]::Matches((Adb 'devices' 30 -Quiet), '(emulator-\d+)\s+device')) {
        $serial = $match.Groups[1].Value
        if ((Adb "-s $serial emu avd name" 20 -Quiet) -match "^$avd\b") { return $serial }
    }
    return $null
}
# A virtual phone for this app alone, kept with its other work files and set up like the first one on this computer.
$avd = 'QBo_Phone'
$env:ANDROID_AVD_HOME = "$work\avd"
function Need-Avd {
    $folder = "$env:ANDROID_AVD_HOME\$avd.avd"
    if (Test-Path "$folder\config.ini") { return }
    $like = Get-ChildItem "$env:USERPROFILE\.android\avd\*.avd\config.ini" -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $like) { throw 'There is no virtual phone (AVD) on this computer to copy the settings of.' }
    New-Item -ItemType Directory -Force $folder | Out-Null
    $settings = Get-Content $like.FullName | Where-Object { $_ -notmatch '^(AvdId|avd\.ini\.displayname|avd\.id|avd\.name|hw\.sdCard|sdcard\.|snapshot|firstboot)' }
    [IO.File]::WriteAllLines("$folder\config.ini", [string[]](@("AvdId=$avd", "avd.ini.displayname=$avd", 'hw.sdCard=no') + $settings))
    [IO.File]::WriteAllLines("$env:ANDROID_AVD_HOME\$avd.ini", [string[]]@('avd.ini.encoding=UTF-8', "path=$folder"))
}
function Need-Emulator {
    $serial = Emulator-Serial
    if ($serial) { return $serial }
    $emulator = "$sdk\emulator\emulator.exe"
    if (-not (Test-Path $emulator)) { throw 'The Android emulator is not installed.' }
    Need-Avd
    Say "Starting emulator $avd"
    $running = Start-Process $emulator -PassThru -ArgumentList "-avd $avd -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect" -WindowStyle Hidden -RedirectStandardOutput "$loop\emulator.log" -RedirectStandardError "$loop\emulator.err"
    for ($i = 0; $i -lt 200; $i++) {
        Start-Sleep 3
        # Another one, often hung and unseen by adb, keeps the virtual phone to itself: say so instead of waiting ten minutes.
        if ($running.HasExited) { throw "The emulator closed at once. $((Get-Content "$loop\emulator.log" -Tail 1)) Close the one that is open (Task Manager: qemu-system) and try again." }
        if ($i % 10 -eq 9) { Adb 'reconnect offline' 20 -Quiet | Out-Null }
        $serial = Emulator-Serial
        if ($serial -and (Adb "-s $serial shell getprop sys.boot_completed" 20 -Quiet) -eq '1') { Start-Sleep 5; return $serial }
    }
    throw 'The emulator did not finish starting.'
}

# ---- The real phone, over wireless debugging. Only with its owner's permission for each session of work: `phoneui` opens, taps and photographs this app and nothing else. ----
function Need-Phone {
    # Already connected: the network may have stopped announcing it.
    foreach ($match in [regex]::Matches((Adb 'devices' 30 -Quiet), '(?m)^(\d+\.\d+\.\d+\.\d+:\d+|adb-\S+_adb-tls-connect\._tcp)\s+device\b')) {
        $serial = $match.Groups[1].Value
        if ((Adb "-s $serial get-state" 20 -Quiet) -eq 'device') { Say "Phone: $(Adb "-s $serial shell getprop ro.product.model" 20 -Quiet)"; return $serial }
    }
    $services = ''
    for ($i = 0; $i -lt 8; $i++) {
        $services = Adb 'mdns services' 30 -Quiet
        foreach ($match in [regex]::Matches($services, '_adb-tls-connect\._tcp\.?\s+(\d+\.\d+\.\d+\.\d+:\d+)')) {
            $serial = $match.Groups[1].Value
            Adb "connect $serial" 30 | Out-Null
            if ((Adb "-s $serial get-state" 20 -Quiet) -eq 'device') { Say "Phone: $(Adb "-s $serial shell getprop ro.product.model" 20 -Quiet)"; return $serial }
        }
        Start-Sleep 3
    }
    Say $services
    throw 'Phone not found. Wireless debugging has to be on, on the same WiFi.'
}

# Drives the emulator from .loop\ui.txt, one action per line:
#   open <route> [dark|light [tilt -1…1]] · launch (as from the home screen) · gravity x:y:z (0:0:9.8 is lying flat)
#    tap x y · hold x y ms · swipe x1 y1 x2 y2 ms · drag, the same after holding · key <name> · text <abc> · screen <WxH dpi | reset> · wait ms · shot <name>
#    film <name> <seconds>, then what is to be seen, and develop once it is over
function Drive-Ui([string]$serial, [switch]$Real) {
    # On the real phone nothing is touched or photographed unless this app is the one in front.
    function Ours { -not $Real -or (Adb "-s $serial shell dumpsys activity activities" 30 -Quiet) -match "topResumedActivity=.*$([regex]::Escape($package))/" }
    $shots = Join-Path $loop 'shots'
    New-Item -ItemType Directory -Force $shots | Out-Null
    Adb "-s $serial logcat -c" 20 -Quiet | Out-Null
    foreach ($line in Get-Content (Join-Path $loop 'ui.txt')) {
        $p = $line.Trim() -split '\s+'
        if ($Real -and $p[0] -in 'gravity', 'screen') { continue }
        if ($p[0] -in 'tap', 'hold', 'swipe', 'drag', 'key', 'text', 'shot', 'film' -and -not (Ours)) { Say "Stopped at '$line': the app is not in front."; break }
        switch -regex ($p[0]) {
            '^open$' { if ($p[1] -match '^[\w-]+$') { $theme = if ($p[2] -match '^\w+$') { "--es theme $($p[2])" } else { '' }; $tilt = if ($p[3] -match '^-?[\d.]+$') { "--es tilt $($p[3])" } else { '' }; Adb "-s $serial shell am start -W -S -n $package/.MainActivity --es route $($p[1]) $theme $tilt" 60 -Quiet | Out-Null } }
            '^launch$' { Adb "-s $serial shell am force-stop $package" 20 -Quiet | Out-Null; Adb "-s $serial shell monkey -p $package -c android.intent.category.LAUNCHER 1" 30 -Quiet | Out-Null }
            '^gravity$' { if ($p[1] -match '^-?[\d.]+:-?[\d.]+:-?[\d.]+$') { Adb "-s $serial emu sensor set acceleration $($p[1])" 20 -Quiet | Out-Null } }
            '^screen$' { if ($p[1] -match '^(\d+x\d+|reset)$') { Adb "-s $serial shell wm size $($p[1])" 20 -Quiet | Out-Null; Adb "-s $serial shell wm density $(if ($p[1] -eq 'reset') { 'reset' } else { [int]$p[2] })" 20 -Quiet | Out-Null } }
            '^tap$' { Adb "-s $serial shell input tap $([int]$p[1]) $([int]$p[2])" 30 -Quiet | Out-Null }
            '^hold$' { Adb "-s $serial shell input swipe $([int]$p[1]) $([int]$p[2]) $([int]$p[1]) $([int]$p[2]) $([int]$p[3])" 30 -Quiet | Out-Null }
            '^swipe$' { Adb "-s $serial shell input swipe $([int]$p[1]) $([int]$p[2]) $([int]$p[3]) $([int]$p[4]) $([int]$p[5])" 30 -Quiet | Out-Null }
            '^drag$' { Adb "-s $serial shell input draganddrop $([int]$p[1]) $([int]$p[2]) $([int]$p[3]) $([int]$p[4]) $([int]$p[5])" 30 -Quiet | Out-Null }
            '^key$' { if ($p[1] -match '^\w+$') { Adb "-s $serial shell input keyevent $($p[1])" 30 -Quiet | Out-Null } }
            '^text$' { if ($p[1] -match '^[\w.:-]+$') { Adb "-s $serial shell input text $($p[1])" 30 -Quiet | Out-Null } }
            '^film$' { if ($p[1] -match '^[\w-]+$') { Start-Process "$sdk\platform-tools\adb.exe" "-s $serial shell screenrecord --time-limit $([int]$p[2]) /data/local/tmp/film.mp4" -WindowStyle Hidden; Start-Sleep -Milliseconds 1200; $film = $p[1] } }
            '^develop$' { Adb "-s $serial pull /data/local/tmp/film.mp4 `"$shots\$film.mp4`"" 60 -Quiet | Out-Null; Adb "-s $serial shell rm /data/local/tmp/film.mp4" 20 -Quiet | Out-Null }
            '^wait$' { Start-Sleep -Milliseconds ([int]$p[1]) }
            '^shot$' { if ($p[1] -match '^[\w-]+$') { Adb "-s $serial shell screencap -p /data/local/tmp/shot.png" 40 -Quiet | Out-Null; Adb "-s $serial pull /data/local/tmp/shot.png `"$shots\$($p[1]).png`"" 40 -Quiet | Out-Null } }
        }
    }
    Say '--- app log ---'
    Say ((Adb "-s $serial logcat -d -v brief CubeTracker:V AndroidRuntime:E libc:F DEBUG:F *:S" 40 -Quiet) -replace '(?s)^(.{12000}).*$', '$1')
}

$Steps = [ordered]@{
    doctor  = { Say "Java: $env:JAVA_HOME"; Say "SDK: $sdk"; Get-ChildItem "$sdk\platforms", "$sdk\build-tools" -ErrorAction SilentlyContinue | ForEach-Object { Say $_.FullName }; Run "$sdk\emulator\emulator.exe" '-list-avds' 60 | Out-Null; Adb 'devices -l' | Out-Null }
    test    = { Gradle ':core:test' }
    build   = { Gradle ':app:assembleDebug'; Copy-Item "$env:CUBE_BUILD_DIR\app\outputs\apk\debug\app-debug.apk" "$dist\CubeTracker-debug.apk" -Force }
    release = { Gradle ':app:assembleRelease'; Copy-Item "$env:CUBE_BUILD_DIR\app\outputs\apk\release\app-release.apk" "$dist\CubeTracker.apk" -Force }
    install = { $serial = Need-Emulator; Adb "-s $serial install -r -g `"$dist\CubeTracker-debug.apk`"" 240 | Out-Null }
    installrelease = { $serial = Need-Emulator; Adb "-s $serial install -r -g `"$dist\CubeTracker.apk`"" 240 | Out-Null }
    phonepair = {   # pairs by QR: .loop/pair.txt has the name and the password that the QR carries (WIFI:T:ADB;S:<name>;P:<password>;;)
        $name, $password = @(Get-Content (Join-Path $loop 'pair.txt') | ForEach-Object { $_.Trim() } | Where-Object { $_ })
        if ($name -notmatch '^[\w-]+$' -or $password -notmatch '^\w+$') { throw 'pair.txt is not valid.' }
        $until = (Get-Date).AddMinutes(8)
        while ((Get-Date) -lt $until) {
            $found = [regex]::Match((Adb 'mdns services' 30 -Quiet), [regex]::Escape($name) + '\S*\s+_adb-tls-pairing\._tcp\.?\s+(\d+\.\d+\.\d+\.\d+:\d+)')
            if ($found.Success -and (Adb "pair $($found.Groups[1].Value) $password" 40 -Quiet) -match 'Successfully paired') { Say 'Paired.'; Start-Sleep 3; return }
            Start-Sleep 1
        }
        throw 'Nobody scanned the QR in time.'
    }
    phone   = { Need-Phone | Out-Null }
    phonedebug = {   # the debug app over the installed one, keeping its data, and a copy of its library from before it is first opened
        $serial = Need-Phone
        if ((Adb "-s $serial install -r `"$dist\CubeTracker-debug.apk`"" 300) -notmatch 'Success') { throw 'The phone did not accept the app.' }
        $copy = "databases-$(Get-Date -Format 'yyyyMMdd-HHmm')"
        Adb "-s $serial shell am force-stop $package" 20 -Quiet | Out-Null
        # One copy for each day of work is enough.
        if ((Adb "-s $serial shell run-as $package ls" 30 -Quiet) -match "databases-$(Get-Date -Format 'yyyyMMdd')") { return }
        Adb "-s $serial shell run-as $package cp -r databases $copy" 120 | Out-Null
        Say (Adb "-s $serial shell run-as $package ls -la $copy" 30 -Quiet)
    }
    phoneinstall = {   # the release app; the phone asks for the camera itself
        $serial = Need-Phone
        $said = Adb "-s $serial install -r `"$dist\CubeTracker.apk`"" 300
        if ($said -notmatch 'Success') { throw 'The phone did not accept the app.' }
        Say ((Adb "-s $serial shell dumpsys package $package" 30 -Quiet) -split "`n" | Where-Object { $_ -match 'versionName|lastUpdateTime' } | Out-String)
    }
    seed    = {   # the web app's library, copied into the emulator to test with real data
        $serial = Need-Emulator
        Adb "-s $serial push `"$(Join-Path (Split-Path $root -Parent) 'CT\.cubetracker.json')`" /data/local/tmp/seed.json" 120 | Out-Null
        Adb "-s $serial shell chmod 644 /data/local/tmp/seed.json" 20 | Out-Null
        Adb "-s $serial shell run-as $package mkdir -p files" 20 | Out-Null
        Adb "-s $serial shell run-as $package cp /data/local/tmp/seed.json files/seed.json" 60 | Out-Null
        Adb "-s $serial shell rm /data/local/tmp/seed.json" 20 | Out-Null
    }
    ui      = { Drive-Ui (Need-Emulator) }
    phoneui = { Drive-Ui (Need-Phone) -Real }
    bridge  = {   # the phone link on a copy of the library, to test syncing without touching the real one
        $test = "$work\sync-test"
        New-Item -ItemType Directory -Force $test | Out-Null
        Copy-Item (Join-Path (Split-Path $root -Parent) 'CT\.cubetracker.json') $test -Force
        Set-Content "$test\.cubetracker.journal" '' -NoNewline
        $env:CT_PORT = '4193'; $env:CT_DATA = $test; $env:CUBE_BRIDGE_PORT = '4194'; $env:CUBE_KEYS = "$test\phones.json"
        Start-Process node "`"$PSScriptRoot\bridge.mjs`"" -WindowStyle Hidden -RedirectStandardOutput "$loop\bridge.log" -RedirectStandardError "$loop\bridge.err"
        Start-Sleep 5
        Say (Get-Content "$loop\bridge.log" -Raw)
    }
    stopbridge = { foreach ($p in 4193, 4194) { Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue | ForEach-Object { if ((Get-Process -Id $_.OwningProcess).ProcessName -eq 'node') { Stop-Process -Id $_.OwningProcess } } } }
    stopemu = { $serial = Emulator-Serial; if ($serial) { Adb "-s $serial emu kill" 30 | Out-Null; Start-Sleep 5 } }
}
function Do-Steps([string[]]$names) {
    [IO.File]::WriteAllText($log, "START $(Get-Date -Format s) $($names -join ' ')`n", $utf8)
    foreach ($name in $names) {
        if (-not $Steps.Contains($name)) { Say "UNKNOWN STEP $name"; continue }
        Say "STEP $name"
        $clock = [Diagnostics.Stopwatch]::StartNew()
        try { & $Steps[$name]; Say "OK $name ($([int]$clock.Elapsed.TotalSeconds) s)" }
        catch { Say "FAILED $name : $($_.Exception.Message)"; break }
    }
    Say 'FINISHED'
}

$env:JAVA_HOME = Find-Java
$sdk = Find-Sdk
if (-not $sdk) { Write-Host 'Android SDK not found in %LOCALAPPDATA%\Android\Sdk. Install Android Studio first.' -ForegroundColor Red; exit 1 }
$env:ANDROID_HOME = $sdk
$env:CUBE_BUILD_DIR = "$work\build"

if ($Once) { Do-Steps @('release'); exit }
if ($Do) { Do-Steps ($Do -split ','); exit }
Write-Host "CubeTracker: listo para compilar. Deja esta ventana abierta (se cierra sola en $Hours h)." -ForegroundColor Green
[IO.File]::WriteAllText((Join-Path $loop 'ready.txt'), (Get-Date -Format s), $utf8)
$until = (Get-Date).AddHours($Hours)
while ((Get-Date) -lt $until) {
    if (Test-Path $request) {
        $names = @(Get-Content $request | ForEach-Object { $_.Trim() } | Where-Object { $_ })
        Remove-Item $request
        # A fresh process each time, so changes to this file count at once.
        $names = @($names | Where-Object { $_ -match '^\w+$' })
        if ($names.Count) { powershell -NoProfile -ExecutionPolicy Bypass -File $PSCommandPath -Do ($names -join ',') }
    }
    Start-Sleep -Milliseconds 800
}
