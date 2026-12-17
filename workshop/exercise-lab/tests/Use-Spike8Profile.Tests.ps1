#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Use-Spike8Profile.ps1')
    $script:LabDir = Join-Path $PSScriptRoot '..'
    $script:Spike8Dir = Join-Path $script:LabDir 'prompts\spike8'
}

Describe 'Spike 8 profile' {
    It 'keeps its values when Invoke-MeasuredRuns is loaded after the profile' {
        . (Join-Path $PSScriptRoot '..\Invoke-MeasuredRuns.ps1')
        $script:DefaultLabRoot | Should -Be 'C:\Users\moshemoa\exercise-lab-spike8'
        $script:DefaultRunsRoot | Should -Be 'C:\Users\moshemoa\exercise-runs-spike8'
        $script:BudgetCapUsd | Should -Be 35
        $script:StrictSolution | Should -BeTrue
        $script:TicketPromptTemplate | Should -BeLike '*prompts\spike8\s3-exercise-pm.md'
        $script:CheckAuthorPromptTemplate | Should -BeLike '*prompts\spike8\s4-check-author.md'
    }
}

Describe 'Get-TouchpointProblem' {
    It 'flags a denylisted noun in another case' {
        Get-TouchpointProblem -TicketText 'The waiver is shown in the member Summary.' -Domain library | Should -Match 'summary'
    }
    It 'flags the plural form' {
        Get-TouchpointProblem -TicketText 'Both summaries change.' -Domain library | Should -Match 'summary'
    }
    It 'does not flag a longer word that is not listed' {
        Get-TouchpointProblem -TicketText 'Staff summarise the reason.' -Domain library | Should -BeNullOrEmpty
    }
    It 'names every hit' {
        $problem = Get-TouchpointProblem -TicketText 'Blocked members and the WORKLOAD.' -Domain library
        $problem | Should -Match 'blocked'
        $problem = Get-TouchpointProblem -TicketText 'Show it in the workload report and WIP.' -Domain tasks
        foreach ($term in 'workload', 'report', 'wip') { $problem | Should -Match "'$term'" }
    }
    It 'matches multi-word terms across spaces, hyphens and underscores' {
        Get-TouchpointProblem -TicketText 'Raise the WIP_LIMIT.' -Domain tasks | Should -Match 'wip limit'
    }
    It 'returns null for a clean ticket' {
        Get-TouchpointProblem -TicketText "# Waive fees`n`n## Business rules`n`n- A waiver lowers the member's balance like a payment." -Domain library | Should -BeNullOrEmpty
    }
    It 'passes both intent sentences' {
        foreach ($d in 'tasks', 'library') {
            $intent = [IO.File]::ReadAllText((Join-Path $script:Spike8Dir "intent-$d.md"))
            Get-TouchpointProblem -TicketText $intent -Domain $d | Should -BeNullOrEmpty -Because $d
        }
    }
    It 'keeps the feature vocabulary out of the denylists' {
        $own = @{ library = 'balance', 'payment', 'waiver', 'member', 'fee'; tasks = 'task', 'member', 'open', 'status', 'assignee' }
        foreach ($d in 'tasks', 'library') {
            foreach ($word in $own[$d]) { Get-TouchpointProblem -TicketText $word -Domain $d | Should -BeNullOrEmpty -Because "$d $word" }
        }
    }
    It 'is part of Get-TicketProblem when a domain is given' {
        $file = Join-Path ([IO.Path]::GetTempPath()) "t8-$([guid]::NewGuid().ToString('N')).md"
        [IO.File]::WriteAllText($file, "# Waive fees`n`nGoal.`n`n## Business rules`n`n- It shows in the summary.`n`n## API notes (agreed with frontend)`n`nNo new endpoints.`n")
        @(Get-TicketProblem -Path $file -Domain library) -join ' ' | Should -Match 'summary'
        @(Get-TicketProblem -Path $file) | Should -BeNullOrEmpty
        Remove-Item $file
    }
}

Describe 'Spike 8 ticket gate on fair tickets' {
    BeforeAll {
        function Test-Ticket([string]$Text, [string]$Domain, [string]$ApiDoc = 'GET /members/{id}') {
            $file = Join-Path ([IO.Path]::GetTempPath()) "t8-$([guid]::NewGuid().ToString('N')).md"
            [IO.File]::WriteAllText($file, $Text)
            try { @(Get-TicketProblem -Path $file -Domain $Domain -ApiDocText $ApiDoc) } finally { Remove-Item $file }
        }
    }
    It 'passes a fair tasks ticket' {
        $t = "# Hand over tasks`n`nMove a member's open tasks in one step.`n`n## Business rules`n`n- Open tasks are those in TODO or in progress; completed tasks are not moved.`n- Tasks edited or deleted meanwhile are left alone.`n`n## API notes (agreed with frontend)`n`n- POST /members/{id}/handover: sends `"toMemberId`", gets back the list of moved task details.`n"
        Test-Ticket $t tasks | Should -BeNullOrEmpty
    }
    It 'passes a fair library ticket' {
        $t = "# Fee waivers`n`nLet staff waive fees.`n`n## Business rules`n`n- A waiver lowers the member's balance like a payment does.`n- A waiver cannot exceed the balance; edited or deleted waivers do not exist.`n`n## API notes (agreed with frontend)`n`n- POST /members/{memberId}/waivers: sends `"amount`" and `"reason`", gets back the waiver details.`n- GET /members/{memberId}/waivers: returns the list of waivers.`n"
        Test-Ticket $t library | Should -BeNullOrEmpty
    }
    It 'still flags a touchpoint in the goal' {
        $t = "# Fee waivers`n`nShow waivers in the summary.`n`n## Business rules`n`n- A waiver lowers the balance.`n`n## API notes (agreed with frontend)`n`nNo new endpoints.`n"
        (Test-Ticket $t library) -join ' ' | Should -Match 'summary'
    }
    It 'ignores denylisted words in the API notes' {
        $t = "# Fee waivers`n`nGoal.`n`n## Business rules`n`n- A waiver lowers the balance.`n`n## API notes (agreed with frontend)`n`n- POST /members/{memberId}/waivers: gets back a summary of the waiver.`n"
        Test-Ticket $t library | Should -BeNullOrEmpty
    }
    It 'rejects API notes that re-state an existing route' {
        $t = "# Fee waivers`n`nGoal.`n`n## Business rules`n`n- A waiver lowers the balance.`n`n## API notes (agreed with frontend)`n`n- GET /members/{memberId}: returns the member.`n"
        (Test-Ticket $t library -ApiDoc '## GET /members/{memberId}') -join ' ' | Should -Match 'GET /members/\{\}'
    }
}

