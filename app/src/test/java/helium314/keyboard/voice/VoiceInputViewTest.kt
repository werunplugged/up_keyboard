// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.voice

import android.Manifest
import android.content.pm.PackageManager
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import helium314.keyboard.latin.App
import helium314.keyboard.latin.R
import helium314.keyboard.latin.permissions.PermissionsActivity
import helium314.keyboard.voice.audio.RecordBuffer
import helium314.keyboard.voice.recognition.VoiceRecognitionEngine
import helium314.keyboard.voice.ui.VoiceInputView
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class VoiceInputViewTest {
    private val results = mutableListOf<String>()
    private val errors = mutableListOf<String>()
    private var recordingsStarted = 0
    private val engine = FakeEngine()
    private val view = VoiceInputView(ContextThemeWrapper(ApplicationProvider.getApplicationContext<App>(), R.style.platformActivityTheme)).apply {
        setRecognitionEngine(engine)
        setOnVoiceResultListener(object : VoiceInputView.OnVoiceResultListener {
            override fun onResult(text: String, languageCode: String) { results.add(text) }
            override fun onError(error: String) { errors.add(error) }
            override fun onRecordingStarted() { recordingsStarted++ }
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

    @Test fun lateResultAfterTimeoutIsIgnored() {
        val recording = recognize()
        ShadowLooper.idleMainLooper(16, TimeUnit.SECONDS)
        assertEquals(1, errors.size)
        assertEquals(1, engine.cancelCount)
        recording.onRecognitionResult("late", "en")
        recording.onRecognitionError("late")
        idle()
        assertEquals(emptyList(), results)
        assertEquals(1, errors.size)
    }

    @Test fun errorIsShownWhenPermissionIsDenied() {
        view.startRecording()
        answerPermissionRequest(false)
        assertEquals(1, errors.size)
    }

    @Test fun recordingDoesNotStartWhenCanceledDuringPermissionRequest() {
        view.startRecording()
        view.cancel()
        answerPermissionRequest(true)
        assertEquals(0, recordingsStarted)
        assertEquals(emptyList(), errors)
    }

    private fun answerPermissionRequest(granted: Boolean) {
        val app = ApplicationProvider.getApplicationContext<App>()
        if (granted) shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val intent = shadowOf(app).nextStartedActivity
        val requestCode = intent.getIntExtra(PermissionsActivity.EXTRA_PERMISSION_REQUEST_CODE, -1)
        val result = if (granted) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
        Robolectric.buildActivity(PermissionsActivity::class.java, intent).get()
            .onRequestPermissionsResult(requestCode, arrayOf(Manifest.permission.RECORD_AUDIO), intArrayOf(result))
        ShadowLooper.idleMainLooper()
    }

    // the recorder needs a microphone and native code, so start after the recording
    private fun recognize(): VoiceRecognitionEngine.RecognitionListener {
        VoiceInputView::class.java.getDeclaredMethod("onRecordingComplete").apply { isAccessible = true }.invoke(view)
        return engine.recognizeListener!!
    }

    private fun idle() = ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS) // less than the timeout

    /** like the real engine, sends results to the listener that was set when the recognition was started */
    private class FakeEngine : VoiceRecognitionEngine {
        private var listener: VoiceRecognitionEngine.RecognitionListener? = null
        var cancelCount = 0
        var recognizeListener: VoiceRecognitionEngine.RecognitionListener? = null
        override fun initialize() = true
        override fun recognize(audioData: FloatArray, languageHint: String?) { recognizeListener = listener }
        override fun isAvailable() = true
        override fun isRecognizing() = false
        override fun cancelRecognition() { cancelCount++ }
        override fun setListener(listener: VoiceRecognitionEngine.RecognitionListener?) { this.listener = listener }
        override fun cleanup() {}
        override fun getEngineName() = "fake"
        override fun getSupportedLanguages() = arrayOf("en")
    }
}
