# Stage functions of the simulated-history pipeline (S0 seed now; S1-S4 are added as their tasks land).
#
# Every LLM launch goes through a -Launcher scriptblock (default: Invoke-CleanRun) so the orchestration can be
# unit-tested with a stub. Same for the Maven build (-BuildRunner).
#
# Layout under -LabRoot (default C:\Users\moshemoa\exercise-lab):
#   <domain>\seed\                    the seed repo (git, one commit "Initial seed", tag `seed`)
#   <domain>\prompts\                 rendered prompts; kept outside the seed so the agent never sees them
#   exports\<domain>\<stage>\         session exports, one file per session (<domain>-<stage>-<name>.json).
#                                     exports\ is the single budget dir of the whole spike: the $50 cap is global
#                                     because Get-SpentCost is recursive.

. (Join-Path $PSScriptRoot 'Invoke-CleanRun.ps1')
. (Join-Path $PSScriptRoot 'Budget.ps1')
. (Join-Path $PSScriptRoot 'Test-RunIsolation.ps1')

$script:DefaultLabRoot = 'C:\Users\moshemoa\exercise-lab'
$script:SeedPromptTemplate = Join-Path $PSScriptRoot 'prompts\s0-seed.md'
$script:SessionEstimateUsd = 1.00
$script:BudgetCapUsd = 50
$script:MaxFixRounds = 2
$script:MinMainClasses = 8
$script:MaxMainClasses = 10
$script:BuildOutputLinesInFixPrompt = 200

$script:SeedDomains = @{
    tasks   = @{
        Name        = 'task tracker'
        Description = 'Members and tasks. A member has a name and an email address. A task has a title, a status (TODO, IN_PROGRESS or DONE; new tasks start as TODO) and an optional assignee, who is a member. Clients can create and list members, create, list and fetch tasks, change a task''s status and assign a task to a member.'
    }
    library = @{
        Name        = 'library lending'
        Description = 'Books, copies, members and simple lending. A book has a title and an author and can have several physical copies; each copy has a status (AVAILABLE or CHECKED_OUT). A member has a name and an email address. Clients can create and list books and members, add copies to a book, check out an available copy to a member (checkout) and return a checked-out copy (return).'
    }
}

function Get-SeedPrompt {
    param([Parameter(Mandatory)][string]$Domain)

    $domainInfo = $script:SeedDomains[$Domain]
    if (-not $domainInfo) { throw "Unknown domain '$Domain'" }
    [IO.File]::ReadAllText($script:SeedPromptTemplate).
        Replace('{{DOMAIN_DESCRIPTION}}', $domainInfo.Description).
        Replace('{{DOMAIN}}', $domainInfo.Name)
}

function Get-MainClassCount {
    param([Parameter(Mandatory)][string]$SeedDir)

    $mainSources = Join-Path $SeedDir 'src\main\java'
    if (-not (Test-Path -LiteralPath $mainSources)) { return 0 }
    @(Get-ChildItem -LiteralPath $mainSources -Recurse -Filter *.java -File).Count
}

function Invoke-SeedBuild {
    param([Parameter(Mandatory)][string]$WorkDir)

    Push-Location $WorkDir
    try {
        $outputLines = @(& mvn -q test 2>&1 | ForEach-Object { "$_" })
        [pscustomobject]@{ Passed = ($LASTEXITCODE -eq 0); Output = ($outputLines -join "`n") }
    }
    finally {
        Pop-Location
    }
}

function Invoke-BudgetedLaunch {
    param(
        [Parameter(Mandatory)][scriptblock]$Launcher,
        [Parameter(Mandatory)][hashtable]$LaunchArguments,
        [Parameter(Mandatory)][string]$BudgetDir
    )

    $reservationId = Request-Budget -ExportDir $BudgetDir -Estimate $script:SessionEstimateUsd -Cap $script:BudgetCapUsd
    if (-not $reservationId) {
        throw "Cost budget refused: another `$$($script:SessionEstimateUsd) session would cross the `$$($script:BudgetCapUsd) cap (spent so far: `$$(Get-SpentCost -ExportDir $BudgetDir))"
    }
    try {
        & $Launcher @LaunchArguments
    }
    finally {
        Complete-Budget -ExportDir $BudgetDir -ReservationId $reservationId
    }
}

function Write-SeedFixPrompt {
    param([string]$Path, [string]$BuildOutput)

    $tail = ($BuildOutput -split "`r?`n" | Select-Object -Last $script:BuildOutputLinesInFixPrompt) -join "`n"
    $text = @"
The build is failing. This is the output of ``mvn -q test``:

``````
$tail
``````

Fix the problem, run ``mvn -q test`` again and keep working until it passes. Keep the application within the original requirements. Do not ask questions; nobody will answer. Do not run any git commands.
"@
    [IO.File]::WriteAllText($Path, $text, [Text.UTF8Encoding]::new($false))
}

