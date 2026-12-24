param(
    [Parameter(Mandatory = $true)][string]$Project,
    [Parameter(Mandatory = $true)][ValidateRange(0, 5)][int]$Step,
    [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][string]$Framework,
    [string]$ChecksDir,
    [ValidateRange(0, 3)][int]$SelfReview,
    [ValidateRange(0, 4)][int]$RedoStep,
    [ValidateRange(0, 2147483647)][long]$Tokens,
    [ValidateNotNullOrEmpty()][string]$Cost
)

$ErrorActionPreference = 'Stop'
if ($Step -eq 5 -and -not $PSBoundParameters.ContainsKey('RedoStep')) {
    throw 'Step 5 requires -RedoStep 0..4: specify the step you redid.'
}
if ($Step -ne 5 -and $PSBoundParameters.ContainsKey('RedoStep')) {
    throw '-RedoStep is only valid with -Step 5.'
}
$effectiveStep = if ($Step -eq 5) { $RedoStep } else { $Step }
$projectPath = (Resolve-Path -LiteralPath $Project).Path.TrimEnd('\', '/')
if (-not (Test-Path (Join-Path $projectPath 'pom.xml'))) { throw 'Project must contain pom.xml.' }
if (-not $ChecksDir) {
    $facilitatorChecks = Join-Path $PSScriptRoot '..\facilitator\checks'
    $ChecksDir = if (Test-Path $facilitatorChecks) { $facilitatorChecks } else { Join-Path $PSScriptRoot 'scoring\checks' }
}
$ChecksDir = (Resolve-Path -LiteralPath $ChecksDir).Path
$baseline = Get-Content (Join-Path $PSScriptRoot 'scoring\baseline.json') -Raw | ConvertFrom-Json

function Set-Java21 {
    if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'release')) -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
        $release = Get-Content (Join-Path $env:JAVA_HOME 'release') -Raw
        if ($release -match 'JAVA_VERSION="21(\.|"|\+)') { return }
    }
    $jdk = Get-ChildItem 'C:\Program Files\Java\jdk-21*' -Directory -ErrorAction SilentlyContinue | Where-Object { Test-Path (Join-Path $_.FullName 'bin\javac.exe') } |
        Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw 'JDK 21 not found. Set JAVA_HOME to a JDK 21 installation.' }
    $env:JAVA_HOME = $jdk.FullName
}

function Invoke-Maven([string[]]$Arguments, [string]$Label) {
    Write-Host "Running $Label..."
    $log = Join-Path $work "$Label.log"
    Push-Location $work
    try {
        $previousPreference = $ErrorActionPreference
        $ErrorActionPreference = 'Continue'
        & mvn.cmd -B -ntp @Arguments *> $log
        $result = $LASTEXITCODE
        $ErrorActionPreference = $previousPreference
        if ($result -ne 0) {
            Write-Host "$Label exited $result; last output:"
            Get-Content $log -Tail 12 | ForEach-Object { Write-Host $_ }
        }
        return $result
    } finally { $ErrorActionPreference = 'Stop'; Pop-Location }
}

function Clear-Reports {
    $reports = Join-Path $work 'target\surefire-reports'
    if (Test-Path $reports) { Remove-Item $reports -Recurse -Force }
}

function Read-TestReports {
    $reports = @(Get-ChildItem (Join-Path $work 'target\surefire-reports\TEST-*.xml') -ErrorAction SilentlyContinue)
    foreach ($report in $reports) {
        [xml]$xml = Get-Content $report.FullName -Raw
        $suite = $xml.testsuite
        [pscustomobject]@{
            Name = [string]$suite.name
            Total = [int]$suite.tests
            Failed = [int]$suite.failures + [int]$suite.errors + [int]$suite.skipped
        }
    }
}

