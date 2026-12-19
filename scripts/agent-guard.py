#!/usr/bin/env python3
"""
agent-guard.py — automatic safety guard for AI agents in TAK repos.

Wired into .claude/settings.json as a PreToolUse hook. It reads the pending tool
call from stdin (JSON) and BLOCKS unsafe actions before they run:

  * reading/searching secret files (.env, keystores, certs, .har, local.properties, ...)
    with the Read/Grep tools OR with any shell command that names them
  * editing/creating files in secret locations or under .git/ (hooks, config)
  * git bypasses: --no-verify / commit -n, core.hooksPath, commit-tree,
    blind staging (git add . / -A / * / :/ / -f), force pushes (-f, +ref, --mirror)
  * any git push from a repo with no .gitignore, or one with no rules in it
  * piping anything into a shell/interpreter (curl ... | bash, base64 -d | sh)
    and downloads inside $(...), `...` or <(...)

It also ASKS the human before an agent edits the guardrails themselves
(.claude/settings*.json, this script, the secret scan, hook installers, CI).

Commands are parsed, not just regex-matched: quotes and backslashes are
removed the way a shell would, compound commands (&&, ;, |, $(...)) are split,
wrappers (sudo, env, command, xargs, VAR=x) and git global options
(-C, -c, --git-dir) are skipped, and strings handed to bash -c / sh -c / eval /
powershell -Command are checked as commands too.

Blocking = exit code 2 with a plain-language reason on stderr. Asking = exit 0
with a JSON "ask" decision on stdout. Allowing = exit 0.

Fail-open vs fail-closed: an unreadable or empty hook payload is allowed (so a
harness hiccup never bricks the agent), but a command the guard cannot analyse
is BLOCKED, so a crafted command cannot skip the checks by crashing the parser.

LIMITS (be honest): this is pattern matching, not a sandbox. Values built at run
time (variables, printf, base64) can still hide a path. The permission deny-list
in .claude/settings.json and the pre-commit secret scan are the other layers.
Do not weaken this file to make something pass; see SECURITY.md.
"""
import fnmatch
import json
import os
import posixpath
import re
import shlex
import sys

# --- what counts as a secret/SDK path (never read, search, edit, or create) --
# Matched against the BASE NAME of a normalised path, case-insensitively.
SECRET_EXT = re.compile(
    r"(?i)\.(jks|keystore|bks|p12|pfx|pem|key|p8|ppk|snk|cer|crt|kdbx"
    r"|har|pcap|pcapng|dmp|hprof)$"
)
SECRET_NAME = re.compile(
    r"""(?ix)^(
        \.env | \.env\..+ | .+\.env | \.envrc
      | android_keystore | local\.properties | appsettings\.local\.json
      | local\.settings\.json | secrets\.properties | signing\.properties
      | release\.properties | keystore\.properties
      | credentials\.json | token\.json | client_secret.*\.json
      | CoreConfig\.xml | main\.jar | atak-gradle-takdev\.jar
      | id_rsa | id_dsa | id_ecdsa | id_ed25519
      | \.git-credentials | \.netrc | _netrc | \.pgpass | \.htpasswd
    )$""",
)
# Committed placeholder siblings (.env.example, appsettings.example.json, ...).
# Only the base name counts, so "examples/local.properties" is still a secret.
EXAMPLE_NAME = re.compile(r"(?i)(^|[._-])(example|sample|template)([._-]|$)")
NEVER_EXAMPLE = re.compile(r"(?i)\.(jks|keystore|bks|p12|pfx|kdbx|har|pcap|pcapng|dmp|hprof)$")
# Windows 8.3 short names (LOCAL~1.PRO) can alias any file; treat as suspect.
SHORT_NAME = re.compile(r"^[^.~]{1,6}~\d+\.[^.]{1,3}$")

