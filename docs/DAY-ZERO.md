# Day Zero — Start Here (no coding experience needed)

👋 You've never written code before? **Perfect — you're in the right place.**
This guide takes you from a blank computer to your first working TAK project,
with an AI agent doing the heavy lifting and automatic guardrails keeping you
safe. Read top to bottom. Don't skip the safety parts.

> **The one promise of this repo:** you cannot easily leak a secret or break the
> rules, even by accident. The guardrails are automatic (see §5). Your job is to
> describe what you want; the agent writes the code; the guardrails keep it safe.

Estimated time: **about an hour**, most of it installing tools (downloads are slow).

---

## 1. What you're actually doing (plain English)

- **TAK** is a mapping/situational-awareness app used by responders and teams.
- You'll build a **plugin** — a small add-on that gives TAK a new feature.
- You won't type much code yourself. You'll use an **AI agent**
  that writes and edits code when you describe what you want.
- This folder (a **template**) gives the agent strict rules and gives you a
  one-command way to start a new project with all the safety built in.

New words (git, repo, SDK, plugin…) are all explained in
[`GLOSSARY.md`](GLOSSARY.md). Keep it open in another tab.

---

## 2. Install your tools (do these in order)

You don't need to understand these yet — just install them. Pick the section for
what you want to build; **everyone does 2.1–2.3**.

### 2.1 Git  *(the "save history" system — required for everything)*
- Windows: download from https://git-scm.com → run installer → click Next on all
  defaults → Finish. This also installs **Git Bash**, which the guardrails need.
- macOS: open the Terminal app and type `git --version`; if it offers to install
  "Command Line Tools," say yes.
- Linux: install it with your package manager, e.g. `sudo apt install git`
  (Ubuntu/Debian) or `sudo dnf install git` (Fedora).
- **Tell git who you are** (once per computer). Git refuses to save history
  ("commit") until you do. Open a new terminal and run, with your own name and
  email:
  ```
  git config --global user.name "Your Name"
  git config --global user.email "you@example.com"
  ```
  This name and email appear in the project's history, so use the ones you want
  your team (or the public, for a public repo) to see.

### 2.2 Python 3  *(powers the automatic safety guard — required)*
- Windows and macOS: download from https://www.python.org/downloads → install.
- Linux: usually already installed. If not: `sudo apt install python3` (or
  `sudo dnf install python3`).
- ⚠️ **Windows: on the first installer screen, tick "Add python.exe to PATH"**
  before clicking Install. This matters.
- ⚠️ **Windows: turn off the Microsoft Store shortcuts for Python.** Open
  Settings → Apps → Advanced app settings → **App execution aliases** and switch
  off **python.exe** and **python3.exe** ("App Installer"). Otherwise `python3`
  opens the Store instead of running Python, and the safety guard can't start.
- Check it worked: open a **new** terminal and type `python3 --version`
  (Windows: `python --version`). You should see `Python 3.x.x`.

