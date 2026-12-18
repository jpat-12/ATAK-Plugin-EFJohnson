#!/usr/bin/env bash
# Install the pre-commit secret scan as a git hook. Run once per clone.
#   bash scripts/install-hooks.sh
set -euo pipefail
root="$(git rev-parse --show-toplevel)"
hook="$root/.git/hooks/pre-commit"
cat > "$hook" <<'EOF'
#!/usr/bin/env bash
# Auto-installed by scripts/install-hooks.sh — runs the TAK secret scan.
exec bash "$(git rev-parse --show-toplevel)/scripts/preflight-secret-scan.sh"
EOF
chmod +x "$hook"
push_hook="$root/.git/hooks/pre-push"
cat > "$push_hook" <<'EOF2'
#!/usr/bin/env bash
# Auto-installed by scripts/install-hooks.sh — blocks a push with no .gitignore rules.
exec bash "$(git rev-parse --show-toplevel)/scripts/gitignore-gate.sh"
EOF2
chmod +x "$push_hook"
if hp="$(git config --get core.hooksPath)"; then
  # A global/local hooksPath makes git ignore .git/hooks — the scan would never run.
  echo "WARNING: core.hooksPath is set to '$hp', so git will NOT run .git/hooks/pre-commit or pre-push."
  echo "  Unset it for this repo (git config --unset core.hooksPath) or add the scan there."
fi
echo "✓ Installed pre-commit secret scan at .git/hooks/pre-commit"
echo "  It runs scripts/preflight-secret-scan.sh on every commit."
echo "✓ Installed pre-push .gitignore gate at .git/hooks/pre-push"
echo "  It blocks pushing when the repo has no .gitignore or an empty one."
echo "  Do NOT bypass either hook with --no-verify."
