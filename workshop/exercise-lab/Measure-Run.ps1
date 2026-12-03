$script:QualityPomTemplate = Join-Path $PSScriptRoot 'maven\quality-pom.xml.template'
$script:PmdQuickstartRuleset = '/rulesets/java/quickstart.xml'
$script:JacocoPlugin = 'org.jacoco:jacoco-maven-plugin:0.8.13'
$script:TrustWindowsRootStore = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'
$script:ExcludedFromCopiesPattern = '^(\.tmp|target)/'
$script:StartTag = 'ex-start'

function New-ScratchDirectory {
    param([string]$Prefix)
    $path = Join-Path ([IO.Path]::GetTempPath()) "$Prefix-$([guid]::NewGuid().ToString('N').Substring(0, 8))"
    New-Item -ItemType Directory -Path $path | Out-Null
    $path
}

function Invoke-Git {
    param([string]$Repo, [string[]]$Arguments)
    $output = & git -C $Repo -c core.safecrlf=false -c core.quotepath=off @Arguments 2>$null
    if ($LASTEXITCODE -ne 0) { throw "git $($Arguments -join ' ') failed in $Repo" }
    @($output | Where-Object { $_ })
}

function Invoke-Maven {
    param([string]$WorkDir, [string[]]$Arguments, [string]$PomFile)
    $log = Join-Path $WorkDir 'mvn.log'
    $mavenArguments = @('-q') + $(if ($PomFile) { @('-f', $PomFile) } else { @() }) + $Arguments
    Push-Location $WorkDir
    try { & mvn @mavenArguments *> $log } finally { Pop-Location }
    $LASTEXITCODE
}

function Test-IsCopiedToScratch {
    param([string]$RelativePath)
    $RelativePath -notmatch $script:ExcludedFromCopiesPattern
}

function Get-WorktreeFiles {
    param([string]$Repo)
    $tracked = Invoke-Git $Repo @('ls-files', '--cached')
    $untracked = Invoke-Git $Repo @('ls-files', '--others', '--exclude-standard')
    @($tracked + $untracked | Sort-Object -Unique | Where-Object {
            (Test-IsCopiedToScratch $_) -and (Test-Path -LiteralPath (Join-Path $Repo $_) -PathType Leaf)
        })
}

function Copy-WorktreeToScratch {
    param([string]$Repo)
    $destination = New-ScratchDirectory 'measure-repo'
    foreach ($relativePath in Get-WorktreeFiles $Repo) {
        $target = Join-Path $destination $relativePath
        New-Item -ItemType Directory -Force -Path (Split-Path $target -Parent) | Out-Null
        Copy-Item -LiteralPath (Join-Path $Repo $relativePath) -Destination $target
    }
    $destination
}

function Export-StartSources {
    param([string]$Repo)
    $destination = New-ScratchDirectory 'measure-start'
    $archive = Join-Path $destination 'start.tar'
    & git -C $Repo archive -o $archive $script:StartTag src/main/java
    if ($LASTEXITCODE -ne 0) { throw "git archive $script:StartTag failed in $Repo" }
    tar -xf $archive -C $destination
    Remove-Item $archive -Force
    $destination
}

function Get-TestCases {
    param([string]$RepoCopy)
    $reports = Join-Path $RepoCopy 'target\surefire-reports'
    $cases = foreach ($file in Get-ChildItem $reports -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue) {
        ([xml](Get-Content $file.FullName -Raw)).SelectNodes('//testcase')
    }
    @($cases | Where-Object { $_ })
}

function Test-CaseFailed {
    param($TestCase)
    [bool]($TestCase.failure -or $TestCase.error)
}

function Test-CasePassed {
    param($TestCase)
    -not ((Test-CaseFailed $TestCase) -or $TestCase.skipped)
}