function Add-MissingGitignoreEntries {
    param([string]$SeedDir, [string[]]$Entries)

    $gitignore = Join-Path $SeedDir '.gitignore'
    $existing = if (Test-Path -LiteralPath $gitignore) { @(Get-Content -LiteralPath $gitignore) } else { @() }
    $missing = @($Entries | Where-Object { $_ -notin $existing })
    if ($missing.Count -gt 0) { Add-Content -LiteralPath $gitignore -Value $missing }
}

function Save-SeedCommit {
    param([Parameter(Mandatory)][string]$SeedDir)

    if (Test-Path -LiteralPath (Join-Path $SeedDir '.git')) { throw "The seed author already created a git repository in $SeedDir" }
    Add-MissingGitignoreEntries -SeedDir $SeedDir -Entries @('target/', '.tmp/')
    $identity = @('-c', 'user.name=exercise-lab', '-c', 'user.email=exercise-lab@localhost', '-c', 'core.autocrlf=false')
    & git -C $SeedDir init -q -b main
    & git -C $SeedDir @identity add -A
    & git -C $SeedDir @identity commit -q -m 'Initial seed'
    if ($LASTEXITCODE -ne 0) { throw "git commit failed in $SeedDir" }
    & git -C $SeedDir tag seed
}

function Assert-SeedFolderIsFree {
    param([string]$SeedDir)

    if ((Test-Path -LiteralPath $SeedDir) -and @(Get-ChildItem -LiteralPath $SeedDir -Force).Count -gt 0) {
        throw "Seed folder is not empty: $SeedDir (delete it to regenerate the seed)"
    }
    New-Item -ItemType Directory -Path $SeedDir -Force | Out-Null
}

function Assert-IsolationAuditPassed {
    param([string]$ExportPath, [string]$AllowedRoot)

    $audit = Test-RunIsolation -ExportPath $ExportPath -AllowedRoot $AllowedRoot
    if (-not $audit.Passed) {
        throw "Seed isolation audit failed:`n$(@($audit.Violations) -join "`n")"
    }
}

function Invoke-SeedStage {
    param(
        [Parameter(Mandatory)][ValidateSet('tasks', 'library')][string]$Domain,
        [string]$LabRoot = $script:DefaultLabRoot,
        [scriptblock]$Launcher = ${function:Invoke-CleanRun},
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild}
    )

    $domainRoot = Join-Path $LabRoot $Domain
    $seedDir = Join-Path $domainRoot 'seed'
    $promptDir = Join-Path $domainRoot 'prompts'
    $budgetDir = Join-Path $LabRoot 'exports'
    $exportDir = Join-Path $budgetDir "$Domain\s0"
    $title = "$Domain-s0-seed"

    Assert-SeedFolderIsFree -SeedDir $seedDir
    New-Item -ItemType Directory -Path $promptDir -Force | Out-Null
    $seedPromptFile = Join-Path $promptDir 's0-seed.md'
    [IO.File]::WriteAllText($seedPromptFile, (Get-SeedPrompt -Domain $Domain), [Text.UTF8Encoding]::new($false))

    # The agent's own `mvn` inherits this too, so a corporate TLS proxy does not break dependency downloads.
    $mavenEnvironment = @{ MAVEN_OPTS = "$env:MAVEN_OPTS -Djavax.net.ssl.trustStoreType=Windows-ROOT".Trim() }
    $null = Invoke-WithEnvironment $mavenEnvironment {
        $launchArguments = @{ WorkDir = $seedDir; PromptFile = $seedPromptFile; Title = $title; ExportDir = $exportDir }
        $session = Invoke-BudgetedLaunch -Launcher $Launcher -LaunchArguments $launchArguments -BudgetDir $budgetDir

        $fixRound = 0
        while (-not ($build = & $BuildRunner -WorkDir $seedDir).Passed) {
            if ($fixRound -ge $script:MaxFixRounds) {
                throw "Seed build is still red after $($script:MaxFixRounds) fix rounds:`n$($build.Output)"
            }
            $fixRound++
            $fixPromptFile = Join-Path $promptDir "s0-fix-$fixRound.md"
            Write-SeedFixPrompt -Path $fixPromptFile -BuildOutput $build.Output
            $fixArguments = @{
                WorkDir = $seedDir; PromptFile = $fixPromptFile; Title = $title; ExportDir = $exportDir
                ContinueSessionId = $session.SessionId
            }
            $session = Invoke-BudgetedLaunch -Launcher $Launcher -LaunchArguments $fixArguments -BudgetDir $budgetDir
        }

        Assert-IsolationAuditPassed -ExportPath $session.ExportPath -AllowedRoot $seedDir
        Save-SeedCommit -SeedDir $seedDir

        $mainClassCount = Get-MainClassCount -SeedDir $seedDir
        if ($mainClassCount -lt $script:MinMainClasses -or $mainClassCount -gt $script:MaxMainClasses) {
            Write-Warning "$Domain seed has $mainClassCount main classes, expected $($script:MinMainClasses)-$($script:MaxMainClasses)"
        }
        Write-Host "$Domain seed: $mainClassCount main classes, green after $fixRound fix round(s), session cost `$$($session.Cost), $($session.Minutes) min"
    }
    $seedDir
}
