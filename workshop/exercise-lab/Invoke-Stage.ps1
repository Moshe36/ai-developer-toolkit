# Stage functions of the simulated-history pipeline (S0 seed, S1 roadmap and S2 history now; S3-S4 are added as their tasks land).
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
#   exports\<domain>\<stage>\         session exports, one file per session (<domain>-<stage>-<name>.json).
#                                     exports\ is the single budget dir of the whole spike: the $50 cap is global
#                                     because Get-SpentCost is recursive.

. (Join-Path $PSScriptRoot 'Invoke-CleanRun.ps1')
. (Join-Path $PSScriptRoot 'Budget.ps1')
. (Join-Path $PSScriptRoot 'Test-RunIsolation.ps1')
. (Join-Path $PSScriptRoot 'Measure-Run.ps1')

$script:DefaultLabRoot = 'C:\Users\moshemoa\exercise-lab'
$script:SeedPromptTemplate = Join-Path $PSScriptRoot 'prompts\s0-seed.md'
$script:RoadmapPromptTemplate = Join-Path $PSScriptRoot 'prompts\s1-roadmap.md'
$script:DeveloperPromptTemplate = Join-Path $PSScriptRoot 'prompts\s2-developer.md'
$script:PersonasFile = Join-Path $PSScriptRoot 'prompts\personas.json'
$script:SessionEstimateUsd = 1.00
$script:RoadmapEstimateUsd = 0.50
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

function Get-SeedPrompt {
    param([Parameter(Mandatory)][string]$Domain)

    $domainInfo = $script:SeedDomains[$Domain]
    if (-not $domainInfo) { throw "Unknown domain '$Domain'" }
    [IO.File]::ReadAllText($script:SeedPromptTemplate).
        Replace('{{DOMAIN_DESCRIPTION}}', $domainInfo.Description).
        Replace('{{DOMAIN}}', $domainInfo.Name)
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
        $outputLines = @(& mvn -q test 2>&1 | ForEach-Object { "$_" })
        [pscustomobject]@{ Passed = ($LASTEXITCODE -eq 0); Output = ($outputLines -join "`n") }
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

function Invoke-SeedStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [scriptblock]$Launcher = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild}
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
    [IO.File]::WriteAllText($seedPromptFile, (Get-SeedPrompt -Domain $Domain), [Text.UTF8Encoding]::new($false))

    $null = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
        $launchArguments = @{ WorkDir = $seedDir; PromptFile = $seedPromptFile; Title = $title; ExportDir = $exportDir }
        $session = Invoke-BudgetedLaunch -Launcher $Launcher -LaunchArguments $launchArguments -BudgetDir $budgetDir

        $fixRound = 0
        while (-not ($build = & $BuildRunner -WorkDir $seedDir).Passed) {
            if ($fixRound -ge $script:MaxFixRounds) {
                throw "Seed build is still red after $($script:MaxFixRounds) fix rounds:`n$($build.Output)"
            }
            $fixRound++
            $fixPromptFile = Join-Path $promptDir "s0-fix-$fixRound.md"
            Write-SeedFixPrompt -Path $fixPromptFile -BuildOutput $build.Output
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

    [IO.File]::ReadAllText($script:RoadmapPromptTemplate).
        Replace('{{README}}', $ReadmeText.TrimEnd()).
        Replace('{{API_DOC}}', $ApiDocText.TrimEnd()).
        Replace('{{TICKET_COUNT}}', "$TicketCount").
        Replace('{{FIRST_NUMBER}}', ('{0:D2}' -f $FirstNumber)).
        Replace('{{LAST_NUMBER}}', ('{0:D2}' -f ($FirstNumber + $TicketCount - 1)))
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
    [IO.File]::ReadAllText($script:DeveloperPromptTemplate).
        Replace('{{PERSONA}}', $Persona.text).
        Replace('{{TICKET}}', $ticketText)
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