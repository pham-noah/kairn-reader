# Kairn 1.1.14

## The glass finally bends something

1.1.13 was about where the light falls on the backdrop. This one is about the glass itself. On Android 13 and up,
every sheet in the library tab is a lens: the page behind it is pulled, not frosted, so covers swell slightly as
the sheet rises and settle back when it goes. Then the read-aloud freeze, which turned out to be a real bug and
not a matter of taste.

## Refraction, not a blur

A sheet used to sit on a dimmed backdrop. It now sits on a `RuntimeShader` that samples the shelf underneath and
bends it, brightest at the edge, with the dispersion kept inside the outer band so text behind it does not go
red-and-blue.

Three things that cost a device pass each, and are worth writing down:

- A shader's uniforms are read when the effect is **built**, so the lens has to be rebuilt every frame or it
  freezes at all-zero and silently draws nothing.
- A shader can only sample its own layer. The shell paints the backdrop, so the sheet host paints the same wash
  inside its layer - the glass bends a colour instead of transparent black.
- The tab bar sits under the screen and would show as a strip below a sheet that covers the window, so the shell
  stands the bar down while a lens is up.

Below Android 13 the sheet keeps its ordinary dialog: no `RuntimeShader`, no pretending to have one. Android 12
gets a real backdrop blur instead, through Haze, pinned at 1.5.4 because 2.x wants compileSdk 37.

## One material, wherever a sheet is drawn

The lensed host and the Material sheet were each carrying their own scrim and grabber - `.20` against `.22`, a
flat white bar against a gradient pill - so the same sheet changed handle and dimness depending on the phone.
There is now one grabber and one set of scrim values, one plate for a header, one selected-tab card and one rail
for the sliders. Toggling Glass to Solid changes the optics, not the language.

That pass also found that the nav pill, the sheet handle and the header plate were each wearing a slightly
different white. They are one value now.

## Flow, instead of two words

"Still" and "Liquid" were tiles that needed a sentence to tell apart, which is the tell that the difference was
a *degree*. It is a slider now: Flow, from still glass to a pane that lags and ripples, with the old two words
kept as its end labels. A preview sits beside the thumb and answers it while the drag is in progress, and at zero
the lens still bends - it just stands still. The system's reduced-motion setting still outranks the slider.

## Sheets that fit, and sheets that let go

Four defects came out of opening every sheet on a phone, one at a time:

- A sheet taller than the screen drew its grabber and title under the status bar and left the last fields past the
  bottom edge. The pane is capped at the screen minus the status bar, and the body scrolls inside it, so a sheet
  that already fits measures exactly as before.
- A sheet that closed itself from its own button (Save, Create, Delete) never reset the lens, so the app came
  back as a permanent full-screen blur with no sheet on it until the activity exited. It lets go now.
- Two buttons on a row - "Mark as finished" beside "Edit details" - wanted more width than the sheet had, and one
  label broke over three lines inside a 60dp box. They share the row evenly.
- A long backup filename broke mid-word, `…12-03.zi` over `p`. It ellipsises at the end instead.

## Read aloud opens without freezing the reader

Reported as "the reader hangs when I tap Read aloud". It was an ANR, and it was deterministic: *Input dispatching
timed out, waited 5004ms*, then *tts first audio 83350ms*.

One tap did two multi-second things on the main thread. Building a `TextToSpeech` binds it to the engine, which is
2.9 s on a slow one, and splitting the chapter into speakable pieces walks every character of it. The engine is
now built on its own `HandlerThread`, the split runs there too, and every callback hops back to the main thread
before it touches any state - so the rest of the class needed no change. A split that a stop or a newer request
has overtaken is dropped rather than queued.

Measured on the emulator after the change: engine bound off the main thread, chapter split in 19 ms, first audio
at 233 ms, no ANR, and the highlight following the voice through the chapter. On a synthetic two-million-character
chapter the split is still slow - but it is slow off the UI thread, which is the difference between waiting and
freezing.

## Also in this release

- The hue rail can be scrubbed, and the wash answers while it is being dragged rather than after release.
- Every slider is painted, and the reader's default sliders get detents, so they read as detented rather than free.
- The bar floats over the page, controls catch a light on press, and the status bar frosts as the sheet rises.
- Saving a book's cover swells it very slightly and passes a sheen across it, once.
- Settings > Surface carries the Flow slider beside a live preview.
