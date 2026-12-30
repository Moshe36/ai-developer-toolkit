#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

# Invoke-CleanRun against a stubbed `opencode`: no LLM call, no cost.
BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-CleanRun.ps1')

    function New-StubbedOpencode {
        param([string]$Outcome)
        $script:StubOutcome = $Outcome
        function script:opencode {
            $global:LASTEXITCODE = 0
            if ($args -contains 'export') {
                @{ info = @{ cost = 0.1; outcome = $script:StubOutcome; time = @{ created = 0; updated = 60000 } }; messages = @() } | ConvertTo-Json -Depth 5
            }
            else {
                $null = [Console]::In
                '{"sessionID":"ses_stub"}'
            }
        }
    }

    function Invoke-StubbedCleanRun {
        param([string]$Outcome)
        New-StubbedOpencode -Outcome $Outcome
        $workspace = Join-Path $TestDrive ([guid]::NewGuid().ToString('N'))
        New-Item -ItemType Directory -Path "$workspace\work" | Out-Null
        Set-Content -LiteralPath "$workspace\prompt.md" -Value 'prompt'
        Invoke-CleanRun -WorkDir "$workspace\work" -PromptFile "$workspace\prompt.md" -Title 'stub-title' -ExportDir "$workspace\exports"
    }
}

Describe 'Invoke-CleanRun session outcome' {
    It 'returns the session when the outcome is succeeded' {
        (Invoke-StubbedCleanRun -Outcome 'succeeded').SessionId | Should -Be 'ses_stub'
    }

    It 'throws when the session outcome is <Outcome>' -ForEach @(
        @{ Outcome = 'failed' }, @{ Outcome = 'cancelled' }, @{ Outcome = '' }
    ) {
        { Invoke-StubbedCleanRun -Outcome $Outcome } | Should -Throw "*outcome*not 'succeeded'*"
    }
}
