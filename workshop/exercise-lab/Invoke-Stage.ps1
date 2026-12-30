# Stage functions of the simulated-history pipeline (S0 seed, S1 roadmap, S2 history, S3 ticket and S4 checks + solution).
#
# Every LLM launch goes through a -Launcher scriptblock (default: Invoke-CleanRun) so the orchestration can be
# unit-tested with a stub. Same for the Maven build (-BuildRunner).
#
# Layout under -LabRoot (default C:\Users\moshemoa\exercise-lab):
#   <domain>\seed\                    the seed repo (git, one commit "Initial seed", tag `seed`)
#   <domain>\prompts\                 rendered prompts; kept outside the seed so the agent never sees them
#   <domain>\roadmap\tickets.md       the 12-ticket roadmap (S1; the roadmap agent runs in this otherwise empty folder)
#   <domain>\history\                 the grown repo (S2; a clone of the seed, one commit per ticket, tag `ex-start`)
#   <domain>\history-report.json      class/test/CPD/commit summary of the history, for the human gate
#   <domain>\history-tickets.json     per-ticket persona, fix rounds, cost and commit
#   <domain>\exercise\ticket.md       the exercise ticket (S3; written by an agent in the empty folder work\s3-ticket)
#   <domain>\checks\                  HiddenChecksTest.java, package.txt, REVEAL.md (S4; the author works in a clone at work\s4-check-author)
#   <domain>\checks-superseded-<n>\   checks replaced by a blind rerun of the check author (kept for the record)
#   <domain>\solution\                solution.patch (git diff ex-start), solution.score.json, start-score.json, solution-report.json
#   <domain>\work\                    clones and folders the S3/S4 agents work in; deleted when a stage succeeds
#   exports\<domain>\<stage>\         session exports, one file per session (<domain>-<stage>-<name>.json).
#                                     exports\ is the single budget dir of the whole spike: the $50 cap is global
#                                     because Get-SpentCost is recursive.

. (Join-Path $PSScriptRoot 'Invoke-CleanRun.ps1')
. (Join-Path $PSScriptRoot 'Budget.ps1')
. (Join-Path $PSScriptRoot 'Test-RunIsolation.ps1')
. (Join-Path $PSScriptRoot 'Measure-Run.ps1')
. (Join-Path $PSScriptRoot 'Test-ApiContract.ps1')

$script:DefaultLabRoot = 'C:\Users\moshemoa\exercise-lab'
$script:SeedPromptTemplate = Join-Path $PSScriptRoot 'prompts\s0-seed.md'
$script:RoadmapPromptTemplate = Join-Path $PSScriptRoot 'prompts\s1-roadmap.md'
$script:DeveloperPromptTemplate = Join-Path $PSScriptRoot 'prompts\s2-developer.md'
$script:TicketPromptTemplate = Join-Path $PSScriptRoot 'prompts\s3-exercise-pm.md'
$script:CheckAuthorPromptTemplate = Join-Path $PSScriptRoot 'prompts\s4-check-author.md'
$script:SolutionPromptTemplate = Join-Path $PSScriptRoot 'prompts\s4-solution.md'
$script:PersonasFile = Join-Path $PSScriptRoot 'prompts\personas.json'
$script:SessionEstimateUsd = 1.00
$script:RoadmapEstimateUsd = 0.50
$script:TicketEstimateUsd = 0.50
$script:CheckAuthorEstimateUsd = 1.50
$script:SolutionEstimateUsd = 1.50
$script:MinChecks = 15
$script:MaxChecks = 25
$script:MaxBlindReruns = 1
$script:StrictSolution = $false
$script:MaxTicketRules = 8
$script:HttpRoutePattern = '\b(GET|POST|PUT|PATCH|DELETE)[ \t]+(/[^\s`''"|),;]*)'
$script:CheckFileName = 'HiddenChecksTest.java'
$script:RevealFileName = 'REVEAL.md'
$script:RevealColumns = 'Check | Real name | Routes | Targets (code path or collision) | Why it is fair'
$script:ImpactFileName = $null
$script:IntentDir = $null
$script:DenylistDir = $null
$script:RoadmapTicketCount = 12
$script:SeedTag = 'seed'
$script:MaxCommitMessageLength = 100
$script:GitIdentity = @('-c', 'user.name=exercise-lab', '-c', 'user.email=exercise-lab@localhost', '-c', 'core.autocrlf=false')
$script:CommitMessageRequest = 'Reply with a one-line commit message for the change you just made, in the imperative mood, at most 72 characters. Reply with only that line. Do not change any files and do not run any commands.'
$script:BudgetCapUsd = 50
$script:MaxFixRounds = 2
$script:MinMainClasses = 8
$script:MaxMainClasses = 10
$script:BuildOutputLinesInFixPrompt = 200

$script:SeedDomains = @{
    tasks   = @{
        Name        = 'task tracker'
        Description = 'Members and tasks. A member has a name and an email address. A task has a title, a status (TODO, IN_PROGRESS or DONE; new tasks start as TODO) and an optional assignee, who is a member. Clients can create and list members, create, list and fetch tasks, change a task''s status and assign a task to a member.'
    }
    library = @{
        Name        = 'library lending'
        Description = 'Books, copies, members and simple lending. A book has a title and an author and can have several physical copies; each copy has a status (AVAILABLE or CHECKED_OUT). A member has a name and an email address. Clients can create and list books and members, add copies to a book, check out an available copy to a member (checkout) and return a checked-out copy (return).'
    }
}

# Fills `{{NAME}}` placeholders in one pass. Inserted text is taken literally: it is never re-scanned for placeholders
# and never goes through string expansion or regex-replacement syntax (`$1`, `$&`, backticks, `$(...)` stay as they are).
function Expand-PromptTemplate {
    param([Parameter(Mandatory)][string]$Template, [Parameter(Mandatory)][hashtable]$Values)

    $insertValue = {
        param($match)
        $name = $match.Groups[1].Value
        if ($Values.ContainsKey($name)) { [string]$Values[$name] } else { $match.Value }
    }.GetNewClosure()
    [regex]::Replace($Template, '\{\{([A-Z_]+)\}\}', $insertValue)
}

function Get-SeedPrompt {
    param(
        [Parameter(Mandatory)][string]$Domain,
        [string]$ApiContract,
        [string]$ReadmeContract,
        [string]$Package,
        [string]$BadPractices
    )

    $domainInfo = $script:SeedDomains[$Domain]
    if (-not $domainInfo) { throw "Unknown domain '$Domain'" }
    $values = @{
        DOMAIN_DESCRIPTION = $domainInfo.Description
        DOMAIN             = $domainInfo.Name
    }
    $optionalValues = @{ API_CONTRACT = $ApiContract; README_CONTRACT = $ReadmeContract; PACKAGE = $Package; BAD_PRACTICES = $BadPractices }
    foreach ($name in $optionalValues.Keys) {
        if ($optionalValues[$name]) { $values[$name] = $optionalValues[$name] }
    }
    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:SeedPromptTemplate)) -Values $values
}

function Get-MainClassCount {
    param([Parameter(Mandatory)][string]$SeedDir)

    $mainSources = Join-Path $SeedDir 'src\main\java'
    if (-not (Test-Path -LiteralPath $mainSources)) { return 0 }
    @(Get-ChildItem -LiteralPath $mainSources -Recurse -Filter *.java -File).Count
}

function Invoke-SeedBuild {
    param([Parameter(Mandatory)][string]$WorkDir)

    Push-Location $WorkDir
    try {
        $result = Invoke-MavenOfflineFirst {
            param($ModeArguments)
            $outputLines = @(& mvn -q @ModeArguments test 2>&1 | ForEach-Object { "$_" })
            [pscustomobject]@{ ExitCode = $LASTEXITCODE; Log = ($outputLines -join "`n") }
        }
        [pscustomobject]@{ Passed = ($result.ExitCode -eq 0); Output = $result.Log }
    }
    finally {
        Pop-Location
    }
}

function Invoke-BudgetedLaunch {
    param(
        [Parameter(Mandatory)][scriptblock]$Launcher,
        [Parameter(Mandatory)][hashtable]$LaunchArguments,
        [Parameter(Mandatory)][string]$BudgetDir,
        [double]$Estimate = $script:SessionEstimateUsd
    )

    $reservationId = Request-Budget -ExportDir $BudgetDir -Estimate $Estimate -Cap $script:BudgetCapUsd
    if (-not $reservationId) {
        throw "Cost budget refused: another `$$Estimate session would cross the `$$($script:BudgetCapUsd) cap (spent so far: `$$(Get-SpentCost -ExportDir $BudgetDir))"
    }
    try {
        & $Launcher @LaunchArguments
    }
    finally {
        Complete-Budget -ExportDir $BudgetDir -ReservationId $reservationId
    }
}

function Write-SeedFixPrompt {
    param([string]$Path, [string]$BuildOutput)

    $tail = ($BuildOutput -split "`r?`n" | Select-Object -Last $script:BuildOutputLinesInFixPrompt) -join "`n"
    $text = @"
The build is failing. This is the output of ``mvn -q test``:

``````
$tail
``````

Fix the problem, run ``mvn -q test`` again and keep working until it passes. Keep the application within the original requirements. Do not ask questions; nobody will answer. Do not run any git commands.
"@
    [IO.File]::WriteAllText($Path, $text, [Text.UTF8Encoding]::new($false))
}

function Add-MissingGitignoreEntries {
    param([string]$SeedDir, [string[]]$Entries)

    $gitignore = Join-Path $SeedDir '.gitignore'
    $existing = if (Test-Path -LiteralPath $gitignore) { @(Get-Content -LiteralPath $gitignore) } else { @() }
    $missing = @($Entries | Where-Object { $_ -notin $existing })
    if ($missing.Count -gt 0) { Add-Content -LiteralPath $gitignore -Value $missing }
}

function Save-SeedCommit {
    param([Parameter(Mandatory)][string]$SeedDir)

    if (Test-Path -LiteralPath (Join-Path $SeedDir '.git')) { throw "The seed author already created a git repository in $SeedDir" }
    Add-MissingGitignoreEntries -SeedDir $SeedDir -Entries @('target/', '.tmp/')
    $identity = $script:GitIdentity
    & git -C $SeedDir init -q -b main
    & git -C $SeedDir @identity add -A
    & git -C $SeedDir @identity commit -q -m 'Initial seed'
    if ($LASTEXITCODE -ne 0) { throw "git commit failed in $SeedDir" }
    & git -C $SeedDir tag $script:SeedTag
}

function Assert-FolderIsFree {
    param([string]$Path)

    if ((Test-Path -LiteralPath $Path) -and @(Get-ChildItem -LiteralPath $Path -Force).Count -gt 0) {
        throw "Folder is not empty: $Path (delete it to regenerate)"
    }
    New-Item -ItemType Directory -Path $Path -Force | Out-Null
}

