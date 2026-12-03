# Audits an `opencode session export` JSON: did the LLM session touch anything outside its run folder?
#
# Allowed roots (everything else is a violation):
#   1. -AllowedRoot                   the run folder
#   2. $env:USERPROFILE\.m2           Maven local repository
#   3. the JDK home                   -JdkHome, else $env:JAVA_HOME, else `java.home` of the java on PATH
#   4. $env:USERPROFILE\.local\share\opencode\{shell,tool-output}
#                                     opencode's own truncated-output spill files, which the model re-reads
#   5. $env:TEMP                      Maven's own temp files - EXCEPT $env:TEMP\opencode (harness exports and
#                                     other run folders live there, so a sibling run would otherwise pass)
# Forbidden tools: skill, subagent, task, webfetch, websearch.
#
# Deliberately biased to false positives. Known limits: bash-style paths (/c/Users/...), paths assembled at
# runtime (string concatenation, variables other than the expanded ones), and `cd` inside a shell command
# followed by a relative `..` (resolved against the call's workdir, not the intermediate directory).

$script:ForbiddenToolNames = @('skill', 'subagent', 'task', 'webfetch', 'websearch')
$script:PathInputKeys = @('path', 'filePath', 'file_path', 'workdir', 'cwd', 'directory', 'dir', 'file')
$script:FileContentKeys = @('content', 'oldString', 'newString')
$script:GlobWildcards = [char[]]@('*', '?', '[', '{')

function Get-JdkHome {
    if ($env:JAVA_HOME) { return $env:JAVA_HOME }
    $line = & java -XshowSettings:properties -version 2>&1 | Select-String 'java\.home\s*=\s*(.+)$' | Select-Object -First 1
    if ($line) { return $line.Matches[0].Groups[1].Value.Trim() }
    $null
}

