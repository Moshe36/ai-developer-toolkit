# setup.ps1
# Sets up the original tool links, VS Code settings, ripgrep and GitHub CLI, then prepares workshop frameworks.
# -FrameworksOnly skips the original tool setup.
# Requires Windows Developer Mode (Settings > System > Developer Mode) or admin privileges.

param(
    [switch]$WhatIf,
    [switch]$FrameworksOnly,
    [ValidateSet('native', 'moshe', 'superpowers', 'agentcraft', 'speckit')][string]$Framework,
    [string]$SpecProject,
    [ValidateSet('opencode', 'copilot')][string]$SpecIntegration = 'copilot',
    [switch]$AllowSpecProjectChanges
)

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

$repo = Get-ParentPath $PSScriptRoot
$userHome = $env:USERPROFILE

$copilotDir     = "$env:LOCALAPPDATA\github-copilot\intellij"
$vsCodeSettings = "$env:APPDATA\Code\User\settings.json"
$script:summary = [System.Collections.Generic.List[string]]::new()
. "$PSScriptRoot\workshop-frameworks.ps1"

$links = @(
    # Claude Code + OpenCode (reads ~/.claude as fallback)
    @{ link = "$userHome\.claude\CLAUDE.md";          target = "$repo\instructions\CLAUDE.md";                    type = "file" },
    @{ link = "$userHome\.claude\skills";             target = "$repo\skills";                                    type = "dir"  },
    @{ link = "$userHome\.claude\agents";             target = "$repo\agents";                                    type = "dir"  },
    @{ link = "$userHome\.claude\commands";           target = "$repo\commands";                                  type = "dir"  },
    @{ link = "$userHome\.claude\hooks";              target = "$repo\hooks";                                     type = "dir"  },
    # OpenCode global rules
    @{ link = "$userHome\.config\opencode\AGENTS.md"; target = "$repo\instructions\SHARED.md";                    type = "file" },
    # Codex CLI global rules
    @{ link = "$userHome\.codex\AGENTS.md";           target = "$repo\instructions\SHARED.md";                    type = "file" },
    # Copilot IntelliJ
    @{ link = "$copilotDir\global-copilot-instructions.md";    target = "$repo\instructions\COPILOT.md";          type = "file" },
    @{ link = "$copilotDir\global-agents-instructions.md";     target = "$repo\instructions\SHARED.md";           type = "file" },
    @{ link = "$copilotDir\global-git-commit-instructions.md"; target = "$repo\instructions\GIT_COMMIT.md";       type = "file" }
)

function Write-Log($level, $message, $detail = $null) {
    if ($level -in @("OK", "SKIP", "ERROR")) {
        $script:summary.Add("$level - $message$(if ($detail) { ': ' + $detail })")
    }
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
        return $false
    }
    return $true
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

function Prepare-FrameworkSource($name, $url, $destination) {
    if (Test-Path -LiteralPath $destination) {
        if (-not (Test-Path -LiteralPath (Join-Path $destination '.git'))) {
            throw "Destination exists and is not a git checkout: $destination"
        }
        $origin = & git -C $destination remote get-url origin
        if ($LASTEXITCODE -ne 0 -or $origin.TrimEnd('/') -ne $url.TrimEnd('/')) {
            throw "Existing checkout has a different origin: $destination"
        }
        Write-Log 'SKIP' "$name source already present" $destination
        return
    }
    New-Item -ItemType Directory -Force -Path (Get-ParentPath $destination) | Out-Null
    & git clone --depth 1 -- $url $destination
    if ($LASTEXITCODE -ne 0) { throw "git clone failed for $name (exit $LASTEXITCODE)" }
    Write-Log 'OK' "$name source downloaded" $destination
}

function Prepare-WorkshopFrameworks {
    $sources = Join-Path $userHome '.ai-developer-toolkit\frameworks'
    foreach ($source in @(
        @{ Name = 'Superpowers'; Url = 'https://github.com/obra/superpowers.git'; Directory = 'superpowers' },
        @{ Name = 'Agentcraft'; Url = 'https://github.com/tom-dorofeyev/td-agentcraft-kit.git'; Directory = 'td-agentcraft-kit' },
        @{ Name = 'Spec Kit'; Url = 'https://github.com/github/spec-kit.git'; Directory = 'spec-kit' }
    )) {
        try {
            Prepare-FrameworkSource $source.Name $source.Url (Join-Path $sources $source.Directory)
        } catch {
            Write-Log 'ERROR' "$($source.Name) source" "$_"
        }
    }

    try { Install-WorkshopCopilotPlugin } catch { Write-Log 'ERROR' 'Copilot Superpowers plugin' "$_" }

    if (-not (Get-Command uv -ErrorAction SilentlyContinue)) {
        Write-Log 'SKIP' 'Specify CLI' 'uv is not installed; see https://github.github.io/spec-kit/install/uv.html'
    } elseif (Get-Command specify -ErrorAction SilentlyContinue) {
        Write-Log 'SKIP' 'Specify CLI already on PATH'
    } else {
        try {
            $specSource = Join-Path $sources 'spec-kit'
            if (-not (Test-Path -LiteralPath (Join-Path $specSource 'pyproject.toml'))) { throw 'Spec Kit checkout unavailable' }
            & uv tool install --from $specSource specify-cli
            if ($LASTEXITCODE -ne 0) { throw "uv failed (exit $LASTEXITCODE)" }
            Write-Log 'OK' 'Specify CLI installed from the official checkout'
        } catch {
            Write-Log 'ERROR' 'Specify CLI' "$_"
        }
    }
}

