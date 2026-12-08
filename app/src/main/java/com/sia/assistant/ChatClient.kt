package com.sia.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Minimal OpenAI-compatible chat client using only the Android/JDK standard library. */
object ChatClient {

    data class Message(val role: String, val content: String)

    /**
     * POSTs {baseUrl}/chat/completions and returns the assistant's reply text.
     * Throws IOException with a readable message on any failure. Call off the main thread.
     */
    fun chat(baseUrl: String, apiKey: String, model: String, messages: List<Message>): String {
        val endpoint = baseUrl.trimEnd('/') + "/chat/completions"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 120_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }

        val msgArray = JSONArray()
        for (m in messages) {
            msgArray.put(JSONObject().put("role", m.role).put("content", m.content))
        }
        val body = JSONObject()
            .put("model", model)
            .put("messages", msgArray)

        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) {
            throw IOException("HTTP $code: ${text.take(300)}")
        }
        val json = JSONObject(text)
        return json.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }
}
