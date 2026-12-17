# Builds the Spike 6 report tables (markdown) from a summary.json made by Get-CellSummary / Compare-Cells:
#   { <domain>: { <cellA>: { <metric>: { Median, Min, Max, Count } }, <cellB>: {...}, compare_<cellA>_vs_<cellB>: { <metric>: { Real, Reason } } } }
# One table per domain, in the layout of "What we learned (Spike 6)" in workshop/exercises/README.md.

$script:CellLabels = @{ oneshot = 'One-shot'; process = 'Process' }
$script:ReportRows = @(
    @{ Metric = 'HiddenPassed'; Label = 'Hidden checks passed (of {HiddenTotal})'; Format = 'N0' }
    @{ Metric = 'ExistingTestCount'; Label = 'Tests in the repo after the run'; Format = 'N0' }
    @{ Metric = 'ChangedCoverage'; Label = 'Coverage of changed classes, %'; Format = '0.0' }
    @{ Metric = 'CpdBlocks'; Label = 'CPD blocks (Δ vs `ex-start`)'; Format = 'N0'; DeltaMetric = 'CpdDelta' }
    @{ Metric = 'PmdViolations'; Label = 'PMD violations (Δ)'; Format = 'N0'; DeltaMetric = 'PmdDelta' }
    @{ Metric = 'LinesAdded'; Label = 'Lines added'; Format = 'N0' }
    @{ Metric = 'LinesRemoved'; Label = 'Lines removed'; Format = 'N0' }
    @{ Metric = 'FilesTouched'; Label = 'Files touched'; Format = 'N0' }
    @{ Metric = 'Cost'; Label = 'Cost, USD'; Format = '0.000' }
    @{ Metric = 'Minutes'; Label = 'Wall time, min'; Format = '0.00' }
    @{ Metric = 'TotalTokens'; Label = 'Total tokens'; Format = 'N0' }
    @{ Metric = 'OutputTokens'; Label = 'Output tokens'; Format = 'N0' }
)

function Get-CellLabel {
    param([string]$Cell)
    if ($script:CellLabels.ContainsKey($Cell)) { $script:CellLabels[$Cell] } else { $Cell }
}

function Format-Number {
    param([double]$Value, [string]$Format)
    $Value.ToString($Format, [Globalization.CultureInfo]::InvariantCulture)
}

function Format-MetricRange {
    param($Summary, [string]$Format, $DeltaSummary)
    $text = "$(Format-Number $Summary.Median $Format) [$(Format-Number $Summary.Min $Format)-$(Format-Number $Summary.Max $Format)]"
    if ($DeltaSummary) { $text += " (Δ $(Format-Number $DeltaSummary.Median 'N0'))" }
    $text
}

function Format-RealDifference {
    param($Comparison)
    if ($Comparison -and $Comparison.Real) { '**yes**' } else { 'no' }
}

function Get-DomainCellNames {
    param($Domain)
    @($Domain.PSObject.Properties.Name | Where-Object { $_ -notlike 'compare_*' })
}

function Get-DomainComparison {
    param($Domain)
    $Domain.PSObject.Properties | Where-Object { $_.Name -like 'compare_*' } | Select-Object -First 1 -ExpandProperty Value
}

function Get-TableRow {
    param($Row, $Cells, $Comparison)
    $summaries = $Cells | ForEach-Object { $_.Value.($Row.Metric) }
    if (@($summaries | Where-Object { $_ }).Count -ne $Cells.Count) { return $null }
    $label = $Row.Label.Replace('{HiddenTotal}', (Format-Number $Cells[0].Value.HiddenTotal.Median 'N0'))
    $columns = foreach ($cell in $Cells) {
        $delta = if ($Row.DeltaMetric) { $cell.Value.($Row.DeltaMetric) } else { $null }
        Format-MetricRange $cell.Value.($Row.Metric) $Row.Format $delta
    }
    "| $label | $($columns -join ' | ') | $(Format-RealDifference $Comparison.($Row.Metric)) |"
}

function Get-DomainTable {
    param([string]$DomainName, $Domain)
    $cells = @(Get-DomainCellNames $Domain | ForEach-Object { [pscustomobject]@{ Name = $_; Value = $Domain.$_ } })
    $comparison = Get-DomainComparison $Domain
    $header = "| Metric | $(($cells | ForEach-Object { Get-CellLabel $_.Name }) -join ' | ') | Real difference? |"
    $separator = "|---|$('---|' * $cells.Count)---|"
    $rows = foreach ($row in $script:ReportRows) { Get-TableRow $row $cells $comparison }
    @("### $((Get-Culture).TextInfo.ToTitleCase($DomainName))", '', $header, $separator) + @($rows | Where-Object { $_ }) + ''
}

function Export-ReportTables {
    param([Parameter(Mandatory)][string]$SummaryPath)

    $summary = Get-Content -LiteralPath $SummaryPath -Raw | ConvertFrom-Json
    $sections = foreach ($domain in $summary.PSObject.Properties) { Get-DomainTable $domain.Name $domain.Value }
    ($sections -join "`n").TrimEnd() + "`n"
}

function Get-RevealChecks {
    param([string]$RevealPath)
    foreach ($line in Get-Content -LiteralPath $RevealPath) {
        if ($line -match '^\|\s*(check_\d+)\s*\|\s*([^|]*?)\s*\|') { [pscustomobject]@{ Check = $Matches[1]; RealName = $Matches[2] } }
    }
}

function Get-CheckPassMap {
    param([string]$ScorePath, [string]$Property)
    $score = Get-Content -LiteralPath $ScorePath -Raw | ConvertFrom-Json
    $map = @{}
    foreach ($result in $score.$Property) { $map[$result.Name] = [bool]$result.Passed }
    $map
}

function Format-CellPassCount {
    param([string]$Check, $Scores)
    $passed = @($Scores | Where-Object { $_[$Check] }).Count
    "$passed/$(@($Scores).Count)"
}

function Export-CheckPassRates {
    param(
        [Parameter(Mandatory)][string[]]$ScoreFiles,
        [Parameter(Mandatory)][hashtable]$RunMap,
        [Parameter(Mandatory)][string]$RevealPath,
        [string]$StartScorePath
    )

    $scoresByCell = @{ oneshot = @(); process = @() }
    foreach ($file in $ScoreFiles) {
        $run = [IO.Path]::GetFileName($file) -replace '\.score\.json$', ''
        $cell = $RunMap[$run]
        if ($cell) { $scoresByCell[$cell] += , (Get-CheckPassMap $file 'HiddenResults') }
    }
    $start = if ($StartScorePath) { Get-CheckPassMap $StartScorePath 'Results' } else { @{} }

    $lines = @('| Check | Real name | Start | One-shot passed | Process passed |', '|---|---|---|---|---|')
    foreach ($check in Get-RevealChecks $RevealPath) {
        $startText = if (-not $start.ContainsKey($check.Check)) { '-' } elseif ($start[$check.Check]) { 'pass' } else { 'fail' }
        $lines += "| $($check.Check) | $($check.RealName) | $startText | $(Format-CellPassCount $check.Check $scoresByCell.oneshot) | $(Format-CellPassCount $check.Check $scoresByCell.process) |"
    }
    ($lines -join "`n") + "`n"
}
