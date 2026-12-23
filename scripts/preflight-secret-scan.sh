#!/usr/bin/env bash
# =============================================================================
#  preflight-secret-scan.sh — block TAK secrets & SDKs before they reach git.
#  Usage:
#    bash scripts/preflight-secret-scan.sh            # scan STAGED content
#    bash scripts/preflight-secret-scan.sh --all      # scan ALL tracked+untracked
#  Exit code 0 = clean, 1 = findings. Safe to run manually or as a pre-commit hook.
#
#  The rules live in scripts/secret_scan.py (one engine for bash and PowerShell,
#  so the two hooks can't drift). In staged mode it scans the STAGED blob, not
#  the working-tree file. This is a lightweight net; gitleaks (CI) is the deep scan.
# =============================================================================
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
py=""
for c in python3 python; do
  if command -v "$c" >/dev/null 2>&1 && "$c" -c 'import sys; sys.exit(sys.version_info < (3, 6))' >/dev/null 2>&1; then
    py="$c"; break
  fi
done
if [[ -z "$py" ]]; then
  # Fail CLOSED: a scan that can't run must not wave a commit through.
  echo "SECRET SCAN COULD NOT RUN: Python 3 not found on PATH (see docs/DAY-ZERO.md)." >&2
  echo "Install Python 3, then commit again. Do NOT bypass with --no-verify." >&2
  exit 1
fi
exec "$py" "$here/secret_scan.py" "$@"
