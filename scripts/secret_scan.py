#!/usr/bin/env python3
"""
secret_scan.py — the one secret-scan engine behind preflight-secret-scan.{sh,ps1}.

Both wrappers call this file so the bash and PowerShell hooks can never drift
apart. Standard library only (Python 3 is already required by the agent guard).

    python3 scripts/secret_scan.py            # scan what is STAGED (pre-commit)
    python3 scripts/secret_scan.py --all      # scan every tracked + untracked file

In staged mode the CONTENT that is checked is the staged blob (git's index),
not the working-tree file, so "stage a secret, then edit it out of the working
copy" does not slip past. Exit 0 = clean, 1 = findings, 2 = could not run.

Findings print the file, line and rule name, never the matched value, so the
scan itself does not copy a secret into a terminal log or CI output.

This is a lightweight net, not a guarantee. gitleaks in CI is the deep scan.
"""
import os
import re
import subprocess
import sys

MAX_BYTES = 5 * 1024 * 1024  # content-scan at most the first 5 MB of a file

# --- 1) file names that must never be committed -----------------------------
# Matched against the file's base name, case-insensitively.
FORBIDDEN_EXT = re.compile(
    r"(?i)\.(jks|keystore|bks|p12|pfx|pem|key|p8|ppk|snk|cer|crt|kdbx"
    r"|har|pcap|pcapng|dmp|hprof|wpk|apk|aab|nupkg)$"
)
FORBIDDEN_NAME = re.compile(
    r"""(?ix)^(
        android_keystore | local\.properties | appsettings\.local\.json
      | local\.settings\.json | secrets\.properties | signing\.properties
      | release\.properties | keystore\.properties
      | credentials\.json | token\.json | client_secret[^/]*\.json
      | CoreConfig\.xml | main\.jar | atak-gradle-takdev\.jar
      | id_rsa | id_dsa | id_ecdsa | id_ed25519
      | \.git-credentials | \.netrc | _netrc | \.pgpass | \.htpasswd
      | \.envrc
      | \.env | \.env\..+ | .+\.env          # dotenv files with real values
    )$""",
)
# Committed placeholder siblings (".env.example", "appsettings.example.json",
# "local.properties.example"). Binary key/capture types are never "examples".
EXAMPLE_NAME = re.compile(r"(?i)(^|[._-])(example|sample|template)([._-]|$)")
NEVER_EXAMPLE = re.compile(r"(?i)\.(jks|keystore|bks|p12|pfx|kdbx|har|pcap|pcapng|dmp|hprof)$")


def is_example(base):
    return bool(EXAMPLE_NAME.search(base)) and not NEVER_EXAMPLE.search(base)


def name_findings(path):
    base = path.replace("\\", "/").rsplit("/", 1)[-1]
    out = []
    if FORBIDDEN_EXT.search(base) and not is_example(base) or NEVER_EXAMPLE.search(base):
        out.append("forbidden file type")
    elif FORBIDDEN_NAME.search(base) and not is_example(base):
        out.append("forbidden file")
    return out


# --- 2) high-signal secret shapes: checked in EVERY text file ---------------
# Including docs and *.example files: a real key in a README is still a leak.
# Written so that no pattern's own source text matches itself, so this file
# needs no exemption.
HIGH_SIGNAL = [
    ("private-key block", re.compile(r"-----BEGIN[ A-Z0-9]*PRIVATE KEY( BLOCK)?-----")),
    ("AWS access key id", re.compile(r"\b(AKIA|ASIA|ABIA|ACCA)[0-9A-Z]{16}\b")),
    ("AWS secret access key", re.compile(
        r"(?i)aws_?secret_?access_?key[\"']?\s*[:=]\s*[\"']?[A-Za-z0-9/+]{40}(?![A-Za-z0-9/+])")),
    ("GitHub token", re.compile(r"\bgh[pousr]_[0-9A-Za-z]{30,}")),
    ("GitHub fine-grained token", re.compile(r"\bgithub_pat_[0-9A-Za-z_]{40,}")),
    ("Google API key", re.compile(r"\bAIza[0-9A-Za-z_-]{35}")),
    ("Google OAuth client secret", re.compile(r"\bGOCSPX-[0-9A-Za-z_-]{20,}")),
    ("Google OAuth access token", re.compile(r"\bya29\.[0-9A-Za-z_-]{20,}")),
    ("ArcGIS API key", re.compile(r"\bAAP[KT][0-9A-Za-z_-]{40,}")),
    ("token in URL query", re.compile(
        r"(?i)[?&](token|access_token|api_?key|apikey|key|sig|signature)=[0-9A-Za-z._~%+/-]{24,}")),
    ("Slack token", re.compile(r"\bxox[baprs]-[0-9A-Za-z-]{10,}")),
    ("JSON Web Token", re.compile(r"\beyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.")),
    ("TOTP/HOTP otpauth URI", re.compile(r"(?i)otpauth://(totp|hotp)/")),
]

