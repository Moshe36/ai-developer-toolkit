# Workshop-owned links and the Copilot plugin are tracked separately from user configuration.
$script:workshopRoot = Join-Path $userHome '.ai-developer-toolkit'
$script:workshopManifestPath = Join-Path $script:workshopRoot 'workshop-manifest.json'
$script:workshopSources = Join-Path $script:workshopRoot 'frameworks'

function Get-WorkshopCopilotHome {
    if ($env:COPILOT_HOME) { return $env:COPILOT_HOME }
    return (Join-Path $userHome '.copilot')
}

function Get-WorkshopOpenCodeHome {
    if ($env:XDG_CONFIG_HOME) { return (Join-Path $env:XDG_CONFIG_HOME 'opencode') }
    return (Join-Path $userHome '.config\opencode')
}

function Get-WorkshopManifest {
    if (Test-Path -LiteralPath $script:workshopManifestPath) {
        $manifest = Get-Content -LiteralPath $script:workshopManifestPath -Raw | ConvertFrom-Json
        if ($manifest.Version -ne 1 -or $manifest.CopilotHome -ne (Get-WorkshopCopilotHome) -or
            $manifest.OpenCodeHome -ne (Get-WorkshopOpenCodeHome)) {
            throw 'Manifest belongs to a different configuration home or has an unsupported version.'
        }
        if (-not $manifest.PSObject.Properties['Suspended']) { $manifest | Add-Member -NotePropertyName Suspended -NotePropertyValue @() }
        return $manifest
    }
    return [pscustomobject]@{
        Version = 1
        CopilotHome = Get-WorkshopCopilotHome
        OpenCodeHome = Get-WorkshopOpenCodeHome
        CopilotPluginOwned = $false
        Links = @()
        Suspended = @()
        Framework = ''
    }
}

function Save-WorkshopManifest($manifest) {
    New-Item -ItemType Directory -Force -Path $script:workshopRoot | Out-Null
    $manifest | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath $script:workshopManifestPath -Encoding UTF8
}

function Get-WorkshopCopilotPlugin {
    $json = & copilot plugin list --json
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect Copilot plugins.' }
    $plugins = $json | ConvertFrom-Json
    return @(@($plugins) | Where-Object { $_.name -eq 'superpowers' -and $_.source -eq 'installed' })
}

function Install-WorkshopCopilotPlugin {
    if (-not (Get-Command copilot -ErrorAction SilentlyContinue)) {
        Write-Log 'SKIP' 'Copilot Superpowers plugin' 'Copilot CLI not found; install it and re-run setup to add the plugin.'
        return
    }
    $manifest = Get-WorkshopManifest
    $plugins = @(Get-WorkshopCopilotPlugin)
    if ($plugins.Count -gt 0) {
        Write-Log 'SKIP' 'Copilot Superpowers plugin already installed' 'Existing enablement was left unchanged.'
        return
    }
    $source = Join-Path $script:workshopSources 'superpowers'
    if (-not (Test-Path -LiteralPath (Join-Path $source '.claude-plugin\plugin.json'))) { throw 'Superpowers checkout unavailable.' }
    & copilot plugin install $source
    if ($LASTEXITCODE -ne 0) { throw 'Copilot plugin install failed.' }
    $manifest.CopilotPluginOwned = $true
    Save-WorkshopManifest $manifest
    & copilot plugin disable superpowers
    if ($LASTEXITCODE -ne 0) { throw 'Plugin installed but could not be disabled; disable it before switching.' }
    Write-Log 'OK' 'Copilot Superpowers plugin installed and disabled'
}

function Add-WorkshopLink($links, $path, $target) {
    if (-not (Test-Path -LiteralPath $target)) { throw "Framework source missing: $target" }
    $links.Add([pscustomobject]@{ Path = $path; Target = $target })
}

function Add-WorkshopSkills($links, $source, $destination) {
    if (-not (Test-Path -LiteralPath $source -PathType Container)) { throw "Skills directory missing: $source" }
    foreach ($skill in Get-ChildItem -LiteralPath $source -Directory) {
        if (Test-Path -LiteralPath (Join-Path $skill.FullName 'SKILL.md')) {
            # Keep each skill directory real for consistent discovery across harnesses.
            foreach ($item in Get-ChildItem -LiteralPath $skill.FullName -Force) {
                $name = if ($item.Name -ieq 'SKILL.md') { 'SKILL.md' } else { $item.Name }
                Add-WorkshopLink $links (Join-Path (Join-Path $destination $skill.Name) $name) $item.FullName
            }
        }
    }
}

