[CmdletBinding()]
param(
    [string]$BaseUrl = 'http://localhost:8082',
    [ValidateRange(1, 20)]
    [int]$Workers = 5,
    [ValidateRange(1, 10)]
    [int]$Rounds = 2
)

$ErrorActionPreference = 'Stop'
$BaseUrl = $BaseUrl.TrimEnd('/')
$AdminEmail = 'smiruthisai22@gmail.com'

function Get-Percentile {
    param([double[]]$Values, [double]$Percentile)
    if ($null -eq $Values -or $Values.Count -eq 0) { return $null }
    $sorted = @($Values | Sort-Object)
    $index = [Math]::Ceiling(($Percentile / 100.0) * $sorted.Count) - 1
    $index = [Math]::Max(0, [Math]::Min($index, $sorted.Count - 1))
    return [Math]::Round([double]$sorted[$index], 2)
}

Write-Host 'Email Notification System - controlled concurrent GET benchmark (fixed)' -ForegroundColor Green
Write-Host "Backend: $BaseUrl"
Write-Host "Concurrent workers per scenario: $Workers | Rounds per worker: $Rounds"
Write-Host 'GET-only test: no emails are sent and no database rows are modified.' -ForegroundColor Yellow
Write-Host 'All workers use the same ADMIN test account/token; this simulates concurrent requests, not distinct user identities.' -ForegroundColor Yellow

$credential = Get-Credential -UserName $AdminEmail -Message 'Enter the ADMIN account password for the local performance test'
$bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($credential.Password)
try {
    $plainPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
}
finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
}

try {
    $loginBody = @{ email = $credential.UserName; password = $plainPassword } | ConvertTo-Json -Compress
    Write-Host 'Logging in...' -ForegroundColor Cyan
    $login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/auth/login" -ContentType 'application/json' -Body $loginBody -TimeoutSec 30
}
finally {
    $plainPassword = $null
    $loginBody = $null
    $credential = $null
}

if ([string]::IsNullOrWhiteSpace([string]$login.accessToken)) {
    throw 'Login response did not contain accessToken. Check the ADMIN credentials and backend logs.'
}
$tokenType = [string]$login.tokenType
if ([string]::IsNullOrWhiteSpace($tokenType)) { $tokenType = 'Bearer' }
$token = [string]$login.accessToken
$login = $null
$headers = @{ Authorization = "$tokenType $token"; Accept = 'application/json' }

Write-Host 'Checking seeded owner-scoped history access...' -ForegroundColor Cyan
$probe = Invoke-RestMethod -Method Get -Uri "$BaseUrl/api/emails/cursor?size=1" -Headers $headers -TimeoutSec 30
if ($null -eq $probe.content -or $probe.content.Count -lt 1) {
    throw 'The ADMIN account returned no email records. Check the seeded owner_email and logged-in email.'
}
$detailId = [long]$probe.content[0].id

$scenarios = @(
    [pscustomobject]@{ Name = 'Cursor first page (size=20)'; Uri = "$BaseUrl/api/emails/cursor?size=20" },
    [pscustomobject]@{ Name = 'Cursor first page (size=50)'; Uri = "$BaseUrl/api/emails/cursor?size=50" },
    [pscustomobject]@{ Name = 'Cursor first page (size=100)'; Uri = "$BaseUrl/api/emails/cursor?size=100" },
    [pscustomobject]@{ Name = 'Cursor filter: FAILED'; Uri = "$BaseUrl/api/emails/cursor?size=100&status=FAILED" },
    [pscustomobject]@{ Name = 'Cursor filter: QUEUED'; Uri = "$BaseUrl/api/emails/cursor?size=100&status=QUEUED" },
    [pscustomobject]@{ Name = 'Cursor filter: seeded recipient prefix'; Uri = "$BaseUrl/api/emails/cursor?size=100&recipient=$([Uri]::EscapeDataString('seed-email-load-20270101-'))" },
    [pscustomobject]@{ Name = 'Cursor filter: full seeded date range'; Uri = "$BaseUrl/api/emails/cursor?size=100&fromDate=$([Uri]::EscapeDataString('2026-10-03T00:00:00'))&toDate=$([Uri]::EscapeDataString('2027-01-01T23:59:59'))" },
    [pscustomobject]@{ Name = 'Email detail lookup'; Uri = "$BaseUrl/api/emails/$detailId" },
    [pscustomobject]@{ Name = 'Analytics summary (full seeded date range)'; Uri = "$BaseUrl/api/analytics/summary?fromDate=2026-10-03&toDate=2027-01-01" },
    [pscustomobject]@{ Name = 'Analytics daily activity (full seeded date range)'; Uri = "$BaseUrl/api/analytics/daily?fromDate=2026-10-03&toDate=2027-01-01" }
)