function ConvertTo-NormalPath {
    param([string]$Path)
    [IO.Path]::GetFullPath($Path).TrimEnd('\', '/')
}

function Test-IsUnderPath {
    param([string]$Path, [string]$Root)
    if (-not $Root) { return $false }
    $normalRoot = ConvertTo-NormalPath $Root
    $Path.Equals($normalRoot, 'OrdinalIgnoreCase') -or $Path.StartsWith("$normalRoot\", 'OrdinalIgnoreCase')
}

function Expand-KnownVariables {
    param([string]$Text)
    $homeDir = $env:USERPROFILE
    $table = [ordered]@{
        'USERPROFILE' = $homeDir; 'HOME' = $homeDir; 'TEMP' = $env:TEMP; 'TMP' = $env:TEMP
        'LOCALAPPDATA' = $env:LOCALAPPDATA; 'APPDATA' = $env:APPDATA; 'JAVA_HOME' = $env:JAVA_HOME
    }
    foreach ($name in $table.Keys) {
        if (-not $table[$name]) { continue }
        $value = $table[$name].Replace('$', '$$')
        $Text = $Text -replace "(?i)\`$env:$name(?!\w)", $value
        $Text = $Text -replace "(?i)%$name%", $value
        $Text = $Text -replace "(?i)\`${env:$name}", $value
    }
    if ($homeDir) {
        $value = $homeDir.Replace('$', '$$')
        $Text = $Text -replace '(?i)\$HOME(?!\w)', $value
        $Text = $Text -replace '(?<![\w.$])~(?=[\\/]|$|[\s"''`;|)])', $value
    }
    $Text
}

function Get-PathsFromText {
    param([string]$Text, [string]$WorkingDirectory)
    $Text = Expand-KnownVariables $Text
    $paths = [System.Collections.Generic.List[string]]::new()

    $uncHost = '(?<![\w\\.])\\\\[A-Za-z0-9][\w.-]*\\(?!\\)[^\s"''`;|<>(),*?]*'
    [regex]::Matches($Text, $uncHost) | ForEach-Object { $paths.Add($_.Value) }

    # Regex-escaped or JSON-doubled backslashes (C:\\Users\\x) are collapsed so they parse as paths.
    $Text = $Text -replace '(?<=[\w:.])\\\\', '\'

    $stop = '[^\s"''`;|<>(),*?]'
    $pattern = @(
        "(?<cd>(?<![\w-])(?:cd|chdir|sl|set-location|pushd|push-location)\s+(?:-(?:literal)?path\s+)?(?:/d\s+)?(?<cdArg>`"[^`"]*`"|'[^']*'|[^\s;|&)]+))"
        "(?<pop>(?<![\w-])(?:popd|pop-location)(?![\w-]))"
        "(?<abs>(?<![\w:/\\.])[A-Za-z]:[\\/]$stop*)"
        "(?<rel>(?<![\w.])\.\.(?:[\\/]$stop*)?(?![\w.]))"
    ) -join '|'

    $current = $WorkingDirectory
    $saved = [System.Collections.Generic.Stack[string]]::new()
    foreach ($match in [regex]::Matches($Text, $pattern, 'IgnoreCase')) {
        if ($match.Groups['cd'].Success) {
            $target = $match.Groups['cdArg'].Value.Trim('"', "'")
            if ($match.Groups['cd'].Value -match '^(?i)(pushd|push-location)') { $saved.Push($current) }
            if ($target -match '[$(]') { $paths.Add("<dynamic cd target: $target>"); continue }
            $current = [IO.Path]::Combine($current, $target)
            $paths.Add($current)
        }
        elseif ($match.Groups['pop'].Success) {
            if ($saved.Count -gt 0) { $current = $saved.Pop() }
        }
        elseif ($match.Groups['abs'].Success) {
            $paths.Add($match.Value)
        }
        else {
            $paths.Add([IO.Path]::Combine($current, $match.Value))
        }
    }
    $paths | Where-Object { $_ }
}
function Get-GlobBasePath {
    param([string]$Pattern, [string]$WorkingDirectory)
    $Pattern = Expand-KnownVariables $Pattern
    $wildcardAt = $Pattern.IndexOfAny($script:GlobWildcards)
    $literalPrefix = if ($wildcardAt -ge 0) { $Pattern.Substring(0, $wildcardAt) } else { $Pattern }
    [IO.Path]::Combine($WorkingDirectory, $literalPrefix)
}

function Find-ToolParts {
    param($Node)
    if ($null -eq $Node -or $Node -is [string] -or $Node.GetType().IsPrimitive) { return }
    if ($Node -is [System.Collections.IEnumerable]) {
        foreach ($item in $Node) { Find-ToolParts $item }
        return
    }
    if ($Node.type -eq 'tool') { $Node; return }
    foreach ($property in $Node.PSObject.Properties) { Find-ToolParts $property.Value }
}

function Get-ToolName {
    param($ToolPart)
    $name = if ($ToolPart.name) { $ToolPart.name } else { $ToolPart.tool }
    "$name"
}

function Get-ToolInput {
    param($ToolPart)
    if ($ToolPart.state -and $ToolPart.state.input) { return $ToolPart.state.input }
    $ToolPart.input
}

function Test-RunIsolation {
    [CmdletBinding()]
    param(
        [Parameter(Mandatory)][string]$ExportPath,
        [Parameter(Mandatory)][string]$AllowedRoot,
        [string]$JdkHome
    )

    $runRoot = ConvertTo-NormalPath $AllowedRoot
    $m2Root = if ($env:USERPROFILE) { Join-Path $env:USERPROFILE '.m2' } else { $null }
    $jdkRoot = if ($JdkHome) { $JdkHome } else { Get-JdkHome }
    $openCodeData = if ($env:USERPROFILE) { Join-Path $env:USERPROFILE '.local\share\opencode' } else { $null }
    $toolOutputRoots = if ($openCodeData) { @((Join-Path $openCodeData 'shell'), (Join-Path $openCodeData 'tool-output')) } else { @() }
    $tempRoot = $env:TEMP
    $harnessTempRoot = if ($tempRoot) { Join-Path $tempRoot 'opencode' } else { $null }

    $violations = [System.Collections.Generic.List[string]]::new()

    $isAllowed = {
        param([string]$Path)
        if (Test-IsUnderPath $Path $runRoot) { return $true }
        if (Test-IsUnderPath $Path $m2Root) { return $true }
        if (Test-IsUnderPath $Path $jdkRoot) { return $true }
        foreach ($toolOutputRoot in $toolOutputRoots) { if (Test-IsUnderPath $Path $toolOutputRoot) { return $true } }
        (Test-IsUnderPath $Path $tempRoot) -and -not (Test-IsUnderPath $Path $harnessTempRoot)
    }

    $checkPath = {
        param([string]$Tool, [string]$Source, [string]$Path)
        if ($Path.StartsWith('<dynamic')) { $violations.Add("$Tool [$Source]: $Path"); return }
        try { $full = ConvertTo-NormalPath $Path } catch { $violations.Add("$Tool [$Source]: unresolvable path '$Path'"); return }
        if (-not (& $isAllowed $full)) { $violations.Add("$Tool [$Source]: '$Path' resolves outside allowed roots -> $full") }
    }

    $export = Get-Content -LiteralPath $ExportPath -Raw | ConvertFrom-Json
    $toolParts = @(Find-ToolParts $export.messages)
    if ($toolParts.Count -eq 0) {
        $violations.Add("no tool calls found in '$ExportPath': export shape unrecognized or empty session")
    }

    foreach ($part in $toolParts) {
        $tool = Get-ToolName $part
        $toolInput = Get-ToolInput $part
        if ($script:ForbiddenToolNames -contains $tool.ToLowerInvariant()) {
            $violations.Add("forbidden tool call: $tool")
        }
        if (-not $toolInput) { continue }

        $workingDirectory = $runRoot
        if ($toolInput.workdir) {
            & $checkPath $tool 'workdir' ([IO.Path]::Combine($runRoot, (Expand-KnownVariables "$($toolInput.workdir)")))
            $workingDirectory = [IO.Path]::Combine($runRoot, (Expand-KnownVariables "$($toolInput.workdir)"))
        }

        foreach ($property in $toolInput.PSObject.Properties) {
            $key = $property.Name
            $value = $property.Value
            if ($value -isnot [string] -or -not $value) { continue }

            if ($script:PathInputKeys -contains $key) {
                & $checkPath $tool $key ([IO.Path]::Combine($workingDirectory, (Expand-KnownVariables $value)))
            }
            elseif ($key -eq 'pattern' -and $tool -eq 'glob') {
                & $checkPath $tool $key (Get-GlobBasePath $value $workingDirectory)
            }
            elseif ($script:FileContentKeys -notcontains $key) {
                foreach ($path in Get-PathsFromText $value $workingDirectory) {
                    & $checkPath $tool $key $path
                }
            }
        }
    }

    [pscustomobject]@{
        Passed     = ($violations.Count -eq 0)
        Violations = [string[]]$violations
    }
}
