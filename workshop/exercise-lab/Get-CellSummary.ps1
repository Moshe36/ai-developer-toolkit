function Test-IsNumber {
    param($Value)
    $Value -is [double] -or $Value -is [int] -or $Value -is [long] -or $Value -is [decimal]
}

function Get-Median {
    param([Parameter(Mandatory)][double[]]$Values)
    $sorted = @($Values | Sort-Object)
    $middle = [int][math]::Floor($sorted.Count / 2)
    if ($sorted.Count % 2 -eq 1) { return $sorted[$middle] }
    ($sorted[$middle - 1] + $sorted[$middle]) / 2
}

function Read-ScoreFiles {
    param([string[]]$ScoreFiles)
    @($ScoreFiles | ForEach-Object { Get-Content -LiteralPath $_ -Raw | ConvertFrom-Json })
}

function Get-NumericMetricNames {
    param($Scores)
    @($Scores | ForEach-Object { $_.PSObject.Properties } | Where-Object { Test-IsNumber $_.Value } |
            ForEach-Object Name | Select-Object -Unique)
}

function Get-MetricValues {
    param($Scores, [string]$Metric)
    @($Scores | ForEach-Object { $_.$Metric } | Where-Object { Test-IsNumber $_ } | ForEach-Object { [double]$_ })
}

# Metric name -> { Median; Min; Max; Count } over every numeric field of the score files. Nulls are skipped.
function Get-CellSummary {
    param([Parameter(Mandatory)][string[]]$ScoreFiles)

    $scores = Read-ScoreFiles $ScoreFiles
    $summary = [ordered]@{}
    foreach ($metric in Get-NumericMetricNames $scores) {
        $values = Get-MetricValues $scores $metric
        $summary[$metric] = [pscustomobject]@{
            Median = Get-Median $values
            Min    = ($values | Measure-Object -Minimum).Minimum
            Max    = ($values | Measure-Object -Maximum).Maximum
            Count  = $values.Count
        }
    }
    $summary
}

function Test-RangesDoNotOverlap {
    param($A, $B)
    $A.Max -lt $B.Min -or $B.Max -lt $A.Min
}

function Get-LargerRange {
    param($A, $B)
    [math]::Max($A.Max - $A.Min, $B.Max - $B.Min)
}

function Compare-Metric {
    param($A, $B)
    $medianGap = [math]::Abs($A.Median - $B.Median)
    $largerRange = Get-LargerRange $A $B
    if (Test-RangesDoNotOverlap $A $B) {
        return [pscustomobject]@{ Real = $true; Reason = "ranges do not overlap ($($A.Min)-$($A.Max) vs $($B.Min)-$($B.Max))" }
    }
    if ($medianGap -gt $largerRange) {
        return [pscustomobject]@{ Real = $true; Reason = "ranges overlap but the median gap $medianGap is larger than the larger range $largerRange" }
    }
    [pscustomobject]@{ Real = $false; Reason = "ranges overlap and the median gap $medianGap is not larger than the larger range $largerRange" }
}

# Real-difference rule (spec section 7): the ranges do not overlap (touching counts as overlap),
# or the medians differ by more than the larger of the two ranges.
function Compare-Cells {
    param([Parameter(Mandatory)]$A, [Parameter(Mandatory)]$B)

    $comparison = [ordered]@{}
    foreach ($metric in $A.Keys) {
        if (-not $B.Contains($metric)) { continue }
        $comparison[$metric] = Compare-Metric $A[$metric] $B[$metric]
    }
    $comparison
}
