#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Measure-Run.ps1')

    $spikeRoot = Join-Path ([IO.Path]::GetTempPath()) 'opencode'
    $script:Repo = Join-Path $spikeRoot 'library-spike5\sonnet-oneshot'
    $script:ChecksDir = Join-Path $spikeRoot 'library-spike5\checks'
    $script:ExportPath = Join-Path $spikeRoot 'exp-s5-library-oneshot.json'
    $script:ScoreFile = Join-Path (Split-Path $script:Repo -Parent) 'sonnet-oneshot.score.json'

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
}
