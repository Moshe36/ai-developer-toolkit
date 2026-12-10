#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')

    $script:SpecFile = Join-Path $PSScriptRoot '..\..\..\docs\superpowers\specs\2026-12-03-exercise-honest-spike-design.md'
    $script:ForbiddenPromptWords = 'workshop|exercise|one-shot|measure|\bLLM\b|score|benchmark'
    $script:CheckPackage = 'com.example.app'

    function New-LabRoot {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "exlab-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        $dir
    }

    function Get-GitOutput {
        param([string]$Repo, [string[]]$GitArguments)
        (& git -C $Repo @GitArguments 2>&1) -join "`n"
    }

    # A history repo that has moved on after the ex-start tag, so that "docs at ex-start" differ from the worktree.
    function New-HistoryRepo {
        param([string]$LabRoot, [string]$Domain = 'tasks')
        $history = Join-Path $LabRoot "$Domain\history"
        New-Item -ItemType Directory -Path (Join-Path $history 'docs'), (Join-Path $history 'src\main\java'), (Join-Path $history 'src\test\java\com\example\app') -Force | Out-Null
        Set-Content (Join-Path $history 'README.md') 'START README TEXT'
        Set-Content (Join-Path $history 'docs\api.md') @('START API TEXT', '', '### GET /things')
        Set-Content (Join-Path $history 'src\main\java\App.java') 'class App {}'
        Set-Content (Join-Path $history 'src\test\java\com\example\app\ApiTest.java') 'class ApiTest {}'
        Set-Content (Join-Path $history '.gitignore') @('target/', '.tmp/')
        $identity = $script:GitIdentity
        & git -C $history init -q -b main
        & git -C $history @identity add -A
        & git -C $history @identity commit -q -m 'Initial seed'
        & git -C $history tag seed
        Add-Content (Join-Path $history 'README.md') 'more'
        & git -C $history @identity commit -q -am 'Feature one'
        & git -C $history tag history-12
        & git -C $history tag ex-start
        $history
    }

    function New-CheckSource {
        param([int[]]$Numbers, [string]$Package = $script:CheckPackage, [string]$ExtraCall = '')
        $methods = foreach ($number in $Numbers) {
            $id = 'check_{0:D2}' -f $number
            @"

    // Real name: stub check number $number is enforced
    @Test
    void $id() throws Exception {
        String braces = "{ \"open\": \"}\" "; // a { in a comment
        /* and } in a block comment */
        mvc.perform(post("/things/{id}/labels", 1).content("{}"));
        mvc.perform(get("/things?label=x"));
        $ExtraCall
        assertTrue(true, "Expected the rule number $number to hold");
    }
"@
        }
        "package $Package;`n`nclass HiddenChecksTest {`n$($methods -join "`n")`n}`n"
    }

    function New-RevealText {
        param([int[]]$Numbers)
        $rows = foreach ($number in $Numbers) { '| check_{0:D2} | stub check number {1} is enforced | POST /things/{{id}}/labels; GET /things | path P{1} | fair because {1} |' -f $number, $number }
        "OLD-REVEAL-MARKER-$($Numbers.Count)`n`n| Check | Real name | Routes | Targets | Why it is fair |`n|---|---|---|---|---|`n$($rows -join "`n")`n"
    }

    function Write-StubExport {
        param([string]$Path, [double]$Cost)
        New-Item -ItemType Directory -Path (Split-Path $Path) -Force | Out-Null
        @{ info = @{ cost = $Cost }; messages = @(@{ type = 'user'; text = 'prompt' }) } | ConvertTo-Json -Depth 6 | Set-Content -Path $Path
    }

    function Get-IdsInSource {
        param([string]$Path)
        @([regex]::Matches([IO.File]::ReadAllText($Path), '\bvoid\s+(check_\d{2})\s*\(') | ForEach-Object { $_.Groups[1].Value })
    }

    # One stub that plays every role by session title. Behaviour is steered by $script: variables.
    $script:StubLauncher = {
        param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
        $isRepo = Test-Path -LiteralPath (Join-Path $WorkDir '.git')
        $script:Launches.Add([pscustomobject]@{
                WorkDir = $WorkDir; PromptFile = $PromptFile; Title = $Title; ContinueSessionId = $ContinueSessionId
                Prompt = [IO.File]::ReadAllText($PromptFile)
                Listing = @(Get-ChildItem -LiteralPath $WorkDir -Force | Where-Object { $_.Name -ne '.tmp' } | ForEach-Object Name)
                Remotes = $(if ($isRepo) { @(& git -C $WorkDir remote) } else { @() })
                Tags = $(if ($isRepo) { @(& git -C $WorkDir tag) } else { @() })
                Head = $(if ($isRepo) { (& git -C $WorkDir rev-parse HEAD) } else { '' })
                SeesChecks = @(Get-ChildItem -LiteralPath $WorkDir -Recurse -Filter 'HiddenChecksTest.java' -File -ErrorAction SilentlyContinue).Count -gt 0
            })

        if ($Title -match '-s3-') {
            $text = $script:TicketPlans[[math]::Min($script:TicketLaunchCount, $script:TicketPlans.Count - 1)]
            $script:TicketLaunchCount++
            Set-Content (Join-Path $WorkDir 'ticket.md') $text
        }
        elseif ($Title -match '-s4-checks') {
            $plan = if ($script:CheckPlans.Count -gt 0) { $script:CheckPlans.Dequeue() } else { $script:LastCheckPlan }
            $script:LastCheckPlan = $plan
            $testDirectory = Join-Path $WorkDir 'src\test\java\com\example\app'
            New-Item -ItemType Directory -Path $testDirectory -Force | Out-Null
            Set-Content (Join-Path $testDirectory 'HiddenChecksTest.java') (New-CheckSource -Numbers $plan.Numbers -ExtraCall $plan.ExtraCall) -NoNewline
            Set-Content (Join-Path $WorkDir 'REVEAL.md') (New-RevealText -Numbers $plan.Numbers) -NoNewline
            if ($plan.TouchMain) { Set-Content (Join-Path $WorkDir 'src\main\java\App.java') 'class App { /* changed by the check author */ }' }
        }
        elseif ($Title -match '-s4-solution') {
            if (-not $ContinueSessionId) {
                Set-Content (Join-Path $WorkDir 'src\main\java\Feature.java') 'class Feature {}'
            }
            elseif ($script:Launches[-1].Prompt -match 'failing|fail') {
                if ($script:FeedbackRepairs) { $script:SolutionFailing = @() }
            }
        }
        $exportPath = Join-Path $ExportDir "$Title.json"
        $cost = 0.10 * $script:Launches.Count
        Write-StubExport -Path $exportPath -Cost $cost
        [pscustomobject]@{ SessionId = "ses_$Title"; Cost = $cost; Minutes = 1; ExportPath = $exportPath }
    }

    # Pretends to run the checks: against the solution only the ids in $script:SolutionFailing fail; against any other repo everything fails
    # (the checks target a feature that does not exist yet), or everything passes when $script:StartPasses is set.
    $script:StubCheckRunner = {
        param($Repo, $ChecksDir)
        $script:RunnerCalls.Add([pscustomobject]@{ Repo = $Repo; ChecksDir = $ChecksDir })
        $ids = Get-IdsInSource (Join-Path $ChecksDir 'HiddenChecksTest.java')
        $isSolution = $Repo -match 's4-solution'
        $results = foreach ($id in $ids) {
            $passes = if ($isSolution) { $script:SolutionFailing -notcontains $id } else { [bool]$script:StartPasses }
            [pscustomobject]@{ Name = $id; Passed = $passes; Message = $(if ($passes) { '' } else { 'Expected status 409 but was 200' }) }
        }
        [pscustomobject]@{
            Passed   = @($results | Where-Object Passed).Count
            Total    = @($ids).Count
            Compiled = $script:ChecksCompile
            Results  = @($results)
            LogTail  = 'COMPILER OUTPUT TAIL'
        }
    }

    $script:StubBuildRunner = {
        param($WorkDir)
        $script:BuildRuns++
        $index = [math]::Min($script:BuildRuns, $script:BuildResults.Count) - 1
        [pscustomobject]@{ Passed = $script:BuildResults[$index]; Output = "MAVEN OUTPUT $($script:BuildRuns)" }
    }

    function Reset-StubState {
        $script:Launches = [Collections.Generic.List[object]]::new()
        $script:RunnerCalls = [Collections.Generic.List[object]]::new()
        $script:TicketPlans = @((New-TicketText))
        $script:TicketLaunchCount = 0
        $script:CheckPlans = [Collections.Generic.Queue[object]]::new()
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16 })
        $script:SolutionFailing = @()
        $script:FeedbackRepairs = $true
        $script:StartPasses = $false
        $script:ChecksCompile = $true
        $script:BuildRuns = 0
        $script:BuildResults = @($true)
    }

    function Invoke-StubTicketStage { Invoke-ExerciseTicketStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:StubLauncher }
    function Invoke-StubCheckStage { Invoke-CheckStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:StubLauncher -CheckRunner $script:StubCheckRunner }
    function Invoke-StubSolutionStage {
        Invoke-SolutionStage -Domain tasks -LabRoot $script:Lab -LauncherScript $script:StubLauncher -CheckRunner $script:StubCheckRunner -BuildRunner $script:StubBuildRunner
    }

    function New-TicketText {
        param([string]$Rules = "- Rule TICKET-RULE-TEXT", [string]$ApiNotes = "- POST /things/{id}/labels: takes a label, returns the thing.")
        "# Stub feature`n`nGoal: TICKET-GOAL-TEXT.`n`n## Business rules`n`n$Rules`n`n## API notes (agreed with frontend)`n`n$ApiNotes`n"
    }

    function Write-TicketFile {
        $exerciseDir = Join-Path $script:Lab 'tasks\exercise'
        New-Item -ItemType Directory -Path $exerciseDir -Force | Out-Null
        Set-Content (Join-Path $exerciseDir 'ticket.md') (New-TicketText)
    }
}

