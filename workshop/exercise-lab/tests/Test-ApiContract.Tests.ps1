#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')

    function New-FixtureProject {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "contract-fixture-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path "$dir\work\src\main\java\demo", "$dir\work\src\test\java\demo", "$dir\suite\src\test\java\demo" | Out-Null
        $pom = @'
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
<groupId>demo</groupId><artifactId>demo</artifactId><version>1</version>
<properties><maven.compiler.release>21</maven.compiler.release><project.build.sourceEncoding>UTF-8</project.build.sourceEncoding></properties>
<dependencies><dependency><groupId>org.junit.jupiter</groupId><artifactId>junit-jupiter</artifactId><version>5.12.2</version><scope>test</scope></dependency></dependencies>
<build><plugins><plugin><artifactId>maven-surefire-plugin</artifactId><version>3.5.6</version></plugin></plugins></build></project>
'@
        Set-Content "$dir\work\pom.xml" $pom
        Set-Content "$dir\work\src\main\java\demo\Greeter.java" 'package demo; public class Greeter { public String greet() { return "hi"; } }'
        Set-Content "$dir\work\src\test\java\demo\OwnTest.java" 'package demo; import org.junit.jupiter.api.Test; class OwnTest { @Test void failsOnPurpose() { org.junit.jupiter.api.Assertions.fail("own test must not run"); } }'
        Set-Content "$dir\suite\src\test\java\demo\ApiTest.java" 'package demo; import org.junit.jupiter.api.Test; import static org.junit.jupiter.api.Assertions.assertEquals; class ApiTest { @Test void createsTask() { assertEquals("hello", new Greeter().greet()); } @Test void listsTasks() { assertEquals("hi", new Greeter().greet()); } }'
        $dir
    }
}

Describe 'Get-ContractSuiteDir' {
    It 'points at the revision folder under the domain contracts' {
        Get-ContractSuiteDir -LabRoot 'C:\lab' -Domain tasks -Revision T03 | Should -Be 'C:\lab\tasks\contracts\T03'
    }
}

Describe 'Write-ContractFixPrompt' {
    It 'names the failed tests and keeps at most 200 output lines' {
        $path = Join-Path ([IO.Path]::GetTempPath()) "fix-$([guid]::NewGuid().ToString('N')).md"
        $output = (1..500 | ForEach-Object { "line $_" }) -join "`n"
        Write-ContractFixPrompt -Path $path -Result ([pscustomobject]@{ Passed = $false; Output = $output; FailedTests = @('ApiTest.createsTask') })
        $text = [IO.File]::ReadAllText($path)
        Remove-Item $path
        $text | Should -Match 'The agreed API contract tests fail\. The API must stay exactly as agreed\.'
        $text | Should -Match 'ApiTest\.createsTask'
        $text | Should -Match 'line 500'
        $text | Should -Not -Match 'line 300\b'
    }
}

Describe 'Test-ApiContract' -Tag 'Slow' {
    BeforeAll {
        $script:Fixture = New-FixtureProject
        $script:Result = Test-ApiContract -WorkDir "$($script:Fixture)\work" -SuiteDir "$($script:Fixture)\suite"
    }
    AfterAll { Remove-Item $script:Fixture -Recurse -Force -ErrorAction SilentlyContinue }

    It 'fails and names the failing contract test' {
        $script:Result.Passed | Should -BeFalse
        $script:Result.FailedTests | Should -Contain 'ApiTest.createsTask'
        $script:Result.FailedTests | Should -Not -Contain 'ApiTest.listsTasks'
    }
    It 'ignores the work dir own tests' {
        $script:Result.FailedTests | Should -Not -Contain 'OwnTest.failsOnPurpose'
    }
    It 'leaves the work dir untouched and removes the scratch folder' {
        Test-Path "$($script:Fixture)\work\target" | Should -BeFalse
        $tempRoot = Join-Path ([IO.Path]::GetTempPath()) 'opencode'
        @(Get-ChildItem $tempRoot -Directory -Filter 'contract-*' -ErrorAction SilentlyContinue).Count | Should -Be 0
    }
}