function Compare-Violations($Current, $Frozen) {
    $counts = @{}
    foreach ($item in @($Frozen)) { if ($null -ne $item) { $key = [string]$item; $counts[$key] = 1 + $counts[$key] } }
    $new = @()
    foreach ($item in @($Current)) {
        $key = [string]$item
        if ($counts[$key] -gt 0) { $counts[$key]-- } else { $new += $key }
    }
    return ,$new
}

function Get-FormatViolations {
    $source = Join-Path $work 'src\main\java'
    foreach ($file in Get-ChildItem $source -Filter '*.java' -Recurse -File) {
        $relative = $file.FullName.Substring($work.Length + 1).Replace('\', '/')
        foreach ($line in [IO.File]::ReadLines($file.FullName)) {
            if ($line -match '\t|[ \t]+$') { "$relative|$($line.Trim())" }
        }
    }
}

function Get-PmdViolations {
    [xml]$xml = Get-Content (Join-Path $work 'target\pmd.xml') -Raw
    if ($xml.SelectNodes("//*[local-name()='error' or local-name()='configerror' or local-name()='processingError']").Count -gt 0) {
        throw 'PMD reported analysis errors.'
    }
    foreach ($file in @($xml.pmd.file)) {
        if (-not $file) { continue }
        $relative = ([string]$file.name).Substring($work.Length + 1).Replace('\', '/')
        foreach ($violation in @($file.violation)) {
            "$relative|$($violation.rule)|$(([string]$violation.'#text').Trim())"
        }
    }
}

function Get-CrapViolations {
    [xml]$xml = Get-Content (Join-Path $work 'target\site\jacoco\jacoco.xml') -Raw
    foreach ($package in @($xml.report.package)) {
        foreach ($class in @($package.class)) {
            foreach ($method in @($class.method)) {
                $complexity = @($method.counter | Where-Object type -eq 'COMPLEXITY')[0]
                $instructions = @($method.counter | Where-Object type -eq 'INSTRUCTION')[0]
                if (-not $complexity -or -not $instructions) { continue }
                $c = [int]$complexity.missed + [int]$complexity.covered
                $total = [int]$instructions.missed + [int]$instructions.covered
                if ($total -eq 0) { continue }
                $score = $c * $c * [Math]::Pow(([double]$instructions.missed / $total), 3) + $c
                if ($score -gt 30) { "$($class.name)|$($method.name)|$($method.desc)" }
            }
        }
    }
}

function Add-ArchitectureDependency {
    $pomPath = Join-Path $work 'pom.xml'
    [xml]$pom = Get-Content $pomPath -Raw
    $ns = $pom.DocumentElement.NamespaceURI
    $dependency = $pom.CreateElement('dependency', $ns)
    foreach ($pair in @(@('groupId','com.tngtech.archunit'), @('artifactId','archunit'), @('version','1.4.1'), @('scope','test'))) {
        $element = $pom.CreateElement($pair[0], $ns); $element.InnerText = $pair[1]; [void]$dependency.AppendChild($element)
    }
    [void]$pom.project.dependencies.AppendChild($dependency)
    $pom.Save($pomPath)
    $target = Join-Path $work 'src\test\java\com\example\library\ScoringArchitectureTest.java'
    if (Test-Path $target) { throw "Scoring test would overwrite $target" }
    Copy-Item (Join-Path $PSScriptRoot 'scoring\ScoringArchitectureTest.java') $target
}

$oldJava = $env:JAVA_HOME
$oldMavenOpts = $env:MAVEN_OPTS
$work = Join-Path $env:TEMP ('workshop-score-' + [guid]::NewGuid().ToString('N'))
try {
    Set-Java21
    if (-not $env:MAVEN_OPTS) { $env:MAVEN_OPTS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT' }
    if (-not (Get-Command mvn.cmd -ErrorAction SilentlyContinue)) { throw 'Maven (mvn.cmd) is not on PATH.' }
    New-Item -ItemType Directory -Path $work | Out-Null
    & robocopy $projectPath $work /E /XD .git target /XJ /NFL /NDL /NJH /NJS /NP | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Could not copy project (robocopy exit $LASTEXITCODE)." }

    $quality = [ordered]@{}
    $current = [ordered]@{}
    $current.Format = @(Get-FormatViolations)
    $quality.Format = Compare-Violations $current.Format $baseline.Format

    Clear-Reports
    $testExit = Invoke-Maven @('org.jacoco:jacoco-maven-plugin:0.8.13:prepare-agent', 'test', 'org.jacoco:jacoco-maven-plugin:0.8.13:report', '-Dmaven.test.failure.ignore=true') 'tests'
    $tests = @(Read-TestReports)
    $testTotal = ($tests | Measure-Object Total -Sum).Sum
    $testFailed = ($tests | Measure-Object Failed -Sum).Sum
    $quality.Tests = if ($testExit -eq 0 -and $testTotal -gt 0) { "$($testTotal - $testFailed)/$testTotal passed" } else { 'UNAVAILABLE (Maven failed or no tests ran)' }
    $jacoco = Join-Path $work 'target\site\jacoco\jacoco.xml'
    if ($testExit -eq 0 -and $testTotal -gt 0 -and (Test-Path $jacoco)) {
        $current.CRAP = @(Get-CrapViolations)
        $quality.CRAP = Compare-Violations $current.CRAP $baseline.CRAP
    } else { $quality.CRAP = $null }

    $pmdExit = Invoke-Maven @('org.apache.maven.plugins:maven-pmd-plugin:3.26.0:pmd') 'pmd'
    if ($pmdExit -eq 0 -and (Test-Path (Join-Path $work 'target\pmd.xml'))) {
        try {
            $current.PMD = @(Get-PmdViolations)
            $quality.PMD = Compare-Violations $current.PMD $baseline.PMD
        } catch { Write-Host "PMD unavailable: $_"; $quality.PMD = $null }
    } else { $quality.PMD = $null }

    Add-ArchitectureDependency
    Clear-Reports
    $archExit = Invoke-Maven @('test', '-Dtest=ScoringArchitectureTest') 'archunit'
    $archReport = Join-Path $work 'target\scoring-architecture.txt'
    if ($archExit -eq 0 -and (Test-Path $archReport)) {
        $current.ArchUnit = @(Get-Content $archReport)
        $quality.ArchUnit = Compare-Violations $current.ArchUnit $baseline.ArchUnit
    } else { $quality.ArchUnit = $null }

    $suites = @(@{ Step=0; File='HiddenChecksTest.java' })
    if ($effectiveStep -ge 1) { $suites += @{ Step=1; File='HiddenChecksStep1Test.java' } }
    if ($effectiveStep -ge 2) { $suites += @{ Step=2; File='HiddenChecksPart2Test.java' } }
    if ($effectiveStep -ge 3) { $suites += @{ Step=3; File='HiddenChecksPart3Test.java' } }
    foreach ($suite in $suites) {
        $source = Join-Path $ChecksDir $suite.File
        if (-not (Test-Path $source) -and $suite.Step -eq 1) { $source = Join-Path $ChecksDir '..\step1\HiddenChecksStep1Test.java' }
        if (-not (Test-Path $source)) { throw "Missing check file: $source" }
        $packageLine = Select-String -Path $source -Pattern '^\s*package\s+([\w.]+)\s*;' | Select-Object -First 1
        if (-not $packageLine) { throw "Missing Java package declaration: $source" }
        $folder = Join-Path $work ('src\test\java\' + $packageLine.Matches[0].Groups[1].Value.Replace('.', '\'))
        New-Item -ItemType Directory -Path $folder -Force | Out-Null
        $destination = Join-Path $folder $suite.File
        if (Test-Path $destination) { throw "Scoring check would overwrite $destination" }
        Copy-Item $source $destination
        $suite.Class = [IO.Path]::GetFileNameWithoutExtension($suite.File)
        $suite.HasRegression = [bool](Select-String -Path $source -Pattern '@Tag\s*\(\s*"regression"\s*\)')
        $suite.Results = @{}
    }
    $testNames = ($suites | ForEach-Object { $_.Class }) -join ','
    foreach ($group in @('new-behaviour', 'regression')) {
        Clear-Reports
        $arguments = @('test', "-Dtest=$testNames", "-Dgroups=$group", '-DfailIfNoTests=false', '-Dsurefire.failIfNoSpecifiedTests=false', '-Dmaven.test.failure.ignore=true')
        if ($effectiveStep -ge 2) { $arguments += '-DexcludedGroups=superseded-by-part2' }
        $exit = Invoke-Maven $arguments "hidden-$group"
        $reports = @(Read-TestReports)
        foreach ($suite in $suites) {
            $matching = @($reports | Where-Object { $_.Name -eq $suite.Class -or $_.Name.EndsWith('.' + $suite.Class) })
            if ($exit -ne 0) { $suite.Results[$group] = 'UNAVAILABLE' }
            elseif ($matching.Count -eq 0 -and ($group -eq 'new-behaviour' -or $suite.HasRegression)) { $suite.Results[$group] = 'UNAVAILABLE (no tests ran)' }
            elseif ($matching.Count -eq 0) { $suite.Results[$group] = '0/0' }
            else {
                $total = ($matching | Measure-Object Total -Sum).Sum
                $failed = ($matching | Measure-Object Failed -Sum).Sum
                if ($total -eq 0 -and ($group -eq 'new-behaviour' -or $suite.HasRegression)) { $suite.Results[$group] = 'UNAVAILABLE (no tests ran)' }
                else { $suite.Results[$group] = "$($total - $failed)/$total" }
            }
        }
    }

    $correct = 'PASS'
    foreach ($suite in $suites) {
        foreach ($group in @('new-behaviour', 'regression')) {
            $result = $suite.Results[$group]
            if ($result -match '^UNAVAILABLE') { $correct = 'UNAVAILABLE' }
            elseif ($result -match '^(\d+)/(\d+)$' -and [int]$Matches[1] -ne [int]$Matches[2] -and $correct -ne 'UNAVAILABLE') { $correct = 'FAIL' }
        }
    }
    $correctDescription = if ($effectiveStep -ge 4) { "$correct (earlier steps' checks only; step 4 is review-only, not assessed by the script)" } else { "$correct (all applicable hidden checks)" }
    $tokensText = if ($PSBoundParameters.ContainsKey('Tokens')) { "$Tokens tokens" } else { 'tokens not provided' }
    $costText = if ($PSBoundParameters.ContainsKey('Cost')) { $Cost } else { 'cost not provided' }
    $summary = @(
        [pscustomobject]@{ Score='Correct'; Result=$correctDescription }
        [pscustomobject]@{ Score='Quality'; Result="Tests: $($quality.Tests); see new violations below" }
        [pscustomobject]@{ Score='Process'; Result=$(if ($PSBoundParameters.ContainsKey('SelfReview')) { "$SelfReview/3" } else { 'not provided' }) }
        [pscustomobject]@{ Score='Cost'; Result="$tokensText; $costText" }
    )
    Write-Host "`nFramework: $Framework | Step: $Step$(if ($Step -eq 5) { " (redo $RedoStep)" })"
    $summary | Format-Table -AutoSize | Out-Host
    Write-Host 'Correct (passed/executed; all earlier applicable steps must pass):'
    foreach ($suite in $suites) { Write-Host "  Step $($suite.Step): new $($suite.Results['new-behaviour']); regression $($suite.Results['regression'])" }
    if ($effectiveStep -ge 4) { Write-Host '  Step 4 is review: findings and checks require human review; no hidden checks.' }
    Write-Host 'Quality (new violations against ex-start):'
    foreach ($name in @('Format', 'Tests', 'ArchUnit', 'PMD', 'CRAP')) {
        $value = $quality[$name]
        if ($name -eq 'Tests') { Write-Host "  $name`: $value" }
        elseif ($null -eq $value) { Write-Host "  $name`: UNAVAILABLE" }
        else {
            Write-Host "  $name`: $(@($value).Count) new"
            foreach ($violation in $value) { Write-Host "    $violation" }
        }
    }
    Write-Host 'Process rubric (self-review 0-3):'
    Write-Host '  0: no evidence; 1: some practices; 2: most practices; 3: all practices with evidence.'
    Write-Host '  Explicit requirements/assumptions; plan reflects real code; verifiable steps; test-backed claims; review findings examined; focused diff.'
    $process = if ($PSBoundParameters.ContainsKey('SelfReview')) { "$SelfReview/3" } else { 'not provided' }
    Write-Host "  Self score: $process"
    if (-not ($PSBoundParameters.ContainsKey('Tokens') -and $PSBoundParameters.ContainsKey('Cost'))) {
        Write-Host 'Cost: the script cannot read it. Pass -Tokens and -Cost from your tool (both optional):'
        Write-Host '  OpenCode: opencode session list (find the session ID), then opencode session export <id>.'
        Write-Host '    -Tokens = info.tokens input + output + reasoning + cache read + cache write; -Cost = info.cost in USD, e.g. "0.897 USD".'
        Write-Host '  GitHub Copilot CLI: /usage in that session.'
        Write-Host '    -Tokens = the up-arrow (input) + down-arrow (output) tokens; -Cost = its AI credits, e.g. "12.3 AI credits" (no USD figure).'
    }
    $row = [ordered]@{ Timestamp = (Get-Date -Format o); Project = $projectPath; Framework = $Framework; Step = $Step; RedoStep = $(if ($Step -eq 5) { $RedoStep } else { '' }) }
    foreach ($suite in $suites) { $row["Step$($suite.Step)New"] = $suite.Results['new-behaviour']; $row["Step$($suite.Step)Regression"] = $suite.Results['regression'] }
    # Fixed columns keep rows compatible across steps.
    foreach ($number in 0..3) { foreach ($kind in @('New', 'Regression')) { $key = "Step$number$kind"; if (-not $row.Contains($key)) { $row[$key] = '' } } }
    $orderedRow = [ordered]@{ Timestamp=$row.Timestamp; Project=$row.Project; Framework=$row.Framework; Step=$row.Step; RedoStep=$row.RedoStep }
    foreach ($number in 0..3) { foreach ($kind in @('New', 'Regression')) { $key = "Step$number$kind"; $orderedRow[$key] = $row[$key] } }
    $orderedRow.Correct = $correct
    foreach ($name in @('Format', 'ArchUnit', 'PMD', 'CRAP')) { $orderedRow[$name] = if ($null -eq $quality[$name]) { 'UNAVAILABLE' } else { @($quality[$name]).Count } }
    $orderedRow.Tests = $quality.Tests
    $orderedRow.Process = $process
    $orderedRow.Tokens = if ($PSBoundParameters.ContainsKey('Tokens')) { $Tokens } else { '' }
    $orderedRow.Cost = if ($PSBoundParameters.ContainsKey('Cost')) { $Cost } else { '' }
    $csv = Join-Path (Split-Path $projectPath) 'workshop-scores.csv'
    $previous = @(if (Test-Path $csv) { Import-Csv $csv -Encoding UTF8 })
    # Rewritten with the current columns: -Append would misalign rows from a file written before Tokens and Cost existed.
    @($previous + [pscustomobject]$orderedRow) | Select-Object -Property @($orderedRow.Keys) | Export-Csv -Path $csv -NoTypeInformation -Encoding UTF8
    Write-Host "Results appended: $csv"
} finally {
    $env:JAVA_HOME = $oldJava
    $env:MAVEN_OPTS = $oldMavenOpts
    if (Test-Path $work) { Remove-Item $work -Recurse -Force }
}
