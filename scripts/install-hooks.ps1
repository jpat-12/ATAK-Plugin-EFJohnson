<#
  Install the git hooks. Run once per clone:
    pre-commit: the secret scan
    pre-push:   the .gitignore gate (no push without a .gitignore that has rules)
    pwsh scripts/install-hooks.ps1
#>
$ErrorActionPreference = 'Stop'
$root = (git rev-parse --show-toplevel).Trim()
$hookPath = Join-Path $root ".git/hooks/pre-commit"

# Git on Windows runs hooks via its bundled bash; a bash shim works cross-platform.
$hook = @'
#!/usr/bin/env bash
# Auto-installed by scripts/install-hooks.ps1 — runs the TAK secret scan.
root="$(git rev-parse --show-toplevel)"
if command -v pwsh >/dev/null 2>&1; then
  exec pwsh "$root/scripts/preflight-secret-scan.ps1"
else
  exec bash "$root/scripts/preflight-secret-scan.sh"
fi
'@
# No byte-order mark: Windows PowerShell 5.1's "-Encoding utf8" writes one, and a BOM in front of
# "#!/usr/bin/env bash" breaks the shebang, so git could not run the hook. LF endings for bash.
[System.IO.File]::WriteAllText($hookPath, ($hook -replace "`r`n", "`n"), (New-Object System.Text.UTF8Encoding($false)))
# macOS/Linux (PowerShell 7): git skips a hook that isn't executable.
if ($PSVersionTable.PSEdition -eq 'Core' -and -not $IsWindows) { chmod +x $hookPath }
$hp = git config --get core.hooksPath
if ($hp) {
  # A global/local hooksPath makes git ignore .git/hooks - the scan would never run.
  Write-Host "WARNING: core.hooksPath is set to $hp, so git will NOT run .git/hooks/pre-commit." -ForegroundColor Yellow
  Write-Host "  Unset it for this repo (git config --unset core.hooksPath) or add the scan there." -ForegroundColor Yellow
}
Write-Host "Installed pre-commit secret scan at .git/hooks/pre-commit" -ForegroundColor Green
Write-Host "  It runs the TAK secret scan on every commit. Do NOT bypass with --no-verify."

$pushHookPath = Join-Path $root ".git/hooks/pre-push"
$pushHook = @'
#!/usr/bin/env bash
# Auto-installed by scripts/install-hooks.ps1 — blocks a push with no .gitignore rules.
exec bash "$(git rev-parse --show-toplevel)/scripts/gitignore-gate.sh"
'@
Set-Content -Path $pushHookPath -Value $pushHook -Encoding utf8 -NoNewline
Write-Host "Installed pre-push .gitignore gate at .git/hooks/pre-push" -ForegroundColor Green
Write-Host "  It blocks pushing when the repo has no .gitignore or an empty one."
