# Copies the reused Spike 6 inputs (roadmap tickets, exercise ticket and checks) into the Spike 7 lab root.
function Copy-Spike6Inputs {
    param(
        [Parameter(Mandatory)][string]$Domain,
        [Parameter(Mandatory)][string]$Spike6LabRoot,
        [Parameter(Mandatory)][string]$LabRoot
    )
    $sources = [ordered]@{
        'roadmap\tickets.md'   = Join-Path $Spike6LabRoot "$Domain\roadmap\tickets.md"
        'roadmap\tickets-2.md' = Join-Path $Spike6LabRoot "$Domain\roadmap\tickets-2.md"
        'exercise\ticket.md'   = Join-Path $Spike6LabRoot "$Domain\exercise\ticket.md"
    }
    foreach ($file in Get-ChildItem -LiteralPath (Join-Path $Spike6LabRoot "$Domain\checks") -File) {
        $sources["checks\$($file.Name)"] = $file.FullName
    }
    $targets = $sources.Keys | ForEach-Object { Join-Path (Join-Path $LabRoot $Domain) $_ }
    foreach ($target in $targets) {
        if (Test-Path -LiteralPath $target) { throw "Refusing to overwrite existing file: $target" }
    }
    foreach ($relative in $sources.Keys) {
        $target = Join-Path (Join-Path $LabRoot $Domain) $relative
        New-Item -ItemType Directory -Path (Split-Path $target) -Force | Out-Null
        Copy-Item -LiteralPath $sources[$relative] -Destination $target
    }
}
