# Spike 7 history engine: grows the history from a fixed timeline of tickets and life events.
# Dot-source after Invoke-Stage.ps1 and Use-LegacyProfile.ps1.
#
# Each unit is one session that works in 1-4 steps; every step is gated (build, then the API contract) and committed
# with `Unit: Uxx` (+ `Ticket: Tnn`) trailers. Branch units run on feature/ or refactor/ branches merged into main with
# --no-ff. The merge commit message is a fixed "Merge branch '<name>'" plus the Unit trailer (no LLM turn), so a
# complete branch unit is recognisable from main alone.

. (Join-Path $PSScriptRoot 'New-ContractSuites.ps1')

$script:LegacyMainBranch = 'main'

function Get-UnitTrailer {
    param([string]$Repo, [string]$Sha)
    ((& git -C $Repo show -s '--format=%(trailers:key=Unit,valueonly)' $Sha) -join '').Trim()
}

function Test-IsMergeCommit {
    param([string]$Repo, [string]$Sha)
    @(((& git -C $Repo show -s --format=%P $Sha) -join '').Trim() -split ' ').Count -gt 1
}

# Newest-first list of {Unit, Sha} for every first-parent main commit whose unit is complete.
function Get-CompleteUnitCommits {
    param([Parameter(Mandatory)][string]$Repo, [object[]]$Timeline)

    $stepsByUnit = @{}
    foreach ($unit in @($Timeline)) { $stepsByUnit[$unit.unit] = [int]$unit.steps }
    $commits = @(& git -C $Repo rev-list --first-parent --reverse "$($script:SeedTag)..$($script:LegacyMainBranch)")
    $stepCount = @{}
    foreach ($sha in $commits) {
        $unit = Get-UnitTrailer -Repo $Repo -Sha $sha
        if (-not $unit) { continue }
        $isComplete = if (Test-IsMergeCommit -Repo $Repo -Sha $sha) { $true } else {
            $stepCount[$unit] = 1 + [int]$stepCount[$unit]
            -not $stepsByUnit.ContainsKey($unit) -or $stepCount[$unit] -ge $stepsByUnit[$unit]
        }
        if ($isComplete) { [pscustomobject]@{ Unit = $unit; Sha = $sha } }
    }
}

function Get-CommittedUnitCount {
    param([Parameter(Mandatory)][string]$Repo, [object[]]$Timeline)

    $last = @(Get-CompleteUnitCommits -Repo $Repo -Timeline $Timeline) | Select-Object -Last 1
    if (-not $last) { return 0 }
    [int]($last.Unit -replace '\D')
}

function Invoke-Git {
    param([string]$Repo)
    & git -C $Repo @script:GitIdentity @args
    if ($LASTEXITCODE -ne 0) { throw "git $($args -join ' ') failed in $Repo" }
}

function Remove-NonMainBranches {
    param([string]$Repo)
    foreach ($branch in @(& git -C $Repo branch --format='%(refname:short)')) {
        if ($branch -ne $script:LegacyMainBranch) { Invoke-Git $Repo branch -q -D $branch }
    }
}

# Back to a clean main at $Commit, with no branch left over from a stopped unit.
function Reset-MainTo {
    param([string]$Repo, [string]$Commit)
    Invoke-Git $Repo reset -q --hard
    Invoke-Git $Repo clean -q -fdx
    Invoke-Git $Repo switch -q -f $script:LegacyMainBranch
    Invoke-Git $Repo reset -q --hard $Commit
    Remove-NonMainBranches -Repo $Repo
    New-RunTempDirectory -WorkDir $Repo | Out-Null
}

function Get-UnitBranchName {
    param([Parameter(Mandatory)]$Unit)
    $prefix = if ($Unit.kind -eq 'ticket') { 'feature' } else { 'refactor' }
    $slug = (($Unit.area.ToLowerInvariant() -replace '[^a-z0-9]+', '-').Trim('-'))
    if ($slug.Length -gt 30) { $slug = $slug.Substring(0, 30).Trim('-') }
    "$prefix/$($Unit.unit.ToLowerInvariant())-$slug"
}

