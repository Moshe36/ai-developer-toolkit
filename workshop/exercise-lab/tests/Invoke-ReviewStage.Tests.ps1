#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Use-Spike8Profile.ps1')

    function New-Lab {
        param([int]$CheckCount = 17)
        $lab = Join-Path ([IO.Path]::GetTempPath()) "rv-$([guid]::NewGuid().ToString('N'))"
        $history = Join-Path $lab 'tasks\history'
        New-Item -ItemType Directory -Path (Join-Path $history 'src\main\java') -Force | Out-Null
        Set-Content (Join-Path $history 'src\main\java\App.java') 'class App {}'
        Set-Content (Join-Path $history '.gitignore') 'target/'
        $identity = $script:GitIdentity
        & git -C $history init -q -b main
        & git -C $history @identity add -A
        & git -C $history @identity commit -q -m 'seed'
        & git -C $history tag ex-start

        $checks = Join-Path $lab 'tasks\checks'
        New-Item -ItemType Directory -Path $checks, (Join-Path $lab 'tasks\exercise') | Out-Null
        Set-Content (Join-Path $lab 'tasks\exercise\ticket.md') 'TICKET-BODY-TEXT' -NoNewline
        $methods = foreach ($n in 1..$CheckCount) {
            $id = 'check_{0:D2}' -f $n
            "`n    // Real name: rule $n holds`n    @Test`n    void $id() {`n        assertTrue(true);`n    }`n"
        }
        Set-Content (Join-Path $checks 'HiddenChecksTest.java') "package com.example.app;`n`nclass HiddenChecksTest {`n$($methods -join '')}`n" -NoNewline
        $rows = foreach ($n in 1..$CheckCount) { '| check_{0:D2} | rule {1} holds | GET /x | rule | path | ev | fair |' -f $n, $n }
        Set-Content (Join-Path $checks 'REVEAL.md') "REVEAL-MARKER`n`n| Check | Real name | Routes | Rule | Targets | Evidence | Why |`n|---|---|---|---|---|---|---|`n$($rows -join "`n")`n" -NoNewline
        Set-Content (Join-Path $checks 'package.txt') 'com.example.app' -NoNewline
        $lab
    }

    function Get-ChecksFingerprint {
        param([string]$Lab)
        (Get-ChildItem (Join-Path $Lab 'tasks\checks') -File | Sort-Object Name | ForEach-Object { "$($_.Name):$((Get-FileHash $_.FullName).Hash)" }) -join ';'
    }

    $script:Launches = [Collections.Generic.List[object]]::new()
    $script:ReviewBody = $null
    $script:StubLauncher = {
        param($WorkDir, $PromptFile, $Title, $ExportDir, $ContinueSessionId)
        $script:Launches.Add([pscustomobject]@{
                Title = $Title; WorkDir = $WorkDir; Prompt = [IO.File]::ReadAllText($PromptFile)
                CheckCopy = @(Get-ChildItem -LiteralPath $WorkDir -Recurse -Filter 'HiddenChecksTest.java' -File | ForEach-Object { $_.FullName.Substring($WorkDir.Length) })
                Tags = @(& git -C $WorkDir tag)
            })
        if ($null -ne $script:ReviewBody) { Set-Content (Join-Path $WorkDir 'review.md') $script:ReviewBody -NoNewline }
        $exportPath = Join-Path $ExportDir "$Title.json"
        New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
        @{ info = @{ cost = 0.2 }; messages = @(@{ type = 'user'; text = 'p' }) } | ConvertTo-Json -Depth 5 | Set-Content $exportPath
        [pscustomobject]@{ SessionId = "ses_$Title"; Cost = 0.2; Minutes = 1; ExportPath = $exportPath }
    }

    function New-ReviewBody {
        param([int]$Count = 17, [string[]]$Flagged = @(), [string[]]$Omit = @(), [string]$BadVerdictFor = '')
        $rows = foreach ($n in 1..$Count) {
            $id = 'check_{0:D2}' -f $n
            if ($id -in $Omit) { continue }
            $verdict = if ($id -in $Flagged) { 'flagged' } elseif ($id -eq $BadVerdictFor) { 'maybe' } else { 'fair' }
            "| $id | $verdict | reason $n |"
        }
        "| Check | Verdict | Reason |`n|---|---|---|`n$($rows -join "`n")`n"
    }

    function Invoke-StubReview { param([string]$Lab) Invoke-CheckReviewStage -Domain tasks -LabRoot $Lab -LauncherScript $script:StubLauncher }
}

Describe 'ConvertFrom-ReviewTable' {
    It 'maps each check to its verdict' {
        $v = ConvertFrom-ReviewTable -Text "| Check | Verdict | Reason |`n|---|---|---|`n| check_01 | fair | a |`n| ``check_02`` | Flagged | b |"
        $v.check_01 | Should -Be 'fair'
        $v.check_02 | Should -Be 'flagged'
    }
    It 'rejects an unknown verdict' {
        { ConvertFrom-ReviewTable -Text '| check_01 | maybe | a |' } | Should -Throw '*Review incomplete*'
    }
}

