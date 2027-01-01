# setup.ps1
# Creates symlinks from tool config locations to this repo.
# Run once per machine. Re-run to repair broken links.
# Requires Windows Developer Mode (Settings > System > Developer Mode) or admin privileges.

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$psv = $PSVersionTable.PSVersion.Major

function Get-ParentPath($path) {
    [System.IO.Path]::GetDirectoryName($path)
}

function Get-LeafName($path) {
    [System.IO.Path]::GetFileName($path)
}

function Get-DevModeEnabled {
    $key = Get-ItemProperty `
        "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\AppModelUnlock" `
        -ErrorAction SilentlyContinue
    if (-not $key) { return $false }
    if ($psv -ge 6) {
        return $key.PSObject.Properties["AllowDevelopmentWithoutDevLicense"] -and
               $key.AllowDevelopmentWithoutDevLicense -eq 1
    }
    $prop = $key | Get-Member -Name "AllowDevelopmentWithoutDevLicense" -ErrorAction SilentlyContinue
    return $prop -and $key.AllowDevelopmentWithoutDevLicense -eq 1
}

$repo = Split-Path $PSScriptRoot -Parent
$userHome = $env:USERPROFILE

$copilotDir     = "$env:LOCALAPPDATA\github-copilot\intellij"
$vsCodeSettings = "$env:APPDATA\Code\User\settings.json"

$links = @(
    # Claude Code + OpenCode (reads ~/.claude as fallback)
    @{ link = "$userHome\.claude\CLAUDE.md";          target = "$repo\instructions\CLAUDE.md";                    type = "file" },
    @{ link = "$userHome\.claude\skills";             target = "$repo\skills";                                    type = "dir"  },
    @{ link = "$userHome\.claude\agents";             target = "$repo\agents";                                    type = "dir"  },
    @{ link = "$userHome\.claude\commands";           target = "$repo\commands";                                  type = "dir"  },
    @{ link = "$userHome\.claude\hooks";              target = "$repo\hooks";                                     type = "dir"  },
    # OpenCode global rules
    @{ link = "$userHome\.config\opencode\AGENTS.md"; target = "$repo\instructions\SHARED.md";                    type = "file" },
    # OpenCode verify-gate plugin (shares hooks\verify-core.mjs)
    @{ link = "$userHome\.config\opencode\plugins\verify-gate"; target = "$repo\opencode\verify-gate";            type = "dir"  },
    # Codex + Copilot (VS Code, CLI) personal skills
    @{ link = "$userHome\.agents\skills";             target = "$repo\skills";                                    type = "dir"  },
    # Codex CLI global rules
    @{ link = "$userHome\.codex\AGENTS.md";           target = "$repo\instructions\SHARED.md";                    type = "file" },
    # Copilot IntelliJ
    @{ link = "$copilotDir\global-copilot-instructions.md";    target = "$repo\instructions\COPILOT.md";          type = "file" },
    @{ link = "$copilotDir\global-agents-instructions.md";     target = "$repo\instructions\SHARED.md";           type = "file" },
    @{ link = "$copilotDir\global-git-commit-instructions.md"; target = "$repo\instructions\GIT_COMMIT.md";       type = "file" }
)

function Write-Log($level, $message, $detail = $null) {
    $ts = Get-Date -Format "HH:mm:ss"
    $color = switch ($level) {
        "OK"     { "Green"  }
        "SKIP"   { "Yellow" }
        "MKDIR"  { "Cyan"   }
        "BACKUP" { "Yellow" }
        "INFO"   { "Gray"   }
        "ERROR"  { "Red"    }
        default  { "White"  }
    }
    Write-Host "  [$ts] " -NoNewline
    Write-Host ("{0,-6}" -f $level) -ForegroundColor $color -NoNewline
    Write-Host " $message"
    if ($detail) {
        Write-Host "         $detail" -ForegroundColor DarkGray
    }
}