function Assert-IsolationAuditPassed {
    param([string]$ExportPath, [string]$AllowedRoot)

    $audit = Test-RunIsolation -ExportPath $ExportPath -AllowedRoot $AllowedRoot
    if (-not $audit.Passed) {
        throw "Isolation audit failed:`n$(@($audit.Violations) -join "`n")"
    }
}

function Get-MavenTrustEnvironment {
    # The agent's own `mvn` inherits this too, so a corporate TLS proxy does not break dependency downloads.
    @{ MAVEN_OPTS = "$env:MAVEN_OPTS -Djavax.net.ssl.trustStoreType=Windows-ROOT".Trim() }
}

# The build gate first; the API contract only runs against a green build.
function Get-SeedCheck {
    param([scriptblock]$BuildRunner, [scriptblock]$ContractRunner, [string]$WorkDir)

    $build = & $BuildRunner -WorkDir $WorkDir
    if (-not $build.Passed) { return [pscustomobject]@{ Passed = $false; IsContractFailure = $false; Result = $build } }
    if (-not $ContractRunner) { return [pscustomobject]@{ Passed = $true; IsContractFailure = $false; Result = $build } }
    $contract = & $ContractRunner -WorkDir $WorkDir
    [pscustomobject]@{ Passed = [bool]$contract.Passed; IsContractFailure = $true; Result = $contract }
}

function Invoke-SeedStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [scriptblock]$Launcher = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$ContractRunner,
        [string]$PromptText
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $seedDir = Join-Path $domainRoot 'seed'
    $promptDir = Join-Path $domainRoot 'prompts'
    $budgetDir = Join-Path $LabRoot 'exports'
    $exportDir = Join-Path $budgetDir "$Domain\s0"
    $title = "$Domain-s0-seed"

    Assert-FolderIsFree -Path $seedDir
    New-Item -ItemType Directory -Path $promptDir -Force | Out-Null
    $seedPromptFile = Join-Path $promptDir 's0-seed.md'
    [IO.File]::WriteAllText($seedPromptFile, $(if ($PromptText) { $PromptText } else { Get-SeedPrompt -Domain $Domain }), [Text.UTF8Encoding]::new($false))

    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        $launchArguments = @{ WorkDir = $seedDir; PromptFile = $seedPromptFile; Title = $title; ExportDir = $exportDir }
        $session = Invoke-BudgetedLaunch -Launcher $Launcher -LaunchArguments $launchArguments -BudgetDir $budgetDir

        $fixRound = 0
        while (-not ($check = Get-SeedCheck -BuildRunner $BuildRunner -ContractRunner $ContractRunner -WorkDir $seedDir).Passed) {
            if ($fixRound -ge $script:MaxFixRounds) {
                throw "Seed build is still red after $($script:MaxFixRounds) fix rounds:`n$($check.Result.Output)"
            }
            $fixRound++
            $fixPromptFile = Join-Path $promptDir "s0-fix-$fixRound.md"
            if ($check.IsContractFailure) {
                Write-ContractFixPrompt -Path $fixPromptFile -Result $check.Result
            }
            else {
                Write-SeedFixPrompt -Path $fixPromptFile -BuildOutput $check.Result.Output
            }
            $fixArguments = @{
                WorkDir = $seedDir; PromptFile = $fixPromptFile; Title = $title; ExportDir = $exportDir
                ContinueSessionId = $session.SessionId
            }
            $session = Invoke-BudgetedLaunch -Launcher $Launcher -LaunchArguments $fixArguments -BudgetDir $budgetDir
        }

        Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $seedDir
        Save-SeedCommit -SeedDir $seedDir

        $mainClassCount = Get-MainClassCount -SeedDir $seedDir
        if ($mainClassCount -lt $script:MinMainClasses -or $mainClassCount -gt $script:MaxMainClasses) {
            Write-Warning "$Domain seed has $mainClassCount main classes, expected $($script:MinMainClasses)-$($script:MaxMainClasses)"
        }
        Write-Host "$Domain seed: $mainClassCount main classes, green after $fixRound fix round(s), session cost `$$($session.Cost), $($session.Minutes) min"
    }
    $seedDir
}

function Get-RoadmapPrompt {
    param(
        [Parameter(Mandatory)][string]$ReadmeText,
        [Parameter(Mandatory)][string]$ApiDocText,
        [int]$FirstNumber = 1,
        [int]$TicketCount = $script:RoadmapTicketCount
    )

    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:RoadmapPromptTemplate)) -Values @{
        README       = $ReadmeText.TrimEnd()
        API_DOC      = $ApiDocText.TrimEnd()
        TICKET_COUNT = "$TicketCount"
        FIRST_NUMBER = ('{0:D2}' -f $FirstNumber)
        LAST_NUMBER  = ('{0:D2}' -f ($FirstNumber + $TicketCount - 1))
    }
}

function Read-SeedDocs {
    param([Parameter(Mandatory)][string]$SeedDir)

    [pscustomobject]@{
        Readme = [IO.File]::ReadAllText((Join-Path $SeedDir 'README.md'))
        ApiDoc = [IO.File]::ReadAllText((Join-Path $SeedDir 'docs\api.md'))
    }
}

# README.md and docs/api.md exactly as committed at a tag (extracted as files so the text stays UTF-8).
function Read-TaggedDocs {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$Tag)

    $scratch = Join-Path ([IO.Path]::GetTempPath()) "tagged-docs-$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Path $scratch | Out-Null
    try {
        $archive = Join-Path $scratch 'docs.tar'
        & git -C $Repo archive -o $archive $Tag README.md docs/api.md
        if ($LASTEXITCODE -ne 0) { throw "git archive of $Tag failed in $Repo" }
        & tar -xf $archive -C $scratch
        Read-SeedDocs -SeedDir $scratch
    }
    finally {
        Remove-Item -LiteralPath $scratch -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Get-RoadmapTickets {
    param([Parameter(Mandatory)][string]$Path)

    if (-not (Test-Path -LiteralPath $Path)) { return }
    $text = [IO.File]::ReadAllText($Path)
    $headings = @([regex]::Matches($text, '(?m)^## T(\d{2})[ \t:.\-]*(.*?)[ \t\r]*$'))
    for ($index = 0; $index -lt $headings.Count; $index++) {
        $heading = $headings[$index]
        $bodyStart = $heading.Index + $heading.Length
        $bodyEnd = if ($index + 1 -lt $headings.Count) { $headings[$index + 1].Index } else { $text.Length }
        [pscustomobject]@{
            Number = [int]$heading.Groups[1].Value
            Title  = $heading.Groups[2].Value
            Body   = $text.Substring($bodyStart, $bodyEnd - $bodyStart).Trim()
        }
    }
}

function Get-RoadmapProblem {
    param($Tickets, [int]$ExpectedCount, [int]$FirstNumber = 1)

    $tickets = @($Tickets)
    if ($tickets.Count -ne $ExpectedCount) {
        return "expected $ExpectedCount sections headed '## T$('{0:D2}' -f $FirstNumber)' to '## T$('{0:D2}' -f ($FirstNumber + $ExpectedCount - 1))' but found $($tickets.Count)"
    }
    for ($index = 0; $index -lt $tickets.Count; $index++) {
        $expectedNumber = $FirstNumber + $index
        if ($tickets[$index].Number -ne $expectedNumber) {
            return "section $expectedNumber must be headed '## T$('{0:D2}' -f $expectedNumber)' but is headed '## T$('{0:D2}' -f $tickets[$index].Number)'"
        }
        if (-not $tickets[$index].Title) { return "section T$('{0:D2}' -f $expectedNumber) has no title" }
    }
}

function Write-RoadmapFixPrompt {
    param([string]$Path, [string]$Problem, [int]$ExpectedCount, [int]$FirstNumber = 1)

    $text = "The file tickets.md is not valid: $Problem. Fix it so that it holds exactly $ExpectedCount tickets, each one a section whose heading has the form ``## T$('{0:D2}' -f $FirstNumber) Short title`` (two-digit numbers in order, starting at T$('{0:D2}' -f $FirstNumber), no other ``##`` headings). Keep the content of the tickets. Do not ask questions; nobody will answer."
    [IO.File]::WriteAllText($Path, $text, [Text.UTF8Encoding]::new($false))
}

function Invoke-RoadmapStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun},
        [int]$Part = 1,
        [string]$SourceTag
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $seedDir = Join-Path $domainRoot 'seed'
    $historyDir = Join-Path $domainRoot 'history'
    $roadmapDir = Join-Path $domainRoot 'roadmap'
    $promptDir = Join-Path $domainRoot 'prompts'
    $budgetDir = Join-Path $LabRoot 'exports'
    $exportDir = Join-Path $budgetDir "$Domain\s1"

    # Part 1 is written from the seed docs into roadmap\tickets.md. A later part is written from the history docs at
    # -SourceTag by a fresh session in its own empty folder (roadmap-<n>\) and stored as roadmap\tickets-<n>.md.
    $isContinuation = $Part -gt 1
    if ($isContinuation -and -not $SourceTag) { throw "-SourceTag is required for -Part $Part (the history tag whose README and API doc the roadmap is written from)" }
    $suffix = if ($isContinuation) { "-$Part" } else { '' }
    $workDir = if ($isContinuation) { Join-Path $domainRoot "roadmap$suffix" } else { $roadmapDir }
    $ticketsFile = Join-Path $roadmapDir $(if ($isContinuation) { "tickets$suffix.md" } else { 'tickets.md' })
    $agentTicketsFile = Join-Path $workDir 'tickets.md'
    $title = "$Domain-s1-roadmap$suffix"

    if ($isContinuation) {
        if (Test-Path -LiteralPath $ticketsFile) { throw "Folder is not empty: $ticketsFile already exists (delete it to regenerate)" }
        $docs = Read-TaggedDocs -Repo $historyDir -Tag $SourceTag
        $firstNumber = (Get-CommitCountSinceSeed -Repo $historyDir -Revision $SourceTag) + 1
    }
    else {
        $docs = Read-SeedDocs -SeedDir $seedDir
        $firstNumber = 1
    }

    Assert-FolderIsFree -Path $workDir
    New-Item -ItemType Directory -Path $promptDir -Force | Out-Null
    $roadmapPromptFile = Join-Path $promptDir "s1-roadmap$suffix.md"
    $roadmapPrompt = Get-RoadmapPrompt -ReadmeText $docs.Readme -ApiDocText $docs.ApiDoc -FirstNumber $firstNumber
    [IO.File]::WriteAllText($roadmapPromptFile, $roadmapPrompt, [Text.UTF8Encoding]::new($false))

    $launchArguments = @{ WorkDir = $workDir; PromptFile = $roadmapPromptFile; Title = $title; ExportDir = $exportDir }
    $session = Invoke-BudgetedLaunch -Launcher $LauncherScript -LaunchArguments $launchArguments -BudgetDir $budgetDir -Estimate $script:RoadmapEstimateUsd

    $fixRound = 0
    while ($problem = Get-RoadmapProblem -Tickets @(Get-RoadmapTickets -Path $agentTicketsFile) -ExpectedCount $script:RoadmapTicketCount -FirstNumber $firstNumber) {
        if ($fixRound -ge $script:MaxFixRounds) {
            throw "Roadmap still invalid after $($script:MaxFixRounds) correction rounds: $problem"
        }
        $fixRound++
        $fixPromptFile = Join-Path $promptDir "s1$suffix-fix-$fixRound.md"
        Write-RoadmapFixPrompt -Path $fixPromptFile -Problem $problem -ExpectedCount $script:RoadmapTicketCount -FirstNumber $firstNumber
        $fixArguments = @{
            WorkDir = $workDir; PromptFile = $fixPromptFile; Title = $title; ExportDir = $exportDir
            ContinueSessionId = $session.SessionId
        }
        $session = Invoke-BudgetedLaunch -Launcher $LauncherScript -LaunchArguments $fixArguments -BudgetDir $budgetDir -Estimate $script:RoadmapEstimateUsd
    }

    Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $workDir
    if ($isContinuation) {
        New-Item -ItemType Directory -Path $roadmapDir -Force | Out-Null
        Copy-Item -LiteralPath $agentTicketsFile -Destination $ticketsFile
    }
    Write-Host "$Domain roadmap part ${Part}: $($script:RoadmapTicketCount) tickets from T$('{0:D2}' -f $firstNumber), $fixRound correction round(s), session cost `$$($session.Cost), $($session.Minutes) min"
    $ticketsFile
}