# The ticket each unit's API contract comes from: its own for ticket units, the last finished one for events.
function Get-LastFinishedTicket {
    param([object[]]$Timeline, [int]$Index)
    $previous = @($Timeline | Select-Object -First $Index | Where-Object { $_.kind -eq 'ticket' }) | Select-Object -Last 1
    if ($previous) { $previous.ticket } else { 'seed' }
}

function Get-ApiContractText {
    param([string]$Spike6History, [string]$Revision)
    $sha = Get-Spike6Revision -Spike6History $Spike6History -TicketId $Revision
    (& git -C $Spike6History show "${sha}:docs/api.md") -join "`n"
}

function Get-LegacyTemplate {
    param([string]$Name)
    [IO.File]::ReadAllText((Join-Path $script:LegacyPromptDir $Name))
}

function Get-UnitFirstPrompt {
    param($Unit, $Persona, [string]$ApiContract, $Ticket)
    $values = @{ PERSONA = $Persona.text; BAD_PRACTICES = (Get-LegacyTemplate 'bad-practices.md').Trim(); API_CONTRACT = $ApiContract; STEPS = "$($Unit.steps)" }
    if ($Unit.kind -eq 'ticket') {
        $values.TICKET = "# $($Ticket.Title)`n`n$($Ticket.Body)"
        return Expand-PromptTemplate -Template (Get-LegacyTemplate 'ticket.md') -Values $values
    }
    $events = Get-LegacyTemplate 'events.json' | ConvertFrom-Json
    $values.EVENT = $events.($Unit.event)
    $values.AREA = $Unit.area
    Expand-PromptTemplate -Template (Get-LegacyTemplate 'event.md') -Values $values
}

function Get-UnusedSessionTitle {
    param([string]$ExportDir, [string]$BaseTitle, [string[]]$Used)
    $title = Get-FreshSessionTitle -ExportDir $ExportDir -BaseTitle $BaseTitle
    $attempt = 0
    while ($title -in $Used -or (Test-Path -LiteralPath (Join-Path $ExportDir "$title.json"))) {
        $attempt++
        $title = "$BaseTitle-retry-$attempt"
    }
    $title
}

function Invoke-StepGates {
    param([hashtable]$Session, [string]$SuiteDir, [int]$Step)
    $context = $Session.Context
    while ($true) {
        $build = & $context.BuildRunner -WorkDir $context.HistoryDir
        $failure = if (-not $build.Passed) { @{ Kind = 'build'; Result = $build } }
        elseif ($SuiteDir) {
            $contract = & $context.ContractRunner -WorkDir $context.HistoryDir -SuiteDir $SuiteDir
            if (-not $contract.Passed) { @{ Kind = 'contract'; Result = $contract } }
        }
        if (-not $failure) { return }
        # The cap covers the whole session, not each step.
        if ($Session.FixRounds -ge $script:MaxFixRounds) { throw "$($failure.Kind) gate red on step $Step after $($script:MaxFixRounds) fix rounds in the session:`n$($failure.Result.Output)" }
        $Session.FixRounds++
        $fixPrompt = Join-Path $context.PromptDir "s2-$($Session.Unit)-step$Step-fix-$($Session.FixRounds).md"
        if ($failure.Kind -eq 'build') { Write-SeedFixPrompt -Path $fixPrompt -BuildOutput $failure.Result.Output }
        else { Write-ContractFixPrompt -Path $fixPrompt -Result $failure.Result }
        Send-SessionPrompt -Session $Session -PromptFile $fixPrompt
    }
}

