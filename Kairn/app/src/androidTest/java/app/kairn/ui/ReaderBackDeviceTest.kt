package app.kairn.ui

import android.content.Intent
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kairn.KairnApp
import app.kairn.data.Book
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Back, on a device. `android:enableOnBackInvokedCallback="true"` in the manifest is what moves the reader
 * onto the OnBackPressedDispatcher, and the system's predictive animation only exists for activities that
 * opted in. Nothing in the unit suite can see this: it is the platform's dispatcher and the Activity's
 * lifecycle that decide, so the proof is that pressing Back actually takes the reader off the screen.
 *
 * Only the un-obstructed case: with a sheet open, Back closes the sheet, which is a Compose path the shots
 * already render.
 */
@RunWith(AndroidJUnit4::class)
class ReaderBackDeviceTest {

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app: KairnApp get() = inst.targetContext.applicationContext as KairnApp

    /** Copies a fixture out of the test APK and registers it as a book, as an import would. */
    private fun publish(asset: String, id: String): Book {
        val dest = File(app.store.copiesDir, "$id.epub")
        inst.context.assets.open(asset).use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
        val book = Book(id, id, "", android.net.Uri.fromFile(dest).toString())
        app.store.put(book)
        app.store.flush()
        return book
    }

    /** Waits until the reader has saved a position, i.e. until it is showing a book and not a spinner. */
    private fun awaitOpen(id: String) {
        val end = SystemClock.uptimeMillis() + 40_000
        while (SystemClock.uptimeMillis() < end) {
            if (app.store.get(id)?.locator != null) return
            SystemClock.sleep(300)
        }
        throw AssertionError("the reader never saved a position for $id")
    }

    @Test fun back_leaves_the_reader_when_nothing_is_open() {
        val id = "back-out"
        publish("paging-ltr.epub", id)
        val scenario: ActivityScenario<ReaderActivity> = ActivityScenario.launch(
            Intent(inst.targetContext, ReaderActivity::class.java)
                .putExtra(ReaderActivity.EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        try {
            awaitOpen(id)
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

            // The dispatcher posts to the main looper, so the exit is not synchronous with the call.
            val end = SystemClock.uptimeMillis() + 10_000
            var state = Lifecycle.State.RESUMED
            while (SystemClock.uptimeMillis() < end) {
                state = runCatching { scenario.state }.getOrDefault(Lifecycle.State.DESTROYED)
                if (state == Lifecycle.State.DESTROYED) break
                SystemClock.sleep(200)
            }
            assertTrue("Back did not leave the reader, still $state", state == Lifecycle.State.DESTROYED)
        } finally {
            runCatching { scenario.close() }
        }
    }
}