function Add-WorkshopAgents($links, $source, $destination) {
    if (-not (Test-Path -LiteralPath $source -PathType Container)) { throw "Agents directory missing: $source" }
    foreach ($agent in Get-ChildItem -LiteralPath $source -Filter '*.md' -File) {
        if ($agent.Name -eq 'README.md') { continue }
        Add-WorkshopLink $links (Join-Path $destination $agent.Name) $agent.FullName
    }
}

function Get-WorkshopLinks($framework) {
    $links = [System.Collections.Generic.List[object]]::new()
    $openCode = Get-WorkshopOpenCodeHome
    $copilot = Get-WorkshopCopilotHome
    switch ($framework) {
        'moshe' {
            Add-WorkshopLink $links (Join-Path $openCode 'AGENTS.md') (Join-Path $repo 'instructions\SHARED.md')
            Add-WorkshopLink $links (Join-Path $copilot 'copilot-instructions.md') (Join-Path $repo 'instructions\SHARED.md')
            Add-WorkshopSkills $links (Join-Path $repo 'skills') (Join-Path $openCode 'skills')
            Add-WorkshopSkills $links (Join-Path $repo 'skills') (Join-Path $copilot 'skills')
            Add-WorkshopAgents $links (Join-Path $repo 'agents') (Join-Path $openCode 'agents')
            Add-WorkshopAgents $links (Join-Path $repo 'agents') (Join-Path $copilot 'agents')
        }
        'superpowers' {
            $source = Join-Path $script:workshopSources 'superpowers'
            Add-WorkshopLink $links (Join-Path $openCode 'plugins\superpowers.js') (Join-Path $source '.opencode\plugins\superpowers.js')
        }
        'agentcraft' {
            $source = Join-Path $script:workshopSources 'td-agentcraft-kit\.apm'
            $rules = Join-Path $source 'instructions\engineering-workflow.instructions.md'
            Add-WorkshopLink $links (Join-Path $openCode 'AGENTS.md') $rules
            Add-WorkshopLink $links (Join-Path $copilot 'instructions\agentcraft.instructions.md') $rules
            Add-WorkshopSkills $links (Join-Path $source 'skills') (Join-Path $openCode 'skills')
            Add-WorkshopSkills $links (Join-Path $source 'skills') (Join-Path $copilot 'skills')
            Add-WorkshopAgents $links (Join-Path $source 'agents') (Join-Path $openCode 'agents')
            Add-WorkshopAgents $links (Join-Path $source 'agents') (Join-Path $copilot 'agents')
        }
    }
    return $links.ToArray()
}

function Test-WorkshopOwnedLink($entry) {
    $item = Get-Item -LiteralPath $entry.Path -Force -ErrorAction SilentlyContinue
    return ($null -ne $item -and $item.LinkType -eq 'SymbolicLink' -and $item.Target -eq $entry.Target)
}

