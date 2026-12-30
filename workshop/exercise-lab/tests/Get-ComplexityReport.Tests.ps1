#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    $env:GIT_CONFIG_COUNT = '2'
    $env:GIT_CONFIG_KEY_0 = 'maintenance.auto'; $env:GIT_CONFIG_VALUE_0 = 'false'
    $env:GIT_CONFIG_KEY_1 = 'gc.auto'; $env:GIT_CONFIG_VALUE_1 = '0'
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')
    . (Join-Path $PSScriptRoot '..\Get-ComplexityReport.ps1')

    function Write-Java {
        param([string]$Repo, [string]$Name, [string]$Text)
        $dir = Join-Path $Repo 'src\main\java\com\x\sub'
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
        Set-Content (Join-Path $dir "$Name.java") $Text
    }

    $script:Repo = Join-Path ([IO.Path]::GetTempPath()) "complexity-$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Path (Join-Path $script:Repo 'src\test\java') -Force | Out-Null
    Write-Java $script:Repo 'Greeter' "package com.x.sub;`npublic interface Greeter { String greet(); }"
    Write-Java $script:Repo 'Closer' "package com.x.sub;`npublic interface Closer { void close(); }"
    Write-Java $script:Repo 'Polite' "package com.x.sub;`npublic class Polite implements Greeter<String> { }"
    Write-Java $script:Repo 'Loud' "package com.x.sub;`npublic class Loud implements Closer, java.io.Serializable { }"
    Write-Java $script:Repo 'Quiet' "package com.x.sub;`npublic class Quiet implements Closer { }"
    Write-Java $script:Repo 'Base' "package com.x;`npublic abstract class Base { }"
    Write-Java $script:Repo 'Audit' "package com.x;`n@Aspect`npublic class Audit { }"
    Write-Java $script:Repo 'Listeners' "package com.x;`npublic class Listeners {`n @EventListener void a(Object e) {}`n @EventListener void b(Object e) {}`n}"
    Write-Java $script:Repo 'Marker' "package com.x;`npublic @interface Marker { }"
    Set-Content (Join-Path $script:Repo 'src\test\java\ATest.java') "class ATest {`n @Test void one() {}`n @Test void two() {}`n}"
    $id = $script:GitIdentity
    & git -C $script:Repo init -q -b main
    & git -C $script:Repo @id add -A
    & git -C $script:Repo @id commit -q -m 'Initial seed'
    & git -C $script:Repo tag seed
    & git -C $script:Repo @id switch -q -c feature/x
    Set-Content (Join-Path $script:Repo 'note.txt') 'x'
    & git -C $script:Repo @id add -A
    & git -C $script:Repo @id commit -q -m 'On branch'
    & git -C $script:Repo @id switch -q main
    & git -C $script:Repo @id merge -q --no-ff feature/x -m 'Merge branch feature/x'
    $script:Report = Get-ComplexityReport -Repo $script:Repo `
        -BuildRunner { param($WorkDir) [pscustomobject]@{ Passed = $true; Output = '' } } `
        -QualityRunner { param($SourceDirectory) [pscustomobject]@{ CpdBlocks = 4; PmdViolations = 7 } }
}

AfterAll { Remove-Item $script:Repo -Recurse -Force -ErrorAction SilentlyContinue }

Describe 'Get-ComplexityReport' {
    It 'counts single-implementation interfaces, aspects and event listeners' {
        $script:Report.Interfaces | Should -Be 2
        $script:Report.SingleImplInterfaces | Should -Be 1
        $script:Report.Aspects | Should -Be 1
        $script:Report.EventListeners | Should -Be 2
    }

    It 'counts the other structure metrics' {
        $script:Report.MainFiles | Should -Be 9
        $script:Report.AbstractClasses | Should -Be 1
        $script:Report.CustomAnnotations | Should -Be 1
        $script:Report.Packages | Should -Be 2
        $script:Report.MainLines | Should -BeGreaterThan 9
    }

    It 'takes tests, quality and build results from the runners' {
        $script:Report.TestMethods | Should -Be 2
        $script:Report.TestsPass | Should -BeTrue
        $script:Report.CpdBlocks | Should -Be 4
        $script:Report.PmdViolations | Should -Be 7
    }

    It 'counts commits since the seed and merges' {
        $script:Report.Merges | Should -Be 1
        $script:Report.Commits | Should -Be 2
    }
}

Describe 'Compare-ComplexityReports' {
    It 'renders one row per metric with both values and the difference' {
        $six = [pscustomobject]@{ MainFiles = 40; Interfaces = 3 }
        $seven = [pscustomobject]@{ MainFiles = 100; Interfaces = 3 }

        $markdown = Compare-ComplexityReports -Spike6 $six -Spike7 $seven

        $markdown | Should -Match '(?m)^\| Metric \| Spike 6 \| Spike 7 \| Change \|$'
        $markdown | Should -Match '(?m)^\| MainFiles \| 40 \| 100 \| \+60 \|$'
        $markdown | Should -Match '(?m)^\| Interfaces \| 3 \| 3 \| 0 \|$'
    }
}
