# Builds HTTP-only contract suites from the Spike 6 history: one suite per revision (seed, T01..T24).
$script:ContractPortPrompt = Join-Path $PSScriptRoot 'prompts\legacy\contract-port.md'
$script:ContractPortEstimateUsd = 1.5
$script:PortableTestPattern = 'Repository\b|import com\.example\.\w+\.(?!.*Application)'
$script:AllContractRevisions = @('seed') + @(1..24 | ForEach-Object { 'T{0:d2}' -f $_ })

function Get-Spike6Revision {
    param([Parameter(Mandatory)][string]$Spike6History, [Parameter(Mandatory)][string]$TicketId)

    if ($TicketId -eq 'seed') {
        $sha = (& git -C $Spike6History rev-parse --verify -q "refs/tags/seed^{commit}") | Select-Object -First 1
        if (-not $sha) { throw 'No Spike 6 commit for seed' }
        return $sha
    }
    $messages = @(& git -C $Spike6History log --format='%H%x00%B%x01')
    $matching = foreach ($entry in (($messages -join "`n") -split "`u{1}")) {
        $parts = $entry.Trim() -split "`0", 2
        if ($parts.Count -eq 2 -and $parts[1] -match "(?m)^Ticket: $TicketId\s*$") { $parts[0] }
    }
    $matching = @($matching)
    if ($matching.Count -eq 1) { return $matching[0] }
    if ($matching.Count -eq 0) {
        # The earliest Spike 6 commits have no Ticket trailer; they are one commit per ticket in roadmap order.
        $position = [int]$TicketId.Substring(1)
        $linear = @(& git -C $Spike6History log --first-parent --reverse --format=%H)
        $untrailered = $position -lt $linear.Count -and -not ((& git -C $Spike6History log -1 --format=%B $linear[$position]) -match '(?m)^Ticket: ')
        if ($untrailered) { return $linear[$position] }
    }
    throw "No Spike 6 commit for $TicketId"
}

function Expand-RevisionSource {
    param([Parameter(Mandatory)][string]$Spike6History, [Parameter(Mandatory)][string]$Sha, [Parameter(Mandatory)][string]$Destination)

    New-Item -ItemType Directory -Path $Destination -Force | Out-Null
    $tarFile = "$Destination.tar"
    & git -C $Spike6History archive --format=tar -o $tarFile $Sha
    if ($LASTEXITCODE -ne 0) { throw "git archive of $Sha failed" }
    & tar -xf $tarFile -C $Destination
    if ($LASTEXITCODE -ne 0) { throw "tar extraction of $Sha failed" }
    Remove-Item -LiteralPath $tarFile -Force
    New-RunTempDirectory -WorkDir $Destination | Out-Null
}

function Test-SuiteNeedsPort {
    param([Parameter(Mandatory)][string]$WorkDir)

    $testRoot = Join-Path $WorkDir 'src\test'
    if (-not (Test-Path -LiteralPath $testRoot)) { return $false }
    foreach ($file in Get-ChildItem -LiteralPath $testRoot -Recurse -File -Filter *.java) {
        if ([IO.File]::ReadAllText($file.FullName) -match $script:PortableTestPattern) { return $true }
    }
    $false
}

# Everything the port session must leave alone: main sources and the build file.
function Get-ApplicationDigest {
    param([Parameter(Mandatory)][string]$WorkDir)

    $files = @(Get-ChildItem -LiteralPath (Join-Path $WorkDir 'src\main') -Recurse -File -ErrorAction SilentlyContinue) + @(Get-Item -LiteralPath (Join-Path $WorkDir 'pom.xml') -ErrorAction SilentlyContinue)
    ($files | Sort-Object FullName | ForEach-Object { (Get-FileHash -LiteralPath $_.FullName).Hash }) -join ''
}

function Get-FailingTestNames {
    param([string]$Output)

    @([regex]::Matches($Output, '(?m)^\[ERROR\]\s+(?:Run \d+: )?([A-Za-z_][\w$]*\.[\w$]+)(?=[:\s(])') | ForEach-Object { $_.Groups[1].Value } | Sort-Object -Unique)
}

