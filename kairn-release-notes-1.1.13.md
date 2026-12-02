# Kairn 1.1.13

## A release about where the light falls

1.1.12 gave the app a quieter surface and shipped a wash that was barely there. This one makes the wash
something you choose: ten of them, at a strength you set, one of them taken from the cover of the book in your
hand. Then it fixes the one thing that was still breaking when the type got big - the row of names under them.

## Ten washes, and a dot that shows the real one

The ambient choices were drawn as hue dots, and a hue dot cannot tell Sunset from Ember: their leads are six
degrees apart, and a dot of the lead colour flattened every choice to the same brightness. Each dot now draws
the wash it stands for, so the choices separate by **where the light is** - Sunset along the bottom, Ember out
of the corner - instead of by a colour nobody could name.

The three that are not a colour take a mark instead of a dot: Custom keeps the wheel it opens, as a thin ring;
Match uses the same five-colour sweep the accent row already uses for "from the cover", because it is the same
idea and should be the same drawing; Plain draws the bare base. The Custom ring and the hue rail read one
shared stop list, so they cannot disagree about where orange sits, and the rail loses its pill corners.

Two new controls beside the dots:

- **Intensity**, 35% to 160%, one float multiplied into the recipe. It defaults to exactly 1.0, so nobody's
  existing setting moves.
- **Custom**, a hue rail from 0 to 359, persisted as a number. The wash it makes is the presets' own
  three-bloom shape with your hue, so a custom colour cannot be louder or flatter than the seven beside it.
- **Match** takes the hue of the cover you were last in - the same read the accent row's cover match does - and
  falls back to the stored hue when there is no cover rather than going invisible.

A preview tile sits above the dots: a panel of the chosen surface on the live wash, at your own strength. The
swatches show a recipe; that tile is the only thing on the page that shows the result.

A settings file written by 1.1.12 still parses: both new names are appended to the enum and the two new
values are optional reads with coercion.

## One theme row, at any size

The five page tones were drawn three times - Settings, the Display sheet, onboarding - and only Settings said
what happens when the type grows. The other two kept five names under five dots, which at 2x ran together into
one line that named nothing.

All three now call one row. While the names fit, they sit under the dots at normal type; past 1.5x the chosen
name is printed once beneath them and the rest of the names go. Five colliding names are worse than one true
one.

## The Display sheet at 2x

Looking at that sheet at 2x turned up four more places where a line only worked at one size:

- "Brightness, this app only" met "System" as "onlySyste" - control values now drop under their labels;
- the Paper gutter is 42dp at any font size, so "Paper" broke into "Pa" and "per" - the paper and ink names
  now sit above their dots rather than beside them;
- five font names in five equal segments truncated to "Def... Lite... Ma..." - a segmented control with more
  than three options becomes a full-width list of rows;
- "Custom colours" butted straight against "This book only" - the hint moves under its title.

Two- and three-way segments are untouched: a segmented pair that becomes a list is a worse control than the
one that was there. The auto-switch tiles stack full width past 1.5x, and two screens that had never been
looked at above 1.5x - onboarding and the display sheet - are now part of the shot set.

## Code that nothing calls

Found by counting every declaration against every reference in the tree rather than by reading for it: seven
symbols in the main sources are declared and never used again, and forty imports are left over from refactors
that moved the code they served. No behaviour changes. Every string, drawable, font and raw resource is still
referenced, so there were no orphaned resources to remove either.

## Proven

The JVM suite is 401 tests, 0 failures, and `lintDebug` is clean. Four Maestro flows - onboarding, search,
settings, reader - cover the paths a JVM test cannot reach, run against a headless emulator by
`tools/maestro.sh`; 4/4 in 1m52s on a warm one.

Signed with the same CN=Kairn key as every release since 0.8.2, so it installs over 1.1.12 in place.
