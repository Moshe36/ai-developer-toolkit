#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')
    . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
    . (Join-Path $PSScriptRoot '..\New-ContractSuites.ps1')

    function New-TempDir {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "contracts-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        $dir
    }

    function Invoke-Git {
        param([string]$Repo, [string[]]$GitArguments)
        & git -C $Repo -c user.name=t -c user.email=t@t -c core.autocrlf=false @GitArguments | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "git $GitArguments failed" }
    }

    # seed: plain test; T01: test referencing a repository; T02: only plain tests again
    function New-Spike6Fixture {
        param([string]$LabRoot, [string]$Domain)
        $history = Join-Path $LabRoot "$Domain\history"
        $testDir = Join-Path $history 'src\test\java\com\example\tasktracker'
        New-Item -ItemType Directory -Path $testDir -Force | Out-Null
        Set-Content -LiteralPath (Join-Path $history '.gitignore') -Value 'target/'
        Set-Content -LiteralPath (Join-Path $testDir 'PlainTest.java') -Value 'class PlainTest { void plain() {} }'
        Invoke-Git $history @('init', '-q', '-b', 'main')
        Invoke-Git $history @('add', '-A')
        Invoke-Git $history @('commit', '-q', '-m', 'Initial seed')
        Invoke-Git $history @('tag', 'seed')
        Set-Content -LiteralPath (Join-Path $testDir 'RepoTest.java') -Value "class RepoTest { @Autowired TaskRepository taskRepository; void usesRepo() {} }"
        Invoke-Git $history @('add', '-A')
        Invoke-Git $history @('commit', '-q', '-m', 'Add thing', '-m', "Ticket: T01")
        Remove-Item -LiteralPath (Join-Path $testDir 'RepoTest.java')
        Add-Content -LiteralPath (Join-Path $testDir 'PlainTest.java') -Value '// more'
        Invoke-Git $history @('add', '-A')
        Invoke-Git $history @('commit', '-q', '-m', 'Add other', '-m', "Ticket: T02")
        $history
    }

    function New-PortStubLauncher {
        $script:Launches = [System.Collections.Generic.List[object]]::new()
        {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $script:Launches.Add([pscustomobject]@{ WorkDir = $WorkDir; Prompt = [IO.File]::ReadAllText($PromptFile); ContinueSessionId = $ContinueSessionId })
            $repoTest = Join-Path $WorkDir 'src\test\java\com\example\tasktracker\RepoTest.java'
            Set-Content -LiteralPath $repoTest -Value 'class RepoTest { void viaHttp() {} }'
            Set-Content -LiteralPath (Join-Path $WorkDir 'dropped.md') -Value "- RepoTest.needsEntity: cannot build an entity over HTTP"
            New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
            $exportPath = Join-Path $ExportDir "$Title.json"
            @{ info = @{ cost = 0.5 } } | ConvertTo-Json | Set-Content -LiteralPath $exportPath
            [pscustomobject]@{ SessionId = 'ses_stub'; Cost = 0.5; Minutes = 1; ExportPath = $exportPath }
        }
    }

    function New-ProofStub {
        param([bool[]]$Results = @($true), [string]$Output = '')
        $script:ProofResults = $Results
        $script:ProofOutput = $Output
        $script:ProofRuns = 0
        {
            param($WorkDir)
            $i = [math]::Min($script:ProofRuns, $script:ProofResults.Count - 1)
            $script:ProofRuns++
            [pscustomobject]@{ Passed = $script:ProofResults[$i]; Output = $script:ProofOutput }
        }
    }
}