function Get-OutputTail {
    param([string]$Output, [int]$Lines = 40)

    ($Output -split "`r?`n" | Select-Object -Last $Lines) -join "`n"
}

function Invoke-ContractProof {
    param([Parameter(Mandatory)][string]$WorkDir, [Parameter(Mandatory)][scriptblock]$ProofRunner)

    Invoke-WithEnvironment (Get-MavenTrustEnvironment) { & $ProofRunner -WorkDir $WorkDir }
}

function Write-PortFixPrompt {
    param([Parameter(Mandatory)][string]$Path, [string]$TestOutput)

    $text = @"
The tests do not pass yet. This is the output of ``mvn -q test``:

``````
$(Get-OutputTail -Output $TestOutput)
``````

Fix the tests under ``src/test`` only (never ``src/main``), run ``mvn -q test`` again and keep working until it passes. Tests may only use HTTP. Do not run any git commands. Do not ask questions; nobody will answer.
"@
    Write-PromptFile -Path $Path -Text $text
}

function Get-DroppedTestNames {
    param([string]$DroppedFile)

    if (-not (Test-Path -LiteralPath $DroppedFile)) { return @() }
    @(Get-Content -LiteralPath $DroppedFile | ForEach-Object { if ($_ -match '^\s*[-*]\s+(.+?)\s*:\s') { $Matches[1] } })
}

function Invoke-PortSession {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][string]$Revision)

    $title = Get-FreshSessionTitle -ExportDir $Context.ExportDir -BaseTitle "$($Context.Domain)-contract-$Revision"
    $promptFile = Join-Path $Context.PromptDir "$title.md"
    Write-PromptFile -Path $promptFile -Text ([IO.File]::ReadAllText($script:ContractPortPrompt))
    $session = Invoke-BudgetedLaunch -Launcher $Context.Launcher -BudgetDir $Context.BudgetDir -Estimate $script:ContractPortEstimateUsd `
        -LaunchArguments @{ WorkDir = $Context.WorkDir; PromptFile = $promptFile; Title = $title; ExportDir = $Context.ExportDir }

    $fixRound = 0
    while (-not ($proof = Invoke-ContractProof -WorkDir $Context.WorkDir -ProofRunner $Context.ProofRunner).Passed) {
        if ($fixRound -ge $script:MaxFixRounds) { return [pscustomobject]@{ Proof = $proof; Session = $session } }
        $fixRound++
        $fixFile = Join-Path $Context.PromptDir "$title-fix-$fixRound.md"
        Write-PortFixPrompt -Path $fixFile -TestOutput $proof.Output
        $session = Invoke-BudgetedLaunch -Launcher $Context.Launcher -BudgetDir $Context.BudgetDir -Estimate $script:ContractPortEstimateUsd `
            -LaunchArguments @{ WorkDir = $Context.WorkDir; PromptFile = $fixFile; Title = $title; ExportDir = $Context.ExportDir; ContinueSessionId = $session.SessionId }
    }
    [pscustomobject]@{ Proof = $proof; Session = $session }
}

function Assert-ProofPassed {
    param([Parameter(Mandatory)]$Proof, [Parameter(Mandatory)][string]$Domain, [Parameter(Mandatory)][string]$Revision)

    if ($Proof.Passed) { return }
    $names = @(Get-FailingTestNames -Output $Proof.Output)
    throw "Contract suite $Domain/$Revision fails on Spike 6 code at its own revision. Failing tests: $($names -join ', ')`n$(Get-OutputTail -Output $Proof.Output)"
}

