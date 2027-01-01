# PowerShell hook wrapper for verify-gate (Stop hook)
$ErrorActionPreference = "Stop"
try {
    $hooksDir = Join-Path $env:USERPROFILE ".claude\hooks"
    $input | node (Join-Path $hooksDir "verify-gate.mjs")
    exit 0
}
catch {
    exit 0
}