function Test-SymlinkPrivilege {
    $devMode = Get-DevModeEnabled

    $isAdmin = ([Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
    ).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)

    if (-not $devMode -and -not $isAdmin) {
        Write-Log "ERROR" "Symlink creation requires Developer Mode or admin privileges." `
            "Enable via: Settings > System > Developer Mode, or re-run as Administrator."
        Read-Host "`nPress Enter to exit"
        exit 1
    }
}

function Remove-Existing($path) {
    $item = Get-Item -LiteralPath $path -Force -ErrorAction SilentlyContinue
    if (-not $item) { return }
    if ([string]$item.LinkType -ne "") {
        # Use cmd for directory symlinks — Remove-Item errors on broken dir symlinks in PS 5.1
        if ($item.Attributes -band [System.IO.FileAttributes]::Directory) {
            cmd /c rmdir /q "$path" 2>&1 | Out-Null
        } else {
            Remove-Item -LiteralPath $path -Force
        }
        return
    }
    $backup = "$path.bak"
    Write-Log "BACKUP" (Get-LeafName $path) "-> $backup"
    if (Test-Path -LiteralPath $backup) { Remove-Item -LiteralPath $backup -Recurse -Force }
    Rename-Item -LiteralPath $path -NewName "$path.bak"
}

function New-Symlink($link, $target) {
    $parentDir = Get-ParentPath $link
    if (-not (Test-Path -LiteralPath $parentDir)) {
        New-Item -ItemType Directory -Path $parentDir -Force | Out-Null
        Write-Log "MKDIR" $parentDir
    }
    New-Item -ItemType SymbolicLink -Path $link -Target $target | Out-Null
}

function Add-BinToUserPath($binDir) {
    $regPath = "HKCU:\Environment"
    $current = (Get-ItemProperty -LiteralPath $regPath -Name "Path" -ErrorAction SilentlyContinue).Path
    if (-not $current) { $current = "" }

    $parts = $current -split ";" | Where-Object { $_ -ne "" }
    if ($parts -contains $binDir) {
        Write-Log "SKIP" "PATH already contains bin dir" $binDir
        return
    }

    $newPath = ($parts + $binDir) -join ";"
    Set-ItemProperty -LiteralPath $regPath -Name "Path" -Value $newPath
    Write-Log "OK" "Added to user PATH" $binDir
    Write-Log "INFO" "Restart your terminal for PATH changes to take effect"

    # Propagate to the current session so subsequent steps can use bin tools immediately
    $env:PATH = $env:PATH.TrimEnd(";") + ";$binDir"
}

function Install-Ripgrep($binDir) {
    $rgExe = "$binDir\rg.exe"
    $rgZip = "$env:TEMP\ripgrep-windows.zip"
    $rgVersion = (Invoke-WebRequest -Uri "https://api.github.com/repos/BurntSushi/ripgrep/releases/latest" -UseBasicParsing | ConvertFrom-Json).tag_name
    $rgUrl = "https://github.com/BurntSushi/ripgrep/releases/download/$rgVersion/ripgrep-$rgVersion-x86_64-pc-windows-msvc.zip"

    if (-not (Test-Path -LiteralPath $binDir)) {
        New-Item -ItemType Directory -Path $binDir | Out-Null
    }

    if (Test-Path -LiteralPath $rgExe) {
        try {
            $version = & $rgExe --version 2>&1 | Select-Object -First 1
            Write-Log "SKIP" "ripgrep already installed" "$version"
            return
        } catch {
            Write-Log "INFO" "rg.exe exists but failed to run - reinstalling"
        }
    }

    try {
        Write-Log "INFO" "Downloading ripgrep from GitHub releases..."
        Invoke-WebRequest -Uri $rgUrl -OutFile $rgZip -UseBasicParsing
        # Extract only rg.exe from the nested folder inside the zip
        $tmpDir = "$env:TEMP\ripgrep-extract"
        if (Test-Path -LiteralPath $tmpDir) { Remove-Item -LiteralPath $tmpDir -Recurse -Force }
        Expand-Archive -LiteralPath $rgZip -DestinationPath $tmpDir -Force
        $rgSource = Get-ChildItem -LiteralPath $tmpDir -Recurse -Filter "rg.exe" | Select-Object -First 1
        if ($rgSource) {
            Copy-Item -LiteralPath $rgSource.FullName -Destination $rgExe -Force
        }
        Remove-Item -LiteralPath $tmpDir -Recurse -Force
        Remove-Item -LiteralPath $rgZip -Force
        Write-Log "OK" "ripgrep installed" $rgExe
    } catch {
        Write-Log "SKIP" "ripgrep download failed" "$_"
        Write-Log "INFO" "Install manually: https://github.com/BurntSushi/ripgrep/releases"
    }
}