# Names used to decide whether a glob (cat *.jks, .e*) could expand to a secret.
SECRET_SAMPLES = [
    ".env", ".env.local", ".envrc", "x.env", "x.jks", "x.keystore", "x.bks", "x.p12", "x.pfx",
    "x.pem", "x.key", "x.p8", "x.ppk", "x.snk", "x.har", "x.kdbx", "x.pcap",
    "local.properties", "secrets.properties", "signing.properties",
    "release.properties", "keystore.properties", "credentials.json", "token.json",
    "appsettings.local.json", "local.settings.json", "CoreConfig.xml",
    "android_keystore", "id_rsa", "id_ed25519", ".git-credentials", ".netrc",
    "main.jar", "atak-gradle-takdev.jar",
]
# Globs too generic to treat as "aimed at" a secret (ls *, src/*.xml).
GENERIC_GLOB = re.compile(r"^(\*+(\.\*+)?|\*\.(json|xml|jar|txt|md))$", re.I)


def normalise(p):
    """Collapse the path tricks an agent (or attacker) might use."""
    p = str(p).strip().replace("\\", "/")
    p = re.sub(r"::\$\w+$", "", p)            # NTFS stream:  file::$DATA
    p = re.sub(r"(?<=[^:/]):[^/:]*\$\w+$", "", p)
    parts = [seg.rstrip(" .") if seg not in (".", "..") else seg for seg in p.split("/")]
    p = "/".join(parts)
    if p:
        p = posixpath.normpath(p)
    return p


def base_name(p):
    return normalise(p).rstrip("/").rsplit("/", 1)[-1]


def is_secret_name(base):
    if not base:
        return False
    if NEVER_EXAMPLE.search(base):
        return True
    if EXAMPLE_NAME.search(base):
        return False
    return bool(SECRET_EXT.search(base) or SECRET_NAME.search(base) or SHORT_NAME.match(base))


def is_secret_path(p):
    if not p:
        return False
    if is_secret_name(base_name(p)):
        return True
    # A symlink that points at a secret is still the secret.
    try:
        real = os.path.realpath(str(p))
        if real != os.path.abspath(str(p)) and is_secret_name(base_name(real)):
            return True
    except (OSError, ValueError):
        pass
    return False


def glob_could_hit_secret(token):
    base = base_name(token)
    if not any(ch in base for ch in "*?["):
        return False
    if GENERIC_GLOB.match(base):
        return False
    for sample in SECRET_SAMPLES:
        if sample.startswith(".") and not base.startswith((".", "[")):
            continue  # shells don't expand * to dotfiles
        if fnmatch.fnmatch(sample.lower(), base.lower()):
            return True
    return False


# --- guardrail files the agent may only change with a human's OK -------------
PROTECTED = re.compile(
    r"""(?ix)(^|/)(
        \.claude/settings(\.local)?\.json
      | scripts/agent-guard\.py | scripts/secret_scan\.py
      | scripts/preflight-secret-scan\.(sh|ps1) | scripts/install-hooks\.(sh|ps1)
      | scripts/gitignore-gate\.sh
      | \.github/workflows/[^/]+ | \.github/dependabot\.ya?ml
      | \.git/config
    )$""",
)


def protected_path(p):
    n = normalise(p)
    return bool(PROTECTED.search(n))


def git_internal(p):
    n = normalise(p)
    return bool(re.search(r"(?i)(^|/)\.git/hooks(/|$)", n))


HELP = "  See SECURITY.md and docs/SECURITY-CHECKLIST.md. A block means the guard is working."


class Block(Exception):
    pass


class Ask(Exception):
    pass


def block(reason):
    sys.stderr.write("BLOCKED by agent-guard: " + reason + "\n" + HELP + "\n")
    sys.exit(2)


def ask(reason):
    sys.stdout.write(json.dumps({"hookSpecificOutput": {
        "hookEventName": "PreToolUse",
        "permissionDecision": "ask",
        "permissionDecisionReason": "agent-guard: " + reason,
    }}))
    sys.exit(0)


