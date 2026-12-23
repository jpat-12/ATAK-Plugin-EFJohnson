# SECURITY POLICY — TAK Agentic CodeSpace

**Audience:** every human and every AI agent working in a repo cloned from this
template. This policy is **mandatory**, not advisory. Agents: this file is part
of your operating contract alongside [`CLAUDE.md`](CLAUDE.md).

TAK software is operational software. A leaked key or endpoint is not an
inconvenience — it can expose field teams. We hold a higher bar than a typical
open-source repo.

---

## 1. Threat model (why we are strict)

- **Public history is forever.** Anything pushed to a public repo — even if
  force-removed one minute later — must be assumed cloned, cached, and indexed.
- **Agents move fast.** An AI agent can stage and commit dozens of files in
  seconds. A single blind `git add .` can sweep in a keystore or `.har` file.
- **Supply chain.** Dependencies, SDKs, and build plugins run with your
  privileges. An untrusted jar/NuGet/npm package is code execution.
- **OPSEC.** TAK data (coordinates, callsigns, frequencies, unit identifiers)
  is sensitive even when it looks like "just test data."

---

## 2. What must NEVER be committed

### Credentials & keys
- Passwords, passphrases, PINs of any kind
- API keys, tokens, bearer tokens, OAuth client secrets, session cookies
- SSH private keys, GPG private keys
- `.env`, `.env.*`, `secrets.*`, `credentials.json`, `token.json`

### Signing material (ATAK & WinTAK)
- `*.jks`, `*.keystore`, `android_keystore`, `release.properties`,
  `signing.properties`
- `*.p12`, `*.pfx`, `*.pem`, `*.key`, `*.snk`
- Any keystore password, including in `local.properties` / `gradle.properties`
  (⚠️ the ATAK takdev default `tnttnt` is a **well-known** password — treat any
  real release key as a true secret and keep it out of tracked files)

### TAK deployment config
- TAK Server `CoreConfig.xml`, `TAKServerConfig`, truststores, client certs
- Authentik secrets, DB connection strings, restreamer credentials
- Real TAK Server URLs, IPs, ports, and enrollment endpoints

### Captures & data
- `*.har` files (HTTP Archive — these routinely contain auth headers, cookies,
  tokens, and full request bodies). **Never commit a `.har`.**
- Real CoT messages, mission packages, or data packages containing live
  callsigns/coordinates/frequencies
- Packet captures (`*.pcap`), debug logs with headers, crash dumps

### License-restricted binaries (not redistributable)
- ATAK-CIV SDK, `main.jar`, `atak-gradle-takdev.jar`, SDK `.aar`s
- WinTAK SDK DLLs / NuGet packages
- Any vendor binary you did not author

---

## 3. How secrets ARE handled

| Secret type | Where it lives | Tracked example in repo |
|---|---|---|
| Android SDK / ATAK SDK paths | `local.properties` (gitignored) | `local.properties.example` |
| ATAK keystore + passwords | `local.properties` / external keystore file | `local.properties.example` |
| WinTAK signing cert | external `.pfx`, path in local-only config | `appsettings.example.json` |
| TAK Server endpoint / certs | local env or `appsettings.local.json` (gitignored) | `.env.example` |
| CI secrets | GitHub Actions encrypted secrets, **never** in YAML | referenced by name only |

**Rule:** every secret has a committed `*.example` sibling with placeholder
values and a comment telling the next person what to put there. The real file is
gitignored. Agents fill out examples with placeholders — never real values.

---

## 4. Defense in depth (controls in this template)

1. **Strict `.gitignore`** at repo root + per-stack templates in
   `templates/gitignore/`.
2. **Pre-commit secret scan** — `scripts/preflight-secret-scan.{sh,ps1}` (both
   call one engine, `scripts/secret_scan.py`). It checks file names and the
   STAGED content for private keys, keystores/certs, cloud and GitHub tokens,
   Google and ArcGIS keys, `.har` captures, `.env` files, `otpauth://` TOTP
   URIs and passwords in URLs. Run it before every commit. Wire it as a git
   pre-commit hook (see `scripts/install-hooks.*`).
3. **CI secret scan** — `.github/workflows/secret-scan.yml` runs gitleaks on
   every push/PR and fails the build on a hit. Every GitHub Action is pinned to
   a full commit SHA; Dependabot (`.github/dependabot.yml`) proposes updates.
4. **Agent guard** — `scripts/agent-guard.py`, a PreToolUse hook in
   `.claude/settings.json`. Blocks secret reads and git hook bypasses, and asks
   a human before an agent edits the guardrails themselves. It matches
   patterns; it is not a sandbox.
5. **Branch protection** (configure on GitHub): require PR review, require the
   secret-scan check to pass, disallow force-push to `main`.
6. **`.gitattributes`** marks binaries so they are not diffed/merged as text.

No single control is trusted alone. Agents must not disable any of them.

---

## 5. Agent conduct (hard rules)

Agents working in these repos **must not**:

- Write a real secret into any file, tracked or untracked, committed or not.
- Run `git add -A` / `git add .` — stage files explicitly and review the diff.
- Use `--no-verify`, disable hooks, or edit `.gitignore`/CI to get past a scan.
- Fetch and execute binaries, SDK installers, or `curl … | sh` pipelines.
- Send repo contents, env vars, history, or local config to any external
  service without an explicit, specific go-ahead.
- Change repository visibility, branch protection, or secret-scanning settings.
- Commit directly to `main`/`master`.

Agents **must**:

- Run the secret-scan preflight before committing and report the result.
- Surface and wait when a task appears to need any hard-rule exception.
- Follow §6 immediately on discovering a secret.

---

## 6. Leaked-secret procedure

If a secret is found in the working tree or in history:

1. **Stop and do not push.** If it is unpushed and only staged/working-tree,
   remove it before any commit.
2. **Assume compromise.** If it was ever pushed (or you are unsure), the secret
   is burned. It must be **rotated/revoked at the source**, not merely deleted:
   - Keystores → generate a new keystore; re-sign; redistribute per your release
     process.
   - TAK Server / Authentik creds → rotate on the server, re-enroll affected
     clients.
   - API tokens → revoke and reissue.
3. **Scrub history** only after rotation, with `git filter-repo` (preferred) or
   BFG, then force-push **with explicit human approval** and notify anyone who
   cloned.
4. **Record it.** Note what leaked, when, and the rotation performed.

Deleting a secret from the latest commit does **not** remove it from history and
does **not** un-leak it. Rotation is the fix.

---

## 7. Reporting a vulnerability

Do not open a public issue for a security problem. Report privately to the repo
maintainer (see repo README for contact) or via GitHub's "Report a vulnerability"
(Security → Advisories) if enabled. Give maintainers reasonable time to fix
before any disclosure.

---

*When this policy and convenience conflict, the policy wins. Loosen it only
deliberately, in writing, with maintainer sign-off.*
