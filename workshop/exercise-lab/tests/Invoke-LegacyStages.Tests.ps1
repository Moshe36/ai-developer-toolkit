#Requires -Modules @{ ModuleName = 'Pester'; ModuleVersion = '5.5.0' }

BeforeAll {
    . (Join-Path $PSScriptRoot '..\Invoke-Stage.ps1')
    . (Join-Path $PSScriptRoot '..\Use-LegacyProfile.ps1')
    . (Join-Path $PSScriptRoot '..\Invoke-LegacyStages.ps1')

    function New-Spike6Lab {
        $root = Join-Path ([IO.Path]::GetTempPath()) "legacy-stages-$([guid]::NewGuid().ToString('N'))"
        $seed = Join-Path $root 'spike6\library\seed'
        New-Item -ItemType Directory -Path (Join-Path $seed 'docs') -Force | Out-Null
        Set-Content (Join-Path $seed 'README.md') 'SEED-README-TEXT'
        Set-Content (Join-Path $seed 'docs\api.md') 'SEED-API-TEXT POST /books'
        $root
    }
}

Describe 'Invoke-LegacySeedStage' {
    BeforeEach {
        $script:Root = New-Spike6Lab
        $script:Spike6LabRoot = Join-Path $script:Root 'spike6'
        $script:Lab = Join-Path $script:Root 'lab'
        Mock Invoke-SeedStage { $script:CapturedRunner = $ContractRunner; 'seed-dir' }
        Mock Test-ApiContract { [pscustomobject]@{ Passed = $true; Output = ''; FailedTests = @() } }
        $script:CatalogStart = [regex]::Escape((Get-LegacyBadPractices).Substring(0, 30))
        $null = Invoke-LegacySeedStage -Domain library -LabRoot $script:Lab
    }
    AfterEach { Remove-Item $script:Root -Recurse -Force -ErrorAction SilentlyContinue }

    It 'builds the prompt from the Spike 6 seed docs, the package and the catalog, with nothing left unfilled' {
        Should -Invoke Invoke-SeedStage -Times 1 -Exactly -ParameterFilter {
            $PromptText -match 'SEED-API-TEXT POST /books' -and $PromptText -match 'SEED-README-TEXT' -and
            $PromptText -match 'com\.example\.library' -and $PromptText -notmatch '\{\{' -and
            $PromptText -match $script:CatalogStart
        }
    }

    It 'gates the seed on the seed contract suite of the legacy lab' {
        Should -Invoke Invoke-SeedStage -ParameterFilter { $Domain -eq 'library' -and $LabRoot -eq $script:Lab -and $ContractRunner }
        $null = & $script:CapturedRunner -WorkDir 'W'
        Should -Invoke Test-ApiContract -Times 1 -Exactly -ParameterFilter { $WorkDir -eq 'W' -and $SuiteDir -eq (Join-Path $script:Lab 'library\contracts\seed') }
    }
}

Describe 'Invoke-LegacyStartScoreGate' {
    BeforeEach {
        $script:Root = Join-Path ([IO.Path]::GetTempPath()) "legacy-gate-$([guid]::NewGuid().ToString('N'))"
        $script:Spike6LabRoot = Join-Path $script:Root 'spike6'
        $script:Lab = Join-Path $script:Root 'lab'
        New-Item -ItemType Directory -Path (Join-Path $script:Spike6LabRoot 'tasks\checks') -Force | Out-Null
        Mock New-StartClone { New-Item -ItemType Directory -Path $Destination -Force | Out-Null; $script:Clones += $HistoryDir }
        $script:Clones = @()
        $script:Passing6 = @('check_07', 'check_08')
        $script:Passing7 = @('check_08', 'check_07')
        $script:Runner = {
            param($Repo, $ChecksDir)
            $script:Repos += $Repo
            $passing = if ($script:Repos.Count -eq 1) { $script:Passing6 } else { $script:Passing7 }
            [pscustomobject]@{ Compiled = $true; Results = @(1..9 | ForEach-Object { $n = 'check_{0:d2}' -f $_; [pscustomobject]@{ Name = $n; Passed = ($n -in $passing) } }) }
        }
        $script:Repos = @()
    }
    AfterEach { Remove-Item $script:Root -Recurse -Force -ErrorAction SilentlyContinue }

    It 'passes when both start repos pass the same checks, whatever the order' {
        $gate = Invoke-LegacyStartScoreGate -Domain tasks -LabRoot $script:Lab -CheckRunner $script:Runner

        $gate.Passed | Should -BeTrue
        $gate.Expected | Should -Be @('check_07', 'check_08')
        $gate.Actual | Should -Be @('check_07', 'check_08')
        $script:Clones[0] | Should -Be (Join-Path $script:Spike6LabRoot 'tasks\history')
        $script:Clones[1] | Should -Be (Join-Path $script:Lab 'tasks\history')
    }

    It 'fails when the legacy start passes different checks' {
        $script:Passing7 = @('check_07', 'check_09')

        $gate = Invoke-LegacyStartScoreGate -Domain tasks -LabRoot $script:Lab -CheckRunner $script:Runner

        $gate.Passed | Should -BeFalse
        $gate.Expected | Should -Be @('check_07', 'check_08')
        $gate.Actual | Should -Be @('check_07', 'check_09')
    }
}


