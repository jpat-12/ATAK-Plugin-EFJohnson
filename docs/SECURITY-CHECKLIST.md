# Security Checklist

Print this. Tape it to your monitor. Agents: run through it mentally before
every commit and push.

---

## ✅ Before every commit
- [ ] `git status` — do I recognize **every** file here?
- [ ] `git diff --staged` — did I read the actual diff, not just filenames?
- [ ] No `*.jks` / `*.keystore` / `android_keystore`
- [ ] No `*.pfx` / `*.p12` / `*.pem` / `*.key` / `*.snk` / `*.cer` / `*.crt`
- [ ] No `.env` / `*.env` (only `*.example` allowed)
- [ ] No `local.properties` / `appsettings.local.json` / `local.settings.json`
- [ ] No `*.har` / `*.pcap` / `*.dmp` (captures leak tokens & cookies)
- [ ] No `main.jar` / SDK `.aar` / `atak-gradle-takdev.jar` / WinTAK SDK DLLs
- [ ] No `*.wpk` / `*.apk` / `*.nupkg` build artifacts
- [ ] No real passwords, tokens, API keys, or server URLs in any committed file
- [ ] No real CoT / mission-package / data-package content (synthetic only)
- [ ] Ran `scripts/preflight-secret-scan.*` — clean
- [ ] Staged files **explicitly** (no `git add .`)
- [ ] On a feature branch, not `main`

## ✅ Before every push
- [ ] Reviewed the full commit range (`git log -p origin/main..HEAD`)
- [ ] No force-push to a shared branch
- [ ] Human has approved the push
- [ ] CI secret scan is enabled on the remote

## ✅ Before making a repo public
- [ ] Full history scanned (gitleaks `--log-opts="--all"`), not just HEAD
- [ ] A real **LICENSE** chosen (the template ships a placeholder)
- [ ] No SDK, no vendor binaries, no deployment config in history
- [ ] Branch protection + required secret-scan check configured
- [ ] README has a security contact / vuln-reporting path

---

## 🚨 Leaked-secret procedure (if a secret is committed)
1. **STOP. Do not push.** If unpushed and only staged/working-tree, remove it
   and reset before committing.
2. **Assume compromise** if it was ever pushed (or you're unsure). Deleting it
   later does **not** un-leak it.
3. **Rotate / revoke at the source** — this is the actual fix:
   - Keystore → new keystore, re-sign, redistribute per your release process.
   - TAK Server / Authentik creds → rotate on the server, re-enroll clients.
   - API token → revoke + reissue.
   - Client cert → revoke + re-issue + re-enroll.
4. **Scrub history** (after rotation): `git filter-repo` (preferred) or BFG,
   then force-push **with explicit human approval**; notify anyone who cloned.
5. **Record** what leaked, when, and the rotation done.

> A secret in git history is burned even after you delete the file. The fix is
> rotation, not a follow-up commit.
