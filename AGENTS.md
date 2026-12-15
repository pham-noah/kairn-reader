# AGENTS.md — kairn-reader

Public mirror of Kairn (Android EPUB reader); history and README are part of the product.

## Before you touch anything

- **Read the project record `F:/work/projects/kairn-reader.md` and the procedure `F:/work/projects/kairn-reader/procedure.md` first.** The record gate on this machine
  refuses any read or edit inside a repo until its record has been read this session.
- **Then read this file and [`README.md`](README.md).** The docs gate refuses calls into this repo
  until both are read with `read_file` this session.

## Code intelligence — App tree (`F:/App Projects/*`)

- **CodeGraph first, Gortex second.** Start with
  `mcp__codegraph__codegraph_explore(query=…, projectPath="Kairn-related/kairn-reader-public")`; it returns verbatim source,
  callers and covering tests and lifts the shell block for that repo for ~8 minutes — batch reads
  inside that window. Gortex handles impact and edit checks.
- The hook blocks grep/read/patch of source files in this repo until that explore has run; docs,
  config values and asset lists stay plain reads.

## Facts for this repo

- Public push. Two repos, one codebase (source is `Kairn`): decide the source of truth first.
- The build needs JDK 21 (not the machine's default JDK 25) and `ANDROID_HOME`; gradle runs from
  the `Kairn/` subfolder.

Verify: `cd "F:/App Projects/Kairn-related/kairn-reader-public/Kairn" && ./gradlew assembleDebug`.
