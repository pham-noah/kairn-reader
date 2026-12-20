#!/usr/bin/env python3
"""comment_ratchet.py - comment lines per Kotlin file may only go down.

`tools/comment-baseline.json` holds the number of lines carrying a comment in each .kt file
under Kairn/app/src, as measured by the 2026-12-19 comment audit (kairn-qa/COMMENT-AUDIT-
2026-12-19.md). The ratchet fails when a file grows past its number, and when a file the
baseline does not know carries a comment at all.

    python3 tools/comment_ratchet.py            # check against the baseline (the gate)
    python3 tools/comment_ratchet.py --write    # pull the baseline down to the tree as it is
    python3 tools/comment_ratchet.py --report   # counts only, no verdict

Deleting a comment lowers a file's count: run --write in the same commit and the ratchet
locks that in. Growing one means deleting another in the same file, or deciding the comment
is a Decision Record and raising that file's number in the same commit with a reason.
"""

import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "Kairn", "app", "src")
BASELINE = os.path.join(ROOT, "tools", "comment-baseline.json")


def comment_lines(text):
    """Line numbers (1-based) touched by a comment, char-scanning past strings."""
    lines = set()
    i, n, line = 0, len(text), 1
    while i < n:
        if text.startswith('"""', i):
            j = text.find('"""', i + 3)
            j = n if j < 0 else j + 3
            line += text.count("\n", i, j)
            i = j
            continue
        c = text[i]
        if c == "\n":
            line += 1
            i += 1
            continue
        if c == '"' or c == "'":
            q = c
            i += 1
            while i < n and text[i] != q and text[i] != "\n":
                if text[i] == "\\":
                    i += 1
                i += 1
            i += 1
            continue
        if text.startswith("//", i):
            j = text.find("\n", i)
            j = n if j < 0 else j
            lines.add(line)
            i = j
            continue
        if text.startswith("/*", i):
            depth, j, start = 0, i, line
            while j < n:
                if text.startswith("/*", j):
                    depth += 1
                    j += 2
                    continue
                if text.startswith("*/", j):
                    depth -= 1
                    j += 2
                    if depth == 0:
                        break
                    continue
                if text[j] == "\n":
                    line += 1
                j += 1
            lines.update(range(start, line + 1))
            i = j
            continue
        i += 1
    return lines


def counts():
    out = {}
    for dp, dn, fn in os.walk(SRC):
        dn[:] = sorted(d for d in dn if d not in (".git", "build"))
        for f in sorted(fn):
            if not f.endswith(".kt"):
                continue
            path = os.path.join(dp, f)
            rel = os.path.relpath(path, ROOT).replace("\\", "/")
            text = open(path, "rb").read().decode("utf-8", errors="replace").replace("\r\n", "\n")
            out[rel] = len(comment_lines(text))
    return out


def load_baseline():
    if not os.path.isfile(BASELINE):
        return {}
    with open(BASELINE, "r", encoding="utf-8") as fh:
        return json.load(fh).get("counts", {})


def write_baseline(c):
    with open(BASELINE, "w", encoding="utf-8", newline="\n") as fh:
        json.dump({
            "about": "Comment lines per .kt file under Kairn/app/src at the 2026-12-19 "
                     "comment audit (kairn-qa/COMMENT-AUDIT-2026-12-19.md). Checked by "
                     "tools/comment_ratchet.py: a file above its number, or one not listed, "
                     "fails the gate.",
            "counts": c,
        }, fh, indent=1, sort_keys=True)
        fh.write("\n")


def main(argv):
    c = counts()
    total = sum(c.values())
    if "--report" in argv:
        for k in sorted(c, key=lambda k: -c[k])[:20]:
            print("%5d  %s" % (c[k], k))
        print("%d files, %d comment lines" % (len(c), total))
        return 0

    if "--write" in argv:
        base_old = load_baseline()
        write_baseline(c)
        lowered = sum(1 for k in c if c[k] < base_old.get(k, 0))
        print("comment ratchet: wrote tools/comment-baseline.json - %d files, %d comment lines"
              " (%d files lowered)" % (len(c), total, lowered))
        return 0

    base = load_baseline()
    if not base:
        print("comment ratchet: tools/comment-baseline.json is missing - run with --write")
        return 1
    fails = []
    for k in sorted(set(c) | set(base)):
        now = c.get(k, 0)
        was = base.get(k, 0)
        if now > was:
            fails.append("%s: %d comment lines, baseline %d" % (k, now, was))
    if fails:
        print("comment ratchet: FAIL - comment lines went up (tools/comment-baseline.json):")
        for f in fails:
            print("  " + f)
        print("  Delete the extra comment, or lower the baseline in the same commit with a reason.")
        return 1
    below = [k for k in c if c[k] < base.get(k, 0)]
    print("comment ratchet: pass - %d files, %d comment lines, none above its baseline"
          % (len(c), total))
    if below:
        print("  %d file(s) below baseline - run --write to lock the lower number in" % len(below))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
