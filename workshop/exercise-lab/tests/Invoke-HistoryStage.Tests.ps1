#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')

    $script:ForbiddenPromptWords = 'workshop|exercise|hidden|legacy|duplicat|hint|roadmap'

    function New-LabRoot {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "history-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        $dir
    }

    function Get-GitOutput {
        param([string]$Repo, [string[]]$GitArguments)
        (& git -C $Repo @GitArguments 2>&1) -join "`n"
    }

    function New-SeedRepo {
        param([string]$LabRoot, [string]$Domain = 'tasks')
        $seed = Join-Path $LabRoot "$Domain\seed"
        New-Item -ItemType Directory -Path (Join-Path $seed 'src\main\java'), (Join-Path $seed 'src\test\java'), (Join-Path $seed 'docs') -Force | Out-Null
        Set-Content (Join-Path $seed 'README.md') 'SEED README TEXT'
        Set-Content (Join-Path $seed 'docs\api.md') 'SEED API TEXT'
        Set-Content (Join-Path $seed 'src\main\java\Seed.java') 'class Seed {}'
        Set-Content (Join-Path $seed '.gitignore') @('target/', '.tmp/')
        Save-SeedCommit -SeedDir $seed
        $seed
    }

    function New-TicketsFile {
        param([string]$LabRoot, [string]$Domain = 'tasks', [int]$Count = 3, [int]$FirstNumber = 1, [string]$FileName = 'tickets.md')
        $names = 'ONE', 'TWO', 'THREE', 'FOUR', 'FIVE', 'SIX'
        $numbers = $FirstNumber..($FirstNumber + $Count - 1)
        $sections = $numbers | ForEach-Object { "## T{0:D2} Feature {1}`n`nGoal: UNIQUE-{1} goal.`n`n- Rule UNIQUE-{1}" -f $_, $names[$_ - 1] }
        $path = Join-Path $LabRoot "$Domain\roadmap\$FileName"
        New-Item -ItemType Directory -Path (Split-Path $path) -Force | Out-Null
        Set-Content $path ($sections -join "`n`n")
        $path
    }

    function Write-StubExport {
        param([string]$Path, [double]$Cost, [string]$AssistantText)
        New-Item -ItemType Directory -Path (Split-Path $Path) -Force | Out-Null
        @{
            info     = @{ cost = $Cost }
            messages = @(
                @{ type = 'user'; text = 'prompt' }
                @{ type = 'assistant'; content = @(@{ type = 'text'; text = $AssistantText }) }
            )
        } | ConvertTo-Json -Depth 6 | Set-Content -Path $Path
    }

    # A developer that adds one new source file per ticket and answers the commit-message question.
    function New-StubDeveloper {
        param([double]$CostPerLaunch = 0.10)
        $script:StubCostPerLaunch = $CostPerLaunch
        {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $script:Launches.Add([pscustomobject]@{
                    WorkDir = $WorkDir; PromptFile = $PromptFile; Title = $Title; ExportDir = $ExportDir
                    ContinueSessionId = $ContinueSessionId; Prompt = [IO.File]::ReadAllText($PromptFile)
                })
            $isFirstTurn = -not $ContinueSessionId
            if ($isFirstTurn) {
                Set-Content (Join-Path $WorkDir "src\main\java\$($Title -replace '\W', '_').java") "class X {}"
                Add-Content (Join-Path $WorkDir 'README.md') $Title
                New-Item -ItemType Directory -Path (Join-Path $WorkDir '.tmp') -Force | Out-Null
                Set-Content (Join-Path $WorkDir '.tmp\scratch.txt') 'scratch'
            }
            $exportPath = Join-Path $ExportDir "$Title.json"
            $cost = $script:StubCostPerLaunch * $script:Launches.Count
            Write-StubExport -Path $exportPath -Cost $cost -AssistantText "`"Implement $Title`"`n`nLonger explanation."
            [pscustomobject]@{ SessionId = "ses_$Title"; Cost = $cost; Minutes = 1; ExportPath = $exportPath }
        }
    }

    function New-StubBuildRunner {
        param([bool[]]$Results)
        $script:BuildResultSequence = $Results
        {
            param($WorkDir)
            $script:BuildRuns++
            $index = [math]::Min($script:BuildRuns, $script:BuildResultSequence.Count) - 1
            [pscustomobject]@{ Passed = $script:BuildResultSequence[$index]; Output = "MAVEN OUTPUT $($script:BuildRuns)" }
        }
    }

    $script:StubCpdCounter = { param($SourceDirectory) 7 }

    function Invoke-StubHistory {
        param([scriptblock]$Developer = (New-StubDeveloper), [bool[]]$Builds = @($true), [string]$Domain = 'tasks', [switch]$Resume, [string[]]$RoadmapFiles = @('tickets.md'))
        Invoke-HistoryStage -Domain $Domain -LabRoot $script:Lab -LauncherScript $Developer -BuildRunner (New-StubBuildRunner $Builds) -CpdCounter $script:StubCpdCounter -Resume:$Resume -RoadmapFiles $RoadmapFiles
    }

    # A history of 12 committed tickets with its docs at tag history-12 (the state a continuation roadmap is written from).
    function New-TwelveTicketHistory {
        param([string]$LabRoot, [string]$Domain = 'tasks')
        $history = Join-Path $LabRoot "$Domain\history"
        $null = & git clone -q (Join-Path $LabRoot "$Domain\seed") $history
        foreach ($number in 1..12) {
            Set-Content (Join-Path $history 'README.md') "HISTORY README TEXT after $number"
            Set-Content (Join-Path $history 'docs\api.md') "HISTORY API TEXT after $number"
            Set-Content (Join-Path $history "src\main\java\F$number.java") "class F$number {}"
            & git -C $history @script:GitIdentity add -A
            & git -C $history @script:GitIdentity commit -q -m "Feature $number" -m ('Ticket: T{0:D2}' -f $number)
        }
        & git -C $history tag history-12
        & git -C $history tag ex-start
        $history
    }
    function Stop-HistoryAtTicketTwo {
        $script:FailAuditOnCall = 2
        { Invoke-StubHistory } | Should -Throw 'history stopped at T02*'
        $script:FailAuditOnCall = 0
        $script:Launches.Clear()
    }
}

Describe 'Get-RoadmapTickets' {
    BeforeEach { $script:Lab = New-LabRoot }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'splits tickets.md into numbered tickets with titles and bodies' {
        $path = New-TicketsFile -LabRoot $script:Lab -Count 3

        $tickets = @(Get-RoadmapTickets -Path $path)

        $tickets.Count | Should -Be 3
        $tickets[1].Number | Should -Be 2
        $tickets[1].Title | Should -Be 'Feature TWO'
        $tickets[1].Body | Should -Match 'UNIQUE-TWO'
        $tickets[1].Body | Should -Not -Match 'UNIQUE-ONE|UNIQUE-THREE'
    }

    It 'accepts a separator after the number' {
        $path = Join-Path $script:Lab 'tickets.md'
        Set-Content $path "## T01: Reminders`n`nBody"

        (@(Get-RoadmapTickets -Path $path))[0].Title | Should -Be 'Reminders'
    }

    It 'reports a problem when the count or numbering is wrong' {
        $path = New-TicketsFile -LabRoot $script:Lab -Count 3
        $tickets = @(Get-RoadmapTickets -Path $path)

        Get-RoadmapProblem -Tickets $tickets -ExpectedCount 12 | Should -Match 'found 3'
        Get-RoadmapProblem -Tickets $tickets -ExpectedCount 3 | Should -BeNullOrEmpty
        Get-RoadmapProblem -Tickets @($tickets[0], $tickets[2]) -ExpectedCount 2 | Should -Match 'T02'
    }
}

Describe 'Invoke-HistoryStage' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Launches = [Collections.Generic.List[object]]::new()
        $script:BuildRuns = 0
        $null = New-SeedRepo -LabRoot $script:Lab
        $null = New-TicketsFile -LabRoot $script:Lab -Count 3
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'commits once per ticket with the persona in the prompt' {
        $history = Invoke-StubHistory

        $history | Should -Be (Join-Path $script:Lab 'tasks\history')
        (Get-GitOutput $history @('rev-list', '--count', 'seed..HEAD')) | Should -Be '3'
        $ticketPrompts = @($script:Launches | Where-Object { -not $_.ContinueSessionId } | ForEach-Object Prompt)
        $ticketPrompts.Count | Should -Be 3
        $ticketPrompts[0] | Should -Match 'Careful'
        $ticketPrompts[1] | Should -Match 'Rushed'
        $ticketPrompts[2] | Should -Match 'New hire'
        $ticketPrompts[0] | Should -Not -Match 'Rushed|New hire|Refactorer'
        (Get-GitOutput $history @('rev-parse', 'ex-start^{commit}')) | Should -Be (Get-GitOutput $history @('rev-parse', 'HEAD'))
    }

    It 'wraps the personas round-robin after the fourth ticket' {
        $null = New-TicketsFile -LabRoot $script:Lab -Count 5

        $null = Invoke-StubHistory

        $ticketPrompts = @($script:Launches | Where-Object { -not $_.ContinueSessionId } | ForEach-Object Prompt)
        $ticketPrompts[3] | Should -Match 'Refactorer'
        $ticketPrompts[4] | Should -Match 'Careful'
    }

    It 'uses the commit message the developer session proposes' {
        $history = Invoke-StubHistory

        $messages = (Get-GitOutput $history @('log', '--reverse', '--format=%s', 'seed..HEAD')) -split "`n"
        $messages[0] | Should -Be 'Implement tasks-s2-T01'
        $commitAsks = @($script:Launches | Where-Object { $_.ContinueSessionId -and $_.Prompt -match 'commit message' })
        $commitAsks.Count | Should -Be 3
        $commitAsks[0].ContinueSessionId | Should -Be 'ses_tasks-s2-T01'
        $commitAsks[0].Title | Should -Be 'tasks-s2-T01'
    }

    It 'falls back to the ticket title when the session gives no message' {
        $silentDeveloper = {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            if (-not $ContinueSessionId) { Set-Content (Join-Path $WorkDir "src\main\java\$($Title -replace '\W', '_').java") 'class X {}' }
            $exportPath = Join-Path $ExportDir "$Title.json"
            Write-StubExport -Path $exportPath -Cost 0.1 -AssistantText ''
            [pscustomobject]@{ SessionId = "ses_$Title"; Cost = 0.1; Minutes = 1; ExportPath = $exportPath }
        }

        $history = Invoke-StubHistory -Developer $silentDeveloper

        (Get-GitOutput $history @('log', '-1', '--format=%s')) | Should -Be 'Implement Feature THREE'
    }

    It 'never commits the agent temp folder or build output' {
        $history = Invoke-StubHistory

        $tracked = Get-GitOutput $history @('ls-files')
        $tracked | Should -Match 'src/main/java/tasks_s2_T01.java'
        $tracked | Should -Not -Match '\.tmp'
    }

    It 'sends a red build back to the same session at most twice then stops without committing' {
        { Invoke-StubHistory -Builds @($false) } | Should -Throw 'history stopped at T01: build red after 2 fix rounds*'

        $historyDir = Join-Path $script:Lab 'tasks\history'
        (Get-GitOutput $historyDir @('rev-list', '--count', 'seed..HEAD')) | Should -Be '0'
        (Get-GitOutput $historyDir @('tag', '--list', 'ex-start')) | Should -BeNullOrEmpty
        $script:Launches.Count | Should -Be 3
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s2-T01'
        $script:Launches[1].Title | Should -Be $script:Launches[0].Title
        $script:Launches[1].Prompt | Should -Match 'MAVEN OUTPUT 1'
        $script:Launches[2].Prompt | Should -Match 'MAVEN OUTPUT 2'
        Test-Path (Join-Path $script:Lab 'tasks\history-report.json') | Should -BeFalse
    }

    It 'accepts a build that turns green in a fix round and commits it' {
        $history = Invoke-StubHistory -Builds @($false, $true)

        (Get-GitOutput $history @('rev-list', '--count', 'seed..HEAD')) | Should -Be '3'
        $log = Get-Content (Join-Path $script:Lab 'tasks\history-tickets.json') -Raw | ConvertFrom-Json
        $log[0].FixRounds | Should -Be 1
        $log[1].FixRounds | Should -Be 0
    }

    It 'never shows other tickets' {
        $null = Invoke-StubHistory

        $secondTicketPrompts = @($script:Launches | Where-Object { $_.Title -eq 'tasks-s2-T02' } | ForEach-Object Prompt)
        $secondTicketPrompts[0] | Should -Match 'UNIQUE-TWO'
        foreach ($prompt in $secondTicketPrompts) {
            $prompt | Should -Not -Match 'UNIQUE-ONE'
            $prompt | Should -Not -Match 'UNIQUE-THREE'
        }
    }

    It 'renders prompts without placeholders or workshop vocabulary, outside the history folder' {
        $null = Invoke-StubHistory

        foreach ($launch in $script:Launches) {
            $launch.Prompt | Should -Not -Match '\{\{'
            $launch.Prompt | Should -Not -Match $script:ForbiddenPromptWords
            $launch.PromptFile | Should -Not -BeLike (Join-Path $script:Lab 'tasks\history\*')
        }
        $script:Launches[0].Prompt | Should -Match 'Keep README.md and docs/api.md current'
        $script:Launches[0].Prompt | Should -Match 'Do not commit'
        $script:Launches[0].WorkDir | Should -Be (Join-Path $script:Lab 'tasks\history')
        $script:Launches[0].ExportDir | Should -Be (Join-Path $script:Lab 'exports\tasks\s2')
    }

    It 'audits each ticket session against the history folder before committing' {
        $history = Invoke-StubHistory

        Should -Invoke Test-RunIsolation -Times 3 -Exactly -ParameterFilter {
            $AllowedRoot -eq $history -and $ExportPath -like (Join-Path $script:Lab 'exports\tasks\s2\tasks-s2-T0?.json')
        }
    }

    It 'stops without committing when the isolation audit fails' {
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $false; Violations = @('read outside run folder: C:\secret') } }

        { Invoke-StubHistory } | Should -Throw 'history stopped at T01: Isolation audit failed*C:\secret*'

        (Get-GitOutput (Join-Path $script:Lab 'tasks\history') @('rev-list', '--count', 'seed..HEAD')) | Should -Be '0'
    }

    It 'refuses to launch the next ticket when the budget cap would be crossed' {
        Write-StubExport -Path (Join-Path $script:Lab 'exports\spent.json') -Cost 48.5

        { Invoke-StubHistory -Developer (New-StubDeveloper -CostPerLaunch 0.5) } | Should -Throw 'history stopped at T02*budget*'
    }

    It 'releases the budget reservation even when the launcher throws' {
        $exploding = { param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId) throw 'launcher exploded' }

        { Invoke-StubHistory -Developer $exploding } | Should -Throw '*launcher exploded*'

        @(Get-Content -Raw (Join-Path $script:Lab 'exports\reservations.json') | ConvertFrom-Json).Count | Should -Be 0
    }

    It 'stops when a developer session changes nothing' {
        $idleDeveloper = {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $exportPath = Join-Path $ExportDir "$Title.json"
            Write-StubExport -Path $exportPath -Cost 0.1 -AssistantText 'Nothing'
            [pscustomobject]@{ SessionId = "ses_$Title"; Cost = 0.1; Minutes = 1; ExportPath = $exportPath }
        }

        { Invoke-StubHistory -Developer $idleDeveloper } | Should -Throw 'history stopped at T01: nothing to commit*'
    }

    It 'writes the history report and the per-ticket log, and tags ex-start' {
        $history = Invoke-StubHistory

        $report = Get-Content (Join-Path $script:Lab 'tasks\history-report.json') -Raw | ConvertFrom-Json
        $report.Commits | Should -Be 3
        $report.MainClasses | Should -Be 4
        $report.TestsPass | Should -BeTrue
        $report.CpdBlocks | Should -Be 7
        $log = Get-Content (Join-Path $script:Lab 'tasks\history-tickets.json') -Raw | ConvertFrom-Json
        @($log).Count | Should -Be 3
        $log[0].Persona | Should -Be 'Careful'
        $log[0].Title | Should -Be 'Feature ONE'
        (Get-GitOutput $history @('tag', '--list', 'ex-start')) | Should -Be 'ex-start'
    }

    It 'refuses to overwrite an existing history folder' {
        $historyDir = Join-Path $script:Lab 'tasks\history'
        New-Item -ItemType Directory -Path $historyDir -Force | Out-Null
        Set-Content (Join-Path $historyDir 'keep.txt') 'mine'

        { Invoke-StubHistory } | Should -Throw '*not empty*'

        $script:Launches.Count | Should -Be 0
    }

    It 'refuses to run without a roadmap' {
        Remove-Item (Join-Path $script:Lab 'tasks\roadmap') -Recurse -Force

        { Invoke-StubHistory } | Should -Throw '*tickets*'
    }
}