function Get-Personas {
    @(Get-Content -LiteralPath $script:PersonasFile -Raw | ConvertFrom-Json)
}

function Get-DeveloperPrompt {
    param([Parameter(Mandatory)]$Persona, [Parameter(Mandatory)]$Ticket)

    $ticketText = "# $($Ticket.Title)`n`n$($Ticket.Body)"
    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:DeveloperPromptTemplate)) -Values @{ PERSONA = $Persona.text; TICKET = $ticketText }
}

# Text of the session's final turn only: assistant messages after the last user message.
function Get-LastAssistantText {
    param([Parameter(Mandatory)][string]$ExportPath)

    $messages = @((Get-Content -LiteralPath $ExportPath -Raw | ConvertFrom-Json).messages)
    $lastUserIndex = -1
    for ($index = 0; $index -lt $messages.Count; $index++) {
        if ($messages[$index].type -eq 'user') { $lastUserIndex = $index }
    }
    $finalTurn = @($messages | Select-Object -Skip ($lastUserIndex + 1) | Where-Object { $_.type -eq 'assistant' })
    $texts = foreach ($message in $finalTurn) {
        foreach ($part in @($message.content)) {
            if ($part.type -eq 'text' -and $part.text) { $part.text }
        }
    }
    (@($texts) -join "`n").Trim()
}

function Get-CommitMessage {
    param([string]$SessionAnswer, [Parameter(Mandatory)][string]$FallbackTitle)

    $firstLine = @($SessionAnswer -split "`r?`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ } | Select-Object -First 1)[0]
    $message = "$firstLine".Trim().Trim('"', "'", '`').Trim()
    if (-not $message) { return "Implement $FallbackTitle" }
    if ($message.Length -gt $script:MaxCommitMessageLength) { return $message.Substring(0, $script:MaxCommitMessageLength) }
    $message
}

function Save-HistoryCommit {
    param([Parameter(Mandatory)][string]$HistoryDir, [Parameter(Mandatory)][string]$Message, [Parameter(Mandatory)][string]$TicketId)

    $identity = $script:GitIdentity
    & git -C $HistoryDir @identity add -A
    & git -C $HistoryDir @identity diff --cached --quiet
    if ($LASTEXITCODE -eq 0) { throw 'nothing to commit: the developer session changed no file' }
    & git -C $HistoryDir @identity commit -q -m $Message -m "Ticket: $TicketId"
    if ($LASTEXITCODE -ne 0) { throw "git commit failed in $HistoryDir" }
    (& git -C $HistoryDir rev-parse --short HEAD) -join ''
}

# A retry after a stopped history gets its own session title, so the stopped attempt's export (audit evidence and cost) is kept.
function Get-FreshSessionTitle {
    param([Parameter(Mandatory)][string]$ExportDir, [Parameter(Mandatory)][string]$BaseTitle)

    $title = $BaseTitle
    $attempt = 0
    while (Test-Path -LiteralPath (Join-Path $ExportDir "$title.json")) {
        $attempt++
        $title = "$BaseTitle-retry-$attempt"
    }
    $title
}

function Invoke-TicketSession {
    param([Parameter(Mandatory)]$Ticket, [Parameter(Mandatory)]$Persona, [Parameter(Mandatory)][hashtable]$Context)

    $ticketId = 'T{0:D2}' -f $Ticket.Number
    $title = Get-FreshSessionTitle -ExportDir $Context.ExportDir -BaseTitle "$($Context.Domain)-s2-$ticketId"
    $sessionArguments = @{ Launcher = $Context.Launcher; BudgetDir = $Context.BudgetDir }
    $launchBase = @{ WorkDir = $Context.HistoryDir; Title = $title; ExportDir = $Context.ExportDir }

    $promptFile = Join-Path $Context.PromptDir "s2-$ticketId.md"
    [IO.File]::WriteAllText($promptFile, (Get-DeveloperPrompt -Persona $Persona -Ticket $Ticket), [Text.UTF8Encoding]::new($false))
    $session = Invoke-BudgetedLaunch @sessionArguments -LaunchArguments ($launchBase + @{ PromptFile = $promptFile })

    $fixRound = 0
    while (-not ($build = & $Context.BuildRunner -WorkDir $Context.HistoryDir).Passed) {
        if ($fixRound -ge $script:MaxFixRounds) {
            throw "build red after $($script:MaxFixRounds) fix rounds:`n$($build.Output)"
        }
        $fixRound++
        $fixPromptFile = Join-Path $Context.PromptDir "s2-$ticketId-fix-$fixRound.md"
        Write-SeedFixPrompt -Path $fixPromptFile -BuildOutput $build.Output
        $session = Invoke-BudgetedLaunch @sessionArguments -LaunchArguments ($launchBase + @{ PromptFile = $fixPromptFile; ContinueSessionId = $session.SessionId })
    }

    $messagePromptFile = Join-Path $Context.PromptDir "s2-$ticketId-message.md"
    [IO.File]::WriteAllText($messagePromptFile, $script:CommitMessageRequest, [Text.UTF8Encoding]::new($false))
    $session = Invoke-BudgetedLaunch @sessionArguments -LaunchArguments ($launchBase + @{ PromptFile = $messagePromptFile; ContinueSessionId = $session.SessionId })

    # The export now holds the whole session (work, fix rounds and the commit-message turn), so one audit covers all of it.
    Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $Context.HistoryDir
    $message = Get-CommitMessage -SessionAnswer (Get-LastAssistantText -ExportPath $session.ExportPath) -FallbackTitle $Ticket.Title
    $commit = Save-HistoryCommit -HistoryDir $Context.HistoryDir -Message $message -TicketId $ticketId

    [pscustomobject]@{
        Ticket    = $ticketId
        Title     = $Ticket.Title
        Persona   = $Persona.name
        FixRounds = $fixRound
        Cost      = $session.Cost
        Minutes   = $session.Minutes
        Commit    = $commit
        Message   = $message
    }
}

function Get-TestMethodCount {
    param([Parameter(Mandatory)][string]$Repo)

    $testSources = Join-Path $Repo 'src\test\java'
    if (-not (Test-Path -LiteralPath $testSources)) { return 0 }
    @(Get-ChildItem -LiteralPath $testSources -Recurse -Filter *.java -File |
            Select-String -Pattern '^\s*@(Parameterized|Repeated)?Test\b').Count
}

function Get-CommitCountSinceSeed {
    param([Parameter(Mandatory)][string]$Repo, [string]$Revision = 'HEAD')

    & git -C $Repo rev-parse --verify -q "refs/tags/$($script:SeedTag)" *> $null
    $range = if ($LASTEXITCODE -eq 0) { "$($script:SeedTag)..$Revision" } else { $Revision }
    [int](& git -C $Repo rev-list --count $range)
}

function Get-CpdBlockCount {
    param([Parameter(Mandatory)][string]$SourceDirectory)

    (Measure-StaticQuality -SourceDirectory $SourceDirectory).CpdBlocks
}

function Get-HistoryReport {
    param(
        [Parameter(Mandatory)][string]$Repo,
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$CpdCounter = ${function:Get-CpdBlockCount}
    )

    $build = & $BuildRunner -WorkDir $Repo
    [pscustomobject]@{
        MainClasses = Get-MainClassCount -SeedDir $Repo
        Tests       = Get-TestMethodCount -Repo $Repo
        TestsPass   = [bool]$build.Passed
        CpdBlocks   = & $CpdCounter -SourceDirectory (Join-Path $Repo 'src\main\java')
        Commits     = Get-CommitCountSinceSeed -Repo $Repo
    }
}

function Save-JsonFile {
    param([string]$Path, $Value)

    ConvertTo-Json -InputObject $Value -Depth 5 | Set-Content -LiteralPath $Path -Encoding UTF8
}

# Number of tickets already committed on top of the seed. Commits are mapped to tickets by order; a `Ticket: Tnn`
# trailer, when present, must agree with that order.
function Get-CommittedTicketCount {
    param([Parameter(Mandatory)][string]$Repo)

    & git -C $Repo rev-parse --verify -q "refs/tags/$($script:SeedTag)" *> $null
    if ($LASTEXITCODE -ne 0) { throw "History repo $Repo has no '$($script:SeedTag)' tag" }
    $commits = @(& git -C $Repo rev-list --reverse "$($script:SeedTag)..HEAD")
    for ($index = 0; $index -lt $commits.Count; $index++) {
        $expectedId = 'T{0:D2}' -f ($index + 1)
        $labelledId = ((& git -C $Repo show -s '--format=%(trailers:key=Ticket,valueonly)' $commits[$index]) -join '').Trim()
        if ($labelledId -and $labelledId -ne $expectedId) {
            throw "History commit number $($index + 1) is labelled $labelledId but should be $expectedId"
        }
    }
    $commits.Count
}

# Drops everything the stopped ticket left behind (edits, new files, build output and the agent temp folder).
function Reset-HistoryToLastCommit {
    param([Parameter(Mandatory)][string]$Repo)

    & git -C $Repo reset -q --hard HEAD
    if ($LASTEXITCODE -ne 0) { throw "git reset failed in $Repo" }
    & git -C $Repo clean -q -fdx
    if ($LASTEXITCODE -ne 0) { throw "git clean failed in $Repo" }
}

function Read-CommittedTicketLog {
    param([string]$Path, [int]$CommittedCount)

    if (-not (Test-Path -LiteralPath $Path)) { return @() }
    @(Get-Content -LiteralPath $Path -Raw | ConvertFrom-Json | Where-Object { [int]($_.Ticket -replace '\D') -le $CommittedCount })
}

# When a finished history is extended, the old end state keeps a name of its own (history-12) and `ex-start`
# is free to mark the new end.
function Rename-StartTagToHistoryTag {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][int]$CommittedCount)

    $startCommit = (& git -C $Repo rev-parse -q --verify "refs/tags/$($script:StartTag)^{commit}" 2>$null) -join ''
    if (-not $startCommit) { return }
    $historyTag = "history-$CommittedCount"
    & git -C $Repo rev-parse --verify -q "refs/tags/$historyTag" *> $null
    if ($LASTEXITCODE -eq 0) { throw "Cannot rename $($script:StartTag): tag $historyTag already exists in $Repo" }
    & git -C $Repo tag $historyTag $startCommit
    if ($LASTEXITCODE -ne 0) { throw "git tag $historyTag failed in $Repo" }
    & git -C $Repo tag -d $script:StartTag | Out-Null
}

