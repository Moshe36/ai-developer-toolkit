$script:QualityPomTemplate = Join-Path $PSScriptRoot 'maven\quality-pom.xml.template'
$script:PmdQuickstartRuleset = '/rulesets/java/quickstart.xml'
$script:JacocoPlugin = 'org.jacoco:jacoco-maven-plugin:0.8.13'
$script:TrustWindowsRootStore = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'
$script:ExcludedFromCopiesPattern = '^(\.tmp|target)/'
$script:StartTag = 'ex-start'
$script:CompilationFailurePattern = 'COMPILATION ERROR|Compilation failure'
$script:MavenTimeoutMinutes = 15
$script:MaxFailureMessageLength = 600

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

function Format-ProcessArgument {
    param([string]$Argument)
    if ($Argument -match '\s') { return '"{0}"' -f $Argument }
    $Argument
}

function Stop-ProcessTree {
    param([int]$ProcessId)
    & taskkill /T /F /PID $ProcessId *> $null
}

function Read-LogTail {
    param([string[]]$Files, [int]$Lines = 15)
    $content = foreach ($file in $Files) { if (Test-Path $file) { Get-Content $file } }
    (@($content) | Select-Object -Last $Lines) -join "`n"
}

$script:OfflineResolutionFailurePattern = 'offline|Could not resolve|Cannot access'

function Test-IsDependencyResolutionFailure {
    param($MavenResult)
    $MavenResult.ExitCode -ne 0 -and $MavenResult.Log -match $script:OfflineResolutionFailurePattern
}

# Offline Maven skips remote-repository checks; go online only when the local repo lacks something.
function Invoke-MavenOfflineFirst {
    param([Parameter(Mandatory)][scriptblock]$RunMaven)
    $offline = & $RunMaven @('-o')
    if (-not (Test-IsDependencyResolutionFailure $offline)) { return $offline }
    & $RunMaven @()
}

function Invoke-Maven {
    param([string]$WorkDir, [string[]]$Arguments, [string]$PomFile)
    Invoke-MavenOfflineFirst { param($ModeArguments) Invoke-MavenProcess -WorkDir $WorkDir -Arguments $Arguments -PomFile $PomFile -ModeArguments $ModeArguments }
}

function Invoke-MavenProcess {
    param([string]$WorkDir, [string[]]$Arguments, [string]$PomFile, [string[]]$ModeArguments = @())
    $stdout = Join-Path $WorkDir 'mvn.out.log'
    $stderr = Join-Path $WorkDir 'mvn.err.log'
    $mavenArguments = @('-q') + $ModeArguments + $(if ($PomFile) { @('-f', $PomFile) } else { @() }) + $Arguments
    $mvn = (Get-Command mvn -CommandType Application | Select-Object -First 1).Source
    $process = Start-Process -FilePath $mvn -ArgumentList @($mavenArguments | ForEach-Object { Format-ProcessArgument $_ }) `
        -WorkingDirectory $WorkDir -RedirectStandardOutput $stdout -RedirectStandardError $stderr -NoNewWindow -PassThru
    $null = $process.Handle # keeps ExitCode readable for fast processes
    if (-not $process.WaitForExit([int]($script:MavenTimeoutMinutes * 60000))) {
        Stop-ProcessTree $process.Id
        throw "could not run: Maven timed out after $($script:MavenTimeoutMinutes) minutes in $WorkDir`n$(Read-LogTail @($stdout, $stderr))"
    }
    $process.WaitForExit()
    [pscustomobject]@{
        ExitCode = $process.ExitCode
        Log      = (@($stdout, $stderr | Where-Object { Test-Path $_ } | ForEach-Object { Get-Content $_ -Raw }) -join "`n")
        LogTail  = Read-LogTail @($stdout, $stderr)
    }
}

function Assert-TestRunExecuted {
    param($MavenResult, $TestCases)
    if ($TestCases.Count -gt 0) { return }
    if ($MavenResult.Log -match $script:CompilationFailurePattern) { return }
    throw "could not run: Maven produced no test reports (exit code $($MavenResult.ExitCode)):`n$($MavenResult.LogTail)"
}
function Test-IsCopiedToScratch {
    param([string]$RelativePath)
    $RelativePath -notmatch $script:ExcludedFromCopiesPattern
}

function Get-WorktreeFiles {
    param([string]$Repo)
    $tracked = @(Invoke-Git $Repo @('ls-files', '--cached'))
    $untracked = @(Invoke-Git $Repo @('ls-files', '--others', '--exclude-standard'))
    @($tracked + $untracked | Sort-Object -Unique | Where-Object {
            (Test-IsCopiedToScratch $_) -and (Test-Path -LiteralPath (Join-Path $Repo $_) -PathType Leaf)
        })
}