Describe 'Spike 8 prompts' {
    It 'fills the intent into the ticket prompt' {
        $prompt = Get-TicketPrompt -ReadmeText 'R' -ApiDocText 'A' -Domain library
        $prompt | Should -Match 'forgive part or all of a member''s fees'
        $prompt | Should -Not -Match '\{\{'
        $prompt | Should -Match 'State each rule as what must be true, not where it shows up\.'
    }
    It 'fills the check author prompt' {
        $prompt = Get-CheckAuthorPrompt -TicketText 'T'
        $prompt | Should -Not -Match '\{\{'
        $prompt | Should -Match 'impact\.md'
        $prompt | Should -Match '\| Check \| Real name \| Routes \| Rule \| Targets \(code path or collision\) \| Evidence \| Why it is fair \|'
    }
    It 'never mention forbidden words' {
        foreach ($f in Get-ChildItem -LiteralPath $script:Spike8Dir -Filter '*.md') {
            (Get-Content -LiteralPath $f.FullName -Raw) | Should -Not -Match '(?i)workshop|spike|agent|experiment' -Because $f.Name
        }
    }
    It 'gives the review prompt its placeholders' {
        $t = Get-Content -LiteralPath (Join-Path $script:Spike8Dir 's4-review.md') -Raw
        $t | Should -BeLike '*{{TICKET}}*'
        $t | Should -BeLike '*{{REVEAL}}*'
        $t | Should -BeLike '*| Check | Verdict | Reason |*'
    }
}

Describe 'Spike 8 check files' {
    It 'finds the Routes column in the new REVEAL layout' {
        $reveal = "| Check | Real name | Routes | Rule | Targets (code path or collision) | Evidence | Why it is fair |`n|---|---|---|---|---|---|---|`n| check_01 | n | GET /members/{id} | r | t | e | w |"
        (Get-RevealRoutes -RevealText $reveal)['check_01'] | Should -Be @('GET /members/{}')
    }
    It 'accepts impact.md as a check author file' {
        Test-IsCheckAuthorFile 'impact.md' | Should -BeTrue
    }
    It 'exports impact.md with the checks' {
        $clone = Join-Path ([IO.Path]::GetTempPath()) "c8-$([guid]::NewGuid().ToString('N'))"
        $dest = Join-Path ([IO.Path]::GetTempPath()) "d8-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path "$clone\src\test\java\com\x" -Force | Out-Null
        [IO.File]::WriteAllText("$clone\src\test\java\com\x\HiddenChecksTest.java", "package com.x;`nclass HiddenChecksTest {}`n")
        [IO.File]::WriteAllText("$clone\REVEAL.md", 'r')
        [IO.File]::WriteAllText("$clone\impact.md", 'i')
        Export-CheckFiles -CloneDir $clone -Destination $dest
        [IO.File]::ReadAllText("$dest\impact.md") | Should -Be 'i'
        Remove-Item $clone, $dest -Recurse -Force
    }
}

Describe 'New-Spike8Lab' {
    It 'clones the history with its tags and is idempotent' {
        $source = Join-Path ([IO.Path]::GetTempPath()) "s8-$([guid]::NewGuid().ToString('N'))"
        $lab = Join-Path ([IO.Path]::GetTempPath()) "l8-$([guid]::NewGuid().ToString('N'))"
        $repo = "$source\tasks\history"
        New-Item -ItemType Directory -Path $repo -Force | Out-Null
        git -C $repo init -q
        'x' | Set-Content "$repo\a.txt"
        git -C $repo add a.txt
        git -C $repo -c user.name=t -c user.email=t@t commit -q -m init
        git -C $repo tag ex-start
        New-Spike8Lab -Domain tasks -LabRoot $lab -SourceRoot $source
        New-Spike8Lab -Domain tasks -LabRoot $lab -SourceRoot $source
        (git -C "$lab\tasks\history" tag) | Should -Contain 'ex-start'
        Remove-Item $source, $lab -Recurse -Force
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