# --- shell analysis ----------------------------------------------------------
REASON = {
    "secret": ("That command touches a secret or license-restricted file ({0}). The agent "
               "must not read, copy, search or write it. If you only need to mention the name "
               "(e.g. in .gitignore), use the Edit tool instead."),
    "noverify": "That command skips the git hooks (--no-verify / -n / hooksPath / commit-tree). Never bypass them.",
    "addall": "Blind or forced staging (git add . / -A / * / :/ / -f) can sweep in secrets or SDKs. Stage files explicitly: git add <file>.",
    "force": "Force-pushing can destroy history. Not allowed here - ask a human if you truly need it.",
    "pipe": "Piping data straight into a shell or interpreter is a code-execution risk. Save it, inspect it, then run it deliberately.",
    "fetchexec": "Running a download inside $(...), `...` or <(...) executes untrusted content. Download, inspect, then run deliberately.",
    "hooks": "That command touches .git/hooks, which hold the pre-commit secret scan. Not allowed.",
    "parse": "agent-guard could not safely analyse that command ({0}). Simplify it (no unbalanced quotes) and try again.",
}

FETCHERS = r"(curl|wget|iwr|irm|invoke-webrequest|invoke-restmethod|aria2c|lwp-request|bitsadmin|start-bitstransfer)"
SHELLS = {"sh", "bash", "zsh", "dash", "ksh", "fish", "csh", "tcsh", "ash", "busybox",
          "pwsh", "powershell", "powershell.exe", "pwsh.exe", "cmd", "cmd.exe"}
INTERPRETERS = {"python", "python2", "python3", "py", "node", "deno", "bun", "perl",
                "ruby", "php", "lua", "osascript"}
WRAPPERS = {"sudo", "doas", "env", "command", "builtin", "exec", "nice", "nohup", "time",
            "timeout", "stdbuf", "xargs", "unbuffer", "chronic", "caffeinate", "watch",
            "strace", "ltrace", "busybox", "noglob", "&", "!"}
WRITE_VERBS = {"sed", "perl", "tee", "cp", "mv", "rm", "ln", "chmod", "chown", "truncate",
               "dd", "install", "rsync", "unlink", "shred", "touch", "patch", "set-content",
               "add-content", "out-file", "remove-item", "copy-item", "move-item", "new-item",
               "rename-item", "clear-content", "del", "erase", "copy", "move", "ren", "git"}
# Options whose value is a human message, not a path (git commit -m "ignore .env").
MESSAGE_OPTS = {"-m", "--message", "--body", "--title", "--notes", "--subject", "-t"}
SPLIT_OPS = {"&&", "||", ";", "|", "&", "|&", ";;", "\n", "(", ")", "{", "}"}
REDIRECTS = {">", ">>", "<", "<<", "<<<", ">|", "&>", "&>>", "2>", "2>>", "1>", ">&", "<&"}


def decode_ansi_c(cmd):
    """Expand bash $'..' strings ($'\\x2eenv' -> '.env') before tokenising."""
    def rep(m):
        try:
            body = m.group(1).encode("latin-1", "backslashreplace").decode("unicode_escape")
        except Exception:
            body = m.group(1)
        return "'" + body.replace("'", "") + "'"
    return re.sub(r"\$'((?:[^'\\]|\\.)*)'", rep, cmd)


def tokenize(cmd):
    """Shell-like tokens with quotes removed and operators split out."""
    lex = shlex.shlex(cmd, posix=True, punctuation_chars=";&|()<>")
    lex.whitespace_split = True
    lex.commenters = ""
    return list(lex)


def split_segments(tokens):
    segs, cur, piped = [], [], False
    for t in tokens:
        if t in SPLIT_OPS or (set(t) <= set(";&|()") and t):
            if cur:
                segs.append((cur, piped))
            cur, piped = [], t in ("|", "|&")
            continue
        cur.append(t)
    if cur:
        segs.append((cur, piped))
    return segs


def prog(tok):
    return base_name(tok).lower()


def strip_wrappers(seg):
    i = 0
    while i < len(seg):
        t = seg[i]
        if re.match(r"^[A-Za-z_][A-Za-z0-9_]*=", t):       # VAR=value
            i += 1
            continue
        name = prog(t)
        if name in WRAPPERS:
            i += 1
            while i < len(seg) and seg[i].startswith("-"):
                i += 1
            if name in ("timeout",) and i < len(seg) and re.match(r"^\d", seg[i]):
                i += 1
            continue
        break
    return seg[i:]


def fragments(tok):
    """Pieces of a token that might be a path (--file=.env, HEAD:.env, @.env)."""
    out = [tok]
    out += [f for f in re.split(r"[=,;:@<>|&()\[\]{}'\"`\s]+", tok) if f]
    return out


