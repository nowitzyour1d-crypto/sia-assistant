package com.sia.assistant

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val editBaseUrl = findViewById<EditText>(R.id.editBaseUrl)
        val editApiKey = findViewById<EditText>(R.id.editApiKey)
        val spinnerModel = findViewById<Spinner>(R.id.spinnerModel)
        val editCustomModel = findViewById<EditText>(R.id.editCustomModel)

        editBaseUrl.setText(Prefs.baseUrl(this))
        editApiKey.setText(Prefs.apiKey(this))

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, Prefs.MODELS)
        spinnerModel.adapter = adapter
        val savedModel = Prefs.model(this)
        val idx = Prefs.MODELS.indexOf(savedModel)
        if (idx >= 0) {
            spinnerModel.setSelection(idx)
        } else if (savedModel.isNotEmpty()) {
            editCustomModel.setText(savedModel)
        }

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val custom = editCustomModel.text.toString().trim()
            val model = if (custom.isNotEmpty()) custom
            else spinnerModel.selectedItem?.toString() ?: Prefs.MODELS[0]
            Prefs.save(
                this,
                apiKey = editApiKey.text.toString(),
                baseUrl = editBaseUrl.text.toString(),
                model = model
            )
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