Describe 'Invoke-HistoryStage -Resume' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Launches = [Collections.Generic.List[object]]::new()
        $script:BuildRuns = 0
        $script:AuditCalls = 0
        $script:FailAuditOnCall = 0
        $null = New-SeedRepo -LabRoot $script:Lab
        $null = New-TicketsFile -LabRoot $script:Lab -Count 3
        Mock Test-RunIsolation {
            $script:AuditCalls++
            $failing = $script:AuditCalls -eq $script:FailAuditOnCall
            [pscustomobject]@{ Passed = -not $failing; Violations = $(if ($failing) { @('read outside run folder: C:\secret') } else { @() }) }
        }
        $script:HistoryDir = Join-Path $script:Lab 'tasks\history'
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'continues after the last committed ticket in a fresh session and never re-runs committed tickets' {
        Stop-HistoryAtTicketTwo
        $firstCommit = Get-GitOutput $script:HistoryDir @('rev-parse', 'HEAD')

        $null = Invoke-StubHistory -Resume

        (Get-GitOutput $script:HistoryDir @('rev-list', '--count', 'seed..HEAD')) | Should -Be '3'
        (Get-GitOutput $script:HistoryDir @('log', '--format=%H', '--skip=1', 'seed..HEAD')) | Should -Match $firstCommit
        $ticketLaunches = @($script:Launches | Where-Object { -not $_.ContinueSessionId })
        $ticketLaunches.Count | Should -Be 2
        $ticketLaunches[0].Prompt | Should -Match 'UNIQUE-TWO'
        $ticketLaunches[0].Prompt | Should -Match 'Rushed'
        $ticketLaunches[1].Prompt | Should -Match 'New hire'
        @($script:Launches | Where-Object { $_.Prompt -match 'UNIQUE-ONE' }).Count | Should -Be 0
        (Get-GitOutput $script:HistoryDir @('tag', '--list', 'ex-start')) | Should -Be 'ex-start'
        (Get-Content (Join-Path $script:Lab 'tasks\history-report.json') -Raw | ConvertFrom-Json).Commits | Should -Be 3
    }

    It 'drops the uncommitted work of the stopped ticket' {
        Stop-HistoryAtTicketTwo
        (Get-Content (Join-Path $script:HistoryDir 'README.md')) | Should -Contain 'tasks-s2-T02'

        $null = Invoke-StubHistory -Resume

        $tracked = Get-GitOutput $script:HistoryDir @('ls-files')
        $tracked | Should -Not -Match 'tasks_s2_T02\.java'
        $tracked | Should -Match 'tasks_s2_T02_retry_1\.java'
        (Get-Content (Join-Path $script:HistoryDir 'README.md')) | Should -Not -Contain 'tasks-s2-T02'
        (Get-GitOutput $script:HistoryDir @('status', '--short')) | Should -BeNullOrEmpty
    }

    It 'keeps the stopped attempt''s export and uses a new session title for the retry' {
        Stop-HistoryAtTicketTwo

        $null = Invoke-StubHistory -Resume

        Test-Path (Join-Path $script:Lab 'exports\tasks\s2\tasks-s2-T02.json') | Should -BeTrue
        Test-Path (Join-Path $script:Lab 'exports\tasks\s2\tasks-s2-T02-retry-1.json') | Should -BeTrue
        ($script:Launches | Where-Object { $_.Prompt -match 'UNIQUE-TWO' }).Title | Should -Be 'tasks-s2-T02-retry-1'
        @($script:Launches | Where-Object { $_.Title -eq 'tasks-s2-T02-retry-1' -and $_.ContinueSessionId }).Count | Should -Be 1
    }

    It 'records the ticket id as a git trailer and keeps the per-ticket log complete' {
        Stop-HistoryAtTicketTwo
        $null = Invoke-StubHistory -Resume

        (Get-GitOutput $script:HistoryDir @('log', '-1', '--format=%(trailers:key=Ticket,valueonly)')).Trim() | Should -Be 'T03'
        $log = @(Get-Content (Join-Path $script:Lab 'tasks\history-tickets.json') -Raw | ConvertFrom-Json)
        ($log.Ticket -join ',') | Should -Be 'T01,T02,T03'
        $log[1].Persona | Should -Be 'Rushed'
    }

    It 'maps commits without a trailer by order' {
        $null = & git clone -q (Join-Path $script:Lab 'tasks\seed') $script:HistoryDir
        foreach ($name in 'One', 'Two') {
            Set-Content (Join-Path $script:HistoryDir "src\main\java\$name.java") "class $name {}"
            & git -C $script:HistoryDir @script:GitIdentity add -A
            & git -C $script:HistoryDir @script:GitIdentity commit -q -m "Add $name"
        }

        $null = Invoke-StubHistory -Resume

        $ticketLaunches = @($script:Launches | Where-Object { -not $_.ContinueSessionId })
        $ticketLaunches.Count | Should -Be 1
        $ticketLaunches[0].Prompt | Should -Match 'UNIQUE-THREE'
        $ticketLaunches[0].Prompt | Should -Match 'New hire'
    }

    It 'refuses a history whose trailers do not match the commit order' {
        $null = & git clone -q (Join-Path $script:Lab 'tasks\seed') $script:HistoryDir
        Set-Content (Join-Path $script:HistoryDir 'src\main\java\One.java') 'class One {}'
        & git -C $script:HistoryDir @script:GitIdentity add -A
        & git -C $script:HistoryDir @script:GitIdentity commit -q -m 'Add One' -m 'Ticket: T02'

        { Invoke-StubHistory -Resume } | Should -Throw '*T02*'

        $script:Launches.Count | Should -Be 0
    }

    It 'only writes the report when every ticket is committed' {
        $null = Invoke-StubHistory
        Remove-Item (Join-Path $script:Lab 'tasks\history-report.json')
        $script:Launches.Clear()

        $null = Invoke-StubHistory -Resume

        $script:Launches.Count | Should -Be 0
        (Get-Content (Join-Path $script:Lab 'tasks\history-report.json') -Raw | ConvertFrom-Json).Commits | Should -Be 3
    }

    It 'starts from scratch when -Resume is given but no history exists' {
        $null = Invoke-StubHistory -Resume

        (Get-GitOutput $script:HistoryDir @('rev-list', '--count', 'seed..HEAD')) | Should -Be '3'
    }

    It 'still refuses an existing history without -Resume' {
        Stop-HistoryAtTicketTwo

        { Invoke-StubHistory } | Should -Throw '*not empty*'
    }
}
Describe 'Invoke-RoadmapStage -Part 2 (continuation)' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Launches = [Collections.Generic.List[object]]::new()
        $null = New-SeedRepo -LabRoot $script:Lab
        $script:History = New-TwelveTicketHistory -LabRoot $script:Lab
        # The working tree moves on after the tag; the PM must still see the tagged docs.
        Set-Content (Join-Path $script:History 'README.md') 'LATER README TEXT'
        $script:TicketCounts = @(12)
        $script:RoadmapFirstNumber = 13
        $script:RoadmapStub = {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $script:Launches.Add([pscustomobject]@{
                    WorkDir = $WorkDir; PromptFile = $PromptFile; Title = $Title; ExportDir = $ExportDir
                    ContinueSessionId = $ContinueSessionId; Prompt = [IO.File]::ReadAllText($PromptFile)
                    FolderContentsAtLaunch = @(Get-ChildItem $WorkDir -Force | ForEach-Object Name)
                })
            $count = $script:TicketCounts[[math]::Min($script:Launches.Count, $script:TicketCounts.Count) - 1]
            $first = $script:RoadmapFirstNumber
            $sections = $first..($first + $count - 1) | ForEach-Object { "## T{0:D2} Continued {0}`n`nGoal text." -f $_ }
            Set-Content (Join-Path $WorkDir 'tickets.md') ($sections -join "`n`n")
            $exportPath = Join-Path $ExportDir "$Title.json"
            Write-StubExport -Path $exportPath -Cost 0.2 -AssistantText 'done'
            [pscustomobject]@{ SessionId = 'ses_road2'; Cost = 0.2; Minutes = 1; ExportPath = $exportPath }
        }
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'pastes the history docs at the tag, runs in an empty folder and stores tickets-2.md numbered from T13' {
        $null = New-TicketsFile -LabRoot $script:Lab -Count 3

        $path = Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -Part 2 -SourceTag history-12 -LauncherScript $script:RoadmapStub

        $path | Should -Be (Join-Path $script:Lab 'tasks\roadmap\tickets-2.md')
        $tickets = @(Get-RoadmapTickets -Path $path)
        $tickets.Count | Should -Be 12
        $tickets[0].Number | Should -Be 13
        $tickets[11].Number | Should -Be 24
        Test-Path (Join-Path $script:Lab 'tasks\roadmap\tickets.md') | Should -BeTrue
        $launch = $script:Launches[0]
        $launch.FolderContentsAtLaunch | Should -BeNullOrEmpty
        $launch.WorkDir | Should -Be (Join-Path $script:Lab 'tasks\roadmap-2')
        $launch.Title | Should -Be 'tasks-s1-roadmap-2'
        $launch.PromptFile | Should -Not -BeLike (Join-Path $script:Lab 'tasks\roadmap*')
        $launch.Prompt | Should -Match 'HISTORY README TEXT after 12'
        $launch.Prompt | Should -Match 'HISTORY API TEXT after 12'
        $launch.Prompt | Should -Not -Match 'LATER README TEXT|SEED README TEXT|SEED API TEXT'
        $launch.Prompt | Should -Match '## T13 Short title'
        $launch.Prompt | Should -Match '13 to 24'
        $launch.Prompt | Should -Not -Match '\{\{'
        $launch.Prompt | Should -Not -Match 'workshop|exercise|hidden|legacy|duplicat|hint|T01'
    }

    It 'audits the continuation session against its own folder' {
        $null = Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -Part 2 -SourceTag history-12 -LauncherScript $script:RoadmapStub

        Should -Invoke Test-RunIsolation -Times 1 -Exactly -ParameterFilter {
            $AllowedRoot -eq (Join-Path $script:Lab 'tasks\roadmap-2') -and $ExportPath -eq (Join-Path $script:Lab 'exports\tasks\s1\tasks-s1-roadmap-2.json')
        }
    }

    It 'sends a roadmap that restarts at T01 back to the same session, naming T13' {
        $script:RoadmapFirstNumber = 1

        { Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -Part 2 -SourceTag history-12 -LauncherScript $script:RoadmapStub } |
            Should -Throw '*Roadmap still invalid*T13*'

        $script:Launches.Count | Should -Be 3
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_road2'
        $script:Launches[1].Prompt | Should -Match 'T13'
    }

    It 'requires a source tag for a continuation' {
        { Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -Part 2 -LauncherScript $script:RoadmapStub } | Should -Throw '*SourceTag*'
        $script:Launches.Count | Should -Be 0
    }
}