Describe 'Get-ChangedMainClasses' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:Repo = New-HistoryRepo -LabRoot $script:Lab
        Set-Content (Join-Path $script:Repo 'src\main\java\Other.java') 'class Other {}'
        & git -C $script:Repo @script:GitIdentity add -A
        & git -C $script:Repo @script:GitIdentity commit -q -m 'More'
        & git -C $script:Repo tag -f ex-start
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'lists one modified class together with new classes (a single modified file must not turn into one joined string)' {
        Add-Content (Join-Path $script:Repo 'src\main\java\App.java') '// changed'
        Set-Content (Join-Path $script:Repo 'src\main\java\NewOne.java') 'class NewOne {}'
        Set-Content (Join-Path $script:Repo 'src\main\java\NewTwo.java') 'class NewTwo {}'

        Get-ChangedMainClasses $script:Repo | Should -Be @('App', 'NewOne', 'NewTwo')
    }

    It 'lists a single new class' {
        Set-Content (Join-Path $script:Repo 'src\main\java\NewOne.java') 'class NewOne {}'
        @(Get-ChangedMainClasses $script:Repo) | Should -Be @('NewOne')
    }
}

Describe 'Get-CaseFailureMessage' {
    BeforeAll {
        $script:Cases = ([xml]@'
<testsuite>
  <testcase name="check_01()" classname="x.HiddenChecksTest"/>
  <testcase name="check_02()" classname="x.HiddenChecksTest"><failure message="Status expected:&lt;409&gt; but was:&lt;200&gt;" type="java.lang.AssertionError">java.lang.AssertionError: stack line
	at x.y.z</failure></testcase>
  <testcase name="check_03()" classname="x.HiddenChecksTest"><error message="Request processing failed" type="ServletException">trace</error></testcase>
  <testcase name="check_04()" classname="x.HiddenChecksTest"><failure type="AssertionError">first line
second line</failure></testcase>
</testsuite>
'@).SelectNodes('//testcase')
    }

    It 'is empty for a passing case' { Get-CaseFailureMessage $script:Cases[0] | Should -BeNullOrEmpty }
    It 'returns the failure message attribute' { Get-CaseFailureMessage $script:Cases[1] | Should -Be 'Status expected:<409> but was:<200>' }
    It 'returns the error message attribute' { Get-CaseFailureMessage $script:Cases[2] | Should -Be 'Request processing failed' }
    It 'falls back to the element text when there is no message' { Get-CaseFailureMessage $script:Cases[3] | Should -Be "first line`nsecond line" }
}

Describe 'S4 prompts' {
    It 'quotes the spec fairness rule verbatim in the check author prompt' {
        $specText = [IO.File]::ReadAllText($script:SpecFile)
        $section = [regex]::Match($specText, '(?s)## 6\. Fairness rule[^\r\n]*\r?\n\r?\n(.+?)\r?\n\r?\n## 7\.').Groups[1].Value
        $section | Should -Not -BeNullOrEmpty
        $normalize = { param($text) ($text -replace '\s+', ' ').Trim() }
        $sectionWithoutReviewSentence = $section -replace '\s*Moshe reviews them[^.]*\.', ''
        $sectionWithoutReviewSentence | Should -Not -Match 'Moshe'
        $prompt = Get-CheckAuthorPrompt -TicketText 'TICKET'
        (& $normalize $prompt).Contains((& $normalize $sectionWithoutReviewSentence)) | Should -BeTrue
        $prompt | Should -Not -Match 'Moshe|D10|S5'
    }

    It 'asks the check author for the single self-contained file, check_NN names, real-name comments and REVEAL.md' {
        $prompt = Get-CheckAuthorPrompt -TicketText 'TICKET BODY'
        $prompt | Should -Match 'TICKET BODY'
        $prompt | Should -Match '15 to 25'
        $prompt | Should -Match 'HiddenChecksTest\.java'
        $prompt | Should -Match 'check_01'
        $prompt | Should -Match '// Real name:'
        $prompt | Should -Match 'REVEAL\.md'
        $prompt | Should -Match 'Why it is fair'
        $prompt | Should -Match 'fail on the code as it is now'
        $prompt | Should -Not -Match $script:ForbiddenPromptWords
    }

    It 'gives the solution author the ticket only' {
        $prompt = Get-SolutionPrompt -TicketText 'TICKET BODY'
        $prompt | Should -Match 'TICKET BODY'
        $prompt | Should -Match 'tests'
        $prompt | Should -Not -Match 'HiddenChecksTest|REVEAL|check_|acceptance'
        $prompt | Should -Not -Match $script:ForbiddenPromptWords
    }

    It 'gives the ticket author the docs and no mention of the training purpose' {
        $prompt = Get-TicketPrompt -ReadmeText 'README BODY' -ApiDocText 'API BODY'
        $prompt | Should -Match 'README BODY'
        $prompt | Should -Match 'API BODY'
        $prompt | Should -Match '45 to 60 minutes'
        $prompt | Should -Match 'ticket\.md'
        $prompt | Should -Not -Match $script:ForbiddenPromptWords
        $prompt | Should -Not -Match '\{\{'
    }
}

Describe 'Get-TicketProblem' {
    BeforeAll {
        function Test-TicketText {
            param([string]$Text)
            $file = Join-Path ([IO.Path]::GetTempPath()) "ticket-$([guid]::NewGuid().ToString('N')).md"
            try {
                Set-Content -LiteralPath $file $Text
                @(Get-TicketProblem -Path $file)
            }
            finally { Remove-Item $file -Force -ErrorAction SilentlyContinue }
        }
    }

    It 'accepts a ticket with rules and a named new operation' { Test-TicketText (New-TicketText) | Should -BeNullOrEmpty }
    It 'accepts a ticket that says no new endpoint is needed' { Test-TicketText (New-TicketText -ApiNotes 'No new endpoints.') | Should -BeNullOrEmpty }
    It 'accepts a ticket naming several operations' { Test-TicketText (New-TicketText -ApiNotes "- GET /labels: lists labels.`n- DELETE /tasks/{id}/labels/{label}: removes one.") | Should -BeNullOrEmpty }
    It 'rejects a ticket without an API notes section' {
        Test-TicketText "# T`n`nGoal.`n`n## Business rules`n`n- One" | Should -Match 'API notes'
    }
    It 'rejects API notes that name no operation' {
        Test-TicketText (New-TicketText -ApiNotes 'We will see.') | Should -Match 'METHOD /path'
    }
    It 'rejects a ticket without a business rules section' {
        Test-TicketText "# T`n`nGoal.`n`n## API notes (agreed with frontend)`n`nNo new endpoints." | Should -Match 'Business rules'
    }
    It 'accepts exactly 8 rules and rejects 9' {
        Test-TicketText (New-TicketText -Rules ((1..8 | ForEach-Object { "- Rule $_" }) -join "`n")) | Should -BeNullOrEmpty
        Test-TicketText (New-TicketText -Rules ((1..9 | ForEach-Object { "- Rule $_" }) -join "`n")) | Should -Match '9 business rules'
    }
    It 'does not count bullets of the API notes as rules' {
        Test-TicketText (New-TicketText -ApiNotes ((1..9 | ForEach-Object { "- GET /r$_" }) -join "`n")) | Should -BeNullOrEmpty
    }
    It 'reports a missing file and an empty file' {
        @(Get-TicketProblem -Path (Join-Path ([IO.Path]::GetTempPath()) 'no-such-ticket.md')) | Should -Match 'does not exist'
        Test-TicketText '' | Should -Match 'empty'
    }
}

Describe 'Route extraction' {
    It 'normalises ids, placeholders, query strings and case' {
        ConvertTo-RouteKey -Method post -Path '/Tasks/12/labels?x=1' | Should -Be 'POST /tasks/{}/labels'
        ConvertTo-RouteKey -Method GET -Path '/tasks/{taskId}/labels:' | Should -Be 'GET /tasks/{}/labels'
        ConvertTo-RouteKey -Method GET -Path '/' | Should -Be 'GET /'
    }

    It 'finds routes in prose, headings and tables, ignoring placeholder names' {
        $text = "### GET /members/{id}`nUse ``POST /members/{memberId}/payments``; later PUT /x."
        Get-RoutesInText -Text $text | Should -Be @('GET /members/{}', 'POST /members/{}/payments', 'PUT /x')
    }

    It 'reads the literal route of get/post/put/patch/delete calls only' {
        $source = @'
mvc.perform(post("/a/{id}/b", 1).content(x));
ResultActions r = mvc.perform(get("/c?q=1"));
return delete("/d/{id}", id);
map.get("/not-a-route");
ResultActions get(String url) { return null; }
'@
        $result = Get-CheckSourceRoutes -Source $source
        $result.Routes | Should -Be @('DELETE /d/{}', 'GET /c', 'POST /a/{}/b')
        $result.NonLiteralCalls | Should -Be 0
    }

    It 'reads a get call qualified with MockMvcRequestBuilders' {
        $result = Get-CheckSourceRoutes -Source 'mvc.perform(MockMvcRequestBuilders.get("/x"));'
        $result.Routes | Should -Be @('GET /x')
        $result.NonLiteralCalls | Should -Be 0
    }

    It 'reads the method and the literal route of a request(HttpMethod.X, ...) call' {
        $source = @'
mvc.perform(request(HttpMethod.PATCH, "/x/{id}").content(b));
mvc.perform(MockMvcRequestBuilders.request(HttpMethod.DELETE, "/y"));
mvc.perform(request(HttpMethod.PUT, url));
'@
        $result = Get-CheckSourceRoutes -Source $source
        $result.Routes | Should -Be @('DELETE /y', 'PATCH /x/{}')
        $result.NonLiteralCalls | Should -Be 1
    }

    It 'counts a concatenated or variable path as a non-literal call' {
        $source = 'mvc.perform(post("/a/" + id + "/b")); mvc.perform(get(url)); mvc.perform(put("/ok"));'
        $result = Get-CheckSourceRoutes -Source $source
        $result.NonLiteralCalls | Should -Be 2
        $result.Routes | Should -Be @('PUT /ok')
    }

    It 'reads the Routes column of the REVEAL table per check' {
        $reveal = "| Check | Real name | Routes | Targets | Why it is fair |`n|---|---|---|---|---|`n| check_01 | n | POST /a/{id}; GET /b | t | w |`n| ``check_02`` | n | | t | w |"
        $routes = Get-RevealRoutes -RevealText $reveal
        $routes['check_01'] | Should -Be @('GET /b', 'POST /a/{}')
        $routes['check_02'].Count | Should -Be 0
    }

    It 'reports a REVEAL table without a Routes column' {
        Get-RevealRoutes -RevealText "| Check | Real name | Targets | Why it is fair |`n|---|---|---|---|`n| check_01 | n | t | w |" | Should -BeNullOrEmpty
    }
}

Describe 'Get-RouteProblem' {
    BeforeAll {
        $script:Ticket = New-TicketText -ApiNotes '- POST /things/{id}/labels: takes a label.'
        $script:Docs = '### GET /things'
        $script:GoodReveal = "| Check | Real name | Routes | Targets | Why it is fair |`n|---|---|---|---|---|`n| check_01 | n | POST /things/{id}/labels; GET /things | t | w |"
        $script:GoodSource = 'perform(post("/things/{id}/labels", 1)); perform(get("/things?label=x"));'
    }

    It 'accepts routes from the ticket and from the docs' {
        @(Get-RouteProblem -Source $script:GoodSource -RevealText $script:GoodReveal -TicketText $script:Ticket -DocsText $script:Docs) | Should -BeNullOrEmpty
    }

    It 'rejects a route that is in neither the ticket nor the docs' {
        $problems = Get-RouteProblem -Source 'perform(get("/secret/{id}", 1));' -RevealText $script:GoodReveal -TicketText $script:Ticket -DocsText $script:Docs
        ($problems -join "`n") | Should -Match 'GET /secret/\{\}'
    }

    It 'rejects a route listed in REVEAL that is in neither' {
        $reveal = $script:GoodReveal.Replace('GET /things', 'GET /ghosts')
        $problems = Get-RouteProblem -Source $script:GoodSource -RevealText $reveal -TicketText $script:Ticket -DocsText $script:Docs
        ($problems -join "`n") | Should -Match 'GET /ghosts'
    }

    It 'rejects a check without any route in REVEAL' {
        $reveal = $script:GoodReveal.Replace('POST /things/{id}/labels; GET /things', '')
        $problems = Get-RouteProblem -Source $script:GoodSource -RevealText $reveal -TicketText $script:Ticket -DocsText $script:Docs
        ($problems -join "`n") | Should -Match 'check_01'
    }

    It 'rejects paths that are not plain literals' {
        $problems = Get-RouteProblem -Source 'perform(post("/things/" + id));' -RevealText $script:GoodReveal -TicketText $script:Ticket -DocsText $script:Docs
        ($problems -join "`n") | Should -Match 'string literal'
    }

    It 'rejects checks that skip themselves' {
        foreach ($skip in 'Assumptions.assumeTrue(x);', 'assumeTrue(x);', '@Disabled', 'org.junit.jupiter.api.Assumptions.abort();') {
            $problems = Get-RouteProblem -Source ($script:GoodSource + $skip) -RevealText $script:GoodReveal -TicketText $script:Ticket -DocsText $script:Docs
            ($problems -join "`n") | Should -Match 'skip or disable'
        }
    }

    It 'rejects a REVEAL table without the Routes column' {
        $reveal = "| Check | Real name | Targets | Why it is fair |`n|---|---|---|---|`n| check_01 | n | t | w |"
        $problems = Get-RouteProblem -Source $script:GoodSource -RevealText $reveal -TicketText $script:Ticket -DocsText $script:Docs
        ($problems -join "`n") | Should -Match "'Routes' column"
    }
}

Describe 'Prompt rendering is literal' {
    BeforeAll {
        # Backticks followed by a, e, f, 0, r, t, n are PowerShell escapes (bell, escape, form feed, NUL, CR, tab, LF) in double-quoted strings.
        $script:Hostile = @'
`authorId` `text` `e `a `f `0 `r `t `n `b `v
$1 $& $` $' $$ ${name} $(Get-Date) "$env:USERNAME" %PATH% \a \t \0 \x1B
{{API_DOC}} {{TICKET}} {{README}} {{PERSONA}} {{DOMAIN}} {{TICKET_COUNT}}
'@.TrimEnd()
        $script:ControlCharacters = '[\x00-\x08\x0B\x0C\x0E-\x1F]'
    }

    It 'inserts the docs byte-for-byte into the ticket author prompt' {
        $prompt = Get-TicketPrompt -ReadmeText $script:Hostile -ApiDocText "API $script:Hostile"
        $prompt.Contains($script:Hostile) | Should -BeTrue
        $prompt.Contains("API $script:Hostile") | Should -BeTrue
        $prompt | Should -Not -Match $script:ControlCharacters
    }

    It 'inserts the docs byte-for-byte into the roadmap prompt' {
        $prompt = Get-RoadmapPrompt -ReadmeText $script:Hostile -ApiDocText "API $script:Hostile"
        $prompt.Contains($script:Hostile) | Should -BeTrue
        $prompt.Contains("API $script:Hostile") | Should -BeTrue
        $prompt | Should -Not -Match $script:ControlCharacters
    }

    It 'inserts persona and ticket byte-for-byte into the developer prompt' {
        $persona = [pscustomobject]@{ name = 'p'; text = "PERSONA $script:Hostile" }
        $ticket = [pscustomobject]@{ Title = "TITLE $script:Hostile"; Body = "BODY $script:Hostile" }
        $prompt = Get-DeveloperPrompt -Persona $persona -Ticket $ticket
        $prompt.Contains("PERSONA $script:Hostile") | Should -BeTrue
        $prompt.Contains("# TITLE $script:Hostile`n`nBODY $script:Hostile") | Should -BeTrue
        $prompt | Should -Not -Match $script:ControlCharacters
    }

    It 'inserts the ticket byte-for-byte into the check author and solution prompts' {
        $checkPrompt = Get-CheckAuthorPrompt -TicketText $script:Hostile
        $solutionPrompt = Get-SolutionPrompt -TicketText $script:Hostile
        $checkPrompt.Contains($script:Hostile) | Should -BeTrue
        $solutionPrompt.Contains($script:Hostile) | Should -BeTrue
        $checkPrompt | Should -Not -Match $script:ControlCharacters
        $solutionPrompt | Should -Not -Match $script:ControlCharacters
    }

    It 'renders the seed prompts for both domains without a leftover placeholder or control character' {
        foreach ($domain in 'tasks', 'library') {
            $prompt = Get-SeedPrompt -Domain $domain
            $prompt | Should -Not -Match '\{\{'
            $prompt | Should -Not -Match $script:ControlCharacters
        }
    }

    It 'does not rescan inserted text for placeholders and leaves unknown placeholders alone' {
        $result = Expand-PromptTemplate -Template 'A {{ONE}} B {{TWO}} C {{UNKNOWN}}' -Values @{ ONE = '{{TWO}} $1'; TWO = '[2]' }
        $result | Should -Be 'A {{TWO}} $1 B [2] C {{UNKNOWN}}'
    }

    It 'writes a prompt file as the exact UTF-8 bytes of its text' {
        $path = Join-Path ([IO.Path]::GetTempPath()) "prompt-$([guid]::NewGuid().ToString('N')).md"
        try {
            $text = "$script:Hostile`nünï ✓`r`nend"
            Write-PromptFile -Path $path -Text $text
            [IO.File]::ReadAllBytes($path) | Should -Be ([Text.UTF8Encoding]::new($false).GetBytes($text))
        }
        finally { Remove-Item $path -Force -ErrorAction SilentlyContinue }
    }
}

Describe 'Check source helpers' {

    BeforeAll {
        $script:Source = New-CheckSource -Numbers (1..4)
        $script:Reveal = New-RevealText -Numbers (1..4)
    }

    It 'lists the check ids in order' {
        (Get-CheckIds -Source $script:Source) | Should -Be @('check_01', 'check_02', 'check_03', 'check_04')
    }

    It 'maps every check id to the real name in its comment' {
        $names = Get-CheckRealNames -Source $script:Source
        $names['check_03'] | Should -Be 'stub check number 3 is enforced'
        $names.Count | Should -Be 4
    }

    It 'reads real names above a stack of annotations and from CRLF sources' {
        $source = "class T {`r`n    // Real name: first rule`r`n    @Test`r`n    @DisplayName(`"x`")`r`n    public void check_07() {}`r`n}`r`n"
        (Get-CheckRealNames -Source $source)['check_07'] | Should -Be 'first rule'
    }

    It 'removes a check method with its comment even when strings and comments hold unbalanced braces' {
        $result = Remove-CheckMethods -Source $script:Source -CheckIds @('check_02')

        (Get-CheckIds -Source $result) | Should -Be @('check_01', 'check_03', 'check_04')
        $result | Should -Not -Match 'number 2'
        $result | Should -Match 'number 1'
        $result | Should -Match 'number 3'
        $result.TrimEnd() | Should -Match '\}$'
        ([regex]::Matches($result, '@Test')).Count | Should -Be 3
    }

    It 'removes the last check too and keeps the class closed' {
        $result = Remove-CheckMethods -Source $script:Source -CheckIds @('check_04', 'check_01')

        (Get-CheckIds -Source $result) | Should -Be @('check_02', 'check_03')
        ([regex]::Matches($result, '(?m)^\}')).Count | Should -Be 1
    }

    It 'removes a method whose body holds a text block with braces' {
        $source = "class T {`n    // Real name: tb`n    @Test`n    void check_01() {`n        String s = `"`"`"`n            { not closed`n            `"`"`";`n    }`n`n    // Real name: keep`n    @Test`n    void check_02() {}`n}`n"
        $result = Remove-CheckMethods -Source $source -CheckIds @('check_01')
        (Get-CheckIds -Source $result) | Should -Be @('check_02')
        $result | Should -Not -Match 'not closed'
    }

    It 'marks dropped checks in the REVEAL table and lists them with their failure' {
        $dropped = @([pscustomobject]@{ Id = 'check_02'; RealName = 'stub check number 2 is enforced'; Message = 'Expected status 409 but was 200' })

        $result = Add-DroppedMarks -RevealText $script:Reveal -Dropped $dropped

        $result | Should -Match '(?m)^\| DROPPED check_02 \|'
        $result | Should -Match '(?m)^\| check_01 \|'
        $result | Should -Match '(?s)Dropped checks.*check_02.*Expected status 409 but was 200'
    }
}

Describe 'New-StartClone' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:History = New-HistoryRepo -LabRoot $script:Lab
        $script:Clone = Join-Path $script:Lab 'tasks\work\clone'
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'clones the history at ex-start with no remote and no other tag or branch' {
        New-StartClone -HistoryDir $script:History -Destination $script:Clone

        (Get-GitOutput $script:Clone @('remote')) | Should -BeNullOrEmpty
        (Get-GitOutput $script:Clone @('tag')) | Should -Be 'ex-start'
        (Get-GitOutput $script:Clone @('branch', '--format=%(refname:short)')) | Should -Be 'main'
        (Get-GitOutput $script:Clone @('rev-parse', 'HEAD')) | Should -Be (Get-GitOutput $script:History @('rev-parse', 'ex-start^{commit}'))
        (Get-GitOutput $script:Clone @('rev-list', '--count', 'HEAD')) | Should -Be '2'
        (Get-GitOutput $script:Clone @('status', '--porcelain')) | Should -BeNullOrEmpty
    }

    It 'starts from ex-start even when the history has moved on' {
        Set-Content (Join-Path $script:History 'Later.java') 'class Later {}'
        & git -C $script:History @script:GitIdentity add -A
        & git -C $script:History @script:GitIdentity commit -q -m 'Later'

        New-StartClone -HistoryDir $script:History -Destination $script:Clone

        Test-Path (Join-Path $script:Clone 'Later.java') | Should -BeFalse
        (Get-GitOutput $script:Clone @('rev-parse', 'HEAD')) | Should -Be (Get-GitOutput $script:History @('rev-parse', 'ex-start^{commit}'))
    }

    It 'leaves no FETCH_HEAD and an empty reflog' {
        New-StartClone -HistoryDir $script:History -Destination $script:Clone

        Test-Path (Join-Path $script:Clone '.git\FETCH_HEAD') | Should -BeFalse
        (Get-GitOutput $script:Clone @('reflog')) | Should -BeNullOrEmpty
    }

    It 'refuses a destination that already holds files' {
        New-Item -ItemType Directory -Path $script:Clone | Out-Null
        Set-Content (Join-Path $script:Clone 'x.txt') 'x'
        { New-StartClone -HistoryDir $script:History -Destination $script:Clone } | Should -Throw '*not empty*'
    }
}