function Copy-WorktreeToScratch {
    param([string]$Repo)
    $destination = New-ScratchDirectory 'measure-repo'
    try {
        foreach ($relativePath in Get-WorktreeFiles $Repo) {
            $target = Join-Path $destination $relativePath
            New-Item -ItemType Directory -Force -Path (Split-Path $target -Parent) | Out-Null
            Copy-Item -LiteralPath (Join-Path $Repo $relativePath) -Destination $target
        }
    } catch {
        Remove-Item $destination -Recurse -Force -ErrorAction SilentlyContinue
        throw
    }
    $destination
}

function Export-StartSources {
    param([string]$Repo)
    $destination = New-ScratchDirectory 'measure-start'
    try {
        $archive = Join-Path $destination 'start.tar'
        & git -C $Repo archive -o $archive $script:StartTag src/main/java
        if ($LASTEXITCODE -ne 0) { throw "git archive $script:StartTag failed in $Repo" }
        tar -xf $archive -C $destination
        Remove-Item $archive -Force
    } catch {
        Remove-Item $destination -Recurse -Force -ErrorAction SilentlyContinue
        throw
    }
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

function Get-CaseFailureMessage {
    param($TestCase)
    $node = if ($TestCase.failure) { $TestCase.failure } elseif ($TestCase.error) { $TestCase.error } else { return '' }
    $message = if ($node -is [Xml.XmlElement]) {
        if ($node.HasAttribute('message')) { $node.GetAttribute('message') } else { $node.InnerText }
    } else { "$node" }
    $firstLines = ($message -split "`r?`n" | Select-Object -First 5) -join "`n"
    if ($firstLines.Length -gt $script:MaxFailureMessageLength) { $firstLines.Substring(0, $script:MaxFailureMessageLength) } else { $firstLines }
}

function Get-DeclaredPackage {
    param([string]$JavaFile)
    $line = Select-String -Path $JavaFile -Pattern '^\s*package\s+([\w.]+)\s*;' | Select-Object -First 1
    if ($line) { $line.Matches[0].Groups[1].Value } else { '' }
}

function Get-ChecksTarget {
    param([string]$ChecksDir)
    $hiddenSource = Join-Path $ChecksDir 'HiddenChecksTest.java'
    $packageFile = Join-Path $ChecksDir 'package.txt'
    if (-not (Test-Path $hiddenSource)) { throw "ChecksDir $ChecksDir has no HiddenChecksTest.java" }
    if (-not (Test-Path $packageFile)) { throw "ChecksDir $ChecksDir has no package.txt naming the target test package" }
    $package = (Get-Content $packageFile -Raw).Trim()
    $declaredPackage = Get-DeclaredPackage $hiddenSource
    if ($declaredPackage -ne $package) {
        throw "ChecksDir ${ChecksDir}: package.txt says '$package' but HiddenChecksTest.java declares '$declaredPackage'"
    }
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
        $maven = Invoke-Maven $copy @('test')
        $cases = Get-TestCases $copy
        Assert-TestRunExecuted $maven $cases
        $hidden = @($cases | Where-Object { $_.classname -eq $Checks.ClassName -or $_.classname -like "$($Checks.ClassName)`$*" })
        [pscustomobject]@{
            Passed   = @($hidden | Where-Object { Test-CasePassed $_ }).Count
            Total    = [Math]::Max($hidden.Count, $Checks.DeclaredCount)
            Compiled = $hidden.Count -gt 0
            Results  = @($hidden | ForEach-Object {
                    [pscustomobject]@{ Name = ($_.name -replace '\(.*$', ''); Passed = (Test-CasePassed $_); Message = (Get-CaseFailureMessage $_) }
                })
            LogTail  = $maven.LogTail
        }
    } finally {
        Remove-Item $copy -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Get-ChangedMainClasses {
    param([string]$Repo)
    # @() keeps a single result an array: "a" + @("b") would concatenate strings instead of joining lists.
    $modified = @(Invoke-Git $Repo @('diff', '--name-only', '--no-renames', $script:StartTag, '--', 'src/main/java'))
    $added = @(Invoke-Git $Repo @('ls-files', '--others', '--exclude-standard', '--', 'src/main/java'))
    # "src/main/java/com/x/Foo.java" -> "com.x.Foo"
    @($modified + $added | Where-Object { $_ -like '*.java' } | ForEach-Object {
            ($_ -replace '^src/main/java/', '' -replace '\.java$', '').Replace('/', '.')
        } | Sort-Object -Unique)
}

function Get-OuterClassName {
    param([string]$CsvClassName)
    # JaCoCo 0.8.13 writes nested and anonymous classes as Outer.Inner / Outer.1; older ones used Outer$Inner.
    # Both count towards the top-level class.
    ($CsvClassName -split '[.$]')[0]
}

function Get-CoveragePercent {
    param([string]$CsvPath, [string[]]$Classes)
    $rows = @(Import-Csv $CsvPath | Where-Object { $Classes -contains "$($_.PACKAGE).$(Get-OuterClassName $_.CLASS)" })
    if ($rows.Count -eq 0) { return $null }
    $missed = ($rows | Measure-Object { [int]$_.LINE_MISSED } -Sum).Sum
    $covered = ($rows | Measure-Object { [int]$_.LINE_COVERED } -Sum).Sum
    if (($missed + $covered) -eq 0) { return $null }
    [Math]::Round(100.0 * $covered / ($missed + $covered), 1)
}

function Measure-ExistingTestsAndCoverage {
    param([string]$Repo)
    $copy = Copy-WorktreeToScratch $Repo
    try {
        $maven = Invoke-Maven $copy @("$script:JacocoPlugin`:prepare-agent", 'test', "$script:JacocoPlugin`:report", '-Dmaven.test.failure.ignore=true')
        $cases = Get-TestCases $copy
        Assert-TestRunExecuted $maven $cases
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
            TestCount       = $cases.Count
            FailedTests     = @($cases | Where-Object { Test-CaseFailed $_ } | ForEach-Object { "$($_.classname).$($_.name): $(Get-CaseFailureMessage $_)" })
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
        $maven = Invoke-Maven $work @('org.apache.maven.plugins:maven-pmd-plugin:3.28.0:pmd', 'org.apache.maven.plugins:maven-pmd-plugin:3.28.0:cpd') $pom
        $pmdReport = Join-Path $work 'target\pmd.xml'
        $cpdReport = Join-Path $work 'target\cpd.xml'
        if ($maven.ExitCode -ne 0 -or -not (Test-Path $pmdReport) -or -not (Test-Path $cpdReport)) {
            throw "could not run: PMD/CPD failed for ${SourceDirectory}:`n$($maven.LogTail)"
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

function Get-ExportTokens {
    param($Tokens)
    $cache = $Tokens.cache
    $parts = @($Tokens.input, $Tokens.output, $Tokens.reasoning, $cache.read, $cache.write) | ForEach-Object { [long]$_ }
    [pscustomobject]@{
        InputTokens  = [long]$Tokens.input
        OutputTokens = [long]$Tokens.output
        TotalTokens  = ($parts | Measure-Object -Sum).Sum
    }
}

function Get-ExportCostAndMinutes {
    param([string]$ExportPath)
    $info = (Get-Content $ExportPath -Raw | ConvertFrom-Json).info
    $finished = if ($info.time.idle) { $info.time.idle } else { $info.time.updated }
    $minutes = if ($info.time.created -and $finished) { [Math]::Round(($finished - $info.time.created) / 60000.0, 2) } else { $null }
    $tokens = Get-ExportTokens $info.tokens
    [pscustomobject]@{
        Cost = $info.cost; Minutes = $minutes
        InputTokens = $tokens.InputTokens; OutputTokens = $tokens.OutputTokens; TotalTokens = $tokens.TotalTokens
    }
}

function Select-CheckNameAndOutcome {
    param($Results)
    @($Results | ForEach-Object { [pscustomobject]@{ Name = $_.Name; Passed = $_.Passed } })
}
function Measure-Run {
    param(
        [Parameter(Mandatory)][string]$Repo,
        [Parameter(Mandatory)][string]$ChecksDir,
        [Parameter(Mandatory)][string]$ExportPath,
        [double]$MavenTimeoutMinutes = 15
    )

    $repoPath = (Resolve-Path $Repo).Path.TrimEnd('\')
    $checks = Get-ChecksTarget (Resolve-Path $ChecksDir).Path
    $scratch = @()
    $previousMavenOpts = $env:MAVEN_OPTS
    $previousTimeout = $script:MavenTimeoutMinutes
    $env:MAVEN_OPTS = (@($previousMavenOpts, $script:TrustWindowsRootStore) | Where-Object { $_ }) -join ' '
    $script:MavenTimeoutMinutes = $MavenTimeoutMinutes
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
        $script:MavenTimeoutMinutes = $previousTimeout
        $scratch | ForEach-Object { Remove-Item $_ -Recurse -Force -ErrorAction SilentlyContinue }
    }

    $score = [pscustomobject]@{
        HiddenPassed    = $hidden.Passed
        HiddenTotal     = $hidden.Total
        HiddenResults   = Select-CheckNameAndOutcome $hidden.Results
        ExistingTests   = $existing.ExistingTests
        ExistingTestCount = $existing.TestCount
        FailedTests     = $existing.FailedTests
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
        InputTokens     = $export.InputTokens
        OutputTokens    = $export.OutputTokens
        TotalTokens     = $export.TotalTokens
    }
    $scoreFile = Join-Path (Split-Path $repoPath -Parent) "$(Split-Path $repoPath -Leaf).score.json"
    $score | ConvertTo-Json | Set-Content $scoreFile -Encoding UTF8
    $score
}