function Send-SessionPrompt {
    param([hashtable]$Session, [string]$PromptFile)
    $launch = @{ WorkDir = $Session.Context.HistoryDir; Title = $Session.Title; ExportDir = $Session.Context.ExportDir; PromptFile = $PromptFile }
    if ($Session.Id) { $launch.ContinueSessionId = $Session.Id }
    $result = Invoke-BudgetedLaunch -Launcher $Session.Context.Launcher -BudgetDir $Session.Context.BudgetDir -LaunchArguments $launch
    $Session.Id = $result.SessionId
    $Session.Last = $result
}

function Save-StepSnapshot {
    param([string]$Repo)
    Invoke-Git $Repo add -A
    & git -C $Repo diff --cached --quiet
    if ($LASTEXITCODE -eq 0) { throw 'nothing to commit: the step changed no file' }
}

# The commit-message turn is not gated, so anything it changed is dropped. Ignored files (.tmp, target) stay.
function Clear-UnstagedChanges {
    param([string]$Repo)
    Invoke-Git $Repo reset -q --hard HEAD
    Invoke-Git $Repo clean -q -fd
}

function Restore-Snapshot {
    param([string]$Repo, [string]$Head, [string]$Tree)
    Invoke-Git $Repo reset -q --soft $Head
    Invoke-Git $Repo read-tree $Tree
}

function Save-UnitCommit {
    param([string]$Repo, [string]$Message, $Unit)
    $trailers = @('-m', "Unit: $($Unit.unit)")
    if ($Unit.kind -eq 'ticket') { $trailers = @('-m', "Unit: $($Unit.unit)`nTicket: $($Unit.ticket)") }
    Invoke-Git $Repo commit -q -m $Message @trailers
    Clear-UnstagedChanges -Repo $Repo
    (& git -C $Repo rev-parse --short HEAD) -join ''
}