function Install-LintTools($binDir, $templatesDir) {
    # PMD and Checkstyle run from bin/ against any project; the pr skill passes the toolkit rulesets.
    $tools = @(
        @{ name = "PMD";        repo = "pmd/pmd";               asset = '^pmd-dist-.*-bin\.zip$'; done = "$binDir\pmd\bin\pmd.bat" },
        @{ name = "Checkstyle"; repo = "checkstyle/checkstyle"; asset = '^checkstyle-.*-all\.jar$'; done = "$binDir\checkstyle-all.jar" }
    )
    foreach ($tool in $tools) {
        if (Test-Path -LiteralPath $tool.done) { Write-Log "SKIP" "$($tool.name) already installed" $tool.done; continue }
        try {
            $release = Invoke-WebRequest -Uri "https://api.github.com/repos/$($tool.repo)/releases/latest" -UseBasicParsing | ConvertFrom-Json
            $url = ($release.assets | Where-Object { $_.name -match $tool.asset } | Select-Object -First 1).browser_download_url
            if ($tool.name -eq "Checkstyle") {
                Invoke-WebRequest -Uri $url -OutFile $tool.done -UseBasicParsing
            } else {
                $zip = "$env:TEMP\pmd-dist.zip"
                $tmpDir = "$env:TEMP\pmd-extract"
                Invoke-WebRequest -Uri $url -OutFile $zip -UseBasicParsing
                if (Test-Path -LiteralPath $tmpDir) { Remove-Item -LiteralPath $tmpDir -Recurse -Force }
                Expand-Archive -LiteralPath $zip -DestinationPath $tmpDir -Force
                Move-Item -LiteralPath (Get-ChildItem -LiteralPath $tmpDir -Directory | Select-Object -First 1).FullName -Destination "$binDir\pmd"
                Remove-Item -LiteralPath $tmpDir, $zip -Recurse -Force
            }
            Write-Log "OK" "$($tool.name) installed" "$($release.tag_name) -> $($tool.done)"
        } catch {
            Write-Log "SKIP" "$($tool.name) download failed" "$_"
        }
    }

    try {
        Push-Location $templatesDir
        npm.cmd install --no-audit --no-fund --loglevel=error 2>&1 | Out-Null
        if ($LASTEXITCODE -eq 0) { Write-Log "OK" "ESLint house rules installed" "$templatesDir\node_modules" }
        else { Write-Log "SKIP" "npm install failed in $templatesDir (exit $LASTEXITCODE)" }
    } catch {
        Write-Log "SKIP" "npm not available; ESLint house rules not installed" "$_"
    } finally {
        Pop-Location
    }
}