Describe 'Invoke-ExerciseTicketStage' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $null = New-HistoryRepo -LabRoot $script:Lab
        Reset-StubState
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'writes exercise\ticket.md from a run in an empty folder that was given the docs at ex-start' {
        $ticket = Invoke-StubTicketStage

        $ticket | Should -Be (Join-Path $script:Lab 'tasks\exercise\ticket.md')
        (Get-Content $ticket -Raw) | Should -Match '# Stub feature'
        $script:Launches.Count | Should -Be 1
        $script:Launches[0].Listing | Should -BeNullOrEmpty
        $script:Launches[0].WorkDir | Should -Not -BeLike (Join-Path $script:Lab 'tasks\history*')
        $script:Launches[0].Prompt | Should -Match 'START README TEXT'
        $script:Launches[0].Prompt | Should -Match 'START API TEXT'
        $script:Launches[0].Prompt | Should -Not -Match 'class App'
        $script:Launches[0].Title | Should -Be 'tasks-s3-ticket'
        $script:Launches[0].PromptFile | Should -BeLike (Join-Path $script:Lab 'tasks\prompts\*')
        Test-Path $script:Launches[0].WorkDir | Should -BeFalse
    }

    It 'audits the session against its own work folder' {
        $null = Invoke-StubTicketStage

        Should -Invoke Test-RunIsolation -Times 1 -Exactly -ParameterFilter { $AllowedRoot -eq $script:Launches[0].WorkDir }
    }

    It 'sends a ticket without a heading back to the same session' {
        $script:TicketPlans = @((New-TicketText).Replace("# Stub feature", "Stub feature without heading mark"), (New-TicketText).Replace("# Stub feature", "# Fixed title"))

        $ticket = Invoke-StubTicketStage

        (Get-Content $ticket -Raw) | Should -Match '# Fixed title'
        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s3-ticket'
        $script:Launches[1].Title | Should -Be $script:Launches[0].Title
        $script:Launches[1].Prompt | Should -Match 'heading'
    }

    It 'sends a ticket that names no operation and does not say none is needed back, listing the problem' {
        $script:TicketPlans = @((New-TicketText -ApiNotes 'Frontend will tell us.'), (New-TicketText))

        $null = Invoke-StubTicketStage

        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s3-ticket'
        $script:Launches[1].Prompt | Should -Match 'API notes'
        $script:Launches[1].Prompt | Should -Match 'METHOD /path'
    }

    It 'stops when the ticket is still invalid after two correction rounds' {
        $script:TicketPlans = @('bad')
        { Invoke-StubTicketStage } | Should -Throw '*still invalid*'
        $script:Launches.Count | Should -Be 3
        Test-Path (Join-Path $script:Lab 'tasks\exercise\ticket.md') | Should -BeFalse
    }

    It 'does not overwrite an existing ticket' {
        Write-TicketFile
        { Invoke-StubTicketStage } | Should -Throw '*already exists*'
        $script:Launches.Count | Should -Be 0
    }

    It 'does not copy the ticket out when the isolation audit fails' {
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $false; Violations = @('read outside run folder: C:\secret') } }
        { Invoke-StubTicketStage } | Should -Throw '*Isolation audit failed*'
        Test-Path (Join-Path $script:Lab 'tasks\exercise\ticket.md') | Should -BeFalse
    }
}

