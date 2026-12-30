#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    $env:GIT_CONFIG_COUNT = '2'
    $env:GIT_CONFIG_KEY_0 = 'maintenance.auto'; $env:GIT_CONFIG_VALUE_0 = 'false'
    $env:GIT_CONFIG_KEY_1 = 'gc.auto'; $env:GIT_CONFIG_VALUE_1 = '0'
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')
    . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
    . (Join-Path $PSScriptRoot '..\Export-ExerciseFolder.ps1')

    function New-FixtureRepo {
        param([string]$Path, [string[]]$Tags)
        New-Item -ItemType Directory -Path (Join-Path $Path 'src') -Force | Out-Null
        $id = $script:GitIdentity
        & git -C $Path init -q -b main
        Set-Content (Join-Path $Path 'README.md') 'readme'
        Set-Content (Join-Path $Path 'pom.xml') '<project/>'
        Set-Content (Join-Path $Path 'src\A.java') 'class A {}'
        & git -C $Path @id add -A
        & git -C $Path @id commit -q -m 'Initial seed'
        foreach ($tag in $Tags) { & git -C $Path tag $tag }
    }

    $script:Lab = Join-Path ([IO.Path]::GetTempPath()) "export-lab-$([guid]::NewGuid().ToString('N'))"
    $domain = Join-Path $script:Lab 'tasks'
    New-FixtureRepo -Path (Join-Path $domain 'seed') -Tags 'seed'
    New-FixtureRepo -Path (Join-Path $domain 'history') -Tags 'seed', 'history-12', 'ex-start'
    New-Item -ItemType Directory -Path (Join-Path $domain 'exercise'), (Join-Path $domain 'checks'), (Join-Path $domain 'solution'), (Join-Path $domain 'roadmap') -Force | Out-Null
    Set-Content (Join-Path $domain 'exercise\ticket.md') 'TICKET'
    Set-Content (Join-Path $domain 'checks\HiddenChecksTest.java') 'CHECKS'
    Set-Content (Join-Path $domain 'solution\solution.patch') 'PATCH'
    Set-Content (Join-Path $domain 'roadmap\tickets.md') 'ROADMAP'
    Set-Content (Join-Path $domain 'roadmap\tickets-2.md') 'ROADMAP2'
    Set-Content (Join-Path $domain 'history-report.json') '{}'
    Set-Content (Join-Path $domain 'history-units.json') '[]'
    $script:Verifier = Join-Path $script:Lab 'verifier'
    & git init -q $script:Verifier
    $script:Destination = Join-Path $script:Lab 'out\tasks'
    $script:Stubs = @{ BuildRunner = { param($WorkDir) [pscustomobject]@{ Passed = $true; Output = '' } }; QualityRunner = { param($SourceDirectory) [pscustomobject]@{ CpdBlocks = 0; PmdViolations = 0 } } }
    Export-ExerciseFolder -Domain tasks -LabRoot $script:Lab -Destination $script:Destination @script:Stubs
}

AfterAll { Remove-Item $script:Lab -Recurse -Force -ErrorAction SilentlyContinue }

Describe 'Export-ExerciseFolder' {
    It 'writes the participant and facilitator files' {
        foreach ($relative in 'history.bundle', 'ticket.md', 'app\README.md', 'app\pom.xml', 'app\src\A.java',
            'facilitator\checks\HiddenChecksTest.java', 'facilitator\solution\solution.patch', 'facilitator\roadmap\tickets.md',
            'facilitator\roadmap\tickets-2.md', 'facilitator\timeline.json', 'facilitator\seed.bundle',
            'facilitator\history-report.json', 'facilitator\history-units.json', 'facilitator\complexity-report.json') {
            Test-Path (Join-Path $script:Destination $relative) | Should -BeTrue -Because $relative
        }
        (Get-Content (Join-Path $script:Destination 'ticket.md') -Raw).Trim() | Should -Be 'TICKET'
    }

    It 'gives the participant an app folder without git data' {
        Test-Path (Join-Path $script:Destination 'app\.git') | Should -BeFalse
    }

    It 'leaves build output out of the app folder' {
        $destination = Join-Path $script:Lab 'out-build'
        $reportFile = Join-Path $script:Lab 'tasks\complexity-report.json'
        Remove-Item $reportFile -ErrorAction SilentlyContinue
        $buildingStubs = @{
            BuildRunner = { param($WorkDir) foreach ($dir in 'target', '.tmp') { New-Item -ItemType Directory -Path (Join-Path $WorkDir "$dir\classes") -Force | Out-Null; Set-Content (Join-Path $WorkDir "$dir\classes\A.class") 'x' }; [pscustomobject]@{ Passed = $true; Output = '' } }
            QualityRunner = $script:Stubs.QualityRunner
        }
        Export-ExerciseFolder -Domain tasks -LabRoot $script:Lab -Destination $destination @buildingStubs
        Test-Path (Join-Path $destination 'app\target') | Should -BeFalse
        Test-Path (Join-Path $destination 'app\.tmp') | Should -BeFalse
        Test-Path (Join-Path $destination 'app\src\A.java') | Should -BeTrue
    }

    It 'bundles all refs and the bundle verifies' {
        $bundle = Join-Path $script:Destination 'history.bundle'
        & git -C $script:Verifier bundle verify $bundle 2>&1 | Out-Null
        $LASTEXITCODE | Should -Be 0
        $heads = (& git bundle list-heads $bundle) -join "`n"
        $heads | Should -Match 'refs/tags/ex-start'
        $heads | Should -Match 'refs/tags/history-12'
        $heads | Should -Match 'refs/tags/seed'
    }

    It 'bundles the seed repo and the bundle verifies' {
        & git -C $script:Verifier bundle verify (Join-Path $script:Destination 'facilitator\seed.bundle') 2>&1 | Out-Null
        $LASTEXITCODE | Should -Be 0
    }

    It 'computes the complexity report of the start repo' {
        $report = Get-Content (Join-Path $script:Destination 'facilitator\complexity-report.json') -Raw | ConvertFrom-Json
        $report.Commits | Should -Be 1
    }

    It 'throws when a required artifact is missing' {
        Remove-Item (Join-Path $script:Lab 'tasks\roadmap') -Recurse -Force
        { Export-ExerciseFolder -Domain tasks -LabRoot $script:Lab -Destination (Join-Path $script:Lab 'out2') @script:Stubs } | Should -Throw '*Missing required artifact*roadmap*'
    }
}

