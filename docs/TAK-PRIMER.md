# TAK Primer — Domain Background

A short orientation for people (and agents) new to the TAK ecosystem. This is
background, not security policy — but it explains *why* the security rules exist.

---

## What is TAK?
**TAK = Team Awareness Kit** — a geospatial situational-awareness platform. It
shows a shared map with the real-time positions of team members, markers, and
data, synced through a TAK Server. Used by military, first responders,
search-and-rescue, and organizations like Civil Air Patrol.

### The clients
| Client | Platform | Build stack |
|---|---|---|
| **ATAK** (Android TAK) | Android | Java + Gradle, ATAK-CIV SDK |
| **WinTAK** | Windows | C# / .NET Framework / WPF, WinTAK SDK |
| **WebTAK** | Browser | JS/TS |
| **iTAK** | iOS | (Apple toolchain) |

### The server & infra
- **TAK Server** — routes CoT traffic, manages data packages, does cert-based
  client enrollment (mutual TLS).
- **Authentik / identity** — SSO/auth in front of TAK services.
- **Restreamers, CloudTAK, proxies** — video and web integrations.

---

## Core concepts

### CoT — Cursor on Target
The XML message format TAK uses for events (a position, a marker, a chat). A CoT
event has a type, UID, time, point (lat/lon/hae), and detail. **CoT can carry
sensitive info** — callsigns, exact coordinates, unit identifiers. Treat real
CoT as sensitive data; use fabricated samples in repos.

### Data packages / Mission packages (`.zip` / `.tak`)
Bundles of maps, markers, overlays, and config distributed to clients. May
contain operational data — don't commit real ones.

### Plugins
ATAK and WinTAK are extensible via plugins (what most repos here build):
- **ATAK plugin** — ships as part of an APK, loaded by ATAK, built against a
  specific ATAK-CIV SDK version.
- **WinTAK plugin** — ships as a `.wpk`, a Module + Button + DockPane using the
  WinTAK SDK.

### Version coupling (important!)
Plugins are tightly coupled to the client version. An ATAK 5.6 plugin generally
won't load on 5.7 without a rebuild. Repos pin a target version — respect it.

---

## Why the SDKs can't be committed
The ATAK-CIV and WinTAK SDKs come from the **TAK Product Center** under
distribution terms. They are **not redistributable** — vendoring them in a
public repo is a license violation. They stay local and are referenced by path.
This is why `main.jar`, `atak-gradle-takdev.jar`, SDK `.aar`s, and WinTAK DLLs
are all gitignored.

---

## Why OPSEC matters even in "test" data
"Test" coordinates that are actually a real base, a real callsign, or a real
frequency are an OPSEC leak the moment they hit a public repo. Always fabricate,
and label sample data as synthetic. See [`OPSEC.md`](OPSEC.md).

---

## Useful references
- TAK Product Center (official SDKs & docs) — your source for the ATAK-CIV and
  WinTAK SDKs. Download locally; never commit.
- Your org's TAK Server deployment docs (kept out of public repos).
