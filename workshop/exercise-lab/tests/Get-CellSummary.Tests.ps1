#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Get-CellSummary.ps1')

    function New-ScoreFiles {
        param([Parameter(Mandatory)][hashtable[]]$Scores)
        $directory = Join-Path ([IO.Path]::GetTempPath()) "cell-summary-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $directory | Out-Null
        $index = 0
        foreach ($score in $Scores) {
            $index++
            $path = Join-Path $directory "run-$index.score.json"
            [pscustomobject]$score | ConvertTo-Json | Set-Content -LiteralPath $path
            $path
        }
    }

    function New-SummaryOf {
        param([double[]]$Values)
        Get-CellSummary -ScoreFiles (New-ScoreFiles ($Values | ForEach-Object { @{ HiddenPassed = $_ } }))
    }
}

Describe 'Get-CellSummary' {
    It 'computes median min max' {
        $summary = New-SummaryOf 1, 5, 3, 2, 4
        $summary.HiddenPassed.Median | Should -Be 3
        $summary.HiddenPassed.Min | Should -Be 1
        $summary.HiddenPassed.Max | Should -Be 5
    }

    It 'takes the mean of the two middle values for an even count' {
        (New-SummaryOf 1, 2, 3, 10).HiddenPassed.Median | Should -Be 2.5
    }

    It 'summarises every numeric metric and ignores text metrics' {
        $files = New-ScoreFiles @(
            @{ HiddenPassed = 10; Cost = 1.5; ExistingTests = 'PASS' }
            @{ HiddenPassed = 12; Cost = 2.5; ExistingTests = 'FAIL' }
        )
        $summary = Get-CellSummary -ScoreFiles $files
        $summary.Cost.Median | Should -Be 2
        $summary.Keys | Should -Not -Contain 'ExistingTests'
    }

    It 'skips null values such as coverage that could not be measured' {
        $files = New-ScoreFiles @(@{ ChangedCoverage = $null }, @{ ChangedCoverage = 80 }, @{ ChangedCoverage = 60 })
        $summary = Get-CellSummary -ScoreFiles $files
        $summary.ChangedCoverage.Median | Should -Be 70
        $summary.ChangedCoverage.Count | Should -Be 2
    }
}

Describe 'Compare-Cells' {
    It 'marks non-overlapping ranges real' {
        $result = Compare-Cells -A (New-SummaryOf 1, 2, 3) -B (New-SummaryOf 5, 6, 7)
        $result.HiddenPassed.Real | Should -BeTrue
        $result.HiddenPassed.Reason | Should -Match 'overlap'
    }

    It 'marks overlapping close medians not real' {
        $result = Compare-Cells -A (New-SummaryOf 1, 2, 3, 4, 5) -B (New-SummaryOf 3, 4, 5, 6)
        $result.HiddenPassed.Real | Should -BeFalse
    }

    It 'marks overlapping but far medians real' {
        $result = Compare-Cells -A (New-SummaryOf 0, 1, 1, 1, 2) -B (New-SummaryOf 2, 10, 10, 10, 10)
        $result.HiddenPassed.Real | Should -BeTrue
        $result.HiddenPassed.Reason | Should -Match 'median'
    }

    It 'does not mark identical constant cells real' {
        (Compare-Cells -A (New-SummaryOf 3, 3, 3) -B (New-SummaryOf 3, 3, 3)).HiddenPassed.Real | Should -BeFalse
    }

    It 'marks constant cells with different values real' {
        (Compare-Cells -A (New-SummaryOf 3, 3, 3) -B (New-SummaryOf 4, 4, 4)).HiddenPassed.Real | Should -BeTrue
    }

    It 'compares only metrics both cells have' {
        $a = Get-CellSummary -ScoreFiles (New-ScoreFiles @(@{ HiddenPassed = 1; Cost = 1 }))
        $b = Get-CellSummary -ScoreFiles (New-ScoreFiles @(@{ HiddenPassed = 2 }))
        (Compare-Cells -A $a -B $b).Keys | Should -Be @('HiddenPassed')
    }
}
