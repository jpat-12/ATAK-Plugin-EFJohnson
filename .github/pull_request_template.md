# Pull Request

## What & why
<!-- What does this change do, and why? -->

## TAK target
- Stack: <!-- ATAK / WinTAK / WebTAK / InfraTAK -->
- Target version: <!-- e.g. ATAK 5.6 / WinTAK 5.x -->

## Security checklist (required)
- [ ] No secrets, keys, certs, or `.env`/`local.properties`/`appsettings.local.json`
- [ ] No `.har` / `.pcap` captures
- [ ] No license-restricted SDKs (`main.jar`, SDK `.aar`, WinTAK DLLs)
- [ ] No build artifacts committed as source (`*.wpk`, `*.apk`, `*.nupkg`)
- [ ] No real coordinates / callsigns / frequencies / endpoints (OPSEC)
- [ ] `scripts/preflight-secret-scan.*` runs clean
- [ ] CI secret scan passes
- [ ] Staged files explicitly (no `git add .`); reviewed the full diff

## Testing
<!-- How was this verified? Against which ATAK/WinTAK build? -->

## Notes for reviewers
<!-- Anything to call out -->
