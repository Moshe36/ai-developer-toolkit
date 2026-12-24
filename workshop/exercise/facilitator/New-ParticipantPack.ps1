param(
    [Parameter(Mandatory = $true)]
    [string]$Output
)

$ErrorActionPreference = 'Stop'
$participant = Join-Path (Split-Path $PSScriptRoot) 'participant'
$destination = [IO.Path]::GetFullPath($Output)
if (Test-Path $destination) {
    throw "Output already exists: $destination"
}
if ($destination.StartsWith([IO.Path]::GetFullPath($participant) + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Output must be outside participant/.'
}
New-Item -ItemType Directory -Path $destination -Force | Out-Null
Copy-Item -Path (Join-Path $participant '*') -Destination $destination -Recurse -Force
$checks = Join-Path $destination 'scoring\checks'
New-Item -ItemType Directory -Path $checks -Force | Out-Null
Copy-Item (Join-Path $PSScriptRoot 'checks\HiddenChecks*.java') $checks
Copy-Item (Join-Path $PSScriptRoot 'checks\package.txt') $checks
Copy-Item (Join-Path $PSScriptRoot 'step1\HiddenChecksStep1Test.java') $checks
Write-Host "Participant pack: $destination"
