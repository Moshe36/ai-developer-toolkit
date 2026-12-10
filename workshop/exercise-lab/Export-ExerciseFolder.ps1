# Exports one legacy exercise from a lab into the workshop/exercises layout. Dot-source after Invoke-Stage.ps1 and Use-LegacyProfile.ps1.

function New-GitBundle {
    param([Parameter(Mandatory)][string]$Repo, [Parameter(Mandatory)][string]$BundleFile)

    & git -C $Repo bundle create $BundleFile --all 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "git bundle create failed for $Repo" }
}

function Copy-IfPresent {
    param([string]$Source, [string]$Destination)

    if (-not (Test-Path -LiteralPath $Source)) { return }
    New-Item -ItemType Directory -Path (Split-Path $Destination) -Force | Out-Null
    Copy-Item -LiteralPath $Source -Destination $Destination -Recurse -Force
}

function Export-ExerciseFolder {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [Parameter(Mandatory)][string]$Destination
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $facilitator = Join-Path $Destination 'facilitator'
    New-Item -ItemType Directory -Path $facilitator -Force | Out-Null

    New-GitBundle -Repo (Join-Path $domainRoot 'history') -BundleFile (Join-Path $Destination 'history.bundle')
    New-GitBundle -Repo (Join-Path $domainRoot 'seed') -BundleFile (Join-Path $facilitator 'seed.bundle')
    Copy-Item -LiteralPath (Join-Path $domainRoot 'exercise\ticket.md') -Destination (Join-Path $Destination 'ticket.md') -Force

    $appDir = Join-Path $Destination 'app'
    Remove-FolderQuietly -Path $appDir
    New-StartClone -HistoryDir (Join-Path $domainRoot 'history') -Destination $appDir
    Remove-FolderQuietly -Path (Join-Path $appDir '.git')
    Remove-FolderQuietly -Path (Join-Path $appDir '.tmp')

    Copy-IfPresent (Join-Path $domainRoot 'checks') (Join-Path $facilitator 'checks')
    Copy-IfPresent (Join-Path $domainRoot 'solution') (Join-Path $facilitator 'solution')
    Copy-IfPresent (Join-Path $domainRoot 'roadmap') (Join-Path $facilitator 'roadmap')
    Copy-IfPresent (Join-Path $script:LegacyPromptDir "timeline-$Domain.json") (Join-Path $facilitator 'timeline.json')
    Copy-IfPresent (Join-Path $domainRoot 'history-report.json') (Join-Path $facilitator 'history-report.json')
    Copy-IfPresent (Join-Path $domainRoot 'history-units.json') (Join-Path $facilitator 'history-units.json')
    $Destination
}