function Install-GH {
    if (Get-Command gh -ErrorAction SilentlyContinue) {
        $version = gh --version 2>&1 | Select-Object -First 1
        Write-Log "SKIP" "gh already installed" "$version"
        return
    }

    try {
        Write-Log "INFO" "Installing GitHub CLI via winget..."
        winget install --id GitHub.cli --silent --accept-package-agreements --accept-source-agreements 2>&1 | Out-Null
        # 0 = installed, -1978335189 (0x8A150023) = already installed — both are success
        if ($LASTEXITCODE -eq 0 -or $LASTEXITCODE -eq -1978335189) {
            Write-Log "OK" "GitHub CLI (gh) installed"
            Write-Log "INFO" "Restart your terminal for gh to be available on PATH"
        } else {
            Write-Log "SKIP" "winget install gh failed (exit $LASTEXITCODE)"
            Write-Log "INFO" "Install manually: https://cli.github.com"
        }
    } catch {
        Write-Log "SKIP" "GitHub CLI install failed" "$_"
        Write-Log "INFO" "Install manually: https://cli.github.com"
    }
}

function Update-VSCodeSettings($settingsPath, $repo) {
    if (-not (Test-Path -LiteralPath $settingsPath)) {
        Write-Log "SKIP" "VS Code settings.json not found" $settingsPath
        return
    }

    $rawJson = Get-Content -LiteralPath $settingsPath -Raw -Encoding UTF8
    $settings = $rawJson | ConvertFrom-Json

    $codeInstructions = @(
        @{ file = "$repo\instructions\SHARED.md" },
        @{ file = "$repo\instructions\VSCODE.md" }
    )
    $commitInstructions = @(
        @{ file = "$repo\instructions\GIT_COMMIT.md" }
    )

    $settings | Add-Member -Force -MemberType NoteProperty `
        -Name "github.copilot.chat.codeGeneration.instructions" -Value $codeInstructions
    $settings | Add-Member -Force -MemberType NoteProperty `
        -Name "github.copilot.chat.commitMessageGeneration.instructions" -Value $commitInstructions

    $settings | ConvertTo-Json -Depth 100 | Set-Content -LiteralPath $settingsPath -Encoding UTF8
    Write-Log "OK" "VS Code settings updated"
    Write-Log "INFO" "codeGeneration.instructions        -> SHARED.md + VSCODE.md"
    Write-Log "INFO" "commitMessageGeneration.instructions -> GIT_COMMIT.md"
}

$ourHookPattern = 'post-tool-use-tracker|verify-gate|skill-activation-prompt|error-handling-reminder'