def check_paths(seg):
    skip_next = False
    for t in seg:
        if skip_next:
            skip_next = False
            continue
        if t in MESSAGE_OPTS or re.match(r"^-[a-zA-Z]*m$", t):
            skip_next = True
            continue
        if re.match(r"^--(message|body|title|notes|subject)=", t):
            continue
        for f in fragments(t):
            if is_secret_path(f) or glob_could_hit_secret(f):
                raise Block(REASON["secret"].format(base_name(f)))
            if git_internal(f):
                raise Block(REASON["hooks"])


def check_protected_write(seg):
    verb = prog(seg[0]) if seg else ""
    redirect_targets = [seg[i + 1] for i, t in enumerate(seg[:-1]) if t in REDIRECTS and t.startswith((">", "&", "1", "2"))]
    for t in redirect_targets:
        if protected_path(t):
            raise Ask("this command writes to a guardrail file (%s). A human must approve changes to the safety controls." % base_name(t))
    if verb in WRITE_VERBS or verb.startswith(("set-", "remove-", "out-")):
        if verb == "sed" and not any(a.startswith("-i") or a == "--in-place" for a in seg[1:]):
            return
        if verb == "perl" and not any(re.match(r"^-\w*i", a) for a in seg[1:]):
            return
        if verb == "git" and not (len(seg) > 1 and seg[1] in ("checkout", "restore", "rm", "mv", "apply", "config")):
            return
        for t in seg[1:]:
            if protected_path(t):
                raise Ask("this command changes a guardrail file (%s). A human must approve changes to the safety controls." % base_name(t))


GIT_GLOBAL_WITH_ARG = {"-C", "-c", "--git-dir", "--work-tree", "--namespace", "--exec-path",
                       "--super-prefix", "--config-env", "--attr-source"}


# Working directory of the pending tool call (set in main); git -C is resolved against it.
CWD = None


def gitignore_problem(root):
    """Why a push from `root` must be blocked, or None. Mirrors scripts/gitignore-gate.sh."""
    path = os.path.join(root, ".gitignore")
    if not os.path.isfile(path):
        return "this repository has no .gitignore."
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            s = line.strip()
            if s and not s.startswith("#"):
                return None
    return "the .gitignore is empty (no ignore rules)."


def repo_root(start):
    d = os.path.abspath(start)
    while True:
        if os.path.exists(os.path.join(d, ".git")):
            return d
        parent = os.path.dirname(d)
        if parent == d:
            return os.path.abspath(start)
        d = parent


def check_push_gitignore(git_dir_opt):
    start = CWD or os.environ.get("CLAUDE_PROJECT_DIR") or os.getcwd()
    if git_dir_opt:
        start = os.path.join(start, os.path.expanduser(git_dir_opt))
    problem = gitignore_problem(repo_root(start))
    if problem:
        raise Block("push blocked: " + problem + " Check the security requirements and "
                    "constraints before pushing, and add a .gitignore that covers secrets, "
                    "SDKs and build output (templates/gitignore/ has one per stack).")


