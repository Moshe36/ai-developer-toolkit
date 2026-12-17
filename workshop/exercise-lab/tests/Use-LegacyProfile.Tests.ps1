#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')
    . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
    . (Join-Path $PSScriptRoot '..\Copy-Spike6Inputs.ps1')
    $script:LabDir = Join-Path $PSScriptRoot '..'
    $script:LegacyDir = Join-Path $script:LabDir 'prompts\legacy'
    $script:FullTimeline = Get-Timeline -Domain 'tasks'
}

Describe 'Legacy profile' {
    It 'sets the budget cap and limits' {
        $script:BudgetCapUsd | Should -Be 40.46
        $script:MaxFixRounds | Should -Be 3
        $script:MaxUnitAttempts | Should -Be 2
        $script:MinMainClasses | Should -Be 25
        $script:MaxMainClasses | Should -Be 400
        $script:StrictSolution | Should -BeTrue
        $script:DefaultLabRoot | Should -Be 'C:\Users\moshemoa\exercise-lab-legacy'
        $script:Spike6LabRoot | Should -Be 'C:\Users\moshemoa\exercise-lab'
        $script:DomainPackages.library | Should -Be 'com.example.library'
    }
    It 'points prompts at the legacy folder' {
        $script:SeedPromptTemplate | Should -BeLike '*prompts\legacy\s0-seed.md'
        $script:SolutionPromptTemplate | Should -BeLike '*prompts\legacy\s4-solution.md'
        (Test-Path $script:SeedPromptTemplate) | Should -BeTrue
        (Test-Path $script:SolutionPromptTemplate) | Should -BeTrue
    }
    It 'loads the four personas' {
        $names = @(Get-Content -LiteralPath $script:PersonasFile -Raw | ConvertFrom-Json).name
        $names | Should -Be @('Architect', 'Framework fan', 'Copy-paster under deadline', 'Migrator')
    }
}

Describe 'Legacy prompts' {
    It 'never mention forbidden words' {
        $files = Get-ChildItem -LiteralPath $script:LegacyDir -File
        $files.Count | Should -BeGreaterOrEqual 11
        foreach ($f in $files) {
            (Get-Content -LiteralPath $f.FullName -Raw) | Should -Not -Match '(?i)workshop|exercise|hidden|check|agent|evaluat|spike' -Because $f.Name
        }
    }
    It 'ticket and event prompts carry the required rules' {
        foreach ($name in 'ticket.md', 'event.md') {
            $t = Get-Content -LiteralPath (Join-Path $script:LegacyDir $name) -Raw
            foreach ($p in '{{PERSONA}}', '{{BAD_PRACTICES}}', '{{API_CONTRACT}}', '{{STEPS}}', 'stop after step 1 and wait', 'the API in the contract must not change', 'keep `mvn -q test` green', 'no git commands', 'no questions') {
                ($t.IndexOf($p, [StringComparison]::OrdinalIgnoreCase) -ge 0) | Should -BeTrue -Because "$name $p"
            }
        }
        (Get-Content -LiteralPath (Join-Path $script:LegacyDir 'event.md') -Raw).Contains('You have little time; work in `{{AREA}}`; don''t tour the codebase') | Should -BeTrue
    }
    It 'step-next and commit-message have placeholders' {
        (Get-Content -LiteralPath (Join-Path $script:LegacyDir 'step-next.md') -Raw) | Should -BeLike '*{{STEP}}*{{STEPS}}*'
        (Get-Content -LiteralPath (Join-Path $script:LegacyDir 'commit-message.md') -Raw) | Should -BeLike '*{{PERSONA}}*'
    }
}

