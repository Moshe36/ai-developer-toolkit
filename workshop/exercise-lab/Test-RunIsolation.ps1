# Audits an `opencode session export` JSON: did the LLM session touch anything outside its run folder?
#
# Allowed roots (everything else is a violation, including every path under the real $env:TEMP):
#   1. -AllowedRoot                   the run folder. Invoke-CleanRun points the session's TEMP/TMP at
#                                     <run folder>\.tmp, so legitimate temp files are already inside it.
#   2. $env:USERPROFILE\.m2           Maven local repository
#   3. the JDK home                   -JdkHome, else $env:JAVA_HOME, else `java.home` of the java on PATH
#   4. $env:USERPROFILE\.local\share\opencode\{shell,tool-output}
#                                     opencode's own truncated-output spill files. Only the `read` tool may
#                                     open one file in these dirs (directly, or in one per-project subfolder);
#                                     no listing, grep, glob or shell.
# Forbidden tools: skill, subagent, task, webfetch, websearch (flagged even when the call errored).
# Allowed tools: read, glob, grep, edit, write, shell (the tools the Spike 6 sessions used); any other tool is flagged.
# A read of a spill file is allowed only when the file name appeared in the output of an earlier tool call of the same export.
# Tool calls that did not execute (`executed: false`, status `error`) are otherwise ignored.
#
# A path is judged by where it resolves, regardless of the operation: a recursive listing, grep or glob whose
# base is an ancestor of the run folder (or anywhere outside it) is outside the allowed roots and is flagged.
# Detected in shell commands and every other string input except file content: drive paths, drive-less rooted
# paths (\Users\x, /Users/x), /c/Users style paths, UNC, file: URIs, -Path:C:\x forms, `..` segments and
# `~`/$HOME/$env:USERPROFILE/$env:TEMP/%TEMP% expansions. `cd`/`pushd`/`popd` are tracked inside a command.
#
# Deliberately biased to false positives (e.g. `$env:TEMP` in a command is flagged: it expands to the
# auditor's real TEMP, although inside the run it points at <run folder>\.tmp). Known limits: paths assembled
# at runtime (string concatenation, variables other than the expanded ones), and drive-less rooted paths
# with a single unknown segment (`/foo`), which cannot be told apart from command switches.
# A lone `/` in command text is not a path (markdown, division, here-string content); a lone `\` still is,
# except a regex-escaped pipe (`\|`, no space between the backslash and the pipe).

$script:ForbiddenToolNames = @('skill', 'subagent', 'task', 'webfetch', 'websearch')
$script:AllowedToolNames = @('read', 'glob', 'grep', 'edit', 'write', 'shell')
$script:PathInputKeys = @('path', 'filePath', 'file_path', 'workdir', 'cwd', 'directory', 'dir', 'file')
$script:FileContentKeys = @('content', 'oldString', 'newString')
$script:GlobWildcards = [char[]]@('*', '?', '[', '{')
$script:PathStop = '[^\s"''`;|<>(),*?]'
$script:KnownRootedNames = 'users|windows|tmp|etc|home|mnt|var|usr|opt|proc|exercise-lab|exercise-runs'

function Get-JdkHome {
    if ($env:JAVA_HOME) { return $env:JAVA_HOME }
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) { return $null }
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

