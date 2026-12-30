#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Export-ReportTables.ps1')

    function New-MetricSummary {
        param([double]$Median, [double]$Min, [double]$Max)
        [ordered]@{ Median = $Median; Min = $Min; Max = $Max; Count = 5 }
    }

    function New-ComparisonEntry {
        param([bool]$Real, [string]$Reason = 'because')
        [ordered]@{ Real = $Real; Reason = $Reason }
    }

    function New-SummaryFile {
        $summary = [ordered]@{
            tasks = [ordered]@{
                oneshot = [ordered]@{
                    HiddenPassed = New-MetricSummary 20 20 20
                    HiddenTotal = New-MetricSummary 20 20 20
                    LinesAdded = New-MetricSummary 95 79 107
                    CpdBlocks = New-MetricSummary 1 1 1
                    CpdDelta = New-MetricSummary 0 0 0
                    Cost = New-MetricSummary 0.0742248 0.0593261 0.1008221
                    TotalTokens = New-MetricSummary 182693 150401 286414
                }
                process = [ordered]@{
                    HiddenPassed = New-MetricSummary 20 20 20
                    HiddenTotal = New-MetricSummary 20 20 20
                    LinesAdded = New-MetricSummary 182 174 183
                    CpdBlocks = New-MetricSummary 1 1 1
                    CpdDelta = New-MetricSummary 0 0 0
                    Cost = New-MetricSummary 0.147 0.138 0.181
                    TotalTokens = New-MetricSummary 610331 472107 749233
                }
                compare_oneshot_vs_process = [ordered]@{
                    HiddenPassed = New-ComparisonEntry $false
                    LinesAdded = New-ComparisonEntry $true
                    CpdBlocks = New-ComparisonEntry $false
                    Cost = New-ComparisonEntry $true
                    TotalTokens = New-ComparisonEntry $true
                }
            }
        }
        $file = Join-Path $TestDrive "summary-$([guid]::NewGuid().ToString('N')).json"
        $summary | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $file -Encoding utf8
        $file
    }
}

Describe 'Export-ReportTables' {
    BeforeAll { $script:Markdown = Export-ReportTables -SummaryPath (New-SummaryFile) }

    It 'writes one section per domain with the Spike 6 header' {
        $Markdown | Should -Match '(?m)^### Tasks$'
        $Markdown | Should -Match '(?m)^\| Metric \| One-shot \| Process \| Real difference\? \|$'
    }

    It 'renders median [min-max] and the real-difference verdict' {
        $Markdown | Should -Match '(?m)^\| Hidden checks passed \(of 20\) \| 20 \[20-20\] \| 20 \[20-20\] \| no \|$'
        $Markdown | Should -Match '(?m)^\| Lines added \| 95 \[79-107\] \| 182 \[174-183\] \| \*\*yes\*\* \|$'
    }

    It 'formats cost with 3 decimals and tokens with thousands separators' {
        $Markdown | Should -Match '(?m)^\| Cost, USD \| 0\.074 \[0\.059-0\.101\] \| 0\.147 \[0\.138-0\.181\] \| \*\*yes\*\* \|$'
        $Markdown | Should -Match '(?m)^\| Total tokens \| 182,693 \[150,401-286,414\] \| 610,331 \[472,107-749,233\] \| \*\*yes\*\* \|$'
    }

    It 'adds the delta to CPD rows' {
        $Markdown | Should -Match '(?m)^\| CPD blocks \(Δ vs `ex-start`\) \| 1 \[1-1\] \(Δ 0\) \| 1 \[1-1\] \(Δ 0\) \| no \|$'
    }

    It 'skips metrics the summary does not have' {
        $Markdown | Should -Not -Match 'Wall time'
    }
}

Describe 'Export-CheckPassRates' {
    BeforeAll {
        function New-ScoreFile {
            param([string]$Name, [bool[]]$Passed, [string]$Property = 'HiddenResults')
            $results = for ($i = 0; $i -lt $Passed.Count; $i++) { @{ Name = ('check_{0:D2}' -f ($i + 1)); Passed = $Passed[$i] } }
            $file = Join-Path $TestDrive "$Name.score.json"
            @{ $Property = @($results) } | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $file -Encoding utf8
            $file
        }
        $files = @(
            New-ScoreFile 'run-1' @($true, $false, $true)
            New-ScoreFile 'run-2' @($true, $false, $false)
            New-ScoreFile 'run-3' @($true, $true, $true)
            New-ScoreFile 'run-4' @($false, $false, $true)
        )
        $startFile = New-ScoreFile 'start' @($false, $true, $false) 'Results'
        $revealFile = Join-Path $TestDrive 'REVEAL.md'
        @(
            '| Check | Real name | Routes |', '|---|---|---|'
            '| check_01 | Moves tasks | POST /x |'
            '| check_02 | Keeps DONE | POST /x |'
            '| DROPPED (review) check_03 | Unfair | POST /x |'
        ) | Set-Content -LiteralPath $revealFile -Encoding utf8
        $runMap = @{ 'run-1' = 'oneshot'; 'run-2' = 'oneshot'; 'run-3' = 'process'; 'run-4' = 'process' }
        $script:Table = Export-CheckPassRates -ScoreFiles $files -RunMap $runMap -RevealPath $revealFile -StartScorePath $startFile
    }

    It 'writes the header' {
        $Table | Should -Match '(?m)^\| Check \| Real name \| Start \| One-shot passed \| Process passed \|$'
    }

    It 'counts passes per cell and shows the start result' {
        $Table | Should -Match '(?m)^\| check_01 \| Moves tasks \| fail \| 2/2 \| 1/2 \|$'
        $Table | Should -Match '(?m)^\| check_02 \| Keeps DONE \| pass \| 0/2 \| 1/2 \|$'
    }

    It 'skips dropped checks' {
        $Table | Should -Not -Match 'check_03'
    }
}
