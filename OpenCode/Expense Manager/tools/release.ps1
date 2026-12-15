<#
.SYNOPSIS
    Builds, signs, smoke-tests and records a local release APK, then tags the commit.

.DESCRIPTION
    Step 7 (D125) is a slim local release step, not a hosted CD pipeline: there is no
    publishing or distribution. For the current versionName in app/app/build.gradle.kts
    the script:

      - requires a clean working tree and a configured signing key
        (app/key.properties, or the EM_RELEASE_* environment variables)
      - runs :app:assembleRelease (R8 minify and resource shrink active)
      - verifies the APK signature with apksigner and records the signer cert digest
      - runs maestro/smoke.yaml against the release APK on an emulator (unless -SkipSmoke)
      - copies the APK, release mapping and release.json into
        build-artifacts/releases/v<version>/ and refreshes build-artifacts/expense-manager-release.apk
      - creates and pushes the annotated tag expense-manager-v<version> (unless -SkipTag)

    Signing material is never printed or written by this script; see docs/release.md
    for the one-time key setup.

    This file is deliberately ASCII-only: Windows PowerShell 5.1 reads a script as ANSI
    unless it carries a BOM.

.EXAMPLE
    .\tools\release.ps1

.EXAMPLE
    .\tools\release.ps1 -SkipSmoke -SkipTag -OutputDir "$env:TEMP\em-release-check"
#>
param(
    [switch]$SkipSmoke,
    [switch]$SkipTag,
    [switch]$SkipTagPush,
    [string]$Serial,
    [string]$OutputDir
)

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot

function Find-ReleaseSigningMissing {
    $keyFile = Join-Path $projectRoot 'app\key.properties'
    $envNames = @(
        'EM_RELEASE_STORE_FILE',
        'EM_RELEASE_STORE_PASSWORD',
        'EM_RELEASE_KEY_ALIAS',
        'EM_RELEASE_KEY_PASSWORD'
    )
    $missingEnv = @($envNames | Where-Object { [string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($_)) })
    if ((Test-Path -LiteralPath $keyFile) -or $missingEnv.Count -eq 0) { return $null }
    return 'Release signing is not configured. Create app\key.properties or set EM_RELEASE_* variables; see docs\release.md.'
}

function Find-ApkSigner {
    $sdkRoots = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)
    if ($env:LOCALAPPDATA) { $sdkRoots += (Join-Path $env:LOCALAPPDATA 'Android\Sdk') }
    foreach ($sdk in ($sdkRoots | Where-Object { $_ })) {
        $buildTools = Join-Path $sdk 'build-tools'
        if (-not (Test-Path -LiteralPath $buildTools)) { continue }
        $dirs = @(Get-ChildItem -LiteralPath $buildTools -Directory | Sort-Object Name -Descending)
        foreach ($dir in $dirs) {
            $candidate = Join-Path $dir.FullName 'apksigner.bat'
            if (Test-Path -LiteralPath $candidate) { return $candidate }
        }
    }
    $cmd = Get-Command 'apksigner.bat' -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

function Get-NewestFile {
    param([string[]]$Candidates)
    return $Candidates |
        Where-Object { $_ -and (Test-Path -LiteralPath $_) } |
        ForEach-Object { Get-Item -LiteralPath $_ } |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
}

# ---------------------------------------------------------------- preconditions

$gradleFile = Join-Path $projectRoot 'app\app\build.gradle.kts'
$gradleText = Get-Content -LiteralPath $gradleFile -Raw -Encoding UTF8
if ($gradleText -notmatch '(?m)^\s*versionName\s*=\s*"([^"]+)"') { throw 'Could not read versionName from app/app/build.gradle.kts.' }
$versionName = $Matches[1]
if ($gradleText -notmatch '(?m)^\s*versionCode\s*=\s*(\d+)') { throw 'Could not read versionCode from app/app/build.gradle.kts.' }
$versionCode = [int]$Matches[1]
$tagName = "expense-manager-v$versionName"