$page = Invoke-RestMethod -Method Get -Uri "$BaseUrl/api/emails/cursor?size=100" -Headers $headers -TimeoutSec 30
if ($page.hasNext -and -not [string]::IsNullOrWhiteSpace([string]$page.nextCursor)) {
    $encodedCursor = [Uri]::EscapeDataString([string]$page.nextCursor)
    $scenarios += [pscustomobject]@{
        Name = 'Cursor second page (size=100)'
        Uri = "$BaseUrl/api/emails/cursor?size=100&cursor=$encodedCursor"
    }
}

Write-Host "Preflighting $($scenarios.Count) read-only scenarios..." -ForegroundColor Cyan
foreach ($scenario in $scenarios) {
    try {
        $null = Invoke-RestMethod -Method Get -Uri ([string]$scenario.Uri) -Headers $headers -TimeoutSec 60
    }
    catch {
        throw "Preflight failed for '$($scenario.Name)': $($_.Exception.Message). No concurrent test was started."
    }
}
Write-Host 'Preflight passed. Starting controlled concurrent requests...' -ForegroundColor Green

# Each job receives one scalar scenario name and one scalar URI.
# This avoids PowerShell 5.1 flattening an array of PSCustomObjects during job argument serialization.
$workerScript = {
    param(
        [int]$WorkerId,
        [string]$ScenarioName,
        [string]$ScenarioUri,
        [string]$AuthHeader,
        [int]$WorkerRounds
    )

    $ErrorActionPreference = 'Stop'
    $workerHeaders = @{ Authorization = $AuthHeader; Accept = 'application/json' }
    $workerResults = New-Object System.Collections.Generic.List[object]

    for ($round = 1; $round -le $WorkerRounds; $round++) {
        $watch = [System.Diagnostics.Stopwatch]::StartNew()
        try {
            $null = Invoke-RestMethod -Method Get -Uri $ScenarioUri -Headers $workerHeaders -TimeoutSec 90
            $watch.Stop()
            $workerResults.Add([pscustomobject]@{
                Worker = $WorkerId
                Round = $round
                Scenario = $ScenarioName
                ElapsedMs = [Math]::Round($watch.Elapsed.TotalMilliseconds, 2)
                Success = $true
                Error = ''
            })
        }
        catch {
            $watch.Stop()
            $errorMessage = $_.Exception.Message
            $response = $_.Exception.Response
            if ($null -ne $response) {
                try {
                    $statusCode = [int]$response.StatusCode
                    $responseStream = $response.GetResponseStream()
                    if ($null -ne $responseStream) {
                        $reader = New-Object System.IO.StreamReader($responseStream)
                        try { $responseBody = $reader.ReadToEnd() }
                        finally { $reader.Dispose() }
                        if (-not [string]::IsNullOrWhiteSpace($responseBody)) {
                            $errorMessage = "HTTP $statusCode $($response.StatusDescription): $responseBody"
                        }
                        else {
                            $errorMessage = "HTTP $statusCode $($response.StatusDescription): $errorMessage"
                        }
                    }
                }
                catch {
                    # Keep the original HTTP error if the response body cannot be read.
                }
            }

            $workerResults.Add([pscustomobject]@{
                Worker = $WorkerId
                Round = $round
                Scenario = $ScenarioName
                ElapsedMs = [Math]::Round($watch.Elapsed.TotalMilliseconds, 2)
                Success = $false
                Error = $errorMessage
            })
        }
    }

    $workerResults
}

$authHeader = "$tokenType $token"
$allSamples = New-Object System.Collections.Generic.List[object]
$jobsStarted = 0
$overallWatch = [System.Diagnostics.Stopwatch]::StartNew()
try {
    foreach ($scenario in $scenarios) {
        Write-Host "Running $Workers workers x $Rounds rounds: $($scenario.Name)" -ForegroundColor Cyan
        $scenarioJobs = @()
        try {
            for ($workerId = 1; $workerId -le $Workers; $workerId++) {
                # Pass only scalar values; do not pass the complete scenarios array into Start-Job.
                $jobArguments = @(
                    [int]$workerId,
                    [string]$scenario.Name,
                    [string]$scenario.Uri,
                    [string]$authHeader,
                    [int]$Rounds
                )
                $scenarioJobs += Start-Job -ScriptBlock $workerScript -ArgumentList $jobArguments
                $jobsStarted++
            }

            $null = Wait-Job -Job $scenarioJobs
            foreach ($job in $scenarioJobs) {
                if ($job.State -eq 'Failed') {
                    $reason = $job.ChildJobs[0].JobStateInfo.Reason
                    $allSamples.Add([pscustomobject]@{
                        Worker = 'job'
                        Round = 0
                        Scenario = [string]$scenario.Name
                        ElapsedMs = 0
                        Success = $false
                        Error = "PowerShell worker job failed: $reason"
                    })
                }
                else {
                    $jobSamples = @(Receive-Job -Job $job -ErrorAction SilentlyContinue)
                    foreach ($sample in $jobSamples) { $allSamples.Add($sample) }
                }
            }
        }
        finally {
            if ($scenarioJobs.Count -gt 0) {
                Remove-Job -Job $scenarioJobs -Force -ErrorAction SilentlyContinue
            }
        }
    }
}
finally {
    $overallWatch.Stop()
    $token = $null
    $authHeader = $null
    $headers = $null
}

