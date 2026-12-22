# AGENTS.md — Kairn

Android EPUB reader — the private source repo; the public mirror is `kairn-reader-public`.

## Before you touch anything

- **Read the project record `F:/work/projects/kairn.md` and the procedure `F:/work/projects/kairn/procedure.md` first.** The record gate on this machine
  refuses any read or edit inside a repo until its record has been read this session.
- **Then read this file and [`README.md`](README.md).** The docs gate refuses calls into this repo
  until both are read with `read_file` this session.

## Code intelligence — App tree (`F:/App Projects/*`)

- **CodeGraph first, Gortex second.** Start with
  `mcp__codegraph__codegraph_explore(query=…, projectPath="Kairn-related/Kairn")`; it returns verbatim source,
  callers and covering tests and lifts the shell block for that repo for ~8 minutes — batch reads
  inside that window. Gortex handles impact and edit checks.
- The hook blocks grep/read/patch of source files in this repo until that explore has run; docs,
  config values and asset lists stay plain reads.

## Copy

- **Never write AI slop, and humanize every word a person reads:** interface strings, README
  prose, store text, PR bodies and commit messages. No slogan kickers, no rule-of-three
  padding, no em dashes, no `(s)` plurals, no bolded inline-label lists, no filler. Load the
  `humanizer` skill before writing or editing text, follow `F:/work/_shared/copy.md`, and run
  `python -I F:/work/_tools/copy_lint.py <dir>` over the files you touched.

## Facts for this repo

- The gradle project lives one level down (`Kairn/` inside this repo root); run gradle from there.
- `fastlane/` and `fdroid/` are store metadata: a change there is a **live** change.
- Two repos, one codebase — decide which repo is the source of truth before editing here or the mirror.

Build, test and verify: `F:/work/projects/kairn/procedure.md` (gradle runs from the inner `Kairn/` folder).
