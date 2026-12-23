# Troubleshooting — When Something Goes Wrong

Beginner-friendly fixes for the most common snags. Find your symptom, try the
fix. If it's not here, ask the agent: *"I ran X and got this error: <paste>.
What does it mean and how do I fix it?"*

> Pasting an error to the agent is one of its best uses. Remove anything secret
> first (passwords, URLs, tokens).

---

## Terminal / commands

**"`git` is not recognized" / "command not found: git"**
→ Git isn't installed or the terminal was open before you installed it. Install
Git (see [`DAY-ZERO.md`](DAY-ZERO.md) §2.1), then **close and reopen** the
terminal.

**"`python3` is not recognized" (Windows)**
→ Try `python --version`. If that works, you have Python but under the name
`python`. If neither works, reinstall Python and **tick "Add python.exe to
PATH"** on the first installer screen. Reopen the terminal afterward.

**`python3` opens the Microsoft Store, or the agent says "Python 3 was not found"
(Windows)**
→ Windows ships Store shortcuts named `python.exe`/`python3.exe`. Settings →
Apps → Advanced app settings → **App execution aliases** → switch both off, then
reopen the terminal and your agent.

**"`pwsh` is not recognized" (Windows)**
→ `pwsh` is PowerShell 7. Either install it, or run the script with the built-in
PowerShell instead:
`powershell -ExecutionPolicy Bypass -File scripts\new-tak-project.ps1`.

**"running scripts is disabled on this system" (Windows)**
→ Windows blocks scripts by default. Run it as
`powershell -ExecutionPolicy Bypass -File scripts\new-tak-project.ps1`: that
allows this one script for this one run and changes no setting.

**The terminal says "permission denied" running a `.sh` script**
→ Run it with `bash` in front: `bash scripts/new-tak-project.sh`.

**I'm lost in the terminal / in the wrong folder**
→ Type `pwd` (macOS/Linux) or `cd` (Windows) to see where you are. Use
`cd "full/path/to/folder"` to move. `ls` (or `dir` on Windows) lists what's in
the current folder.

---

## The starter script (`new-tak-project`)

**"That name doesn't follow the convention"**
→ The script checks names against the team rules (see [`../NAMING.md`](../NAMING.md)).
Use letters and numbers, start each word with a capital (e.g. `QuickNote`), and
avoid spaces and symbols. The script shows you the final name before creating
anything.

**"Please tell me who you are" / "unable to auto-detect email address" when
committing**
→ Git needs your name and email once per computer (see
[`DAY-ZERO.md`](DAY-ZERO.md) §2.1):
`git config --global user.name "Your Name"` and
`git config --global user.email "you@example.com"`.

**Where did my project go?**
→ Next to the template folder, not inside it. The script prints the full path
("Will create here: …") before it creates anything. From the template folder:
`cd ../<your-repo-name>`.

**A folder with that name already exists**
→ Pick a different name, or move/rename the existing folder first. The script
won't overwrite your work.

---

## A guardrail blocked me

**The agent said it was blocked from committing / pushing / reading a file.**
→ **This is the safety system working, not a bug.** It means something looked
like a secret, an SDK, or a risky command. Read the message — it says what and
why. Then:
- If it's a real secret/SDK: good catch — keep it out. See
  [`SECURITY-CHECKLIST.md`](SECURITY-CHECKLIST.md).
- If you think it's a mistake: **don't disable the guard.** Ask a teammate or the
  maintainer. Never use `--no-verify`.

**"How do I turn off the guardrail?"**
→ Don't. It exists to protect you and the mission. If it's genuinely in the way,
that's a conversation for your team, not a switch to flip.

---

## Git & GitHub

**"Authentication failed" when pushing to GitHub**
→ GitHub needs you signed in. Install and run `gh auth login` (the GitHub CLI),
or set up a credential helper. Ask a teammate to help the first time — it's a
one-time setup.

**"Updates were rejected" / "non-fast-forward" when pushing**
→ Someone (or you, elsewhere) pushed first. Run `git pull` to get their changes,
resolve anything it asks about, then push again. If unsure, ask the agent to walk
you through it before you type anything.

**I committed something I shouldn't have (a secret!)**
→ Stop. Don't push. Go to [`SECURITY-CHECKLIST.md`](SECURITY-CHECKLIST.md) →
"Leaked-secret procedure." If it was already pushed, the secret must be
**rotated** (replaced), not just deleted. Tell your team immediately.

**I want to undo my last change**
→ Ask the agent: *"I want to undo my last commit but keep my files — how?"* (The
answer is usually `git reset --soft HEAD~1`, but let it confirm your situation
first.)

---

## Building (ATAK / WinTAK)

**Android Studio / Gradle: "SDK location not found" or build can't find the SDK**
→ Your `local.properties` isn't set up. Copy `local.properties.example` to
`local.properties` and fill in the paths to your Android SDK and the ATAK-CIV
SDK. Ask the agent to help you find the right paths.

**The build is downloading forever / seems frozen**
→ First builds download a lot. Give it several minutes. If it truly hangs, ask
the agent to check the build output.

**Visual Studio: "WinTAK SDK not found" / missing references**
→ Make sure the WinTAK SDK NuGet/DLLs are available locally and referenced. Check
the stack guide `templates/claude/CLAUDE.wintak.md`.

**"Plugin won't load in TAK"**
→ Almost always a **version mismatch**. A plugin built for ATAK 5.6 won't load on
5.7. Confirm you're building against the exact version your TAK app is.

---

## General

**It's broken and I don't know why**
→ Copy the exact error message, paste it to the agent, and ask what it means.
Describe what you did right before it broke. Most errors are common and quick to
fix once named.

**I think I made a mess of the project**
→ Your work is saved in Git history — most things are recoverable. Don't delete
anything in a panic. Ask the agent or a teammate before doing anything drastic.