Describe 'Get-Spike6Revision' {
    BeforeAll {
        $script:Lab = New-TempDir
        $script:History = New-Spike6Fixture -LabRoot $script:Lab -Domain 'tasks'
    }
    AfterAll { Remove-Item -LiteralPath $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'resolves seed and ticket trailers to the right shas' {
        $log = @(& git -C $script:History log --format=%H --reverse)
        Get-Spike6Revision -Spike6History $script:History -TicketId 'seed' | Should -Be $log[0]
        Get-Spike6Revision -Spike6History $script:History -TicketId 'T01' | Should -Be $log[1]
        Get-Spike6Revision -Spike6History $script:History -TicketId 'T02' | Should -Be $log[2]
    }
    It 'throws for a ticket without a commit' {
        { Get-Spike6Revision -Spike6History $script:History -TicketId 'T03' } | Should -Throw 'No Spike 6 commit for T03'
    }
}

Describe 'New-ContractSuites' {
    BeforeEach {
        $script:Spike6 = New-TempDir
        $script:Lab = New-TempDir
        New-Spike6Fixture -LabRoot $script:Spike6 -Domain 'tasks' | Out-Null
        Mock Assert-IsolationAuditPassed {}
        $script:Revisions = @('seed', 'T01', 'T02')
    }
    AfterEach {
        Remove-Item -LiteralPath $script:Spike6, $script:Lab -Recurse -Force -ErrorAction SilentlyContinue
    }

    It 'ports only the revision that references a repository and copies the others unchanged' {
        $launcher = New-PortStubLauncher
        $result = New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher $launcher -ProofRunner (New-ProofStub) -Revisions $script:Revisions
        $script:Launches.Count | Should -Be 1
        $index = @(Get-Content -LiteralPath (Join-Path $script:Lab 'tasks\contracts\index.json') -Raw | ConvertFrom-Json)
        $index.Revision | Should -Be @('seed', 'T01', 'T02')
        $index.Ported | Should -Be @($false, $true, $false)
        $index[1].Dropped | Should -Be @('RepoTest.needsEntity')
        $index[0].Sha.Length | Should -Be 40
        $contracts = Join-Path $script:Lab 'tasks\contracts'
        Get-Content -LiteralPath (Join-Path $contracts 'T01\src\test\java\com\example\tasktracker\RepoTest.java') -Raw | Should -Match 'viaHttp'
        Get-Content -LiteralPath (Join-Path $contracts 'seed\src\test\java\com\example\tasktracker\PlainTest.java') -Raw | Should -Match 'plain'
        Test-Path (Join-Path $contracts 'T01\dropped.md') | Should -BeTrue
        $script:Launches[0].Prompt | Should -Not -Match '(?i)workshop|exercise|hidden|check|agent|evaluat|spike'
        $script:Launches[0].WorkDir | Should -BeLike (Join-Path $script:Lab 'tasks\work\*')
    }

    It 'throws with the failing test name when an unported suite fails the proof' {
        $proof = New-ProofStub -Results @($false) -Output "[ERROR] Failures:`n[ERROR]   PlainTest.plain:12 expected 1"
        { New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher (New-PortStubLauncher) -ProofRunner $proof -Revisions @('seed') } |
            Should -Throw '*PlainTest.plain*'
        Test-Path (Join-Path $script:Lab 'tasks\contracts\index.json') | Should -BeFalse
    }

    It 'continues the port session with the failure output when the proof fails, then succeeds' {
        $launcher = New-PortStubLauncher
        $proof = New-ProofStub -Results @($false, $true) -Output "[ERROR]   RepoTest.viaHttp:3 boom"
        New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher $launcher -ProofRunner $proof -Revisions @('T01') | Out-Null
        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_stub'
        $script:Launches[1].Prompt | Should -Match 'RepoTest.viaHttp:3 boom'
    }

    It 'throws after the fix rounds are used up' {
        $proof = New-ProofStub -Results @($false) -Output "[ERROR]   RepoTest.viaHttp:3 boom"
        { New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher (New-PortStubLauncher) -ProofRunner $proof -Revisions @('T01') } |
            Should -Throw '*RepoTest.viaHttp*'
        $script:Launches.Count | Should -Be (1 + $script:MaxFixRounds)
    }

    It 'redoes a port session whose isolation audit fails, once' {
        $script:AuditCalls = 0
        Mock Assert-IsolationAuditPassed { $script:AuditCalls++; if ($script:AuditCalls -eq 1) { throw 'Isolation audit failed:
tool not in the allowlist: execute' } }
        New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher (New-PortStubLauncher) -ProofRunner (New-ProofStub) -Revisions @('T01') | Out-Null
        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -BeNullOrEmpty
    }

    It 'skips revisions that are already finished' {
        $launcher = New-PortStubLauncher
        New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher $launcher -ProofRunner (New-ProofStub) -Revisions $script:Revisions | Out-Null
        $before = $script:Launches.Count
        New-ContractSuites -Domain tasks -Spike6LabRoot $script:Spike6 -LabRoot $script:Lab -Launcher $launcher -ProofRunner (New-ProofStub) -Revisions $script:Revisions | Out-Null
        $script:Launches.Count | Should -Be $before
    }
}

Describe 'Contract port prompt' {
    It 'mentions no forbidden word' {
        $text = Get-Content -LiteralPath (Join-Path $PSScriptRoot '..\prompts\legacy\contract-port.md') -Raw
        $text | Should -Not -Match '(?i)workshop|exercise|hidden|check|agent|evaluat|spike'
        $text | Should -Match 'dropped.md'
    }
}

Describe 'Get-Spike6Revision without trailers' {
    It 'falls back to the commit position for early untrailered commits' {
        $lab = New-TempDir
        try {
            $history = Join-Path $lab 'h'
            New-Item -ItemType Directory -Path $history | Out-Null
            Invoke-Git $history @('init', '-q', '-b', 'main')
            foreach ($n in 0..2) { Set-Content -LiteralPath (Join-Path $history "f$n") -Value $n; Invoke-Git $history @('add', '-A'); Invoke-Git $history @('commit', '-q', '-m', "c$n") }
            $log = @(& git -C $history log --format=%H --reverse)
            Get-Spike6Revision -Spike6History $history -TicketId 'T02' | Should -Be $log[2]
            { Get-Spike6Revision -Spike6History $history -TicketId 'T03' } | Should -Throw 'No Spike 6 commit for T03'
        }
        finally { Remove-Item -LiteralPath $lab -Recurse -Force -ErrorAction SilentlyContinue }
    }
}