# user:password@host inside a URL. The password is post-filtered for
# placeholders so docs like https://user:<password>@host stay quiet.
URL_CREDS = re.compile(r"(?i)\b[a-z][a-z0-9+.-]{1,20}://([^\s/:@'\"<>]+):([^\s/@'\"]+)@[^\s/'\"]+")

# --- 3) heuristics: skipped for docs (*.md) and *.example files --------------
# Quoted credential assignment in code, e.g. a password string literal.
QUOTED_ASSIGN = re.compile(
    r"(?i)(password|passwd|pwd|secret|token|api[_-]?key)\s*[:=]\s*[\"']([^\"' ]{6,})")
# Unquoted KEY=value / key: value in env / properties / ini / yaml files.
CONFIG_FILE = re.compile(
    r"(?i)(^|/)(\.env[^/]*|[^/]*\.env|\.envrc|[^/]*\.(properties|ini|cfg|conf|toml|ya?ml))$")
CONFIG_ASSIGN = re.compile(
    r"(?i)^\s*(export\s+)?([A-Za-z0-9_.-]*(password|passwd|pwd|secret|token|api[_-]?key|apikey"
    r"|private[_-]?key|access[_-]?key)[A-Za-z0-9_.-]*)[\"']?\s*[:=]\s*(.*?)\s*$")

PLACEHOLDER = re.compile(
    r"""(?ix)^(
        | change_?me\w* | replace\w* | your[_-]\w* | <[^>]*> | \[[^\]]*\]
      | \$\{\{.*\}\} | \$\{[^}]*\} | \$[A-Za-z_]\w* | %[A-Za-z_]\w*%
      | x+ | \*+ | \.+ | -+ | example\w* | placeholder\w* | dummy\w* | fake\w*
      | todo | tbd | none | null | nil | true | false | password | secret | pass
    )$""",
)


def is_placeholder(value):
    v = value.strip().strip("\"'").strip()
    if "#" in v and not v.startswith("#"):
        v = v.split("#", 1)[0].strip().strip("\"'")
    if v.startswith("#"):
        v = ""
    return bool(PLACEHOLDER.match(v)) or len(v) < 6


def content_findings(path, text):
    """Return [(line_no, rule)] for one file's text."""
    base = path.replace("\\", "/").rsplit("/", 1)[-1]
    lenient = base.lower().endswith(".md") or is_example(base)
    config = bool(CONFIG_FILE.search(path.replace("\\", "/")))
    out = []
    for no, line in enumerate(text.splitlines(), 1):
        for rule, rx in HIGH_SIGNAL:
            if rx.search(line):
                out.append((no, rule))
        for m in URL_CREDS.finditer(line):
            if not is_placeholder(m.group(2)):
                out.append((no, "password in URL"))
                break
        if lenient:
            continue
        m = QUOTED_ASSIGN.search(line)
        if m and not is_placeholder(m.group(2)):
            out.append((no, "credential assignment"))
        if config:
            m = CONFIG_ASSIGN.match(line)
            if m and not line.lstrip().startswith(("#", ";", "//")) and not is_placeholder(m.group(4)):
                out.append((no, "credential value in config file"))
    return out


# --- git plumbing ------------------------------------------------------------
def git(args, root):
    return subprocess.run(["git"] + args, cwd=root, capture_output=True, check=True).stdout


def list_files(root, scan_all):
    if scan_all:
        raw = git(["ls-files", "-z", "--cached", "--others", "--exclude-standard"], root)
    else:
        raw = git(["diff", "--cached", "--name-only", "-z", "--diff-filter=ACMR"], root)
    return [p for p in raw.decode("utf-8", "surrogateescape").split("\0") if p]


def read_content(root, path, scan_all):
    if scan_all:
        full = os.path.join(root, path)
        if not os.path.isfile(full):
            return None
        with open(full, "rb") as fh:
            return fh.read(MAX_BYTES)
    # Staged blob, not the working tree.
    return git(["cat-file", "blob", ":" + path], root)[:MAX_BYTES]


def main(argv):
    scan_all = "--all" in argv or "-All" in argv
    try:
        root = git(["rev-parse", "--show-toplevel"], os.getcwd()).decode().strip()
        files = list_files(root, scan_all)
    except (OSError, subprocess.CalledProcessError) as exc:
        print("SECRET SCAN COULD NOT RUN: %s" % exc, file=sys.stderr)
        return 2

    if not files:
        print("No files to scan.")
        return 0

    fail = False
    for path in files:
        for msg in name_findings(path):
            print("X %s: %s" % (msg, path))
            fail = True
        try:
            data = read_content(root, path, scan_all)
        except (OSError, subprocess.CalledProcessError):
            continue
        if not data or b"\0" in data[:8192]:
            continue  # missing or binary: name rules above still apply
        text = data.decode("utf-8", "replace")
        for no, rule in content_findings(path, text):
            print("! possible secret: %s:%d  (%s)" % (path, no, rule))
            fail = True

    print()
    if fail:
        print("SECRET SCAN FAILED - do not commit. See docs/SECURITY-CHECKLIST.md")
        print("If a hit is a false positive, DO NOT use --no-verify. Fix it or ask the maintainer.")
        return 1
    print("Secret scan clean.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