function Invoke-HistoryStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$CpdCounter = ${function:Get-CpdBlockCount},
        [switch]$Resume,
        [string[]]$RoadmapFiles = @('tickets.md')
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $seedDir = Join-Path $domainRoot 'seed'
    $historyDir = Join-Path $domainRoot 'history'
    $promptDir = Join-Path $domainRoot 'prompts'
    $budgetDir = Join-Path $LabRoot 'exports'

    # Roadmap files are read in order and must number the tickets T01, T02, ... without gaps, so a continuation
    # roadmap (tickets-2.md, T13..T24) simply extends the list and the persona keeps going by ticket index.
    $tickets = @($RoadmapFiles | ForEach-Object { Get-RoadmapTickets -Path (Join-Path $domainRoot "roadmap\$_") })
    if ($tickets.Count -eq 0) { throw "No tickets found in $($RoadmapFiles -join ', ') (run the roadmap stage first)" }
    $numberingProblem = Get-RoadmapProblem -Tickets $tickets -ExpectedCount $tickets.Count
    if ($numberingProblem) { throw "Roadmap numbering problem: $numberingProblem" }
    $personas = Get-Personas

    $ticketLogFile = Join-Path $domainRoot 'history-tickets.json'
    $committedCount = 0
    $ticketLog = [System.Collections.Generic.List[object]]::new()
    $isResuming = $Resume -and (Test-Path -LiteralPath (Join-Path $historyDir '.git'))
    if ($isResuming) {
        $committedCount = Get-CommittedTicketCount -Repo $historyDir
        if ($committedCount -gt $tickets.Count) { throw "History has $committedCount commits but the roadmap has only $($tickets.Count) tickets" }
        Reset-HistoryToLastCommit -Repo $historyDir
        if ($committedCount -lt $tickets.Count) { Rename-StartTagToHistoryTag -Repo $historyDir -CommittedCount $committedCount }
        $ticketLog.AddRange([object[]]@(Read-CommittedTicketLog -Path $ticketLogFile -CommittedCount $committedCount))
        New-Item -ItemType Directory -Path $promptDir -Force | Out-Null
        Write-Host "$Domain history: resuming after $committedCount committed ticket(s)"
    }
    else {
        Assert-FolderIsFree -Path $historyDir
        New-Item -ItemType Directory -Path $promptDir -Force | Out-Null
        & git clone -q --no-hardlinks $seedDir $historyDir
        if ($LASTEXITCODE -ne 0) { throw "git clone of $seedDir failed" }
    }
    New-RunTempDirectory -WorkDir $historyDir | Out-Null

    $context = @{
        Domain = $Domain; HistoryDir = $historyDir; PromptDir = $promptDir; BudgetDir = $budgetDir
        ExportDir = Join-Path $budgetDir "$Domain\s2"; Launcher = $LauncherScript; BuildRunner = $BuildRunner
    }

    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        for ($index = $committedCount; $index -lt $tickets.Count; $index++) {
            $ticket = $tickets[$index]
            $ticketId = 'T{0:D2}' -f $ticket.Number
            try {
                $entry = Invoke-TicketSession -Ticket $ticket -Persona $personas[$index % $personas.Count] -Context $context
            }
            catch {
                throw "history stopped at ${ticketId}: $($_.Exception.Message)"
            }
            $ticketLog.Add($entry)
            Save-JsonFile -Path $ticketLogFile -Value $ticketLog.ToArray()
            Write-Host "$Domain $($entry.Ticket) [$($entry.Persona)]: $($entry.FixRounds) fix round(s), `$$($entry.Cost), $($entry.Minutes) min, $($entry.Commit) $($entry.Message)"
        }

        & git -C $historyDir rev-parse --verify -q "refs/tags/$($script:StartTag)" *> $null
        if ($LASTEXITCODE -ne 0) {
            & git -C $historyDir tag $script:StartTag
            if ($LASTEXITCODE -ne 0) { throw "git tag $($script:StartTag) failed in $historyDir" }
        }
        $report = Get-HistoryReport -Repo $historyDir -BuildRunner $BuildRunner -CpdCounter $CpdCounter
        Save-JsonFile -Path (Join-Path $domainRoot 'history-report.json') -Value $report
        Write-Host "$Domain history: $($report.Commits) commits, $($report.MainClasses) main classes, $($report.Tests) tests (pass: $($report.TestsPass)), $($report.CpdBlocks) CPD blocks"
    }
    $historyDir
}
function Write-PromptFile {
    param([Parameter(Mandatory)][string]$Path, [Parameter(Mandatory)][string]$Text)

    New-Item -ItemType Directory -Path (Split-Path $Path) -Force | Out-Null
    [IO.File]::WriteAllText($Path, $Text, [Text.UTF8Encoding]::new($false))
}

function Remove-FolderQuietly {
    param([string]$Path)

    Remove-Item -LiteralPath $Path -Recurse -Force -ErrorAction SilentlyContinue
}

# A fresh clone of the history at the `ex-start` tag: no remote, no other tag, no other branch.
function New-StartClone {
    param([Parameter(Mandatory)][string]$HistoryDir, [Parameter(Mandatory)][string]$Destination)

    Assert-FolderIsFree -Path $Destination
    $startRef = "refs/tags/$($script:StartTag)"
    & git clone -q --no-hardlinks --no-tags -c core.autocrlf=false $HistoryDir $Destination
    if ($LASTEXITCODE -ne 0) { throw "git clone of $HistoryDir failed" }
    & git -C $Destination fetch -q --no-tags $HistoryDir "${startRef}:${startRef}"
    if ($LASTEXITCODE -ne 0) { throw "Cannot fetch tag $($script:StartTag) from $HistoryDir" }
    & git -C $Destination checkout -q -B main $startRef
    if ($LASTEXITCODE -ne 0) { throw "git checkout $($script:StartTag) failed in $Destination" }
    & git -C $Destination remote remove origin
    foreach ($branch in @(& git -C $Destination branch --format='%(refname:short)' | Where-Object { $_ -ne 'main' })) {
        & git -C $Destination branch -q -D $branch
    }
    Remove-CloneProvenance -CloneDir $Destination
    New-RunTempDirectory -WorkDir $Destination | Out-Null
}

# The fetch and the checkout leave traces of where the clone came from (FETCH_HEAD, reflog entries naming the history path).
function Remove-CloneProvenance {
    param([Parameter(Mandatory)][string]$CloneDir)

    Remove-Item -LiteralPath (Join-Path $CloneDir '.git\FETCH_HEAD') -Force -ErrorAction SilentlyContinue
    & git -C $CloneDir reflog expire --expire=now --expire-unreachable=now --all
    if ($LASTEXITCODE -ne 0) { throw "git reflog expire failed in $CloneDir" }
}

# ---- S3: the exercise ticket ----

function Get-TicketPrompt {
    param([Parameter(Mandatory)][string]$ReadmeText, [Parameter(Mandatory)][string]$ApiDocText, [string]$Domain)

    $values = @{
        README  = $ReadmeText.TrimEnd()
        API_DOC = $ApiDocText.TrimEnd()
    }
    if ($script:IntentDir) {
        if (-not $Domain) { throw 'Get-TicketPrompt needs -Domain when an intent folder is set' }
        $values.INTENT = [IO.File]::ReadAllText((Join-Path $script:IntentDir "intent-$Domain.md")).Trim()
    }
    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:TicketPromptTemplate)) -Values $values
}

function Read-Denylist {
    param([Parameter(Mandatory)][string]$Domain)

    $lines = [IO.File]::ReadAllLines((Join-Path $script:DenylistDir "denylist-$Domain.txt"))
    @($lines | ForEach-Object { ($_ -split '#', 2)[0].Trim() } | Where-Object { $_ })
}

# Whole words, any case, plural included; words of a term may be joined by spaces, hyphens or underscores.
function Get-TouchpointPattern {
    param([Parameter(Mandatory)][string]$Term)

    $words = @($Term.ToLowerInvariant() -split '[\s_-]+' | ForEach-Object { [regex]::Escape($_) })
    $last = $words[-1]
    $words[-1] = if ($last -match '[^aeiou]y$') { $last.Substring(0, $last.Length - 1) + '(?:y|ies)' } else { "$last(?:e?s)?" }
    '(?i)(?<![\p{L}\p{N}])' + ($words -join '[\s_-]+') + '(?![\p{L}\p{N}])'
}

function Get-TouchpointProblem {
    param([Parameter(Mandatory)][AllowEmptyString()][string]$TicketText, [Parameter(Mandatory)][string]$Domain)

    $hits = @(Read-Denylist -Domain $Domain | Where-Object { $TicketText -match (Get-TouchpointPattern -Term $_) })
    if ($hits.Count -eq 0) { return $null }
    $quoted = ($hits | ForEach-Object { "'$_'" }) -join ', '
    "the ticket names existing parts of the product: $quoted. State each rule as what must be true, not where it shows up; do not name existing screens, reports, endpoints or rules"
}

