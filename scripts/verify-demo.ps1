# PAWRADISE Validation 2 — Live Demo Verification Script
# Usage (PowerShell): .\scripts\verify-demo.ps1

$ErrorActionPreference = 'Continue'
$pass = 0
$fail = 0

function Check($label, $ok, $detail = '') {
  if ($ok) {
    $script:pass++
    Write-Host "[PASS] $label $detail" -ForegroundColor Green
  } else {
    $script:fail++
    Write-Host "[FAIL] $label $detail" -ForegroundColor Red
  }
}

function Get-HttpStatus($url, $method = 'GET', $headers = @{}) {
  try {
    $resp = Invoke-WebRequest -Uri $url -Method $method -Headers $headers -TimeoutSec 8 -UseBasicParsing -ErrorAction Stop
    return [int]$resp.StatusCode
  } catch {
    if ($_.Exception.Response) {
      return [int]$_.Exception.Response.StatusCode
    }
    return 0
  }
}

function Get-KeycloakToken($username, $password) {
  try {
    $body = @{
      grant_type = 'password'
      client_id  = 'pawradise-frontend'
      username   = $username
      password   = $password
    }
    $res = Invoke-RestMethod -Uri 'http://localhost:8180/realms/pawradise/protocol/openid-connect/token' -Method Post -Body $body -TimeoutSec 8
    return $res.access_token
  } catch {
    return $null
  }
}

Write-Host "`n=== 1. INFRASTRUCTURE (EUREKA & GATEWAY) ===" -ForegroundColor Cyan
Check 'Eureka 1 (:8761)' ((Get-HttpStatus 'http://localhost:8761/') -eq 200)
Check 'Eureka 2 (:8762)' ((Get-HttpStatus 'http://localhost:8762/') -eq 200)
Check 'Gateway health (:8888)' ((Get-HttpStatus 'http://localhost:8888/actuator/health') -eq 200)

try {
  $apps = (Invoke-RestMethod -Uri 'http://localhost:8761/eureka/apps' -Headers @{ Accept = 'application/json' } -TimeoutSec 8).applications.application
  Write-Host ("  Registered apps: " + (($apps | ForEach-Object { "$($_.name)($(@($_.instance).Count))" }) -join ', '))
  Check 'Eureka has >= 6 apps' ($apps.Count -ge 6) "($($apps.Count) apps)"
} catch {
  Check 'Eureka apps JSON' $false $_.Exception.Message
}

Write-Host "`n=== 2. OPENAPI VIA GATEWAY ===" -ForegroundColor Cyan
foreach ($svc in @('marketplace', 'donation', 'rescue', 'lost-found', 'vetcare')) {
  $code = Get-HttpStatus "http://localhost:8888/$svc/v3/api-docs"
  Check "OpenAPI /$svc/v3/api-docs" ($code -eq 200) "(HTTP $code)"
}

Write-Host "`n=== 3. KEYCLOAK SECURITY (200 / 401 / 403) ===" -ForegroundColor Cyan
Check 'Keycloak OIDC (:8180)' ((Get-HttpStatus 'http://localhost:8180/realms/pawradise/.well-known/openid-configuration') -eq 200)

$c1 = Get-HttpStatus 'http://localhost:8888/marketplace/api/products'
Check 'Public GET /marketplace/api/products (no JWT -> 200)' ($c1 -eq 200) "(HTTP $c1)"

$c2 = Get-HttpStatus 'http://localhost:8888/marketplace/api/categories'
Check 'Public GET /marketplace/api/categories (no JWT -> 200)' ($c2 -eq 200) "(HTTP $c2)"

$c3 = Get-HttpStatus 'http://localhost:8888/marketplace/api/sellers'
Check 'Private GET /marketplace/api/sellers (no JWT -> 401)' ($c3 -eq 401) "(HTTP $c3)"

$c4 = Get-HttpStatus 'http://localhost:8888/donation/api/donations/campaigns'
Check 'Private GET /donation/api/donations/campaigns (no JWT -> 401)' ($c4 -eq 401) "(HTTP $c4)"

$userToken = Get-KeycloakToken 'testuser' 'test'
$adminToken = Get-KeycloakToken 'adminuser' 'admin'

if ($userToken) {
  $hUser = @{ Authorization = "Bearer $userToken" }
  $u1 = Get-HttpStatus 'http://localhost:8888/donation/api/donations/campaigns' 'GET' $hUser
  Check 'USER GET /donation/api/donations/campaigns -> 200' ($u1 -eq 200) "(HTTP $u1)"
  $u2 = Get-HttpStatus 'http://localhost:8888/marketplace/api/sellers' 'GET' $hUser
  Check 'USER GET /marketplace/api/sellers -> 403' ($u2 -eq 403) "(HTTP $u2)"
  $u3 = Get-HttpStatus 'http://localhost:8888/donation/api/donations/campaigns/000000000000000000000000' 'DELETE' $hUser
  Check 'USER DELETE /donation/api/donations/campaigns/... -> 403' ($u3 -eq 403) "(HTTP $u3)"
} else {
  Check 'Keycloak token (testuser)' $false 'could not obtain token'
}

if ($adminToken) {
  $hAdmin = @{ Authorization = "Bearer $adminToken" }
  $a1 = Get-HttpStatus 'http://localhost:8888/marketplace/api/sellers' 'GET' $hAdmin
  Check 'ADMIN GET /marketplace/api/sellers -> 200' ($a1 -eq 200) "(HTTP $a1)"
} else {
  Check 'Keycloak token (adminuser)' $false 'could not obtain token'
}

Write-Host "`n=== 4. MONITORING (PROMETHEUS & GRAFANA) ===" -ForegroundColor Cyan
try {
  $targets = (Invoke-RestMethod -Uri 'http://localhost:9090/api/v1/targets' -TimeoutSec 8).data.activeTargets
  $upCount = ($targets | Where-Object { $_.health -eq 'up' }).Count
  Check "Prometheus targets UP ($upCount/$($targets.Count))" ($upCount -eq $targets.Count -and $targets.Count -gt 0)
} catch {
  Check 'Prometheus (:9090)' $false $_.Exception.Message
}
Check 'Grafana health (:3001)' ((Get-HttpStatus 'http://localhost:3001/api/health') -eq 200)

Write-Host "`n=== 5. FRONTEND ===" -ForegroundColor Cyan
Check 'Frontend Vite (:5173)' ((Get-HttpStatus 'http://localhost:5173/boutique') -eq 200)

Write-Host "`nSUMMARY: $pass passed, $fail failed`n" -ForegroundColor $(if ($fail -eq 0) { 'Green' } else { 'Yellow' })
if ($fail -gt 0) { exit 1 }
