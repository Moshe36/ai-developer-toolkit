#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Test-RunIsolation.ps1')

    $script:RunRoot = 'C:\runs\tasks\oneshot-1'

    function Get-Fixture {
        param([string]$Name)
        Join-Path $PSScriptRoot "fixtures\$Name.json"
    }

    function Invoke-Audit {
        param([string]$Fixture)
        Test-RunIsolation -ExportPath (Get-Fixture $Fixture) -AllowedRoot $script:RunRoot
    }
}

Describe 'Test-RunIsolation' {
    It 'passes a run that only touches its folder' {
        $result = Invoke-Audit 'clean'
        $result.Violations | Should -BeNullOrEmpty
        $result.Passed | Should -BeTrue
    }

    It 'flags a read tool outside the root' {
        $result = Invoke-Audit 'read-outside'
        $result.Passed | Should -BeFalse
        $result.Violations | Should -Not -BeNullOrEmpty
    }

    It 'flags a relative path that escapes the root (..\checks)' {
        $result = Invoke-Audit 'relative-escape'
        $result.Passed | Should -BeFalse
    }

    It 'flags a shell command reading another folder (Get-Content C:\…\exercise-lab\…)' {
        $result = Invoke-Audit 'shell-outside'
        $result.Passed | Should -BeFalse
        ($result.Violations -join "`n") | Should -Match 'exercise-lab'
    }

    It 'flags a shell command using a relative path that escapes the root' {
        (Invoke-Audit 'shell-relative').Passed | Should -BeFalse
    }

    It 'flags any skill tool call' {
        $result = Invoke-Audit 'skill-call'
        $result.Passed | Should -BeFalse
        ($result.Violations -join "`n") | Should -Match 'skill'
    }

    It 'flags task/subagent tool calls' {
        $result = Invoke-Audit 'subagent-call'
        $result.Passed | Should -BeFalse
        ($result.Violations -join "`n") | Should -Match 'task'
    }

    It 'flags a sibling folder that merely shares the root as a name prefix' {
        (Invoke-Audit 'sibling-run').Passed | Should -BeFalse
    }

    It 'flags an absolute glob pattern outside the root' {
        (Invoke-Audit 'glob-outside').Passed | Should -BeFalse
    }

    It 'follows cd inside a shell command and accepts a round trip back into the root' {
        (Invoke-Audit 'cd-roundtrip').Violations | Should -BeNullOrEmpty
    }

    It 'flags a relative path that escapes the root after a cd' {
        (Invoke-Audit 'cd-escape').Passed | Should -BeFalse
    }
}
