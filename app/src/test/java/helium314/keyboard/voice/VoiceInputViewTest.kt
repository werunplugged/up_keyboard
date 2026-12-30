// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.voice

import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.robolectric.RobolectricTestRunner
import helium314.keyboard.latin.App
import helium314.keyboard.latin.R
import helium314.keyboard.voice.audio.RecordBuffer
import helium314.keyboard.voice.recognition.VoiceRecognitionEngine
import helium314.keyboard.voice.ui.VoiceInputView
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class VoiceInputViewTest {
    private val results = mutableListOf<String>()
    private val errors = mutableListOf<String>()
    private val engine = FakeEngine()
    private val view = VoiceInputView(ContextThemeWrapper(ApplicationProvider.getApplicationContext<App>(), R.style.platformActivityTheme)).apply {
        setRecognitionEngine(engine)
        setOnVoiceResultListener(object : VoiceInputView.OnVoiceResultListener {
            override fun onResult(text: String, languageCode: String) { results.add(text) }
            override fun onError(error: String) { errors.add(error) }
            override fun onRecordingStarted() {}
            override fun onRecordingStopped() {}
        })
    }

    init {
        RecordBuffer.setOutputBuffer(ByteArray(8000))
    }

    @Test fun resultIsUsed() {
        val recording = recognize()
        recording.onRecognitionResult("hello", "en")
        idle()
        assertEquals(listOf("hello"), results)
    }

    @Test fun nothingArrivesAfterCancel() {
        val recording = recognize()
        view.cancel()
        recording.onRecognitionResult("canceled", "en")
        recording.onRecognitionError("canceled")
        idle()
        assertEquals(emptyList(), results + errors)
    }

    @Test fun lateResultOfCanceledRecordingIsIgnoredInNextRecording() {
        val canceled = recognize()
        view.cancel()
        val next = recognize()
        canceled.onPartialResult("canceled")
        canceled.onRecognitionResult("canceled", "en")
        canceled.onRecognitionError("canceled")
        idle()
        assertEquals(emptyList(), results + errors)

        next.onRecognitionResult("next", "en")
        idle()
        assertEquals(listOf("next"), results)
        assertEquals(emptyList(), errors)
    }

    @Test fun nothingArrivesAfterCleanup() {
        val recording = recognize()
        view.cleanup()
        recording.onRecognitionResult("late", "en")
        recording.onRecognitionError("late")
        idle()
        assertEquals(emptyList(), results + errors)
    }

    // the recorder needs a microphone and native code, so start after the recording
    private fun recognize(): VoiceRecognitionEngine.RecognitionListener {
        VoiceInputView::class.java.getDeclaredMethod("startTranscription").apply { isAccessible = true }.invoke(view)
        return engine.recognizeListener!!
    }

    private fun idle() = ShadowLooper.runUiThreadTasksIncludingDelayedTasks()

    /** like the real engine, sends results to the listener that was set when the recognition was started */
    private class FakeEngine : VoiceRecognitionEngine {
        private var listener: VoiceRecognitionEngine.RecognitionListener? = null
        var recognizeListener: VoiceRecognitionEngine.RecognitionListener? = null
        override fun initialize() = true
        override fun recognize(audioData: FloatArray, languageHint: String?) { recognizeListener = listener }
        override fun isAvailable() = true
        override fun isRecognizing() = false
        override fun cancelRecognition() {}
        override fun setListener(listener: VoiceRecognitionEngine.RecognitionListener?) { this.listener = listener }
        override fun cleanup() {}
        override fun getEngineName() = "fake"
        override fun getSupportedLanguages() = arrayOf("en")
    }
}