Describe 'Invoke-CheckStage' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:History = New-HistoryRepo -LabRoot $script:Lab
        Reset-StubState
        Write-TicketFile
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'copies the checks, REVEAL.md and the package out and deletes the clone' {
        $checksDir = Invoke-StubCheckStage

        $checksDir | Should -Be (Join-Path $script:Lab 'tasks\checks')
        Test-Path (Join-Path $checksDir 'HiddenChecksTest.java') | Should -BeTrue
        (Get-Content (Join-Path $checksDir 'REVEAL.md') -Raw) | Should -Match 'OLD-REVEAL-MARKER-16'
        (Get-Content (Join-Path $checksDir 'package.txt') -Raw).Trim() | Should -Be 'com.example.app'
        Test-Path $script:Launches[0].WorkDir | Should -BeFalse
        (Get-Item (Join-Path $checksDir 'package.txt')).Length | Should -BeLessThan 20
    }

    It 'runs the author in a fresh clone at ex-start that knows the ticket and nothing of the history' {
        $null = Invoke-StubCheckStage

        $launch = $script:Launches[0]
        $launch.Title | Should -Be 'tasks-s4-checks'
        $launch.Tags | Should -Be 'ex-start'
        $launch.Remotes | Should -BeNullOrEmpty
        $launch.Head | Should -Be (Get-GitOutput $script:History @('rev-parse', 'ex-start^{commit}'))
        $launch.Prompt | Should -Match 'TICKET-GOAL-TEXT'
        $launch.Prompt | Should -Match 'TICKET-RULE-TEXT'
        $launch.Prompt | Should -Not -Match 'history-tickets|roadmap|persona'
        $launch.PromptFile | Should -BeLike (Join-Path $script:Lab 'tasks\prompts\*')
        $launch.WorkDir | Should -Not -BeLike (Join-Path $script:Lab 'tasks\history*')
    }

    It 'audits the author session against the clone' {
        $null = Invoke-StubCheckStage
        Should -Invoke Test-RunIsolation -Times 1 -Exactly -ParameterFilter { $AllowedRoot -eq $script:Launches[0].WorkDir }
    }

    It 'validates the checks by running them against the clone, not the facilitator folder' {
        $null = Invoke-StubCheckStage
        $script:RunnerCalls.Count | Should -Be 1
        $script:RunnerCalls[0].Repo | Should -Be $script:Launches[0].WorkDir
    }

    It 'sends too few checks back to the same session' {
        $script:CheckPlans.Clear()
        $script:CheckPlans.Enqueue(@{ Numbers = 1..10 })
        $script:CheckPlans.Enqueue(@{ Numbers = 1..17 })

        $checksDir = Invoke-StubCheckStage

        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s4-checks'
        $script:Launches[1].Title | Should -Be 'tasks-s4-checks'
        $script:Launches[1].Prompt | Should -Match '10 checks'
        (Get-CheckIds -Source ([IO.File]::ReadAllText((Join-Path $checksDir 'HiddenChecksTest.java')))).Count | Should -Be 17
    }

    It 'sends a change to application code back to the author' {
        $script:CheckPlans.Clear()
        1..6 | ForEach-Object { $script:CheckPlans.Enqueue(@{ Numbers = 1..16; TouchMain = $true }) }

        # the stub rewrites the main file only when TouchMain is set; the second plan leaves it as the first run changed it
        { Invoke-StubCheckStage } | Should -Throw '*still invalid*'
        $script:Launches[1].Prompt | Should -Match 'src/main/java/App\.java'
    }

    It 'sends a check that calls a route in neither the ticket nor the docs back to the same session' {
        $script:CheckPlans.Clear()
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16; ExtraCall = 'mvc.perform(get("/secret/{id}", 1));' })
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16 })

        $null = Invoke-StubCheckStage

        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s4-checks'
        $script:Launches[1].Prompt | Should -Match 'GET /secret/\{\}'
    }

    It 'starts a fresh blind author session when the correction rounds do not fix the checks' {
        $script:CheckPlans.Clear()
        1..3 | ForEach-Object { $script:CheckPlans.Enqueue(@{ Numbers = 1..16; ExtraCall = 'mvc.perform(get("/secret-route", 1));' }) }
        $script:CheckPlans.Enqueue(@{ Numbers = 1..18 })

        $checksDir = Invoke-StubCheckStage

        $script:Launches.Count | Should -Be 4
        $fresh = $script:Launches[3]
        $fresh.ContinueSessionId | Should -BeNullOrEmpty
        $fresh.Title | Should -Be 'tasks-s4-checks-retry-1'
        $fresh.Prompt | Should -Not -Match 'secret-route|OLD-REVEAL'
        $fresh.Listing | Should -Not -Contain 'REVEAL.md'
        (Get-CheckIds -Source ([IO.File]::ReadAllText((Join-Path $checksDir 'HiddenChecksTest.java')))).Count | Should -Be 18
        Test-Path $script:Launches[0].WorkDir | Should -BeFalse
    }

    It 'stops when the blind rerun is invalid too' {
        $script:CheckPlans.Clear()
        1..6 | ForEach-Object { $script:CheckPlans.Enqueue(@{ Numbers = 1..16; ExtraCall = 'mvc.perform(get("/secret-route", 1));' }) }
        { Invoke-StubCheckStage } | Should -Throw '*still invalid*blind rerun*'
        $script:Launches.Count | Should -Be 6
    }

    It 'sends checks that do not compile back with the compiler output' {

        $script:ChecksCompile = $false
        { Invoke-StubCheckStage } | Should -Throw '*still invalid*'
        $script:Launches[1].Prompt | Should -Match 'COMPILER OUTPUT TAIL'
    }

    It 'sends checks that mostly pass on the current code back to the author' {
        $script:StartPasses = $true
        { Invoke-StubCheckStage } | Should -Throw '*still invalid*'
        $script:Launches[1].Prompt | Should -Match 'pass on the code as it is now'
    }

    It 'sends checks without a real name or without a REVEAL row back to the author' {
        $script:CheckPlans.Clear()
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16 })
        Mock Get-CheckRealNames { @{ check_01 = 'only one name' } }
        { Invoke-StubCheckStage } | Should -Throw '*still invalid*'
        $script:Launches[1].Prompt | Should -Match 'check_02'
        $script:Launches[1].Prompt | Should -Match 'Real name'
    }

    It 'refuses to overwrite an existing checks folder' {
        $checks = Join-Path $script:Lab 'tasks\checks'
        New-Item -ItemType Directory -Path $checks | Out-Null
        Set-Content (Join-Path $checks 'HiddenChecksTest.java') 'x'
        { Invoke-StubCheckStage } | Should -Throw '*not empty*'
        $script:Launches.Count | Should -Be 0
    }

    It 'requires the ticket' {
        Remove-Item (Join-Path $script:Lab 'tasks\exercise') -Recurse -Force
        { Invoke-StubCheckStage } | Should -Throw '*ticket*'
    }
}

