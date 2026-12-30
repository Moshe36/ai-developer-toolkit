#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')

    $script:ForbiddenPromptWords = 'workshop|exercise|ticket|legacy|hint|later|roadmap'

    function New-LabRoot {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "stage-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        $dir
    }

    function Write-Export {
        param([string]$Path, [double]$Cost)
        New-Item -ItemType Directory -Path (Split-Path $Path) -Force | Out-Null
        @{ info = @{ cost = $Cost } } | ConvertTo-Json | Set-Content -Path $Path
    }

    function New-StubLauncher {
        param([double]$CostPerLaunch = 0.10, [switch]$Throws)
        $script:StubCostPerLaunch = $CostPerLaunch
        $script:StubThrows = [bool]$Throws
        {
            param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
            $script:Launches.Add([pscustomobject]@{
                    WorkDir = $WorkDir; PromptFile = $PromptFile; Title = $Title; ExportDir = $ExportDir
                    ContinueSessionId = $ContinueSessionId; Prompt = [IO.File]::ReadAllText($PromptFile)
                })
            if ($script:StubThrows) { throw 'launcher exploded' }
            New-Item -ItemType Directory -Path (Join-Path $WorkDir 'src\main\java') -Force | Out-Null
            Set-Content -Path (Join-Path $WorkDir 'src\main\java\App.java') -Value "class App {}"
            New-Item -ItemType Directory -Path (Join-Path $WorkDir '.tmp') -Force | Out-Null
            Set-Content -Path (Join-Path $WorkDir '.tmp\scratch.txt') -Value 'scratch'
            $exportPath = Join-Path $ExportDir "$Title.json"
            $cost = $script:StubCostPerLaunch * $script:Launches.Count
            Write-Export -Path $exportPath -Cost $cost
            [pscustomobject]@{ SessionId = 'ses_stub'; Cost = $cost; Minutes = 1; ExportPath = $exportPath }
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

    function Get-GitOutput {
        param([string]$Repo, [string[]]$GitArguments)
        (& git -C $Repo @GitArguments 2>&1) -join "`n"
    }
}

Describe 'Get-SeedPrompt' {
    It 'renders <Domain> without leftover placeholders or workshop vocabulary' -ForEach @(
        @{ Domain = 'tasks' }, @{ Domain = 'library' }
    ) {
        $prompt = Get-SeedPrompt -Domain $Domain
        $prompt | Should -Not -Match '\{\{'
        $prompt | Should -Not -Match $script:ForbiddenPromptWords
        $prompt | Should -Match '8 and 10'
    }

    It 'fills the optional legacy placeholders literally when given' {
        $template = Join-Path ([IO.Path]::GetTempPath()) "seedtpl-$([guid]::NewGuid().ToString('N')).md"
        Set-Content $template '{{DOMAIN}}|{{PACKAGE}}|{{BAD_PRACTICES}}|{{API_CONTRACT}}|{{README_CONTRACT}}'
        $original = $script:SeedPromptTemplate
        try {
            $script:SeedPromptTemplate = $template
            $prompt = Get-SeedPrompt -Domain tasks -Package 'com.x' -BadPractices 'b $1' -ApiContract 'api' -ReadmeContract 'readme'
        }
        finally { $script:SeedPromptTemplate = $original; Remove-Item $template }
        $prompt.Trim() | Should -Be 'task tracker|com.x|b $1|api|readme'
    }

    It 'describes the task domain with members, tasks and the three statuses' {
        $prompt = Get-SeedPrompt -Domain 'tasks'
        $prompt | Should -Match 'TODO'
        $prompt | Should -Match 'IN_PROGRESS'
        $prompt | Should -Match 'DONE'
    }

    It 'describes the library domain with books, copies, members, checkout and return' {
        $prompt = Get-SeedPrompt -Domain 'library'
        $prompt | Should -Match 'copies'
        $prompt | Should -Match 'checkout'
        $prompt | Should -Match 'return'
    }
}

Describe 'Invoke-SeedStage' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Launches = [Collections.Generic.List[object]]::new()
        $script:BuildRuns = 0
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'commits a green seed once, tags it and returns the seed path' {
        $seed = Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true))

        $seed | Should -Be (Join-Path $script:Lab 'tasks\seed')
        $script:Launches.Count | Should -Be 1
        (Get-GitOutput $seed @('rev-list', '--count', 'HEAD')) | Should -Be '1'
        (Get-GitOutput $seed @('log', '-1', '--format=%s')) | Should -Be 'Initial seed'
        (Get-GitOutput $seed @('rev-parse', 'seed^{commit}')) | Should -Be (Get-GitOutput $seed @('rev-parse', 'HEAD'))
    }

    It 'never commits the agent temp folder or build output' {
        $seed = Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true))

        $tracked = Get-GitOutput $seed @('ls-files')
        $tracked | Should -Match 'src/main/java/App.java'
        $tracked | Should -Not -Match '\.tmp'
        (Get-Content (Join-Path $seed '.gitignore')) | Should -Contain '.tmp/'
        (Get-Content (Join-Path $seed '.gitignore')) | Should -Contain 'target/'
    }

    It 'launches into the seed folder with a per-domain title and export dir under the shared export root' {
        $null = Invoke-SeedStage -Domain library -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true))

        $launch = $script:Launches[0]
        $launch.WorkDir | Should -Be (Join-Path $script:Lab 'library\seed')
        $launch.Title | Should -Be 'library-s0-seed'
        $launch.ExportDir | Should -Be (Join-Path $script:Lab 'exports\library\s0')
        $launch.Prompt | Should -Match 'library'
    }

    It 'sends build output back to the same session when the build is red, then accepts green' {
        $seed = Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($false, $true))

        $script:Launches.Count | Should -Be 2
        $script:BuildRuns | Should -Be 2
        $fixLaunch = $script:Launches[1]
        $fixLaunch.ContinueSessionId | Should -Be 'ses_stub'
        $fixLaunch.Title | Should -Be $script:Launches[0].Title
        $fixLaunch.Prompt | Should -Match 'MAVEN OUTPUT 1'
        Test-Path (Join-Path $seed '.git') | Should -BeTrue
    }

    It 'runs one fix round in the same session when the contract fails once after a green build' {
        $script:ContractRuns = 0
        $contract = {
            param($WorkDir)
            $script:ContractRuns++
            [pscustomobject]@{ Passed = ($script:ContractRuns -gt 1); Output = 'CONTRACT OUTPUT'; FailedTests = @('ApiTest.createsTask') }
        }
        $null = Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true)) -ContractRunner $contract

        $script:Launches.Count | Should -Be 2
        $script:ContractRuns | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_stub'
        $script:Launches[1].Prompt | Should -Match 'agreed API contract'
        $script:Launches[1].Prompt | Should -Match 'ApiTest\.createsTask'
    }

    It 'shares the fix-round limit between build and contract failures' {
        $contract = { param($WorkDir) [pscustomobject]@{ Passed = $false; Output = 'CONTRACT OUTPUT'; FailedTests = @('ApiTest.x') } }
        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true)) -ContractRunner $contract } |
            Should -Throw '*2 fix rounds*'
        $script:Launches.Count | Should -Be 3
    }

    It 'stops after two fix rounds and leaves no commit or tag when the build stays red' {
        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($false)) } |
            Should -Throw '*still red*2 fix rounds*'

        $script:Launches.Count | Should -Be 3
        $script:BuildRuns | Should -Be 3
        Test-Path (Join-Path $script:Lab 'tasks\seed\.git') | Should -BeFalse
    }

    It 'stops without a commit when the isolation audit fails' {
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $false; Violations = @('read outside run folder: C:\secret') } }

        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true)) } |
            Should -Throw '*isolation audit failed*C:\secret*'

        Test-Path (Join-Path $script:Lab 'tasks\seed\.git') | Should -BeFalse
    }

    It 'audits the final export against the seed folder' {
        $seed = Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true))

        Should -Invoke Test-RunIsolation -Times 1 -Exactly -ParameterFilter {
            $AllowedRoot -eq $seed -and $ExportPath -eq (Join-Path $script:Lab 'exports\tasks\s0\tasks-s0-seed.json')
        }
    }

    It 'refuses to launch when the budget cap would be crossed' {
        Write-Export -Path (Join-Path $script:Lab 'exports\spent.json') -Cost 49.5

        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true)) } |
            Should -Throw '*budget*'

        $script:Launches.Count | Should -Be 0
    }

    It 'stops a fix round when the budget refuses it' {
        Write-Export -Path (Join-Path $script:Lab 'exports\spent.json') -Cost 49.0

        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher -CostPerLaunch 0.5) -BuildRunner (New-StubBuildRunner @($false)) } |
            Should -Throw '*budget*'

        $script:Launches.Count | Should -Be 1
    }

    It 'releases the budget reservation even when the launcher throws' {
        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher -Throws) -BuildRunner (New-StubBuildRunner @($true)) } |
            Should -Throw '*launcher exploded*'

        $reservations = Get-Content -Raw (Join-Path $script:Lab 'exports\reservations.json') | ConvertFrom-Json
        @($reservations).Count | Should -Be 0
    }

    It 'refuses to overwrite a non-empty seed folder' {
        $seedFolder = Join-Path $script:Lab 'tasks\seed'
        New-Item -ItemType Directory -Path $seedFolder -Force | Out-Null
        Set-Content -Path (Join-Path $seedFolder 'keep.txt') -Value 'mine'

        { Invoke-SeedStage -Domain tasks -LabRoot $script:Lab -Launcher (New-StubLauncher) -BuildRunner (New-StubBuildRunner @($true)) } |
            Should -Throw '*not empty*'

        $script:Launches.Count | Should -Be 0
    }

    It 'rejects an unknown domain' {
        { Invoke-SeedStage -Domain shop -LabRoot $script:Lab } | Should -Throw
    }
}

Describe 'Get-MainClassCount' {
    It 'counts java files under src/main/java only' {
        $dir = New-LabRoot
        try {
            New-Item -ItemType Directory -Path (Join-Path $dir 'src\main\java\a\b'), (Join-Path $dir 'src\test\java') -Force | Out-Null
            Set-Content (Join-Path $dir 'src\main\java\a\One.java') 'class One {}'
            Set-Content (Join-Path $dir 'src\main\java\a\b\Two.java') 'class Two {}'
            Set-Content (Join-Path $dir 'src\test\java\OneTest.java') 'class OneTest {}'
            Get-MainClassCount -SeedDir $dir | Should -Be 2
        }
        finally { Remove-Item $dir -Recurse -Force }
    }
}
