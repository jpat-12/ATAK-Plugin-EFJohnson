# OPSEC Guidance for TAK Repositories

Operational Security = not handing an adversary useful information. TAK software
touches real operations, so our repos follow a higher bar than typical OSS.

---

## Assume the repo is public and permanent
Even on a private repo: contributors leave, forks happen, access changes, and
history is forever. Write every commit as if an adversary will read it.

---

## What counts as OPSEC-sensitive (keep it OUT)
- **Locations** — real coordinates of bases, staging areas, team positions,
  critical infrastructure. Fabricate test coordinates (and keep them obviously
  fake, e.g. null island or a random ocean point).
- **Identities** — real callsigns, names, unit identifiers, roster data.
- **Comms** — radio frequencies, channel plans, crypto settings, QR enrollment
  payloads.
- **Endpoints** — TAK Server URLs/IPs/ports, Authentik URLs, VPN details.
- **Credentials & certs** — covered by `SECURITY.md`; also an OPSEC issue.
- **Timing / intent** — operation names, schedules, mission descriptions in
  commit messages, issues, or TODOs.

---

## Habits
- **Synthetic sample data only.** Label it: `// SYNTHETIC TEST DATA — not real`.
- **Sanitize before sharing.** Screenshots, logs, and `.har`/`.pcap` captures
  commonly contain coordinates, tokens, and endpoints. Don't attach them to
  issues or commits. (`.har`/`.pcap` are gitignored for this reason.)
- **Watch commit messages & issues.** They're public too. No real op details.
- **Minimize.** Don't document your production topology in a plugin repo.
- **Separate concerns.** Deployment/config lives in private infra repos with
  restricted access — not in plugin source repos.

---

## Before you publish or demo
- [ ] Scrubbed sample data (coordinates, callsigns, frequencies)?
- [ ] No real endpoints in code, config, README, or history?
- [ ] No screenshots showing a live map with real positions?
- [ ] Commit messages & issue text free of operational detail?
- [ ] History scanned, not just the current files?

---

## If in doubt
Ask the maintainer **before** pushing or publishing. OPSEC mistakes are cheap to
prevent and expensive (sometimes impossible) to fully undo.
