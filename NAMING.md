# Repository Naming Convention

A consistent repo name tells you the **platform**, the **kind of thing**, and
**what it does** at a glance — and it sorts cleanly in a profile list. This is
the convention for all TAK repositories. Derived from the existing profile; it
standardizes the patterns already in heaviest use.

---

## The format

```
<Platform>-<Type>-<Name>[_<Variant>]
```

- **Hyphens (`-`)** separate the three structural segments. Always.
- **Underscore (`_`)** is reserved for:
  - a trailing **variant tag** (`_CAP`, `_CIV`, `_MIL`, `_v2`)
  - word breaks **inside** a multi-word proper Name (`WMD_Plotter`, `ATAK_ICU`)
- **PascalCase** for the Name (`QuickCapture`, `LostPersonBehavior`).
- No spaces, no double separators, no trailing separators.

---

## Segment 1 — Platform (required)

| Prefix | Use for |
|---|---|
| `ATAK` | Android TAK plugins |
| `WinTAK` | Windows TAK plugins |
| `WebTAK` | WebTAK browser plugins |
| `CloudTAK` | CloudTAK plugins / front-ends |
| `InfraTAK` | TAK Server / Authentik / infrastructure |
| `TAKPortal` | TAK plugin-hosting portal work |
| `TAK` | Client-agnostic or cross-platform (suites, icons, tooling, docs) |

> Write it `WinTAK`, not `WINTAK` or `Wintak`. Platform casing is fixed.

## Segment 2 — Type (required)

| Type | Use for |
|---|---|
| `Plugin` | A single plugin for one client |
| `PluginSuite` | A bundle / multi-plugin or multi-client project |
| `Module` | An infrastructure or library module (not a client plugin) |
| `App` | A standalone application |
| `Installer` | An installer / deployment tool |

## Segment 3 — Name (required)

PascalCase, descriptive, as short as is still clear.
`QuickCapture`, `FeatureLink`, `VideoViewer`, `LostPersonBehavior`.

## Variant tag (optional, suffix only)

Append `_<Variant>` for an audience- or version-specific build:
`_CAP` (Civil Air Patrol), `_CIV`, `_MIL`, `_v2`.
Example: `CloudTAK-Plugin-StatusBoard_CAP`.

---

## Examples (canonical)

```
ATAK-Plugin-QuickCapture
ATAK-Plugin-OpenAtlas
WinTAK-Plugin-OpenAtlas
WinTAK-Plugin-ImageFolderSync
WebTAK-Plugin-VideoViewer
CloudTAK-Plugin-StatusBoard_CAP
InfraTAK-Module-MigrateAuthentik
InfraTAK-Plugin-TAKRestreamerQRCodes
TAK-PluginSuite-FeatureLink
TAK-Template-AgentWorkspace
TAKServer-Installer
```

---

## Before / after (from the current profile)

These are the real inconsistencies the convention resolves. Rename when
convenient — GitHub keeps a redirect from the old name, so links don't break.

| Current | Canonical | Issue fixed |
|---|---|---|
| `ATAK-Plugin_AirTAK` | `ATAK-Plugin-AirTAK` | `_` → `-` before Name |
| `ATAK-Plugin_EFJohnson` | `ATAK-Plugin-EFJohnson` | `_` → `-` before Name |
| `ATAK-Plugin_OpenAtlas` | `ATAK-Plugin-OpenAtlas` | `_` → `-` before Name |
| `ATAK-Plugin_IEMA-Data` | `ATAK-Plugin-IEMA_Data` | separators normalized |
| `ATAK-Plugin_HowToGuide` | `ATAK-Plugin-HowToGuide` | `_` → `-` before Name |
| `ATAK-Plugin_FieldTAK_CAP-v2` | `ATAK-Plugin-FieldTAK_CAP_v2` | `-v2` → `_v2` variant tag |
| `ATAK_VideoStreamingPlugin` | `ATAK-Plugin-VideoStreaming` | Type as its own segment |
| `WinTAK-PluginTemplate` | `WinTAK-Plugin-Template` | missing separator |
| `WinTAK-Plugin_OpenAtlas` | `WinTAK-Plugin-OpenAtlas` | `_` → `-` before Name |
| `WinTAK_Plugin-ImageFolderSync` | `WinTAK-Plugin-ImageFolderSync` | platform separator `_` → `-` |
| `WinTAK_Plugin-VideoStream` | `WinTAK-Plugin-VideoStream` | platform separator `_` → `-` |
| `WinTAK-ICU_StandaloneApp` | `WinTAK-App-ICU` | Type segment + drop redundant "StandaloneApp" |
| `CloudTAK-Plugin_3d-Models` | `CloudTAK-Plugin-3DModels` | `_` → `-`; PascalCase Name |
| `CloudTAK-Plugin_CommandTAK_CAP` | `CloudTAK-Plugin-CommandTAK_CAP` | `_` → `-` before Name |
| `CloudTAK-Plugin_StatusBoard_CAP` | `CloudTAK-Plugin-StatusBoard_CAP` | `_` → `-` before Name |
| `CloudTAK-Plugin_Development` | `CloudTAK-Plugin-Development` | `_` → `-` before Name |
| `TACTICS-ATAK_Plugin` | `ATAK-Plugin-TACTICS` | platform-first ordering |
| `TAKSERVER-INSTALL` | `TAKServer-Installer` | casing + de-dupe w/ existing repo |
| `TAK-Template_CodeSpace` | `TAK-Template-AgentWorkspace` | ✅ renamed (agentic workspace) |

> Already consistent and left as-is: the whole `TAK-PluginSuite-*` group,
> `WebTAK-Plugin-*`, `InfraTAK-*`, and `TAK-Plugin-*`.

---

## Renaming safely

GitHub automatically redirects the old URL after a rename, so existing clones,
links, and Git remotes keep working. Still, update local remotes when you can:

```bash
gh repo rename <New-Name> --repo <owner>/<Old-Name>
git remote set-url origin https://github.com/<owner>/<New-Name>.git
```

Don't bulk-rename everything at once — rename a repo the next time you touch it.
Consistency over time beats a risky mass migration.

---

## Not a TAK project?

Unrelated repos (coursework, experiments, personal tooling) are out of scope —
name them however you like, but prefer kebab-case lowercase (`plane-catcher`) so
they're visibly distinct from the TAK fleet.
