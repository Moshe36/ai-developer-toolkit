# Spike 8 profile: the legacy setup with rules-only tickets, a touchpoint ticket gate and impact-based checks.
. (Join-Path $PSScriptRoot 'Use-LegacyProfile.ps1')
. (Join-Path $PSScriptRoot 'Invoke-ReviewStage.ps1')
$script:Spike8PromptDir = Join-Path $PSScriptRoot 'prompts\spike8'

$script:DefaultLabRoot = 'C:\Users\moshemoa\exercise-lab-spike8'
$script:DefaultRunsRoot = 'C:\Users\moshemoa\exercise-runs-spike8'
$script:LegacyLabRoot = 'C:\Users\moshemoa\exercise-lab-legacy'
$script:BudgetCapUsd = 35
$script:StrictSolution = $true
$script:TicketPromptTemplate = Join-Path $script:Spike8PromptDir 's3-exercise-pm.md'
$script:CheckAuthorPromptTemplate = Join-Path $script:Spike8PromptDir 's4-check-author.md'
$script:ReviewPromptTemplate = Join-Path $script:Spike8PromptDir 's4-review.md'
$script:IntentDir = $script:Spike8PromptDir
$script:DenylistDir = $script:Spike8PromptDir
$script:ImpactFileName = 'impact.md'
$script:RevealColumns = 'Check | Real name | Routes | Rule | Targets (code path or collision) | Evidence | Why it is fair'

# A full clone (all tags) of the legacy history, so every stage reads `ex-start` from the Spike 8 lab root.
function New-Spike8Lab {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [string]$SourceRoot = $script:LegacyLabRoot
    )

    $destination = Join-Path $LabRoot "$Domain\history"
    if (Test-Path -LiteralPath (Join-Path $destination '.git')) { return $destination }
    Assert-FolderIsFree -Path $destination
    & git clone -q --no-hardlinks -c core.autocrlf=false (Join-Path $SourceRoot "$Domain\history") $destination
    if ($LASTEXITCODE -ne 0) { throw "git clone of the $Domain history failed" }
    & git -C $destination rev-parse -q --verify "refs/tags/$($script:StartTag)" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "The $Domain history has no $($script:StartTag) tag" }
    $destination
}
