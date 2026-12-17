# S5 measured runs and S6 scoring.
#
# Layout (see Invoke-Stage.ps1 for the facilitator side):
#   <RunsRoot>\<domain>\<cell>-<n>\          the run's own clone of the history at `ex-start`: no remote, no other tag
#   <RunsRoot>\<domain>\<cell>-<n>.score.json  written by Measure-Run
#   <RunsRoot>\<domain>\<cell>-<n>.run.json    outcome of the run: status, audit redos, costs, violations
#   <LabRoot>\<domain>\prompts\s5-<cell>-<n>.md the rendered prompt (frozen prompt + ticket); outside the run folder
#   <LabRoot>\exports\<domain>\s5\            session exports, one per attempt (redos get a -retry-<k> suffix)
#
# A measured run is ONE session: exactly the frozen prompt followed by the ticket, no fix rounds, no continuation.
# Every launch, audit and scoring step is an injectable scriptblock so the orchestration can be unit-tested with stubs.

if (-not (Get-Command Invoke-SolutionStage -ErrorAction SilentlyContinue)) { . (Join-Path $PSScriptRoot 'Invoke-Stage.ps1') }
. (Join-Path $PSScriptRoot 'Get-CellSummary.ps1')

if (-not $script:DefaultRunsRoot) { $script:DefaultRunsRoot = 'C:\Users\moshemoa\exercise-runs' }
$script:MeasuredRunEstimateUsd = 1.50
$script:MaxAuditRedos = 2
$script:MaxScoringRetries = 1
$script:CellPromptFiles = @{
    oneshot = (Join-Path $PSScriptRoot 'prompts\oneshot.md')
    process = (Join-Path $PSScriptRoot 'prompts\process.md')
}

function Get-MeasuredRunPrompt {
    param([Parameter(Mandatory)][ValidateSet('oneshot', 'process')][string]$Cell, [Parameter(Mandatory)][string]$TicketText)

    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:CellPromptFiles[$Cell])) -Values @{ TICKET = $TicketText }
}

function Read-RunMap {
    param([string]$MapFile)
    $map = [ordered]@{}
    if (Test-Path -LiteralPath $MapFile) {
        foreach ($entry in (Get-Content -LiteralPath $MapFile -Raw | ConvertFrom-Json).PSObject.Properties) { $map[$entry.Name] = $entry.Value }
    }
    $map
}

function New-UnusedNeutralName {
    param($Map)
    do { $name = 'run-{0:x4}' -f (Get-Random -Maximum 65536) } while ($Map.Values -contains $name)
    $name
}

# 'run-<4 hex>' for a cell and run number, remembered in <RunsRoot>\<domain>\run-map.json so reruns find the same folder.
function Get-NeutralRunName {
    param(
        [Parameter(Mandatory)][string]$Domain, [Parameter(Mandatory)][string]$Cell, [Parameter(Mandatory)][int]$Number,
        [string]$RunsRoot = $script:DefaultRunsRoot
    )

    $mapFile = Join-Path $RunsRoot "$Domain\run-map.json"
    $map = Read-RunMap $mapFile
    $key = "$Cell-$Number"
    if (-not $map.Contains($key)) {
        $map[$key] = New-UnusedNeutralName $map
        New-Item -ItemType Directory -Path (Split-Path $mapFile) -Force | Out-Null
        Save-JsonFile -Path $mapFile -Value $map
    }
    $map[$key]
}

function Get-GitLines {
    param([string]$Repo, [string[]]$GitArguments)
    @(& git -C $Repo @GitArguments 2>$null | Where-Object { $_ })
}

function Assert-RunCloneIsClean {
    param([Parameter(Mandatory)][string]$RunDir)

    $remotes = @(Get-GitLines $RunDir @('remote'))
    if ($remotes.Count -gt 0) { throw "Run clone $RunDir still has remote(s): $($remotes -join ', ')" }
    $tags = @(Get-GitLines $RunDir @('tag', '--list'))
    if ($tags.Count -ne 1 -or $tags[0] -cne $script:StartTag) {
        throw "Run clone $RunDir must have only the '$($script:StartTag)' tag but has: $($tags -join ', ')"
    }
    $head = (Get-GitLines $RunDir @('rev-parse', 'HEAD')) -join ''
    $start = (Get-GitLines $RunDir @('rev-parse', "refs/tags/$($script:StartTag)^{commit}")) -join ''
    if ($head -ne $start) { throw "Run clone $RunDir is not at $($script:StartTag)" }
}