Describe 'Invoke-SolutionStage' {
    BeforeEach {
        $script:Lab = New-LabRoot
        $script:History = New-HistoryRepo -LabRoot $script:Lab
        Reset-StubState
        Write-TicketFile
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
        Mock Measure-Run {
            $ids = Get-IdsInSource (Join-Path $ChecksDir 'HiddenChecksTest.java')
            [pscustomobject]@{ HiddenPassed = $ids.Count; HiddenTotal = $ids.Count; ExistingTests = 'PASS'; ChangedCoverage = 90; Cost = 0.1 }
        }
        $null = Invoke-StubCheckStage
        $script:Launches.Clear()
        $script:RunnerCalls.Clear()
        $script:ChecksDir = Join-Path $script:Lab 'tasks\checks'
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'saves the solution as a patch against ex-start that includes new files and applies cleanly' {
        $patch = Invoke-StubSolutionStage

        $patch | Should -Be (Join-Path $script:Lab 'tasks\solution\solution.patch')
        (Get-Content $patch -Raw) | Should -Match 'Feature\.java'
        $fresh = Join-Path $script:Lab 'tasks\work\verify'
        New-StartClone -HistoryDir $script:History -Destination $fresh
        & git -C $fresh apply --check $patch
        $LASTEXITCODE | Should -Be 0
    }

    It 'gives the solution author the ticket only, in a fresh clone that holds no checks' {
        $null = Invoke-StubSolutionStage

        $first = $script:Launches[0]
        $first.Title | Should -Be 'tasks-s4-solution'
        $first.Prompt | Should -Match 'TICKET-GOAL-TEXT'
        $first.Prompt | Should -Not -Match 'HiddenChecksTest|REVEAL|check_|OLD-REVEAL-MARKER'
        $first.SeesChecks | Should -BeFalse
        $first.Tags | Should -Be 'ex-start'
        $first.Remotes | Should -BeNullOrEmpty
        $first.PromptFile | Should -BeLike (Join-Path $script:Lab 'tasks\prompts\*')
        $first.WorkDir | Should -Not -BeLike (Join-Path $script:Lab 'tasks\checks*')
    }

    It 'scores the solution with Measure-Run and saves the start score and the reports' {
        $null = Invoke-StubSolutionStage

        Should -Invoke Measure-Run -Times 1 -Exactly -ParameterFilter { $ChecksDir -eq $script:ChecksDir -and $ExportPath -like '*tasks-s4-solution.json' }
        $solutionDir = Join-Path $script:Lab 'tasks\solution'
        $score = Get-Content (Join-Path $solutionDir 'solution.score.json') -Raw | ConvertFrom-Json
        $score.HiddenPassed | Should -Be 16
        $start = Get-Content (Join-Path $solutionDir 'start-score.json') -Raw | ConvertFrom-Json
        $start.Passed | Should -Be 0
        $start.Total | Should -Be 16
        Test-Path (Join-Path $script:Lab 'tasks\work\s4-solution') | Should -BeFalse
    }

    It 'saves every check with its start-code outcome in start-score.json' {
        $null = Invoke-StubSolutionStage

        $start = Get-Content (Join-Path $script:Lab 'tasks\solution\start-score.json') -Raw | ConvertFrom-Json
        $start.Results | Should -HaveCount 16
        $start.Results[0].PSObject.Properties.Name | Should -Be @('Name', 'Passed')
        $start.Results[0].Name | Should -Be 'check_01'
        @($start.Results | Where-Object Passed) | Should -HaveCount 0
    }
    It 'audits the whole solution session against its clone' {
        $null = Invoke-StubSolutionStage
        Should -Invoke Test-RunIsolation -Times 1 -Exactly -ParameterFilter { $AllowedRoot -eq $script:Launches[0].WorkDir }
    }

    It 'feeds a failing check back as its real name and message only, in the same session' {
        $script:SolutionFailing = @('check_02')

        $null = Invoke-StubSolutionStage

        $script:Launches.Count | Should -Be 2
        $feedback = $script:Launches[1]
        $feedback.ContinueSessionId | Should -Be 'ses_tasks-s4-solution'
        $feedback.Title | Should -Be 'tasks-s4-solution'
        $feedback.Prompt | Should -Match 'stub check number 2 is enforced'
        $feedback.Prompt | Should -Match 'Expected status 409 but was 200'
        $feedback.Prompt | Should -Not -Match 'check_\d|@Test|MockMvc|void |REVEAL|HiddenChecksTest|stub check number 1 '
        (Get-Content (Join-Path $script:ChecksDir 'HiddenChecksTest.java') -Raw) | Should -Match 'check_02'
    }

    It 'drops checks that still fail after two feedback rounds and marks them in REVEAL.md' {
        $script:SolutionFailing = @('check_02')
        $script:FeedbackRepairs = $false

        $null = Invoke-StubSolutionStage

        @($script:Launches | Where-Object { $_.ContinueSessionId }).Count | Should -Be 2
        $source = [IO.File]::ReadAllText((Join-Path $script:ChecksDir 'HiddenChecksTest.java'))
        (Get-CheckIds -Source $source).Count | Should -Be 15
        $source | Should -Not -Match 'check_02'
        $reveal = [IO.File]::ReadAllText((Join-Path $script:ChecksDir 'REVEAL.md'))
        $reveal | Should -Match '(?m)^\| DROPPED check_02 \|'
        $reveal | Should -Match '(?m)^\| check_01 \|'
        $script:Launches.Where({ $_.Title -like '*checks*' }).Count | Should -Be 0
        $start = Get-Content (Join-Path $script:Lab 'tasks\solution\start-score.json') -Raw | ConvertFrom-Json
        $start.Total | Should -Be 15
    }

    It 'reruns the check author blind when fewer than 15 checks remain' {
        $script:SolutionFailing = @('check_01', 'check_02', 'check_03')
        $script:FeedbackRepairs = $false
        $script:CheckPlans.Enqueue(@{ Numbers = 1..20 })
        $script:SecondAuthorSolutionFailing = @()

        $patch = Invoke-StubSolutionStage

        $authorLaunches = @($script:Launches | Where-Object { $_.Title -like 'tasks-s4-checks*' })
        $authorLaunches.Count | Should -Be 1
        $authorLaunches[0].Title | Should -Be 'tasks-s4-checks-retry-1'
        $authorLaunches[0].ContinueSessionId | Should -BeNullOrEmpty
        $authorLaunches[0].Prompt | Should -Not -Match 'OLD-REVEAL-MARKER|stub check number'
        $authorLaunches[0].Tags | Should -Be 'ex-start'
        $authorLaunches[0].Listing | Should -Not -Contain 'REVEAL.md'

        $superseded = Join-Path $script:Lab 'tasks\checks-superseded-1'
        (Get-Content (Join-Path $superseded 'REVEAL.md') -Raw) | Should -Match 'OLD-REVEAL-MARKER-16'
        (Get-Content (Join-Path $script:ChecksDir 'REVEAL.md') -Raw) | Should -Match 'OLD-REVEAL-MARKER-20'
        # the solution is checked again against the new checks, which keep only the ids that fail on it
        (Get-CheckIds -Source ([IO.File]::ReadAllText((Join-Path $script:ChecksDir 'HiddenChecksTest.java')))).Count | Should -BeLessThan 20
        Test-Path $patch | Should -BeTrue
    }

    It 'stops when fewer than 15 checks remain after the blind rerun' {
        $script:SolutionFailing = @('check_01', 'check_02', 'check_03')
        $script:FeedbackRepairs = $false
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16 })

        { Invoke-StubSolutionStage } | Should -Throw '*after the blind rerun*'
        Test-Path (Join-Path $script:Lab 'tasks\solution\solution.patch') | Should -BeFalse
    }

    It 'sends a red build back to the same session with the Maven output' {
        $script:BuildResults = @($false, $true)

        $null = Invoke-StubSolutionStage

        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s4-solution'
        $script:Launches[1].Prompt | Should -Match 'MAVEN OUTPUT 1'
    }

    It 'stops when the build stays red' {
        $script:BuildResults = @($false)
        { Invoke-StubSolutionStage } | Should -Throw '*still red*'
        Test-Path (Join-Path $script:Lab 'tasks\solution\solution.patch') | Should -BeFalse
    }

    It 'stops when the checks do not compile against the solution' {
        $script:ChecksCompile = $false
        { Invoke-StubSolutionStage } | Should -Throw '*do not compile*'
    }

    It 'does not save anything when the isolation audit fails' {
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $false; Violations = @('read outside run folder: C:\secret') } }
        { Invoke-StubSolutionStage } | Should -Throw '*Isolation audit failed*'
        Test-Path (Join-Path $script:Lab 'tasks\solution\solution.patch') | Should -BeFalse
    }

    It 'stops when the solution does not pass every remaining check' {
        Mock Measure-Run { [pscustomobject]@{ HiddenPassed = 3; HiddenTotal = 16; ExistingTests = 'PASS' } }
        { Invoke-StubSolutionStage } | Should -Throw '*does not pass*'
        Test-Path (Join-Path $script:Lab 'tasks\solution\solution.patch') | Should -BeFalse
    }

    It 'refuses to overwrite an existing solution' {
        $solutionDir = Join-Path $script:Lab 'tasks\solution'
        New-Item -ItemType Directory -Path $solutionDir | Out-Null
        Set-Content (Join-Path $solutionDir 'solution.patch') 'x'
        { Invoke-StubSolutionStage } | Should -Throw '*already exists*'
        $script:Launches.Count | Should -Be 0
    }

    Context 'strict solution mode' {
        BeforeEach { $script:StrictSolution = $true }
        AfterEach { $script:StrictSolution = $false }

        It 'throws naming the failing check and leaves the checks untouched' {
            $script:SolutionFailing = @('check_03')
            $script:FeedbackRepairs = $false
            $before = (Get-FileHash (Join-Path $script:ChecksDir 'HiddenChecksTest.java')).Hash, (Get-FileHash (Join-Path $script:ChecksDir 'REVEAL.md')).Hash

            { Invoke-StubSolutionStage } | Should -Throw '*Solution fails checks: *check_03*'

            (Get-FileHash (Join-Path $script:ChecksDir 'HiddenChecksTest.java')).Hash | Should -Be $before[0]
            (Get-FileHash (Join-Path $script:ChecksDir 'REVEAL.md')).Hash | Should -Be $before[1]
            Test-Path (Join-Path $script:Lab 'tasks\solution\solution.patch') | Should -BeFalse
            @($script:Launches | Where-Object { $_.Title -like '*checks*' }).Count | Should -Be 0
        }

        It 'writes the patch and the score when every check passes' {
            $null = Invoke-StubSolutionStage

            Test-Path (Join-Path $script:Lab 'tasks\solution\solution.patch') | Should -BeTrue
            Test-Path (Join-Path $script:Lab 'tasks\solution\solution.score.json') | Should -BeTrue
        }
    }
}