function Get-ChecksTarget {
    param([string]$ChecksDir)
    $hiddenSource = Join-Path $ChecksDir 'HiddenChecksTest.java'
    $packageFile = Join-Path $ChecksDir 'package.txt'
    if (-not (Test-Path $hiddenSource)) { throw "ChecksDir $ChecksDir has no HiddenChecksTest.java" }
    if (-not (Test-Path $packageFile)) { throw "ChecksDir $ChecksDir has no package.txt naming the target test package" }
    $package = (Get-Content $packageFile -Raw).Trim()
    [pscustomobject]@{
        Source        = $hiddenSource
        Package       = $package
        Directory     = $package.Replace('.', '\')
        ClassName     = "$package.HiddenChecksTest"
        DeclaredCount = @(Select-String -Path $hiddenSource -Pattern '^\s*@Test\b').Count
    }
}

function Measure-HiddenChecks {
    param([string]$Repo, $Checks)
    $copy = Copy-WorktreeToScratch $Repo
    try {
        $testDirectory = Join-Path $copy "src\test\java\$($Checks.Directory)"
        New-Item -ItemType Directory -Force -Path $testDirectory | Out-Null
        Copy-Item $Checks.Source $testDirectory
        $null = Invoke-Maven $copy @('test')
        $hidden = @(Get-TestCases $copy | Where-Object { $_.classname -eq $Checks.ClassName -or $_.classname -like "$($Checks.ClassName)`$*" })
        [pscustomobject]@{
            Passed = @($hidden | Where-Object { Test-CasePassed $_ }).Count
            Total  = [Math]::Max($hidden.Count, $Checks.DeclaredCount)
        }
    } finally {
        Remove-Item $copy -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Get-ChangedMainClasses {
    param([string]$Repo)
    $modified = Invoke-Git $Repo @('diff', '--name-only', '--no-renames', $script:StartTag, '--', 'src/main/java')
    $added = Invoke-Git $Repo @('ls-files', '--others', '--exclude-standard', '--', 'src/main/java')
    # "src/main/java/com/x/Foo.java" -> "com.x.Foo"
    @($modified + $added | Where-Object { $_ -like '*.java' } | ForEach-Object {
            ($_ -replace '^src/main/java/', '' -replace '\.java$', '').Replace('/', '.')
        } | Sort-Object -Unique)
}

function Get-CoveragePercent {
    param([string]$CsvPath, [string[]]$Classes)
    # Nested classes (Outer.Inner) count towards their top-level class.
    $rows = @(Import-Csv $CsvPath | Where-Object { $Classes -contains "$($_.PACKAGE).$(($_.CLASS -split '\.')[0])" })
    $missed = ($rows | Measure-Object { [int]$_.LINE_MISSED } -Sum).Sum
    $covered = ($rows | Measure-Object { [int]$_.LINE_COVERED } -Sum).Sum
    if (($missed + $covered) -eq 0) { return $null }
    [Math]::Round(100.0 * $covered / ($missed + $covered), 1)
}

function Measure-ExistingTestsAndCoverage {
    param([string]$Repo)
    $copy = Copy-WorktreeToScratch $Repo
    try {
        $null = Invoke-Maven $copy @("$script:JacocoPlugin`:prepare-agent", 'test', "$script:JacocoPlugin`:report", '-Dmaven.test.failure.ignore=true')
        $cases = Get-TestCases $copy
        $allPassed = $cases.Count -gt 0 -and @($cases | Where-Object { Test-CaseFailed $_ }).Count -eq 0
        $csv = Join-Path $copy 'target\site\jacoco\jacoco.csv'
        $coverage = $null
        if (Test-Path $csv) {
            $changed = Get-ChangedMainClasses $Repo
            if ($changed.Count -gt 0) { $coverage = Get-CoveragePercent $csv $changed }
        }
        [pscustomobject]@{
            ExistingTests   = $(if ($allPassed) { 'PASS' } else { 'FAIL' })
            ChangedCoverage = $coverage
        }
    } finally {
        Remove-Item $copy -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Measure-StaticQuality {
    param([string]$SourceDirectory)
    $work = New-ScratchDirectory 'measure-quality'
    try {
        $pom = Join-Path $work 'pom.xml'
        (Get-Content $script:QualityPomTemplate -Raw).Replace('{{SOURCE_DIR}}', $SourceDirectory).Replace('{{RULESET}}', $script:PmdQuickstartRuleset) |
            Set-Content $pom -Encoding UTF8
        $exitCode = Invoke-Maven $work @('org.apache.maven.plugins:maven-pmd-plugin:3.28.0:pmd', 'org.apache.maven.plugins:maven-pmd-plugin:3.28.0:cpd') $pom
        $pmdReport = Join-Path $work 'target\pmd.xml'
        $cpdReport = Join-Path $work 'target\cpd.xml'
        if ($exitCode -ne 0 -or -not (Test-Path $pmdReport) -or -not (Test-Path $cpdReport)) {
            throw "PMD/CPD run failed for ${SourceDirectory}:`n$((Get-Content (Join-Path $work 'mvn.log') -Tail 15) -join "`n")"
        }
        [pscustomobject]@{
            PmdViolations = @(([xml](Get-Content $pmdReport -Raw)).SelectNodes('//*[local-name()="violation"]')).Count
            CpdBlocks     = @(([xml](Get-Content $cpdReport -Raw)).SelectNodes('//*[local-name()="duplication"]')).Count
        }
    } finally {
        Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Test-IsBinary {
    param([byte[]]$Bytes)
    $Bytes -contains 0
}

function Get-UntrackedLineCount {
    param([string]$Path)
    $bytes = [IO.File]::ReadAllBytes($Path)
    if (Test-IsBinary $bytes) { return 0 }
    [IO.File]::ReadAllLines($Path).Count
}

function Measure-DiffStats {
    param([string]$Repo)
    $added = 0
    $removed = 0
    $touched = @()
    $numstat = Invoke-Git $Repo @('diff', '--numstat', '--no-renames', $script:StartTag)
    foreach ($line in $numstat) {
        $columns = $line -split "`t", 3
        if (-not (Test-IsCopiedToScratch $columns[2])) { continue }
        $touched += $columns[2]
        if ($columns[0] -ne '-') { $added += [int]$columns[0]; $removed += [int]$columns[1] }
    }
    foreach ($path in Invoke-Git $Repo @('ls-files', '--others', '--exclude-standard')) {
        if (-not (Test-IsCopiedToScratch $path)) { continue }
        $touched += $path
        $added += Get-UntrackedLineCount (Join-Path $Repo $path)
    }
    [pscustomobject]@{ LinesAdded = $added; LinesRemoved = $removed; FilesTouched = @($touched | Sort-Object -Unique).Count }
}

function Get-ExportCostAndMinutes {
    param([string]$ExportPath)
    $info = (Get-Content $ExportPath -Raw | ConvertFrom-Json).info
    $finished = if ($info.time.idle) { $info.time.idle } else { $info.time.updated }
    $minutes = if ($info.time.created -and $finished) { [Math]::Round(($finished - $info.time.created) / 60000.0, 2) } else { $null }
    [pscustomobject]@{ Cost = $info.cost; Minutes = $minutes }
}

function Measure-Run {
    param(
        [Parameter(Mandatory)][string]$Repo,
        [Parameter(Mandatory)][string]$ChecksDir,
        [Parameter(Mandatory)][string]$ExportPath
    )

    $repoPath = (Resolve-Path $Repo).Path.TrimEnd('\')
    $checks = Get-ChecksTarget (Resolve-Path $ChecksDir).Path
    $scratch = @()
    $previousMavenOpts = $env:MAVEN_OPTS
    $env:MAVEN_OPTS = $script:TrustWindowsRootStore
    try {
        $hidden = Measure-HiddenChecks $repoPath $checks
        $existing = Measure-ExistingTestsAndCoverage $repoPath
        $startRoot = Export-StartSources $repoPath
        $scratch += $startRoot
        $qualityNow = Measure-StaticQuality (Join-Path $repoPath 'src\main\java')
        $qualityStart = Measure-StaticQuality (Join-Path $startRoot 'src\main\java')
        $diff = Measure-DiffStats $repoPath
        $export = Get-ExportCostAndMinutes $ExportPath
    } finally {
        $env:MAVEN_OPTS = $previousMavenOpts
        $scratch | ForEach-Object { Remove-Item $_ -Recurse -Force -ErrorAction SilentlyContinue }
    }

    $score = [pscustomobject]@{
        HiddenPassed    = $hidden.Passed
        HiddenTotal     = $hidden.Total
        ExistingTests   = $existing.ExistingTests
        ChangedCoverage = $existing.ChangedCoverage
        CpdBlocks       = $qualityNow.CpdBlocks
        CpdDelta        = $qualityNow.CpdBlocks - $qualityStart.CpdBlocks
        PmdViolations   = $qualityNow.PmdViolations
        PmdDelta        = $qualityNow.PmdViolations - $qualityStart.PmdViolations
        LinesAdded      = $diff.LinesAdded
        LinesRemoved    = $diff.LinesRemoved
        FilesTouched    = $diff.FilesTouched
        Cost            = $export.Cost
        Minutes         = $export.Minutes
    }
    $scoreFile = Join-Path (Split-Path $repoPath -Parent) "$(Split-Path $repoPath -Leaf).score.json"
    $score | ConvertTo-Json | Set-Content $scoreFile -Encoding UTF8
    $score
}
