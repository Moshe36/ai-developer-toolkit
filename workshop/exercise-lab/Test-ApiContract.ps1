# API contract gate: runs the agreed HTTP-only contract suite against a copy of a work dir.
# Dot-sourced by Invoke-Stage.ps1; relies on Get-MavenTrustEnvironment, Invoke-WithEnvironment and Invoke-MavenOfflineFirst from there.

$script:ContractOutputLines = 200

function Get-ContractSuiteDir {
    param([Parameter(Mandatory)][string]$LabRoot, [Parameter(Mandatory)][string]$Domain, [Parameter(Mandatory)][string]$Revision)

    Join-Path (Join-Path (Join-Path $LabRoot $Domain) 'contracts') $Revision
}

function Copy-ProjectWithoutTests {
    param([string]$WorkDir, [string]$Destination)

    New-Item -ItemType Directory -Path $Destination -Force | Out-Null
    $excludedFolders = @('target', '.tmp', '.git', (Join-Path $WorkDir 'src\test'))
    & robocopy $WorkDir $Destination /E /XD @excludedFolders /NFL /NDL /NJH /NJS /NP | Out-Null
    if ($LASTEXITCODE -ge 8) { throw "Copying $WorkDir failed (robocopy exit code $LASTEXITCODE)" }
}

function Get-FailedTestNames {
    param([string]$ProjectDir)

    $reports = Join-Path $ProjectDir 'target\surefire-reports'
    $failed = foreach ($file in Get-ChildItem $reports -Filter 'TEST-*.xml' -ErrorAction SilentlyContinue) {
        foreach ($case in ([xml](Get-Content $file.FullName -Raw)).SelectNodes('//testcase[failure or error]')) {
            '{0}.{1}' -f ($case.classname -split '\.' | Select-Object -Last 1), $case.name
        }
    }
    @($failed)
}

function Test-ApiContract {
    param([Parameter(Mandatory)][string]$WorkDir, [Parameter(Mandatory)][string]$SuiteDir)

    $scratch = Join-Path (Join-Path ([IO.Path]::GetTempPath()) 'opencode') "contract-$([guid]::NewGuid().ToString('N'))"
    try {
        Copy-ProjectWithoutTests -WorkDir $WorkDir -Destination $scratch
        Copy-Item -LiteralPath (Join-Path $SuiteDir 'src\test') -Destination (Join-Path $scratch 'src') -Recurse
        $maven = Invoke-WithEnvironment (Get-MavenTrustEnvironment) {
            Push-Location $scratch
            try {
                Invoke-MavenOfflineFirst {
                    param($ModeArguments)
                    $lines = @(& mvn -q @ModeArguments test 2>&1 | ForEach-Object { "$_" })
                    [pscustomobject]@{ ExitCode = $LASTEXITCODE; Log = ($lines -join "`n") }
                }
            }
            finally { Pop-Location }
        }
        [pscustomobject]@{ Passed = ($maven.ExitCode -eq 0); Output = $maven.Log; FailedTests = @(Get-FailedTestNames -ProjectDir $scratch) }
    }
    finally {
        Remove-Item -LiteralPath $scratch -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Write-ContractFixPrompt {
    param([Parameter(Mandatory)][string]$Path, [Parameter(Mandatory)]$Result)

    $tail = ($Result.Output -split "`r?`n" | Select-Object -Last $script:ContractOutputLines) -join "`n"
    $failedList = (@($Result.FailedTests) | ForEach-Object { "- $_" }) -join "`n"
    $text = @"
The agreed API contract tests fail. The API must stay exactly as agreed.

Failed tests:
$failedList

Output of the contract run (last $($script:ContractOutputLines) lines):

``````
$tail
``````

Fix the application so these tests pass, run ``mvn -q test`` again and keep working until it passes. Do not ask questions; nobody will answer. Do not run any git commands.
"@
    [IO.File]::WriteAllText($Path, $text, [Text.UTF8Encoding]::new($false))
}