Describe 'Get-TimelineProblem' {
    It 'accepts both shipped timelines' {
        foreach ($d in 'tasks', 'library') {
            $tl = Get-Timeline -Domain $d
            $tl.Count | Should -Be 38
            Get-TimelineProblem -Timeline $tl | Should -BeNullOrEmpty
            @($tl | Where-Object { $_.event -eq 'hotfix' -and $_.branch }).Count | Should -Be 0
            for ($i = 1; $i -lt $tl.Count; $i++) { ($tl[$i].kind -eq 'event' -and $tl[$i - 1].kind -eq 'event') | Should -BeFalse }
        }
    }
    It 'keeps the branch share between 40 and 60 percent and the rollback on the migrated area' {
        foreach ($d in 'tasks', 'library') {
            $tl = Get-Timeline -Domain $d
            $ratio = @($tl | Where-Object { $_.branch }).Count / $tl.Count
            $ratio | Should -BeGreaterOrEqual 0.4
            $ratio | Should -BeLessOrEqual 0.6
            ($tl | Where-Object { $_.event -eq 'migration-half-rollback' }).area | Should -Be ($tl | Where-Object { $_.event -eq 'v2-migration-start' }).area
        }
    }
    It 'reports a ticket unit without ticket' {
        $tl = @($script:FullTimeline | ForEach-Object { $_.PSObject.Copy() })
        $tl[0].ticket = $null
        Get-TimelineProblem -Timeline $tl | Should -Match 'no ticket'
    }
    It 'reports an event unit without event' {
        $tl = @($script:FullTimeline | ForEach-Object { $_.PSObject.Copy() })
        $e = $tl | Where-Object { $_.kind -eq 'event' -and $_.event -eq 'hotfix' } | Select-Object -First 1
        $e.event = $null
        Get-TimelineProblem -Timeline $tl | Should -Match '(no event|never used)'
    }
    It 'reports a hotfix on a branch' {
        $tl = @($script:FullTimeline | ForEach-Object { $_.PSObject.Copy() })
        ($tl | Where-Object { $_.event -eq 'hotfix' } | Select-Object -First 1).branch = $true
        Get-TimelineProblem -Timeline $tl | Should -Match 'Hotfix'
    }
    It 'reports a missing ticket' {
        $tl = @($script:FullTimeline | Where-Object { $_.ticket -ne 'T07' })
        Get-TimelineProblem -Timeline $tl | Should -Match 'T07'
    }
    It 'reports steps out of range' {
        $tl = @($script:FullTimeline | ForEach-Object { $_.PSObject.Copy() })
        $tl[0].steps = 5
        Get-TimelineProblem -Timeline $tl | Should -Match 'steps'
    }
    It 'reports a missing event type' {
        $tl = @($script:FullTimeline | Where-Object { $_.event -ne 'test-rewrite' })
        Get-TimelineProblem -Timeline $tl | Should -Match 'test-rewrite'
    }
}

Describe 'Copy-Spike6Inputs' {
    It 'copies six files and refuses to overwrite' {
        $root = Join-Path ([IO.Path]::GetTempPath()) "s6-$([guid]::NewGuid().ToString('N'))"
        $dest = Join-Path ([IO.Path]::GetTempPath()) "s7-$([guid]::NewGuid().ToString('N'))"
        foreach ($sub in 'roadmap', 'exercise', 'checks') { New-Item -ItemType Directory -Path "$root\tasks\$sub" -Force | Out-Null }
        'a' | Set-Content "$root\tasks\roadmap\tickets.md"
        'b' | Set-Content "$root\tasks\roadmap\tickets-2.md"
        'c' | Set-Content "$root\tasks\exercise\ticket.md"
        foreach ($n in 'HiddenChecksTest.java', 'package.txt', 'REVEAL.md') { $n | Set-Content "$root\tasks\checks\$n" }
        Copy-Spike6Inputs -Domain tasks -Spike6LabRoot $root -LabRoot $dest
        (Get-ChildItem $dest -Recurse -File).Count | Should -Be 6
        (Test-Path "$dest\tasks\checks\REVEAL.md") | Should -BeTrue
        { Copy-Spike6Inputs -Domain tasks -Spike6LabRoot $root -LabRoot $dest } | Should -Throw
    }
}

Describe 'Untouched Spike 6 prompts' {
    It 'keeps oneshot.md and process.md identical to the committed ones' {
        foreach ($n in 'oneshot.md', 'process.md') {
            $committed = (git -C $script:LabDir rev-parse "HEAD:./prompts/$n").Trim()
            (git -C $script:LabDir hash-object (Join-Path $script:LabDir "prompts\$n")).Trim() | Should -Be $committed
        }
    }
}

Describe 'Legacy profile load order' {
    It 'keeps legacy values when Invoke-MeasuredRuns is loaded after the profile' {
        . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
        . (Join-Path $PSScriptRoot '..\Invoke-MeasuredRuns.ps1')
        $script:DefaultLabRoot | Should -Be 'C:\Users\moshemoa\exercise-lab-legacy'
        $script:StrictSolution | Should -Be $true
        $script:DefaultRunsRoot | Should -Be 'C:\Users\moshemoa\exercise-runs-legacy'
    }
    It 'fills BAD_PRACTICES in the solution prompt' {
        . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
        (Get-SolutionPrompt -TicketText 'T') | Should -Not -Match '\{\{'
    }
}

