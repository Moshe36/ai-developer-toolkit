# install-pre-push.ps1
# Installs the toolkit's pre-push hook (full test suite) into one git repo.
# Usage: scripts\install-pre-push.ps1 [-Repo <path>]   (default: current directory)

param([string]$Repo = (Get-Location).Path)

$ErrorActionPreference = "Stop"
$toolkit = Split-Path $PSScriptRoot -Parent
$hookScript = (Join-Path $toolkit "hooks\pre-push.mjs") -replace '\\', '/'

$hooksPath = git -C $Repo config core.hooksPath
if ($hooksPath) {
    Write-Host "SKIP: core.hooksPath is set to '$hooksPath' (husky or similar). Add this line to that pre-push hook instead:"
    Write-Host "  node `"$hookScript`""
    exit 1
}

$hooksDir = git -C $Repo rev-parse --git-path hooks
# --git-path is relative to the repo; in a worktree it points at the shared hooks dir
if (-not [IO.Path]::IsPathRooted($hooksDir)) { $hooksDir = Join-Path $Repo $hooksDir }
$hookFile = Join-Path $hooksDir "pre-push"
if ((Test-Path $hookFile) -and -not (Select-String -Path $hookFile -Pattern "pre-push.mjs" -Quiet)) {
    Write-Host "SKIP: $hookFile already exists and is not ours. Add this line to it instead:"
    Write-Host "  node `"$hookScript`""
    exit 1
}

# git runs hooks with sh, so write LF line endings
[IO.File]::WriteAllText($hookFile, "#!/bin/sh`nexec node `"$hookScript`"`n")
Write-Host "OK: installed $hookFile"
