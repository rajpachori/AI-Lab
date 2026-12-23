<#
.SYNOPSIS
    Runs the Maestro UI suite on a local Android emulator and writes a combined JUnit report.

.DESCRIPTION
    For each maestro/*.yaml flow:
      - reads an optional header comment "# Requires fixture scenario: <name>"
      - seeds that scenario through the debug-only FixtureActivity before running
        (flows without the comment, such as smoke.yaml, run against a cleared install)
      - reads optional "# Requires device fixture: <name>" header comments and pushes the
        matching fixture under maestro/fixtures/ to the emulator Downloads folder before
        running (backup-xlsx puts Existing-Backup.xlsx in /sdcard/Download and clears a
        previous Expense-Manager-Backup.xlsx so new-file flows start clean)
      - runs "maestro test --format junit" and writes build-artifacts/maestro/<flow>.xml
      - merges every flow report into build-artifacts/maestro-report.xml

    The script reuses an online emulator when one is attached; otherwise it starts the
    AVD named by -Avd. Pass -Headless for a windowless emulator (CI).

    This file is deliberately ASCII-only: Windows PowerShell 5.1 reads a script as ANSI
    unless it carries a BOM. Repo files are read as UTF-8 explicitly for the same reason.

.EXAMPLE
    .\tools\run-maestro.ps1

.EXAMPLE
    .\tools\run-maestro.ps1 -SkipBuild -SkipInstall

.EXAMPLE
    .\tools\run-maestro.ps1 -Headless -Avd Medium_Phone_API_37.0
#>
param(
    [string]$Avd = 'Medium_Phone_API_37.0',
    [string]$Serial,
    [string]$ApkPath,
    [string]$OutputDir,
    [string]$FlowDir,
    [string[]]$Flows,
    [switch]$SkipBuild,
    [switch]$SkipInstall,
    [switch]$Headless,
    [int]$BootTimeoutSeconds = 900
)

$ErrorActionPreference = 'Stop'
$requestedFlows = @()
if ($Flows) { $requestedFlows = @($Flows) }

$appId = 'com.rajpachori.expensemanager'
$root = Split-Path -Parent $PSScriptRoot
if (-not $FlowDir) { $FlowDir = Join-Path $root 'maestro' }
if (-not $OutputDir) { $OutputDir = Join-Path $root 'build-artifacts' }

function Find-Tool {
    param([string]$Name, [string[]]$Candidates)
    foreach ($candidate in $Candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

$sdkRoots = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)
if ($env:LOCALAPPDATA) { $sdkRoots += (Join-Path $env:LOCALAPPDATA 'Android\Sdk') }
$sdkRoots = @($sdkRoots | Where-Object { $_ })

$adbCandidates = @()
$emulatorCandidates = @()
foreach ($sdk in $sdkRoots) {
    $adbCandidates += (Join-Path $sdk 'platform-tools\adb.exe')
    $emulatorCandidates += (Join-Path $sdk 'emulator\emulator.exe')
}
$adb = Find-Tool -Name 'adb' -Candidates $adbCandidates
$emulator = Find-Tool -Name 'emulator' -Candidates $emulatorCandidates
$maestroCandidates = @()
if ($env:USERPROFILE) { $maestroCandidates += (Join-Path $env:USERPROFILE 'maestro\bin\maestro.bat') }
$maestroCandidates += 'C:\maestro\bin\maestro.bat'
$maestro = Find-Tool -Name 'maestro' -Candidates $maestroCandidates

if (-not $adb) { throw 'adb not found. Set ANDROID_HOME or add platform-tools to PATH.' }
if (-not $maestro) { throw 'Maestro CLI not found on PATH or at C:\maestro\bin.' }

if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    # Keep the caller's JDK.
} else {
    $jbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path -LiteralPath (Join-Path $jbr 'bin\java.exe')) { $env:JAVA_HOME = $jbr }
}

$env:MAESTRO_CLI_NO_ANALYTICS = '1'
$env:MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED = 'true'

function Get-OnlineDevices {
    # adb writes the daemon-start notice to stderr; Windows PowerShell 5.1 turns
    # native stderr into a terminating NativeCommandError under 'Stop', so relax
    # the preference locally for these calls (same pattern as the install block).
    $previousEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $lines = & $adb devices 2>$null
    } finally {
        $ErrorActionPreference = $previousEap
    }
    return @($lines | Where-Object { $_ -match '^\S+\s+device$' } | ForEach-Object { ($_ -split '\s+')[0] })
}

function Wait-ForBoot {
    param([string]$Target)
    $deadline = (Get-Date).AddSeconds($BootTimeoutSeconds)
    do {
        $previousEap = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            $boot = (& $adb -s $Target shell getprop sys.boot_completed 2>$null) -join ''
        } finally {
            $ErrorActionPreference = $previousEap
        }
        if ($boot.Trim() -eq '1') { return }
        Start-Sleep -Seconds 3
    } while ((Get-Date) -lt $deadline)
    throw "Emulator $Target did not finish booting within $BootTimeoutSeconds seconds."
}

function Get-AvdDirectory {
    param([string]$AvdName)
    $avdRoots = @()
    if ($env:ANDROID_AVD_HOME) { $avdRoots += $env:ANDROID_AVD_HOME }
    if ($env:ANDROID_USER_HOME) { $avdRoots += (Join-Path $env:ANDROID_USER_HOME 'avd') }
    if ($env:USERPROFILE) { $avdRoots += (Join-Path $env:USERPROFILE '.android\avd') }
    foreach ($avdRoot in $avdRoots) {
        $ini = Join-Path $avdRoot ($AvdName + '.ini')
        if (-not (Test-Path -LiteralPath $ini)) { continue }
        $pathLine = Get-Content -LiteralPath $ini -ErrorAction SilentlyContinue |
            Where-Object { $_ -match '^path\s*=' } | Select-Object -First 1
        if ($pathLine) {
            $avdPath = ($pathLine -replace '^path\s*=\s*', '').Trim()
            if ($avdPath -and (Test-Path -LiteralPath $avdPath)) { return $avdPath }
        }
    }
    return $null
}

function Get-AvdEmulatorProcesses {
    param([string]$AvdName)
    return @(Get-CimInstance Win32_Process -ErrorAction SilentlyContinue | Where-Object {
        $_.Name -match '^(emulator|qemu-system-x86_64)' -and $_.CommandLine -and
        ($_.CommandLine -match [regex]::Escape($AvdName))
    })
}

function Stop-SpawnedEmulator {
    param([System.Diagnostics.Process]$Process, [string]$AvdName)
    if (-not $Process) { return }
    $avdDir = $null
    $staleLocks = @()
    $previousEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & taskkill.exe /PID $Process.Id /T /F 2>&1 | Out-Null
        if (-not $Process.HasExited) {
            Stop-Process -Id $Process.Id -Force -ErrorAction SilentlyContinue
        }
        $alive = @(Get-AvdEmulatorProcesses -AvdName $AvdName)
        $stopDeadline = (Get-Date).AddSeconds(20)
        while (($alive.Count -gt 0 -or -not $Process.HasExited) -and (Get-Date) -lt $stopDeadline) {
            Start-Sleep -Milliseconds 500
            $alive = @(Get-AvdEmulatorProcesses -AvdName $AvdName)
        }
        if ($alive.Count -gt 0) {
            $alive | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
            Start-Sleep -Seconds 2
            $alive = @(Get-AvdEmulatorProcesses -AvdName $AvdName)
        }
        $avdDir = Get-AvdDirectory -AvdName $AvdName
        if ($alive.Count -eq 0 -and $avdDir) {
            # Locks can be a file (multiinstance.lock) or a directory (hardware-qemu.ini.lock),
            # and the emulator's child processes may still be releasing them just after exit.
            $staleLocks = @(Get-ChildItem -LiteralPath $avdDir -Filter '*.lock' -Force -ErrorAction SilentlyContinue)
            $lockDeadline = (Get-Date).AddSeconds(10)
            while ($staleLocks.Count -gt 0 -and (Get-Date) -lt $lockDeadline) {
                foreach ($lock in $staleLocks) {
                    Write-Host "Removing stale AVD lock: $($lock.FullName)"
                    Remove-Item -LiteralPath $lock.FullName -Recurse -Force -ErrorAction SilentlyContinue
                }
                $staleLocks = @($staleLocks | Where-Object { Test-Path -LiteralPath $_.FullName })
                if ($staleLocks.Count -gt 0) { Start-Sleep -Milliseconds 500 }
            }
        }
    } finally {
        $ErrorActionPreference = $previousEap
    }
    Write-Host "Emulator $AvdName stopped; remaining matching emulator/qemu processes: $($alive.Count)"
    if ($alive.Count -eq 0) {
        if (-not $avdDir) { Write-Host "AVD directory for $AvdName not found; leaving AVD locks untouched." }
        elseif ($staleLocks.Count -gt 0) { Write-Host "Stale AVD locks still present in $avdDir; remove them manually before the next run." }
        else { Write-Host "No stale AVD lock remains in $avdDir." }
    } else {
        Write-Host "Emulator processes still alive for $AvdName; leaving AVD locks untouched."
    }
}

$online = @(Get-OnlineDevices)
if ($Serial) {
    if ($online -notcontains $Serial) {
        throw "Device '$Serial' is not online. Online devices: $($online -join ', ')"
    }
    $target = $Serial
} elseif ($online.Count -gt 0) {
    $target = $online[0]
} else {
    if (-not $emulator) { throw 'No online device and no emulator executable found.' }
    New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
    $emulatorOutLog = Join-Path $OutputDir 'emulator-boot.out.log'
    $emulatorErrLog = Join-Path $OutputDir 'emulator-boot.err.log'
    $args = @('-avd', $Avd, '-no-boot-anim', '-no-snapshot-load')
    if ($Headless) { $args += @('-no-window', '-no-audio', '-gpu', 'swiftshader_indirect') }
    Write-Host "Starting emulator $Avd..."
    Write-Host "Emulator output: $emulatorOutLog (stdout), $emulatorErrLog (stderr)"
    $proc = Start-Process -FilePath $emulator -ArgumentList $args -PassThru `
        -RedirectStandardOutput $emulatorOutLog -RedirectStandardError $emulatorErrLog
    $deadline = (Get-Date).AddSeconds($BootTimeoutSeconds)
    do {
        Start-Sleep -Seconds 3
        if ($proc.HasExited) { throw "Emulator process exited before a device came online." }
        $online = @(Get-OnlineDevices)
    } while ($online.Count -eq 0 -and (Get-Date) -lt $deadline)
    if ($online.Count -eq 0) {
        Write-Host "Emulator $Avd did not come online within $BootTimeoutSeconds seconds."
        $previousEap = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            $deviceList = (& $adb devices -l 2>&1 | Out-String).Trim()
        } finally {
            $ErrorActionPreference = $previousEap
        }
        Write-Host 'adb devices -l:'
        if ($deviceList) { Write-Host $deviceList } else { Write-Host '(no output)' }
        Write-Host "Emulator process $($proc.Id) exited: $($proc.HasExited)"
        Write-Host "Emulator boot logs: $emulatorOutLog (stdout), $emulatorErrLog (stderr)"
        Stop-SpawnedEmulator -Process $proc -AvdName $Avd
        throw "Emulator $Avd did not come online within $BootTimeoutSeconds seconds."
    }
    $target = $online[0]
}

Wait-ForBoot -Target $target
$previousEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
try {
    & $adb -s $target shell input keyevent KEYCODE_WAKEUP 2>$null | Out-Null
    & $adb -s $target shell wm dismiss-keyguard 2>$null | Out-Null
    # Cold boot on a software-rendered emulator can raise a launcher ANR dialog over the
    # app; suppress error dialogs and return Home before the flows launch the app.
    & $adb -s $target shell settings put global hide_error_dialogs 1 2>$null | Out-Null
    & $adb -s $target shell input keyevent KEYCODE_HOME 2>$null | Out-Null
    # Give a boot-time ANR dialog that raced the setting a moment to appear, then dismiss it.
    Start-Sleep -Seconds 3
    & $adb -s $target shell input keyevent KEYCODE_HOME 2>$null | Out-Null
} finally {
    $ErrorActionPreference = $previousEap
}
Write-Host "Device: $target"

if (-not $SkipBuild) {
    Write-Host 'Building debug APK...'
    Push-Location (Join-Path $root 'app')
    try {
        & .\gradlew.bat :app:assembleDebug --console=plain
        if ($LASTEXITCODE -ne 0) { throw "Gradle assembleDebug failed with exit code $LASTEXITCODE." }
    } finally {
        Pop-Location
    }
}

if (-not $ApkPath) {
    $apkCandidates = @()
    if ($env:LOCALAPPDATA) {
        $apkCandidates += (Join-Path $env:LOCALAPPDATA 'Temp\opencode\em-build\app\outputs\apk\debug\app-debug.apk')
    }
    $apkCandidates += (Join-Path $root 'app\app\build\outputs\apk\debug\app-debug.apk')
    $apkFound = $apkCandidates |
        Where-Object { Test-Path -LiteralPath $_ } |
        ForEach-Object { Get-Item -LiteralPath $_ } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if (-not $apkFound) { throw 'No debug APK found. Run a build or pass -ApkPath.' }
    $ApkPath = $apkFound.FullName
}
if (-not (Test-Path -LiteralPath $ApkPath)) { throw "APK not found: $ApkPath" }

if (-not $SkipInstall) {
    Write-Host "Installing $ApkPath..."
    $previousEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $installOut = & $adb -s $target install -r $ApkPath 2>&1
        $installCode = $LASTEXITCODE
        $installText = ($installOut | Out-String)
        if ($installCode -ne 0 -or $installText -notmatch 'Success') {
            # A Jenkins build signs with the service account's debug keystore, which
            # differs from a locally installed app's signature. Reinstall cleanly.
            Write-Host 'In-place install failed; uninstalling and installing fresh...'
            & $adb -s $target uninstall $appId 2>&1 | Out-Null
            $installOut = & $adb -s $target install $ApkPath 2>&1
            $installCode = $LASTEXITCODE
            $installText = ($installOut | Out-String)
        }
    } finally {
        $ErrorActionPreference = $previousEap
    }
    if ($installCode -ne 0 -or $installText -notmatch 'Success') {
        throw "APK install failed: $($installText.Trim())"
    }
    Start-Sleep -Seconds 2
}

# Grant SMS access so the Tree banner state does not depend on the emulator's history.
# Fixture scenarios set the SMS cutoff to today, so old inbox rows still cannot import.
$previousEap = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
try {
    & $adb -s $target shell pm grant $appId android.permission.READ_SMS 2>$null | Out-Null
} finally {
    $ErrorActionPreference = $previousEap
}

function Get-FlowScenario {
    param([string]$Path)
    $lines = Get-Content -LiteralPath $Path -Encoding UTF8
    foreach ($line in $lines) {
        if ($line -match '^#\s*Requires fixture scenario:\s*([A-Za-z0-9_-]+)\s*$') { return $Matches[1] }
        if ($line -match '^---\s*$') { break }
    }
    return $null
}

function Get-FlowDeviceFixtures {
    param([string]$Path)
    $names = @()
    $lines = Get-Content -LiteralPath $Path -Encoding UTF8
    foreach ($line in $lines) {
        if ($line -match '^#\s*Requires device fixture:\s*([A-Za-z0-9_,-]+)\s*$') {
            $names += @($Matches[1] -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ })
        }
        if ($line -match '^---\s*$') { break }
    }
    return $names
}

function Install-DeviceFixtures {
    param([string[]]$Names, [string]$Target)
    if (-not $Names -or $Names.Count -eq 0) { return }
    foreach ($name in $Names) {
        if ($name -ne 'backup-xlsx') { throw "Unknown device fixture: $name" }
        $source = Join-Path $root 'maestro\fixtures\existing-backup.xlsx'
        if (-not (Test-Path -LiteralPath $source)) {
            throw "Device fixture file not found: $source"
        }
        $previousEap = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            & $adb -s $Target shell rm -f /sdcard/Download/Expense-Manager-Backup.xlsx 2>$null | Out-Null
            $pushOut = & $adb -s $Target push $source /sdcard/Download/Existing-Backup.xlsx 2>&1
            $pushCode = $LASTEXITCODE
        } finally {
            $ErrorActionPreference = $previousEap
        }
        if ($pushCode -ne 0) {
            $pushText = ($pushOut | Out-String).Trim()
            throw "Device fixture '$name' push failed: $pushText"
        }
    }
}

$flowList = @(Get-ChildItem -LiteralPath $FlowDir -Filter '*.yaml' -File | Sort-Object Name)
if ($requestedFlows.Count -gt 0) {
    $wanted = @($requestedFlows | ForEach-Object { $_ -replace '\.ya?ml$', '' })
    $flowList = @($flowList | Where-Object { $wanted -contains $_.BaseName })
    if ($flowList.Count -eq 0) { throw "No Maestro flows matched -Flows $($requestedFlows -join ', ') in $FlowDir" }
}
if ($flowList.Count -eq 0) { throw "No Maestro flows found in $FlowDir" }

$maestroOut = Join-Path $OutputDir 'maestro'
if (Test-Path -LiteralPath $maestroOut) { Remove-Item -LiteralPath $maestroOut -Recurse -Force }
New-Item -ItemType Directory -Force -Path $maestroOut | Out-Null
$combinedPath = Join-Path $OutputDir 'maestro-report.xml'

$results = @()
$anyFailure = $false
foreach ($flow in $flowList) {
    $scenario = Get-FlowScenario -Path $flow.FullName
    $deviceFixtures = @(Get-FlowDeviceFixtures -Path $flow.FullName)
    $base = [System.IO.Path]::GetFileNameWithoutExtension($flow.Name)
    $flowXml = Join-Path $maestroOut ($base + '.xml')
    $debugDir = Join-Path $maestroOut ($base + '-debug')
    $scenarioLabel = if ($scenario) { $scenario } else { 'none' }

    Write-Host ''
    Write-Host "=== $($flow.Name) (scenario: $scenarioLabel) ==="
    if ($scenario) {
        $previousEap = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            & $adb -s $target shell am force-stop $appId 2>$null | Out-Null
            $stopDeadline = (Get-Date).AddSeconds(10)
            do {
                $pidText = ((& $adb -s $target shell pidof $appId 2>$null) -join '').Trim()
                if (-not $pidText) { break }
                Start-Sleep -Milliseconds 250
            } while ((Get-Date) -lt $stopDeadline)
        } finally {
            $ErrorActionPreference = $previousEap
        }
        if ($pidText) { throw "Could not stop $appId before seeding $($flow.Name)." }

        $previousEap = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        try {
            $seedOut = & $adb -s $target shell am start -W -n "$appId/.debug.FixtureActivity" --es scenario $scenario 2>&1
        } finally {
            $ErrorActionPreference = $previousEap
        }
        $seedText = ($seedOut | Out-String)
        if ($LASTEXITCODE -ne 0 -or $seedText -notmatch 'Status: ok') {
            throw "Fixture seed '$scenario' failed for $($flow.Name): $seedText"
        }
    }

    if ($deviceFixtures.Count -gt 0) {
        Install-DeviceFixtures -Names $deviceFixtures -Target $target
    }

    & $maestro --device $target test $flow.FullName --format junit --output $flowXml --test-output-dir $debugDir
    $flowExit = $LASTEXITCODE
    $hasReport = Test-Path -LiteralPath $flowXml
    if ($flowExit -ne 0 -or -not $hasReport) { $anyFailure = $true }
    $results += [pscustomobject]@{
        Flow = $flow.Name
        Scenario = $scenarioLabel
        ExitCode = $flowExit
        Report = if ($hasReport) { $flowXml } else { $null }
    }
}

$doc = New-Object System.Xml.XmlDocument
$rootNode = $doc.CreateElement('testsuites')
[void]$doc.AppendChild($rootNode)
$caseCount = 0
$failureCount = 0
foreach ($result in $results) {
    if (-not $result.Report) { continue }
    $flowDoc = New-Object System.Xml.XmlDocument
    $flowDoc.Load($result.Report)
    $suites = $flowDoc.SelectNodes('/testsuites/testsuite')
    if (-not $suites -or $suites.Count -eq 0) { $suites = $flowDoc.SelectNodes('/testsuite') }
    foreach ($suite in $suites) {
        $imported = $doc.ImportNode($suite, $true)
        [void]$rootNode.AppendChild($imported)
        $caseCount += @($suite.SelectNodes('.//testcase')).Count
        $failureCount += @($suite.SelectNodes('.//testcase/failure | .//testcase/error')).Count
    }
}

$settings = New-Object System.Xml.XmlWriterSettings
$settings.Indent = $true
$settings.Encoding = New-Object System.Text.UTF8Encoding($false)
$writer = [System.Xml.XmlWriter]::Create($combinedPath, $settings)
try {
    $doc.Save($writer)
} finally {
    $writer.Close()
}

Write-Host ''
Write-Host 'Flow summary:'
foreach ($result in $results) {
    $status = if ($result.ExitCode -eq 0 -and $result.Report) { 'PASS' } else { 'FAIL' }
    Write-Host ("  {0,-28} {1,-8} {2}" -f $result.Flow, $result.Scenario, $status)
}
Write-Host "Tests: $caseCount, failures: $failureCount"
Write-Host "Combined report: $combinedPath"

if ($anyFailure -or $failureCount -gt 0 -or $caseCount -eq 0) { exit 1 } else { exit 0 }
