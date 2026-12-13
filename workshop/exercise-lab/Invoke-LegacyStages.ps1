# Spike 7 entry points: the legacy seed stage and the start-score gate. Dot-source after Invoke-Stage.ps1 and Use-LegacyProfile.ps1.

function Get-LegacyBadPractices {
    ([IO.File]::ReadAllText((Join-Path $script:LegacyPromptDir 'bad-practices.md'))).Trim()
}

function Invoke-LegacySeedStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [scriptblock]$Launcher = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$ContractRunner
    )

    $spike6Seed = Read-SeedDocs -SeedDir (Join-Path (Join-Path $script:Spike6LabRoot $Domain) 'seed')
    $promptText = Get-SeedPrompt -Domain $Domain -ApiContract $spike6Seed.ApiDoc -ReadmeContract $spike6Seed.Readme `
        -Package $script:DomainPackages[$Domain] -BadPractices (Get-LegacyBadPractices)
    if (-not $ContractRunner) {
        $seedSuite = Get-ContractSuiteDir -LabRoot $LabRoot -Domain $Domain -Revision 'seed'
        $quotedSuite = $seedSuite.Replace("'", "''")
        $ContractRunner = [scriptblock]::Create("param(`$WorkDir) Test-ApiContract -WorkDir `$WorkDir -SuiteDir '$quotedSuite'")
    }
    Invoke-SeedStage -Domain $Domain -LabRoot $LabRoot -Launcher $Launcher -BuildRunner $BuildRunner -ContractRunner $ContractRunner -PromptText $promptText
}

function Get-PassingCheckNames {
    param([Parameter(Mandatory)][string]$HistoryDir, [Parameter(Mandatory)][string]$ChecksDir, [Parameter(Mandatory)][scriptblock]$CheckRunner)

    $clone = New-ScratchDirectory 'start-gate'
    Remove-Item -LiteralPath $clone -Recurse -Force
    try {
        New-StartClone -HistoryDir $HistoryDir -Destination $clone
        $run = & $CheckRunner -Repo $clone -ChecksDir $ChecksDir
        if (-not $run.Compiled) { throw "The checks do not compile on $HistoryDir at $($script:StartTag):`n$($run.LogTail)" }
        @($run.Results | Where-Object Passed | ForEach-Object Name | Sort-Object)
    }
    finally {
        Remove-FolderQuietly -Path $clone
    }
}

# The legacy start must pass exactly the checks the Spike 6 start passes, so the two measurements share one baseline.
function Invoke-LegacyStartScoreGate {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [scriptblock]$CheckRunner = ${function:Invoke-HiddenCheckRun}
    )

    $spike6Domain = Join-Path $script:Spike6LabRoot $Domain
    $checksDir = Join-Path $spike6Domain 'checks'
    $expected = @(Get-PassingCheckNames -HistoryDir (Join-Path $spike6Domain 'history') -ChecksDir $checksDir -CheckRunner $CheckRunner)
    $actual = @(Get-PassingCheckNames -HistoryDir (Join-Path (Join-Path $LabRoot $Domain) 'history') -ChecksDir $checksDir -CheckRunner $CheckRunner)
    [pscustomobject]@{
        Passed   = (($expected -join ',') -eq ($actual -join ','))
        Expected = $expected
        Actual   = $actual
    }
}