Push-Location $projectRoot
try {
    $dirty = @(& git status --porcelain -- . 2>$null | Where-Object { $_ -match '\S' })
    if ($LASTEXITCODE -ne 0) { throw "git status failed in $projectRoot." }
    $gitRoot = (& git rev-parse --show-toplevel 2>$null).Trim()
    $head = (& git rev-parse HEAD 2>$null).Trim()
    $headShort = (& git rev-parse --short HEAD 2>$null).Trim()
} finally {
    Pop-Location
}
if (-not $gitRoot) { throw 'Not inside a git repository.' }
if ($dirty.Count -gt 0) {
    throw 'Working tree has uncommitted changes under the project. Commit or stash them before cutting a release.'
}
$signingProblem = Find-ReleaseSigningMissing
if ($signingProblem) { throw $signingProblem }
$apksigner = Find-ApkSigner
if (-not $apksigner) { throw 'apksigner not found. Install Android build-tools or set ANDROID_HOME.' }

if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    # Keep the caller's JDK.
} else {
    $jbr = 'C:\Program Files\Android\Android Studio\jbr'
    if (Test-Path -LiteralPath (Join-Path $jbr 'bin\java.exe')) { $env:JAVA_HOME = $jbr }
}

# ---------------------------------------------------------------- signed build

Write-Host "Building signed release v$versionName (versionCode $versionCode)..."
Push-Location (Join-Path $projectRoot 'app')
try {
    & .\gradlew.bat :app:assembleRelease --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle assembleRelease failed with exit code $LASTEXITCODE." }
} finally {
    Pop-Location
}

$apkCandidates = @()
if ($env:LOCALAPPDATA) {
    $apkCandidates += (Join-Path $env:LOCALAPPDATA 'Temp\opencode\em-build\app\outputs\apk\release\app-release.apk')
}
$apkCandidates += (Join-Path $projectRoot 'app\app\build\outputs\apk\release\app-release.apk')
$apkFound = Get-NewestFile -Candidates $apkCandidates
if (-not $apkFound) { throw 'Release APK not found after assembleRelease.' }

Write-Host "Verifying signature of $($apkFound.FullName)..."
$verifyLines = & $apksigner verify --verbose --print-certs $apkFound.FullName 2>&1
$verifyExit = $LASTEXITCODE
$verifyText = ($verifyLines | Out-String)
if ($verifyExit -ne 0 -or $verifyText -notmatch 'Verified using v[23] scheme[^\r\n]*:\s*true') {
    throw "Release APK is not signed with a valid signature (apksigner exit $verifyExit).`n$verifyText"
}
$signerSha = ''
if ($verifyText -match 'Signer #1 certificate SHA-256 digest:\s*([0-9A-Fa-f]+)') {
    $signerSha = $Matches[1].ToLowerInvariant()
}

