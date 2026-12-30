#Requires -Version 7
# Runs every test file in its own pwsh process, in parallel, and prints one summary table.
# Invoke-CleanRun.Tests.ps1 is never included by default: it makes paid LLM calls.
param(
    [switch]$Fast,
    [string[]]$Path,
    [int]$ThrottleLimit = [math]::Max(2, [int]([Environment]::ProcessorCount / 2))
)

$ErrorActionPreference = 'Stop'
$pesterMinimumVersion = '5.5.0'
$paidTestFile = 'Invoke-CleanRun.Tests.ps1'

function Get-DefaultTestFiles {
    Get-ChildItem -Path $PSScriptRoot -Filter '*.Tests.ps1' -File | Where-Object Name -ne $paidTestFile | Select-Object -ExpandProperty FullName
}

$testFiles = @(if ($Path) { $Path | ForEach-Object { (Resolve-Path $_).Path } } else { Get-DefaultTestFiles })
if ($testFiles.Count -eq 0) { throw 'No test files found.' }
if ($testFiles | Where-Object { (Split-Path $_ -Leaf) -eq $paidTestFile }) {
    throw "$paidTestFile makes paid LLM calls and cannot be run through this runner."
}

$splitThresholdBytes = 30KB

# Large files run one top-level Describe per process, selected by line number (names can share prefixes,
# lines cannot overlap). Splitting finer costs more in process start-up than it gains: see the task report.
function Get-WorkItems {
    param([string[]]$Files)
    foreach ($file in $Files) {
        $describeLines = @(Select-String -Path $file -Pattern '^Describe\s' | Select-Object -ExpandProperty LineNumber)
        if ((Get-Item $file).Length -gt $splitThresholdBytes -and $describeLines.Count -gt 1) {
            foreach ($line in $describeLines) { [pscustomobject]@{ File = $file; Line = $line } }
        }
        else { [pscustomobject]@{ File = $file; Line = 0 } }
    }
}
$workItems = @(Get-WorkItems $testFiles)
$pwshPath = (Get-Process -Id $PID).Path
$watch = [Diagnostics.Stopwatch]::StartNew()

$rawResults = $workItems | ForEach-Object -ThrottleLimit $ThrottleLimit -Parallel {
    $file = $_.File
    $lineFilter = $_.Line
    $fastOnly = $using:Fast
    $pesterVersion = $using:pesterMinimumVersion
    $pwsh = $using:pwshPath
    $fileWatch = [Diagnostics.Stopwatch]::StartNew()

    # Own TEMP per process: tests that count or create scratch folders cannot see other files' folders.
    $isolatedTemp = Join-Path ([IO.Path]::GetTempPath()) "pester-run-$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Path $isolatedTemp | Out-Null
    $summaryFile = Join-Path $isolatedTemp 'summary.json'

    $command = @"
Import-Module Pester -MinimumVersion $pesterVersion
`$configuration = New-PesterConfiguration
`$configuration.Run.Path = '$($file.Replace("'", "''"))'
`$configuration.Run.PassThru = `$true
`$configuration.Output.Verbosity = 'None'
$(if ($lineFilter) { "`$configuration.Filter.Line = '$($file.Replace("'", "''")):$lineFilter'" })
$(if ($fastOnly) { "`$configuration.Filter.ExcludeTag = 'Slow'" })
`$run = Invoke-Pester -Configuration `$configuration
`$failed = @(`$run.Tests | Where-Object Result -eq 'Failed' | ForEach-Object { `$_.ExpandedPath })
[pscustomobject]@{ Passed = `$run.PassedCount; Failed = `$run.FailedCount; Skipped = `$run.SkippedCount; FailedTests = `$failed; ContainerFailed = `$run.FailedContainersCount -gt 0 } |
    ConvertTo-Json -Compress | Set-Content -Path '$($summaryFile.Replace("'", "''"))'