Describe 'Invoke-HistoryStage -RoadmapFiles (continuation)' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Launches = [Collections.Generic.List[object]]::new()
        $script:BuildRuns = 0
        $null = New-SeedRepo -LabRoot $script:Lab
        $null = New-TicketsFile -LabRoot $script:Lab -Count 3
        $null = New-TicketsFile -LabRoot $script:Lab -Count 3 -FirstNumber 4 -FileName 'tickets-2.md'
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
        $script:HistoryDir = Join-Path $script:Lab 'tasks\history'
        $null = Invoke-StubHistory
        $script:FirstPhaseHead = Get-GitOutput $script:HistoryDir @('rev-parse', 'HEAD')
        $script:Launches.Clear()
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'continues the numbering, keeps the personas going by index and never re-runs earlier tickets' {
        $null = Invoke-StubHistory -Resume -RoadmapFiles @('tickets.md', 'tickets-2.md')

        (Get-GitOutput $script:HistoryDir @('rev-list', '--count', 'seed..HEAD')) | Should -Be '6'
        $ticketLaunches = @($script:Launches | Where-Object { -not $_.ContinueSessionId })
        $ticketLaunches.Count | Should -Be 3
        ($ticketLaunches.Title -join ',') | Should -Be 'tasks-s2-T04,tasks-s2-T05,tasks-s2-T06'
        $ticketLaunches[0].Prompt | Should -Match 'Refactorer'
        $ticketLaunches[1].Prompt | Should -Match 'Careful'
        $ticketLaunches[2].Prompt | Should -Match 'Rushed'
        $ticketLaunches[0].Prompt | Should -Match 'UNIQUE-FOUR'
        $ticketLaunches[0].Prompt | Should -Not -Match 'UNIQUE-ONE|UNIQUE-THREE|UNIQUE-FIVE'
        (Get-GitOutput $script:HistoryDir @('log', '-1', '--format=%(trailers:key=Ticket,valueonly)')).Trim() | Should -Be 'T06'
        $log = @(Get-Content (Join-Path $script:Lab 'tasks\history-tickets.json') -Raw | ConvertFrom-Json)
        ($log.Ticket -join ',') | Should -Be 'T01,T02,T03,T04,T05,T06'
    }

    It 'renames ex-start to history-<n> before continuing and tags ex-start again after the last ticket' {
        $null = Invoke-StubHistory -Resume -RoadmapFiles @('tickets.md', 'tickets-2.md')

        (Get-GitOutput $script:HistoryDir @('rev-parse', 'history-3^{commit}')) | Should -Be $script:FirstPhaseHead
        (Get-GitOutput $script:HistoryDir @('rev-parse', 'ex-start^{commit}')) | Should -Be (Get-GitOutput $script:HistoryDir @('rev-parse', 'HEAD'))
        (Get-GitOutput $script:HistoryDir @('rev-list', '--count', 'history-3..ex-start')) | Should -Be '3'
    }

    It 'regenerates the history report after the last ticket' {
        $null = Invoke-StubHistory -Resume -RoadmapFiles @('tickets.md', 'tickets-2.md')

        $report = Get-Content (Join-Path $script:Lab 'tasks\history-report.json') -Raw | ConvertFrom-Json
        $report.Commits | Should -Be 6
        $report.MainClasses | Should -Be 7
    }

    It 'has already moved ex-start to history-<n> when the continuation stops, so the finished part stays marked' {
        $script:AuditCalls = 0
        Mock Test-RunIsolation {
            $script:AuditCalls++
            $failing = $script:AuditCalls -eq 2
            [pscustomobject]@{ Passed = -not $failing; Violations = $(if ($failing) { @('read outside run folder: C:\secret') } else { @() }) }
        }

        { Invoke-StubHistory -Resume -RoadmapFiles @('tickets.md', 'tickets-2.md') } | Should -Throw 'history stopped at T05*'

        (Get-GitOutput $script:HistoryDir @('tag', '--list', 'ex-start')) | Should -BeNullOrEmpty
        (Get-GitOutput $script:HistoryDir @('rev-list', '--count', 'history-3..HEAD')) | Should -Be '1'
    }

    It 'refuses a continuation roadmap that does not continue the numbering' {
        $null = New-TicketsFile -LabRoot $script:Lab -Count 3 -FirstNumber 5 -FileName 'tickets-2.md'

        { Invoke-StubHistory -Resume -RoadmapFiles @('tickets.md', 'tickets-2.md') } | Should -Throw '*T04*'

        $script:Launches.Count | Should -Be 0
    }
}
Describe 'Get-HistoryReport' {
    BeforeEach { $script:Lab = New-LabRoot; $script:BuildRuns = 0 }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'counts main classes, test methods, commits since the seed, and reports build and CPD results' {
        $gitIdentity = $script:GitIdentity
        $seed = New-SeedRepo -LabRoot $script:Lab
        Set-Content (Join-Path $seed 'src\test\java\ATest.java') "class ATest {`n @Test void one() {}`n @ParameterizedTest void two() {}`n}"
        Set-Content (Join-Path $seed 'src\main\java\Other.java') 'class Other {}'
        & git -C $seed @gitIdentity add -A
        & git -C $seed @gitIdentity commit -q -m 'one more'

        $report = Get-HistoryReport -Repo $seed -BuildRunner (New-StubBuildRunner @($false)) -CpdCounter { param($SourceDirectory) 3 }

        $report.MainClasses | Should -Be 2
        $report.Tests | Should -Be 2
        $report.TestsPass | Should -BeFalse
        $report.CpdBlocks | Should -Be 3
        $report.Commits | Should -Be 1
    }
}