function Invoke-UnitAttempt {
    param($Unit, [int]$Index, [hashtable]$Context, [string]$Title)

    $repo = $Context.HistoryDir
    $persona = $Context.Personas | Where-Object { $_.name -eq $Unit.persona } | Select-Object -First 1
    if (-not $persona) { throw "Unknown persona '$($Unit.persona)'" }
    $lastTicket = Get-LastFinishedTicket -Timeline $Context.Timeline -Index $Index
    $contractRevision = if ($Unit.kind -eq 'ticket') { $Unit.ticket } else { $lastTicket }
    $ticket = if ($Unit.kind -eq 'ticket') { $Context.Tickets | Where-Object { ('T{0:D2}' -f $_.Number) -eq $Unit.ticket } | Select-Object -First 1 }
    if ($Unit.kind -eq 'ticket' -and -not $ticket) { throw "Ticket $($Unit.ticket) is not in the roadmap" }
    $branch = if ($Unit.branch) { Get-UnitBranchName -Unit $Unit }
    if ($branch) { Invoke-Git $repo switch -q -c $branch $script:LegacyMainBranch }

    $session = @{ Context = $Context; Title = $Title; Unit = $Unit.unit; Id = $null; Last = $null; FixRounds = 0 }
    $firstPrompt = Join-Path $Context.PromptDir "s2-$($Unit.unit).md"
    $apiText = Get-ApiContractText -Spike6History $Context.Spike6History -Revision $contractRevision
    Write-PromptFile -Path $firstPrompt -Text (Get-UnitFirstPrompt -Unit $Unit -Persona $persona -ApiContract $apiText -Ticket $ticket)
    Send-SessionPrompt -Session $session -PromptFile $firstPrompt

    $commits = [System.Collections.Generic.List[string]]::new()
    $steps = [int]$Unit.steps
    for ($step = 1; $step -le $steps; $step++) {
        $isTicketFinalStep = $Unit.kind -eq 'ticket' -and $step -eq $steps
        $suiteRevision = if ($isTicketFinalStep) { $Unit.ticket } elseif ($Unit.kind -eq 'event') { $lastTicket }
        $suiteDir = if ($suiteRevision) { Get-ContractSuiteDir -LabRoot $Context.LabRoot -Domain $Context.Domain -Revision $suiteRevision }
        Invoke-StepGates -Session $session -SuiteDir $suiteDir -Step $step
        Save-StepSnapshot -Repo $repo
        $snapshotTree = (& git -C $repo write-tree) -join ''
        $snapshotHead = (& git -C $repo rev-parse HEAD) -join ''

        $messagePrompt = Join-Path $Context.PromptDir "s2-$($Unit.unit)-step$step-message.md"
        Write-PromptFile -Path $messagePrompt -Text (Expand-PromptTemplate -Template (Get-LegacyTemplate 'commit-message.md') -Values @{ PERSONA = $persona.text })
        Send-SessionPrompt -Session $session -PromptFile $messagePrompt
        $message = Get-CommitMessage -SessionAnswer (Get-LastAssistantText -ExportPath $session.Last.ExportPath) -FallbackTitle "$($Unit.unit) step $step"
        Restore-Snapshot -Repo $repo -Head $snapshotHead -Tree $snapshotTree
        $commits.Add((Save-UnitCommit -Repo $repo -Message $message -Unit $Unit))

        if ($step -lt $steps) {
            $nextPrompt = Join-Path $Context.PromptDir "s2-$($Unit.unit)-step$($step + 1).md"
            Write-PromptFile -Path $nextPrompt -Text (Expand-PromptTemplate -Template (Get-LegacyTemplate 'step-next.md') -Values @{ STEP = "$($step + 1)"; STEPS = "$steps" })
            Send-SessionPrompt -Session $session -PromptFile $nextPrompt
        }
    }

    if ($branch) {
        Invoke-Git $repo switch -q $script:LegacyMainBranch
        Invoke-Git $repo merge -q --no-ff -m "Merge branch '$branch'" -m "Unit: $($Unit.unit)" $branch
        Invoke-Git $repo branch -q -d $branch
        $commits.Add(((& git -C $repo rev-parse --short HEAD) -join ''))
    }

    Assert-IsolationAuditPassed -ExportPath $session.Last.ExportPath -AllowedRoot $repo
    [pscustomobject]@{
        Unit = $Unit.unit; Kind = $Unit.kind; Ticket = $Unit.ticket; Event = $Unit.event; Persona = $Unit.persona
        Branch = $branch; Steps = $steps; Commits = $commits.ToArray(); FixRounds = $session.FixRounds; Attempts = 1
        Cost = $session.Last.Cost; Minutes = $session.Last.Minutes
    }
}

