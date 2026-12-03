$script:ReservationsFileName = 'reservations.json'

function Get-ExportCost {
    param([string]$Path)
    try {
        $export = Get-Content -Path $Path -Raw | ConvertFrom-Json -ErrorAction Stop
    } catch {
        return $null
    }
    $cost = $export.info.cost
    if ($cost -is [double] -or $cost -is [int] -or $cost -is [long] -or $cost -is [decimal]) { return [double]$cost }
    $null
}

function Get-SpentCost {
    param([Parameter(Mandatory)][string]$ExportDir)
    if (-not (Test-Path $ExportDir)) { return [double]0 }
    $total = [double]0
    $exports = Get-ChildItem -Path $ExportDir -Filter *.json -Recurse -File |
        Where-Object { $_.Name -ne $script:ReservationsFileName }
    foreach ($file in $exports) {
        $cost = Get-ExportCost -Path $file.FullName
        if ($null -ne $cost) { $total += $cost }
    }
    $total
}

function Get-LedgerMutex {
    param([string]$ExportDir)
    $fullPath = [IO.Path]::GetFullPath($ExportDir).TrimEnd('\').ToLowerInvariant()
    $hash = [BitConverter]::ToString(
        [Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($fullPath))).Replace('-', '')
    [Threading.Mutex]::new($false, "Global\ExerciseLabBudget-$hash")
}

function Invoke-WithLedgerLock {
    param([string]$ExportDir, [scriptblock]$Action)
    $mutex = Get-LedgerMutex -ExportDir $ExportDir
    try {
        $null = $mutex.WaitOne()
        & $Action
    } finally {
        $mutex.ReleaseMutex()
        $mutex.Dispose()
    }
}

function Read-Reservations {
    param([string]$Path)
    if (-not (Test-Path $Path)) { return @() }
    $raw = Get-Content -Path $Path -Raw
    if ([string]::IsNullOrWhiteSpace($raw)) { return @() }
    @($raw | ConvertFrom-Json)
}

function Write-Reservations {
    param([string]$Path, [object[]]$Reservations)
    $json = if ($Reservations.Count -eq 0) { '[]' } else { ConvertTo-Json -InputObject @($Reservations) }
    Set-Content -Path $Path -Value $json
}

function Request-Budget {
    param(
        [Parameter(Mandatory)][string]$ExportDir,
        [Parameter(Mandatory)][double]$Estimate,
        [double]$Cap = 50
    )
    New-Item -ItemType Directory -Path $ExportDir -Force | Out-Null
    $path = Join-Path $ExportDir $script:ReservationsFileName
    Invoke-WithLedgerLock -ExportDir $ExportDir -Action {
        $reservations = Read-Reservations -Path $path
        $reserved = [double]($reservations | Measure-Object -Property estimate -Sum).Sum
        $committed = (Get-SpentCost -ExportDir $ExportDir) + $reserved + $Estimate
        if ($committed -gt $Cap) { return $null }
        $id = [guid]::NewGuid().ToString('N')
        Write-Reservations -Path $path -Reservations (@($reservations) + [pscustomobject]@{ id = $id; estimate = $Estimate })
        $id
    }
}

function Complete-Budget {
    param(
        [Parameter(Mandatory)][string]$ExportDir,
        [Parameter(Mandatory)][string]$ReservationId
    )
    $path = Join-Path $ExportDir $script:ReservationsFileName
    Invoke-WithLedgerLock -ExportDir $ExportDir -Action {
        $remaining = @(Read-Reservations -Path $path | Where-Object { $_.id -ne $ReservationId })
        Write-Reservations -Path $path -Reservations $remaining
    }
}
