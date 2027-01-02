[CmdletBinding()]
param(
    [string]$BaseUrl = 'http://localhost:8082',
    [int]$Iterations = 10
)

$ErrorActionPreference = 'Stop'
$BaseUrl = $BaseUrl.TrimEnd('/')

function Get-Percentile {
    param([double[]]$Values, [double]$Percentile)
    if ($null -eq $Values -or $Values.Count -eq 0) { return $null }
    $sorted = @($Values | Sort-Object)
    $index = [Math]::Ceiling(($Percentile / 100.0) * $sorted.Count) - 1
    $index = [Math]::Max(0, [Math]::Min($index, $sorted.Count - 1))
    return [Math]::Round([double]$sorted[$index], 2)
}

function Invoke-ApiGet {
    param([Parameter(Mandatory = $true)][string]$Uri)
    return Invoke-RestMethod -Method Get -Uri $Uri -Headers $script:Headers -TimeoutSec 90
}

function Measure-Endpoint {
    param(
        [Parameter(Mandatory = $true)][string]$Scenario,
        [Parameter(Mandatory = $true)][string]$Uri,
        [int]$Count = $script:Iterations
    )
    Write-Host "Benchmarking $Scenario ($Count measured requests)..." -ForegroundColor Cyan
    try { $null = Invoke-ApiGet -Uri $Uri } catch {
        Write-Warning "Warm-up failed for '$Scenario': $($_.Exception.Message)"
    }
    for ($i = 1; $i -le $Count; $i++) {
        $watch = [System.Diagnostics.Stopwatch]::StartNew()
        try {
            $null = Invoke-ApiGet -Uri $Uri
            $watch.Stop()
            $script:Samples.Add([pscustomobject]@{
                Scenario = $Scenario; Iteration = $i
                ElapsedMs = [Math]::Round($watch.Elapsed.TotalMilliseconds, 2)
                Success = $true; Error = ''
            })
        }
        catch {
            $watch.Stop()
            $script:Samples.Add([pscustomobject]@{
                Scenario = $Scenario; Iteration = $i
                ElapsedMs = [Math]::Round($watch.Elapsed.TotalMilliseconds, 2)
                Success = $false; Error = $_.Exception.Message
            })
            Write-Warning "Request $i for '$Scenario' failed: $($_.Exception.Message)"
        }
    }
}

if ($Iterations -lt 1 -or $Iterations -gt 100) { throw 'Iterations must be between 1 and 100.' }

Write-Host 'Email Notification System - 100K dataset baseline' -ForegroundColor Green
Write-Host "Backend: $BaseUrl | Iterations per scenario: $Iterations"
Write-Host 'GET-only benchmark: no emails are sent and no database rows are modified.'

$credential = Get-Credential -UserName 'smiruthisai22@gmail.com' -Message 'Enter the ADMIN account password for the local performance test'
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($credential.Password)
try { $plainPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }

try {
    $loginBody = @{ email = $credential.UserName; password = $plainPassword } | ConvertTo-Json -Compress
    Write-Host 'Logging in...' -ForegroundColor Cyan
    $login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/auth/login" -ContentType 'application/json' -Body $loginBody -TimeoutSec 30
}
finally {
    $plainPassword = $null
    $loginBody = $null
}

if ([string]::IsNullOrWhiteSpace([string]$login.accessToken)) { throw 'Login response did not contain accessToken. Check the account and backend logs.' }
$tokenType = [string]$login.tokenType
if ([string]::IsNullOrWhiteSpace($tokenType)) { $tokenType = 'Bearer' }
$script:Headers = @{ Authorization = "$tokenType $($login.accessToken)"; Accept = 'application/json' }
$login = $null
$credential = $null

Write-Host 'Verifying access to seeded owner-scoped records...' -ForegroundColor Cyan
$probe = Invoke-ApiGet -Uri "$BaseUrl/api/emails/cursor?size=1"
if ($null -eq $probe.content -or $probe.content.Count -lt 1) {
    throw 'The authenticated account returned no email records. Verify that the login email matches seeded owner_email.'
}
Write-Host "Authenticated access confirmed. Sample record ID: $($probe.content[0].id)" -ForegroundColor Green