function Invoke-LegacyHistoryStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [string]$Spike6LabRoot = $script:Spike6LabRoot,
        [object[]]$Timeline,
        [scriptblock]$Launcher = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$ContractRunner = ${function:Test-ApiContract},
        [scriptblock]$CpdCounter = ${function:Get-CpdBlockCount},
        [switch]$Resume
    )

    if (-not $Timeline) { $Timeline = Get-Timeline -Domain $Domain }
    $Timeline = @($Timeline)
    $domainRoot = Join-Path $LabRoot $Domain
    $seedDir = Join-Path $domainRoot 'seed'
    $historyDir = Join-Path $domainRoot 'history'
    $promptDir = Join-Path $domainRoot 'prompts'
    $budgetDir = Join-Path $LabRoot 'exports'
    $unitLogFile = Join-Path $domainRoot 'history-units.json'
    $tickets = @('tickets.md', 'tickets-2.md' | ForEach-Object { Get-RoadmapTickets -Path (Join-Path $domainRoot "roadmap\$_") })
    if ($tickets.Count -eq 0) { throw "No roadmap tickets in $domainRoot\roadmap" }

    $unitLog = [System.Collections.Generic.List[object]]::new()
    $committedCount = 0
    if ($Resume -and (Test-Path -LiteralPath (Join-Path $historyDir '.git'))) {
        $last = @(Get-CompleteUnitCommits -Repo $historyDir -Timeline $Timeline) | Select-Object -Last 1
        $committedCount = if ($last) { 1 + [array]::IndexOf([string[]]@($Timeline.unit), [string]$last.Unit) } else { 0 }
        if ($last -and $committedCount -eq 0) { throw "Unit $($last.Unit) on main is not in the timeline" }
        $resetTarget = if ($last) { $last.Sha } else { (& git -C $historyDir rev-parse "$($script:SeedTag)^{commit}") -join '' }
        Reset-MainTo -Repo $historyDir -Commit $resetTarget
        if (Test-Path -LiteralPath $unitLogFile) {
            $doneUnits = @($Timeline | Select-Object -First $committedCount | ForEach-Object { $_.unit })
            $unitLog.AddRange([object[]]@(Get-Content -LiteralPath $unitLogFile -Raw | ConvertFrom-Json | Where-Object { $_.Unit -in $doneUnits }))
        }
        Write-Host "$Domain legacy history: resuming after $committedCount complete unit(s)"
    }
    else {
        Assert-FolderIsFree -Path $historyDir
        & git clone -q --no-hardlinks $seedDir $historyDir
        if ($LASTEXITCODE -ne 0) { throw "git clone of $seedDir failed" }
    }
    New-Item -ItemType Directory -Path $promptDir -Force | Out-Null
    New-RunTempDirectory -WorkDir $historyDir | Out-Null

    $context = @{
        Domain = $Domain; LabRoot = $LabRoot; HistoryDir = $historyDir; PromptDir = $promptDir; BudgetDir = $budgetDir
        ExportDir = Join-Path $budgetDir "$Domain\s2"; Launcher = $Launcher; BuildRunner = $BuildRunner; ContractRunner = $ContractRunner
        Spike6History = Join-Path $Spike6LabRoot "$Domain\history"; Timeline = $Timeline; Tickets = $tickets; Personas = Get-Personas
    }

    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        $usedTitles = [System.Collections.Generic.List[string]]::new()
        for ($index = $committedCount; $index -lt $Timeline.Count; $index++) {
            $unit = $Timeline[$index]
            $startCommit = (& git -C $historyDir rev-parse $script:LegacyMainBranch) -join ''
            $entry = $null
            for ($attempt = 1; -not $entry; $attempt++) {
                $title = Get-UnusedSessionTitle -ExportDir $context.ExportDir -BaseTitle "$Domain-s2-$($unit.unit)" -Used $usedTitles
                $usedTitles.Add($title)
                try {
                    $entry = Invoke-UnitAttempt -Unit $unit -Index $index -Context $context -Title $title
                    $entry.Attempts = $attempt
                }
                catch {
                    if ($_.Exception.Message -like 'Cost budget refused*') { throw }
                    if ($attempt -ge $script:MaxUnitAttempts) { throw "history stopped at $($unit.unit): $($_.Exception.Message)" }
                    Write-Host "$Domain $($unit.unit) attempt $attempt failed, retrying with a fresh session: $($_.Exception.Message)"
                    Reset-MainTo -Repo $historyDir -Commit $startCommit
                }
            }
            $unitLog.Add($entry)
            Save-JsonFile -Path $unitLogFile -Value $unitLog.ToArray()
            if ($unit.ticket -eq 'T12') { Invoke-Git $historyDir tag -f 'history-12' | Out-Null }
            Write-Host "$Domain $($entry.Unit) [$($entry.Persona)]: $($entry.Commits.Count) commit(s), $($entry.FixRounds) fix round(s), attempt $($entry.Attempts), `$$($entry.Cost)"
        }

        & git -C $historyDir rev-parse --verify -q "refs/tags/$($script:StartTag)" *> $null
        if ($LASTEXITCODE -ne 0) { Invoke-Git $historyDir tag $script:StartTag }
        $report = Get-HistoryReport -Repo $historyDir -BuildRunner $BuildRunner -CpdCounter $CpdCounter
        Save-JsonFile -Path (Join-Path $domainRoot 'history-report.json') -Value $report
    }
    $historyDir
}
