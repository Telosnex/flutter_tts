package com.eyedeadevelopment.fluttertts

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel.Result
import java.util.Locale
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

class FlutterTtsVerifiedSpeakTest {
    private val plugin = FlutterTtsPlugin()
    private val engine = mock(TextToSpeech::class.java)
    private val result = mock(Result::class.java)
    private val voice = mock(Voice::class.java)
    private val text = "Private text"

    @Before
    fun initialize() {
        field("tts").set(plugin, engine)
        field("ttsStatus").set(plugin, TextToSpeech.SUCCESS)
        `when`(engine.voice).thenReturn(voice)
        `when`(voice.name).thenReturn("local")
        `when`(voice.locale).thenReturn(Locale.US)
    }

    @Test
    fun speaksOnTheEngineWhoseVoiceWasVerified() {
        submit()

        val order = inOrder(engine, result)
        order.verify(engine).voice
        order.verify(engine).speak(eq(text), eq(TextToSpeech.QUEUE_FLUSH), isNull<Bundle>(), anyString())
        order.verify(result).success(1)
    }

    @Test
    fun rejectsNetworkVoiceEvenWhenItsNameAndLocaleMatch() {
        `when`(voice.isNetworkConnectionRequired).thenReturn(true)
        submit()

        verify(result).success(0)
        verify(engine).voice
        verifyNoMoreInteractions(engine)
    }

    @Test
    fun rejectsAChangedOfflineVoice() {
        `when`(voice.name).thenReturn("different")
        submit()

        verify(result).success(0)
        verify(engine).voice
        verifyNoMoreInteractions(engine)
    }

    @Test
    fun doesNotSpeakWhenTheDeadlineHasPassed() {
        submit(deadline = 0)

        verify(result).success(0)
        verifyNoInteractions(engine)
    }

    @Test
    fun doesNotQueueWhileInitializingEvenIfStopAlsoWaitsForInitialization() {
        field("ttsStatus").set(plugin, null)
        submit()
        verify(result).success(0)
        plugin.onMethodCall(MethodCall("stop", null), mock(Result::class.java))
        replaceEngine()
        verifyNoInteractions(engine)
        verifyNoMoreInteractions(result)
    }

    @Test
    fun doesNotReplayARejectedSubmissionOnTheReplacementEngine() {
        `when`(engine.speak(eq(text), eq(TextToSpeech.QUEUE_FLUSH), isNull<Bundle>(), anyString()))
            .thenReturn(TextToSpeech.ERROR)
        submit()
        verify(result).success(0)

        replaceEngine()
        verifyNoMoreInteractions(result)
    }

    private fun submit(deadline: Long = System.currentTimeMillis() + 5000) {
        plugin.onMethodCall(MethodCall("speakVerifiedOffline", mapOf(
            "text" to text,
            "voiceName" to "local",
            "voiceLocale" to "en-US",
            "deadlineEpochMillis" to deadline,
        )), result)
    }

    private fun replaceEngine() {
        val replacement = mock(TextToSpeech::class.java)
        field("tts").set(plugin, replacement)
        val listener = field("onInitListenerWithoutCallback").get(plugin) as TextToSpeech.OnInitListener
        listener.onInit(TextToSpeech.SUCCESS)
        verify(replacement, never()).speak(any(CharSequence::class.java), anyInt(), any(), anyString())
        verify(replacement, never()).voice
    }

    private fun field(name: String) = FlutterTtsPlugin::class.java.getDeclaredField(name).apply {
        isAccessible = true
    }
}