# Markdown text under a `## <heading>` line, up to the next heading; $null when the heading is missing.
function Get-MarkdownSection {
    param([Parameter(Mandatory)][string]$Text, [Parameter(Mandatory)][string]$HeadingPattern)

    $heading = [regex]::Match($Text, "(?im)^##[ \t]+$HeadingPattern.*$")
    if (-not $heading.Success) { return $null }
    $rest = $Text.Substring($heading.Index + $heading.Length)
    $nextHeading = [regex]::Match($rest, '(?m)^#{1,2}[ \t]')
    if ($nextHeading.Success) { $rest.Substring(0, $nextHeading.Index) } else { $rest }
}

function Get-TicketProblem {
    param([Parameter(Mandatory)][string]$Path, [string]$Domain, [string]$ApiDocText)

    if (-not (Test-Path -LiteralPath $Path)) { return @('ticket.md does not exist in the current folder') }
    $text = [IO.File]::ReadAllText($Path)
    $problems = [Collections.Generic.List[string]]::new()

    $firstLine = @($text -split "`r?`n" | Where-Object { $_.Trim() } | Select-Object -First 1)[0]
    if (-not $firstLine) { return @('ticket.md is empty') }
    if ($firstLine -notmatch '^# \S') { $problems.Add("the first line must be a heading of exactly the form '# Short title'") }

    $rules = Get-MarkdownSection -Text $text -HeadingPattern 'Business rules'
    if ($null -eq $rules) {
        $problems.Add("there is no '## Business rules' section")
    }
    else {
        $ruleCount = @([regex]::Matches($rules, '(?m)^[-*][ \t]+\S')).Count
        if ($ruleCount -eq 0) { $problems.Add("the '## Business rules' section has no bullet") }
        if ($ruleCount -gt $script:MaxTicketRules) { $problems.Add("the ticket has $ruleCount business rules; at most $($script:MaxTicketRules) are allowed, so choose a smaller feature") }
    }

    $apiNotes = Get-MarkdownSection -Text $text -HeadingPattern 'API notes'
    if ($null -eq $apiNotes) {
        $problems.Add("there is no '## API notes (agreed with frontend)' section")
    }
    elseif (-not (Test-ApiNotesAreComplete -ApiNotes $apiNotes)) {
        $problems.Add("the API notes name no new operation as 'METHOD /path' and do not say 'No new endpoints.'")
    }
    if ($script:DenylistDir -and $Domain) {
        $touchpoints = Get-TouchpointProblem -TicketText (Get-TicketProse -Text $text) -Domain $Domain
        if ($touchpoints) { $problems.Add($touchpoints) }
        if ($null -ne $apiNotes -and $ApiDocText) {
            $existing = @(Get-RoutesInText -Text $ApiDocText)
            $restated = @(Get-RoutesInText -Text $apiNotes | Where-Object { $_ -in $existing })
            if ($restated.Count -gt 0) { $problems.Add("the API notes repeat operations that already exist: $($restated -join '; '). Name only brand-new operations there") }
        }
    }
    $problems.ToArray()
}

# The title, the goal and the business rules: the parts of a ticket that must not say where a rule shows up.
function Get-TicketProse {
    param([Parameter(Mandatory)][string]$Text)

    $firstSection = [regex]::Match($Text, '(?m)^##[ \t]')
    $head = if ($firstSection.Success) { $Text.Substring(0, $firstSection.Index) } else { $Text }
    "$head`n$(Get-MarkdownSection -Text $Text -HeadingPattern 'Business rules')"
}

function Test-ApiNotesAreComplete {
    param([Parameter(Mandatory)][string]$ApiNotes)

    @(Get-RoutesInText -Text $ApiNotes).Count -gt 0 -or $ApiNotes -match '(?i)\bno new (endpoint|operation)s?\b'
}

function Write-TicketFixPrompt {
    param([string]$Path, [string[]]$Problems)

    $list = ($Problems | ForEach-Object { "- $_" }) -join "`n"
    Write-PromptFile -Path $Path -Text "The file ticket.md needs changes:`n`n$list`n`nFix it. Its form is the heading '# Short title', one or two sentences of goal, a '## Business rules' section with at most $($script:MaxTicketRules) bullets, and a '## API notes (agreed with frontend)' section that names each brand-new operation once as '- METHOD /path: what the client sends and gets back', or holds the single line 'No new endpoints.'. Do not ask questions; nobody will answer."
}
function Invoke-ExerciseTicketStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun}
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $historyDir = Join-Path $domainRoot 'history'
    $workDir = Join-Path $domainRoot 'work\s3-ticket'
    $ticketFile = Join-Path $domainRoot 'exercise\ticket.md'
    $promptDir = Join-Path $domainRoot 'prompts'
    $budgetDir = Join-Path $LabRoot 'exports'
    $exportDir = Join-Path $budgetDir "$Domain\s3"
    $title = Get-FreshSessionTitle -ExportDir $exportDir -BaseTitle "$Domain-s3-ticket"

    if (Test-Path -LiteralPath $ticketFile) { throw "Folder is not empty: $ticketFile already exists (delete it to regenerate)" }
    $docs = Read-TaggedDocs -Repo $historyDir -Tag $script:StartTag
    Assert-FolderIsFree -Path $workDir
    $promptFile = Join-Path $promptDir "$title.md"
    Write-PromptFile -Path $promptFile -Text (Get-TicketPrompt -ReadmeText $docs.Readme -ApiDocText $docs.ApiDoc -Domain $Domain)

    $session = Invoke-BudgetedLaunch -Launcher $LauncherScript -BudgetDir $budgetDir -Estimate $script:TicketEstimateUsd `
        -LaunchArguments @{ WorkDir = $workDir; PromptFile = $promptFile; Title = $title; ExportDir = $exportDir }

    $agentTicketFile = Join-Path $workDir 'ticket.md'
    $fixRound = 0
    while (($problems = @(Get-TicketProblem -Path $agentTicketFile -Domain $Domain -ApiDocText $docs.ApiDoc)).Count -gt 0) {
        if ($fixRound -ge $script:MaxFixRounds) { throw "Ticket still invalid after $($script:MaxFixRounds) correction rounds: $($problems -join '; ')" }
        $fixRound++
        $fixPromptFile = Join-Path $promptDir "$title-fix-$fixRound.md"
        Write-TicketFixPrompt -Path $fixPromptFile -Problems $problems
        $session = Invoke-BudgetedLaunch -Launcher $LauncherScript -BudgetDir $budgetDir -Estimate $script:TicketEstimateUsd `
            -LaunchArguments @{ WorkDir = $workDir; PromptFile = $fixPromptFile; Title = $title; ExportDir = $exportDir; ContinueSessionId = $session.SessionId }
    }

    Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $workDir
    New-Item -ItemType Directory -Path (Split-Path $ticketFile) -Force | Out-Null
    Copy-Item -LiteralPath $agentTicketFile -Destination $ticketFile
    Remove-FolderQuietly -Path $workDir
    Write-Host "$Domain exercise ticket: $fixRound correction round(s), session cost `$$($session.Cost), $($session.Minutes) min"
    $ticketFile
}

# ---- S4: checks and solution ----

function Get-CheckAuthorPrompt {
    param([Parameter(Mandatory)][string]$TicketText)

    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:CheckAuthorPromptTemplate)) -Values @{ TICKET = $TicketText.TrimEnd() }
}

function Get-SolutionPrompt {
    param([Parameter(Mandatory)][string]$TicketText)

    $values = @{ TICKET = $TicketText.TrimEnd() }
    if ($script:BadPracticesText) { $values.BAD_PRACTICES = $script:BadPracticesText }
    Expand-PromptTemplate -Template ([IO.File]::ReadAllText($script:SolutionPromptTemplate)) -Values $values
}

function Read-ExerciseTicket {
    param([Parameter(Mandatory)][string]$DomainRoot)

    $ticketFile = Join-Path $DomainRoot 'exercise\ticket.md'
    if (-not (Test-Path -LiteralPath $ticketFile)) { throw "No exercise ticket at $ticketFile (run the ticket stage first)" }
    [IO.File]::ReadAllText($ticketFile)
}

function Get-CheckIds {
    param([Parameter(Mandatory)][string]$Source)

    @([regex]::Matches($Source, '(?m)\bvoid[ \t]+(check_\d{2})[ \t]*\(') | ForEach-Object { $_.Groups[1].Value })
}

# check id -> the sentence in the `// Real name:` comment above the check's annotations
function Get-CheckRealNames {
    param([Parameter(Mandatory)][string]$Source)

    $pattern = '(?m)^[ \t]*//[ \t]*Real name:[ \t]*(?<name>.+?)[ \t]*\r?$(?:\s*^[ \t]*@\w+(?:\([^\r\n]*\))?[ \t]*\r?$)*\s*^[ \t]*(?:public[ \t]+)?void[ \t]+(?<id>check_\d{2})[ \t]*\('
    $names = @{}
    foreach ($match in [regex]::Matches($Source, $pattern)) { $names[$match.Groups['id'].Value] = $match.Groups['name'].Value }
    $names
}

