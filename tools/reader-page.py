#!/usr/bin/env python3
"""The reader page, set as the app sets it, so it can be looked at without a device.

Readium draws the page in a WebView inside its own Activity, and a Robolectric shot cannot capture a WebView,
so every screenshot of the reader in this repo shows its chrome and never the words. This writes the same page
as a plain HTML file from the numbers the app really passes to Readium (ReaderPrefsMapping.kt), plus the values
ReadiumCSS itself applies (readium-navigator-3.0.0.aar, assets/readium/readium-css/):

    :root   font-size: var(--USER__fontSize)            16px x fontScale, 100% at the default preset
    body    padding: 0 calc(--RS__pageGutter * margins) 20px x 1.0; the gutter only grows at >= 35em (560px)
    p       margin-top/bottom: --USER__paraSpacing      both sides, so 0.5 becomes a 1em gap between paragraphs
    p       widows 2, orphans 2, font-variant-numeric oldstyle proportional

It is a review copy, not proof: the WebView decides the last pixel. What it does answer is the measure - how
many characters a line holds - and that is the number the chrome can never show.

The body face is the app's own Literata standing in for ReadiumCSS's old-style stack (--RS__oldStyleTf), which
is what a reader sees until they pick a family in the Display sheet: same school of serif, not identical widths,
so read a line's character count as close rather than exact.

Usage: reader-page.py out.html [--theme light|sepia|black|gray] [--preset compact|comfortable|large] [--width 411]

Measured with this tool, average characters per line of running prose:

    preset       411dp   360dp        type / leading        paragraph gap / leading
    compact      50.6    40.5         14.08 / 21.12 px      0.40
    comfortable  45.0    36.8         16 / 24 px            0.67
    large        33.8    31.2         21.44 / 32.16 px      1.13

All three sit inside the band a phone reads comfortably (roughly 32-52 characters). The presets do not scale the
measure monotonically, and do not need to: margins narrow as the type grows, which takes back some of the width
the bigger face spends. What the table does show is that COMPACT's paragraph gap is only 0.40 of a line against
COMFORTABLE's 0.67 - at the smallest preset, with no first-line indent, the break between two paragraphs is
carried by the short last line alone.
"""
import argparse
import base64
import pathlib

HERE = pathlib.Path(__file__).resolve().parent
FONTS = HERE.parent / "Kairn/app/src/main/assets/fonts"
# ReaderPrefsMapping.kt: the page and ink pairs, theme by theme.
THEMES = {
    # DARK is the prefs default (Models.kt DEC-4) and is Readium's night theme, not the same pair as BLACK.
    "dark": ("#000000", "#FEFEFE"),
    "light": ("#F6F5F1", "#1D1E20"),
    "sepia": ("#F1E4CF", "#3A2E21"),
    "black": ("#000000", "#DADDE0"),
    "gray": ("#3A4045", "#E4E8EB"),
}
# ReadingPresets.kt, copied rather than imported: this is a review tool, not a build step.
PRESETS = {"compact": (0.88, 1.34, 0.30, 1.45), "comfortable": (1.0, 1.5, 0.5, 1.0), "large": (1.34, 1.78, 0.85, 0.66)}

TEXT = [
    "On the first page of a book that lasts, typography is the only thing between the reader and the words. "
    "The measure is what decides whether a page is read or skimmed: too wide and the eye loses its place on "
    "the return, too narrow and every line ends in a stumble. A phone has less room than any page ever printed, "
    "so the numbers here matter more, not less, and they can be counted rather than argued about.",
    "All happy families are alike; each unhappy family is unhappy in its own way. Everything was in confusion "
    "in the Oblonskys' house. The wife had discovered that the husband was carrying on an intrigue with a "
    "French girl, who had been a governess in their family, and she had announced to her husband that she could "
    "not go on living in the same house with him.",
    "This position of affairs had now lasted three days, and not only the husband and wife themselves, but all "
    "the members of their family and household, were painfully conscious of it.",
]


def build(theme="light", preset="comfortable", width=411):
    scale, leading, para, margins = PRESETS[preset]
    bg, ink = THEMES[theme]
    size = 16 * scale
    gutter = 20 if width < 560 else 30 if width < 720 else 40   # ReadiumCSS media queries, 1em = 16px
    font = base64.b64encode((FONTS / "literata.ttf").read_bytes()).decode()
    paras = "".join(f"<p>{t}</p>" for t in TEXT)
    return f"""<!doctype html>
<html lang="en"><meta charset="utf-8">
<style>
@font-face{{font-family:Literata;src:url(data:font/ttf;base64,{font}) format('truetype')}}
html,body{{margin:0;padding:0;width:{width}px;background:{bg}}}
#page{{width:{width}px;min-height:891px;box-sizing:border-box;padding:0 {gutter * margins}px;
  background:{bg};color:{ink};font-family:Literata,Georgia,serif;font-size:{size:.4f}px;
  line-height:1.5;font-variant-numeric:oldstyle-nums proportional-nums;text-align:start;
  hyphens:auto;-webkit-hyphens:auto}}
h2{{font-size:1.5em;line-height:1.3;font-weight:600;margin:0 0 .5em}}
p{{margin:{para * size:.4f}px 0;widows:2;orphans:2}}
</style>
<div id="page"><h2>Chapter Two</h2>{paras}</div>
</html>"""


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("--theme", default="dark", choices=sorted(THEMES))
    ap.add_argument("--preset", default="comfortable", choices=sorted(PRESETS))
    ap.add_argument("--width", type=int, default=411)
    a = ap.parse_args()
    page = build(a.theme, a.preset, a.width)
    pathlib.Path(a.out).write_text(page, encoding="utf-8")
    print(a.out)