$sha256 = (Get-FileHash -LiteralPath $apkFound.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
$sizeBytes = (Get-Item -LiteralPath $apkFound.FullName).Length

# ---------------------------------------------------------------- output layout

$useDefaultOutput = [string]::IsNullOrWhiteSpace($OutputDir)
if ($useDefaultOutput) {
    $outputRoot = Join-Path $projectRoot 'build-artifacts\releases'
} elseif ([System.IO.Path]::IsPathRooted($OutputDir)) {
    $outputRoot = $OutputDir
} else {
    $outputRoot = Join-Path $projectRoot $OutputDir
}
$releaseDir = Join-Path $outputRoot ("v" + $versionName)
New-Item -ItemType Directory -Force -Path $releaseDir | Out-Null

# ---------------------------------------------------------------- release smoke

$smokeResult = 'SKIPPED'
$smokeReport = $null
if (-not $SkipSmoke) {
    Write-Host 'Running maestro/smoke.yaml against the signed release APK...'
    $runner = Join-Path $PSScriptRoot 'run-maestro.ps1'
    $runnerArgs = @(
        '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', $runner,
        '-SkipBuild', '-ApkPath', $apkFound.FullName, '-Flows', 'smoke', '-OutputDir', $releaseDir
    )
    if ($Serial) { $runnerArgs += @('-Serial', $Serial) }
    Push-Location $projectRoot
    try {
        & powershell.exe @runnerArgs
        $runnerExit = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($runnerExit -ne 0) {
        throw "Release smoke flow failed; evidence is under $releaseDir."
    }
    $smokeResult = 'PASS'
    $smokeReport = 'maestro-report.xml'
}

# ---------------------------------------------------------------- artifact history

$artifactName = "expense-manager-v$versionName.apk"
$releaseApkPath = Join-Path $releaseDir $artifactName
Copy-Item -LiteralPath $apkFound.FullName -Destination $releaseApkPath -Force

$mappingCandidates = @()
if ($env:LOCALAPPDATA) {
    $mappingCandidates += (Join-Path $env:LOCALAPPDATA 'Temp\opencode\em-build\app\outputs\mapping\release\mapping.txt')
}
$mappingCandidates += (Join-Path $projectRoot 'app\app\build\outputs\mapping\release\mapping.txt')
$mappingFound = Get-NewestFile -Candidates $mappingCandidates
$mappingName = $null
if ($mappingFound) {
    $mappingName = 'mapping.txt'
    Copy-Item -LiteralPath $mappingFound.FullName -Destination (Join-Path $releaseDir $mappingName) -Force
}

$latestCopy = $null
if ($useDefaultOutput) {
    $latestCopy = Join-Path $projectRoot 'build-artifacts\expense-manager-release.apk'
    Copy-Item -LiteralPath $apkFound.FullName -Destination $latestCopy -Force
}

# ---------------------------------------------------------------- tag

$tagPushed = $false
$tagState = 'skipped'
if (-not $SkipTag) {
    $previousEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & git -C $gitRoot show-ref --verify --quiet "refs/tags/$tagName"
        if ($LASTEXITCODE -eq 0) {
            $existingTag = ((& git -C $gitRoot rev-list -n 1 $tagName) | Out-String).Trim()
            if ($existingTag -ne $head) {
                throw "Tag $tagName already points to $existingTag, not HEAD $head."
            }
            Write-Host "Tag $tagName already points at HEAD."
            $tagState = 'local'
        } else {
            & git -C $gitRoot tag -a $tagName $head -m "Expense Manager v$versionName (versionCode $versionCode)"
            if ($LASTEXITCODE -ne 0) { throw "git tag $tagName failed." }
            $tagState = 'local'
        }
        if (-not $SkipTagPush) {
            & git -C $gitRoot push origin $tagName
            if ($LASTEXITCODE -ne 0) { throw "git push of tag $tagName failed." }
            $tagPushed = $true
            $tagState = 'pushed'
        }
    } finally {
        $ErrorActionPreference = $previousEap
    }
}

# ---------------------------------------------------------------- metadata

$releaseInfo = [ordered]@{
    versionName = $versionName
    versionCode = $versionCode
    commit      = $head
    commitShort = $headShort
    tag         = $tagName
    tagState    = $tagState
    tagPushed   = $tagPushed
    builtAt     = [DateTime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ')
    apk         = [ordered]@{
        file         = $artifactName
        sizeBytes    = $sizeBytes
        sha256       = $sha256
        signerSha256 = $signerSha
    }
    smoke       = [ordered]@{
        result = $smokeResult
        flows  = @('smoke.yaml')
        report = $smokeReport
    }
    mapping     = $mappingName
}
$jsonPath = Join-Path $releaseDir 'release.json'
$json = $releaseInfo | ConvertTo-Json -Depth 5
[System.IO.File]::WriteAllText($jsonPath, $json, (New-Object System.Text.UTF8Encoding($false)))

Write-Host ''
Write-Host "Release v$versionName (versionCode $versionCode) is ready."
Write-Host "  commit:  $headShort"
Write-Host "  tag:     $tagName ($tagState)"
Write-Host "  apk:     $releaseApkPath"
if ($latestCopy) { Write-Host "  latest:  $latestCopy" }
Write-Host "  sha256:  $sha256"
Write-Host "  signer:  $signerSha"
Write-Host "  smoke:   $smokeResult"
Write-Host "  history: $jsonPath"