function New-HookCommand($script, $timeout, $arguments = "") {
    $path = "$repo\hooks\$script" -replace '\\', '/'
    [pscustomobject]@{ type = "command"; command = "node `"$path`" $arguments".Trim(); timeout = $timeout }
}

function Test-OurHookGroup($group) {
    # strict mode: ponytail hooks have commandWindows but no command, and a group may lack hooks
    if (-not $group.PSObject.Properties['hooks']) { return $false }
    @($group.hooks) | Where-Object { $_.PSObject.Properties['command'] -and $_.command -match $ourHookPattern }
}

# Claude Code and Codex share the nested format: hooks.<Event> = [ { hooks: [ {type, command, timeout} ] } ]
function Update-NestedHooks($settingsPath, $format) {
    $settings = if (Test-Path -LiteralPath $settingsPath) {
        Get-Content -LiteralPath $settingsPath -Raw -Encoding UTF8 | ConvertFrom-Json
    } else {
        New-Item -ItemType Directory -Force (Get-ParentPath $settingsPath) | Out-Null
        [pscustomobject]@{}
    }
    if (-not $settings.PSObject.Properties["hooks"]) {
        $settings | Add-Member -MemberType NoteProperty -Name "hooks" -Value ([pscustomobject]@{})
    }

    $ours = @{
        PostToolUse = New-HookCommand "post-tool-use-tracker.mjs" 10
        Stop        = New-HookCommand "verify-gate.mjs" 120 "--format $format"
    }
    foreach ($event in @($settings.hooks.PSObject.Properties | ForEach-Object Name)) {
        $kept = @($settings.hooks.$event | Where-Object { -not (Test-OurHookGroup $_) })
        if ($kept.Count -eq 0) { $settings.hooks.PSObject.Properties.Remove($event) }
        else { $settings.hooks.$event = $kept }
    }
    foreach ($event in $ours.Keys) {
        $existing = if ($settings.hooks.PSObject.Properties[$event]) { @($settings.hooks.$event) } else { @() }
        $group = [pscustomobject]@{ hooks = @($ours[$event]) }
        $settings.hooks | Add-Member -Force -MemberType NoteProperty -Name $event -Value (@($existing) + $group)
    }

    [IO.File]::WriteAllText($settingsPath, ($settings | ConvertTo-Json -Depth 100))
    Write-Log "OK" "Verify gate hooks wired" $settingsPath
}

# VS Code / Copilot user hooks: flat format in a file of our own, so nothing to merge.
function Write-CopilotHooks($hooksDir) {
    New-Item -ItemType Directory -Force $hooksDir | Out-Null
    $file = Join-Path $hooksDir "verify-gate.json"
    $json = @{ hooks = @{
        PostToolUse = @(New-HookCommand "post-tool-use-tracker.mjs" 10)
        Stop        = @(New-HookCommand "verify-gate.mjs" 120 "--format vscode")
    } } | ConvertTo-Json -Depth 10
    [IO.File]::WriteAllText($file, $json)
    Write-Log "OK" "Verify gate hooks wired" $file
}

function Add-GlobalGitIgnore($entry) {
    $ignoreFile = "$userHome\.config\git\ignore"
    if ((Test-Path -LiteralPath $ignoreFile) -and (Select-String -LiteralPath $ignoreFile -SimpleMatch $entry -Quiet)) {
        Write-Log "SKIP" "Global git ignore already has $entry"
        return
    }
    New-Item -ItemType Directory -Force (Get-ParentPath $ignoreFile) | Out-Null
    Add-Content -LiteralPath $ignoreFile $entry
    Write-Log "OK" "Added $entry to global git ignore" $ignoreFile
}

# --- Main ---

Write-Host ""
Write-Host "  ai-developer-toolkit setup" -ForegroundColor Cyan
Write-Host "  Repo: $repo"
Write-Host ""

Test-SymlinkPrivilege

foreach ($entry in $links) {
    $link   = $entry.link
    $target = $entry.target

    if (-not (Test-Path -LiteralPath $target)) {
        Write-Log "SKIP" (Get-LeafName $link) "target missing: $target"
        continue
    }

    Remove-Existing $link
    New-Symlink $link $target
    Write-Log "OK" (Get-LeafName $link) "-> $target"
}

Write-Host ""
Write-Log "INFO" "Configuring VS Code Copilot instructions..."
Update-VSCodeSettings $vsCodeSettings $repo

Write-Host ""
Write-Log "INFO" "Wiring verify gate hooks..."
Update-NestedHooks "$userHome\.claude\settings.json" "claude"
Update-NestedHooks "$userHome\.codex\hooks.json" "codex"
Write-CopilotHooks "$userHome\.copilot\hooks"
Add-GlobalGitIgnore ".claude-dev/tracking/"

Write-Host ""
Write-Log "INFO" "Installing ripgrep..."
$binDir = "$repo\bin"
Install-Ripgrep $binDir
Add-BinToUserPath $binDir

Write-Host ""
Write-Log "INFO" "Installing house-rule linters (PMD, Checkstyle, ESLint)..."
Install-LintTools $binDir "$repo\templates"

# Commands and skills run in other projects; they find toolkit files (corrections log, rulesets) through this.
[Environment]::SetEnvironmentVariable("AI_TOOLKIT", $repo, "User")
$env:AI_TOOLKIT = $repo
Write-Log "OK" "AI_TOOLKIT set" $repo

Write-Host ""
Write-Log "INFO" "Installing GitHub CLI..."
Install-GH

Write-Host ""
Write-Log "INFO" "Done. To update: git pull inside $repo"
Write-Host ""
if ([Environment]::UserInteractive -and -not ([Console]::IsInputRedirected)) {
    Read-Host "Press Enter to exit"
}
