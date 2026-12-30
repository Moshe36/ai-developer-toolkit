#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-MeasuredRuns.ps1')

    $script:SpecFile = Join-Path $PSScriptRoot '..\..\..\docs\superpowers\specs\2026-12-03-exercise-honest-spike-design.md'
    $script:TicketText = "# Fee waivers`n`nA ticket with `$1, `$(not run), {{TICKET}} and backticks ``x``.`n`n## Business rules`n`n- One rule.`n"

    function Get-FrozenPromptsFromSpec {
        $lines = @(Get-Content -LiteralPath $script:SpecFile)
        $start = [array]::FindIndex($lines, [Predicate[string]] { param($l) $l -like '### 4.2*' })
        $blocks = @()
        $current = @()
        foreach ($line in $lines[$start..($start + 25)]) {
            if ($line -match '^> ?(.*)$') { $current += $Matches[1] }
            elseif ($current.Count -gt 0) { $blocks += , ($current -join ' '); $current = @() }
        }
        @{ process = $blocks[0]; oneshot = $blocks[1] }
    }

    function New-Lab {
        $root = Join-Path ([IO.Path]::GetTempPath()) "measured-$([guid]::NewGuid().ToString('N'))"
        $history = Join-Path $root 'lab\tasks\history'
        New-Item -ItemType Directory -Path $history | Out-Null
        $git = @('-C', $history, '-c', 'user.name=t', '-c', 'user.email=t@t')
        & git @git init -q -b main
        Set-Content -Path (Join-Path $history 'pom.xml') -Value '<project/>'
        & git @git add -A
        & git @git commit -q -m 'seed'
        & git @git tag seed
        Set-Content -Path (Join-Path $history 'App.java') -Value 'class App {}'
        & git @git add -A
        & git @git commit -q -m 'T01'
        & git @git tag history-1
        & git @git tag ex-start
        & git @git remote add origin 'C:\nowhere\seed'
        New-Item -ItemType Directory -Path (Join-Path $root 'lab\tasks\exercise') -Force | Out-Null
        [IO.File]::WriteAllText((Join-Path $root 'lab\tasks\exercise\ticket.md'), $script:TicketText)
        [pscustomobject]@{ Root = $root; LabRoot = Join-Path $root 'lab'; RunsRoot = Join-Path $root 'runs' }
    }

    function New-RecordingLauncher {
        param([double]$Cost = 0.25, [scriptblock]$OnLaunch)
        $script:LauncherCost = $Cost
        $script:OnLaunch = $OnLaunch
        {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $snapshot = [pscustomobject]@{
                WorkDir = $WorkDir; Title = $Title; ContinueSessionId = $ContinueSessionId
                Prompt = [IO.File]::ReadAllText($PromptFile); PromptFile = $PromptFile
                Remotes = @(& git -C $WorkDir remote)
                Tags = @(& git -C $WorkDir tag --list)
                Branches = @(& git -C $WorkDir branch --format='%(refname:short)')
                Files = @(Get-ChildItem -LiteralPath $WorkDir -Recurse -Force -File | Where-Object { $_.FullName -notmatch '\\\.git\\|\\\.tmp\\' } | ForEach-Object Name)
                HadLeftover = (Test-Path -LiteralPath (Join-Path $WorkDir 'leftover.txt'))
            }
            $script:Launches.Add($snapshot)
            Set-Content -Path (Join-Path $WorkDir 'leftover.txt') -Value 'from the previous attempt'
            if ($script:OnLaunch) { & $script:OnLaunch $snapshot }
            New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
            $exportPath = Join-Path $ExportDir "$Title.json"
            @{ info = @{ cost = $script:LauncherCost } } | ConvertTo-Json | Set-Content -Path $exportPath
            [pscustomobject]@{ SessionId = 'ses_stub'; Cost = $script:LauncherCost; Minutes = 2; ExportPath = $exportPath }
        }
    }

    $script:PassingAuditor = { param($ExportPath, $AllowedRoot) [pscustomobject]@{ Passed = $true; Violations = @() } }
    $script:FailingAuditor = { param($ExportPath, $AllowedRoot) [pscustomobject]@{ Passed = $false; Violations = @('read [path]: outside') } }
    $script:StubScorer = {
        param($Repo, $ChecksDir, $ExportPath)
        $script:ScorerCalls++
        [pscustomobject]@{ HiddenPassed = 7 }
    }

    function Invoke-StubbedRuns {
        param($Lab, [string]$Cell = 'oneshot', [int[]]$Numbers = @(1), $Launcher, $Auditor = $script:PassingAuditor, $Scorer = $script:StubScorer)
        Invoke-MeasuredRuns -Domain tasks -Cell $Cell -Numbers $Numbers -LabRoot $Lab.LabRoot -RunsRoot $Lab.RunsRoot `
            -LauncherScript $Launcher -Auditor $Auditor -Scorer $Scorer
    }
}

Describe 'Measured runs' {
    BeforeEach {
        $script:Launches = [Collections.Generic.List[object]]::new()
        $script:ScorerCalls = 0
        $script:Lab = New-Lab
    }

    AfterEach {
        Remove-Item -LiteralPath $script:Lab.Root -Recurse -Force -ErrorAction SilentlyContinue
    }

    Context 'frozen prompts' {
        It 'oneshot.md and process.md equal the spec section 4.2 text followed by the ticket placeholder' -ForEach @(
            @{ Cell = 'oneshot' }, @{ Cell = 'process' }
        ) {
            $frozen = Get-FrozenPromptsFromSpec
            $frozen[$Cell] | Should -Not -BeNullOrEmpty
            $template = [IO.File]::ReadAllText((Join-Path $PSScriptRoot "..\prompts\$Cell.md"))
            $template | Should -BeExactly "$($frozen[$Cell])`n`n{{TICKET}}"
        }
    }

    Context 'Invoke-MeasuredRuns clone hygiene' {
        It 'gives each run a clone with no remote, only the ex-start tag and only the main branch' {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher)
            $launch = $script:Launches[0]
            $launch.WorkDir | Should -Be (Join-Path $script:Lab.RunsRoot ('tasks\' + (Get-NeutralRunName -Domain tasks -Cell oneshot -Number 1 -RunsRoot $script:Lab.RunsRoot)))
            $launch.Remotes | Should -HaveCount 0
            $launch.Tags | Should -Be @('ex-start')
            $launch.Branches | Should -Be @('main')
        }

        It 'keeps git history (the brownfield) in the clone' {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher)
            (& git -C $script:Launches[0].WorkDir rev-list --count HEAD) | Should -Be '2'
        }

        It 'puts nothing of the facilitator material in the run folder' {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher)
            $launch = $script:Launches[0]
            $launch.Files | Should -Not -Contain 'ticket.md'
            $launch.Files | Should -Not -Contain (Split-Path $launch.PromptFile -Leaf)
            $launch.PromptFile | Should -Not -BeLike "$($launch.WorkDir)*"
        }
    }

    Context 'neutral run names' {
        It 'names the run folder, prompt file and session title without the cell' -ForEach @(
            @{ Cell = 'oneshot' }, @{ Cell = 'process' }
        ) {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Cell $Cell -Launcher (New-RecordingLauncher)
            $launch = $script:Launches[0]
            $launch.WorkDir | Should -Match '\\run-[0-9a-f]{4}$'
            foreach ($revealing in @($launch.WorkDir, $launch.PromptFile, $launch.Title)) {
                $revealing | Should -Not -Match 'oneshot|process'
            }
            @(Get-ChildItem (Join-Path $script:Lab.RunsRoot 'tasks') -Filter "*$Cell*") | Should -HaveCount 0
        }

        It 'returns the same name for the same run and different names for different runs' {
            $first = Get-NeutralRunName -Domain tasks -Cell oneshot -Number 1 -RunsRoot $script:Lab.RunsRoot
            (Get-NeutralRunName -Domain tasks -Cell oneshot -Number 1 -RunsRoot $script:Lab.RunsRoot) | Should -Be $first
            $names = foreach ($cell in 'oneshot', 'process') { foreach ($n in 1..5) { Get-NeutralRunName -Domain tasks -Cell $cell -Number $n -RunsRoot $script:Lab.RunsRoot } }
            @($names | Select-Object -Unique) | Should -HaveCount 10
        }

        It 'keeps the mapping in run-map.json under the domain folder' {
            $name = Get-NeutralRunName -Domain tasks -Cell process -Number 3 -RunsRoot $script:Lab.RunsRoot
            $map = Get-Content (Join-Path $script:Lab.RunsRoot 'tasks\run-map.json') -Raw | ConvertFrom-Json
            $map.'process-3' | Should -Be $name
        }
    }

    Context 'Invoke-MeasuredRuns prompt and session' {
        It 'sends exactly the frozen <Cell> prompt followed by the ticket verbatim' -ForEach @(
            @{ Cell = 'oneshot' }, @{ Cell = 'process' }
        ) {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Cell $Cell -Launcher (New-RecordingLauncher)
            $frozen = Get-FrozenPromptsFromSpec
            $script:Launches[0].Prompt | Should -BeExactly "$($frozen[$Cell])`n`n$($script:TicketText)"
        }

        It 'runs one single session per run: no continuation, one launch' {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Numbers 1, 2 -Launcher (New-RecordingLauncher)
            $script:Launches | Should -HaveCount 2
            @($script:Launches | Where-Object ContinueSessionId) | Should -HaveCount 0
            $script:Launches.Title | Should -Be @((1, 2 | ForEach-Object { 'tasks-s5-' + (Get-NeutralRunName -Domain tasks -Cell oneshot -Number $_ -RunsRoot $script:Lab.RunsRoot) }))
        }

        It 'records a scored run with its cost and the score file name' {
            $record = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher -Cost 0.5)
            $record.Status | Should -Be 'scored'
            $record.SessionCost | Should -Be 0.5
            $record.AuditRedos | Should -Be 0
            $name = Get-NeutralRunName -Domain tasks -Cell oneshot -Number 1 -RunsRoot $script:Lab.RunsRoot
            $record.ScoreFile | Should -BeLike "*$name.score.json"
            Test-Path (Join-Path $script:Lab.RunsRoot "tasks\$name.run.json") | Should -BeTrue
        }

        It 'skips runs that already finished' {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher)
            $again = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher)
            $again | Should -HaveCount 0
            $script:Launches | Should -HaveCount 1
        }
    }

    Context 'Invoke-MeasuredRuns audit redo' {
        It 'redoes a failed audit in a fresh clone and then scores the passing attempt' {
            $script:AuditCalls = 0
            $auditor = { param($ExportPath, $AllowedRoot) $script:AuditCalls++; [pscustomobject]@{ Passed = ($script:AuditCalls -ge 2); Violations = @('v') } }
            $record = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher -Cost 1) -Auditor $auditor
            $record.Status | Should -Be 'scored'
            $record.AuditRedos | Should -Be 1
            $record.FailedAuditCost | Should -Be 1
            $script:Launches | Should -HaveCount 2
            $script:Launches[1].HadLeftover | Should -BeFalse
            $name = Get-NeutralRunName -Domain tasks -Cell oneshot -Number 1 -RunsRoot $script:Lab.RunsRoot
            $script:Launches.Title | Should -Be @("tasks-s5-$name", "tasks-s5-$name-retry-1")
            $script:ScorerCalls | Should -Be 1
        }

        It 'stops after two redos and marks the run audit-failed without scoring' {
            $record = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher) -Auditor $script:FailingAuditor
            $record.Status | Should -Be 'audit-failed'
            $record.AuditRedos | Should -Be 2
            $record.FailedAudits | Should -HaveCount 3
            $script:Launches | Should -HaveCount 3
            $script:ScorerCalls | Should -Be 0
        }

        It 'keeps the failed attempts'' exports so their cost stays in the ledger' {
            $null = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher -Cost 0.4) -Auditor $script:FailingAuditor
            Get-SpentCost -ExportDir (Join-Path $script:Lab.LabRoot 'exports') | Should -BeGreaterThan 1.19
        }
    }

    Context 'Invoke-MeasuredRuns scoring failures' {
        It 'retries scoring once and records could-not-score when it keeps failing' {
            $scorer = { param($Repo, $ChecksDir, $ExportPath) $script:ScorerCalls++; throw 'could not run: Maven timed out' }
            $record = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher) -Scorer $scorer 3>$null
            $script:ScorerCalls | Should -Be 2
            $record.Status | Should -Be 'could-not-score'
            $record.Error | Should -BeLike 'could not run*'
            $record.SessionCost | Should -Be 0.25
        }

        It 'scores normally when the retry succeeds' {
            $scorer = { param($Repo, $ChecksDir, $ExportPath) $script:ScorerCalls++; if ($script:ScorerCalls -eq 1) { throw 'could not run: flaky' }; [pscustomobject]@{ HiddenPassed = 1 } }
            $record = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher) -Scorer $scorer 3>$null
            $script:ScorerCalls | Should -Be 2
            $record.Status | Should -Be 'scored'
        }

        It 'does not rerun the session when only scoring failed' {
            $scorer = { param($Repo, $ChecksDir, $ExportPath) throw 'could not run: x' }
            $null = Invoke-StubbedRuns -Lab $script:Lab -Launcher (New-RecordingLauncher) -Scorer $scorer 3>$null
            $script:Launches | Should -HaveCount 1
        }
    }

    Context 'Invoke-MeasuredRuns budget' {
        It 'launches nothing and stops the series when the cap would be crossed' {
            $exports = Join-Path $script:Lab.LabRoot 'exports\tasks\s4'
            New-Item -ItemType Directory -Path $exports -Force | Out-Null
            @{ info = @{ cost = 49.0 } } | ConvertTo-Json | Set-Content -Path (Join-Path $exports 'earlier.json')
            $records = Invoke-StubbedRuns -Lab $script:Lab -Numbers 1, 2 -Launcher (New-RecordingLauncher) 3>$null
            $script:Launches | Should -HaveCount 0
            $records | Should -HaveCount 1
            $records[0].Status | Should -Be 'budget-refused'
            Test-Path (Join-Path $script:Lab.RunsRoot ('tasks\' + (Get-NeutralRunName -Domain tasks -Cell oneshot -Number 1 -RunsRoot $script:Lab.RunsRoot))) | Should -BeFalse
        }

        It 'records a launcher failure without stopping the other runs' {
            $script:CallCount = 0
            $launcher = {
                param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
                $script:CallCount++
                if ($script:CallCount -eq 1) { throw 'opencode run failed (exit 1)' }
                $exportPath = Join-Path $ExportDir "$Title.json"
                New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
                @{ info = @{ cost = 0.1 } } | ConvertTo-Json | Set-Content -Path $exportPath
                [pscustomobject]@{ SessionId = 's'; Cost = 0.1; Minutes = 1; ExportPath = $exportPath }
            }
            $records = Invoke-StubbedRuns -Lab $script:Lab -Numbers 1, 2 -Launcher $launcher
            $records.Status | Should -Be @('run-failed', 'scored')
        }
    }
}