Describe 'Invoke-CheckReviewStage' {
    BeforeEach {
        $script:Launches.Clear()
        $script:Lab = New-Lab
        Mock Test-RunIsolation { [pscustomobject]@{ Passed = $true; Violations = @() } }
    }
    AfterEach { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

    It 'keeps all checks when all are fair and copies review.md' {
        $script:ReviewBody = New-ReviewBody
        $before = Get-ChecksFingerprint $script:Lab
        $null = Invoke-StubReview $script:Lab
        $checks = Join-Path $script:Lab 'tasks\checks'
        (Get-Content (Join-Path $checks 'review.md') -Raw) | Should -Be $script:ReviewBody
        (Get-ChildItem $checks -File | Where-Object Name -ne 'review.md' | Sort-Object Name | ForEach-Object { "$($_.Name):$((Get-FileHash $_.FullName).Hash)" }) -join ';' | Should -Be $before
    }

    It 'gives the reviewer the checks and reveal but no solution, in a clean clone' {
        $script:ReviewBody = New-ReviewBody
        $null = Invoke-StubReview $script:Lab
        $launch = $script:Launches[0]
        $launch.Title | Should -Be 'tasks-s4-review'
        $launch.CheckCopy | Should -Be @('\src\test\java\com\example\app\HiddenChecksTest.java')
        $launch.Prompt | Should -Match 'TICKET-BODY-TEXT'
        $launch.Prompt | Should -Match 'REVEAL-MARKER'
        $launch.Tags | Should -Be 'ex-start'
        Test-Path $launch.WorkDir | Should -BeFalse
    }

    It 'drops flagged checks and marks their REVEAL rows' {
        $script:ReviewBody = New-ReviewBody -Flagged 'check_03', 'check_10'
        $null = Invoke-StubReview $script:Lab
        $checks = Join-Path $script:Lab 'tasks\checks'
        $ids = Get-CheckIds -Source ([IO.File]::ReadAllText((Join-Path $checks 'HiddenChecksTest.java')))
        $ids.Count | Should -Be 15
        $ids | Should -Not -Contain 'check_03'
        $ids | Should -Not -Contain 'check_10'
        $reveal = Get-Content (Join-Path $checks 'REVEAL.md') -Raw
        $reveal | Should -Match '(?m)^\| DROPPED \(review\) check_03 '
        $reveal | Should -Match '(?m)^\| DROPPED \(review\) check_10 '
        $reveal | Should -Match '(?m)^\| check_04 '
        Test-Path (Join-Path $checks 'review.md') | Should -BeTrue
    }

    It 'throws and changes nothing when a row is missing' {
        $script:ReviewBody = New-ReviewBody -Omit 'check_05'
        $before = Get-ChecksFingerprint $script:Lab
        { Invoke-StubReview $script:Lab } | Should -Throw '*Review incomplete*'
        Get-ChecksFingerprint $script:Lab | Should -Be $before
    }

    It 'throws and changes nothing on an unknown verdict' {
        $script:ReviewBody = New-ReviewBody -BadVerdictFor 'check_02' -Flagged 'check_01'
        $before = Get-ChecksFingerprint $script:Lab
        { Invoke-StubReview $script:Lab } | Should -Throw '*Review incomplete*'
        Get-ChecksFingerprint $script:Lab | Should -Be $before
    }

    It 'throws and changes nothing when fewer than 15 checks would remain' {
        $script:ReviewBody = New-ReviewBody -Flagged 'check_01', 'check_02', 'check_03'
        $before = Get-ChecksFingerprint $script:Lab
        { Invoke-StubReview $script:Lab } | Should -Throw '*Too few checks after review*'
        Get-ChecksFingerprint $script:Lab | Should -Be $before
    }

    It 'throws and changes nothing when every check is flagged' {
        $script:ReviewBody = New-ReviewBody -Flagged (1..17 | ForEach-Object { 'check_{0:D2}' -f $_ })
        $before = Get-ChecksFingerprint $script:Lab
        { Invoke-StubReview $script:Lab } | Should -Throw '*Too few checks after review*'
        Get-ChecksFingerprint $script:Lab | Should -Be $before
    }

    It 'is refused when review.md already exists' {
        Set-Content (Join-Path $script:Lab 'tasks\checks\review.md') 'old'
        { Invoke-StubReview $script:Lab } | Should -Throw '*already exists*'
        $script:Launches.Count | Should -Be 0
    }

    It 'fails when the reviewer writes no review.md' {
        $script:ReviewBody = $null
        { Invoke-StubReview $script:Lab } | Should -Throw '*Review incomplete*'
    }
}
