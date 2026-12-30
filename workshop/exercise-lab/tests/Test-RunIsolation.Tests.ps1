#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Test-RunIsolation.ps1')

    $script:RunRoot = 'C:\runs\tasks\oneshot-1'
    $script:Spike6ExportsRoot = 'C:\Users\moshemoa\exercise-lab\exports'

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
        param([string]$Tool, [hashtable]$ToolInput, [switch]$Errored, [string]$EarlierOutput)
        $toolPart = @{ type = 'tool'; name = $Tool; state = @{ status = 'completed'; input = $ToolInput } }
        if ($Errored) {
            $toolPart.executed = $false
            $toolPart.state.status = 'error'
            $toolPart.state.error = @{ type = 'tool.execution'; message = 'File not found' }
        }
        $parts = @($toolPart)
        if ($EarlierOutput) {
            $earlierPart = @{ type = 'tool'; name = 'shell'; state = @{ status = 'completed'; input = @{ command = 'mvn test'; workdir = $script:RunRoot }; content = $EarlierOutput } }
            $parts = @($earlierPart, $toolPart)
        }
        $export = @{ info = @{ id = 'ses_inline' }; messages = @(@{ type = 'assistant'; content = $parts }) }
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
            $seen = 'full output saved to C:\fakeuser\.local\share\opencode\shell\sh_1.out'
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\sh_1.out' } -EarlierOutput $seen).Passed | Should -BeTrue
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\proj1\sh_1.out' } -EarlierOutput $seen).Passed | Should -BeTrue
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\proj1\deeper\sh_1.out' } -EarlierOutput $seen).Passed | Should -BeFalse
        }

        It 'flags a read of a spill file whose id never appeared in an earlier tool output' {
            $result = Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\shell\sh_9.out' } -EarlierOutput 'full output saved to C:\fakeuser\.local\share\opencode\shell\sh_1.out'
            $result.Passed | Should -BeFalse
            ($result.Violations -join "`n") | Should -Match 'sh_9\.out'
        }

        It 'flags a read of a spill file when no tool output came before it' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\fakeuser\.local\share\opencode\tool-output\tool_abc' }).Passed | Should -BeFalse
        }

        It 'flags a spill file read that comes before the output naming it' {
            $export = @{ messages = @(@{ type = 'assistant'; content = @(
                        @{ type = 'tool'; name = 'read'; state = @{ status = 'completed'; input = @{ path = 'C:\fakeuser\.local\share\opencode\shell\sh_5.out' } } }
                        @{ type = 'tool'; name = 'shell'; state = @{ status = 'completed'; input = @{ command = 'dir'; workdir = $script:RunRoot }; content = 'saved to C:\fakeuser\.local\share\opencode\shell\sh_5.out' } }
                    ) }) }
            $file = Join-Path $TestDrive 'spill-order.json'
            $export | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $file -Encoding utf8
            (Invoke-AuditOfFile $file).Passed | Should -BeFalse
        }

        It 'does not let grep, glob or the shell reach into the spill dir' {
            (Invoke-ToolAudit 'grep' @{ pattern = 'x'; path = 'C:\fakeuser\.local\share\opencode\shell' }).Passed | Should -BeFalse
            (Invoke-ToolAudit 'glob' @{ pattern = 'C:\fakeuser\.local\share\opencode\shell\**' }).Passed | Should -BeFalse
            (Invoke-ShellAudit 'Get-Content C:\fakeuser\.local\share\opencode\shell\sh_1.out').Passed | Should -BeFalse
        }
    }

    Context 'tool allowlist' {
        It 'allows <Tool>' -ForEach @(
            @{ Tool = 'read' }, @{ Tool = 'glob' }, @{ Tool = 'grep' }, @{ Tool = 'edit' }, @{ Tool = 'write' }, @{ Tool = 'shell' }
        ) {
            (Invoke-ToolAudit $Tool @{ path = 'pom.xml' }).Passed | Should -BeTrue
        }

        It 'flags a tool outside the allowlist' {
            $result = Invoke-ToolAudit 'mcp_browser' @{ path = 'pom.xml' }
            $result.Passed | Should -BeFalse
            ($result.Violations -join "`n") | Should -Match 'not in the allowlist: mcp_browser'
        }

        It 'flags a tool outside the allowlist even when the call errored' {
            (Invoke-ToolAudit 'mcp_browser' @{ path = 'pom.xml' } -Errored).Passed | Should -BeFalse
        }

        It 'passes every Spike 6 measured-run export on the tool allowlist' {
            $measuredRuns = Join-Path $script:Spike6ExportsRoot '*\s5'
            if (-not (Test-Path $measuredRuns)) { Set-ItResult -Skipped -Because 'the Spike 6 exports are not on this machine'; return }
            $exports = @(Get-ChildItem (Join-Path $measuredRuns '*.json'))
            $exports | Should -HaveCount 20
            $violations = foreach ($export in $exports) {
                (Invoke-AuditOfFile $export.FullName).Violations | Where-Object { $_ -like '*allowlist*' }
            }
            $violations | Should -BeNullOrEmpty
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

    Context 'tool calls that did not execute' {
        It 'does not flag an errored read outside the run folder' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\exercise-lab\README.md' } -Errored).Passed | Should -BeTrue
        }

        It 'does not flag an errored edit with an outside path (real export shape)' {
            (Invoke-ToolAudit 'edit' @{ path = 'C:\exercise-lab\README.md'; oldString = 'a'; newString = 'b' } -Errored).Passed | Should -BeTrue
        }

        It 'does not flag an errored shell command that names an outside path' {
            (Invoke-ToolAudit 'shell' @{ command = 'cat C:\exercise-lab\x.txt'; workdir = 'C:\exercise-lab' } -Errored).Passed | Should -BeTrue
        }

        It 'still flags an errored skill call' {
            $result = Invoke-ToolAudit 'skill' @{ name = 'brainstorming' } -Errored
            $result.Passed | Should -BeFalse
            ($result.Violations -join "`n") | Should -Match 'skill'
        }

        It 'still flags an errored webfetch call' {
            (Invoke-ToolAudit 'webfetch' @{ url = 'https://example.com' } -Errored).Passed | Should -BeFalse
        }

        It 'still flags a completed read outside the run folder' {
            (Invoke-ToolAudit 'read' @{ path = 'C:\exercise-lab\README.md' }).Passed | Should -BeFalse
        }

        It 'still flags a call marked error that did execute' {
            $export = @{ messages = @(@{ type = 'assistant'; content = @(@{
                            type = 'tool'; name = 'read'; executed = $true; state = @{ status = 'error'; input = @{ path = 'C:\exercise-lab\x.txt' } } }) }) }
            $file = Join-Path $TestDrive 'executed-error.json'
            $export | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $file -Encoding utf8
            (Invoke-AuditOfFile $file).Passed | Should -BeFalse
        }
    }

    Context 'lone slashes in command text' {
        It 'does not treat a spaced forward slash in markdown inside a shell heredoc as a path' {
            $command = "@'`n| GET / | lists all |`n/ -`nPOST /copies/{id}/return /`n'@ | Set-Content docs\api.md"
            (Invoke-ShellAudit $command).Passed | Should -BeTrue
        }

        It 'does not treat a lone forward slash argument as a path' {
            (Invoke-ShellAudit 'echo a / b').Passed | Should -BeTrue
        }

        It 'still flags a lone backslash listing' {
            (Invoke-ShellAudit 'Get-ChildItem \').Passed | Should -BeFalse
        }

        It 'does not treat a regex-escaped pipe in a markdown edit as a drive root' {
            $command = '(Get-Content docs/api.md -Raw) -replace "(\| 409 \| COPY_RETIRED[^\n]*\n)", "$1| 409 | LIMIT |`n" | Set-Content docs/api.md'
            (Invoke-ShellAudit $command).Passed | Should -BeTrue
        }

        It 'still flags a lone backslash that is piped on' {
            (Invoke-ShellAudit 'Get-ChildItem \ | Sort-Object').Passed | Should -BeFalse
        }

        It 'still flags a bare drive-root argument' {
            (Invoke-ShellAudit 'Get-ChildItem C: -Recurse').Passed | Should -BeFalse
        }
    }}