Describe 'Get-LastAssistantText' {
    It 'returns only the text of the final turn' {
        $path = Join-Path ([IO.Path]::GetTempPath()) "export-$([guid]::NewGuid().ToString('N')).json"
        @{
            messages = @(
                @{ type = 'user'; text = 'first' }
                @{ type = 'assistant'; content = @(@{ type = 'text'; text = 'old summary' }) }
                @{ type = 'user'; text = 'commit message?' }
                @{ type = 'assistant'; content = @(@{ type = 'reasoning'; text = 'thinking' }, @{ type = 'text'; text = 'Add reminders' }) }
                @{ type = 'idle' }
            )
        } | ConvertTo-Json -Depth 6 | Set-Content $path
        try { Get-LastAssistantText -ExportPath $path | Should -Be 'Add reminders' }
        finally { Remove-Item $path -Force }
    }

    It 'returns nothing when the final turn has no text' {
        $path = Join-Path ([IO.Path]::GetTempPath()) "export-$([guid]::NewGuid().ToString('N')).json"
        @{
            messages = @(
                @{ type = 'assistant'; content = @(@{ type = 'text'; text = 'old summary' }) }
                @{ type = 'user'; text = 'commit message?' }
                @{ type = 'assistant'; content = @(@{ type = 'reasoning'; text = 'thinking' }) }
            )
        } | ConvertTo-Json -Depth 6 | Set-Content $path
        try { Get-LastAssistantText -ExportPath $path | Should -BeNullOrEmpty }
        finally { Remove-Item $path -Force }
    }
}

