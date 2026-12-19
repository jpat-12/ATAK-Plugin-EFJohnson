---
description: Security + TAK-correctness review of the current staged/working changes
---

You are doing a **TAK security and correctness review** of the current changes.
Do not change any files. Report findings only.

Steps:
1. Run `git status` and `git diff --staged` (and unstaged if relevant).
2. Flag anything that violates `SECURITY.md` or `CLAUDE.md`, especially:
   - Secrets/keys/certs: `*.jks`, `*.keystore`, `*.pfx`, `*.p12`, `*.pem`,
     `*.key`, `.env`, `local.properties`, `appsettings.local.json`.
   - Captures: `*.har`, `*.pcap`.
   - License-restricted SDKs: `main.jar`, SDK `.aar`, `atak-gradle-takdev.jar`,
     WinTAK SDK DLLs.
   - Build artifacts committed as source: `*.wpk`, `*.apk`, `*.nupkg`.
   - Hard-coded TAK Server URLs/IPs/ports, real callsigns, real coordinates,
     frequencies (OPSEC).
   - Any `--no-verify`, disabled hooks, or loosened `.gitignore`.
3. Check TAK correctness: is the change consistent with the repo's pinned
   ATAK/WinTAK SDK version? Any accidental SDK/toolchain upgrade?
4. Run `bash scripts/preflight-secret-scan.sh` (or the `.ps1`) and report the result.
5. Output a short verdict: **PASS** or **BLOCK**, with the specific files/lines
   for each finding. If BLOCK, list exactly what to fix. Recommend rotation if a
   real secret is present (deletion alone is not enough).
