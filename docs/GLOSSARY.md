# Glossary — Plain-English Words

Every term you'll hit as a beginner, explained without jargon. Skim it once, then
come back whenever a word trips you up.

## The basics

- **Terminal / command line** — a text window where you type commands instead of
  clicking buttons. "Open a terminal" just means open that window.
- **Command** — a line of text you type into the terminal and run by pressing
  Enter. Example: `git status`.
- **Directory / folder** — the same thing. "The project directory" = the project
  folder.
- **Path** — the address of a file or folder, like
  `C:\Users\you\projects\MyPlugin`.

## Git & GitHub (saving and sharing your work)

- **Git** — a tool that saves the history of your project, so you can see every
  change and undo mistakes. Runs on your computer.
- **GitHub** — a website that stores copies of your Git projects online, so you
  can back them up and share them.
- **Repository (repo)** — one project tracked by Git. A folder plus its whole
  history.
- **Clone** — download a copy of a repo from GitHub to your computer.
- **Commit** — a saved snapshot of your changes, with a short note describing
  them. Like a save point in a game.
- **Push** — upload your commits to GitHub.
- **Pull** — download the latest commits from GitHub.
- **Branch** — a parallel copy of your work where you can try things without
  affecting the main version. `main` is the default branch.
- **`.gitignore`** — a list of files Git should ignore (never save). We use it to
  keep secrets and big SDKs out.
- **Remote / `origin`** — the online location (on GitHub) your repo is linked to.
  `origin` is just the nickname for it.

## Building software

- **Code / source code** — the text instructions that make software work.
- **IDE** — "Integrated Development Environment," a big app for writing and
  running code. **Android Studio** (for ATAK) and **Visual Studio** (for WinTAK)
  are IDEs.
- **Build / compile** — turn the human-readable code into something the computer
  (or TAK) can run.
- **Dependency / package** — code written by other people that your project uses.
- **SDK (Software Development Kit)** — a bundle of tools and code you need to
  build for a specific platform. The **ATAK-CIV SDK** and **WinTAK SDK** let you
  build TAK plugins. ⚠️ They are **not allowed to be shared** — keep them off
  GitHub.

## TAK-specific

- **TAK (Team Awareness Kit)** — the mapping / situational-awareness platform.
- **ATAK** — TAK on Android. **WinTAK** — TAK on Windows. **WebTAK** — TAK in a
  browser. **CloudTAK** — a cloud/web TAK front-end.
- **Plugin** — an add-on that gives TAK a new feature. What you're building.
- **TAK Server** — the server that connects TAK users and shares data between
  them.
- **CoT (Cursor on Target)** — the message format TAK uses to describe things on
  the map (a position, a marker). Can contain sensitive info — use fake test
  data.
- **Data package / Mission package** — a bundle of maps and markers shared to
  TAK devices.
- **`.wpk` / `.apk`** — the finished, packaged plugin file (WinTAK `.wpk`, Android
  `.apk`).

## Security words

- **Secret** — anything that would let someone impersonate you or access
  systems: passwords, API keys, tokens, certificates.
- **Key / keystore / certificate (`.jks`, `.pfx`, `.p12`, `.pem`)** — files used
  to prove identity or sign software. **Secrets — never share them.**
- **`.env` file** — a file holding secret settings (passwords, URLs). Kept off
  GitHub.
- **`.har` file** — a recording of web traffic. Often full of passwords and
  tokens — **never share one.**
- **Rotate (a secret)** — replace a leaked secret with a new one. Deleting a
  leaked secret isn't enough; it has to be *replaced*.
- **OPSEC (operational security)** — not exposing information that could put real
  operations or people at risk (real locations, callsigns, frequencies).

## The agent / this repo

- **Agent** — the AI that writes and edits code when you describe
  what you want.
- **Hook** — an automatic check that runs at a certain moment. Our **guardrail
  hooks** stop the agent from doing unsafe things.
- **Scaffolding** — automatically creating a new project's starting files so you
  don't do it by hand. That's what `new-tak-project` does.
- **Template** — this repo. A safe starting point you copy from to begin a new
  project.

> Didn't find your word? Ask the agent: *"what does <word> mean?"* — that's a
> great use of it.
