#!/usr/bin/env python3
"""Repository guards from AGENTS.md: files and text that must not be committed.

Run from anywhere inside the repository: python3 -I tools/ci/guards.py
The checks read the tracked files, so they also catch a force-added file that
.gitignore would have excluded. Values that identify the author's unit,
network or machines are not listed here because this file is public.
"""
import os
import re
import subprocess
import sys

ROOT = subprocess.check_output(
    ["git", "rev-parse", "--show-toplevel"], text=True).strip()
GITHUB = os.environ.get("GITHUB_ACTIONS") == "true"
errors = []


def fail(path, line, msg):
    errors.append((path, line, msg))
    if GITHUB:
        print(f"::error file={path},line={line}::{msg}")
    else:
        print(f"{path}:{line}: {msg}")


tracked = subprocess.check_output(
    ["git", "-C", ROOT, "ls-files", "-z"], text=True).split("\0")
tracked = [p for p in tracked if p and os.path.isfile(os.path.join(ROOT, p))]

# Files that AGENTS.md excludes from the repository.
FORBIDDEN_PATH = re.compile(
    r"(\.(bin|img|zip|rar|br|dat|apk|jar|jks|pk8)$|\.key\.pem$"
    r"|(^|/)\.env($|\.)|^(keys|unit-capture|dumps|stage|out)/)")

# Screenshots for the docs: PNG files in an img/ directory under docs/.
DOC_IMAGE = re.compile(r"^docs/(.+/)?img/[^/]+\.png$")
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"

# Patterns from the AGENTS.md pre-commit scan.
PRIVATE = re.compile(
    r"/Users/|/home/[a-z]|/Volumes/|\.local([^a-z]|$)|\.ts\.net"
    r"|(^|[^0-9.])(10|192\.168|172\.(1[6-9]|2[0-9]|3[01]))\.[0-9]+\.[0-9]+"
    r"|([0-9a-f]{2}:){5}[0-9a-f]{2}|PRIVATE KEY|ghp_|AKIA|ro\.serialno"
    r"|CarAP_[A-Za-z0-9]{5}", re.I)

# (path prefix, line regex) pairs for the matches AGENTS.md lists as intended.
ALLOW = [
    ("AGENTS.md", re.compile(r"CarAP_|ro\.serialno|git diff --cached -U0")),
    ("docs/software/keys-and-passwords.md",
     re.compile(r"192\.168\.100\.1|([0-9A-Fa-f]{2}:){15}[0-9A-Fa-f]{2}")),
    ("tools/ci/guards.py", re.compile(r"/Users/|ro\\\.serialno")),
    ("reference/unit-V1.1.64R5/",
     re.compile(r"^\[ro\.(boot\.)?serialno\]: \[0+\]$")),
]

# Wording that AGENTS.md section 4 rules out in prose.
BANNED_WORDS = re.compile(
    r"\b(simply|robust|powerful|elegant|nicely|cleanly|of course|flat-out"
    r"|just works|dead-[a-z]+|hard-(?!brick|coded)[a-z]+|TODO|FIXME)\b", re.I)

LINK = re.compile(r"\]\(([^)\s]+)\)")


def read_text(path):
    with open(os.path.join(ROOT, path), "rb") as f:
        data = f.read()
    if b"\0" in data:
        return None
    return data.decode("utf-8", "replace")


def prose_lines(text):
    """Yield (number, line) with fenced blocks and inline code removed."""
    fenced = False
    for n, line in enumerate(text.splitlines(), 1):
        if line.lstrip().startswith("```"):
            fenced = not fenced
            continue
        if not fenced:
            yield n, re.sub(r"`[^`]*`", "", line)


for path in tracked:
    if FORBIDDEN_PATH.search(path):
        fail(path, 1, "file type or directory that must not be committed")
        continue
    if DOC_IMAGE.search(path):
        with open(os.path.join(ROOT, path), "rb") as f:
            if f.read(8) != PNG_MAGIC:
                fail(path, 1, "not a PNG file")
        continue
    text = read_text(path)
    if text is None:
        fail(path, 1, "binary file; firmware, images and dumps stay out of the repository")
        continue

    for n, line in enumerate(text.splitlines(), 1):
        if not PRIVATE.search(line):
            continue
        if any(path.startswith(p) and rx.search(line) for p, rx in ALLOW):
            continue
        fail(path, n, "matches the private-data scan in AGENTS.md section 2")

    if path.endswith(".md") and path != "AGENTS.md":
        for n, line in prose_lines(text):
            m = BANNED_WORDS.search(line)
            if m:
                fail(path, n, f"wording ruled out by AGENTS.md section 4: {m.group(0)!r}")
            for target in LINK.findall(line):
                if re.match(r"[a-z]+:", target) or target.startswith("#"):
                    continue
                rel = target.split("#")[0]
                dest = os.path.normpath(
                    os.path.join(ROOT, os.path.dirname(path), rel))
                if rel and not os.path.exists(dest):
                    fail(path, n, f"relative link to a missing file: {target}")

if errors:
    print(f"\n{len(errors)} problem(s) found", file=sys.stderr)
    sys.exit(1)
print(f"guards: {len(tracked)} tracked files checked, no problems")
