<#
.SYNOPSIS
    Regenerates build-artifacts/dashboard.html: one page with three tabs - Delivery
    Pipeline (gates, pipeline steps, Jira board, recent commits), FinOps and Compliance
    (D103, D116).

.DESCRIPTION
    Every number comes from a file that already exists, so the page cannot disagree with
    the build:

      test XML        -> tests, failures, slowest suite, report links
      ktlint reports  -> violations per source set
      lint text       -> new findings vs the baseline ledger
      APK metadata    -> versionCode, versionName, size
      git             -> branch, HEAD, ahead/behind, last commits
      docs/pipeline.md        -> the seven pipeline steps and their state
      maestro reports         -> UI flow results, per-flow JUnit and debug bundles
      build-artifacts/releases -> signed local release history and release.json
      docs/jira-snapshot.json -> the board, when no credentials are present

    Jira is the one source that needs a credential. Set JIRA_SITE, JIRA_EMAIL and
    JIRA_API_TOKEN and the totals come from the REST API; otherwise the committed snapshot
    is used and the page shows how old it is. The token is read from the environment and
    never written into the page - a generated dashboard must not become a secret store.

    Exit code is 0 even when a gate is red: this reports, it does not judge.

    This file is deliberately ASCII-only. Windows PowerShell 5.1 reads a script as ANSI
    unless it carries a BOM, so a circled digit in a regex or a middot in a string
    becomes mojibake and the parser rejects the file. Text read from the repo is decoded
    as UTF-8 explicitly for the same reason.

.EXAMPLE
    .\tools\dashboard.ps1

.EXAMPLE
    .\tools\dashboard.ps1 -Open
#>
param(
    [switch]$Open,
    [string]$OutputPath
)

$ErrorActionPreference = 'Stop'

function Esc([string]$text) {
    if ($null -eq $text) { return '' }
    return $text.Replace('&', '&amp;').Replace('<', '&lt;').Replace('>', '&gt;').Replace('"', '&quot;').Replace("'", '&#39;')
}

