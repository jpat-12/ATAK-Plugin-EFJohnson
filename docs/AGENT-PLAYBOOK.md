# Agent Playbook — Driving AI Coders Safely in TAK Repos

How to get good work out of an AI agent (Cursor, Copilot, and others) without
letting it leak a secret or break a plugin. For the human in the loop **and** as
a reference the agent itself should follow.

---

## The loop
1. **Scope** — give the agent one specific, bounded task. Not "build the plugin";
   rather "add a CoT parser for the `a-f-G` type that reads lat/lon and logs it."
2. **Plan** — for anything non-trivial, have it state the plan and the files it
   will touch *before* editing.
3. **Do** — let it make the change, smallest diff that works.
4. **Review** — you read `git diff --staged`. Every time. This is the gate.
5. **Commit** — explicit `git add <files>`, pre-commit scan runs, then commit.
6. **Repeat.**

---

## Rules you enforce on the agent
- ❌ No `git add .` / `git add -A`. Stage files explicitly.
- ❌ No `--no-verify`, no disabling hooks or scans.
- ❌ No editing `.gitignore` to "let a file through" without you understanding why.
- ❌ No pushing, PR-opening, tagging, or publishing without your explicit OK.
- ❌ No fetching + running binaries/installers; no `curl … | bash`.
- ❌ No real secrets written anywhere, ever.
- ✅ Run the secret-scan preflight before each commit and report the result.
- ✅ Build against the repo's pinned SDK version — no silent upgrades.
- ✅ Surface and wait whenever a task seems to need a rule exception.

---

## Good prompts vs. risky prompts
| Instead of… | Say… |
|---|---|
| "Commit everything and push" | "Stage only `X.java`, show me the diff, then wait" |
| "Make the build pass" | "Build fails with <error>; propose a fix, don't change the SDK version" |
| "Add my TAK server config" | "Add a `.example` with placeholders; the real values stay in my gitignored `.env`" |
| "Clean up the repo" | "List untracked files you'd remove; I'll confirm each" |

---

## Red flags — stop the agent if you see it
- About to stage a `*.jks`, `*.keystore`, `*.pfx`, `*.p12`, `*.pem`, `.env`,
  `local.properties`, `appsettings.local.json`, `main.jar`, a `*.wpk`, or a
  `*.har`.
- Proposing to disable a hook, scan, or branch protection.
- Writing a real password/URL/token into a file.
- Force-pushing or rewriting history.
- Reaching out to an external service with repo contents.

---

## When the agent finds a secret
It must stop, tell you, and **not push**. Then follow
[`SECURITY-CHECKLIST.md`](SECURITY-CHECKLIST.md) → "Leaked secret." Remember:
rotation, not deletion, is the fix.

---

## Context hygiene
- Keep `CLAUDE.md` + the stack `CLAUDE.*.md` in the repo so the agent loads them.
- Don't paste real secrets into the chat to "help" the agent — it then may echo
  them into a file. Point it at the gitignored local file instead.