$script:Samples = [System.Collections.Generic.List[object]]::new()
foreach ($pageSize in @(20, 50, 100)) {
    Measure-Endpoint -Scenario "Cursor first page (size=$pageSize)" -Uri "$BaseUrl/api/emails/cursor?size=$pageSize"
}

$pageForCursor = Invoke-ApiGet -Uri "$BaseUrl/api/emails/cursor?size=100"
if ($pageForCursor.hasNext -and -not [string]::IsNullOrWhiteSpace([string]$pageForCursor.nextCursor)) {
    $encodedCursor = [Uri]::EscapeDataString([string]$pageForCursor.nextCursor)
    Measure-Endpoint -Scenario 'Cursor second page (size=100)' -Uri "$BaseUrl/api/emails/cursor?size=100&cursor=$encodedCursor"
}
else { Write-Warning 'No nextCursor was returned; second-page benchmark skipped.' }

Measure-Endpoint -Scenario 'Cursor filter: FAILED' -Uri "$BaseUrl/api/emails/cursor?size=100&status=FAILED"
Measure-Endpoint -Scenario 'Cursor filter: QUEUED' -Uri "$BaseUrl/api/emails/cursor?size=100&status=QUEUED"
$recipient = [Uri]::EscapeDataString('seed-email-load-20270101-')
Measure-Endpoint -Scenario 'Cursor filter: seeded recipient prefix' -Uri "$BaseUrl/api/emails/cursor?size=100&recipient=$recipient"
$fromDate = [Uri]::EscapeDataString('2026-10-03T00:00:00')
$toDate = [Uri]::EscapeDataString('2027-01-01T23:59:59')
Measure-Endpoint -Scenario 'Cursor filter: full seeded date range' -Uri "$BaseUrl/api/emails/cursor?size=100&fromDate=$fromDate&toDate=$toDate"
Measure-Endpoint -Scenario 'Email detail lookup' -Uri "$BaseUrl/api/emails/$($probe.content[0].id)"
Measure-Endpoint -Scenario 'Analytics summary (full seeded date range)' -Uri "$BaseUrl/api/analytics/summary?fromDate=2026-10-03&toDate=2027-01-01"
Measure-Endpoint -Scenario 'Analytics daily activity (full seeded date range)' -Uri "$BaseUrl/api/analytics/daily?fromDate=2026-10-03&toDate=2027-01-01"

$summary = foreach ($group in ($script:Samples | Group-Object Scenario)) {
    $successful = @($group.Group | Where-Object { $_.Success })
    $times = @($successful | ForEach-Object { [double]$_.ElapsedMs })
    $average = if ($times.Count -gt 0) { [Math]::Round((($times | Measure-Object -Average).Average), 2) } else { $null }
    $maximum = if ($times.Count -gt 0) { [Math]::Round((($times | Measure-Object -Maximum).Maximum), 2) } else { $null }
    [pscustomobject]@{
        Scenario = $group.Name; Requests = $group.Count
        Successful = $successful.Count; Failed = ($group.Count - $successful.Count)
        AverageMs = $average
        P50Ms = Get-Percentile -Values $times -Percentile 50
        P95Ms = Get-Percentile -Values $times -Percentile 95
        MaxMs = $maximum
    }
}

$projectRoot = Split-Path -Parent $PSScriptRoot
$outputDirectory = Join-Path $projectRoot 'performance-results'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$samplesPath = Join-Path $outputDirectory "baseline-samples-$timestamp.csv"
$summaryPath = Join-Path $outputDirectory "baseline-summary-$timestamp.csv"
$script:Samples | Export-Csv -Path $samplesPath -NoTypeInformation -Encoding UTF8
$summary | Export-Csv -Path $summaryPath -NoTypeInformation -Encoding UTF8

Write-Host ''
Write-Host 'BASELINE RESULTS (milliseconds)' -ForegroundColor Green
$summary | Format-Table -AutoSize
Write-Host "Detailed samples: $samplesPath"
Write-Host "Summary CSV:     $summaryPath"
Write-Host 'Review failures and latency before any concurrent-load test.' -ForegroundColor Yellow