function Test-WorkshopRepoLink($path) {
    $item = Get-Item -LiteralPath $path -Force -ErrorAction SilentlyContinue
    if (-not $item -or $item.LinkType -notin @('SymbolicLink', 'Junction')) { return $false }
    return ([string](@($item.Target)[0])).StartsWith("$repo\", [StringComparison]::OrdinalIgnoreCase)
}

function Get-WorkshopSetupLinks {
    @($links | Where-Object { Test-WorkshopRepoLink $_.link })
}

function Test-WorkshopSetupLinkPath($path) {
    @(Get-WorkshopSetupLinks | Where-Object { $_.link -eq $path }).Count -gt 0
}

function Remove-WorkshopLink($path) {
    if ((Get-Item -LiteralPath $path -Force).PSIsContainer) { [System.IO.Directory]::Delete($path) }
    else { [System.IO.File]::Delete($path) }
}

function Suspend-WorkshopSetupLinks($manifest) {
    foreach ($entry in @(Get-WorkshopSetupLinks)) {
        Remove-WorkshopLink $entry.link
        $manifest.Suspended = @($manifest.Suspended | Where-Object { $_.Path -ne $entry.link }) +
            @([pscustomobject]@{ Path = $entry.link; Target = $entry.target })
        Save-WorkshopManifest $manifest
        Write-Log 'INFO' 'Suspended setup link to this repo' $entry.link
    }
}

function Restore-WorkshopSuspendedLinks($manifest) {
    $remaining = @()
    foreach ($entry in @($manifest.Suspended)) {
        if (Get-Item -LiteralPath $entry.Path -Force -ErrorAction SilentlyContinue) {
            $remaining += $entry
            Write-Log 'SKIP' 'Suspended setup link not restored; path is in use' $entry.Path
            continue
        }
        New-Item -ItemType Directory -Force -Path (Get-ParentPath $entry.Path) | Out-Null
        New-Item -ItemType SymbolicLink -Path $entry.Path -Target $entry.Target | Out-Null
        Write-Log 'INFO' 'Restored setup link to this repo' $entry.Path
    }
    $manifest.Suspended = @($remaining)
    Save-WorkshopManifest $manifest
}

function Restore-WorkshopSetup {
    $manifest = Get-WorkshopManifest
    $hasWorkshopState = [bool]$manifest.Framework -or @($manifest.Links).Count -gt 0 -or @($manifest.Suspended).Count -gt 0
    if ($hasWorkshopState -and $manifest.Framework -ne 'moshe') { Switch-WorkshopFramework 'moshe' }
}

function Switch-WorkshopFramework($framework) {
    $manifest = Get-WorkshopManifest
    $desired = @(Get-WorkshopLinks $framework)
    $oldLinks = @($manifest.Links)
    foreach ($entry in $oldLinks) {
        if ((Get-Item -LiteralPath $entry.Path -Force -ErrorAction SilentlyContinue) -and -not (Test-WorkshopOwnedLink $entry)) {
            throw "Managed link was changed; refusing to remove it: $($entry.Path)"
        }
    }
    foreach ($entry in $desired) {
        $underOldLink = @($oldLinks | Where-Object { $entry.Path.StartsWith($_.Path + '\', [StringComparison]::OrdinalIgnoreCase) }).Count -gt 0
        if ((Get-Item -LiteralPath $entry.Path -Force -ErrorAction SilentlyContinue) -and
            @($oldLinks | Where-Object { $_.Path -eq $entry.Path }).Count -eq 0 -and -not $underOldLink -and
            -not (Test-WorkshopSetupLinkPath $entry.Path)) {
            throw "Unmanaged file or link already exists: $($entry.Path)"
        }
    }
    $plugins = @()
    if (Get-Command copilot -ErrorAction SilentlyContinue) { $plugins = @(Get-WorkshopCopilotPlugin) }
    elseif ($manifest.CopilotPluginOwned -or $framework -eq 'superpowers') { throw 'Copilot CLI is required to switch its Superpowers plugin.' }
    if ($plugins.Count -gt 0 -and -not $manifest.CopilotPluginOwned) {
        throw 'An unmanaged Copilot Superpowers plugin exists. Remove or manage it yourself before switching.'
    }
    if ($framework -eq 'superpowers' -and ($plugins.Count -ne 1 -or -not $manifest.CopilotPluginOwned)) {
        throw 'Prepare the workshop first with -FrameworksOnly to install the Copilot plugin.'
    }
    if ($plugins.Count -gt 0 -and $manifest.CopilotPluginOwned) {
        & copilot plugin disable superpowers
        if ($LASTEXITCODE -ne 0) { throw 'Could not disable the Copilot Superpowers plugin.' }
    }
    foreach ($entry in $oldLinks) {
        if (Test-WorkshopOwnedLink $entry) {
            $item = Get-Item -LiteralPath $entry.Path -Force
            if ($item.PSIsContainer) { [System.IO.Directory]::Delete($entry.Path) }
            else { [System.IO.File]::Delete($entry.Path) }
        }
        $manifest.Links = @($manifest.Links | Where-Object { $_.Path -ne $entry.Path })
        $manifest.Framework = ''
        Save-WorkshopManifest $manifest
    }
    if ($framework -eq 'moshe') { Restore-WorkshopSuspendedLinks $manifest }
    else { Suspend-WorkshopSetupLinks $manifest }
    foreach ($entry in $desired) {
        New-Item -ItemType Directory -Force -Path (Get-ParentPath $entry.Path) | Out-Null
        if (Test-WorkshopSetupLinkPath $entry.Path) { Remove-WorkshopLink $entry.Path }
        $manifest.Links = @($manifest.Links) + @($entry)
        $manifest.Framework = ''
        Save-WorkshopManifest $manifest
        New-Item -ItemType SymbolicLink -Path $entry.Path -Target $entry.Target | Out-Null
    }
    if ($framework -eq 'superpowers') {
        & copilot plugin enable superpowers
        if ($LASTEXITCODE -ne 0) { throw 'Could not enable the Copilot Superpowers plugin.' }
    }
    $manifest.Framework = $framework
    Save-WorkshopManifest $manifest
    Write-Log 'OK' "Selected $framework" 'Only workshop-managed configuration was switched; review other global and project instructions and plugins.'
    if ($framework -eq 'speckit') { Write-Log 'INFO' 'Spec Kit requires project initialization; switching does not remove generated project files.' }
}
