package com.sia.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.concurrent.Executors

/**
 * In-app voice conversation ("Call mode"). Listens with the system speech
 * recognizer, sends the text to the same chat API as the text chat, and
 * speaks the reply with TextToSpeech. Loops until the user taps End.
 * This is a voice conversation over the internet inside the app — not a
 * phone call.
 */
class CallActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private lateinit var transcriptContainer: LinearLayout
    private lateinit var transcriptScroll: ScrollView
    private lateinit var btnMic: Button

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null

    private var ended = false
    private var muted = false
    private var listening = false
    private var consecutiveErrors = 0

    private val history = mutableListOf<ChatClient.Message>()
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call)

        statusText = findViewById(R.id.callStatus)
        transcriptContainer = findViewById(R.id.callTranscript)
        transcriptScroll = findViewById(R.id.callScroll)
        btnMic = findViewById(R.id.btnMic)

        btnMic.setOnClickListener {
            muted = !muted
            btnMic.text = if (muted) "Unmute mic" else "Mute mic"
            if (muted) {
                stopListening()
                setStatus("Muted — tap Unmute to continue")
            } else {
                setStatus("Listening…")
                startListening()
            }
        }
        findViewById<Button>(R.id.btnEnd).setOnClickListener { endCall() }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            setStatus("Microphone permission chahiye…")
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.RECORD_AUDIO), REQ_AUDIO
            )
        } else {
            begin()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_AUDIO) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                begin()
            } else {
                setStatus("Mic permission ke bina call mode nahi chal sakta. End dabao aur phir se try karo.")
            }
        }
    }

    private fun begin() {
        if (ended) return
        setStatus("Starting…")
        initTts()
        initRecognizer()
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val hindi = tts?.setLanguage(Locale("hi", "IN"))
                if (hindi == TextToSpeech.LANG_MISSING_DATA ||
                    hindi == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    tts?.setLanguage(Locale.ENGLISH)
                }
                ttsReady = true
                speak("Namaste! Main Sia hoon. Boliye, main sun rahi hoon.")
            } else {
                setStatus("Voice engine start nahi hua. End dabao aur phir try karo.")
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                runOnUiThread {
                    if (!ended && !muted) {
                        setStatus("Listening…")
                        startListening()
                    } else if (!ended && muted) {
                        setStatus("Muted — tap Unmute to continue")
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                runOnUiThread {
                    if (!ended && !muted) {
                        setStatus("Listening…")
                        startListening()
                    }
                }
            }
        })
    }

    private fun initRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            setStatus("Is phone pe speech recognition available nahi hai.")
            return
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onResults(results: Bundle?) {
                listening = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (text.isEmpty()) {
                    retryListen("Kuch sunai nahi diya, phir sun rahi hoon…")
                    return
                }
                consecutiveErrors = 0
                onHeard(text)
            }

            override fun onError(error: Int) {
                listening = false
                if (ended || muted) return
                retryListen("Sunne mein dikkat aayi, phir try kar rahi hoon…")
            }
        })
    }

    private fun retryListen(status: String) {
        if (ended || muted) return
        consecutiveErrors++
        if (consecutiveErrors > MAX_RETRIES) {
            setStatus("Baar-baar sunne mein dikkat aa rahi hai. Thoda ruk ke Unmute/Mute se phir try karo, ya End dabao.")
            consecutiveErrors = 0
            return
        }
        setStatus(status)
        handler.postDelayed({ if (!ended && !muted) startListening() }, 700)
    }

    private fun startListening() {
        if (ended || muted || listening || recognizer == null) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            listening = true
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            listening = false
            retryListen("Mic start nahi hua, phir try kar rahi hoon…")
        }
    }

    private fun stopListening() {
        try {
            recognizer?.stopListening()
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        listening = false
    }

    private fun onHeard(text: String) {
        addLine("You: $text")

        // Phone commands (open an app, Home/Back/Recents) run locally and
        // never go to the LLM.
        val commandReply = CommandExecutor.handle(this, text)
        if (commandReply != null) {
            history.add(ChatClient.Message("user", text))
            history.add(ChatClient.Message("assistant", commandReply))
            while (history.size > MAX_HISTORY) history.removeAt(0)
            addLine("Sia: $commandReply")
            speak(commandReply)
            return
        }

        val apiKey = Prefs.apiKey(this)
        if (apiKey.isEmpty()) {
            speak("Pehle Settings mein apni API key daalo, phir main jawab de paungi.")
            return
        }
        setStatus("Thinking…")
        history.add(ChatClient.Message("user", text))
        while (history.size > MAX_HISTORY) history.removeAt(0)
        val snapshot = history.toList()
        val baseUrl = Prefs.baseUrl(this)
        val model = Prefs.model(this)
        executor.execute {
            try {
                val reply = ChatClient.chat(baseUrl, apiKey, model, snapshot)
                history.add(ChatClient.Message("assistant", reply))
                runOnUiThread {
                    if (!ended) {
                        addLine("Sia: $reply")
                        speak(reply)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!ended) {
                        speak("Maaf karo, jawab laane mein dikkat aayi. Phir se boliye.")
                    }
                }
            }
        }
    }

    private fun speak(text: String) {
        if (ended) return
        if (!ttsReady) {
            setStatus("Voice engine ready nahi hai…")
            return
        }
        setStatus("Speaking…")
        stopListening()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sia-utterance")
    }

    private fun addLine(text: String) {
        val tv = TextView(this).apply {
            this.text = text
            textSize = 15f
            setPadding(16, 10, 16, 10)
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 4, 0, 4) }
        transcriptContainer.addView(tv, params)
        transcriptScroll.post { transcriptScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun setStatus(text: String) {
        statusText.text = text
    }

    private fun endCall() {
        ended = true
        handler.removeCallbacksAndMessages(null)
        stopListening()
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        finish()
    }

    override fun onDestroy() {
        ended = true
        handler.removeCallbacksAndMessages(null)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val REQ_AUDIO = 42
        private const val MAX_RETRIES = 3
        private const val MAX_HISTORY = 10
    }
}
