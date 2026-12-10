# Spike 7 complexity report: regex counts over src/main/java plus git history. Dot-source after Invoke-Stage.ps1.

function Get-MainJavaFiles {
    param([Parameter(Mandatory)][string]$Repo)

    $mainSources = Join-Path $Repo 'src\main\java'
    if (-not (Test-Path -LiteralPath $mainSources)) { return @() }
    @(Get-ChildItem -LiteralPath $mainSources -Recurse -Filter *.java -File)
}

function Get-MatchCount {
    param([string[]]$Texts, [string]$Pattern)

    @($Texts | ForEach-Object { [regex]::Matches($_, $Pattern, 'Multiline') }).Count
}

function Remove-GenericArguments {
    param([string]$TypeList)

    $current = $TypeList
    do {
        $previous = $current
        $current = [regex]::Replace($previous, '<[^<>]*>', '')
    } while ($current -ne $previous)
    $current
}

function Get-DeclaredInterfaceNames {
    param([string[]]$Texts)

    @($Texts | ForEach-Object { [regex]::Matches($_, '(?<!@)\binterface\s+(\w+)') } | ForEach-Object { $_.Groups[1].Value })
}

function Get-ImplementedTypeNames {
    param([string[]]$Texts)

    foreach ($text in $Texts) {
        foreach ($match in [regex]::Matches($text, '\bclass\s+\w+[^{;]*?\bimplements\s+([^{]+)\{')) {
            foreach ($type in (Remove-GenericArguments $match.Groups[1].Value) -split ',') {
                ($type.Trim() -split '\.' | Select-Object -Last 1)
            }
        }
    }
}

# Approximation: counts only `class ... implements` (not enums or records) and matches interfaces by simple name.
# Approximation: counts only `class ... implements` (not enums or records) and matches interfaces by simple name.
function Get-SingleImplementationInterfaceCount {
    param([string[]]$Texts)

    $implemented = @(Get-ImplementedTypeNames -Texts $Texts)
    @(Get-DeclaredInterfaceNames -Texts $Texts | Where-Object { $name = $_; @($implemented | Where-Object { $_ -eq $name }).Count -eq 1 }).Count
}

function Get-MergeCount {
    param([string]$Repo)

    & git -C $Repo rev-parse --verify -q "refs/tags/$($script:SeedTag)" *> $null
    $range = if ($LASTEXITCODE -eq 0) { "$($script:SeedTag)..HEAD" } else { 'HEAD' }
    [int](& git -C $Repo rev-list --merges --count $range)
}

function Get-DeclaredPackageCount {
    param([string[]]$Texts)

    @($Texts | ForEach-Object { [regex]::Match($_, '(?m)^\s*package\s+([\w.]+)\s*;').Groups[1].Value } | Where-Object { $_ } | Sort-Object -Unique).Count
}

# ConfigProperties counts @ConfigurationProperties classes and @Value("${...}") injections.
function Get-ComplexityReport {
    param(
        [Parameter(Mandatory)][string]$Repo,
        [scriptblock]$BuildRunner = ${function:Invoke-SeedBuild},
        [scriptblock]$QualityRunner = ${function:Measure-StaticQuality}
    )

    $files = @(Get-MainJavaFiles -Repo $Repo)
    $texts = @($files | ForEach-Object { [IO.File]::ReadAllText($_.FullName) })
    $build = & $BuildRunner -WorkDir $Repo
    $quality = & $QualityRunner -SourceDirectory (Join-Path $Repo 'src\main\java')
    [pscustomobject]@{
        MainFiles            = $files.Count
        MainLines            = @($files | ForEach-Object { [IO.File]::ReadAllLines($_.FullName).Count } | Measure-Object -Sum).Sum
        Interfaces           = @(Get-DeclaredInterfaceNames -Texts $texts).Count
        SingleImplInterfaces = Get-SingleImplementationInterfaceCount -Texts $texts
        AbstractClasses      = Get-MatchCount $texts '\babstract\s+class\b'
        EventListeners       = Get-MatchCount $texts '@(Transactional)?EventListener\b'
        Aspects              = Get-MatchCount $texts '@Aspect\b'
        CustomAnnotations    = Get-MatchCount $texts '@interface\s+\w+'
        ControllerAdvices    = Get-MatchCount $texts '@(Rest)?ControllerAdvice\b'
        ConfigProperties     = Get-MatchCount $texts '@ConfigurationProperties\b|@Value\(\s*"\$\{'
        Mappers              = Get-MatchCount $texts '\b(class|interface|record)\s+\w*(Mapper|Converter)\b'
        Packages             = Get-DeclaredPackageCount -Texts $texts
        TestMethods          = Get-TestMethodCount -Repo $Repo
        TestsPass            = [bool]$build.Passed
        CpdBlocks            = $quality.CpdBlocks
        PmdViolations        = $quality.PmdViolations
        Commits              = Get-CommitCountSinceSeed -Repo $Repo
        Merges               = Get-MergeCount -Repo $Repo
    }
}

function Format-MetricChange {
    param($Before, $After)

    if (($Before -is [ValueType]) -and ($Before -isnot [bool]) -and ($After -is [ValueType]) -and ($After -isnot [bool])) {
        $difference = $After - $Before
        if ($difference -gt 0) { "+$difference" } else { "$difference" }
    }
    elseif ("$Before" -eq "$After") { '0' } else { 'changed' }
}

function Compare-ComplexityReports {
    param([Parameter(Mandatory)]$Spike6, [Parameter(Mandatory)]$Spike7)

    $rows = foreach ($metric in $Spike6.PSObject.Properties.Name) {
        "| $metric | $($Spike6.$metric) | $($Spike7.$metric) | $(Format-MetricChange -Before $Spike6.$metric -After $Spike7.$metric) |"
    }
    (@('| Metric | Spike 6 | Spike 7 | Change |', '|---|---|---|---|') + $rows) -join "`n"
}