def analyse_git(args, depth):
    """args = tokens after the 'git' program token."""
    i = 0
    dash_c = None
    while i < len(args) and args[i].startswith("-"):
        opt = args[i]
        if opt == "-C" and i + 1 < len(args):
            dash_c = os.path.join(dash_c, args[i + 1]) if dash_c else args[i + 1]
        if opt in ("-c", "--config-env") and i + 1 < len(args):
            check_git_config(args[i + 1], depth)
            i += 2
            continue
        if opt.startswith(("-c", "--config-env=")) and opt not in ("-c",):
            check_git_config(opt.split("=", 1)[-1] if opt.startswith("--") else opt[2:], depth)
        if opt in GIT_GLOBAL_WITH_ARG:
            i += 2
            continue
        i += 1
    if i >= len(args):
        return
    sub, rest = args[i].lower(), args[i + 1:]

    if sub in ("commit-tree",):
        raise Block(REASON["noverify"])
    if sub == "config":
        for j, a in enumerate(rest):
            if a.lower().startswith("alias.") and j + 1 < len(rest):
                check_alias(rest[j + 1], depth)
    if sub in ("commit", "merge", "am", "rebase", "push", "cherry-pick", "revert", "pull"):
        for a in rest:
            if a == "--":
                break
            if re.match(r"^--no-veri", a):
                raise Block(REASON["noverify"])
            if sub == "commit" and re.match(r"^-[A-Za-z]+$", a):
                for ch in a[1:]:
                    if ch == "n":
                        raise Block(REASON["noverify"])
                    if ch in "mFcCtuS":
                        break
    if sub in ("add", "stage"):
        after_dd = False
        for a in rest:
            if a == "--":
                after_dd = True
                continue
            if not after_dd and a.startswith("--"):
                name = a.split("=", 1)[0]
                if any(name == o or (len(name) >= 4 and o.startswith(name))
                       for o in ("--all", "--force", "--no-ignore-removal")):
                    raise Block(REASON["addall"])
                continue
            if not after_dd and re.match(r"^-[A-Za-z]+$", a):
                if "A" in a or "f" in a:
                    raise Block(REASON["addall"])
                continue
            if is_blind_pathspec(a):
                raise Block(REASON["addall"])
    if sub == "push":
        for a in rest:
            if a == "--":
                break
            if a.startswith("--"):
                name = a.split("=", 1)[0]
                if name.startswith("--for") or name.startswith("--mir") or name == "--force-with-lease":
                    raise Block(REASON["force"])
                continue
            if re.match(r"^-[A-Za-z]+$", a):
                for ch in a[1:]:
                    if ch == "f":
                        raise Block(REASON["force"])
                    if ch == "o":
                        break
                continue
            if a.startswith("+") or re.search(r":\+|^\+", a):
                raise Block(REASON["force"])
        check_push_gitignore(dash_c)


def is_blind_pathspec(a):
    if a in ("*", "**", "$PWD", "${PWD}", "$(pwd)", "`pwd`"):
        return True
    if a.startswith(":"):
        # :/  :(top)  :(top,glob)**  :/.  -> whole repo
        magic = re.match(r"^:(\(([^)]*)\)|/)?(.*)$", a)
        if magic:
            words = (magic.group(2) or "").split(",")
            body = magic.group(3)
            if magic.group(1) == "/" or "top" in words:
                return body in ("", ".", "*", "**", "/")
            if not magic.group(1) and body.startswith("/"):
                return body.strip("/") in ("", ".")
    n = normalise(a)
    if n in (".", "") or re.match(r"^(\.\./?)+\.?\.?$", n + "/") or re.fullmatch(r"(\.\.)(/\.\.)*", n):
        return True
    if re.fullmatch(r"[*./]+", a):
        return True
    return False


def check_git_config(kv, depth):
    k = kv.split("=", 1)[0].lower()
    if "hookspath" in k:
        raise Block(REASON["noverify"])
    if k.startswith("alias.") and "=" in kv:
        check_alias(kv.split("=", 1)[1], depth)


def check_alias(value, depth):
    value = value.strip()
    if value.startswith("!"):
        analyse(value[1:], depth + 1)
    else:
        analyse("git " + value, depth + 1)


