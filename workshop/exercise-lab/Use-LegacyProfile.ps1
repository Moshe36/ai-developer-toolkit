# Spike 7 profile: dot-source after Invoke-Stage.ps1 to switch the pipeline to the legacy-code setup.
if (-not (Get-Command Invoke-SolutionStage -ErrorAction SilentlyContinue)) { . (Join-Path $PSScriptRoot 'Invoke-Stage.ps1') }
if (-not (Get-Command Invoke-MeasuredRun -ErrorAction SilentlyContinue)) { . (Join-Path $PSScriptRoot 'Invoke-MeasuredRuns.ps1') }
$script:LegacyPromptDir = Join-Path $PSScriptRoot 'prompts\legacy'

$script:DefaultLabRoot = 'C:\Users\moshemoa\exercise-lab-legacy'
$script:Spike6LabRoot = 'C:\Users\moshemoa\exercise-lab'
$script:SeedPromptTemplate = Join-Path $script:LegacyPromptDir 's0-seed.md'
$script:SolutionPromptTemplate = Join-Path $script:LegacyPromptDir 's4-solution.md'
$script:PersonasFile = Join-Path $script:LegacyPromptDir 'personas.json'
$script:BudgetCapUsd = 40.46
$script:MaxFixRounds = 3
$script:MaxUnitAttempts = 2
$script:MinMainClasses = 25
$script:MaxMainClasses = 400
$script:StrictSolution = $true
$script:DefaultRunsRoot = 'C:\Users\moshemoa\exercise-runs-legacy'
$script:BadPracticesText = ([IO.File]::ReadAllText((Join-Path $script:LegacyPromptDir 'bad-practices.md'))).Trim()
$script:DomainPackages = @{ tasks = 'com.example.tasktracker'; library = 'com.example.library' }

function Get-Timeline {
    param([Parameter(Mandatory)][string]$Domain)
    $path = Join-Path $script:LegacyPromptDir "timeline-$Domain.json"
    , @(Get-Content -LiteralPath $path -Raw | ConvertFrom-Json)
}

function Get-TimelineProblem {
    param([Parameter(Mandatory)][object[]]$Timeline)
    $units = @($Timeline)
    foreach ($u in $units) {
        if ($u.kind -eq 'ticket' -and -not $u.ticket) { return "Ticket unit $($u.unit) has no ticket" }
        if ($u.kind -eq 'event' -and -not $u.event) { return "Event unit $($u.unit) has no event" }
        if ($u.event -eq 'hotfix' -and $u.branch) { return "Hotfix unit $($u.unit) must have branch=false" }
    }

    $tickets = @($units | Where-Object { $_.kind -eq 'ticket' } | ForEach-Object { $_.ticket })
    $expected = 1..24 | ForEach-Object { 'T{0:d2}' -f $_ }
    foreach ($id in $expected) {
        $count = @($tickets | Where-Object { $_ -eq $id }).Count
        if ($count -ne 1) { return "Ticket $id appears $count times, expected exactly once" }
    }
    if (($tickets -join ',') -ne ($expected -join ',')) { return 'Tickets T01-T24 are not in order' }

    $eventTypes = (Get-Content -LiteralPath (Join-Path $script:LegacyPromptDir 'events.json') -Raw | ConvertFrom-Json).PSObject.Properties.Name
    $usedEvents = @($units | Where-Object { $_.kind -eq 'event' } | ForEach-Object { $_.event })
    foreach ($type in $eventTypes) {
        if ($type -notin $usedEvents) { return "Event type '$type' is never used" }
    }
    foreach ($u in $units) {
        if ($u.kind -eq 'event' -and $u.event -notin $eventTypes) { return "Unit $($u.unit) has unknown event '$($u.event)'" }
    }

    for ($i = 0; $i -lt $units.Count; $i++) {
        $want = 'U{0:d2}' -f ($i + 1)
        if ($units[$i].unit -ne $want) { return "Unit at position $($i + 1) is '$($units[$i].unit)', expected $want" }
    }

    $personaNames = @(Get-Content -LiteralPath $script:PersonasFile -Raw | ConvertFrom-Json).name
    foreach ($u in $units) {
        if ($u.steps -lt 1 -or $u.steps -gt 4) { return "Unit $($u.unit) has steps=$($u.steps), expected 1 to 4" }
        if ($u.persona -notin $personaNames) { return "Unit $($u.unit) has unknown persona '$($u.persona)'" }
    }
    $null
}
