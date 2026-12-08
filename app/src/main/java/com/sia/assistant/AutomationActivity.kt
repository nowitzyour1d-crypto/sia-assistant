package com.sia.assistant

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class AutomationActivity : AppCompatActivity() {

    private lateinit var textServiceStatus: TextView
    private lateinit var textScreenOutput: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_automation)

        textServiceStatus = findViewById(R.id.textServiceStatus)
        textScreenOutput = findViewById(R.id.textScreenOutput)

        findViewById<Button>(R.id.btnEnableService).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.btnReadScreen).setOnClickListener {
            withService { svc ->
                val text = svc.readScreenText()
                textScreenOutput.text =
                    if (text.isEmpty()) "(No text found on the current screen)" else text
            }
        }
        findViewById<Button>(R.id.btnTapCenter).setOnClickListener {
            withService { it.tapCenter() }
        }
        findViewById<Button>(R.id.btnSwipeUp).setOnClickListener {
            withService { it.swipeUp() }
        }
        findViewById<Button>(R.id.btnBack).setOnClickListener {
            withService { it.goBack() }
        }
        findViewById<Button>(R.id.btnHome).setOnClickListener {
            withService { it.goHome() }
        }
        findViewById<Button>(R.id.btnRecents).setOnClickListener {
            withService { it.goRecents() }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        textServiceStatus.text =
            "Service status: " + if (SiaAccessibilityService.isEnabled()) "ENABLED" else "not enabled"
    }

    private fun withService(action: (SiaAccessibilityService) -> Unit) {
        val svc = SiaAccessibilityService.instance
        if (svc == null) {
            Toast.makeText(
                this,
                "Pehle Sia ko Accessibility Settings mein enable karo.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        action(svc)
    }
}
