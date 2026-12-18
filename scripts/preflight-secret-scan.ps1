<#
=============================================================================
  preflight-secret-scan.ps1 - block TAK secrets & SDKs before they reach git.
  Usage:
    pwsh scripts/preflight-secret-scan.ps1          # scan STAGED content
    pwsh scripts/preflight-secret-scan.ps1 -All     # scan tracked + untracked
  Exit 0 = clean, 1 = findings. Run manually or as a pre-commit hook.

  The rules live in scripts/secret_scan.py (one engine for bash and PowerShell,
  so the two hooks can't drift). In staged mode it scans the STAGED blob, not
  the working-tree file. Lightweight net; gitleaks (CI) is the deep scan.
=============================================================================
#>
param([switch]$All)
$ErrorActionPreference = 'Stop'

$py = $null
foreach ($c in 'python3','python','py') {
  if (Get-Command $c -ErrorAction SilentlyContinue) {
    & $c -c 'import sys; sys.exit(sys.version_info < (3, 6))' 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { $py = $c; break }
  }
}
if (-not $py) {
  # Fail CLOSED: a scan that can't run must not wave a commit through.
  Write-Host "SECRET SCAN COULD NOT RUN: Python 3 not found on PATH (see docs/DAY-ZERO.md)." -ForegroundColor Red
  Write-Host "Install Python 3, then commit again. Do NOT bypass with --no-verify."
  exit 1
}
$scanArgs = @()
if ($All) { $scanArgs += '--all' }
& $py (Join-Path $PSScriptRoot 'secret_scan.py') @scanArgs
exit $LASTEXITCODE
