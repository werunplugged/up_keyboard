// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.voice

import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.App
import helium314.keyboard.voice.recognition.WhisperRecognitionEngine
import helium314.keyboard.voice.whisper.WhisperGGML
import helium314.keyboard.voice.whisper.WhisperModelLoader
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.nio.Buffer
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Closing a model frees its memory, so doing it while the native code still works with it crashes the keyboard */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowWhisperGGML::class, ShadowWhisperModelLoader::class], instrumentedPackages = ["helium314.keyboard.voice.whisper"])
class WhisperRecognitionEngineTest {
    private val engine = WhisperRecognitionEngine(ApplicationProvider.getApplicationContext<App>())

    @BeforeTest fun reset() = FakeNative.reset()

    @Test fun modelIsClosedAfterRunningInferenceEnds() {
        engine.recognize(FloatArray(16000), "en")
        assertTrue(FakeNative.inferStarted.await(5, TimeUnit.SECONDS))

        engine.cleanup()
        assertTrue(FakeNative.canceled)
        assertFalse(FakeNative.closed.await(300, TimeUnit.MILLISECONDS))

        FakeNative.letInferEnd.countDown()
        assertTrue(FakeNative.closed.await(5, TimeUnit.SECONDS))
        assertFalse(FakeNative.closedWhileRunning)
    }

    @Test fun idleModelIsClosedOnce() {
        FakeNative.letInferEnd.countDown()
        engine.recognize(FloatArray(16000), "en")
        assertTrue(FakeNative.inferStarted.await(5, TimeUnit.SECONDS))
        engine.cleanup()
        engine.cleanup()
        assertTrue(FakeNative.closed.await(5, TimeUnit.SECONDS))
        assertEquals(1, FakeNative.closeCount)
    }

    @Test fun engineWorksAgainAfterCleanup() {
        engine.recognize(FloatArray(16000), "en")
        assertTrue(FakeNative.inferStarted.await(5, TimeUnit.SECONDS))
        engine.cleanup()

        FakeNative.inferStarted = CountDownLatch(1)
        engine.recognize(FloatArray(16000), "en")
        FakeNative.letInferEnd.countDown()
        assertTrue(FakeNative.inferStarted.await(5, TimeUnit.SECONDS))
        assertFalse(FakeNative.closedWhileRunning)
    }
}

object FakeNative {
    @Volatile var inferStarted = CountDownLatch(1)
    @Volatile var letInferEnd = CountDownLatch(1)
    @Volatile var closed = CountDownLatch(1)
    @Volatile var canceled = false
    @Volatile var closedWhileRunning = false
    @Volatile var closeCount = 0
    private val running = mutableSetOf<Long>()
    private var lastHandle = 0L

    fun reset() {
        inferStarted = CountDownLatch(1)
        letInferEnd = CountDownLatch(1)
        closed = CountDownLatch(1)
        canceled = false
        closedWhileRunning = false
        closeCount = 0
        running.clear()
    }

    @Synchronized fun open() = ++lastHandle
    @Synchronized fun setRunning(handle: Long, isRunning: Boolean) { if (isRunning) running.add(handle) else running.remove(handle) }
    @Synchronized fun close(handle: Long) {
        if (handle in running) closedWhileRunning = true
        closeCount++
        closed.countDown()
    }
}

@Implements(WhisperGGML::class)
class ShadowWhisperGGML {
    @Implementation fun openFromBufferNative(buffer: Buffer): Long = FakeNative.open()

    @Implementation fun inferNative(handle: Long, samples: FloatArray, prompt: String, languages: Array<String>,
                                    bailLanguages: Array<String>, decodingMode: Int, suppressNonSpeechTokens: Boolean): String {
        FakeNative.setRunning(handle, true)
        FakeNative.inferStarted.countDown()
        // like the native code, this can't be interrupted
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (FakeNative.letInferEnd.count > 0 && System.nanoTime() < end)
            try { FakeNative.letInferEnd.await(10, TimeUnit.MILLISECONDS) } catch (_: InterruptedException) { }
        FakeNative.setRunning(handle, false)
        return "text"
    }

    @Implementation fun cancelNative(handle: Long) { FakeNative.canceled = true }

    @Implementation fun closeNative(handle: Long) = FakeNative.close(handle)
}

@Implements(WhisperModelLoader::class)
class ShadowWhisperModelLoader {
    @Implementation fun loadModelForLanguage(languageCode: String): ByteBuffer = ByteBuffer.allocateDirect(1)
}
