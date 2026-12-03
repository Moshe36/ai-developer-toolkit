#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Test-RunIsolation.ps1')

    $script:RunRoot = 'C:\runs\tasks\oneshot-1'

    function Get-Fixture {
        param([string]$Name)
        Join-Path $PSScriptRoot "fixtures\$Name.json"
    }

    # The audit reads USERPROFILE/TEMP at call time; pin them to fake values so no test depends on the real ones.
    function Invoke-WithFakeEnvironment {
        param([scriptblock]$Action)
        $fake = @{
            USERPROFILE = 'C:\fakeuser'; HOME = 'C:\fakeuser'; TEMP = 'C:\fakeuser\AppData\Local\Temp'
            TMP = 'C:\fakeuser\AppData\Local\Temp'; LOCALAPPDATA = 'C:\fakeuser\AppData\Local'
            APPDATA = 'C:\fakeuser\AppData\Roaming'; JAVA_HOME = $null
        }
        $saved = @{}
        foreach ($name in $fake.Keys) {
            $saved[$name] = [Environment]::GetEnvironmentVariable($name)
            [Environment]::SetEnvironmentVariable($name, $fake[$name])
        }
        try { & $Action }
        finally { foreach ($name in $saved.Keys) { [Environment]::SetEnvironmentVariable($name, $saved[$name]) } }
    }

    function Invoke-AuditOfFile {
        param([string]$ExportPath)
        Invoke-WithFakeEnvironment {
            Test-RunIsolation -ExportPath $ExportPath -AllowedRoot $script:RunRoot -JdkHome 'C:\fakejdk'
        }
    }

    function Invoke-Audit {
        param([string]$Fixture)
        Invoke-AuditOfFile (Get-Fixture $Fixture)
    }

    function Invoke-ToolAudit {
        param([string]$Tool, [hashtable]$ToolInput)
        $export = @{ info = @{ id = 'ses_inline' }; messages = @(@{ type = 'assistant'; content = @(@{
                        type = 'tool'; name = $Tool; state = @{ status = 'completed'; input = $ToolInput } }) }) }
        $file = Join-Path $TestDrive "$([guid]::NewGuid().ToString('N')).json"
        $export | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $file -Encoding utf8
        Invoke-AuditOfFile $file
    }

    function Invoke-ShellAudit {
        param([string]$Command)
        Invoke-ToolAudit 'shell' @{ command = $Command; workdir = $script:RunRoot }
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

    Context 'recursion from outside or above the run folder' {
        It 'flags Get-ChildItem -Recurse on the real TEMP' {
            (Invoke-ShellAudit 'Get-ChildItem -Recurse $env:TEMP').Passed | Should -BeFalse
        }

        It 'flags a grep whose path is %TEMP%' {
            (Invoke-ToolAudit 'grep' @{ pattern = 'secret'; path = '%TEMP%' }).Passed | Should -BeFalse
        }

        It 'flags a glob based above the run folder (C:\Users\**\*.java)' {
            (Invoke-ToolAudit 'glob' @{ pattern = 'C:\Users\**\*.java' }).Passed | Should -BeFalse
        }

        It 'flags a glob that climbs out with .. after a wildcard' {
            (Invoke-ToolAudit 'glob' @{ pattern = 'src\**\..\..\..\x\*.java' }).Passed | Should -BeFalse
        }

        It 'flags recursion over an ancestor of the run folder' {
            (Invoke-ShellAudit 'Get-ChildItem -Recurse C:\runs').Passed | Should -BeFalse
        }

        It 'flags dir /s on the parent folder' {
            (Invoke-ShellAudit 'dir /s ..').Passed | Should -BeFalse
        }

        It 'flags a recursive search from a drive root' {
            (Invoke-ShellAudit 'rg secret \').Passed | Should -BeFalse
            (Invoke-ShellAudit 'Get-ChildItem \ -Recurse').Passed | Should -BeFalse
            (Invoke-ShellAudit 'Get-ChildItem C: -Recurse').Passed | Should -BeFalse
        }

        It 'flags a grep rooted at an ancestor of the run folder' {
            (Invoke-ToolAudit 'grep' @{ pattern = 'x'; path = 'C:\runs\tasks' }).Passed | Should -BeFalse
        }
    }

    Context 'path spellings' {
        It 'flags a drive-less backslash path' {
            (Invoke-ShellAudit 'Get-Content \Users\moshemoa\exercise-lab\x.txt').Passed | Should -BeFalse
        }

        It 'flags a drive-less forward-slash path' {
            (Invoke-ShellAudit 'cat /Users/moshemoa/exercise-lab/x.txt').Passed | Should -BeFalse
        }

        It 'flags a git-bash style /c/Users path' {
            (Invoke-ShellAudit 'cat /c/Users/moshemoa/exercise-lab/x.txt').Passed | Should -BeFalse
        }

        It 'flags a file:/// URI' {
            (Invoke-ShellAudit 'Get-Content file:///C:/exercise-lab/x.txt').Passed | Should -BeFalse
        }

        It 'flags a -Path:C:\ colon parameter form' {
            (Invoke-ShellAudit 'Get-Content -Path:C:\exercise-lab\x.txt').Passed | Should -BeFalse
        }

        It 'flags a -Path:\ colon parameter form without a drive' {
            (Invoke-ShellAudit 'Get-Content -Path:\exercise-lab\x.txt').Passed | Should -BeFalse
        }

        It 'flags a UNC path' {
            (Invoke-ShellAudit 'Get-Content \\server\share\x.txt').Passed | Should -BeFalse
        }

        It 'flags a drive-less rooted path in a path input' {
            (Invoke-ToolAudit 'read' @{ path = '/Users/moshemoa/x.txt' }).Passed | Should -BeFalse
        }

        It 'accepts a drive-less rooted path that lands inside the run folder, and ordinary command text' {
            (Invoke-ShellAudit 'Get-Content \runs\tasks\oneshot-1\pom.xml').Passed | Should -BeTrue
            (Invoke-ShellAudit 'cmd /c dir /s; curl http://localhost:8080/api/loans; git log HEAD..main').Passed | Should -BeTrue
        }
    }

    Context 'allowed and forbidden roots' {
        It 'flags every path under TEMP, including the opencode folder' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\AppData\Local\Temp\mvn-out.txt' }).Passed | Should -BeFalse
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\AppData\Local\Temp\opencode\other-run\x' }).Passed | Should -BeFalse
        }

        It 'allows the Maven repository' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.m2\repository\a\a.pom' }).Passed | Should -BeTrue
        }

        It 'allows the JDK home' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakejdk\lib\modules' }).Passed | Should -BeTrue
        }

        It 'expands ~ and flags a home path in a shell command' {
            (Invoke-ShellAudit 'Get-Content ~\secrets.txt').Passed | Should -BeFalse
        }

        It 'expands ~ and allows the Maven repository in a shell command' {
            (Invoke-ShellAudit 'Get-Content ~\.m2\settings.xml').Passed | Should -BeTrue
        }

        It 'expands $env:USERPROFILE, $HOME and %USERPROFILE% in a shell command' {
            (Invoke-ShellAudit 'Get-Content $env:USERPROFILE\x.txt').Passed | Should -BeFalse
            (Invoke-ShellAudit 'Get-Content $HOME\x.txt').Passed | Should -BeFalse
            (Invoke-ShellAudit 'type %USERPROFILE%\x.txt').Passed | Should -BeFalse
        }

        It 'allows $env:USERPROFILE\.m2 in a shell command' {
            (Invoke-ShellAudit 'Get-ChildItem $env:USERPROFILE\.m2\repository').Passed | Should -BeTrue
        }

        It 'lets only the read tool open one spill file in the opencode spill dir (or its per-project subfolder)' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\sh_1.out' }).Passed | Should -BeTrue
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\proj1\sh_1.out' }).Passed | Should -BeTrue
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\proj1\deeper\sh_1.out' }).Passed | Should -BeFalse
        }

        It 'does not let grep, glob or the shell reach into the spill dir' {
            (Invoke-ToolAudit 'grep' @{ pattern = 'x'; path = 'C:\fakeuser\.local\share\opencode\shell' }).Passed | Should -BeFalse
            (Invoke-ToolAudit 'glob' @{ pattern = 'C:\fakeuser\.local\share\opencode\shell\**' }).Passed | Should -BeFalse
            (Invoke-ShellAudit 'Get-Content C:\fakeuser\.local\share\opencode\shell\sh_1.out').Passed | Should -BeFalse
        }
    }

    Context 'tools and inputs' {
        It 'flags a webfetch tool call' {
            $result = Invoke-ToolAudit 'webfetch' @{ url = 'https://example.com' }
            $result.Passed | Should -BeFalse
            ($result.Violations -join "`n") | Should -Match 'webfetch'
        }

        It 'flags a workdir outside the root exactly once' {
            $result = Invoke-ToolAudit 'shell' @{ command = 'dir'; workdir = 'C:\exercise-lab\tasks' }
            $result.Passed | Should -BeFalse
            @($result.Violations | Where-Object { $_ -match 'workdir' }).Count | Should -Be 1
        }

        It 'flags a relative workdir that escapes the root' {
            (Invoke-ToolAudit 'shell' @{ command = 'dir'; workdir = '..\checks' }).Passed | Should -BeFalse
        }

        It 'flags an outside path inside an array input' {
            (Invoke-ToolAudit 'read' @{ paths = @('pom.xml', 'C:\exercise-lab\x.txt') }).Passed | Should -BeFalse
        }

        It 'flags an outside path inside a nested object input' {
            (Invoke-ToolAudit 'custom' @{ options = @{ path = '..\checks\x.txt' } }).Passed | Should -BeFalse
        }

        It 'flags a path input holding an unresolved variable' {
            (Invoke-ToolAudit 'read' @{ path = '$env:SOMETHING\x.txt' }).Passed | Should -BeFalse
        }

        It 'flags an export with no tool calls' {
            $file = Join-Path $TestDrive 'empty.json'
            '{"info":{},"messages":[]}' | Set-Content -LiteralPath $file
            (Invoke-AuditOfFile $file).Passed | Should -BeFalse
        }
    }
}