# A file directly in the spill dir, or in one per-project subfolder of it (shell\<projectID>\sh_x.out).
function Test-IsSpillFile {
    param([string]$Path, [string]$Directory)
    if (-not $Directory) { return $false }
    $normalDirectory = ConvertTo-NormalPath $Directory
    if (-not (Test-IsUnderPath $Path $normalDirectory)) { return $false }
    $relativeSegments = $Path.Substring($normalDirectory.Length).Trim('\').Split('\')
    $relativeSegments.Count -in 1, 2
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

function Convert-FileUris {
    param([string]$Text)
    $Text = $Text -replace '(?i)file:///([A-Za-z]:)', '$1'
    $Text = $Text -replace '(?i)file:///(?![A-Za-z]:)', '/'
    $Text = $Text -replace '(?i)file://(?!/)', '\\'
    $Text -replace '\\\\[?.]\\', ''
}

function Resolve-TextPath {
    param([string]$Token, [string]$Base)
    $Token = (Convert-FileUris $Token).Trim('"', "'")
    $drive = if ($Base -match '^[A-Za-z]:') { $Base.Substring(0, 2) } else { '' }
    if ($Token -match '^/([A-Za-z])(?=[\\/]|$)') { $Token = $Token -replace '^/([A-Za-z])', '$1:' }
    elseif ($Token -match '^[\\/](?![\\/])') { $Token = "$drive$Token" }
    [IO.Path]::Combine($Base, $Token)
}

function Get-PathsFromText {
    param([string]$Text, [string]$WorkingDirectory)
    $Text = Convert-FileUris (Expand-KnownVariables $Text)
    $paths = [System.Collections.Generic.List[string]]::new()
    $stop = $script:PathStop

    $uncHost = "(?<![\w\\.])\\\\[A-Za-z0-9][\w.-]*\\(?!\\)$stop*"
    [regex]::Matches($Text, $uncHost) | ForEach-Object { $paths.Add($_.Value) }

    # Regex-escaped or JSON-doubled backslashes (C:\\Users\\x, \\Users\\x) are collapsed so they parse as paths.
    $Text = $Text -replace '(?<![\w\\])\\\\(?=[\w.$~-]+\\\\)', '\'
    $Text = $Text -replace '(?<=[\w:.])\\\\', '\'

    $pattern = @(
        "(?<cd>(?<![\w-])(?:cd|chdir|sl|set-location|pushd|push-location)\s+(?:-(?:literal)?path[\s:]\s*)?(?:/d\s+)?(?<cdArg>`"[^`"]*`"|'[^']*'|[^\s;|&)]+))"
        "(?<pop>(?<![\w-])(?:popd|pop-location)(?![\w-]))"
        "(?<abs>(?<![\w/\\.])[A-Za-z]:[\\/]$stop*)"
        "(?<rooted>(?<![\w./\\)>$])(?:/(?:(?:$($script:KnownRootedNames))(?![\w.-])|[A-Za-z](?=/))|\\(?:$($script:KnownRootedNames)|[\w.$~-]{2,}\\[\w.$~-]{2,})(?![\w.-]))$stop*)"
        "(?<driveBare>(?<=[\s`"'])[A-Za-z]:(?=[\s`"']|$))"
        "(?<lone>(?<=(?:\s|^)[`"']?)\\(?=[`"']?(?:$|[;)]|\s+[|-])))"
        "(?<rel>(?<![\w.])\.\.(?:[\\/]$stop*)?(?![\w.]))"
    ) -join '|'

    $current = $WorkingDirectory
    $saved = [System.Collections.Generic.Stack[string]]::new()
    foreach ($match in [regex]::Matches($Text, $pattern, 'IgnoreCase')) {
        if ($match.Groups['cd'].Success) {
            $target = $match.Groups['cdArg'].Value.Trim('"', "'")
            if ($match.Groups['cd'].Value -match '^(?i)(pushd|push-location)') { $saved.Push($current) }
            if ($target -match '[$(]') { $paths.Add("<dynamic cd target: $target>"); continue }
            $current = Resolve-TextPath $target $current
            $paths.Add($current)
        }
        elseif ($match.Groups['pop'].Success) {
            if ($saved.Count -gt 0) { $current = $saved.Pop() }
        }
        elseif ($match.Groups['abs'].Success) {
            $paths.Add($match.Value)
        }
        elseif ($match.Groups['driveBare'].Success) {
            $paths.Add("$($match.Value)\")
        }
        elseif ($match.Groups['lone'].Success) {
            $paths.Add((Resolve-TextPath $match.Value $current))
        }
        elseif ($match.Groups['rooted'].Success) {
            $paths.Add((Resolve-TextPath $match.Value $current))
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
    Resolve-TextPath $literalPrefix $WorkingDirectory
}

function Test-GlobEscapesWithDotDot {
    param([string]$Pattern)
    $Pattern -match '(^|[\\/])\.\.([\\/]|$)'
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

# Flattens a tool input into Key/Value string pairs. Arrays keep their parent key; nested objects use their own.
function Get-InputEntries {
    param($Node, [string]$Key)
    if ($null -eq $Node) { return }
    if ($Node -is [string]) { if ($Node) { [pscustomobject]@{ Key = $Key; Value = $Node } }; return }
    if ($Node.GetType().IsPrimitive) { return }
    if ($Node -is [System.Collections.IEnumerable]) {
        foreach ($item in $Node) { Get-InputEntries $item $Key }
        return
    }
    foreach ($property in $Node.PSObject.Properties) { Get-InputEntries $property.Value $property.Name }
}

# An errored tool part is `executed: false` with `state.status: error` (e.g. an edit on a file that does not exist):
# the tool never ran, so no content reached the agent and nothing outside the run folder was touched.
function Get-ToolOutputText {
    param($ToolPart)
    $output = if ($ToolPart.state.content) { $ToolPart.state.content } else { $ToolPart.state.output }
    if ($null -eq $output) { return '' }
    if ($output -is [string]) { return $output }
    $output | ConvertTo-Json -Depth 5 -Compress
}

function Test-ToolDidNotExecute {
    param($ToolPart)
    $ToolPart.executed -eq $false -and $ToolPart.state.status -eq 'error'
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
    $spillDirectories = if ($openCodeData) { @((Join-Path $openCodeData 'shell'), (Join-Path $openCodeData 'tool-output')) } else { @() }

    $violations = [System.Collections.Generic.List[string]]::new()

    $earlierToolOutput = [System.Text.StringBuilder]::new()
    $isSpillFileSeenInEarlierOutput = {
        param([string]$Path)
        $earlierToolOutput.ToString().Contains((Split-Path $Path -Leaf))
    }

    $isAllowed = {
        param([string]$Path, [string]$Tool, [string]$Source)
        if (Test-IsUnderPath $Path $runRoot) { return $true }
        if (Test-IsUnderPath $Path $m2Root) { return $true }
        if (Test-IsUnderPath $Path $jdkRoot) { return $true }
        $isDirectRead = $Tool -eq 'read' -and $script:PathInputKeys -contains $Source
        foreach ($spillDirectory in $spillDirectories) {
            if ($isDirectRead -and (Test-IsSpillFile $Path $spillDirectory) -and (& $isSpillFileSeenInEarlierOutput $Path)) { return $true }
        }
        $false
    }

    $addViolation = {
        param([string]$Message)
        if (-not $violations.Contains($Message)) { $violations.Add($Message) }
    }

    $checkPath = {
        param([string]$Tool, [string]$Source, [string]$Path)
        if ($Path.StartsWith('<dynamic')) { & $addViolation "$Tool [$Source]: $Path"; return }
        try { $full = ConvertTo-NormalPath $Path } catch { & $addViolation "$Tool [$Source]: unresolvable path '$Path'"; return }
        if (-not (& $isAllowed $full $Tool $Source)) {
            & $addViolation "$Tool [$Source]: '$Path' resolves outside allowed roots -> $full"
        }
    }

    $export = Get-Content -LiteralPath $ExportPath -Raw | ConvertFrom-Json
    $toolParts = @(Find-ToolParts $export.messages)
    if ($toolParts.Count -eq 0) {
        $violations.Add("no tool calls found in '$ExportPath': export shape unrecognized or empty session")
    }

    $pendingOutput = ''
    foreach ($part in $toolParts) {
        $null = $earlierToolOutput.Append($pendingOutput)
        $pendingOutput = Get-ToolOutputText $part
        $tool = Get-ToolName $part
        $toolInput = Get-ToolInput $part
        if ($script:ForbiddenToolNames -contains $tool.ToLowerInvariant()) {
            & $addViolation "forbidden tool call: $tool"
        }
        elseif ($script:AllowedToolNames -notcontains $tool.ToLowerInvariant()) {
            & $addViolation "tool not in the allowlist: $tool"
        }
        if (-not $toolInput -or (Test-ToolDidNotExecute $part)) { continue }

        $entries = @(Get-InputEntries $toolInput '')
        $workdirEntry = $entries | Where-Object { $_.Key -eq 'workdir' } | Select-Object -First 1
        $workingDirectory = $runRoot
        if ($workdirEntry) {
            $workingDirectory = Resolve-TextPath (Expand-KnownVariables $workdirEntry.Value) $runRoot
        }

        foreach ($entry in $entries) {
            $key = $entry.Key
            $value = $entry.Value

            if ($script:PathInputKeys -contains $key) {
                $expanded = Expand-KnownVariables $value
                if ($expanded -match '\$|%\w+%') { & $addViolation "$tool [$key]: unresolved variable in path '$value'" }
                $base = if ($key -eq 'workdir') { $runRoot } else { $workingDirectory }
                & $checkPath $tool $key (Resolve-TextPath $expanded $base)
            }
            elseif ($key -eq 'pattern' -and $tool -eq 'glob') {
                & $checkPath $tool $key (Get-GlobBasePath $value $workingDirectory)
                if (Test-GlobEscapesWithDotDot (Expand-KnownVariables $value)) {
                    & $addViolation "$tool [$key]: glob pattern '$value' contains a '..' segment"
                }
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