function Initialize-SpecProject($project, $integration) {
    if (-not $AllowSpecProjectChanges) { throw 'Pass -AllowSpecProjectChanges after reviewing existing files; initialization can overwrite conflicting files.' }
    if (-not (Test-Path -LiteralPath $project -PathType Container)) { throw "Project directory not found: $project" }
    $specify = Get-Command specify -ErrorAction SilentlyContinue
    if (-not $specify) { throw 'Specify CLI is not on PATH; open a new terminal after installing it.' }
    Push-Location -LiteralPath $project
    try {
        & $specify.Source init --here --force --integration $integration
        if ($LASTEXITCODE -ne 0) { throw "specify init failed (exit $LASTEXITCODE)" }
        Write-Log 'OK' "Spec Kit initialized for $integration" $project
    } finally { Pop-Location }
}

# --- Main ---

Write-Host ""
Write-Host "  ai-developer-toolkit setup" -ForegroundColor Cyan
Write-Host "  Repo: $repo"
Write-Host ""

if ($WhatIf) {
    Write-Host "  Dry run: no files, packages, or registry entries will be changed."
    if ($Framework) {
        Write-Host "  SWITCH managed OpenCode and Copilot CLI configuration to $Framework"
        Write-Host "  MANIFEST $userHome\.ai-developer-toolkit\workshop-manifest.json"
        return
    }
    if (-not $FrameworksOnly) {
        foreach ($entry in $links) {
            Write-Host "  LINK   $($entry.link) -> $($entry.target)"
        }
        Write-Host "  UPDATE $vsCodeSettings (if present)"
        Write-Host "  INSTALL ripgrep in $repo\bin and add it to user PATH"
        Write-Host "  INSTALL GitHub CLI via winget if missing"
    }
    Write-Host "  CLONE framework sources to $userHome\.ai-developer-toolkit\frameworks; install Specify CLI with uv if available"
    Write-Host "  INSTALL Copilot Superpowers plugin, initially disabled, if absent"
    if ($SpecProject) { Write-Host "  INIT Spec Kit in $SpecProject for $SpecIntegration (requires -AllowSpecProjectChanges)" }
    return
}

if ($Framework) {
    try {
        Switch-WorkshopFramework $Framework
    } catch {
        Write-Log 'ERROR' "Framework switch to $Framework" "$_"
        exit 1
    }
    return
}

if (-not $FrameworksOnly) {
    try { Restore-WorkshopSetup } catch {
        Write-Log "ERROR" "Restore workshop links to moshe" "$_"
        exit 1
    }
    $canCreateSymlinks = Test-SymlinkPrivilege

    foreach ($entry in $links) {
        $link   = $entry.link
        $target = $entry.target

        if (-not (Test-Path -LiteralPath $target)) {
            Write-Log "SKIP" (Get-LeafName $link) "target missing: $target"
            continue
        }

        try {
            $existing = Get-Item -LiteralPath $link -Force -ErrorAction SilentlyContinue
            if ($existing -and $existing.LinkType -eq "SymbolicLink" -and $existing.Target -eq $target) {
                Write-Log "SKIP" (Get-LeafName $link) "already linked to $target"
                continue
            }
            if (-not $canCreateSymlinks) {
                Write-Log "SKIP" (Get-LeafName $link) "symlink privilege unavailable"
                continue
            }
            Remove-Existing $link
            New-Symlink $link $target
            Write-Log "OK" (Get-LeafName $link) "-> $target"
        } catch {
            Write-Log "ERROR" (Get-LeafName $link) "$_"
        }
    }

    Write-Host ""
    Write-Log "INFO" "Configuring VS Code Copilot instructions..."
    try { Update-VSCodeSettings $vsCodeSettings $repo } catch { Write-Log "ERROR" "VS Code settings" "$_" }

    Write-Host ""
    Write-Log "INFO" "Installing ripgrep..."
    $binDir = "$repo\bin"
    try { Install-Ripgrep $binDir } catch { Write-Log "ERROR" "ripgrep" "$_" }
    try { Add-BinToUserPath $binDir } catch { Write-Log "ERROR" "user PATH" "$_" }

    Write-Host ""
    Write-Log "INFO" "Installing GitHub CLI..."
    try { Install-GH } catch { Write-Log "ERROR" "GitHub CLI" "$_" }
}

Write-Host ""
Prepare-WorkshopFrameworks
if ($SpecProject) {
    try { Initialize-SpecProject $SpecProject $SpecIntegration } catch { Write-Log 'ERROR' 'Spec Kit project initialization' "$_" }
}

Write-Host ""
Write-Host "  Summary" -ForegroundColor Cyan
foreach ($result in $script:summary) { Write-Host "  $result" }
Write-Log "INFO" "To update: git pull inside $repo"
Write-Host ""
if ([Environment]::UserInteractive -and -not ([Console]::IsInputRedirected)) {
    Read-Host "Press Enter to exit"
}
if (@($script:summary | Where-Object { $_ -like 'ERROR -*' }).Count -gt 0) { exit 1 }