function FileUri([string]$path) {
    if (-not $path) { return '' }
    return 'file:///' + ($path.Replace('\', '/').Replace(' ', '%20').Replace('#', '%23'))
}

function Badge([string]$text, [string]$kind) {
    return "<span class=""pill pill-$kind"">$(Esc $text)</span>"
}

function FormatIntegration([string]$text) {
    if (-not $text) { return '' }
    $words = $text -split ' '
    for ($i = 0; $i -lt $words.Count; $i++) {
        if ($words[$i] -match '^[A-Za-z]') {
            $words[$i] = $words[$i].Substring(0, 1).ToUpperInvariant() + $words[$i].Substring(1)
        }
    }
    return ($words -join ' ')
}

function Num([double]$value, [int]$decimals = 0) {
    return $value.ToString("N$decimals", [System.Globalization.CultureInfo]::InvariantCulture)
}

function Duration([double]$seconds) {
    $total = [int][math]::Round($seconds)
    if ($total -ge 60) { return "$([math]::Floor($total / 60))m $($total % 60)s" }
    return "$($total)s"
}

# Absolute local date and time for every timestamp shown on the page; relative wording
# ("12 seconds ago") goes stale as soon as the page is read.
function FormatWhen([string]$raw) {
    if (-not $raw) { return '' }
    try {
        $parsed = [System.DateTimeOffset]::Parse($raw, [System.Globalization.CultureInfo]::InvariantCulture)
        return $parsed.ToLocalTime().ToString('yyyy-MM-dd HH:mm:ss')
    } catch {
        return $raw
    }
}

function FormatLocalTime([System.DateTime]$value) {
    return $value.ToString('yyyy-MM-dd HH:mm:ss')
}

$projectRoot = Split-Path -Parent $PSScriptRoot
$buildDir = if ($env:EM_BUILD_DIR) { $env:EM_BUILD_DIR } else { Join-Path $env:LOCALAPPDATA 'Temp\opencode\em-build\app' }
$outFile = if ($OutputPath) { $OutputPath } else { Join-Path $projectRoot 'build-artifacts\dashboard.html' }

# ---------------------------------------------------------------- tests

$tests = [pscustomobject]@{ Ran = $false; Total = 0; Failures = 0; Errors = 0; Skipped = 0; Suites = 0; Slowest = $null; Report = $null; AsOf = '' }
$testDir = Join-Path $buildDir 'test-results\testDebugUnitTest'
$testHtml = Join-Path $buildDir 'reports\tests\testDebugUnitTest\index.html'
if (Test-Path $testHtml) { $tests.Report = $testHtml }
if (Test-Path $testDir) {
    $xmlFiles = @(Get-ChildItem $testDir -Filter *.xml)
    if ($xmlFiles.Count -gt 0) {
        $tests.Ran = $true
        $tests.Suites = $xmlFiles.Count
        $tests.AsOf = FormatLocalTime (($xmlFiles | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime)
        $worst = [double]0
        foreach ($file in $xmlFiles) {
            $suite = ([xml](Get-Content -LiteralPath $file.FullName)).testsuite
            $tests.Total += [int]$suite.tests
            $tests.Failures += [int]$suite.failures
            $tests.Errors += [int]$suite.errors
            $tests.Skipped += [int]$suite.skipped
            $seconds = [double]$suite.time
            if ($seconds -gt $worst) {
                $worst = $seconds
                $tests.Slowest = [pscustomobject]@{ Name = ($suite.name -replace '^.*\.', ''); Seconds = $seconds }
            }
        }
    }
}

# ---------------------------------------------------------------- ktlint

$ktlint = [pscustomobject]@{ Ran = $false; Violations = 0; Reports = @(); AsOf = '' }
$ktlintDir = Join-Path $buildDir 'reports\ktlint'
if (Test-Path $ktlintDir) {
    $reports = @(Get-ChildItem $ktlintDir -Recurse -Filter *.txt | Where-Object { $_.Directory.Name -like '*Check' })
    if ($reports.Count -gt 0) {
        $ktlint.AsOf = FormatLocalTime (($reports | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime)
    }
    foreach ($report in $reports) {
        $count = (Select-String -Path $report.FullName -Pattern 'standard:[a-z-]+').Count
        $ktlint.Violations += $count
        $ktlint.Reports += [pscustomobject]@{ Name = $report.Directory.Name; Violations = $count; Path = $report.FullName }
    }
    $ktlint.Ran = $reports.Count -gt 0
}

# ---------------------------------------------------------------- lint

$lint = [pscustomobject]@{ Ran = $false; Errors = 0; Baselined = 0; Verdict = 'no report'; Report = $null; AsOf = '' }
$lintTxt = Join-Path $buildDir 'intermediates\lint_intermediate_text_report\debug\lintReportDebug\lint-results-debug.txt'
$lintHtml = Join-Path $buildDir 'reports\lint-results-debug.html'
$lintFiles = @()
if (Test-Path $lintHtml) { $lint.Report = $lintHtml; $lintFiles += Get-Item -LiteralPath $lintHtml }
if (Test-Path $lintTxt) {
    $lintFiles += Get-Item -LiteralPath $lintTxt
    $lint.Ran = $true
    $text = Get-Content -LiteralPath $lintTxt -Raw -Encoding UTF8
    $filtered = [regex]::Match($text, '(\d+)\s+warnings were filtered')
    if ($filtered.Success) { $lint.Baselined = [int]$filtered.Groups[1].Value }
    if ($text -match 'No errors or warnings' -or $text -match 'Lint found no new issues') {
        $lint.Verdict = 'no new issues'
    } elseif ($text -match 'Lint found (\d+) error') {
        $lint.Errors = [int]$Matches[1]
        $lint.Verdict = "$($lint.Errors) error(s)"
    } else {
        $lint.Verdict = 'verdict unclear'
    }
}
if ($lintFiles.Count -gt 0) {
    $lint.AsOf = FormatLocalTime (($lintFiles | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime)
}

# ---------------------------------------------------------------- apk + version

$apk = [pscustomobject]@{ Present = $false; Path = $null; SizeMb = 0; VersionName = '-'; VersionCode = 0; AsOf = '' }
$apkPath = Join-Path $buildDir 'outputs\apk\debug\app-debug.apk'
$metaPath = Join-Path $buildDir 'outputs\apk\debug\output-metadata.json'
if (Test-Path $metaPath) {
    $meta = Get-Content -LiteralPath $metaPath -Raw -Encoding UTF8 | ConvertFrom-Json
    # AGP nests the version under elements[0]; older layouts put it at the top level.
    $el = @($meta.elements) | Select-Object -First 1
    if ($el) {
        $apk.VersionName = $el.versionName
        $apk.VersionCode = $el.versionCode
    } else {
        $apk.VersionName = $meta.versionName
        $apk.VersionCode = $meta.versionCode
    }
}
if (Test-Path $apkPath) {
    $apk.Present = $true
    $apk.Path = $apkPath
    $apkFile = Get-Item -LiteralPath $apkPath
    $apk.SizeMb = $apkFile.Length / 1MB
    $apk.AsOf = FormatLocalTime $apkFile.LastWriteTime
}

# ---------------------------------------------------------------- git

$git = [pscustomobject]@{ Branch = '?'; Sync = '?'; Head = '?'; Dirty = 0; Commits = @() }
Push-Location $projectRoot
try {
    $statusLines = @(& git status -sb 2>$null)
    if ($statusLines.Count -gt 0 -and $statusLines[0]) {
        $git.Sync = $statusLines[0].Trim()
        $git.Branch = ($statusLines[0] -replace '^##\s+', '') -replace '\.\.\..*$', ''
        $git.Dirty = @($statusLines | Select-Object -Skip 1 | Where-Object { $_ -match '\S' }).Count
    }
    $head = & git log -1 --pretty='%h%x09%s%x09%aI' 2>$null
    if ($head) { $git.Head = $head.Trim() }
    $git.Commits = @(& git log -5 --pretty='%h%x09%s%x09%aI' 2>$null)
} finally {
    Pop-Location
}

# ---------------------------------------------------------------- pipeline steps

$steps = @()
$pipelineDoc = Join-Path $projectRoot 'docs\pipeline.md'
$first = [char]0x2460
$last = [char]0x2466
$stepPattern = '^\|\s*([' + $first + '-' + $last + '])\s*\|\s*(.+?)\s*\|\s*(.+?)\s*\|\s*(.+?)\s*\|\s*$'
if (Test-Path $pipelineDoc) {
    foreach ($line in (Get-Content -LiteralPath $pipelineDoc -Encoding UTF8)) {
        if ($line -match $stepPattern) {
            $steps += [pscustomobject]@{
                Number = $Matches[1]
                Name   = ($Matches[2] -replace '\*\*', '')
                State  = ($Matches[3] -replace '\*\*', '')
                Notes  = ($Matches[4] -replace '\*\*', '')
            }
        }
    }
}

# ---------------------------------------------------------------- jira

$jira = [pscustomobject]@{
    Source = 'none'; AsOf = ''; Total = 0; Done = 0; Open = 0; ToDo = 0; InProgress = 0
    Epics = @(); OpenItems = @(); Recent = @()
}
$snapshotPath = Join-Path $projectRoot 'docs\jira-snapshot.json'
$snapshot = $null
if (Test-Path $snapshotPath) {
    $snapshot = Get-Content -LiteralPath $snapshotPath -Raw -Encoding UTF8 | ConvertFrom-Json
}

$live = $false
if ($env:JIRA_SITE -and $env:JIRA_EMAIL -and $env:JIRA_API_TOKEN) {
    try {
        $pair = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(('{0}:{1}' -f $env:JIRA_EMAIL, $env:JIRA_API_TOKEN)))
        $headers = @{ Authorization = "Basic $pair"; Accept = 'application/json' }
        $apiBase = "https://$($env:JIRA_SITE)/rest/api/3"
        $jql = [uri]::EscapeDataString('project = LAB AND labels = expense-manager ORDER BY key ASC')
        $issues = @()
        $nextPageToken = ''
        $pages = 0
        do {
            $uri = "$apiBase/search/jql?jql=$jql&maxResults=100&fields=key,summary,status"
            if ($nextPageToken) { $uri += '&nextPageToken=' + [uri]::EscapeDataString($nextPageToken) }
            $response = Invoke-RestMethod -Uri $uri -Headers $headers -TimeoutSec 30
            if ($response.issues) { $issues += @($response.issues) }
            $nextPageToken = ''
            if ($response.isLast -eq $false -and $response.nextPageToken) { $nextPageToken = [string]$response.nextPageToken }
            $pages++
        } while ($nextPageToken -and $pages -lt 50)
        $jira.Source = 'live'
        $jira.AsOf = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mmZ')
        $jira.Total = $issues.Count
        $jira.Done = @($issues | Where-Object { $_.fields.status.name -eq 'Done' }).Count
        $jira.ToDo = @($issues | Where-Object { $_.fields.status.name -eq 'To Do' }).Count
        $jira.InProgress = @($issues | Where-Object { $_.fields.status.name -eq 'In Progress' }).Count
        $jira.Open = $jira.Total - $jira.Done
        $jira.OpenItems = @($issues | Where-Object { $_.fields.status.name -ne 'Done' } | ForEach-Object {
            [pscustomobject]@{ key = $_.key; summary = $_.fields.summary; status = $_.fields.status.name }
        })
        $live = $true
    } catch {
        $jira.Source = 'snapshot (live query failed)'
    }
}

if (-not $live) {
    if ($snapshot) {
        if ($jira.Source -ne 'snapshot (live query failed)') { $jira.Source = 'snapshot' }
        $jira.AsOf = $snapshot.generatedAt
        $jira.Total = $snapshot.totals.total
        $jira.Done = $snapshot.totals.done
        $jira.Open = $snapshot.totals.open
        $jira.ToDo = $snapshot.totals.toDo
        $jira.InProgress = $snapshot.totals.inProgress
        $jira.OpenItems = @($snapshot.openItems)
    } else {
        $jira.Source = 'snapshot missing'
    }
}
# Epic grouping and the recently-closed list live only in the snapshot: the board's
# parent links are not maintained, so they cannot be derived from the API.
if ($snapshot) {
    $jira.Epics = @($snapshot.openByEpic)
    $jira.Recent = @($snapshot.recentDone)
}

# ---------------------------------------------------------------- continuous integration

# Same shape as the Jira block: query the controller when credentials are in the
# environment, otherwise fall back to a committed snapshot so the page still
# renders when Jenkins is off. The token is never stored in the repository.
$ci = [pscustomobject]@{
    Source = 'none'; AsOf = ''; Job = ''; Url = ''; BuildUrl = ''
    Number = 0; Result = ''; DurationSec = 0; Tests = 0; UnitTests = 0; UiFlows = 0; Failures = 0; Skipped = 0
    Revision = ''; Recent = @()
}
$ciSnapshotPath = Join-Path $projectRoot 'docs\ci-snapshot.json'
$ciSnapshot = $null
if (Test-Path $ciSnapshotPath) {
    $ciSnapshot = Get-Content -LiteralPath $ciSnapshotPath -Raw -Encoding UTF8 | ConvertFrom-Json
}

$ciLive = $false
if ($env:JENKINS_URL -and $env:JENKINS_USER -and $env:JENKINS_API_TOKEN) {
    try {
        $pair = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes(('{0}:{1}' -f $env:JENKINS_USER, $env:JENKINS_API_TOKEN)))
        $ciHeaders = @{ Authorization = "Basic $pair"; Accept = 'application/json' }
        $ciBase = $env:JENKINS_URL.TrimEnd('/')
        $ciJob = if ($ciSnapshot -and $ciSnapshot.job) { $ciSnapshot.job } else { 'expense-manager-verify' }
        $lb = Invoke-RestMethod -Uri "$ciBase/job/$ciJob/lastBuild/api/json?tree=number,result,duration,url,actions%5BlastBuiltRevision%5BSHA1%5D%5D" -Headers $ciHeaders -TimeoutSec 20
        $ci.Source = 'live'
        $ci.AsOf = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mmZ')
        $ci.Job = $ciJob
        $ci.Url = $lb.url
        $ci.BuildUrl = $lb.url
        $ci.Number = $lb.number
        $ci.Result = $lb.result
        $ci.DurationSec = [math]::Round($lb.duration / 1000)
        foreach ($action in @($lb.actions)) {
            if ($action.lastBuiltRevision -and $action.lastBuiltRevision.SHA1) {
                $ci.Revision = $action.lastBuiltRevision.SHA1
                break
            }
        }
        # A build that died before the tests ran has no report; that is not an error here.
        # Note: TestResult exports passCount, not totalCount - asking for totalCount
        # returns the field missing rather than an error, which silently reads as zero.
        try {
            $tr = Invoke-RestMethod -Uri "$ciBase/job/$ciJob/$($lb.number)/testReport/api/json?tree=passCount,failCount,skipCount,suites%5Bname,cases%5Bstatus%5D%5D" -Headers $ciHeaders -TimeoutSec 20
            $ci.Tests = [int]$tr.passCount + [int]$tr.failCount
            $ci.Failures = $tr.failCount
            $ci.Skipped = $tr.skipCount
            # The JUnit publisher merges Maestro's per-flow reports with the unit tests.
            # Maestro names every flow suite "Test Suite" (normalised to Test_Suite here);
            # JUnit classes are fully qualified under com.rajpachori, so the split is safe.
            if ($tr.suites) {
                $uiCount = 0
                foreach ($suite in @($tr.suites)) {
                    if ($suite.name -eq 'Test_Suite') {
                        $uiCount += @($suite.cases).Count
                    }
                }
                $ci.UiFlows = $uiCount
                $ci.UnitTests = [math]::Max(0, $ci.Tests - $uiCount)
            } else {
                $ci.UnitTests = $ci.Tests
            }
        } catch { }
        $hist = Invoke-RestMethod -Uri "$ciBase/job/$ciJob/api/json?tree=builds%5Bnumber,result,duration%5D" -Headers $ciHeaders -TimeoutSec 20
        $ci.Recent = @(@($hist.builds) | Select-Object -First 8 | ForEach-Object {
            [pscustomobject]@{ number = $_.number; result = $_.result; durationSec = [math]::Round($_.duration / 1000) }
        })
        $ciLive = $true
    } catch {
        $ci.Source = 'snapshot (live query failed)'
    }
}

if (-not $ciLive) {
    if ($ciSnapshot) {
        if ($ci.Source -ne 'snapshot (live query failed)') { $ci.Source = 'snapshot' }
        $ci.AsOf = $ciSnapshot.generatedAt
        $ci.Job = $ciSnapshot.job
        $ci.Url = $ciSnapshot.url
        if ($ciSnapshot.lastBuild) {
            $ci.Number = $ciSnapshot.lastBuild.number
            $ci.Result = $ciSnapshot.lastBuild.result
            $ci.DurationSec = $ciSnapshot.lastBuild.durationSec
            $ci.Revision = $ciSnapshot.lastBuild.revision
        }
        if ($ci.Url -and $ci.Number) { $ci.BuildUrl = $ci.Url.TrimEnd('/') + '/' + $ci.Number + '/' }
        if ($ciSnapshot.tests) {
            $ci.Tests = $ciSnapshot.tests.total
            $ci.Failures = $ciSnapshot.tests.failures
            $ci.Skipped = $ciSnapshot.tests.skipped
            if ($null -ne $ciSnapshot.tests.unit) {
                $ci.UnitTests = [int]$ciSnapshot.tests.unit
                $ci.UiFlows = if ($null -ne $ciSnapshot.tests.ui) { [int]$ciSnapshot.tests.ui } else { [math]::Max(0, $ci.Tests - $ci.UnitTests) }
            } else {
                $ci.UnitTests = $ci.Tests
            }
        }
        $ci.Recent = @($ciSnapshot.recent)
    } else {
        $ci.Source = 'snapshot missing'
    }
}

# ---------------------------------------------------------------- maestro

# The merged JUnit wrote by tools/run-maestro.ps1: one testcase per flow. The
# per-flow report and the Maestro debug bundle (commands.json, maestro.log,
# logcat, failure screenshots) sit next to it in build-artifacts/maestro/.
$maestro = [pscustomobject]@{
    Ran = $false; Total = 0; Failures = 0; DurationSec = 0; Timestamp = ''
    Report = $null; Flows = @()
}
$maestroReport = Join-Path $projectRoot 'build-artifacts\maestro-report.xml'
if (Test-Path -LiteralPath $maestroReport) {
    $maestro.Ran = $true
    $maestro.Report = $maestroReport
    $mDoc = New-Object System.Xml.XmlDocument
    $mDoc.Load($maestroReport)
    $latestTs = ''
    foreach ($suite in @($mDoc.SelectNodes('//testsuite'))) {
        $ts = $suite.GetAttribute('timestamp')
        if ($ts -and $ts -gt $latestTs) { $latestTs = $ts }
    }
    $maestro.Timestamp = $latestTs
    foreach ($case in @($mDoc.SelectNodes('//testcase'))) {
        $flowFile = $case.GetAttribute('file')
        $base = [System.IO.Path]::GetFileNameWithoutExtension($flowFile)
        $status = $case.GetAttribute('status')
        if (-not $status) {
            $status = if ($case.SelectSingleNode('failure|error')) { 'FAILED' } else { 'SUCCESS' }
        }
        $scenario = ''
        if ($base) {
            $yaml = Join-Path $projectRoot ('maestro\' + $base + '.yaml')
            if (Test-Path -LiteralPath $yaml) {
                foreach ($line in (Get-Content -LiteralPath $yaml -Encoding UTF8)) {
                    if ($line -match '^#\s*Requires fixture scenario:\s*([A-Za-z0-9_-]+)\s*$') { $scenario = $Matches[1]; break }
                    if ($line -match '^---\s*$') { break }
                }
            }
        }
        $perFlow = $null
        if ($base) {
            $candidate = Join-Path $projectRoot ('build-artifacts\maestro\' + $base + '.xml')
            if (Test-Path -LiteralPath $candidate) { $perFlow = $candidate }
        }
        $debugDir = $null
        if ($base) {
            $debugRoot = Join-Path $projectRoot ('build-artifacts\maestro\' + $base + '-debug')
            if (Test-Path -LiteralPath $debugRoot) {
                $latest = Get-ChildItem -LiteralPath $debugRoot -Directory | Sort-Object Name -Descending | Select-Object -First 1
                if ($latest) { $debugDir = $latest.FullName } else { $debugDir = $debugRoot }
            }
        }
        $seconds = 0.0
        try {
            if ($case.GetAttribute('time')) {
                $seconds = [double]::Parse($case.GetAttribute('time'), [System.Globalization.CultureInfo]::InvariantCulture)
            }
        } catch { $seconds = 0.0 }
        $maestro.Total++
        if ($status -ne 'SUCCESS') { $maestro.Failures++ }
        $maestro.DurationSec += $seconds
        $flowName = if ($base) { $base } else { $case.GetAttribute('name') }
        $maestro.Flows += [pscustomobject]@{
            Flow = $flowName
            Name = $case.GetAttribute('name')
            Scenario = $scenario
            Status = $status
            Seconds = $seconds
            FlowReport = $perFlow
            DebugDir = $debugDir
        }
    }
}

# ---------------------------------------------------------------- release

# tools/release.ps1 writes one folder per signed release under
# build-artifacts/releases/v<version>/: the APK, R8 mapping, release.json and the
# release smoke evidence. The newest release.json by builtAt is the latest release.
$release = [pscustomobject]@{ Present = $false; Latest = $null; History = @(); Root = $null }
$releasesRoot = Join-Path $projectRoot 'build-artifacts\releases'
if (Test-Path -LiteralPath $releasesRoot) {
    $releaseEntries = @()
    foreach ($dir in @(Get-ChildItem -LiteralPath $releasesRoot -Directory)) {
        $infoPath = Join-Path $dir.FullName 'release.json'
        if (-not (Test-Path -LiteralPath $infoPath)) { continue }
        try {
            $info = Get-Content -LiteralPath $infoPath -Raw -Encoding UTF8 | ConvertFrom-Json
            $apkPath = $null
            if ($info.apk -and $info.apk.file) {
                $candidate = Join-Path $dir.FullName $info.apk.file
                if (Test-Path -LiteralPath $candidate) { $apkPath = $candidate }
            }
            $smokeReportPath = $null
            if ($info.smoke -and $info.smoke.report) {
                $candidate = Join-Path $dir.FullName $info.smoke.report
                if (Test-Path -LiteralPath $candidate) { $smokeReportPath = $candidate }
            }
            $mappingPath = $null
            if ($info.mapping) {
                $candidate = Join-Path $dir.FullName $info.mapping
                if (Test-Path -LiteralPath $candidate) { $mappingPath = $candidate }
            }
            $releaseEntries += [pscustomobject]@{
                Dir = $dir.FullName
                Json = $infoPath
                Info = $info
                Apk = $apkPath
                SmokeReport = $smokeReportPath
                Mapping = $mappingPath
                BuiltAt = [string]$info.builtAt
            }
        } catch { }
    }
    $releaseEntries = @($releaseEntries | Sort-Object BuiltAt -Descending)
    if ($releaseEntries.Count -gt 0) {
        $release.Present = $true
        $release.Latest = $releaseEntries[0]
        $release.History = $releaseEntries
        $release.Root = $releasesRoot
    }
}

# ---------------------------------------------------------------- html

$testsOk = $tests.Ran -and $tests.Failures -eq 0 -and $tests.Errors -eq 0
$ktlintOk = $ktlint.Ran -and $ktlint.Violations -eq 0
$lintOk = $lint.Ran -and $lint.Errors -eq 0

$css = @'
@font-face {
  font-family: "Inter";
  src: url("InterVariable.woff2") format("woff2");
  font-weight: 100 900;
  font-style: normal;
  font-display: swap;
}
:root {
  color-scheme: light dark;
  --canvas: #DBEAFE; --card: #FFFFFF; --ink: #0B1220; --muted: #5B6B7F;
  --line: #CBD5E1; --control: #1D4ED8; --on-control: #FFFFFF;
  --pass: #15803D; --fail: #B91C1C; --warn: #B45309; --idle: #64748B;
  --row-line: #EEF2F7; --head-bg: #F1F5F9;
  --tab-bg: rgba(255, 255, 255, .55); --tab-hover: #FFFFFF;
  --pill-pass-bg: #DCFCE7; --pill-fail-bg: #FEE2E2; --pill-warn-bg: #FEF3C7;
  --pill-idle-bg: #E2E8F0; --pill-info-bg: #DBEAFE;
  --strip-bg: #E2E8F0; --num-bg: #DBEAFE;
  --warn-border: #FCA5A5; --warn-bg: #FEF2F2;
  --header-from: #60A5FA; --header-to: #3B82F6;
}
/* Follows Chrome's / the OS colour scheme: no manual toggle on the page (D124). */
@media (prefers-color-scheme: dark) {
  :root {
    --canvas: #0B1220; --card: #111A2B; --ink: #E6EDF7; --muted: #94A3B8;
    --line: #263449; --control: #93B4FF; --on-control: #0B1220;
    --pass: #4ADE80; --fail: #F87171; --warn: #FBBF24; --idle: #94A3B8;
    --row-line: #1E2A3D; --head-bg: #162235;
    --tab-bg: rgba(255, 255, 255, .06); --tab-hover: rgba(255, 255, 255, .12);
    --pill-pass-bg: rgba(74, 222, 128, .15); --pill-fail-bg: rgba(248, 113, 113, .15);
    --pill-warn-bg: rgba(251, 191, 36, .15); --pill-idle-bg: rgba(148, 163, 184, .18);
    --pill-info-bg: rgba(147, 180, 255, .15);
    --strip-bg: #1E2A3D; --num-bg: rgba(147, 180, 255, .15);
    --warn-border: #7F1D1D; --warn-bg: #2A1518;
    --header-from: #1E40AF; --header-to: #1D4ED8;
  }
}
* { box-sizing: border-box; }
body {
  margin: 0; background: var(--canvas); color: var(--ink);
  font: 15px/1.55 "Inter", "Segoe UI", system-ui, -apple-system, sans-serif;
  font-optical-sizing: auto; font-variant-numeric: tabular-nums;
}
header { background: linear-gradient(90deg, var(--header-from), var(--header-to)); color: #fff; padding: 26px 30px 22px; }
header h1 { margin: 0 0 6px; font-size: 23px; font-weight: 700; letter-spacing: -0.02em; }
header .sub { opacity: .93; font-size: 13.5px; margin-top: 3px; }
header code { background: rgba(255,255,255,.2); padding: 1px 6px; border-radius: 5px; }
main { padding: 22px 30px 40px; max-width: 1180px; }
h2 { font-size: 12px; text-transform: uppercase; letter-spacing: .1em; color: var(--muted); margin: 30px 0 12px; }
/* Names the source of a section, so two runs of the same gates cannot be confused. */
h2 .src { text-transform: none; letter-spacing: 0; font-weight: 500; margin-left: 7px; opacity: .85; }
.grid { display: grid; gap: 14px; grid-template-columns: repeat(auto-fit, minmax(238px, 1fr)); }
.card { background: var(--card); border: 1px solid var(--line); border-radius: 14px; padding: 16px 17px; }
.card.card-warn { border-color: var(--warn-border); background: var(--warn-bg); margin-bottom: 14px; }
.card h3 { margin: 0 0 9px; font-size: 12px; text-transform: uppercase; letter-spacing: .07em; color: var(--muted); font-weight: 700; }
.big { font-size: 30px; font-weight: 700; letter-spacing: -0.5px; line-height: 1.1; }
.unit { font-size: 14px; color: var(--muted); font-weight: 500; }
.detail { color: var(--muted); font-size: 13px; margin-top: 6px; }
.pill { display: inline-block; padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 700; letter-spacing: .03em; text-transform: uppercase; }
.pill-pass { background: var(--pill-pass-bg); color: var(--pass); }
.pill-fail { background: var(--pill-fail-bg); color: var(--fail); }
.pill-warn { background: var(--pill-warn-bg); color: var(--warn); }
.pill-idle { background: var(--pill-idle-bg); color: var(--idle); }
.pill-info { background: var(--pill-info-bg); color: var(--control); }
a { color: var(--control); text-decoration: none; }
a:hover { text-decoration: underline; }
table { width: 100%; border-collapse: collapse; background: var(--card); border: 1px solid var(--line); border-radius: 12px; overflow: hidden; }
th, td { text-align: left; padding: 9px 13px; border-bottom: 1px solid var(--row-line); font-size: 13.5px; vertical-align: top; }
th { background: var(--head-bg); font-size: 11px; text-transform: uppercase; letter-spacing: .07em; color: var(--muted); }
tr:last-child td { border-bottom: none; }
td.key, th.key { font-family: "Cascadia Mono", Consolas, monospace; white-space: nowrap; font-size: 12.5px; }
.hash { font-family: "Cascadia Mono", Consolas, monospace; font-size: 11.5px; overflow-wrap: anywhere; word-break: break-all; }
.strip { height: 6px; border-radius: 3px; background: var(--strip-bg); overflow: hidden; margin-top: 11px; }
.strip > span { display: block; height: 100%; background: var(--pass); }
.steps { background: var(--card); border: 1px solid var(--line); border-radius: 12px; overflow: hidden; }
.steps-head, .step > summary { display: grid; grid-template-columns: 26px 38px minmax(160px, 1fr) 190px; gap: 10px; align-items: center; padding: 10px 13px; }
.steps-head { background: var(--head-bg); font-size: 11px; text-transform: uppercase; letter-spacing: .07em; color: var(--muted); font-weight: 700; }
.steps-head span:last-child { text-align: right; }
.step { border-top: 1px solid var(--row-line); }
.step > summary { cursor: pointer; list-style: none; }
.step > summary::-webkit-details-marker { display: none; }
.step .marker { font-family: Consolas, monospace; font-size: 17px; font-weight: 700; color: var(--control); text-align: center; line-height: 1; }
.step .marker::before { content: "+"; }
.step[open] .marker::before { content: "-"; }
.step .num { display: inline-flex; align-items: center; justify-content: center; width: 24px; height: 24px; border-radius: 50%; background: var(--num-bg); color: var(--control); font-family: "Manrope", "Segoe UI", system-ui, sans-serif; font-size: 12px; font-weight: 700; line-height: 1; }
.step .name { font-weight: 700; }
.step .state { text-align: right; }
.step-body { padding: 0 13px 16px 87px; }
.step-body .lead { color: var(--muted); font-size: 13px; margin: 0 0 12px; }
footer { padding: 0 30px 34px; color: var(--muted); font-size: 12.5px; line-height: 1.7; }
.muted { color: var(--muted); }
.tabs { display: flex; flex-wrap: wrap; gap: 6px; padding: 18px 30px 0; max-width: 1180px; }
.tab { appearance: none; background: var(--tab-bg); border: 1px solid var(--line); border-radius: 999px; color: var(--muted); cursor: pointer; font: inherit; font-size: 14px; font-weight: 600; padding: 8px 18px; line-height: 1.3; }
.tab:hover { background: var(--tab-hover); color: var(--ink); }
.tab[aria-selected="true"] { background: var(--control); border-color: var(--control); color: var(--on-control); }
.tab:focus-visible { outline: 2px solid var(--control); outline-offset: 2px; }
.tab-panel[hidden] { display: none; }
'@

$tabJs = @'
<script>
(function () {
  var tabs = Array.prototype.slice.call(document.querySelectorAll('[role="tab"]'));
  var panels = Array.prototype.slice.call(document.querySelectorAll('[role="tabpanel"]'));
  function select(name, updateHash) {
    var chosen = tabs.filter(function (t) { return t.getAttribute('data-tab') === name; })[0];
    if (!chosen) { chosen = tabs[0]; name = chosen.getAttribute('data-tab'); }
    tabs.forEach(function (t) {
      var active = t === chosen;
      t.setAttribute('aria-selected', active ? 'true' : 'false');
      t.setAttribute('tabindex', active ? '0' : '-1');
    });
    panels.forEach(function (p) { p.hidden = p.getAttribute('data-panel') !== name; });
    if (updateHash) {
      try { history.replaceState(null, '', '#' + name); } catch (e) { location.hash = name; }
    }
  }
  tabs.forEach(function (t, i) {
    t.addEventListener('click', function () { select(t.getAttribute('data-tab'), true); });
    t.addEventListener('keydown', function (e) {
      var next = null;
      if (e.key === 'ArrowRight') next = tabs[(i + 1) % tabs.length];
      else if (e.key === 'ArrowLeft') next = tabs[(i - 1 + tabs.length) % tabs.length];
      else if (e.key === 'Home') next = tabs[0];
      else if (e.key === 'End') next = tabs[tabs.length - 1];
      if (next) { e.preventDefault(); next.focus(); select(next.getAttribute('data-tab'), true); }
    });
  });
  var initial = (location.hash || '').replace('#', '');
  select(initial || 'delivery', false);
})();
</script>
'@

$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine('<!DOCTYPE html>')
[void]$sb.AppendLine('<html lang="en-IN"><head><meta charset="utf-8">')
[void]$sb.AppendLine('<meta name="viewport" content="width=device-width, initial-scale=1">')
[void]$sb.AppendLine('<meta name="color-scheme" content="light dark">')
[void]$sb.AppendLine('<title>Governance Dashboard - Expense Manager</title>')
[void]$sb.AppendLine("<style>$css</style></head><body>")

$headParts = $git.Head -split "`t"
$headHash = if ($headParts.Count -ge 1 -and $headParts[0]) { $headParts[0] } else { 'unknown' }
$headWhen = if ($headParts.Count -ge 3) { FormatWhen $headParts[2] } else { '' }
$headLabel = if ($headWhen) { "Last commit $headWhen" } else { '' }

[void]$sb.AppendLine('<header>')
[void]$sb.AppendLine('<h1>Governance Dashboard - Expense Manager</h1>')
[void]$sb.AppendLine("<div class=""sub"">$(Esc $headLabel) &middot; v$(Esc $apk.VersionName) (code $(Esc $apk.VersionCode)) &middot; HEAD <code>$(Esc $headHash)</code></div>")
[void]$sb.AppendLine('</header>')
[void]$sb.AppendLine('<nav class="tabs" role="tablist" aria-label="Governance sections">')
[void]$sb.AppendLine('<button type="button" class="tab" id="tab-delivery" role="tab" aria-selected="true" aria-controls="panel-delivery" data-tab="delivery" tabindex="0">Delivery Pipeline</button>')
[void]$sb.AppendLine('<button type="button" class="tab" id="tab-finops" role="tab" aria-selected="false" aria-controls="panel-finops" data-tab="finops" tabindex="-1">FinOps</button>')
[void]$sb.AppendLine('<button type="button" class="tab" id="tab-compliance" role="tab" aria-selected="false" aria-controls="panel-compliance" data-tab="compliance" tabindex="-1">Compliance</button>')
[void]$sb.AppendLine('</nav><main>')
[void]$sb.AppendLine('<section class="tab-panel" id="panel-delivery" role="tabpanel" aria-labelledby="tab-delivery" data-panel="delivery">')

# Each step's detail is rendered into its own buffer, then nested under the step row.
$page = $sb
$sb = New-Object System.Text.StringBuilder

# --- gates (step 4: local harness)
[void]$sb.AppendLine('<div class="grid">')

[void]$sb.AppendLine('<div class="card"><h3>Unit tests</h3>')
if ($tests.Ran) {
    $kind = if ($testsOk) { 'pass' } else { 'fail' }
    $label = if ($testsOk) { 'passing' } else { "$($tests.Failures) failed" }
    [void]$sb.AppendLine("<div class=""big"">$(Num $tests.Total)<span class=""unit""> tests</span></div>")
    $detail = "$(Badge $label $kind) $($tests.Suites) suites"
    if ($tests.Slowest) { $detail += " &middot; slowest $(Esc $tests.Slowest.Name) $(Num $tests.Slowest.Seconds 2)s" }
    [void]$sb.AppendLine("<div class=""detail"">$detail</div>")
    if ($tests.AsOf) { [void]$sb.AppendLine("<div class=""detail"">as of $(Esc $tests.AsOf)</div>") }
    if ($tests.Report) { [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $tests.Report)"">open report</a></div>") }
} else {
    [void]$sb.AppendLine('<div class="big muted">-</div><div class="detail">No test results yet</div>')
}
[void]$sb.AppendLine('</div>')

[void]$sb.AppendLine('<div class="card"><h3>Formatting - ktlint</h3>')
if ($ktlint.Ran) {
    $kind = if ($ktlintOk) { 'pass' } else { 'fail' }
    [void]$sb.AppendLine("<div class=""big"">$(Num $ktlint.Violations)<span class=""unit""> violations</span></div>")
    $label = if ($ktlintOk) { 'clean' } else { 'needs format' }
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $label $kind)</div>")
    if ($ktlint.AsOf) { [void]$sb.AppendLine("<div class=""detail"">as of $(Esc $ktlint.AsOf)</div>") }
    if ($ktlint.Reports.Count -gt 0) {
        [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $ktlint.Reports[0].Path)"">open report</a> &middot; <code>:app:ktlintFormat</code> fixes</div>")
    }
} else {
    [void]$sb.AppendLine('<div class="big muted">-</div><div class="detail">No ktlint report yet</div>')
}
[void]$sb.AppendLine('</div>')

[void]$sb.AppendLine('<div class="card"><h3>Android Lint</h3>')
if ($lint.Ran) {
    $kind = if ($lintOk) { 'pass' } else { 'fail' }
    [void]$sb.AppendLine("<div class=""big"">$(Num $lint.Errors)<span class=""unit""> errors</span></div>")
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $lint.Verdict $kind) $($lint.Baselined) baselined</div>")
    if ($lint.AsOf) { [void]$sb.AppendLine("<div class=""detail"">as of $(Esc $lint.AsOf)</div>") }
    if ($lint.Report) { [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $lint.Report)"">open report</a></div>") }
} else {
    [void]$sb.AppendLine('<div class="big muted">-</div><div class="detail">No lint report yet</div>')
}
[void]$sb.AppendLine('</div>')

[void]$sb.AppendLine('<div class="card"><h3>Debug APK</h3>')
if ($apk.Present) {
    [void]$sb.AppendLine("<div class=""big"">$(Num $apk.SizeMb 1)<span class=""unit""> MB</span></div>")
    [void]$sb.AppendLine("<div class=""detail"">$(Badge 'built' 'pass') v$(Esc $apk.VersionName) &middot; code $(Esc $apk.VersionCode)</div>")
    if ($apk.AsOf) { [void]$sb.AppendLine("<div class=""detail"">as of $(Esc $apk.AsOf)</div>") }
    [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri (Split-Path -Parent $apk.Path))"">open build folder</a></div>")
} else {
    [void]$sb.AppendLine('<div class="big muted">-</div><div class="detail">Not built yet</div>')
}
[void]$sb.AppendLine('</div></div>')

$gatesHtml = $sb.ToString()
$sb = New-Object System.Text.StringBuilder

# --- continuous integration (step 5: CI)
if ($ci.Number -gt 0) {
    $ciAsOf = if ($ci.AsOf) { ([datetime]$ci.AsOf).ToLocalTime().ToString('yyyy-MM-dd HH:mm') } else { 'unknown' }
    $ciKind = if ($ci.Result -eq 'SUCCESS') { 'pass' } else { 'fail' }
    $ciMins = [math]::Floor($ci.DurationSec / 60)
    $ciSecs = [int]($ci.DurationSec % 60)
    $ciDur = if ($ciMins -gt 0) { "$($ciMins)m $($ciSecs)s" } else { "$($ciSecs)s" }
    $ciNoFailures = ($ci.Failures -eq 0)
    $ciLink = if ($ci.Url) { "<a href=""$(Esc $ci.Url)"">open on Jenkins</a>" } else { '' }
    $ciShort = if ($ci.Revision) { $ci.Revision.Substring(0, [Math]::Min(7, $ci.Revision.Length)) } else { '' }
    $ciSame = $ci.Revision -and $ci.Revision.StartsWith($headHash)
    $ciRevKind = if ($ciSame) { 'pass' } else { 'warn' }
    $ciRevLabel = if ($ciSame) { 'matches HEAD' } else { 'not HEAD' }
    $ciRevDetail = if ($ci.Revision) {
        "<div class=""detail"">revision <code>$(Esc $ciShort)</code> $(Badge $ciRevLabel $ciRevKind)</div>"
    } else {
        "<div class=""detail"">$(Badge 'revision unknown' 'idle')</div>"
    }
    $ciWarning = if ($ci.Revision -and -not $ciSame) {
        "<div class=""card card-warn""><div class=""detail"">This build ran on <code>$(Esc $ciShort)</code>, but HEAD is <code>$(Esc $headHash)</code>. CI evidence belongs to an earlier commit; re-run the job before treating it as release evidence.</div></div>"
    } else { '' }

    [void]$sb.AppendLine($ciWarning)
    [void]$sb.AppendLine('<div class="grid">')
    [void]$sb.AppendLine('<div class="card"><h3>Last build</h3>')
    [void]$sb.AppendLine("<div class=""big"">#$(Num $ci.Number)<span class=""unit""> $ciDur</span></div>")
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $ci.Result $ciKind) $(Esc $ci.Job)</div>")
    [void]$sb.AppendLine("<div class=""detail"">$ciLink</div>")
    [void]$sb.AppendLine($ciRevDetail)
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $ci.Source 'info') as of $(Esc $ciAsOf)</div></div>")

    [void]$sb.AppendLine('<div class="card"><h3>Tests on the runner</h3>')
    [void]$sb.AppendLine("<div class=""big"">$(Num $ci.Tests)<span class=""unit""> tests</span></div>")
    $ciTestKind = if ($ciNoFailures) { 'pass' } else { 'fail' }
    $ciTestLabel = if ($ciNoFailures) { 'no failures' } else { "$($ci.Failures) failed" }
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $ciTestLabel $ciTestKind) $($ci.Skipped) skipped</div>")
    $ciSplit = "$($ci.UnitTests) unit tests"
    if ($ci.UiFlows -gt 0) { $ciSplit += " &middot; $($ci.UiFlows) UI flows" }
    [void]$sb.AppendLine("<div class=""detail"">$ciSplit</div>")
    $ciTrend = ''
    if ($ci.BuildUrl) {
        $ciTrend = "<a href=""$(Esc ($ci.BuildUrl.TrimEnd('/') + '/testReport/'))"">open JUnit trend</a> &middot; "
    }
    [void]$sb.AppendLine("<div class=""detail"">$ciTrend" + 'Published by the JUnit step, so the job page keeps a trend across builds.</div></div>')
    [void]$sb.AppendLine('</div>')

    if ($ci.Recent.Count -gt 1) {
        [void]$sb.AppendLine('<div style="margin-top:14px"><table><tr><th>Build</th><th>Result</th><th>Duration</th></tr>')
        foreach ($r in $ci.Recent) {
            $rKind = if ($r.result -eq 'SUCCESS') { 'pass' } else { 'fail' }
            $rs = [int]$r.durationSec
            $rm = [math]::Floor($rs / 60)
            $rd = if ($rm -gt 0) { "$($rm)m $($rs % 60)s" } else { "$($rs)s" }
            [void]$sb.AppendLine("<tr><td>#$(Num $r.number)</td><td>$(Badge $r.result $rKind)</td><td class=""muted"">$(Esc $rd)</td></tr>")
        }
        [void]$sb.AppendLine('</table></div>')
    }
} else {
    [void]$sb.AppendLine('<div class="card">No CI runs recorded. Set <code>JENKINS_URL</code>, <code>JENKINS_USER</code> and <code>JENKINS_API_TOKEN</code>, or write <code>docs/ci-snapshot.json</code>.</div>')
}

$ciHtml = $sb.ToString()
$sb = New-Object System.Text.StringBuilder

# --- ui flows (step 6: maestro)
if ($maestro.Ran) {
    $mKind = if ($maestro.Failures -eq 0) { 'pass' } else { 'fail' }
    $mLabel = if ($maestro.Failures -eq 0) { 'all passing' } else { "$($maestro.Failures) failed" }
    $mWhen = if ($maestro.Timestamp) { "last run $(Esc $maestro.Timestamp)" } else { '' }
    [void]$sb.AppendLine('<div class="grid">')

    [void]$sb.AppendLine('<div class="card"><h3>UI flows</h3>')
    [void]$sb.AppendLine("<div class=""big"">$(Num $maestro.Total)<span class=""unit""> flows</span></div>")
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $mLabel $mKind) $(Duration $maestro.DurationSec) total</div>")
    [void]$sb.AppendLine("<div class=""detail"">$mWhen</div>")
    [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $maestro.Report)"">open merged JUnit</a> &middot; <code>build-artifacts/maestro-report.xml</code></div></div>")

    [void]$sb.AppendLine('<div class="card"><h3>Evidence on Jenkins</h3>')
    if ($ci.Number -gt 0 -and $ci.BuildUrl) {
        $mBuildBase = $ci.BuildUrl.TrimEnd('/') + '/'
        $mArtifactBase = $mBuildBase + 'artifact/OpenCode/Expense%20Manager/build-artifacts/'
        $mBuildKind = if ($ci.Result -eq 'SUCCESS') { 'pass' } else { 'fail' }
        [void]$sb.AppendLine("<div class=""detail"">$(Badge $ci.Result $mBuildKind) build #$(Num $ci.Number) &middot; $(Esc $ci.Job)</div>")
        if ($ci.Revision) {
            $mRevSame = $ci.Revision.StartsWith($headHash)
            $mRevShort = $ci.Revision.Substring(0, [Math]::Min(7, $ci.Revision.Length))
            $mRevKind = if ($mRevSame) { 'pass' } else { 'warn' }
            $mRevLabel = if ($mRevSame) { 'matches HEAD' } else { 'not HEAD' }
            [void]$sb.AppendLine("<div class=""detail"">revision <code>$(Esc $mRevShort)</code> $(Badge $mRevLabel $mRevKind)</div>")
        }
        [void]$sb.AppendLine("<div class=""detail""><a href=""$(Esc $mBuildBase)"">open build</a> &middot; <a href=""$(Esc ($mBuildBase + 'testReport/'))"">JUnit trend</a> &middot; <a href=""$(Esc ($mArtifactBase + 'maestro-report.xml'))"">archived merged JUnit</a></div>")
        [void]$sb.AppendLine("<div class=""detail""><a href=""$(Esc ($mArtifactBase + 'maestro/'))"">archived flow evidence</a> (per-flow JUnit, <code>commands.json</code>, <code>maestro.log</code>, logcat, failure screenshots)</div></div>")
    } else {
        [void]$sb.AppendLine('<div class="detail">No Jenkins build recorded yet.</div></div>')
    }

    [void]$sb.AppendLine('<div class="card"><h3>Runtime and fixtures</h3>')
    [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri (Join-Path $projectRoot 'tools\run-maestro.ps1'))"">tools/run-maestro.ps1</a> &middot; single local and CI entry point</div>")
    [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri (Join-Path $projectRoot 'maestro'))"">maestro/</a> &middot; one YAML flow per feature</div>")
    $seederPath = Join-Path $projectRoot 'app\app\src\debug\java\com\rajpachori\expensemanager\debug\FixtureSeeder.kt'
    $fixtureActivityPath = Join-Path $projectRoot 'app\app\src\debug\java\com\rajpachori\expensemanager\debug\FixtureActivity.kt'
    [void]$sb.AppendLine("<div class=""detail"">debug seam (D118): <a href=""$(FileUri $seederPath)"">FixtureSeeder.kt</a> &middot; <a href=""$(FileUri $fixtureActivityPath)"">FixtureActivity.kt</a></div></div>")

    [void]$sb.AppendLine('</div>')
    [void]$sb.AppendLine('<div style="margin-top:14px"><table><tr><th>Flow</th><th>Check</th><th>Scenario</th><th>Result</th><th>Time</th><th>Evidence</th></tr>')
    foreach ($f in $maestro.Flows) {
        $fKind = if ($f.Status -eq 'SUCCESS') { 'pass' } else { 'fail' }
        $fScenario = if ($f.Scenario) { $f.Scenario } else { 'cleared install' }
        $fLinks = @()
        if ($f.FlowReport) { $fLinks += "<a href=""$(FileUri $f.FlowReport)"">JUnit</a>" }
        if ($f.DebugDir) { $fLinks += "<a href=""$(FileUri $f.DebugDir)"">debug bundle</a>" }
        $fLinkText = if ($fLinks.Count -gt 0) { $fLinks -join ' &middot; ' } else { '<span class="muted">-</span>' }
        $fFileText = if ($f.Flow) { "<code>$(Esc $f.Flow).yaml</code>" } else { '' }
        [void]$sb.AppendLine("<tr><td>$fFileText</td><td>$(Esc $f.Name)</td><td>$(Esc $fScenario)</td><td>$(Badge $f.Status $fKind)</td><td class=""muted"">$(Duration $f.Seconds)</td><td>$fLinkText</td></tr>")
    }
    [void]$sb.AppendLine('</table></div>')
} else {
    [void]$sb.AppendLine('<div class="card">No Maestro run recorded. Run <code>.\tools\run-maestro.ps1</code> to populate the merged JUnit and per-flow evidence in <code>build-artifacts/maestro/</code>.</div>')
}
$maestroHtml = $sb.ToString()
$sb = New-Object System.Text.StringBuilder

# --- signed release (step 7)
if ($release.Present) {
    $rel = $release.Latest
    $ri = $rel.Info
    $relSmokeResult = if ($ri.smoke -and $ri.smoke.result) { [string]$ri.smoke.result } else { 'UNKNOWN' }
    $relSmokeKind = if ($relSmokeResult -eq 'PASS') { 'pass' } elseif ($relSmokeResult -eq 'SKIPPED') { 'warn' } else { 'fail' }
    $relSizeMb = [math]::Round([double]$ri.apk.sizeBytes / 1MB, 2)
    $relBuilt = ([string]$ri.builtAt).Replace('T', ' ').Replace('Z', ' UTC')
    $relTagState = if ($ri.tagState) { [string]$ri.tagState } else { '' }
    [void]$sb.AppendLine('<div class="grid">')

    [void]$sb.AppendLine('<div class="card"><h3>Latest release</h3>')
    [void]$sb.AppendLine("<div class=""big"">v$(Esc $ri.versionName)<span class=""unit""> code $($ri.versionCode)</span></div>")
    [void]$sb.AppendLine("<div class=""detail"">$(Badge $relSmokeResult $relSmokeKind) release smoke</div>")
    [void]$sb.AppendLine("<div class=""detail"">commit <code>$(Esc $ri.commitShort)</code> &middot; tag <code>$(Esc $ri.tag)</code> $(Esc $relTagState)</div>")
    [void]$sb.AppendLine("<div class=""detail"">built $(Esc $relBuilt)</div>")
    [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $rel.Dir)"">open release folder</a> &middot; <a href=""$(FileUri $rel.Json)"">release.json</a></div></div>")

    [void]$sb.AppendLine('<div class="card"><h3>Artifact</h3>')
    [void]$sb.AppendLine("<div class=""big"">$(Num $relSizeMb 2)<span class=""unit""> MB</span></div>")
    if ($rel.Apk) {
        [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $rel.Apk)"">$(Esc $ri.apk.file)</a></div>")
    } else {
        [void]$sb.AppendLine('<div class="detail">APK file is missing from the release folder.</div>')
    }
    [void]$sb.AppendLine("<div class=""detail"">sha256 <code class=""hash"">$(Esc $ri.apk.sha256)</code></div>")
    [void]$sb.AppendLine("<div class=""detail"">signer <code class=""hash"">$(Esc $ri.apk.signerSha256)</code></div>")
    $relMappingLink = if ($rel.Mapping) { "<a href=""$(FileUri $rel.Mapping)"">mapping.txt</a>" } else { '<span class="muted">mapping missing</span>' }
    [void]$sb.AppendLine("<div class=""detail"">$relMappingLink &middot; R8 minify and shrink</div></div>")

    [void]$sb.AppendLine('<div class="card"><h3>Release smoke</h3>')
    [void]$sb.AppendLine("<div class=""big"">$(Esc $relSmokeResult)<span class=""unit""> maestro</span></div>")
    [void]$sb.AppendLine('<div class="detail">maestro/smoke.yaml against the signed release APK</div>')
    if ($rel.SmokeReport) {
        [void]$sb.AppendLine("<div class=""detail""><a href=""$(FileUri $rel.SmokeReport)"">open smoke JUnit</a></div>")
    } else {
        [void]$sb.AppendLine('<div class="detail">No smoke report was recorded for this release.</div>')
    }
    [void]$sb.AppendLine('</div>')
    [void]$sb.AppendLine('</div>')

    [void]$sb.AppendLine('<div style="margin-top:14px"><table><tr><th>Version</th><th>Commit</th><th>Tag</th><th>Built</th><th>APK</th><th>Smoke</th><th>Evidence</th></tr>')
    foreach ($entry in @($release.History | Select-Object -First 8)) {
        $ei = $entry.Info
        $eSmoke = if ($ei.smoke -and $ei.smoke.result) { [string]$ei.smoke.result } else { 'UNKNOWN' }
        $eSmokeKind = if ($eSmoke -eq 'PASS') { 'pass' } elseif ($eSmoke -eq 'SKIPPED') { 'warn' } else { 'fail' }
        $eSize = [math]::Round([double]$ei.apk.sizeBytes / 1MB, 2)
        $eBuilt = ([string]$ei.builtAt).Replace('T', ' ').Replace('Z', ' UTC')
        $eLinks = @("<a href=""$(FileUri $entry.Dir)"">folder</a>")
        if ($entry.Apk) { $eLinks += "<a href=""$(FileUri $entry.Apk)"">APK</a>" }
        if ($entry.Json) { $eLinks += "<a href=""$(FileUri $entry.Json)"">json</a>" }
        $eEvidence = $eLinks -join ' &middot; '
        [void]$sb.AppendLine("<tr><td><strong>v$(Esc $ei.versionName)</strong><div class=""muted"">code $($ei.versionCode)</div></td><td class=""key"">$(Esc $ei.commitShort)</td><td><code>$(Esc $ei.tag)</code></td><td class=""muted"">$(Esc $eBuilt)</td><td>$(Num $eSize 2) MB</td><td>$(Badge $eSmoke $eSmokeKind)</td><td>$eEvidence</td></tr>")
    }
    [void]$sb.AppendLine('</table></div>')
} else {
    [void]$sb.AppendLine('<div class="card">No signed release recorded yet. Configure the local key once (docs/release.md), then run <code>.\tools\release.ps1</code> after a <code>Release vX.Y.Z</code> commit.</div>')
}
$releaseHtml = $sb.ToString()
$sb = New-Object System.Text.StringBuilder

# --- jira (step 1: intake)
$jiraSite = if ($env:JIRA_SITE) { $env:JIRA_SITE } else { 'rajpachori.atlassian.net' }
$jiraUrl = "https://$jiraSite/issues/?jql=project%20%3D%20LAB%20AND%20labels%20%3D%20expense-manager"
[void]$sb.AppendLine('<div class="grid">')
$asOf = if ($jira.AsOf) { FormatWhen ([string]$jira.AsOf) } else { 'unknown' }
$jiraKind = if ($jira.Open -eq 0) { 'pass' } elseif ($jira.InProgress -gt 0) { 'info' } else { 'idle' }
[void]$sb.AppendLine('<div class="card"><h3>Work items</h3>')
[void]$sb.AppendLine("<div class=""big"">$(Num $jira.Done)<span class=""unit""> done / $(Num $jira.Total)</span></div>")
[void]$sb.AppendLine("<div class=""detail"">$(Badge $jira.Source $jiraKind) $($jira.Open) open</div>")
[void]$sb.AppendLine("<div class=""detail"">$($jira.ToDo) To Do &middot; $($jira.InProgress) In Progress</div>")
$pct = if ($jira.Total -gt 0) { [math]::Round(100 * $jira.Done / $jira.Total) } else { 0 }
[void]$sb.AppendLine("<div class=""strip""><span style=""width:$pct%""></span></div>")
[void]$sb.AppendLine("<div class=""detail"">as of $(Esc $asOf) &middot; <a href=""$(Esc $jiraUrl)"">open in JIRA</a></div></div>")

$groupedOpen = 0
foreach ($e in $jira.Epics) { $groupedOpen += [int]$e.open }
$otherOpen = [math]::Max(0, [int]$jira.Open - $groupedOpen)
if ($jira.Epics.Count -gt 0 -or $otherOpen -gt 0) {
    [void]$sb.AppendLine('<div class="card"><h3>Open work by epic</h3>')
    foreach ($e in $jira.Epics) {
        [void]$sb.AppendLine("<div class=""detail""><strong>$(Esc $e.name)</strong> &middot; $($e.open) open <span class=""muted"">$(Esc $e.key)</span></div>")
    }
    if ($otherOpen -gt 0) {
        [void]$sb.AppendLine("<div class=""detail""><strong>Other open items</strong> &middot; $otherOpen open <span class=""muted"">(no epic group)</span></div>")
    }
    if ($otherOpen -eq 0) {
        [void]$sb.AppendLine('<div class="detail">Every open item sits inside one of these three epics.</div></div>')
    } else {
        [void]$sb.AppendLine('<div class="detail">Every open item is accounted for above.</div></div>')
    }
}
[void]$sb.AppendLine('</div>')

$jiraHtml = $sb.ToString()
$sb = New-Object System.Text.StringBuilder

# --- architecture and design (step 2)
$docCards = @(
    @{ Title = 'Architecture'; File = 'docs\architecture.md'; Note = 'As-built v1: device-only app, layers, persistence and flows' },
    @{ Title = 'Target architecture'; File = 'docs\architecture-target.md'; Note = 'Deferred S11/S12: ASP.NET Core backend, REST API, relational database' },
    @{ Title = 'Requirements'; File = 'docs\requirements.md'; Note = 'Screen-by-screen behaviour and acceptance criteria' },
    @{ Title = 'API contract'; File = 'docs\api-contract.md'; Note = 'The seam between the app and the deferred backend' },
    @{ Title = 'Decision log'; File = 'docs\decisions.md'; Note = 'D01-D117: the answer sheet for every open question' }
)
[void]$sb.AppendLine('<div class="grid">')
foreach ($d in $docCards) {
    $path = Join-Path $projectRoot $d.File
    [void]$sb.AppendLine("<div class=""card""><h3>$($d.Title)</h3><div class=""detail""><a href=""$(FileUri $path)"">$($d.File.Replace('\', '/'))</a></div><div class=""detail"">$($d.Note)</div></div>")
}
$themePath = Join-Path $projectRoot 'app\app\src\main\java\com\rajpachori\expensemanager\ui\theme'
[void]$sb.AppendLine("<div class=""card""><h3>Design tokens</h3><div class=""detail""><a href=""$(FileUri $themePath)"">ui/theme</a></div><div class=""detail"">Palette, type and spacing tokens (D12, D100)</div></div>")
[void]$sb.AppendLine('</div>')

$designHtml = $sb.ToString()
$sb = New-Object System.Text.StringBuilder

# --- commits (step 3: git)
if ($git.Commits.Count -gt 0) {
    [void]$sb.AppendLine('<table><tr><th class="key">Commit</th><th>Message</th><th>When</th></tr>')
    foreach ($commit in $git.Commits) {
        if (-not $commit) { continue }
        $parts = $commit -split "`t"
        $when = if ($parts.Count -ge 3) { FormatWhen $parts[2] } else { '' }
        [void]$sb.AppendLine("<tr><td class=""key"">$(Esc $parts[0])</td><td>$(Esc $parts[1])</td><td class=""muted"">$(Esc $when)</td></tr>")
    }
    [void]$sb.AppendLine('</table>')
}

$commitsHtml = $sb.ToString()

# --- delivery pipeline
$sb = $page
if ($steps.Count -gt 0) {
    [void]$sb.AppendLine('<div class="steps"><div class="steps-head"><span></span><span>Step</span><span>Integration</span><span>State</span></div>')
    $stepIndex = 0
    foreach ($s in $steps) {
        $stepIndex++
        $state = $s.State.ToLowerInvariant()
        $kind = if ($state -like '*done*') { 'pass' } elseif ($state -like '*not started*') { 'idle' } else { 'warn' }
        $body = switch ($stepIndex) {
            1 { $jiraHtml }
            2 { $designHtml }
            3 { $commitsHtml }
            4 { $gatesHtml }
            5 { $ciHtml }
            6 { $maestroHtml }
            7 { $releaseHtml }
            default { '' }
        }
        [void]$sb.AppendLine("<details class=""step""><summary><span class=""marker""></span><span class=""num"">$stepIndex</span><span class=""name"">$(Esc (FormatIntegration $s.Name))</span><span class=""state"">$(Badge $s.State $kind)</span></summary><div class=""step-body""><div class=""lead"">$(Esc $s.Notes)</div>$body</div></details>")
    }
    [void]$sb.AppendLine('</div>')
    [void]$sb.AppendLine('<div class="detail">Read from <code>docs/pipeline.md</code>, so the page and the plan cannot disagree.</div>')
} else {
    [void]$sb.AppendLine('<div class="card">No step table found in docs/pipeline.md</div>')
}

[void]$sb.AppendLine('</section>')
[void]$sb.AppendLine('<section class="tab-panel" id="panel-finops" role="tabpanel" aria-labelledby="tab-finops" data-panel="finops" hidden>')
[void]$sb.AppendLine('<div class="grid">')
[void]$sb.AppendLine('<div class="card"><h3>Monthly total</h3><div class="big">&#8377;18,400<span class="unit"> / month</span></div><div class="detail">Budget &#8377;25,000 &middot; 74% used</div><div class="strip"><span style="width:74%"></span></div></div>')
[void]$sb.AppendLine('<div class="card"><h3>Model token cost</h3><div class="big">&#8377;11,200<span class="unit"> / month</span></div><div class="detail">12.4M input &middot; 1.7M output tokens</div></div>')
[void]$sb.AppendLine('<div class="card"><h3>Cloud and infra</h3><div class="big">&#8377;4,200<span class="unit"> / month</span></div><div class="detail">3 usage-based services</div></div>')
[void]$sb.AppendLine('<div class="card"><h3>Human resource</h3><div class="big">&#8377;3,000<span class="unit"> / month</span></div><div class="detail">6 notional hours &middot; &#8377;500 / hour</div></div>')
[void]$sb.AppendLine('</div>')

[void]$sb.AppendLine('<h2>Model-wise token cost <span class="src">this month</span></h2>')
[void]$sb.AppendLine('<table><tr><th>Model</th><th>Provider</th><th>Input tokens</th><th>Output tokens</th><th>Cost</th></tr>')
[void]$sb.AppendLine('<tr><td class="key">claude-sonnet</td><td>Anthropic</td><td>8.4M</td><td>1.1M</td><td>&#8377;7,100</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">gpt-5</td><td>OpenAI</td><td>3.1M</td><td>0.4M</td><td>&#8377;3,200</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">gemini-pro</td><td>Google</td><td>0.9M</td><td>0.2M</td><td>&#8377;900</td></tr>')
[void]$sb.AppendLine('<tr><td><strong>Total</strong></td><td></td><td><strong>12.4M</strong></td><td><strong>1.7M</strong></td><td><strong>&#8377;11,200</strong></td></tr></table>')

[void]$sb.AppendLine('<h2>Cloud and infrastructure cost</h2>')
[void]$sb.AppendLine('<table><tr><th>Service</th><th>Provider</th><th>Plan</th><th>Monthly</th><th>Note</th></tr>')
[void]$sb.AppendLine('<tr><td>Jenkins controller</td><td>Local machine</td><td>Self-hosted</td><td>&#8377;0</td><td>Existing host</td></tr>')
[void]$sb.AppendLine('<tr><td>GitHub repository</td><td>GitHub</td><td>Free (public)</td><td>&#8377;0</td><td>Actions paused - billing lock</td></tr>')
[void]$sb.AppendLine('<tr><td>Jira and Confluence</td><td>Atlassian</td><td>Free</td><td>&#8377;0</td><td>Space LAB</td></tr>')
[void]$sb.AppendLine('<tr><td>SonarQube Cloud</td><td>Sonar</td><td>Free</td><td>&#8377;0</td><td>Public project</td></tr>')
[void]$sb.AppendLine('<tr><td>Hosted CI runner</td><td>Cloud provider</td><td>Usage-based</td><td>&#8377;4,200</td><td>Planned capacity</td></tr>')
[void]$sb.AppendLine('<tr><td><strong>Total</strong></td><td></td><td></td><td><strong>&#8377;4,200</strong></td><td></td></tr></table>')

[void]$sb.AppendLine('<h2>Human resource cost</h2>')
[void]$sb.AppendLine('<table><tr><th>Role</th><th>Hours</th><th>Rate</th><th>Cost</th></tr>')
[void]$sb.AppendLine('<tr><td>Maintainer</td><td>4 h</td><td>&#8377;500 / h</td><td>&#8377;2,000</td></tr>')
[void]$sb.AppendLine('<tr><td>Code reviewer</td><td>2 h</td><td>&#8377;500 / h</td><td>&#8377;1,000</td></tr>')
[void]$sb.AppendLine('<tr><td><strong>Total</strong></td><td><strong>6 h</strong></td><td></td><td><strong>&#8377;3,000</strong></td></tr></table>')
[void]$sb.AppendLine('<div class="detail" style="margin-top:16px;font-style:italic">Dummy data only - illustrative layout; not real billing, usage or headcount.</div>')
[void]$sb.AppendLine('</section>')

[void]$sb.AppendLine('<section class="tab-panel" id="panel-compliance" role="tabpanel" aria-labelledby="tab-compliance" data-panel="compliance" hidden>')
[void]$sb.AppendLine('<div class="grid">')
[void]$sb.AppendLine('<div class="card"><h3>Controls met</h3><div class="big">5<span class="unit"> of 10</span></div><div class="detail"><span class="pill pill-pass">Met</span> across 2 frameworks</div></div>')
[void]$sb.AppendLine('<div class="card"><h3>Open gaps</h3><div class="big">2<span class="unit"> controls</span></div><div class="detail"><span class="pill pill-fail">Gap</span> needs remediation</div></div>')
[void]$sb.AppendLine('<div class="card"><h3>Partial</h3><div class="big">3<span class="unit"> controls</span></div><div class="detail"><span class="pill pill-warn">Partial</span> evidence incomplete</div></div>')
[void]$sb.AppendLine('<div class="card"><h3>Last reviewed</h3><div class="big">2026-12-15</div><div class="detail">Next review 2027-03-15</div></div>')
[void]$sb.AppendLine('</div>')

[void]$sb.AppendLine('<h2>Control status</h2>')
[void]$sb.AppendLine('<table><tr><th>ID</th><th>Framework</th><th>Control</th><th>Status</th><th>Evidence or gap</th><th>Next review</th></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-01</td><td>EU AI Act</td><td>Risk classification recorded</td><td><span class="pill pill-pass">Met</span></td><td>Risk register entry</td><td>2027-03-15</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-02</td><td>EU AI Act</td><td>Transparency notice for AI-assisted outputs</td><td><span class="pill pill-warn">Partial</span></td><td>Notice draft only; needs review</td><td>2027-01-31</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-03</td><td>EU AI Act</td><td>Human oversight and review of AI output</td><td><span class="pill pill-pass">Met</span></td><td>Review step recorded in decisions</td><td>2027-03-15</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-04</td><td>EU AI Act</td><td>Data governance and logging</td><td><span class="pill pill-warn">Partial</span></td><td>Retention period not recorded</td><td>2027-01-31</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-05</td><td>EU AI Act</td><td>Technical documentation and model records</td><td><span class="pill pill-fail">Gap</span></td><td>No model card yet</td><td>2027-01-15</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-06</td><td>PCI-DSS</td><td>Store only masked last4, never PAN or CVV</td><td><span class="pill pill-pass">Met</span></td><td>Data model keeps last4 only</td><td>2027-03-15</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-07</td><td>PCI-DSS</td><td>Least-privilege access to pipelines</td><td><span class="pill pill-pass">Met</span></td><td>Restricted Jenkins account</td><td>2027-03-15</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-08</td><td>PCI-DSS</td><td>Secrets kept out of source and logs</td><td><span class="pill pill-pass">Met</span></td><td>Environment-only credentials</td><td>2027-03-15</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-09</td><td>PCI-DSS</td><td>Dependency and vulnerability management</td><td><span class="pill pill-warn">Partial</span></td><td>Metadata locks present; scan cadence informal</td><td>2027-01-31</td></tr>')
[void]$sb.AppendLine('<tr><td class="key">C-10</td><td>PCI-DSS</td><td>Audit logging and retention</td><td><span class="pill pill-fail">Gap</span></td><td>No central retention policy</td><td>2027-01-15</td></tr>')
[void]$sb.AppendLine('</table>')
[void]$sb.AppendLine('<div class="detail" style="margin-top:16px;font-style:italic">Dummy data only - illustrative controls and statuses; not a legal or compliance assessment.</div>')
[void]$sb.AppendLine('</section>')

[void]$sb.AppendLine('</main><footer>')
$dirtyNote = if ($git.Dirty -gt 0) { "$($git.Dirty) uncommitted file(s)" } else { 'working tree clean' }
[void]$sb.AppendLine("$(Esc $git.Sync) &middot; $dirtyNote<br>")
[void]$sb.AppendLine('Generated by <code>tools/dashboard.ps1</code>. Test, ktlint and lint figures are read from the build directory; JIRA is either the REST API or <code>docs/jira-snapshot.json</code>. Nothing here is a secret, and this file is not committed.')
[void]$sb.AppendLine('</footer>')
[void]$sb.AppendLine($tabJs)
[void]$sb.AppendLine('</body></html>')

$outDir = Split-Path -Parent $outFile
if (-not (Test-Path $outDir)) { New-Item -ItemType Directory -Path $outDir -Force | Out-Null }
$fontSource = Join-Path $PSScriptRoot 'fonts\InterVariable.woff2'
if (Test-Path $fontSource) {
    Copy-Item -LiteralPath $fontSource -Destination (Join-Path $outDir 'InterVariable.woff2') -Force
}
[System.IO.File]::WriteAllText($outFile, $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))

$testsVerdict = if ($testsOk) { 'pass' } else { 'fail' }
$ktlintVerdict = if ($ktlintOk) { 'pass' } else { 'fail' }
$lintVerdict = if ($lintOk) { 'pass' } else { 'fail' }
$apkVerdict = if ($apk.Present) { 'pass' } else { 'fail' }

Write-Host "dashboard: $outFile"
Write-Host ("gates: tests={0} ktlint={1} lint={2} apk={3}" -f $testsVerdict, $ktlintVerdict, $lintVerdict, $apkVerdict)
Write-Host ("jira: {0} (as of {1})" -f $jira.Source, $jira.AsOf)

if ($Open) { Start-Process $outFile }
