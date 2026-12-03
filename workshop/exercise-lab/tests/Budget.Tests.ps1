#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Budget.ps1')

    function New-ExportDir {
        $dir = Join-Path ([IO.Path]::GetTempPath()) "budget-$([guid]::NewGuid().ToString('N'))"
        New-Item -ItemType Directory -Path $dir | Out-Null
        $dir
    }

    function Write-Export {
        param([string]$Path, [double]$Cost)
        New-Item -ItemType Directory -Path (Split-Path $Path) -Force | Out-Null
        @{ info = @{ cost = $Cost } } | ConvertTo-Json | Set-Content -Path $Path
    }
}

Describe 'Budget ledger' {
    BeforeEach { $script:Dir = New-ExportDir }
    AfterEach { Remove-Item $script:Dir -Recurse -Force -ErrorAction SilentlyContinue }

    It 'sums cost across nested exports' {
        Write-Export (Join-Path $script:Dir 'tasks\a.json') 0.20
        Write-Export (Join-Path $script:Dir 'library\deep\b.json') 0.35
        Get-SpentCost -ExportDir $script:Dir | Should -Be 0.55
    }

    It 'returns zero for an empty or missing directory' {
        Get-SpentCost -ExportDir $script:Dir | Should -Be 0
        Get-SpentCost -ExportDir (Join-Path $script:Dir 'missing') | Should -Be 0
    }

    It 'ignores reservations.json and non-export JSON' {
        Write-Export (Join-Path $script:Dir 'a.json') 1.5
        '{"info":{"title":"x"}}' | Set-Content (Join-Path $script:Dir 'noCost.json')
        '{"info":{"cost":"9"}}' | Set-Content (Join-Path $script:Dir 'stringCost.json')
        '[1,2' | Set-Content (Join-Path $script:Dir 'broken.json')
        '[{"id":"r","estimate":10}]' | Set-Content (Join-Path $script:Dir 'list.json')
        $null = Request-Budget -ExportDir $script:Dir -Estimate 5 -Cap 50
        Get-SpentCost -ExportDir $script:Dir | Should -Be 1.5
    }

    It 'grants a reservation id when under the cap' {
        $id = Request-Budget -ExportDir $script:Dir -Estimate 10 -Cap 50
        $id | Should -BeOfType [string]
        $id | Should -Not -BeNullOrEmpty
    }

    It 'refuses when spent plus reservations plus estimate exceeds 50' {
        Write-Export (Join-Path $script:Dir 'a.json') 30
        Request-Budget -ExportDir $script:Dir -Estimate 10 -Cap 50 | Should -Not -BeNullOrEmpty
        Request-Budget -ExportDir $script:Dir -Estimate 10.01 -Cap 50 | Should -BeNullOrEmpty
        Request-Budget -ExportDir $script:Dir -Estimate 10 -Cap 50 | Should -Not -BeNullOrEmpty
    }

    It 'releases a reservation on completion' {
        $id = Request-Budget -ExportDir $script:Dir -Estimate 50 -Cap 50
        Request-Budget -ExportDir $script:Dir -Estimate 1 -Cap 50 | Should -BeNullOrEmpty
        Complete-Budget -ExportDir $script:Dir -ReservationId $id
        Request-Budget -ExportDir $script:Dir -Estimate 1 -Cap 50 | Should -Not -BeNullOrEmpty
    }

    It 'never over-commits the cap under concurrent requests' {
        $budgetScript = Join-Path $PSScriptRoot '..\Budget.ps1'
        $jobs = 1..12 | ForEach-Object {
            Start-ThreadJob -ArgumentList $budgetScript, $script:Dir -ScriptBlock {
                param($Script, $Dir)
                . $Script
                Request-Budget -ExportDir $Dir -Estimate 10 -Cap 50
            }
        }
        $results = $jobs | Wait-Job | Receive-Job
        $jobs | Remove-Job
        @($results | Where-Object { $_ }).Count | Should -Be 5
        @(Get-Content (Join-Path $script:Dir 'reservations.json') -Raw | ConvertFrom-Json).Count | Should -Be 5
    }
}
