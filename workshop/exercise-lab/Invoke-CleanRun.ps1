# Clean-config mechanism (OpenCode v2.2.5, found in the binary because opencode.ai was unreachable,
# and proven by `opencode debug config --standalone` plus the probe test in tests\Invoke-CleanRun.Tests.ps1):
#   --standalone                          private server; the shared background service ignores per-process env vars.
#   XDG_CONFIG_HOME=<empty temp dir>      the global config dir becomes <dir>\opencode: no global opencode.json,
#                                         AGENTS.md, skills, agents or plugins (including the superpowers plugin).
#   OPENCODE_CONFIG=clean-config\opencode.json  the only config document: model, empty instructions/plugin/mcp/skills
#                                         and permission skill=deny (hides the built-in `opencode` and `report` skills).
#   OPENCODE_DISABLE_CLAUDE_CODE=1        no ~/.claude/CLAUDE.md and no ~/.claude/skills.
#   OPENCODE_DISABLE_PROJECT_CONFIG=1     no opencode.json / .opencode found in the run folder or its ancestors.
#   OPENCODE_DISABLE_AUTOUPDATE=1         no update prompts or network chatter.
#   TEMP / TMP = <WorkDir>\.tmp           the session's temp files stay inside its own folder, so the isolation audit
#                                         can reject every access to the real %TEMP%.
# The data dir is left alone on purpose: auth.json (github-copilot login) and the session database live there.

$script:CleanConfigFile = Join-Path $PSScriptRoot 'clean-config\opencode.json'
$script:RunModel = 'github-copilot/claude-sonnet-5.5#medium'

function Get-CleanRunEnvironment {
    param(
        [Parameter(Mandatory)][string]$ConfigHome,
        [string]$WorkDir
    )

    $environment = @{
        XDG_CONFIG_HOME                 = $ConfigHome
        OPENCODE_CONFIG                 = $script:CleanConfigFile
        OPENCODE_DISABLE_CLAUDE_CODE    = '1'
        OPENCODE_DISABLE_PROJECT_CONFIG = '1'
        OPENCODE_DISABLE_AUTOUPDATE     = '1'
    }
    if ($WorkDir) {
        $runTempDirectory = [IO.Path]::Combine($WorkDir, '.tmp')
        $environment.TEMP = $runTempDirectory
        $environment.TMP = $runTempDirectory
    }
    $environment
}

function Get-GitExcludeFile {
    param([string]$WorkDir)
    if (-not (Test-Path -LiteralPath (Join-Path $WorkDir '.git'))) { return $null }
    $relative = & git -C $WorkDir rev-parse --git-path info/exclude 2>$null
    if ($LASTEXITCODE -ne 0 -or -not $relative) { return $null }
    [IO.Path]::GetFullPath($relative, $WorkDir)
}

function New-RunTempDirectory {
    param([Parameter(Mandatory)][string]$WorkDir)

    $runTempDirectory = Join-Path $WorkDir '.tmp'
    New-Item -ItemType Directory -Path $runTempDirectory -Force | Out-Null

    $excludeFile = Get-GitExcludeFile $WorkDir
    if ($excludeFile) {
        $alreadyExcluded = (Test-Path -LiteralPath $excludeFile) -and (@(Get-Content -LiteralPath $excludeFile) -contains '.tmp/')
        if (-not $alreadyExcluded) {
            New-Item -ItemType Directory -Path (Split-Path $excludeFile) -Force | Out-Null
            Add-Content -LiteralPath $excludeFile -Value '.tmp/'
        }
    }
    $runTempDirectory
}

function Invoke-WithEnvironment {
    param(
        [Parameter(Mandatory)][hashtable]$Variables,
        [Parameter(Mandatory)][scriptblock]$Action
    )

    $previous = @{}
    foreach ($name in $Variables.Keys) {
        $previous[$name] = [Environment]::GetEnvironmentVariable($name)
        [Environment]::SetEnvironmentVariable($name, $Variables[$name])
    }
    try {
        & $Action
    }
    finally {
        foreach ($name in $previous.Keys) {
            [Environment]::SetEnvironmentVariable($name, $previous[$name])
        }
    }
}

function New-EmptyConfigHome {
    $path = Join-Path ([IO.Path]::GetTempPath()) "opencode\clean-config-home-$([guid]::NewGuid().ToString('N'))"
    New-Item -ItemType Directory -Path $path -Force | Out-Null
    $path
}

function Read-SessionIdFromJsonEvents {
    param([string[]]$OutputLines)

    foreach ($line in $OutputLines) {
        if (-not $line.TrimStart().StartsWith('{')) { continue }
        $event = $line | ConvertFrom-Json
        if ($event.sessionID) { return $event.sessionID }
    }
    $null
}

function Invoke-CleanRun {
    param(
        [Parameter(Mandatory)][string]$WorkDir,
        [Parameter(Mandatory)][string]$PromptFile,
        [Parameter(Mandatory)][string]$Title,
        [Parameter(Mandatory)][string]$ExportDir,
        [string]$ContinueSessionId
    )

    $prompt = [IO.File]::ReadAllText((Resolve-Path -LiteralPath $PromptFile))
    $workDirPath = (Resolve-Path -LiteralPath $WorkDir).Path
    New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
    $exportPath = Join-Path (Resolve-Path -LiteralPath $ExportDir) "$Title.json"

    $runArguments = @('run', '--standalone', '--model', $script:RunModel, '--auto', '--format', 'json')
    $runArguments += if ($ContinueSessionId) { @('--session', $ContinueSessionId) } else { @('--title', $Title) }

    New-RunTempDirectory -WorkDir $workDirPath | Out-Null
    $configHome = New-EmptyConfigHome
    $stderrFile = Join-Path $configHome 'stderr.txt'
    try {
        Invoke-WithEnvironment (Get-CleanRunEnvironment -ConfigHome $configHome -WorkDir $workDirPath) {
            Push-Location $workDirPath
            try {
                # The prompt goes through stdin: as an argument OpenCode wraps it in literal quotes and
                # Windows limits the command line length.
                $outputLines = @($prompt | & opencode @runArguments 2>$stderrFile)
                $runExitCode = $LASTEXITCODE
            }
            finally {
                Pop-Location
            }

            $sessionId = Read-SessionIdFromJsonEvents -OutputLines $outputLines
            if ($runExitCode -ne 0 -or -not $sessionId) {
                $stderr = Get-Content -Raw -ErrorAction SilentlyContinue $stderrFile
                throw "opencode run failed (exit $runExitCode, session '$sessionId'): $stderr`n$($outputLines -join "`n")"
            }

            $exportJson = (& opencode session export $sessionId --standalone) -join "`n"
            if ($LASTEXITCODE -ne 0) { throw "opencode session export failed for $sessionId (exit $LASTEXITCODE)" }
            [IO.File]::WriteAllText($exportPath, $exportJson, [Text.UTF8Encoding]::new($false))

            $info = ($exportJson | ConvertFrom-Json).info
            if ($info.outcome -ne 'succeeded') {
                throw "opencode session $sessionId ended with outcome '$($info.outcome)', not 'succeeded' (export kept at $exportPath)"
            }
            [pscustomobject]@{
                SessionId  = $sessionId
                Cost       = [double]$info.cost
                Minutes    = [math]::Round(($info.time.updated - $info.time.created) / 60000, 2)
                ExportPath = $exportPath
            }
        }
    }
    finally {
        Remove-Item -LiteralPath $configHome -Recurse -Force -ErrorAction SilentlyContinue
    }
}
