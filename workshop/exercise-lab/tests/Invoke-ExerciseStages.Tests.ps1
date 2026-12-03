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
        Set-Content (Join-Path $history 'docs\api.md') 'START API TEXT'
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
        param([int[]]$Numbers, [string]$Package = $script:CheckPackage)
        $methods = foreach ($number in $Numbers) {
            $id = 'check_{0:D2}' -f $number
            @"

    // Real name: stub check number $number is enforced
    @Test
    void $id() throws Exception {
        String braces = "{ \"open\": \"}\" "; // a { in a comment
        /* and } in a block comment */
        assertTrue(true, "Expected the rule number $number to hold");
    }
"@
        }
        "package $Package;`n`nclass HiddenChecksTest {`n$($methods -join "`n")`n}`n"
    }

    function New-RevealText {
        param([int[]]$Numbers)
        $rows = foreach ($number in $Numbers) { '| check_{0:D2} | stub check number {1} is enforced | path P{1} | fair because {1} |' -f $number, $number }
        "OLD-REVEAL-MARKER-$($Numbers.Count)`n`n| Check | Real name | Targets | Why it is fair |`n|---|---|---|---|`n$($rows -join "`n")`n"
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
            Set-Content (Join-Path $testDirectory 'HiddenChecksTest.java') (New-CheckSource -Numbers $plan.Numbers) -NoNewline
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
        $script:TicketPlans = @("# Stub feature`n`nGoal: do a thing.`n`n- Rule one")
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

    function Write-TicketFile {
        $exerciseDir = Join-Path $script:Lab 'tasks\exercise'
        New-Item -ItemType Directory -Path $exerciseDir -Force | Out-Null
        Set-Content (Join-Path $exerciseDir 'ticket.md') "# Stub feature`n`nGoal: TICKET-GOAL-TEXT.`n`n- Rule TICKET-RULE-TEXT"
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
        $prompt = Get-CheckAuthorPrompt -TicketText 'TICKET'
        (& $normalize $prompt).Contains((& $normalize $section)) | Should -BeTrue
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
        $script:TicketPlans = @("No heading here`n`nJust text", "# Fixed title`n`nGoal.")

        $ticket = Invoke-StubTicketStage

        (Get-Content $ticket -Raw) | Should -Match '# Fixed title'
        $script:Launches.Count | Should -Be 2
        $script:Launches[1].ContinueSessionId | Should -Be 'ses_tasks-s3-ticket'
        $script:Launches[1].Title | Should -Be $script:Launches[0].Title
        $script:Launches[1].Prompt | Should -Match 'heading'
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
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16; TouchMain = $true })
        $script:CheckPlans.Enqueue(@{ Numbers = 1..16 })

        # the stub rewrites the main file only when TouchMain is set; the second plan leaves it as the first run changed it
        { Invoke-StubCheckStage } | Should -Throw '*still invalid*'
        $script:Launches[1].Prompt | Should -Match 'src/main/java/App\.java'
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
}
