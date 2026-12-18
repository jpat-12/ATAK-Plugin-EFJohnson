#!/usr/bin/env bash
# gitignore-gate.sh — refuse to push a repo that has no working .gitignore.
#
# Installed as the pre-push hook by scripts/install-hooks.sh / .ps1, run by the
# agent guard before any `git push`, and run in CI. It fails when:
#   * the repo has no .gitignore at its root, or
#   * the .gitignore has no rules (only blank lines and # comments).
# Without ignore rules, secrets, SDKs and build output can be pushed by accident.
#
#   bash scripts/gitignore-gate.sh [repo-root]
set -euo pipefail
root="${1:-$(git rev-parse --show-toplevel 2>/dev/null || pwd)}"
file="$root/.gitignore"

fail() {
  echo "ERROR: push blocked: $1" >&2
  echo "  Check the security requirements and constraints before pushing:" >&2
  echo "  SECURITY.md and docs/SECURITY-CHECKLIST.md. Add a .gitignore that covers" >&2
  echo "  secrets, SDKs and build output (templates/gitignore/ has one per stack)." >&2
  exit 1
}

[ -f "$file" ] || fail "this repository has no .gitignore."
# A rule is any line that is not blank and not a comment.
grep -qvE '^[[:space:]]*(#.*)?$' "$file" || fail "the .gitignore is empty (no ignore rules)."
exit 0
