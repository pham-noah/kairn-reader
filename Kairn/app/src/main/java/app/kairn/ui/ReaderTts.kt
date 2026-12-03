package app.kairn.ui

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.Locale

/**
 * Which engine voice and pitch a piece of text goes to. [spans] are absolute in the chapter text; [slots]
 * says which voice slot (1..[app.kairn.data.BookCast.SLOTS]) a speaker was given. [on] false means one voice.
 */
internal data class CastPlan(
    val on: Boolean = false,
    val spans: List<SpeechCast.Span> = emptyList(),
    val slots: Map<String, Int> = emptyMap(),
) {
    companion object { val NONE = CastPlan() }
}

/**
 * Reads a chapter aloud. One engine, the chapter queued as chunks so a long chapter still speaks, and a
 * callback when the last chunk finishes so the Activity can turn the page and carry on.
 *
 * With a [CastPlan] each utterance carries its own speaker, and the voices are applied BETWEEN utterances -
 * never inside one, because a voice can only be set while nothing is being spoken. The engine is asked for
 * two distinct voices in the system language and the rest of the cast comes from pitch on those two: a
 * phone's own TTS has far fewer voices than a book has characters.
 *
 * The engine binds asynchronously and a cold bind is seconds long, so [warm] is called when the reader opens
 * and a [speak] that arrives first is remembered and played when it is ready - a tap must never be a no-op.
 *
 * TextToSpeech has no pause, so a pause is a stop plus the position: onRangeStart reports the character
 * offset of every word, [onWord] carries that offset into the chapter text, and [resume] re-queues from it
 * instead of restarting the chapter. Nothing here plays in the background: the Activity stops it in onPause.
 */
