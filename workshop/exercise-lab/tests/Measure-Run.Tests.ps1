#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Measure-Run.ps1')

    $spikeRoot = Join-Path ([IO.Path]::GetTempPath()) 'opencode'
    $script:Repo = Join-Path $spikeRoot 'library-spike5\sonnet-oneshot'
    $script:ChecksDir = Join-Path $spikeRoot 'library-spike5\checks'
    $script:ExportPath = Join-Path $spikeRoot 'exp-s5-library-oneshot.json'
    $script:ScoreFile = Join-Path (Split-Path $script:Repo -Parent) 'sonnet-oneshot.score.json'

    function Use-StubMaven {
        param([string]$Body)
        $dir = Join-Path ([IO.Path]::GetTempPath()) "stub-mvn-$([guid]::NewGuid().ToString('N').Substring(0, 8))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        Set-Content (Join-Path $dir 'mvn.cmd') "@echo off`r`n$Body" -Encoding ASCII
        $dir
    }

    function Get-ScratchDirectoryCount {
        @(Get-ChildItem ([IO.Path]::GetTempPath()) -Directory -Filter 'measure-*' -ErrorAction SilentlyContinue).Count
    }

    $script:StatusBefore = @(git -C $script:Repo status --porcelain)
    $script:Score = Measure-Run -Repo $script:Repo -ChecksDir $script:ChecksDir -ExportPath $script:ExportPath
    $script:StatusAfter = @(git -C $script:Repo status --porcelain)
}

Describe 'Measure-Run' {
    It 'scores a known run' {
        $Score.HiddenPassed | Should -Be 26
        $Score.HiddenTotal | Should -Be 26
        $Score.ExistingTests | Should -Be 'PASS'
        $Score.CpdBlocks | Should -Be 4
        $Score.PmdViolations | Should -Be 17
        $Score.ChangedCoverage | Should -Be 95.9
    }

    It 'leaves the repo clean' {
        $StatusBefore.Count | Should -BeGreaterThan 0
        $StatusAfter | Should -Be $StatusBefore
    }

    It 'reports deltas against ex-start' {
        $Score.CpdDelta | Should -Be 2
        $Score.PmdDelta | Should -Be 1
    }

    It 'reports diff stats against ex-start including untracked files' {
        $Score.FilesTouched | Should -Be 13
        $Score.LinesAdded | Should -BeGreaterThan 0
        $Score.LinesRemoved | Should -BeGreaterOrEqual 0
    }

    It 'reads cost and minutes from the export' {
        $Score.Cost | Should -BeGreaterThan 0.48
        $Score.Cost | Should -BeLessThan 0.49
        $Score.Minutes | Should -BeGreaterThan 4.4
        $Score.Minutes | Should -BeLessThan 4.6
    }

    It 'writes the score file next to the repo, not inside it' {
        Test-Path $ScoreFile | Should -BeTrue
        Test-Path (Join-Path $Repo 'sonnet-oneshot.score.json') | Should -BeFalse
        $stored = Get-Content $ScoreFile -Raw | ConvertFrom-Json
        $stored.HiddenPassed | Should -Be $Score.HiddenPassed
        $stored.CpdBlocks | Should -Be $Score.CpdBlocks
    }

    It 'refuses a checks dir without package.txt' {
        $emptyChecks = Join-Path ([IO.Path]::GetTempPath()) "measure-nochecks-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $emptyChecks | Out-Null
        Copy-Item (Join-Path $ChecksDir 'HiddenChecksTest.java') $emptyChecks
        try {
            { Measure-Run -Repo $Repo -ChecksDir $emptyChecks -ExportPath $ExportPath } | Should -Throw '*package.txt*'
        } finally {
            Remove-Item $emptyChecks -Recurse -Force
        }
    }

    It 'refuses a package.txt that disagrees with the hidden test package line' {
        $checks = Join-Path ([IO.Path]::GetTempPath()) "measure-badpkg-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $checks | Out-Null
        Copy-Item (Join-Path $ChecksDir 'HiddenChecksTest.java') $checks
        Set-Content (Join-Path $checks 'package.txt') 'com.workshop.other' -NoNewline
        try {
            { Measure-Run -Repo $Repo -ChecksDir $checks -ExportPath $ExportPath } | Should -Throw '*but HiddenChecksTest.java declares*'
        } finally {
            Remove-Item $checks -Recurse -Force
        }
    }
}