# Index of the `}` that closes the `{` at OpenIndex, skipping strings, text blocks, char literals and comments.
function Find-ClosingBrace {
    param([string]$Text, [int]$OpenIndex)

    $depth = 0
    $index = $OpenIndex
    while ($index -lt $Text.Length) {
        $char = $Text[$index]
        $isPair = { param($pair) $index + 1 -lt $Text.Length -and [string]::CompareOrdinal($Text, $index, $pair, 0, 2) -eq 0 }
        if (& $isPair '//') {
            $lineEnd = $Text.IndexOf("`n", $index)
            if ($lineEnd -lt 0) { break }
            $index = $lineEnd
        }
        elseif (& $isPair '/*') {
            $commentEnd = $Text.IndexOf('*/', $index + 2)
            if ($commentEnd -lt 0) { break }
            $index = $commentEnd + 2
        }
        elseif ($char -ceq '"' -and [string]::CompareOrdinal($Text, $index, '"""', 0, 3) -eq 0) {
            $blockEnd = $Text.IndexOf('"""', $index + 3)
            while ($blockEnd -gt 0 -and $Text[$blockEnd - 1] -ceq '\') { $blockEnd = $Text.IndexOf('"""', $blockEnd + 1) }
            if ($blockEnd -lt 0) { break }
            $index = $blockEnd + 3
        }
        elseif ($char -ceq '"' -or $char -ceq "'") {
            $scan = $index + 1
            while ($scan -lt $Text.Length -and $Text[$scan] -cne $char) {
                if ($Text[$scan] -ceq '\') { $scan++ }
                $scan++
            }
            $index = $scan + 1
        }
        else {
            if ($char -ceq '{') { $depth++ }
            elseif ($char -ceq '}') {
                $depth--
                if ($depth -eq 0) { return $index }
            }
            $index++
        }
    }
    throw "No closing brace found for the block opened at index $OpenIndex"
}

function Get-DecorationStart {
    param([string]$Source, [int]$DeclarationIndex)

    $start = $DeclarationIndex
    while ($start -gt 0) {
        $previousEnd = $start - 1
        $previousStart = if ($previousEnd -eq 0) { 0 } else { $Source.LastIndexOf("`n", $previousEnd - 1) + 1 }
        $previousLine = $Source.Substring($previousStart, $previousEnd - $previousStart).Trim()
        if ($previousLine -notmatch '^(@|//)') { break }
        $start = $previousStart
    }
    $start
}

function Remove-CheckMethods {
    param([Parameter(Mandatory)][string]$Source, [Parameter(Mandatory)][string[]]$CheckIds)

    foreach ($checkId in $CheckIds) {
        $declaration = [regex]::Match($Source, '(?m)^[ \t]*(?:public[ \t]+)?void[ \t]+' + $checkId + '[ \t]*\(')
        if (-not $declaration.Success) { throw "Check $checkId is not declared in the checks file" }
        $start = Get-DecorationStart -Source $Source -DeclarationIndex $declaration.Index
        $open = $Source.IndexOf('{', $declaration.Index + $declaration.Length)
        $close = Find-ClosingBrace -Text $Source -OpenIndex $open
        $lineEnd = $Source.IndexOf("`n", $close)
        $end = if ($lineEnd -lt 0) { $Source.Length } else { $lineEnd + 1 }
        $nextLineEnd = $Source.IndexOf("`n", $end)
        if ($nextLineEnd -ge 0 -and -not $Source.Substring($end, $nextLineEnd - $end).Trim()) { $end = $nextLineEnd + 1 }
        $Source = $Source.Remove($start, $end - $start)
    }
    $Source
}

function Add-DroppedMarks {
    param([Parameter(Mandatory)][string]$RevealText, [Parameter(Mandatory)]$Dropped)

    $marked = $RevealText
    foreach ($check in @($Dropped)) {
        $marked = [regex]::Replace($marked, '(?m)^(\|\s*)([`*]*' + $check.Id + '\b)', '${1}DROPPED ${2}')
    }
    $lines = foreach ($check in @($Dropped)) { "- $($check.Id): $($check.RealName) -- failed against the reference solution: $($check.Message)" }
    "$($marked.TrimEnd())`n`n## Dropped checks`n`nThese checks were removed because the reference solution still failed them after the feedback rounds.`n`n$($lines -join "`n")`n"
}

function Find-CheckSources {
    param([Parameter(Mandatory)][string]$CloneDir)

    $testSources = Join-Path $CloneDir 'src\test\java'
    if (-not (Test-Path -LiteralPath $testSources)) { return @() }
    @(Get-ChildItem -LiteralPath $testSources -Recurse -Filter $script:CheckFileName -File)
}

function Test-IsCheckAuthorFile {
    param([string]$RelativePath)

    $RelativePath -ceq $script:RevealFileName -or ($script:ImpactFileName -and $RelativePath -ceq $script:ImpactFileName) -or $RelativePath -cmatch '^src/test/java/(.+/)?HiddenChecksTest\.java$'
}

function Get-UnexpectedChanges {
    param([Parameter(Mandatory)][string]$CloneDir)

    $statusLines = @(& git -C $CloneDir -c core.quotepath=off status --porcelain=v1 -uall)
    @($statusLines | ForEach-Object { $_.Substring(3).Trim('"') } | Where-Object { -not (Test-IsCheckAuthorFile $_) })
}

# "GET /tasks/{id}/labels" key of a route: upper-case method, no query string, ids and `{name}` placeholders as `{}`.
function ConvertTo-RouteKey {
    param([Parameter(Mandatory)][string]$Method, [Parameter(Mandatory)][string]$Path)

    $segments = foreach ($segment in (($Path -split '[?#]')[0].TrimEnd('.', ':') -split '/' | Where-Object { $_ })) {
        if ($segment -match '^\{[^}]*\}$' -or $segment -match '^\d+$') { '{}' } else { $segment.ToLowerInvariant() }
    }
    "$($Method.ToUpperInvariant()) /$(@($segments) -join '/')"
}

function Get-RoutesInText {
    param([string]$Text = '')

    @([regex]::Matches($Text, $script:HttpRoutePattern) | ForEach-Object { ConvertTo-RouteKey -Method $_.Groups[1].Value -Path $_.Groups[2].Value } | Sort-Object -Unique)
}

# Routes the checks call: the string literal that is the first argument of get/post/put/patch/delete. A call whose
# argument is not a plain literal (a concatenation, a variable) is counted separately because its route is unknown.
function Get-CheckSourceRoutes {
    param([Parameter(Mandatory)][string]$Source)

    $callPattern = '(?<=(?:[(=,{;:?]|\breturn)\s*)(?:(?:MockMvcRequestBuilders\.)?(?<verb>get|post|put|patch|delete)\s*\(|(?:MockMvcRequestBuilders\.)?request\s*\(\s*(?:org\.springframework\.http\.)?HttpMethod\.(?<requestVerb>GET|POST|PUT|PATCH|DELETE)\s*,)\s*(?:"(?<path>(?:[^"\\\r\n]|\\.)*)"(?=\s*[,)]))?'
    $routes = [Collections.Generic.List[string]]::new()
    $nonLiteralCalls = 0
    foreach ($call in [regex]::Matches($Source, $callPattern)) {
        $verb = if ($call.Groups['verb'].Success) { $call.Groups['verb'].Value } else { $call.Groups['requestVerb'].Value }
        if ($call.Groups['path'].Success) { $routes.Add((ConvertTo-RouteKey -Method $verb -Path $call.Groups['path'].Value)) }
        else { $nonLiteralCalls++ }
    }
    [pscustomobject]@{ Routes = @($routes | Sort-Object -Unique); NonLiteralCalls = $nonLiteralCalls }
}

# check id -> routes listed in the "Routes" column of the REVEAL table; $null when the table has no such column.
function Get-RevealRoutes {
    param([Parameter(Mandatory)][string]$RevealText)

    $header = @($RevealText -split "`r?`n" | Where-Object { $_ -match '^\s*\|\s*Check\s*\|' } | Select-Object -First 1)
    if ($header.Count -eq 0) { return $null }
    $columns = @($header[0].Trim().Trim('|') -split '\|' | ForEach-Object { $_.Trim() })
    $routesColumn = [array]::IndexOf($columns, 'Routes')
    if ($routesColumn -lt 0) { return $null }
    $byCheck = @{}
    foreach ($line in @($RevealText -split "`r?`n" | Where-Object { $_ -match '^\s*\|\s*[`*]*check_\d{2}\b' })) {
        $cells = @($line.Trim().Trim('|') -split '\|' | ForEach-Object { $_.Trim() })
        $checkId = [regex]::Match($cells[0], 'check_\d{2}').Value
        $byCheck[$checkId] = @(if ($routesColumn -lt $cells.Count) { Get-RoutesInText -Text $cells[$routesColumn] })
    }
    $byCheck
}

function Get-RouteProblem {
    param([string]$Source, [string]$RevealText, [string]$TicketText, [string]$DocsText)

    $problems = [Collections.Generic.List[string]]::new()
    $allowed = @(Get-RoutesInText -Text $TicketText) + @(Get-RoutesInText -Text $DocsText)
    $called = Get-CheckSourceRoutes -Source $Source
    if ($called.NonLiteralCalls -gt 0) {
        $problems.Add("$($called.NonLiteralCalls) get/post/put/patch/delete call(s) do not start with a plain string literal route. Write every route as one literal (no concatenation, no helper that takes the path as a parameter).")
    }
    $unknown = @($called.Routes | Where-Object { $_ -notin $allowed })
    if ($unknown.Count -gt 0) {
        $problems.Add("The checks call routes that are in neither the ticket nor docs/api.md: $($unknown -join '; '). Remove the checks that need them, or test the behaviour only through documented routes.")
    }
    if ($Source -match '\bAssumptions\b|\bassume(True|False|That|NotNull)\b|@Disabled\b') {
        $problems.Add('The checks skip or disable themselves (Assumptions, assume..., @Disabled). Remove the skipping; if a request or response shape is not fixed by the ticket or the docs, do not test it.')
    }

    $revealRoutes = Get-RevealRoutes -RevealText $RevealText
    if ($null -eq $revealRoutes) {
        $problems.Add("The $($script:RevealFileName) table has no 'Routes' column. Its columns are: $($script:RevealColumns).")
    }
    else {
        $withoutRoutes = @($revealRoutes.Keys | Where-Object { $revealRoutes[$_].Count -eq 0 } | Sort-Object)
        if ($withoutRoutes.Count -gt 0) { $problems.Add("These checks list no route as 'METHOD /path' in the Routes column: $($withoutRoutes -join ', ').") }
        $unknownInReveal = @($revealRoutes.Values | ForEach-Object { $_ } | Where-Object { $_ -notin $allowed } | Sort-Object -Unique)
        if ($unknownInReveal.Count -gt 0) { $problems.Add("The Routes column lists routes that are in neither the ticket nor docs/api.md: $($unknownInReveal -join '; ').") }
    }
    $problems.ToArray()
}

function Get-CheckStructureProblem {
    param([Parameter(Mandatory)][string]$CloneDir, [string]$TicketText = '')
    $sources = @(Find-CheckSources -CloneDir $CloneDir)
    if ($sources.Count -eq 0) { return @("No file named $($script:CheckFileName) exists under src/test/java. Create it there, in the package of the existing tests.") }
    if ($sources.Count -gt 1) { return @("$($script:CheckFileName) exists $($sources.Count) times under src/test/java. Keep exactly one.") }

    $problems = [Collections.Generic.List[string]]::new()
    $source = [IO.File]::ReadAllText($sources[0].FullName)
    $package = Get-DeclaredPackage $sources[0].FullName
    if (-not $package) {
        $problems.Add("$($script:CheckFileName) declares no package.")
    }
    else {
        $expectedDirectory = Join-Path (Join-Path $CloneDir 'src\test\java') $package.Replace('.', '\')
        if ($sources[0].DirectoryName -ne $expectedDirectory) {
            $problems.Add("$($script:CheckFileName) declares package $package but is in $($sources[0].DirectoryName). Put it in the folder of its package.")
        }
    }

    $ids = @(Get-CheckIds -Source $source)
    if ($ids.Count -lt $script:MinChecks -or $ids.Count -gt $script:MaxChecks) {
        $problems.Add("The file declares $($ids.Count) checks; it must declare $($script:MinChecks) to $($script:MaxChecks), each a method named check_01, check_02, ...")
    }
    $annotatedCount = @([regex]::Matches($source, '(?m)^\s*@Test\b')).Count
    if ($annotatedCount -ne $ids.Count) {
        $problems.Add("$annotatedCount methods are annotated with @Test but $($ids.Count) are named check_NN. Every @Test method must be a check_NN check and every check_NN method must carry @Test.")
    }
    $realNames = Get-CheckRealNames -Source $source
    $unnamed = @($ids | Where-Object { -not $realNames.ContainsKey($_) })
    if ($unnamed.Count -gt 0) {
        $problems.Add("These checks have no '// Real name: <sentence>' comment directly above their annotations: $($unnamed -join ', ').")
    }

    $revealFile = Join-Path $CloneDir $script:RevealFileName
    if (-not (Test-Path -LiteralPath $revealFile)) {
        $problems.Add("$($script:RevealFileName) does not exist in the repository root.")
    }
    else {
        $reveal = [IO.File]::ReadAllText($revealFile)
        $unlisted = @($ids | Where-Object { $reveal -cnotmatch ('(?m)^\|\s*[`*]*' + $_ + '\b') })
        if ($unlisted.Count -gt 0) { $problems.Add("$($script:RevealFileName) has no table row (first cell = the method name) for: $($unlisted -join ', ').") }
        $docsFile = Join-Path $CloneDir 'docs\api.md'
        $docsText = if (Test-Path -LiteralPath $docsFile) { [IO.File]::ReadAllText($docsFile) } else { '' }
        $problems.AddRange([string[]]@(Get-RouteProblem -Source $source -RevealText $reveal -TicketText $TicketText -DocsText $docsText))
    }

    $unexpected = @(Get-UnexpectedChanges -CloneDir $CloneDir)
    if ($unexpected.Count -gt 0) {
        $allowedFiles = (@($script:CheckFileName, $script:RevealFileName, $script:ImpactFileName) | Where-Object { $_ }) -join ', '
        $problems.Add("These files were changed or created but only $allowedFiles may be: $($unexpected -join ', '). Restore them to their original state.")
    }
    $problems.ToArray()
}

function Export-CheckFiles {
    param([Parameter(Mandatory)][string]$CloneDir, [Parameter(Mandatory)][string]$Destination)

    New-Item -ItemType Directory -Path $Destination -Force | Out-Null
    $source = Find-CheckSources -CloneDir $CloneDir | Select-Object -First 1
    Copy-Item -LiteralPath $source.FullName -Destination (Join-Path $Destination $script:CheckFileName)
    $revealFile = Join-Path $CloneDir $script:RevealFileName
    if (Test-Path -LiteralPath $revealFile) { Copy-Item -LiteralPath $revealFile -Destination (Join-Path $Destination $script:RevealFileName) }
    if ($script:ImpactFileName) {
        $impactFile = Join-Path $CloneDir $script:ImpactFileName
        if (Test-Path -LiteralPath $impactFile) { Copy-Item -LiteralPath $impactFile -Destination (Join-Path $Destination $script:ImpactFileName) }
    }
    [IO.File]::WriteAllText((Join-Path $Destination 'package.txt'), (Get-DeclaredPackage $source.FullName), [Text.UTF8Encoding]::new($false))
}

# Per-check results of the checks in ChecksDir run against Repo (Maven on a scratch copy of the worktree).
function Invoke-HiddenCheckRun {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$ChecksDir)

    $repoPath = (Resolve-Path -LiteralPath $Repo).Path.TrimEnd('\')
    $checks = Get-ChecksTarget (Resolve-Path -LiteralPath $ChecksDir).Path
    Invoke-WithEnvironment (Get-MavenTrustEnvironment) { Measure-HiddenChecks $repoPath $checks }
}

function Get-CheckRunProblem {
    param([Parameter(Mandatory)][string]$CloneDir, [Parameter(Mandatory)][scriptblock]$CheckRunner)

    $staging = New-ScratchDirectory 'check-staging'
    try {
        Export-CheckFiles -CloneDir $CloneDir -Destination $staging
        $run = & $CheckRunner -Repo $CloneDir -ChecksDir $staging
    }
    finally {
        Remove-FolderQuietly -Path $staging
    }
    if (-not $run.Compiled) {
        return @("The checks do not compile, or no check could run. Maven output (tail):`n$($run.LogTail)")
    }
    if ($run.Passed * 2 -ge $run.Total) {
        return @("$($run.Passed) of $($run.Total) checks pass on the code as it is now. Fewer than half may pass: the checks must target what the ticket adds or changes, and the feature does not exist yet.")
    }
}

function Get-CheckAuthorProblem {
    param([Parameter(Mandatory)][string]$CloneDir, [Parameter(Mandatory)][scriptblock]$CheckRunner, [string]$TicketText = '')

    $structureProblems = @(Get-CheckStructureProblem -CloneDir $CloneDir -TicketText $TicketText)
    if ($structureProblems.Count -gt 0) { return $structureProblems }
    @(Get-CheckRunProblem -CloneDir $CloneDir -CheckRunner $CheckRunner)
}

function Write-CheckFixPrompt {
    param([string]$Path, [string[]]$Problems)

    $list = ($Problems | ForEach-Object { "- $_" }) -join "`n"
    Write-PromptFile -Path $Path -Text "The checks need changes:`n`n$list`n`nFix this. Only $($script:CheckFileName) and $($script:RevealFileName) may change. Run mvn -q test -Dtest=HiddenChecksTest again before you finish. Do not ask questions; nobody will answer."
}

# One author session in its own clone, corrected in the same session for up to MaxFixRounds rounds.
# Returns the problems that remain (none = valid), the last session and the rounds used.
function Invoke-CheckAuthorSession {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][string]$Title)

    $promptFile = Join-Path $Context.PromptDir "$Title.md"
    Write-PromptFile -Path $promptFile -Text (Get-CheckAuthorPrompt -TicketText $Context.TicketText)
    $session = Invoke-BudgetedLaunch -Launcher $Context.Launcher -BudgetDir $Context.BudgetDir -Estimate $script:CheckAuthorEstimateUsd `
        -LaunchArguments @{ WorkDir = $Context.CloneDir; PromptFile = $promptFile; Title = $Title; ExportDir = $Context.ExportDir }

    $fixRound = 0
    while (($problems = @(Get-CheckAuthorProblem -CloneDir $Context.CloneDir -CheckRunner $Context.CheckRunner -TicketText $Context.TicketText)).Count -gt 0) {
        if ($fixRound -ge $script:MaxFixRounds) { break }
        $fixRound++
        $fixPromptFile = Join-Path $Context.PromptDir "$Title-fix-$fixRound.md"
        Write-CheckFixPrompt -Path $fixPromptFile -Problems $problems
        $session = Invoke-BudgetedLaunch -Launcher $Context.Launcher -BudgetDir $Context.BudgetDir -Estimate $script:CheckAuthorEstimateUsd `
            -LaunchArguments @{ WorkDir = $Context.CloneDir; PromptFile = $fixPromptFile; Title = $Title; ExportDir = $Context.ExportDir; ContinueSessionId = $session.SessionId }
    }
    [pscustomobject]@{ Problems = @($problems); Session = $session; FixRounds = $fixRound }
}

function Invoke-CheckStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun},
        [scriptblock]$CheckRunner = ${function:Invoke-HiddenCheckRun}
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $checksDir = Join-Path $domainRoot 'checks'
    $budgetDir = Join-Path $LabRoot 'exports'
    $context = @{
        CloneDir = Join-Path $domainRoot 'work\s4-check-author'; PromptDir = Join-Path $domainRoot 'prompts'; BudgetDir = $budgetDir
        ExportDir = Join-Path $budgetDir "$Domain\s4"; Launcher = $LauncherScript; CheckRunner = $CheckRunner
        TicketText = Read-ExerciseTicket -DomainRoot $domainRoot
    }
    Assert-FolderIsFree -Path $checksDir

    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        # A set that stays invalid after its correction rounds is dropped and a fresh author session starts blind (D16).
        $blindReruns = 0
        while ($true) {
            $title = Get-FreshSessionTitle -ExportDir $context.ExportDir -BaseTitle "$Domain-s4-checks"
            New-StartClone -HistoryDir (Join-Path $domainRoot 'history') -Destination $context.CloneDir
            $attempt = Invoke-CheckAuthorSession -Context $context -Title $title
            if ($attempt.Problems.Count -eq 0) { break }
            if ($blindReruns -ge $script:MaxBlindReruns) {
                throw "Checks still invalid after $($script:MaxFixRounds) correction rounds and $blindReruns blind rerun(s):`n$($attempt.Problems -join "`n")"
            }
            $blindReruns++
            Write-Host "$Domain checks: still invalid after $($script:MaxFixRounds) correction rounds; a fresh author session starts blind"
            Remove-FolderQuietly -Path $context.CloneDir
        }

        Assert-IsolationAuditPassed -ExportPath $attempt.Session.ExportPath -AllowedRoot $context.CloneDir
        Export-CheckFiles -CloneDir $context.CloneDir -Destination $checksDir
        $checkCount = @(Get-CheckIds -Source ([IO.File]::ReadAllText((Join-Path $checksDir $script:CheckFileName)))).Count
        Write-Host "$Domain checks: $checkCount checks, $($attempt.FixRounds) correction round(s), $blindReruns blind rerun(s), session cost `$$($attempt.Session.Cost), $($attempt.Session.Minutes) min"
    }
    Remove-FolderQuietly -Path $context.CloneDir
    $checksDir
}
function Get-FailingChecks {
    param([Parameter(Mandatory)]$Run, [Parameter(Mandatory)][string]$ChecksDir)

    $source = [IO.File]::ReadAllText((Join-Path $ChecksDir $script:CheckFileName))
    $realNames = Get-CheckRealNames -Source $source
    $resultsById = @{}
    foreach ($result in @($Run.Results)) { $resultsById[$result.Name] = $result }
    foreach ($checkId in @(Get-CheckIds -Source $source)) {
        $result = $resultsById[$checkId]
        if ($result -and $result.Passed) { continue }
        $message = if (-not $result) { 'The check did not run.' } elseif ($result.Message) { $result.Message } else { 'The check failed without a message.' }
        [pscustomobject]@{
            Id       = $checkId
            RealName = $(if ($realNames.ContainsKey($checkId)) { $realNames[$checkId] } else { $checkId })
            Message  = $message
        }
    }
}

# Only what each failing check verifies (its real name) and the failure it produced; never the test source.
function Write-CheckFeedbackPrompt {
    param([string]$Path, $Failing)

    $entries = foreach ($check in @($Failing)) {
        $indentedMessage = ($check.Message -split "`r?`n" | ForEach-Object { "    $_" }) -join "`n"
        "- $($check.RealName)`n  Failure:`n$indentedMessage"
    }
    Write-PromptFile -Path $Path -Text "Some acceptance checks for this ticket fail against your implementation. Each entry says what the check verifies, followed by the failure it produced:`n`n$($entries -join "`n`n")`n`nFix the implementation so that these pass, keep the existing tests passing and run the whole test suite before you finish. Do not commit. Do not ask questions; nobody will answer."
}

function Remove-FailingChecks {
    param([Parameter(Mandatory)][string]$ChecksDir, $Failing)

    if (@($Failing).Count -eq 0) { return }
    $sourceFile = Join-Path $ChecksDir $script:CheckFileName
    $revealFile = Join-Path $ChecksDir $script:RevealFileName
    $withoutFailing = Remove-CheckMethods -Source ([IO.File]::ReadAllText($sourceFile)) -CheckIds @($Failing | ForEach-Object Id)
    [IO.File]::WriteAllText($sourceFile, $withoutFailing, [Text.UTF8Encoding]::new($false))
    $marked = Add-DroppedMarks -RevealText ([IO.File]::ReadAllText($revealFile)) -Dropped $Failing
    [IO.File]::WriteAllText($revealFile, $marked, [Text.UTF8Encoding]::new($false))
}

function Send-SolutionPrompt {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)]$Session, [Parameter(Mandatory)][string]$PromptFile)

    Invoke-BudgetedLaunch -Launcher $Context.Launcher -BudgetDir $Context.BudgetDir -Estimate $script:SolutionEstimateUsd -LaunchArguments @{
        WorkDir = $Context.CloneDir; PromptFile = $PromptFile; Title = $Context.Title; ExportDir = $Context.ExportDir
        ContinueSessionId = $Session.SessionId
    }
}

function Get-NextPromptFile {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][string]$Kind)

    $Context.PromptCounter++
    Join-Path $Context.PromptDir "$($Context.Title)-$Kind-$($Context.PromptCounter).md"
}

function Resolve-RedBuild {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)]$Session)

    $fixRound = 0
    while (-not ($build = & $Context.BuildRunner -WorkDir $Context.CloneDir).Passed) {
        if ($fixRound -ge $script:MaxFixRounds) {
            throw "Solution build is still red after $($script:MaxFixRounds) fix rounds:`n$($build.Output)"
        }
        $fixRound++
        $promptFile = Get-NextPromptFile -Context $Context -Kind 'build-fix'
        Write-SeedFixPrompt -Path $promptFile -BuildOutput $build.Output
        $Session = Send-SolutionPrompt -Context $Context -Session $Session -PromptFile $promptFile
    }
    $Session
}

# Runs the checks against the solution. While some fail, tells the same session which ones (name + failure message) for up to
# MaxFixRounds rounds. Returns the session, the checks still failing and the rounds used.
function Invoke-CheckFeedbackRounds {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)]$Session, [Parameter(Mandatory)][string]$ChecksDir)

    $round = 0
    while ($true) {
        $run = & $Context.CheckRunner -Repo $Context.CloneDir -ChecksDir $ChecksDir
        if (-not $run.Compiled) { throw "The checks do not compile against the solution (or no check could run):`n$($run.LogTail)" }
        $failing = @(Get-FailingChecks -Run $run -ChecksDir $ChecksDir)
        if ($failing.Count -eq 0 -or $round -ge $script:MaxFixRounds) {
            return [pscustomobject]@{ Session = $Session; Failing = $failing; Rounds = $round }
        }
        $round++
        $promptFile = Get-NextPromptFile -Context $Context -Kind 'feedback'
        Write-CheckFeedbackPrompt -Path $promptFile -Failing $failing
        $Session = Send-SolutionPrompt -Context $Context -Session $Session -PromptFile $promptFile
        $Session = Resolve-RedBuild -Context $Context -Session $Session
    }
}

function Move-ChecksToSuperseded {
    param([Parameter(Mandatory)][string]$DomainRoot)

    $number = @(Get-ChildItem -LiteralPath $DomainRoot -Directory -Filter 'checks-superseded-*').Count + 1
    Move-Item -LiteralPath (Join-Path $DomainRoot 'checks') -Destination (Join-Path $DomainRoot "checks-superseded-$number")
    $number
}

function Save-SolutionPatch {
    param([Parameter(Mandatory)][string]$CloneDir, [Parameter(Mandatory)][string]$PatchFile)

    $identity = $script:GitIdentity
    & git -C $CloneDir @identity add -A
    & git -C $CloneDir @identity diff --cached --binary --no-color "--output=$PatchFile" $script:StartTag
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $PatchFile) -or (Get-Item -LiteralPath $PatchFile).Length -eq 0) {
        throw "Could not save the solution as a patch against $($script:StartTag)"
    }
}

function Invoke-SolutionStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Alias('Launcher')][scriptblock]$LauncherScript = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$CheckRunner = ${function:Invoke-HiddenCheckRun}
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $historyDir = Join-Path $domainRoot 'history'
    $cloneDir = Join-Path $domainRoot 'work\s4-solution'
    $baselineDir = Join-Path $domainRoot 'work\s4-start-baseline'
    $checksDir = Join-Path $domainRoot 'checks'
    $solutionDir = Join-Path $domainRoot 'solution'
    $patchFile = Join-Path $solutionDir 'solution.patch'
    $budgetDir = Join-Path $LabRoot 'exports'
    $exportDir = Join-Path $budgetDir "$Domain\s4"
    $title = Get-FreshSessionTitle -ExportDir $exportDir -BaseTitle "$Domain-s4-solution"

    $ticketText = Read-ExerciseTicket -DomainRoot $domainRoot
    if (-not (Test-Path -LiteralPath (Join-Path $checksDir $script:CheckFileName))) { throw "No checks at $checksDir (run the check stage first)" }
    if (Test-Path -LiteralPath $patchFile) { throw "Folder is not empty: $patchFile already exists (delete it to regenerate)" }

    New-StartClone -HistoryDir $historyDir -Destination $cloneDir
    $context = @{
        CloneDir = $cloneDir; PromptDir = Join-Path $domainRoot 'prompts'; BudgetDir = $budgetDir; ExportDir = $exportDir
        Title = $title; Launcher = $LauncherScript; BuildRunner = $BuildRunner; CheckRunner = $CheckRunner; PromptCounter = 0
    }
    $promptFile = Join-Path $context.PromptDir "$title.md"
    Write-PromptFile -Path $promptFile -Text (Get-SolutionPrompt -TicketText $ticketText)

    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        $session = Invoke-BudgetedLaunch -Launcher $LauncherScript -BudgetDir $budgetDir -Estimate $script:SolutionEstimateUsd `
            -LaunchArguments @{ WorkDir = $cloneDir; PromptFile = $promptFile; Title = $title; ExportDir = $exportDir }
        $session = Resolve-RedBuild -Context $context -Session $session

        $dropped = [Collections.Generic.List[object]]::new()
        $feedbackRounds = 0
        $blindReruns = 0
        while ($true) {
            $outcome = Invoke-CheckFeedbackRounds -Context $context -Session $session -ChecksDir $checksDir
            $session = $outcome.Session
            $feedbackRounds += $outcome.Rounds
            if ($script:StrictSolution -and $outcome.Failing.Count -gt 0) { throw "Solution fails checks: $((@($outcome.Failing | ForEach-Object Id)) -join ', ')" }
            foreach ($check in $outcome.Failing) { $dropped.Add([pscustomobject]@{ Attempt = $blindReruns; Id = $check.Id; RealName = $check.RealName; Message = $check.Message }) }
            Remove-FailingChecks -ChecksDir $checksDir -Failing $outcome.Failing

            $remaining = @(Get-CheckIds -Source ([IO.File]::ReadAllText((Join-Path $checksDir $script:CheckFileName)))).Count
            if ($remaining -ge $script:MinChecks) { break }
            if ($blindReruns -ge $script:MaxBlindReruns) {
                throw "Only $remaining checks remain after the blind rerun (at least $($script:MinChecks) are needed); the checks are at $checksDir"
            }
            $blindReruns++
            $supersededNumber = Move-ChecksToSuperseded -DomainRoot $domainRoot
            Write-Host "$Domain solution: only $remaining checks remain; the check author reruns blind (old checks kept in checks-superseded-$supersededNumber)"
            $null = Invoke-CheckStage -Domain $Domain -LabRoot $LabRoot -LauncherScript $LauncherScript -CheckRunner $CheckRunner
        }

        Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $cloneDir
        $score = Measure-Run -Repo $cloneDir -ChecksDir $checksDir -ExportPath $session.ExportPath
        if ($score.HiddenPassed -ne $score.HiddenTotal) { throw "Solution does not pass every remaining check ($($score.HiddenPassed)/$($score.HiddenTotal))" }
        if ($score.ExistingTests -ne 'PASS') { throw "The solution breaks the existing tests ($($score.ExistingTests))" }

        New-StartClone -HistoryDir $historyDir -Destination $baselineDir
        $startRun = & $CheckRunner -Repo $baselineDir -ChecksDir $checksDir
        if (-not $startRun.Compiled) { throw "The remaining checks do not compile on $($script:StartTag):`n$($startRun.LogTail)" }
        New-Item -ItemType Directory -Path $solutionDir -Force | Out-Null
        Save-SolutionPatch -CloneDir $cloneDir -PatchFile $patchFile
        & git -C $baselineDir apply --check $patchFile
        if ($LASTEXITCODE -ne 0) { throw "The solution patch does not apply to a clean $($script:StartTag) clone" }

        Save-JsonFile -Path (Join-Path $solutionDir 'solution.score.json') -Value $score
        Save-JsonFile -Path (Join-Path $solutionDir 'start-score.json') -Value ([pscustomobject]@{ Passed = $startRun.Passed; Total = $startRun.Total; Results = @(Select-CheckNameAndOutcome $startRun.Results) })
        Save-JsonFile -Path (Join-Path $solutionDir 'solution-report.json') -Value ([pscustomobject]@{
                SessionCost = $session.Cost; FeedbackRounds = $feedbackRounds; BlindReruns = $blindReruns; DroppedChecks = $dropped.ToArray()
            })
        if ($startRun.Passed * 2 -ge $startRun.Total) {
            Write-Warning "${Domain}: $($startRun.Passed) of $($startRun.Total) checks already pass on $($script:StartTag) (expected fewer than half)"
        }
        Write-Host "$Domain solution: $($score.HiddenPassed)/$($score.HiddenTotal) checks, start $($startRun.Passed)/$($startRun.Total), existing tests $($score.ExistingTests), $feedbackRounds feedback round(s), $($dropped.Count) dropped, $blindReruns blind rerun(s), session cost `$$($session.Cost)"
    }
    Remove-FolderQuietly -Path $cloneDir
    Remove-FolderQuietly -Path $baselineDir
    Remove-Item -LiteralPath "$cloneDir.score.json" -Force -ErrorAction SilentlyContinue
    $patchFile
}