internal class ReaderTts(
    context: Context,
    private val onStarted: () -> Unit,
    private val onEnded: () -> Unit,
    private val onFailed: () -> Unit,
    private val onWord: (Int) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val app = context.applicationContext
    private var engine: TextToSpeech? = null
    private var ready = false
    private var waitingText: String? = null
    private var waitingFrom = 0
    private var waitingRate = 1f
    private var waitingPlan: CastPlan = CastPlan.NONE

    private var pieces: List<ReaderLogic.TtsPiece> = emptyList()
    private var base = 0               // where the spoken text starts in the chapter
    private var index = 0              // the piece being spoken
    private var offset = 0             // characters of that piece already heard
    private var firstIndex = 0         // where the last queueing started, and from which character
    private var firstOffset = 0
    private var playing = false
    private var paused = false
    private var rate = 1f
    private var initAt = 0L
    private var initMs = 0L
    private var speakAt = 0L
    private var started = false
    private var quiet = false          // our own stop()s must not be reported as failures

    private var plan: CastPlan = CastPlan.NONE
    private var slots: List<VoiceSlot> = emptyList()
    private var appliedSlot = -1
    private var lastDoneAt = 0L
    private var previewSlot = -1
    private var previewText: String? = null
    private var previewResume: Pair<Int, Int>? = null

    private companion object { const val PREVIEW_ID = "preview" }

    /** One way of sounding: a voice the engine has, and a pitch to tell it apart from its neighbours. */
    private data class VoiceSlot(val voice: Voice?, val pitch: Float)

    /** Bind the engine while the reader is already open, so the first tap does not pay for it. */
    fun warm() = ensureEngine()

    // TextToSpeech's constructor binds to the engine and blocks its caller: 2855 ms on this emulator's
    // GoogleTTS. Built on the main thread, the first tap of Read aloud held input dispatch past its 5 s limit
    // and ANR'd the reader ("Input dispatching timed out ... ReaderActivity"). The engine is built on its own
    // looper-bearing thread instead, and every callback hops back to [main] before it touches a field, so all
    // of this class's state still belongs to one thread and nothing below had to change.
    private var ttsThread: HandlerThread? = null
    private var ttsHandler: Handler? = null
    private var creating = false
    private var pendingInit: Int? = null
    private var generation = 0        // bumps whenever a running split of the chapter is no longer wanted

    /** Built once, reused while the reader is open, and quit with the engine so a closed reader leaks nothing. */
    private fun ensureTtsHandler(): Handler {
        ttsHandler?.let { h -> if (ttsThread?.isAlive == true) return h }
        val t = HandlerThread("kairn-tts").apply { start() }
        ttsThread = t
        return Handler(t.looper).also { ttsHandler = it }
    }

    private fun ensureEngine() {
        if (engine != null || creating) return
        creating = true
        initAt = SystemClock.elapsedRealtime()
        ensureTtsHandler().post {
            val built = runCatching {
                TextToSpeech(app) { status -> main.post { onInit(status) } }
            }.getOrNull()
            main.post {
                creating = false
                if (built == null) { waitingText = null; onFailed(); return@post }
                engine = built
                built.setOnUtteranceProgressListener(progress)
                // The status can arrive before this hop: keep it until there is an engine to hand it to.
                pendingInit?.let { status -> pendingInit = null; onInit(status) }
            }
        }
    }

    /** Called on [main] only. A failed bind is reported once and retried on the next tap. */
    private fun onInit(status: Int) {
        if (engine == null) { pendingInit = status; return }
        ready = status == TextToSpeech.SUCCESS
        initMs = SystemClock.elapsedRealtime() - initAt
        Log.i("KairnPerf", "tts init ${initMs}ms ok=$ready")
        if (!ready) { waitingText = null; onFailed(); return }
        chooseVoice()
        if (previewText != null) playPreview()
        waitingText?.let { text ->
            val from = waitingFrom; val r = waitingRate; val p = waitingPlan
            waitingText = null
            speak(text, r, from, p)
        }
    }

    /** Engine callbacks land on the engine thread; each one hands its body to [main] and returns. */
    private val progress = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) { main.post { heard(utteranceId) } }

        // Word-level position: a pause resumes here, and the page and the highlight follow it.
        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            main.post { heardRange(utteranceId, start) }
        }

        override fun onDone(utteranceId: String?) { main.post { heardDone(utteranceId) } }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) { main.post { heardError(utteranceId) } }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?, errorCode: Int) { main.post { heardError(utteranceId) } }
    }

    private fun heard(utteranceId: String?) {
        val i = utteranceId?.substringBefore('/')?.toIntOrNull() ?: return
        index = i
        offset = if (i == firstIndex) firstOffset else 0
        // The number that decides whether a cast sounds broken: the silence between two utterances,
        // which is where a voice change lands. Measured on the device with KairnPerf: tts gap.
        if (lastDoneAt > 0) Log.i("KairnPerf", "tts gap ${SystemClock.elapsedRealtime() - lastDoneAt}ms before $i")
        if (started) return
        started = true
        Log.i("KairnPerf", "tts first audio ${SystemClock.elapsedRealtime() - speakAt}ms (init took ${initMs}ms)")
        onStarted()
    }

    private fun heardRange(utteranceId: String?, start: Int) {
        val id = utteranceId ?: return
        val i = id.substringBefore('/').toIntOrNull() ?: return
        val piece = pieces.getOrNull(i) ?: return
        offset = (if (i == firstIndex) firstOffset else 0) + start
        val at = base + piece.start + offset
        onWord(at)
    }

    private fun heardDone(utteranceId: String?) {
        lastDoneAt = SystemClock.elapsedRealtime()
        // A sample is not the chapter: give the chapter back from the word it stopped on, and never
        // report it as "the chapter ended" - that would turn the page for a voice preview.
        if (utteranceId == PREVIEW_ID) {
            val back = previewResume
            previewResume = null
            appliedSlot = -1
            if (back != null) {
                playing = true
                paused = false
                queueFrom(back.first, back.second)
            }
            return
        }
        if (utteranceId?.substringBefore('/') == (pieces.size - 1).toString()) {
            playing = false
            onEnded()
        }
    }

    private fun heardError(utteranceId: String?) {
        if (quiet || utteranceId == PREVIEW_ID) return
        playing = false
        onFailed()
    }

    /**
     * Prefer a voice in the system language that needs no network; otherwise leave the engine's own choice
     * alone rather than forcing `language` and losing the voice data check. The same list becomes the cast:
     * two voices is what a phone realistically has, so slots 2 upwards are those voices at another pitch.
     */
    private fun chooseVoice() {
        val e = engine ?: return
        val at = SystemClock.elapsedRealtime()
        val sys = Locale.getDefault()
        val all = runCatching { e.voices }.getOrNull().orEmpty()
        val ranked = all.filter { it.locale.language == sys.language }
            .sortedByDescending { (if (it.locale == sys) 2 else 0) * 100 + if (it.isNetworkConnectionRequired) 0 else 50 }
        val best = ranked.firstOrNull()
        val second = ranked.firstOrNull { it.name != best?.name }
        if (best != null) runCatching { e.voice = best }
        slots = listOf(
            VoiceSlot(best, 1.0f),                          // 0: the narrator
            VoiceSlot(best, 0.80f),                        // 1: the narrator, deeper
            VoiceSlot(second ?: best, 1.0f),               // 2: the engine's other voice, when it has one
            VoiceSlot(second ?: best, 1.22f),              // 3: that voice, higher
            VoiceSlot(best, 1.34f),                        // 4: the last one left, and clearly not the narrator
        )
        Log.i(
            "KairnPerf",
            "tts voice ${best?.name ?: "engine default"} ${best?.locale ?: ""} picked in ${SystemClock.elapsedRealtime() - at}ms" +
                " (${all.size} voices, ${if (second != null) 2 else 1} usable)",
        )
    }

    /** [base] is where [text] sits in the chapter, so a spoken word maps back onto the page. */
    fun speak(text: String, speechRate: Float, base: Int = 0, plan: CastPlan = CastPlan.NONE) {
        ensureEngine()
        rate = speechRate
        this.base = base
        this.plan = plan
        speakAt = SystemClock.elapsedRealtime()
        started = false
        playing = false
        paused = false
        appliedSlot = -1
        lastDoneAt = 0
        if (!ready) { waitingText = text; waitingFrom = base; waitingRate = rate; waitingPlan = plan; return }
        // Splitting the chapter into utterances is a pass over every character in it: on the stress-test book
        // (2.8M chars) that alone held the main thread for seconds right after the tap. It runs on the engine
        // thread, and [generation] drops the result if a stop, a preview or a newer speak() came first.
        val gen = ++generation
        val spans = plan.spans
        ensureTtsHandler().post {
            val at = SystemClock.elapsedRealtime()
            val split = ReaderLogic.ttsPieces(text, spans)
            Log.i("KairnPerf", "tts pieces ${split.size} in ${SystemClock.elapsedRealtime() - at}ms")
            main.post {
                if (gen != generation) return@post
                pieces = split
                if (pieces.isEmpty()) { onFailed(); return@post }
                playing = true
                queueFrom(0, 0)
            }
        }
    }

    /** Applies immediately: mid-chapter it re-queues from the word being spoken at the new rate. */
    fun setRate(speechRate: Float) {
        if (rate == speechRate) return
        rate = speechRate
        if (playing && !paused) queueFrom(index, offset)
    }

    /** A cast change is heard at once, from the word being spoken, not at the next chapter. */
    fun setCast(next: CastPlan) {
        plan = next
        if (playing && !paused) queueFrom(index, offset)
    }

    fun pause() {
        if (!playing || paused) return
        paused = true
        silentStop()
    }

    fun resume() {
        if (!playing || !paused) return
        paused = false
        queueFrom(index, offset)
    }

    fun stop() {
        generation++                      // a split still running is no longer wanted
        playing = false
        paused = false
        waitingText = null
        previewSlot = -1
        previewText = null
        silentStop()
    }

    /**
     * One line in one slot's voice, then the chapter back where it was. The cast sheet asks this: four chips
     * labelled "Voice 1-4" describe a recipe, and the only way to choose between them is to hear them.
     *
     * A preview is not a second engine - it is a flush on the one there is - so a chapter in progress is
     * remembered as (piece, offset) and re-queued when the sample finishes. The preview utterance carries a
     * non-numeric id, which the progress listener already ignores, so the page never jumps to a sample.
     */
    fun preview(slot: Int, text: String) {
        ensureEngine()
        generation++                      // the sample is what should be heard next, not a chapter still splitting
        previewSlot = slot
        previewText = text
        if (ready) playPreview()          // a cold bind plays it from the init callback instead of dropping the tap
    }

    private fun playPreview() {
        val e = engine ?: return
        val slot = previewSlot
        val text = previewText
        if (slot < 0 || text.isNullOrBlank()) return
        previewSlot = -1
        previewText = null
        previewResume = if (playing && !paused) index to offset else null
        playing = false                   // the chapter is silent from here until the sample ends
        paused = false
        waitingText = null
        silentStop()
        quiet = false
        appliedSlot = -1
        applySlot(slot)
        runCatching { e.setSpeechRate(rate) }
        e.speak(text, TextToSpeech.QUEUE_FLUSH, null, PREVIEW_ID)
    }

    fun shutdown() {
        generation++
        silentStop()
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
        creating = false
        waitingText = null
        pendingInit = null
        // The engine's callbacks arrive on this looper; with the engine gone there is nothing left to deliver.
        ttsThread?.quitSafely()
        ttsThread = null
        ttsHandler = null
    }

    private fun silentStop() {
        quiet = true
        runCatching { engine?.stop() }
    }

    /** The slot a piece is spoken in: the narrator unless the cast is on and the piece has a speaker. */
    private fun slotFor(speaker: String): Int {
        if (!plan.on || speaker.isEmpty()) return 0
        return plan.slots[speaker] ?: 0
    }

    /**
     * Voice and pitch for one utterance. Both are applied only when the speaker changes, because a
     * `setVoice` between every sentence is a round trip to the engine on every sentence.
     */
    private fun applySlot(slot: Int) {
        val e = engine ?: return
        if (slot == appliedSlot) return
        appliedSlot = slot
        val s = slots.getOrNull(slot) ?: slots.firstOrNull() ?: return
        runCatching { s.voice?.let { e.voice = it } }
        runCatching { e.setPitch(s.pitch) }
    }

    private fun queueFrom(i0: Int, off: Int) {
        val e = engine ?: return
        quiet = false
        firstIndex = i0
        firstOffset = off
        e.setSpeechRate(rate)
        // The first utterance decides whether the cast is audible at all: it must carry the voice of the
        // piece it starts on, not the voice left over from the previous chapter.
        appliedSlot = -1
        var first = true
        for (i in i0 until pieces.size) {
            val piece = pieces[i]
            applySlot(slotFor(piece.speaker))
            val body = piece.text
            val text = if (i == i0 && off > 0) body.substring(off.coerceAtMost(body.length)) else body
            val mode = if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            e.speak(text, mode, null, "$i/${pieces.size}")
            first = false
        }
    }
}