# Keep the generic List intact. Wrapping it in @() can throw
# "Argument types do not match" in Windows PowerShell 5.1.
$samples = $allSamples
$expectedRequests = $scenarios.Count * $Workers * $Rounds
if ($samples.Count -ne $expectedRequests) {
    Write-Warning "Expected $expectedRequests request samples but collected $($samples.Count). Inspect worker job output."
}

$summary = foreach ($group in ($samples | Group-Object Scenario)) {
    $successful = @($group.Group | Where-Object { $_.Success -eq $true })
    $times = @($successful | ForEach-Object { [double]$_.ElapsedMs })
    $average = if ($times.Count -gt 0) { [Math]::Round((($times | Measure-Object -Average).Average), 2) } else { $null }
    $maximum = if ($times.Count -gt 0) { [Math]::Round((($times | Measure-Object -Maximum).Maximum), 2) } else { $null }
    [pscustomobject]@{
        Scenario = $group.Name
        Requests = $group.Count
        Successful = $successful.Count
        Failed = ($group.Count - $successful.Count)
        AverageMs = $average
        P50Ms = Get-Percentile -Values $times -Percentile 50
        P95Ms = Get-Percentile -Values $times -Percentile 95
        MaxMs = $maximum
    }
}

$successfulTotal = @($samples | Where-Object { $_.Success -eq $true }).Count
$failedTotal = $samples.Count - $successfulTotal
$durationSeconds = [Math]::Max(0.001, $overallWatch.Elapsed.TotalSeconds)
$throughput = [Math]::Round($successfulTotal / $durationSeconds, 2)

$projectRoot = Split-Path -Parent $PSScriptRoot
$outputDirectory = Join-Path $projectRoot 'performance-results'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$samplesPath = Join-Path $outputDirectory "concurrent-samples-fixed-$timestamp.csv"
$summaryPath = Join-Path $outputDirectory "concurrent-summary-fixed-$timestamp.csv"
$metaPath = Join-Path $outputDirectory "concurrent-run-fixed-$timestamp.txt"

$samples | Export-Csv -Path $samplesPath -NoTypeInformation -Encoding UTF8
$summary | Export-Csv -Path $summaryPath -NoTypeInformation -Encoding UTF8
@(
    "Backend: $BaseUrl"
    "Workers per scenario: $Workers"
    "Rounds per worker per scenario: $Rounds"
    "Scenarios: $($scenarios.Count)"
    "Expected requests: $expectedRequests"
    "Collected request samples: $($samples.Count)"
    "Successful: $successfulTotal"
    "Failed: $failedTotal"
    "PowerShell jobs started: $jobsStarted"
    "Wall-clock seconds (includes PowerShell job startup and sequential scenario batches): $([Math]::Round($durationSeconds, 2))"
    "Approximate successful throughput (requests/second, includes job startup): $throughput"
    'Request method: GET only'
    'Test data changed: No'
    'Emails sent: No'
    'Concurrency model: up to the configured number of workers per scenario; scenarios run one after another'
) | Set-Content -Path $metaPath -Encoding UTF8

Write-Host ''
Write-Host 'CONCURRENT BENCHMARK RESULTS (milliseconds)' -ForegroundColor Green
$summary | Sort-Object Scenario | Format-Table Scenario, Requests, Successful, Failed, AverageMs, P50Ms, P95Ms, MaxMs -AutoSize
Write-Host "Expected requests: $expectedRequests | Collected: $($samples.Count)"
Write-Host "Successful: $successfulTotal | Failed: $failedTotal"
Write-Host "Wall-clock duration: $([Math]::Round($durationSeconds, 2)) seconds | Approx. throughput: $throughput successful requests/sec"
Write-Host "Detailed samples: $samplesPath"
Write-Host "Summary CSV:     $summaryPath"
Write-Host "Run metadata:    $metaPath"
if ($failedTotal -gt 0 -or $samples.Count -ne $expectedRequests) {
    Write-Warning 'Some requests failed or samples are missing. Review the detailed CSV before increasing concurrency.'
}
else {
    Write-Host 'All concurrent GET requests completed successfully.' -ForegroundColor Green
}
