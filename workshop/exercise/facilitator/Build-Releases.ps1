param(
    [string]$Output = (Join-Path $PSScriptRoot 'releases')
)

$ErrorActionPreference = 'Stop'
$history = Join-Path (Split-Path $PSScriptRoot) 'participant\history.bundle'
$destination = [IO.Path]::GetFullPath($Output)
$tempRoot = Join-Path $env:TEMP 'opencode\bundle'
$work = Join-Path $tempRoot ('release-build-' + [guid]::NewGuid().ToString('N'))
$repository = Join-Path $work 'library'
$variables = @('GIT_AUTHOR_NAME', 'GIT_AUTHOR_EMAIL', 'GIT_AUTHOR_DATE', 'GIT_COMMITTER_NAME', 'GIT_COMMITTER_EMAIL', 'GIT_COMMITTER_DATE')
$previous = @{}
foreach ($name in $variables) { $previous[$name] = [Environment]::GetEnvironmentVariable($name, 'Process') }

function Invoke-Git {
    & git @args
    if ($LASTEXITCODE -ne 0) { throw "git failed (exit $LASTEXITCODE): $($args -join ' ')" }
}

try {
    New-Item -ItemType Directory -Force $work | Out-Null
    Invoke-Git -c core.autocrlf=false clone --quiet --branch ex-start $history $repository
    Invoke-Git -C $repository config core.autocrlf false
    $env:GIT_AUTHOR_NAME = $env:GIT_COMMITTER_NAME = 'Workshop facilitator'
    $env:GIT_AUTHOR_EMAIL = $env:GIT_COMMITTER_EMAIL = 'workshop@example.invalid'
    $patches = @('solution\part1.patch', 'step1\fix.patch', 'solution\part2.patch', 'solution\part3.patch')
    $messages = @('Add fee waivers', 'Fix reservation hold selection', 'Add waiver list and account closure', 'Add account statement')
    foreach ($step in 0..3) {
        $branch = "solution/step-$step"
        $env:GIT_AUTHOR_DATE = $env:GIT_COMMITTER_DATE = "2026-12-24T$($step + 17):00:00+00:00"
        Invoke-Git -C $repository switch --quiet -c $branch
        # The historical blobs contain CRLF and mixed line endings; the patches use LF.
        Invoke-Git -C $repository apply --index --ignore-space-change (Join-Path $PSScriptRoot $patches[$step])
        Invoke-Git -C $repository -c commit.gpgsign=false commit --quiet -m $messages[$step]
        Invoke-Git -C $repository bundle create (Join-Path $work "step-$step.bundle") "refs/heads/$branch"
    }
    New-Item -ItemType Directory -Force $destination | Out-Null
    foreach ($step in 0..3) {
        Copy-Item (Join-Path $work "step-$step.bundle") (Join-Path $destination "step-$step.bundle") -Force
    }
    Write-Host "Release bundles: $destination"
} finally {
    foreach ($name in $variables) { [Environment]::SetEnvironmentVariable($name, $previous[$name], 'Process') }
    if (Test-Path $work) { Remove-Item $work -Recurse -Force }
}