def analyse(cmd, depth=0):
    if depth > 6:
        raise Block(REASON["parse"].format("too deeply nested"))
    raw = cmd

    # Belt-and-braces regexes on the raw text (these survive odd quoting).
    if re.search(r"--no-verify\b", raw) or re.search(r"(?i)hooks-?path", raw):
        raise Block(REASON["noverify"])
    if re.search(r"(?i)GIT_CONFIG_(PARAMETERS|COUNT|KEY_\d+)", raw) and re.search(r"(?i)hooks", raw):
        raise Block(REASON["noverify"])
    if re.search(r"(?i)\.git[/\\]+(\.?[/\\]+)*hooks\b", raw):
        raise Block(REASON["hooks"])
    if re.search(r"(?i)(\$\(|`|<\(|\bsource\s+<\()\s*(sudo\s+)?" + FETCHERS + r"\b", raw):
        raise Block(REASON["fetchexec"])
    if re.search(r"(?i)\b" + FETCHERS + r"\b[^\n|]*\|\s*(sudo\s+)?(sh|bash|zsh|python3?|node|iex|invoke-expression)\b", raw):
        raise Block(REASON["pipe"])
    if re.search(r"(?i)\|\s*(iex|invoke-expression)\b", raw):
        raise Block(REASON["pipe"])

    text = decode_ansi_c(raw)
    # Treat substitutions as separate commands: $(x), `x`, <(x), >(x).
    text = re.sub(r"\$\(|<\(|>\(", " ; ", text)
    text = text.replace("`", " ; ")
    try:
        tokens = tokenize(text)
    except ValueError as exc:
        try:
            tokens = tokenize(text + "'")
        except ValueError:
            try:
                tokens = tokenize(text + '"')
            except ValueError:
                raise Block(REASON["parse"].format(exc))

    for seg, piped in split_segments(tokens):
        seg = [t for t in seg if t != ""]
        if not seg:
            continue
        check_paths(seg)
        check_protected_write(seg)
        core = strip_wrappers(seg)
        if not core:
            continue
        name = prog(core[0])
        if name.endswith(".exe"):
            name = name[:-4]
        args = core[1:]

        if piped:
            if name in ("iex", "invoke-expression"):
                raise Block(REASON["pipe"])
            if name in SHELLS or name in INTERPRETERS:
                script_args = [a for a in args if not a.startswith("-")]
                runs_code = any(a in ("-c", "-e", "-command", "/c", "--eval", "-m") or
                                a.lower() in ("-command", "-c") for a in args)
                if not script_args and not runs_code:
                    raise Block(REASON["pipe"])
                if args[:1] == ["-"] or "-s" in args:
                    raise Block(REASON["pipe"])

        # Strings handed to another shell are commands too.
        if name in SHELLS or name in ("eval", "su", "ssh", "invoke-expression", "iex", "start-process"):
            for a in args:
                if not a.startswith("-") or len(a) > 3:
                    if re.search(r"\s", a) or name == "eval":
                        analyse(a, depth + 1)
        if name == "eval":
            analyse(" ".join(args), depth + 1)

        if name == "git":
            analyse_git(args, depth)


def main():
    raw = sys.stdin.read()
    try:
        data = json.loads(raw) if raw.strip() else {}
    except Exception:
        # Don't brick the agent on a harness hiccup; allow and move on.
        sys.exit(0)
    if not isinstance(data, dict):
        sys.exit(0)

    global CWD
    CWD = data.get("cwd") if isinstance(data.get("cwd"), str) else None
    tool = data.get("tool_name", "")
    ti = data.get("tool_input", {}) or {}
    if not isinstance(ti, dict):
        ti = {}

    try:
        # File-touching tools: block secret/SDK paths and .git internals.
        if tool in ("Read", "Edit", "Write", "MultiEdit", "NotebookEdit", "Grep"):
            for key in ("file_path", "notebook_path", "path"):
                val = ti.get(key)
                if val and is_secret_path(str(val)):
                    raise Block(f"'{val}' is a secret or license-restricted file. The agent must not read, search or write it.")
            if tool == "Grep":
                g = ti.get("glob")
                if g and (is_secret_path(str(g)) or glob_could_hit_secret(str(g))):
                    raise Block(f"Searching '{g}' would read secret files. The agent must not.")
            if tool in ("Edit", "Write", "MultiEdit", "NotebookEdit"):
                for key in ("file_path", "notebook_path"):
                    val = ti.get(key)
                    if not val:
                        continue
                    if re.search(r"(?i)(^|/)\.git/", normalise(val)):
                        raise Block("Files under .git/ (hooks, config) control the safety checks. The agent must not edit them.")
                    if protected_path(val):
                        raise Ask(f"'{val}' is a guardrail file (guard, secret scan, hooks, CI or agent settings). A human must approve this change.")

        # Shell commands: parse and check.
        if tool in ("Bash", "PowerShell"):
            analyse(str(ti.get("command", "")))
    except Block as b:
        block(str(b))
    except Ask as a:
        ask(str(a))
    except Exception as exc:  # parser bug: fail closed for commands only
        if tool in ("Bash", "PowerShell"):
            block(REASON["parse"].format(type(exc).__name__))
        sys.exit(0)

    sys.exit(0)


if __name__ == "__main__":
    main()