function New-ContractRevision {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][string]$Revision)

    $sha = Get-Spike6Revision -Spike6History $Context.History -TicketId $Revision
    $workDir = Join-Path $Context.DomainRoot "work\contracts-$Revision"
    $target = Join-Path $Context.ContractsDir $Revision
    Remove-FolderQuietly -Path $workDir
    Remove-FolderQuietly -Path $target
    Expand-RevisionSource -Spike6History $Context.History -Sha $sha -Destination $workDir

    $ported = Test-SuiteNeedsPort -WorkDir $workDir
    $dropped = @()
    if ($ported) {
        $digestBefore = Get-ApplicationDigest -WorkDir $workDir
        $portContext = $Context + @{ WorkDir = $workDir }
        $outcome = Invoke-PortSession -Context $portContext -Revision $Revision
        Assert-IsolationAuditPassed -ExportPath $outcome.Session.ExportPath -AllowedRoot $workDir
        if ((Get-ApplicationDigest -WorkDir $workDir) -ne $digestBefore) { throw "Port session for $Revision changed the application sources or pom.xml" }
        $proof = $outcome.Proof
        $droppedFile = Join-Path $workDir 'dropped.md'
        $dropped = @(Get-DroppedTestNames -DroppedFile $droppedFile)
    }
    else {
        $proof = Invoke-ContractProof -WorkDir $workDir -ProofRunner $Context.ProofRunner
    }
    Assert-ProofPassed -Proof $proof -Domain $Context.Domain -Revision $Revision

    New-Item -ItemType Directory -Path $target -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $workDir 'src\test') -Destination (Join-Path $target 'src\test') -Recurse -ErrorAction SilentlyContinue
    if ($ported -and (Test-Path -LiteralPath (Join-Path $workDir 'dropped.md'))) { Copy-Item -LiteralPath (Join-Path $workDir 'dropped.md') -Destination (Join-Path $target 'dropped.md') }
    Save-JsonFile -Path (Join-Path $target 'meta.json') -Value ([pscustomobject]@{ Revision = $Revision; Sha = $sha; Ported = $ported; Dropped = @($dropped) })
    Remove-FolderQuietly -Path $workDir
    Write-Host "$($Context.Domain) contract $Revision ($($sha.Substring(0, 7))): $(if ($ported) { "ported, $($dropped.Count) dropped" } else { 'unchanged' }), proof green"
}

# A port session that strays outside its folder is discarded and redone in a fresh session.
function Invoke-ContractRevisionWithRetry {
    param([Parameter(Mandatory)][hashtable]$Context, [Parameter(Mandatory)][string]$Revision)

    for ($attempt = 1; ; $attempt++) {
        try { return New-ContractRevision -Context $Context -Revision $Revision }
        catch {
            if ($_.Exception.Message -notlike 'Isolation audit failed*' -or $attempt -ge $script:MaxUnitAttempts) { throw }
            Write-Host "$($Context.Domain) contract ${Revision}: $($_.Exception.Message.Split("`n")[1]); retrying in a fresh session"
        }
    }
}

function New-ContractSuites {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$Spike6LabRoot = $script:Spike6LabRoot,
        [string]$LabRoot = $script:DefaultLabRoot,
        [scriptblock]$Launcher = ${function:Invoke-CleanRun},
        [scriptblock]$ProofRunner = ${function:Invoke-SeedBuild},
        [string[]]$Revisions = $script:AllContractRevisions
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $budgetDir = Join-Path $LabRoot 'exports'
    $contractsDir = Join-Path $domainRoot 'contracts'
    $context = @{
        Domain = $Domain; DomainRoot = $domainRoot; ContractsDir = $contractsDir; History = Join-Path $Spike6LabRoot "$Domain\history"
        PromptDir = Join-Path $domainRoot 'prompts'; BudgetDir = $budgetDir; ExportDir = Join-Path $budgetDir "$Domain\contracts"
        Launcher = $Launcher; ProofRunner = $ProofRunner
    }
    New-Item -ItemType Directory -Path $contractsDir -Force | Out-Null

    foreach ($revision in $Revisions) {
        if (Test-Path -LiteralPath (Join-Path $contractsDir "$revision\meta.json")) { continue }
        Invoke-ContractRevisionWithRetry -Context $context -Revision $revision
    }

    $entries = @($Revisions | ForEach-Object { Get-Content -LiteralPath (Join-Path $contractsDir "$_\meta.json") -Raw | ConvertFrom-Json })
    Save-JsonFile -Path (Join-Path $contractsDir 'index.json') -Value $entries
    $entries
}
