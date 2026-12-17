# Spike 8 reviewer stage: a fresh session judges every hidden check fair or flagged; flagged checks are dropped.
$script:ReviewFileName = 'review.md'
$script:ReviewEstimateUsd = 1.00
$script:DroppedByReviewMark = 'DROPPED (review)'

# check id -> 'fair' | 'flagged' from the rows of the review table
function ConvertFrom-ReviewTable {
    param([Parameter(Mandatory)][string]$Text)

    $verdicts = @{}
    foreach ($row in [regex]::Matches($Text, '(?m)^\|\s*[`*]*(check_\d{2})[`*]*\s*\|\s*([^|\r\n]*?)\s*\|')) {
        $checkId = $row.Groups[1].Value
        $verdict = $row.Groups[2].Value.Trim('`', '*', ' ').ToLowerInvariant()
        if ($verdict -notin 'fair', 'flagged') { throw "Review incomplete: unknown verdict '$($row.Groups[2].Value)' for $checkId" }
        if ($verdicts.ContainsKey($checkId)) { throw "Review incomplete: $checkId has more than one row" }
        $verdicts[$checkId] = $verdict
    }
    $verdicts
}

function Get-FlaggedCheckIds {
    param([Parameter(Mandatory)][hashtable]$Verdicts, [Parameter(Mandatory)][string[]]$CheckIds)

    $missing = @($CheckIds | Where-Object { -not $Verdicts.ContainsKey($_) })
    if ($missing.Count -gt 0) { throw "Review incomplete: no verdict for $($missing -join ', ')" }
    @($CheckIds | Where-Object { $Verdicts[$_] -eq 'flagged' })
}

function Add-ReviewDroppedMarks {
    param([Parameter(Mandatory)][string]$RevealText, [Parameter(Mandatory)][string[]]$CheckIds)

    $marked = $RevealText
    foreach ($checkId in $CheckIds) {
        $marked = [regex]::Replace($marked, '(?m)^(\|\s*)([`*]*' + $checkId + '\b)', "`${1}$($script:DroppedByReviewMark) `${2}")
    }
    $lines = foreach ($checkId in $CheckIds) { "- ${checkId}: flagged by the reviewer" }
    "$($marked.TrimEnd())`n`n## Dropped checks (review)`n`nThese checks were removed because the reviewer judged them unfair.`n`n$($lines -join "`n")`n"
}

function Get-ReviewPrompt {
    param([Parameter(Mandatory)][string]$TicketText, [Parameter(Mandatory)][string]$RevealText)

    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:ReviewPromptTemplate)) -Values @{ TICKET = $TicketText.TrimEnd(); REVEAL = $RevealText.TrimEnd() }
}

function Copy-ChecksIntoReviewClone {
    param([Parameter(Mandatory)][string]$ChecksDir, [Parameter(Mandatory)][string]$CloneDir)

    $package = ([IO.File]::ReadAllText((Join-Path $ChecksDir 'package.txt'))).Trim()
    $testPackageDir = Join-Path $CloneDir ('src\test\java\' + $package.Replace('.', '\'))
    New-Item -ItemType Directory -Path $testPackageDir -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $ChecksDir $script:CheckFileName) -Destination $testPackageDir
}

function Invoke-CheckReviewStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun}
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $checksDir = Join-Path $domainRoot 'checks'
    $cloneDir = Join-Path $domainRoot 'work\s4-review'
    $budgetDir = Join-Path $LabRoot 'exports'
    $exportDir = Join-Path $budgetDir "$Domain\s4"
    $sourceFile = Join-Path $checksDir $script:CheckFileName
    $revealFile = Join-Path $checksDir $script:RevealFileName
    $reviewTarget = Join-Path $checksDir $script:ReviewFileName

    if (Test-Path -LiteralPath $reviewTarget) { throw "Folder is not empty: $reviewTarget already exists (delete it to review again)" }
    if (-not (Test-Path -LiteralPath $sourceFile)) { throw "No checks at $checksDir (run the check stage first)" }

    $ticketText = Read-ExerciseTicket -DomainRoot $domainRoot
    $revealText = [IO.File]::ReadAllText($revealFile)
    $title = Get-FreshSessionTitle -ExportDir $exportDir -BaseTitle "$Domain-s4-review"

    New-StartClone -HistoryDir (Join-Path $domainRoot 'history') -Destination $cloneDir
    try {
        Copy-ChecksIntoReviewClone -ChecksDir $checksDir -CloneDir $cloneDir
        $promptFile = Join-Path $domainRoot "prompts\$title.md"
        Write-PromptFile -Path $promptFile -Text (Get-ReviewPrompt -TicketText $ticketText -RevealText $revealText)
        $session = Invoke-BudgetedLaunch -Launcher $LauncherScript -BudgetDir $budgetDir -Estimate $script:ReviewEstimateUsd `
            -LaunchArguments @{ WorkDir = $cloneDir; PromptFile = $promptFile; Title = $title; ExportDir = $exportDir }
        Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $cloneDir

        $reviewFile = Join-Path $cloneDir $script:ReviewFileName
        if (-not (Test-Path -LiteralPath $reviewFile)) { throw "Review incomplete: the reviewer did not write $($script:ReviewFileName)" }
        $reviewText = [IO.File]::ReadAllText($reviewFile)

        $source = [IO.File]::ReadAllText($sourceFile)
        $checkIds = @(Get-CheckIds -Source $source)
        $flagged = @(Get-FlaggedCheckIds -Verdicts (ConvertFrom-ReviewTable -Text $reviewText) -CheckIds $checkIds)
        $remaining = $checkIds.Count - $flagged.Count
        if ($remaining -lt $script:MinChecks) {
            throw "Too few checks after review: $remaining of $($checkIds.Count) remain (at least $($script:MinChecks) are needed); flagged: $($flagged -join ', ')"
        }

        $utf8 = [Text.UTF8Encoding]::new($false)
        if ($flagged.Count -gt 0) {
            $newSource = Remove-CheckMethods -Source $source -CheckIds $flagged
            $newReveal = Add-ReviewDroppedMarks -RevealText $revealText -CheckIds $flagged
            [IO.File]::WriteAllText($sourceFile, $newSource, $utf8)
            [IO.File]::WriteAllText($revealFile, $newReveal, $utf8)
        }
        Copy-Item -LiteralPath $reviewFile -Destination $reviewTarget
        Write-Host "$Domain review: $($flagged.Count) of $($checkIds.Count) checks flagged and dropped, session cost `$$($session.Cost), $($session.Minutes) min"
    }
    finally {
        Remove-FolderQuietly -Path $cloneDir
    }
    $checksDir
}
