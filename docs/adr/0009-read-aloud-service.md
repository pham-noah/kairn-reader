# ADR 0009 — Read aloud out of sight: a media-playback foreground service

- Status: accepted
- Date: 2026-12-19 (recorded; the decision predates it)
- Moved from: `ui/SpeechService.kt` → `class SpeechService`

A media-playback foreground service: it stops Android reclaiming the process while Kairn reads
aloud with the screen off and the app in the background. It owns no audio - the reader keeps
reading - and reaches back into it for the five things a reader does without looking at the
phone: pause, resume, the chapter before, the chapter after, stop.

Those arrive by two roads, and only one of them needs the screen looked at: the notification
actions, and a `MediaSession` so the lock screen, a Bluetooth headset button and a car head unit
work. The session is the framework one, not the support shim, because nothing here needs a
compatibility layer and minSdk is 26.
