# ADR 0004 — Read aloud: one engine, chunks, a cast between utterances

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/ReaderTts.kt` → `internal class ReaderTts`

Reads a chapter aloud. One engine, the chapter queued as chunks so a long chapter still speaks,
and a callback when the last chunk finishes so the Activity can turn the page and carry on.

With a `CastPlan` each utterance carries its own speaker, and the voices are applied BETWEEN
utterances - never inside one, because a voice can only be set while nothing is being spoken. The
engine is asked for two distinct voices in the system language and the rest of the cast comes
from pitch on those two: a phone's own TTS has far fewer voices than a book has characters.

The engine binds asynchronously and a cold bind is seconds long, so `warm` is called when the
reader opens and a `speak` that arrives first is remembered and played when it is ready - a tap
must never be a no-op.

TextToSpeech has no pause, so a pause is a stop plus the position: onRangeStart reports the
character offset of every word, `onWord` carries that offset into the chapter text, and `resume`
re-queues from it instead of restarting the chapter. Nothing here plays in the background: the
Activity stops it in onPause.