Describe 'Measure-Run when Maven misbehaves' {
    BeforeEach {
        $script:OriginalPath = $env:PATH
        $script:ScratchBefore = Get-ScratchDirectoryCount
    }

    AfterEach {
        $env:PATH = $script:OriginalPath
        if ($script:StubDir) { Remove-Item $script:StubDir -Recurse -Force -ErrorAction SilentlyContinue }
    }

    It 'throws "could not run" instead of scoring 0/N when Maven dies without reports or a compile error' {
        $script:StubDir = Use-StubMaven '@echo [ERROR] Could not transfer artifact org.x:y:pom:1 from central 1>&2 & exit /b 1'
        $env:PATH = "$script:StubDir;$env:PATH"
        { Measure-Run -Repo $Repo -ChecksDir $ChecksDir -ExportPath $ExportPath } | Should -Throw '*could not run*Could not transfer artifact*'
        Get-ScratchDirectoryCount | Should -Be $ScratchBefore
    }

    It 'kills a hung Maven and throws "could not run: ... timed out"' {
        $script:StubDir = Use-StubMaven 'ping -n 120 127.0.0.1 > nul'
        $env:PATH = "$script:StubDir;$env:PATH"
        $pingsBefore = @(Get-Process ping -ErrorAction SilentlyContinue).Count
        $watch = [Diagnostics.Stopwatch]::StartNew()
        { Measure-Run -Repo $Repo -ChecksDir $ChecksDir -ExportPath $ExportPath -MavenTimeoutMinutes 0.03 } |
            Should -Throw '*could not run: Maven timed out*'
        $watch.Elapsed.TotalSeconds | Should -BeLessThan 30
        Start-Sleep -Seconds 1
        @(Get-Process ping -ErrorAction SilentlyContinue).Count | Should -BeLessOrEqual $pingsBefore
        Get-ScratchDirectoryCount | Should -Be $ScratchBefore
    }
}

Describe 'Measure-Run on code that does not compile' {
    BeforeAll {
        $script:BrokenRepo = Join-Path ([IO.Path]::GetTempPath()) "brokenrun-$([guid]::NewGuid().ToString('N').Substring(0, 8))\run"
        New-Item -ItemType Directory -Path $script:BrokenRepo | Out-Null
        $null = robocopy $script:Repo $script:BrokenRepo /E /XD target /NFL /NDL /NJH /NJS /NP
        Set-Content (Join-Path $script:BrokenRepo 'src\main\java\com\workshop\library\Broken.java') `
            'package com.workshop.library; class Broken { int x = "not an int"; }'
        $script:BrokenScore = Measure-Run -Repo $script:BrokenRepo -ChecksDir $script:ChecksDir -ExportPath $script:ExportPath
    }

    AfterAll {
        Remove-Item (Split-Path $script:BrokenRepo -Parent) -Recurse -Force -ErrorAction SilentlyContinue
    }

    It 'scores 0/N with failing existing tests instead of throwing' {
        $BrokenScore.HiddenPassed | Should -Be 0
        $BrokenScore.HiddenTotal | Should -Be 26
        $BrokenScore.ExistingTests | Should -Be 'FAIL'
    }
}

Describe 'Get-CoveragePercent' {
    BeforeAll {
        $header = 'GROUP,PACKAGE,CLASS,INSTRUCTION_MISSED,INSTRUCTION_COVERED,BRANCH_MISSED,BRANCH_COVERED,LINE_MISSED,LINE_COVERED,COMPLEXITY_MISSED,COMPLEXITY_COVERED,METHOD_MISSED,METHOD_COVERED'
        $rows = @(
            @('p', 'Outer', 1, 3),
            @('p', 'Outer.Inner', 0, 2),
            @('p', 'Outer.1', 1, 0),
            @('p', 'Outer$Legacy', 2, 0),
            @('p', 'Outer$2', 0, 1),
            @('p', 'Outer.Point', 0, 1),
            @('p', 'Rec', 0, 4),
            @('p', 'Other', 10, 0),
            @('q', 'Outer', 5, 0)
        ) | ForEach-Object { "g,$($_[0]),$($_[1]),0,0,0,0,$($_[2]),$($_[3]),0,0,0,0" }
        $script:Csv = Join-Path ([IO.Path]::GetTempPath()) "coverage-fixture-$([guid]::NewGuid().ToString('N').Substring(0, 8)).csv"
        Set-Content $script:Csv (@($header) + $rows)
    }

    AfterAll { Remove-Item $script:Csv -Force -ErrorAction SilentlyContinue }

    It 'counts nested, anonymous and record classes (both . and $ styles) towards their outer class' {
        # Outer family: missed 1+0+1+2+0+0 = 4, covered 3+2+0+0+1+1 = 7 -> 7/11
        Get-CoveragePercent $Csv @('p.Outer') | Should -Be 63.6
    }

    It 'sums several changed classes and ignores unchanged ones and other packages' {
        # Outer + Rec: 11 covered of 15
        Get-CoveragePercent $Csv @('p.Outer', 'p.Rec') | Should -Be 73.3
    }

    It 'returns null when no changed class has lines' {
        Get-CoveragePercent $Csv @('p.Missing') | Should -BeNullOrEmpty
    }
}