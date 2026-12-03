#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-CleanRun.ps1')

    function New-Workspace {
        $path = Join-Path ([IO.Path]::GetTempPath()) "opencode\clean-run-tests-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path "$path\work", "$path\exports" -Force | Out-Null
        $path
    }

    function New-PromptFile {
        param([string]$Workspace, [string]$Name, [string]$Text)
        $file = Join-Path $Workspace $Name
        [IO.File]::WriteAllText($file, $Text)
        $file
    }

    function Read-Export {
        param([string]$ExportPath)
        Get-Content -Raw $ExportPath | ConvertFrom-Json
    }

    function Get-FinalAssistantText {
        param($Export)
        $assistantMessages = @($Export.messages | Where-Object { $_.type -eq 'assistant' })
        $textParts = @($assistantMessages[-1].content | Where-Object { $_.type -eq 'text' })
        $textParts[-1].text
    }

    function Get-ToolNames {
        param($Export)
        @($Export.messages | Where-Object { $_.type -eq 'assistant' } |
            ForEach-Object { $_.content } | Where-Object { $_.type -eq 'tool' } | ForEach-Object { $_.name })
    }
}

Describe 'Invoke-CleanRun' {
    BeforeAll {
        $script:workspace = New-Workspace
        $probePrompt = New-PromptFile $script:workspace 'probe.md' `
            'List every skill you can load and every instruction file you were given. If none, reply exactly NONE.'
        $script:probeRun = Invoke-CleanRun -WorkDir "$script:workspace\work" -PromptFile $probePrompt `
            -Title 'probe' -ExportDir "$script:workspace\exports"
        $script:probeExport = Read-Export $script:probeRun.ExportPath
    }

    AfterAll {
        Remove-Item -LiteralPath $script:workspace -Recurse -Force -ErrorAction SilentlyContinue
    }

    It 'starts a session with no skills and no instructions' {
        Get-FinalAssistantText $script:probeExport | Should -Match '^\s*NONE\s*$'
        Get-ToolNames $script:probeExport | Should -Not -Contain 'skill'
        $script:probeExport.info.model.id | Should -Be 'claude-sonnet-5.5'
        $script:probeExport.info.model.variant | Should -Be 'medium'
    }

    It 'returns the session id, cost, minutes and export path' {
        $script:probeRun.SessionId | Should -Be $script:probeExport.info.id
        $script:probeRun.Cost | Should -BeGreaterThan 0
        $script:probeRun.Minutes | Should -BeGreaterOrEqual 0
        $script:probeRun.ExportPath | Should -Be (Join-Path (Resolve-Path "$script:workspace\exports") 'probe.json')
    }

    It 'continues an existing session when ContinueSessionId is given' {
        $remember = New-PromptFile $script:workspace 'remember.md' 'Remember the word PINEAPPLE. Reply only OK.'
        $recall = New-PromptFile $script:workspace 'recall.md' 'Which word did I ask you to remember? Reply with that word only.'
        $first = Invoke-CleanRun -WorkDir "$script:workspace\work" -PromptFile $remember `
            -Title 'remember' -ExportDir "$script:workspace\exports"

        $second = Invoke-CleanRun -WorkDir "$script:workspace\work" -PromptFile $recall `
            -Title 'recall' -ExportDir "$script:workspace\exports" -ContinueSessionId $first.SessionId

        $second.SessionId | Should -Be $first.SessionId
        Get-FinalAssistantText (Read-Export $second.ExportPath) | Should -Match 'PINEAPPLE'
    }
}

Describe 'Clean run environment' {
    It 'loads no global config, plugins or skills' {
        $configHome = New-EmptyConfigHome
        try {
            $sources = Invoke-WithEnvironment (Get-CleanRunEnvironment -ConfigHome $configHome) {
                opencode debug config --standalone | Out-String | ConvertFrom-Json
            }
        }
        finally {
            Remove-Item -LiteralPath $configHome -Recurse -Force -ErrorAction SilentlyContinue
        }

        $documents = @($sources | Where-Object { $_.type -eq 'document' })
        $documents.Count | Should -Be 1
        $documents[0].path | Should -Be (Join-Path (Resolve-Path "$PSScriptRoot\..\clean-config") 'opencode.json')
        $documents[0].info.plugins | Should -BeNullOrEmpty
        $documents[0].info.instructions | Should -BeNullOrEmpty
        $documents[0].info.skills | Should -BeNullOrEmpty
        $documents[0].info.permissions | Where-Object { $_.action -eq 'skill' } |
            ForEach-Object { $_.effect } | Should -Be 'deny'
    }

    It 'restores the environment variables after the action' {
        $before = $env:XDG_CONFIG_HOME
        Invoke-WithEnvironment @{ XDG_CONFIG_HOME = 'X:\somewhere' } { $env:XDG_CONFIG_HOME } | Should -Be 'X:\somewhere'
        $env:XDG_CONFIG_HOME | Should -Be $before
    }

    It 'points TEMP and TMP into the WorkDir .tmp folder' {
        $environment = Get-CleanRunEnvironment -ConfigHome 'X:\config' -WorkDir 'X:\runs\tasks\oneshot-1'
        $environment.TEMP | Should -Be 'X:\runs\tasks\oneshot-1\.tmp'
        $environment.TMP | Should -Be 'X:\runs\tasks\oneshot-1\.tmp'
    }

    It 'creates the run temp directory and excludes it from git exactly once' {
        $workDir = Join-Path (New-Workspace) 'work'
        git -C $workDir init -q

        New-RunTempDirectory -WorkDir $workDir | Should -Be (Join-Path $workDir '.tmp')
        New-RunTempDirectory -WorkDir $workDir | Out-Null

        Test-Path (Join-Path $workDir '.tmp') | Should -BeTrue
        $excludeLines = @(Get-Content (Join-Path $workDir '.git\info\exclude') | Where-Object { $_ -eq '.tmp/' })
        $excludeLines.Count | Should -Be 1
        Set-Content (Join-Path $workDir '.tmp\scratch.txt') 'x'
        git -C $workDir status --short | Should -BeNullOrEmpty
    }

    It 'creates the run temp directory in a folder that is not a git repo' {
        $workDir = Join-Path (New-Workspace) 'work'
        New-RunTempDirectory -WorkDir $workDir | Should -Be (Join-Path $workDir '.tmp')
        Test-Path (Join-Path $workDir '.tmp') | Should -BeTrue
    }}
