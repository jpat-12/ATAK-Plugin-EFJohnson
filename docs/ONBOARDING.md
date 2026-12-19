# Onboarding — Your First Day as an Agentic TAK Coder

Welcome. This guide gets you from zero to productively (and safely) building TAK
software with an AI agent. Budget ~30–45 minutes.

---

> 🌱 **Brand new to coding?** Use **[`DAY-ZERO.md`](DAY-ZERO.md)** instead — it's
> written for people who have never written code, with tool-install steps, a
> [glossary](GLOSSARY.md), and [troubleshooting](TROUBLESHOOTING.md). This page
> assumes you already know your way around git and an IDE.

## Step 0 — Mindset

TAK software is **operational**. The people downstream of your code are in the
field. Two habits matter more than anything else:

1. **Never leak a secret.** (keys, certs, `.har` files, endpoints)
2. **Never ship a license-restricted SDK.** (ATAK-CIV / WinTAK SDKs)

Everything below reinforces those two.

---

## Step 1 — Read the contract (15 min)
- [`CLAUDE.md`](../CLAUDE.md) — how agents must behave in this repo
- [`SECURITY.md`](../SECURITY.md) — the mandatory security policy
- [`docs/OPSEC.md`](OPSEC.md) — operational security

If you only remember one page, remember `SECURITY.md` §2 (what never gets
committed).

---

## Step 2 — Pick your stack
| You're building… | Stack | Copy these |
|---|---|---|
| ATAK plugin | Android/Gradle/Java | `templates/gitignore/atak-android.gitignore`, `templates/claude/CLAUDE.atak.md`, `templates/local.properties.example` |
| WinTAK plugin | C#/.NET/WPF | `templates/gitignore/wintak-dotnet.gitignore`, `templates/claude/CLAUDE.wintak.md`, `templates/appsettings.example.json` |
| CloudTAK plugin | Vue 3/TS | `templates/gitignore/webtak-cloudtak.gitignore`, `templates/claude/CLAUDE.cloudtak.md` |
| WebTAK plugin | JS/TS | `templates/gitignore/webtak-cloudtak.gitignore` |
| TAK Server / Authentik / infra | IaC/Docker | `templates/gitignore/infra-tak.gitignore`, `templates/claude/CLAUDE.infra.md` |

---

## Step 3 — Set up locally (secrets stay OFF git)
1. Copy the right `*.example` file → its real local name (e.g.
   `local.properties`, `appsettings.local.json`, `.env`). These are **gitignored**.
2. Fill in **your machine's** paths and **your** credentials. Real values go
   only in the gitignored local file — never in a committed file, never in chat.
3. Download the SDK from the TAK Product Center and reference it by local path.
   Do not add it to git.

---

## Step 4 — Install the guardrails
```bash
# From your repo root:
bash scripts/install-hooks.sh        # Windows: powershell -ExecutionPolicy Bypass -File scripts\install-hooks.ps1
bash scripts/preflight-secret-scan.sh   # confirm a clean baseline
```
This wires a pre-commit secret scan and verifies nothing sensitive is already
staged. The CI workflow (`.github/workflows/secret-scan.yml`) scans again on
every push/PR.

---

## Step 5 — Learn to drive the agent
Read [`AGENT-PLAYBOOK.md`](AGENT-PLAYBOOK.md). The short version:
- Give the agent small, specific tasks.
- Make it **plan before** large/destructive changes.
- Review every staged diff before you let it commit.
- Never let it `git add .`, disable a hook, or push without your say-so.

---

## Step 6 — Your first change (dry run)
1. Branch: `git switch -c chore/onboarding-smoke-test`
2. Make a trivial doc edit.
3. `git add <that file>` — explicitly, not `.`
4. `git diff --staged` — read it.
5. Commit. Watch the pre-commit scan run.
6. Delete the branch. You're ready.

---

## Need-to-know quick links
- TAK domain primer → [`TAK-PRIMER.md`](TAK-PRIMER.md)
- Pre-commit / leaked-secret steps → [`SECURITY-CHECKLIST.md`](SECURITY-CHECKLIST.md)
- Stuck or unsure? **Ask the maintainer before doing anything irreversible.**
