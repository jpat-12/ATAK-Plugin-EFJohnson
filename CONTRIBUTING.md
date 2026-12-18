# Contributing

Thanks for building TAK software with us. Humans and AI agents both follow this.

## Ground rules
- Read [`CLAUDE.md`](CLAUDE.md) and [`SECURITY.md`](SECURITY.md) first. They win
  over convenience.
- **No secrets, no SDKs, no real mission data in git.** See `SECURITY.md` §2.
- Branch off `main` (`feat/…`, `fix/…`, `chore/…`, `docs/…`). Never commit to
  `main` directly.
- Install hooks: `bash scripts/install-hooks.sh` (or `.ps1`). Don't bypass them.

## Workflow
1. Create a branch.
2. Make the smallest change that solves the problem.
3. Stage files **explicitly** (`git add <file>`), never `git add .`.
4. Review `git diff --staged` yourself.
5. Commit (the pre-commit secret scan runs). Imperative commit messages.
6. Push and open a PR. Fill out the PR template.
7. A reviewer + the CI secret scan must pass before merge.

## Commit messages
- Imperative mood: "Add CoT parser", not "added".
- One logical change per commit.
- **No operational detail / secrets in messages** — they're public too.

## Pull requests
- Describe what and why, and which ATAK/WinTAK version it targets.
- Confirm the Security checklist in the PR template.
- Keep PRs focused and reviewable.

## Reporting security issues
Do **not** open a public issue. See [`SECURITY.md`](SECURITY.md) §7.

## Code style
Match the file you're editing. No wholesale reformatting, no debug logging left
in, no commented-out dead code.