### 2.3 Your AI coding agent  *(required)*
- Install **Claude Code** and sign in (install steps:
  https://claude.com/claude-code). It is the agent that runs
  this project's `.claude/` guardrail hooks, so the automatic safety checks are
  active from the start. On Windows it uses Git Bash from §2.1.
- Other agents (Cursor, Copilot, …) can read the rules in `CLAUDE.md`, but they
  don't run the `.claude/` hooks; only the commit-time secret scan protects you
  there.
- This is the tool you'll actually "talk to" to build things.

### 2.4 For an **ATAK** (Android) plugin
- **Android Studio** — https://developer.android.com/studio → install with
  defaults. This is the big one (several GB).
- **The ATAK-CIV SDK** — download from the **TAK Product Center** (ask your team
  for access). Save the unzipped folder somewhere easy like `C:\TAK\ATAK-SDK`.
  ⚠️ **Never put the SDK inside a project folder or on GitHub** — it's not
  allowed to be shared.

### 2.5 For a **WinTAK** (Windows) plugin
- **Visual Studio** (the Community edition is free) —
  https://visualstudio.microsoft.com → during install, check the **".NET desktop
  development"** workload.
- **WinTAK itself**, installed on the same PC. Plugins compile against the WinTAK
  you have installed.
- **The WinTAK SDK / documentation** — from the TAK Product Center. Same rule:
  keep it out of the project and off GitHub.

### 2.6 For a **WebTAK / CloudTAK** (browser) plugin
- **Node.js** — https://nodejs.org → install with defaults. CloudTAK 14 needs
  **Node 24 or newer**; check with `node --version`.
- For CloudTAK: a **CloudTAK test setup** you are allowed to rebuild (not your
  team's live server).

---

## 3. Get this template onto your computer

1. Open the terminal (Windows: "Terminal" or "Git Bash"; macOS: "Terminal").
2. Go to where you keep projects. Your new projects will be created **next to**
   the template in this same folder. For example, a new `TAK` folder in your
   home folder:
   ```
   mkdir ~/TAK
   cd ~/TAK
   ```
   (Works in Windows PowerShell, Git Bash, macOS and Linux. If `mkdir` says the
   folder already exists, that's fine.) Avoid folders synced by OneDrive or
   iCloud: syncing thousands of build files is slow and can break builds.
3. Download the template:
   ```
   git clone https://github.com/jpat-12/TAK-Template-AgentWorkspace.git
   ```
   (If your team gave you a different link, use that one.) If the repository is
   private, git asks you to sign in to GitHub: ask the owner to give your GitHub
   account access first. On Windows a sign-in window opens; on macOS/Linux the
   easiest way is to install the GitHub CLI (https://cli.github.com) and run
   `gh auth login` once.
4. Go into the template folder (every command in §4 runs from here):
   ```
   cd TAK-Template-AgentWorkspace
   ```

Don't worry about what `clone` means — it just copies the template to your
machine. Details in the [glossary](GLOSSARY.md).

---

## 4. Start your first project (one command)

From inside the template folder (§3 step 4), run the starter. It asks you a few
simple questions and sets everything up for you.

- **Windows (PowerShell or Terminal):**
  ```powershell
  powershell -ExecutionPolicy Bypass -File scripts\new-tak-project.ps1
  ```
  Windows blocks downloaded scripts by default; `-ExecutionPolicy Bypass` allows
  this one script for this one run and changes no setting. (If you installed
  PowerShell 7, `pwsh` works in place of `powershell`.)
- **macOS / Linux / Git Bash:**
  ```bash
  bash scripts/new-tak-project.sh
  ```

It will ask:
1. **What are you building?** Type the number and press Enter:
   1 ATAK (Android), 2 WinTAK (Windows), 3 WebTAK, 4 CloudTAK (browser),
   5 InfraTAK (servers and infrastructure), 6 TAK (anything else TAK-wide).
2. **A short name** for your feature, like `QuickNote`: letters and numbers
   only, starting with a capital letter, no spaces. It checks the name follows
   the team's naming rules and tells you the final repo name
   (e.g. `ATAK-Plugin-QuickNote`; see [`NAMING.md`](../NAMING.md)).
3. **Proceed? (y/n)** — type `y` and press Enter.

The project is created **next to** the template folder, for example
`TAK/ATAK-Plugin-QuickNote`. Go into it:
```
cd ../ATAK-Plugin-QuickNote
```
(use your own repo name). It already contains the right ignore rules, the
agent's instructions, a safe example config, and the automatic guardrails, all
wired up. **You didn't have to copy anything by hand.**

> Building infrastructure rather than a plugin? Name the type too:
> `--type Module` (or `-Type Module` on Windows), e.g. `InfraTAK-Module-…`.

> **Want a running head start instead of an empty folder?** Add
> `--level intermediate` (or `-Level intermediate` on Windows). For **ATAK**,
> **WinTAK** and **CloudTAK** you'll also get a small *working-shaped* starter
> plugin with one real feature and a `GETTING-STARTED.md` that walks you through
> your first build. It still ships no secrets and no SDK; it just gives your AI
> agent something real to start from. For example:
> ```bash
> bash scripts/new-tak-project.sh --level intermediate
> ```
> ```powershell
> powershell -ExecutionPolicy Bypass -File scripts\new-tak-project.ps1 -Level intermediate
> ```

---

## 5. The guardrails (why you can relax)

This setup protects you automatically. You don't have to remember any of it:

- 🛑 **The agent is blocked** from committing or pushing if a secret is detected,
  from reading your secret files, and from risky commands — even if you or it
  tries. (This is the `agent-guard` in `scripts/`, wired into `.claude/`.)
- 🧹 **A safety scan runs automatically** every time you save to history (commit),
  and again on GitHub.
- 🙈 **Secrets and SDKs are ignored by default** — they can't be added to history
  even if they're sitting in your folder.

If a guardrail stops you, it will tell you *why* in plain language and point you
to [`SECURITY-CHECKLIST.md`](SECURITY-CHECKLIST.md). **A block is the system
working, not you failing.** Don't try to disable it — ask your team instead.

The three things that must **never** go onto GitHub:
1. **Secrets** — passwords, keys, certificates, `.env` files, `.har` files.
2. **SDKs** — the ATAK/WinTAK SDK you downloaded (not allowed to be shared).
3. **Real mission data** — real coordinates, callsigns, frequencies. Use made-up
   test data.

---

## 6. Build something (talking to the agent)

Open your new project folder in your AI agent and just describe what you want, in
plain English. With Claude Code: in the terminal, `cd` into the new project
folder (§4) and type `claude`. Good first asks:

- *"Explain what the files in this project do, simply."*
- *"Add a button to the plugin that shows a message when tapped. Walk me through it."*
- *"I want to show a marker on the map at a test coordinate. How do we start?"*

Tips for working with the agent (full version in
[`AGENT-PLAYBOOK.md`](AGENT-PLAYBOOK.md)):
- Ask for **small steps** and have it **explain as it goes**.
- Before it saves (commits), ask it to **show you what changed** and explain it.
- The agent asks before it commits or pushes. Each commit runs the secret scan
  first; if the scan finds something, the commit stops (that's §5 working).
- If you don't understand a word, ask: *"what does that mean?"* — that's normal.

---

## 7. When you get stuck

- Something broke or a command failed → [`TROUBLESHOOTING.md`](TROUBLESHOOTING.md)
- A word you don't know → [`GLOSSARY.md`](GLOSSARY.md)
- A guardrail blocked you → [`SECURITY-CHECKLIST.md`](SECURITY-CHECKLIST.md),
  then ask your team.
- Still stuck → ask the agent *"I'm stuck on X, what are my options?"* or ask a
  teammate. Being stuck is part of learning, not a problem.

---

**You're ready.** Install the tools (§2), clone the template (§3), run the
starter (§4), and start describing what you want (§6). The guardrails have your
back.
