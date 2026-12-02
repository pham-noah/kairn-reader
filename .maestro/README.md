# Maestro flows

Real-device UI paths that the JVM suites cannot reach: the "Open with" import, tab
switching, a page turning under the real renderer. Run them with:

```bash
tools/maestro.sh                    # every flow, in order
tools/maestro.sh 04_reader          # one flow by name fragment
tools/maestro.sh --with-book        # push the androidTest EPUB and import it first
```

`tools/maestro.sh` boots `neotube_35` headless if no device is attached, installs the
debug APK (running `tools/gate.sh full` first if there is none), and hands the flows to
the Maestro CLI. Override the CLI with `MAESTRO=/path/to/maestro`, the AVD with
`MAESTRO_AVD=`, the Java with `JAVA_HOME=`.

| Flow | What it pins down |
| --- | --- |
| `01_onboarding` | Fresh install → three pages → Skip lands on the library shell, not a dialog |
| `02_library_search` | The search icon opens a field that needs its own tap before keys register; an impossible query empties the shelf; back restores it |
| `03_settings` | Settings opens on Appearance; Reading defaults sits far enough down to need a scroll; **the tab keeps its scroll position** when you leave and return |
| `04_reader` | A book opens to its first chapter within 20 s, a centre tap toggles the chrome, back returns to the shelf |

Measured on this machine, AVD `neotube_35` headless at 1080x2400:

- cold headless boot: 25 s
- four flows on a warm emulator: **1m 52s**, 4/4 passed; one flow is 20–50 s
- `tools/gate.sh full` immediately before: **1m 9s, tests=399 failures=0 (45 skipped)**

## Two failures worth remembering

- An emulator left running for a long time develops crashing system services; Maestro then
  reports `Device server died during 'deviceInfo'` and no amount of retrying helps. Reboot
  the AVD — `tools/maestro.sh` does this for you by launching a fresh one.
- `- tapOn: "X"\n  optional: true` is rejected by Maestro 2.x (`Invalid Command Format`).
  The optional form is an object: `- tapOn:\n    text: "X"\n    optional: true`.

## The fixture book

`04_reader` expects a book whose title is `Kairn Time Test`, which is what the androidTest
fixture `Kairn/app/src/androidTest/assets/paging-ltr.epub` declares. `--with-book` pushes it
and imports it through the app's own `VIEW` intent filter, so the flow exercises the same
import path a reader's file manager uses.