"@

    $startInfo = [Diagnostics.ProcessStartInfo]::new($pwsh)
    foreach ($argument in '-NoProfile', '-NonInteractive', '-Command', $command) { $startInfo.ArgumentList.Add($argument) }
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $startInfo.UseShellExecute = $false
    $startInfo.Environment['TEMP'] = $isolatedTemp
    $startInfo.Environment['TMP'] = $isolatedTemp
    # Every git command otherwise spawns a detached "git maintenance" process; on this Windows setup
    # each extra process costs seconds, which made the git-heavy files ~3x slower.
    $gitSettings = [ordered]@{ 'maintenance.auto' = 'false'; 'gc.auto' = '0' }
    $startInfo.Environment['GIT_CONFIG_COUNT'] = "$($gitSettings.Count)"
    $index = 0
    foreach ($key in $gitSettings.Keys) {
        $startInfo.Environment["GIT_CONFIG_KEY_$index"] = $key
        $startInfo.Environment["GIT_CONFIG_VALUE_$index"] = $gitSettings[$key]
        $index++
    }
    $process = [Diagnostics.Process]::Start($startInfo)
    $errorReader = $process.StandardError.ReadToEndAsync()
    $output = $process.StandardOutput.ReadToEnd() + $errorReader.GetAwaiter().GetResult()
    $process.WaitForExit()
    $summary = if (Test-Path $summaryFile) { Get-Content $summaryFile -Raw | ConvertFrom-Json }
    Remove-Item $isolatedTemp -Recurse -Force -ErrorAction SilentlyContinue

    $crashed = -not $summary
    [pscustomobject]@{
        File        = Split-Path $file -Leaf
        Passed      = if ($summary) { $summary.Passed } else { 0 }
        Failed      = if ($summary) { $summary.Failed } else { 0 }
        Skipped     = if ($summary) { $summary.Skipped } else { 0 }
        FailedTests = @(if ($summary) { $summary.FailedTests })
        Ok          = (-not $crashed) -and $summary.Failed -eq 0 -and -not $summary.ContainerFailed
        Seconds     = [math]::Round($fileWatch.Elapsed.TotalSeconds, 1)
        Output      = if ($crashed -or $summary.ContainerFailed) { $output } else { '' }
    }
}

$watch.Stop()
$results = @($rawResults | Group-Object File | ForEach-Object {
    [pscustomobject]@{
        File        = $_.Name
        Passed      = ($_.Group | Measure-Object Passed -Sum).Sum
        Failed      = ($_.Group | Measure-Object Failed -Sum).Sum
        Skipped     = ($_.Group | Measure-Object Skipped -Sum).Sum
        FailedTests = @($_.Group | ForEach-Object { $_.FailedTests })
        Ok          = -not ($_.Group | Where-Object { -not $_.Ok })
        Seconds     = ($_.Group | Measure-Object Seconds -Maximum).Maximum
        Output      = ($_.Group.Output -join "`n").Trim()
    }
})
$results | Sort-Object Seconds -Descending |
    Select-Object @{ n = 'File'; e = { $_.File } }, Passed, Failed, Skipped, @{ n = 'Seconds'; e = { $_.Seconds } }, @{ n = 'Result'; e = { if ($_.Ok) { 'PASS' } else { 'FAIL' } } } |
    Format-Table -AutoSize | Out-String | Write-Host

foreach ($result in $results | Where-Object { -not $_.Ok }) {
    Write-Host "FAILED: $($result.File)" -ForegroundColor Red
    foreach ($name in $result.FailedTests) { Write-Host "  - $name" }
    if ($result.Output) { Write-Host $result.Output }
}

$totalPassed = ($results | Measure-Object Passed -Sum).Sum
$totalFailed = ($results | Measure-Object Failed -Sum).Sum
$failedFiles = @($results | Where-Object { -not $_.Ok }).Count
$mode = if ($Fast) { 'fast' } else { 'full' }
Write-Host ("{0} run: {1} passed, {2} failed, {3} failing file(s), {4:N0}s wall time" -f $mode, $totalPassed, $totalFailed, $failedFiles, $watch.Elapsed.TotalSeconds)

exit $(if ($failedFiles -gt 0) { 1 } else { 0 })