function Remove-RunFolder {
    param([Parameter(Mandatory)][string]$Path)

    Remove-FolderQuietly -Path $Path
    if (Test-Path -LiteralPath $Path) { throw "Could not delete the run folder $Path" }
}

function Test-IsBudgetRefusal {
    param($ErrorRecord)
    $ErrorRecord.Exception.Message -like 'Cost budget refused*'
}

function Save-RunRecord {
    param([Parameter(Mandatory)]$Record, [Parameter(Mandatory)][string]$Path)
    Save-JsonFile -Path $Path -Value $Record
}

function Invoke-ScoringWithRetry {
    param([Parameter(Mandatory)][scriptblock]$Scorer, [Parameter(Mandatory)][hashtable]$ScoreArguments)

    $attempt = 0
    while ($true) {
        try {
            return [pscustomobject]@{ Score = (& $Scorer @ScoreArguments); Error = $null }
        }
        catch {
            if ($attempt -ge $script:MaxScoringRetries) { return [pscustomobject]@{ Score = $null; Error = $_.Exception.Message } }
            $attempt++
            Write-Warning "scoring failed, retrying once: $($_.Exception.Message)"
        }
    }
}

# One attempt: fresh clone, one budgeted session, isolation audit. Returns the session and the audit.
function Invoke-RunAttempt {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][int]$Number, [Parameter(Mandatory)][string]$Title)

    $runName = Get-NeutralRunName -Domain $Context.Domain -Cell $Context.Cell -Number $Number -RunsRoot $Context.RunsRoot
    $runDir = Join-Path $Context.RunsRoot "$($Context.Domain)\$runName"
    New-StartClone -HistoryDir $Context.HistoryDir -Destination $runDir
    Assert-RunCloneIsClean -RunDir $runDir

    $promptFile = Join-Path $Context.PromptDir "s5-$runName.md"
    Write-PromptFile -Path $promptFile -Text (Get-MeasuredRunPrompt -Cell $Context.Cell -TicketText $Context.TicketText)

    $session = Invoke-BudgetedLaunch -Launcher $Context.Launcher -BudgetDir $Context.BudgetDir -Estimate $script:MeasuredRunEstimateUsd `
        -LaunchArguments @{ WorkDir = $runDir; PromptFile = $promptFile; Title = $Title; ExportDir = $Context.ExportDir }
    $audit = & $Context.Auditor -ExportPath $session.ExportPath -AllowedRoot $runDir
    [pscustomobject]@{ RunDir = $runDir; Session = $session; Audit = $audit }
}

function Invoke-MeasuredRun {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][int]$Number)

    $name = Get-NeutralRunName -Domain $Context.Domain -Cell $Context.Cell -Number $Number -RunsRoot $Context.RunsRoot
    $recordFile = Join-Path $Context.RunsRoot "$($Context.Domain)\$name.run.json"
    $record = [ordered]@{
        Domain = $Context.Domain; Cell = $Context.Cell; N = $Number; Status = 'started'
        AuditRedos = 0; FailedAuditCost = 0.0; FailedAudits = @(); SessionCost = $null; Minutes = $null
        ExportPath = $null; ScoreFile = $null; Error = $null
    }

    while ($true) {
        $title = Get-FreshSessionTitle -ExportDir $Context.ExportDir -BaseTitle "$($Context.Domain)-s5-$name"
        try {
            $attempt = Invoke-RunAttempt -Context $Context -Number $Number -Title $title
        }
        catch {
            $record.Status = if (Test-IsBudgetRefusal $_) { 'budget-refused' } else { 'run-failed' }
            $record.Error = $_.Exception.Message
            if ($record.Status -eq 'budget-refused') { Remove-RunFolder -Path (Join-Path $Context.RunsRoot "$($Context.Domain)\$name") }
            Save-RunRecord -Record $record -Path $recordFile
            return [pscustomobject]$record
        }

        if ($attempt.Audit.Passed) { break }

        $record.FailedAuditCost += [double]$attempt.Session.Cost
        $record.FailedAudits += , ([pscustomobject]@{ Export = $attempt.Session.ExportPath; Cost = $attempt.Session.Cost; Violations = @($attempt.Audit.Violations) })
        if ($record.AuditRedos -ge $script:MaxAuditRedos) {
            $record.Status = 'audit-failed'
            $record.Error = "isolation audit failed $($record.FailedAudits.Count) times; the last run folder was kept"
            Save-RunRecord -Record $record -Path $recordFile
            return [pscustomobject]$record
        }
        $record.AuditRedos++
        Write-Warning "$($Context.Domain) $name failed the isolation audit (redo $($record.AuditRedos)): $(@($attempt.Audit.Violations) -join '; ')"
        Remove-RunFolder -Path $attempt.RunDir
    }

    $record.SessionCost = $attempt.Session.Cost
    $record.Minutes = $attempt.Session.Minutes
    $record.ExportPath = $attempt.Session.ExportPath
    $scoring = Invoke-ScoringWithRetry -Scorer $Context.Scorer -ScoreArguments @{
        Repo = $attempt.RunDir; ChecksDir = $Context.ChecksDir; ExportPath = $attempt.Session.ExportPath
    }
    if ($scoring.Error) {
        $record.Status = 'could-not-score'
        $record.Error = $scoring.Error
    }
    else {
        $record.Status = 'scored'
        $record.ScoreFile = Join-Path $Context.RunsRoot "$($Context.Domain)\$name.score.json"
    }
    Save-RunRecord -Record $record -Path $recordFile
    [pscustomobject]$record
}

function Test-RunAlreadyFinished {
    param([string]$RecordFile)

    if (-not (Test-Path -LiteralPath $RecordFile)) { return $false }
    (Get-Content -LiteralPath $RecordFile -Raw | ConvertFrom-Json).Status -in 'scored', 'could-not-score'
}

function Invoke-MeasuredRuns {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [Parameter(Mandatory)][ValidateSet('oneshot', 'process')][string]$Cell,
        [int]$Count = 5,
        [int[]]$Numbers = @(1..$Count),
        [string]$LabRoot = $script:DefaultLabRoot,
        [string]$RunsRoot = $script:DefaultRunsRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun},
        [scriptblock]$Auditor = ${function:Test-RunIsolation},
        [scriptblock]$Scorer = ${function:Measure-Run}
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $budgetDir = Join-Path $LabRoot 'exports'
    $context = @{
        Domain = $Domain; Cell = $Cell; RunsRoot = $RunsRoot; HistoryDir = Join-Path $domainRoot 'history'
        ChecksDir = Join-Path $domainRoot 'checks'; PromptDir = Join-Path $domainRoot 'prompts'; BudgetDir = $budgetDir
        ExportDir = Join-Path $budgetDir "$Domain\s5"; TicketText = Read-ExerciseTicket -DomainRoot $domainRoot
        Launcher = $LauncherScript; Auditor = $Auditor; Scorer = $Scorer
    }

    $records = [Collections.Generic.List[object]]::new()
    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        foreach ($number in $Numbers) {
            $runName = Get-NeutralRunName -Domain $Domain -Cell $Cell -Number $number -RunsRoot $RunsRoot
            $recordFile = Join-Path $RunsRoot "$Domain\$runName.run.json"
            if (Test-RunAlreadyFinished -RecordFile $recordFile) { continue }
            $record = Invoke-MeasuredRun -Context $context -Number $number
            $records.Add($record)
            Write-Host "$Domain $Cell-${number}: $($record.Status), cost `$$($record.SessionCost), $($record.Minutes) min, audit redos $($record.AuditRedos)"
            if ($record.Status -eq 'budget-refused') { Write-Warning "$Domain ${Cell}: stopping, the cost cap would be crossed"; break }
        }
    }
    $records.ToArray()
}
