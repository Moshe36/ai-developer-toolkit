#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')
    . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
    . (Join-Path $PSScriptRoot '..\Invoke-LegacyHistory.ps1')

    function Read-Git {
        param([string]$Repo)
        (& git -C $Repo @args 2>$null)
    }

    function New-TempRoot {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "legacy-history-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        $dir
    }

    function New-Spike6History {
        param([string]$Root)
        $repo = Join-Path $Root 'spike6\tasks\history'
        New-Item -ItemType Directory -Path (Join-Path $repo 'docs') -Force | Out-Null
        $id = $script:GitIdentity
        & git -C $repo init -q -b main
        Set-Content (Join-Path $repo 'docs\api.md') 'API-AT-SEED'
        & git -C $repo @id add -A; & git -C $repo @id commit -q -m 'Initial seed'; & git -C $repo tag seed
        foreach ($t in 'T01', 'T02') {
            Set-Content (Join-Path $repo 'docs\api.md') "API-AT-$t"
            & git -C $repo @id add -A; & git -C $repo @id commit -q -m "work $t" -m "Ticket: $t"
        }
        Join-Path $Root 'spike6'
    }

    function New-Lab {
        param([string]$Root)
        $lab = Join-Path $Root 'lab'
        $seed = Join-Path $lab 'tasks\seed'
        New-Item -ItemType Directory -Path (Join-Path $seed 'src\main\java'), (Join-Path $seed 'docs') -Force | Out-Null
        Set-Content (Join-Path $seed 'README.md') 'SEED'
        Set-Content (Join-Path $seed 'src\main\java\Work.java') '// seed'
        Set-Content (Join-Path $seed 'docs\api.md') 'SEED API'
        Set-Content (Join-Path $seed '.gitignore') @('target/', '.tmp/')
        Save-SeedCommit -SeedDir $seed
        $roadmap = Join-Path $lab 'tasks\roadmap'
        New-Item -ItemType Directory -Path $roadmap -Force | Out-Null
        Set-Content (Join-Path $roadmap 'tickets.md') "## T01 Filter one`n`nTICKET-ONE-TEXT`n`n## T02 Filter two`n`nTICKET-TWO-TEXT"
        $lab
    }

    function New-FixtureTimeline {
        @(
            [pscustomobject]@{ unit = 'U01'; kind = 'ticket'; ticket = 'T01'; persona = 'Architect'; branch = $true; steps = 2; area = 'task filters' }
            [pscustomobject]@{ unit = 'U02'; kind = 'event'; event = 'hotfix'; persona = 'Migrator'; branch = $false; steps = 1; area = 'status filtering' }
            [pscustomobject]@{ unit = 'U03'; kind = 'event'; event = 'test-rewrite'; persona = 'Framework fan'; branch = $true; steps = 2; area = 'TASK-AREA-X' }
            [pscustomobject]@{ unit = 'U04'; kind = 'ticket'; ticket = 'T02'; persona = 'Migrator'; branch = $false; steps = 1; area = 'assignee' }
        )
    }

    # Edits a file on every work prompt; answers commit-message prompts without touching files.
    # $script:ThrowWhen decides (from the launch record) whether a launch throws.
    $script:StubLauncher = {
        param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
        $prompt = [IO.File]::ReadAllText($PromptFile)
        $record = [pscustomobject]@{ Title = $Title; Prompt = $prompt; Continue = $ContinueSessionId; Head = ((& git -C $WorkDir rev-parse HEAD) -join '') }
        $script:Launches.Add($record)
        if ($script:ThrowWhen -and (& $script:ThrowWhen $record)) { throw 'stub launcher failure' }
        $isMessageTurn = $prompt -match 'commit message'
        if (-not $isMessageTurn) { Add-Content (Join-Path $WorkDir 'src\main\java\Work.java') "// $Title $($script:Launches.Count)" }
        $exportPath = Join-Path $ExportDir "$Title.json"
        New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
        @{ info = @{ cost = 0.1 }; messages = @(@{ type = 'user'; text = 'p' }, @{ type = 'assistant'; content = @(@{ type = 'text'; text = 'did stuff' }) }) } |
            ConvertTo-Json -Depth 6 | Set-Content $exportPath
        [pscustomobject]@{ SessionId = "ses_$Title"; Cost = 0.1; Minutes = 1; ExportPath = $exportPath }
    }
    $script:StubBuild = { param($WorkDir) [pscustomobject]@{ Passed = $true; Output = 'ok' } }
    $script:StubContract = {
        param($WorkDir, $SuiteDir)
        $suite = Split-Path $SuiteDir -Leaf
        $head = (& git -C $WorkDir rev-parse HEAD) -join ''
        $script:ContractCalls.Add([pscustomobject]@{ Suite = $suite; Head = $head; Branch = ((& git -C $WorkDir branch --show-current) -join '') })
        $fail = $script:FailContractOnce -and (& $script:FailContractOnce $head)
        if ($fail) { $script:FailContractOnce = $null; return [pscustomobject]@{ Passed = $false; Output = 'boom'; FailedTests = @('ApiTest.x') } }
        [pscustomobject]@{ Passed = $true; Output = 'ok'; FailedTests = @() }
    }

    function Invoke-Fixture {
        param([string]$Lab, [string]$Spike6, [switch]$Resume)
        Invoke-LegacyHistoryStage -Domain tasks -LabRoot $Lab -Spike6LabRoot $Spike6 -Timeline (New-FixtureTimeline) `
            -Launcher $script:StubLauncher -BuildRunner $script:StubBuild -ContractRunner $script:StubContract -CpdCounter { 0 } -Resume:$Resume
    }
}

Describe 'Invoke-LegacyHistoryStage' {
    BeforeEach {
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
        $script:Launches = [System.Collections.Generic.List[object]]::new()
        $script:ContractCalls = [System.Collections.Generic.List[object]]::new()
        $script:ThrowWhen = $null
        $script:FailContractOnce = $null
        $script:MaxUnitAttempts = 2
        $script:Root = New-TempRoot
        $script:Spike6 = New-Spike6History -Root $script:Root
        $script:Lab = New-Lab -Root $script:Root
        $script:History = Join-Path $script:Lab 'tasks\history'
    }
    AfterEach { Remove-Item $script:Root -Recurse -Force -ErrorAction SilentlyContinue }

    It 'grows the history with units, merges, trailers and tags' {
        Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 | Out-Null

        $firstParent = @(Read-Git $script:History log --first-parent --format=%H 'seed..main')
        $firstParent.Count | Should -Be 4
        @(Read-Git $script:History log --merges --format=%H 'seed..main').Count | Should -Be 2
        foreach ($sha in @(Read-Git $script:History rev-list 'seed..main')) {
            $body = (Read-Git $script:History log -1 --format=%B $sha) -join "`n"
            $body | Should -Match '(?m)^Unit: U0\d$'
            $isMerge = @((Read-Git $script:History log -1 --format=%P $sha) -split ' ').Count -gt 1
            if (-not $isMerge -and $body -match 'Unit: U0[14]') { $body | Should -Match '(?m)^Ticket: T0\d$' }
        }
        @(Read-Git $script:History tag) | Should -Contain 'seed'
        @(Read-Git $script:History tag) | Should -Contain 'ex-start'
        @(Read-Git $script:History branch --format='%(refname:short)') | Should -Be @('main')
        Get-CommittedUnitCount -Repo $script:History -Timeline (New-FixtureTimeline) | Should -Be 4
        $units = Get-Content (Join-Path $script:Lab 'tasks\history-units.json') -Raw | ConvertFrom-Json
        $units.Count | Should -Be 4
        $units[0].Commits.Count | Should -Be 3
        Test-Path (Join-Path $script:Lab 'tasks\history-report.json') | Should -BeTrue
    }

    It 'gates events on the last finished ticket suite and tickets on their own suite at the last step' {
        Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 | Out-Null
        @($script:ContractCalls.Suite) | Should -Be @('T01', 'T01', 'T01', 'T01', 'T02')
    }

    It 'runs a fix round in the same session before committing on a contract failure' {
        # The second contract call is U02's (U01 gates only its final step on the contract).
        $script:FailContractOnce = { param($head) $script:ContractCalls.Count -eq 2 }
        Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 | Out-Null

        $script:ContractCalls[1].Head | Should -Be $script:ContractCalls[2].Head
        $fix = @($script:Launches | Where-Object { $_.Prompt -match 'contract tests fail' })
        $fix.Count | Should -Be 1
        $fix[0].Continue | Should -Not -BeNullOrEmpty
        $fix[0].Head | Should -Be $script:ContractCalls[1].Head
        $units = Get-Content (Join-Path $script:Lab 'tasks\history-units.json') -Raw | ConvertFrom-Json
        $units[1].FixRounds | Should -Be 1
    }

    It 'retries a failed unit with a fresh session from the commit before it' {
        $script:Thrown = $false
        $script:ThrowWhen = { param($r) if ($r.Title -eq 'tasks-s2-U03' -and -not $script:Thrown) { $script:Thrown = $true; $true } }
        Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 | Out-Null

        $units = Get-Content (Join-Path $script:Lab 'tasks\history-units.json') -Raw | ConvertFrom-Json
        $units[2].Attempts | Should -Be 2
        $u02 = @(Read-Git $script:History log --first-parent --format=%H 'seed..main')[2]
        @($script:Launches | Where-Object { $_.Title -eq 'tasks-s2-U03-retry-1' })[0].Head | Should -Be $u02
        $merge = @(Read-Git $script:History log --first-parent --format=%H 'seed..main')[1]
        (Read-Git $script:History merge-base "$merge^1" "$merge^2") | Should -Be $u02
        @(Read-Git $script:History branch --format='%(refname:short)') | Should -Be @('main')
    }

    It 'resumes after a stop in the middle of a branch unit' {
        $script:MaxUnitAttempts = 1
        $script:ThrowWhen = { param($r) $r.Title -like 'tasks-s2-U03*' -and $r.Prompt -match 'Step 2 of' }
        { Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 } | Should -Throw '*history stopped at U03*'
        (Read-Git $script:History branch --show-current) | Should -Match '^refactor/u03-'

        $script:ThrowWhen = $null
        Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 -Resume | Out-Null

        @(Read-Git $script:History branch --format='%(refname:short)') | Should -Be @('main')
        @(Read-Git $script:History log --first-parent --format=%H 'seed..main').Count | Should -Be 4
        @(Read-Git $script:History log --all --format=%B | Select-String '^Unit: U03').Count | Should -Be 3
        $units = Get-Content (Join-Path $script:Lab 'tasks\history-units.json') -Raw | ConvertFrom-Json
        @($units.Unit) | Should -Be @('U01', 'U02', 'U03', 'U04')
    }

    It 'gives event sessions the event text and area but no ticket text' {
        Invoke-Fixture -Lab $script:Lab -Spike6 $script:Spike6 | Out-Null
        $first = @($script:Launches | Where-Object { $_.Title -eq 'tasks-s2-U03' -and -not $_.Continue })[0]
        $first.Prompt | Should -Match 'Rewrite some of the tests'
        $first.Prompt | Should -Match 'TASK-AREA-X'
        $first.Prompt | Should -Match 'API-AT-T01'
        $first.Prompt | Should -Not -Match 'TICKET-'
        $ticket = @($script:Launches | Where-Object { $_.Title -eq 'tasks-s2-U04' -and -not $_.Continue })[0]
        $ticket.Prompt | Should -Match 'TICKET-TWO-TEXT'
        $ticket.Prompt | Should -Match 'API-AT-T02'
    }
}