Describe 'Invoke-RoadmapStage' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Launches = [Collections.Generic.List[object]]::new()
        $null = New-SeedRepo -LabRoot $script:Lab
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }

        # Writes tickets.md with the next entry of $script:TicketCounts (the last one repeats).
        $script:TicketCounts = @(12)
        $script:RoadmapFirstNumber = 1
        $script:RoadmapStub = {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $script:Launches.Add([pscustomobject]@{
                    WorkDir = $WorkDir; PromptFile = $PromptFile; Title = $Title; ExportDir = $ExportDir
                    ContinueSessionId = $ContinueSessionId; Prompt = [IO.File]::ReadAllText($PromptFile)
                    FolderContentsAtLaunch = @(Get-ChildItem $WorkDir -Force | ForEach-Object Name)
                })
            $count = $script:TicketCounts[[math]::Min($script:Launches.Count, $script:TicketCounts.Count) - 1]
            $first = $script:RoadmapFirstNumber
            $sections = $first..($first + $count - 1) | ForEach-Object { "## T{0:D2} Ticket number {0}`n`nGoal text." -f $_ }
            Set-Content (Join-Path $WorkDir 'tickets.md') ($sections -join "`n`n")
            $exportPath = Join-Path $ExportDir "$Title.json"
            Write-StubExport -Path $exportPath -Cost 0.2 -AssistantText 'done'
            [pscustomobject]@{ SessionId = 'ses_road'; Cost = 0.2; Minutes = 1; ExportPath = $exportPath }
        }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'pastes only the seed README and API doc into the prompt and runs in an empty folder' {
        $path = Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub

        $path | Should -Be (Join-Path $script:Lab 'tasks\roadmap\tickets.md')
        @(Get-RoadmapTickets -Path $path).Count | Should -Be 12
        $launch = $script:Launches[0]
        $launch.FolderContentsAtLaunch | Should -BeNullOrEmpty
        $launch.WorkDir | Should -Be (Join-Path $script:Lab 'tasks\roadmap')
        $launch.Title | Should -Be 'tasks-s1-roadmap'
        $launch.ExportDir | Should -Be (Join-Path $script:Lab 'exports\tasks\s1')
        $launch.PromptFile | Should -Not -BeLike (Join-Path $script:Lab 'tasks\roadmap\*')
        $launch.Prompt | Should -Match 'SEED README TEXT'
        $launch.Prompt | Should -Match 'SEED API TEXT'
        $launch.Prompt | Should -Not -Match '\{\{'
        $launch.Prompt | Should -Not -Match 'workshop|exercise|hidden|legacy|duplicat|hint'
    }

    It 'audits the roadmap session against the roadmap folder' {
        $null = Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub

        Should -Invoke Test-RunIsolation -Times 1 -Exactly -ParameterFilter {
            $AllowedRoot -eq (Join-Path $script:Lab 'tasks\roadmap') -and $ExportPath -eq (Join-Path $script:Lab 'exports\tasks\s1\tasks-s1-roadmap.json')
        }
    }

    It 'sends a malformed roadmap back to the same session' {
        $script:TicketCounts = @(11, 12)

        $path = Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub

        @(Get-RoadmapTickets -Path $path).Count | Should -Be 12
        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_road'
        $script:Launches[1].Title | Should -Be $script:Launches[0].Title
        $script:Launches[1].Prompt | Should -Match 'found 11'
    }

    It 'stops after two correction rounds' {
        $script:TicketCounts = @(5)

        { Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub } | Should -Throw '*Roadmap still invalid*2 correction rounds*'

        $script:Launches.Count | Should -Be 3
    }

    It 'reserves the cheaper roadmap estimate instead of the developer estimate' {
        Write-StubExport -Path (Join-Path $script:Lab 'exports\spent.json') -Cost 49.4

        $null = Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub

        $script:Launches.Count | Should -Be 1
    }

    It 'refuses when even the roadmap estimate would cross the cap' {
        Write-StubExport -Path (Join-Path $script:Lab 'exports\spent.json') -Cost 49.8

        { Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub } | Should -Throw '*budget*'

        $script:Launches.Count | Should -Be 0
    }

    It 'refuses to overwrite a non-empty roadmap folder' {
        $null = New-TicketsFile -LabRoot $script:Lab -Count 2

        { Invoke-RoadmapStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:RoadmapStub } | Should -Throw '*not empty*'

        $script:Launches.Count | Should -Be 0
    }
}

Describe 'Personas' {
    It 'has the four personas in the fixed order, in plain words' {
        $personas = @(Get-Content (Join-Path $PSScriptRoot '..\prompts\personas.json') -Raw | ConvertFrom-Json)

        ($personas.name -join ',') | Should -Be 'Careful,Rushed,New hire,Refactorer'
        ($personas.text -join ' ') | Should -Not -Match $script:ForbiddenPromptWords
    }
}
