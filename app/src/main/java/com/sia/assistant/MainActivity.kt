package com.sia.assistant

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var chatContainer: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var inputMessage: EditText

    private val history = mutableListOf<ChatClient.Message>()
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        chatContainer = findViewById(R.id.chatContainer)
        chatScroll = findViewById(R.id.chatScroll)
        inputMessage = findViewById(R.id.inputMessage)

        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.btnAutomation).setOnClickListener {
            startActivity(Intent(this, AutomationActivity::class.java))
        }
        findViewById<Button>(R.id.btnCall).setOnClickListener {
            startActivity(Intent(this, CallActivity::class.java))
        }
        findViewById<Button>(R.id.btnSend).setOnClickListener { sendCurrent() }

        addBubble(
            "Namaste! Main Sia hoon. Chat shuru karne se pehle Settings mein apni API key daal do. " +
                "Automation screen se accessibility wale kaam bhi try kar sakte ho.",
            fromUser = false
        )
    }

    private fun sendCurrent() {
        val text = inputMessage.text.toString().trim()
        if (text.isEmpty()) return
        inputMessage.text.clear()
        addBubble(text, fromUser = true)

        // Phone commands (open an app, Home/Back/Recents) run locally and
        // never go to the LLM.
        val commandReply = CommandExecutor.handle(this, text)
        if (commandReply != null) {
            history.add(ChatClient.Message("user", text))
            history.add(ChatClient.Message("assistant", commandReply))
            addBubble(commandReply, fromUser = false)
            return
        }

        val apiKey = Prefs.apiKey(this)
        if (apiKey.isEmpty()) {
            addBubble("Pehle Settings mein apni API key daalo, phir main jawab de paungi.", fromUser = false)
            return
        }
        val baseUrl = Prefs.baseUrl(this)
        val model = Prefs.model(this)

        history.add(ChatClient.Message("user", text))
        val snapshot = history.toList()

        executor.execute {
            try {
                val reply = ChatClient.chat(baseUrl, apiKey, model, snapshot)
                history.add(ChatClient.Message("assistant", reply))
                runOnUiThread { addBubble(reply, fromUser = false) }
            } catch (e: Exception) {
                runOnUiThread {
                    addBubble("Error: ${e.message ?: "request failed"}", fromUser = false)
                }
            }
        }
    }

    private fun addBubble(text: String, fromUser: Boolean) {
        val tv = TextView(this).apply {
            this.text = if (fromUser) "You: $text" else "Sia: $text"
            textSize = 15f
            setPadding(20, 14, 20, 14)
            gravity = if (fromUser) Gravity.END else Gravity.START
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 6, 0, 6) }
        chatContainer.addView(tv, params)
        chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
