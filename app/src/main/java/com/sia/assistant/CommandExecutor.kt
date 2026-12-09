package com.sia.assistant

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings

/**
 * Local command layer for Sia. Chat and Call both pass every user utterance
 * through [handle] first: if it is a phone command (open an app, go Home,
 * Back, Recent apps), the action is performed right here and a short
 * confirmation is returned — the utterance is NOT sent to the LLM.
 * Returns null when the text is not a command, so the caller falls back to
 * the normal LLM chat.
 */
object CommandExecutor {

    private data class AppInfo(
        val displayName: String,
        val aliases: List<String>,
        val packages: List<String>,
        val launcherLabels: List<String>
    )

    private val APPS = listOf(
        AppInfo(
            "WhatsApp", listOf("whatsapp", "whats app", "wp", "व्हाट्सएप", "व्हाट्सप्प"),
            listOf("com.whatsapp", "com.whatsapp.w4b"), listOf("WhatsApp")
        ),
        AppInfo(
            "Instagram", listOf("instagram", "insta", "इंस्टाग्राम", "इंस्टा"),
            listOf("com.instagram.android"), listOf("Instagram")
        ),
        AppInfo(
            "Telegram", listOf("telegram", "टेलीग्राम"),
            listOf("org.telegram.messenger", "org.telegram.messenger.web"),
            listOf("Telegram")
        ),
        AppInfo(
            "YouTube", listOf("youtube", "you tube", "यूट्यूब"),
            listOf("com.google.android.youtube"), listOf("YouTube")
        ),
        AppInfo(
            "Chrome", listOf("chrome", "browser", "क्रोम"),
            listOf("com.android.chrome"), listOf("Chrome")
        ),
        AppInfo(
            "Facebook", listOf("facebook", "fb", "फेसबुक"),
            listOf("com.facebook.katana", "com.facebook.lite"),
            listOf("Facebook", "Facebook Lite")
        ),
        AppInfo(
            "Snapchat", listOf("snapchat", "snap", "स्नैपचैट"),
            listOf("com.snapchat.android"), listOf("Snapchat")
        ),
        AppInfo(
            "Spotify", listOf("spotify", "स्पॉटिफाई"),
            listOf("com.spotify.music"), listOf("Spotify")
        ),
        AppInfo(
            "Camera", listOf("camera", "कैमरा"),
            listOf(
                "com.android.camera2", "com.google.android.GoogleCamera",
                "com.oplus.camera", "com.coloros.camera", "com.android.camera"
            ),
            listOf("Camera")
        ),
        AppInfo(
            "Settings", listOf("settings", "setting", "सेटिंग्स", "सेटिंग"),
            listOf("com.android.settings"), listOf("Settings")
        ),
        AppInfo(
            "Gmail", listOf("gmail", "mail", "email", "जीमेल"),
            listOf("com.google.android.gm"), listOf("Gmail")
        ),
        AppInfo(
            "Photos", listOf("photos", "photo", "gallery", "फोटो", "गैलरी"),
            listOf(
                "com.google.android.apps.photos", "com.coloros.gallery3d",
                "com.oplus.gallery", "com.android.gallery3d"
            ),
            listOf("Photos", "Gallery")
        )
    )

    private val OPEN_VERBS = listOf(
        "open", "kholo", "khol", "chalao", "chalu", "launch", "start",
        "खोलो", "खोल", "चलाओ", "ओपन"
    )

    private const val ENABLE_SERVICE_MSG =
        "Iske liye Sia Accessibility chahiye. Automation screen kholo, wahan " +
            "Enable wala button dabao, phir Settings → Accessibility mein 'Sia' ko on kar do."

    /**
     * Executes the command in [rawText] if it is one.
     * @return a short confirmation/instruction to show (and speak in Call
     * mode), or null if [rawText] is not a command.
     */
    fun handle(context: Context, rawText: String): String? {
        val text = normalize(rawText)
        if (text.isEmpty()) return null

        // --- Global navigation commands (need the accessibility service) ---
        if (containsAny(text, "recent apps", "recent kholo", "recents", "recent app", "रीसेंट")) {
            return withService { svc ->
                if (svc.openRecents()) "Recent apps khol diye." else "Recent apps nahi khul paye."
            }
        }
        if (containsAny(
                text,
                "back karo", "back jao", "back kar", "peeche jao", "peeche karo",
                "pichhe jao", "wapas jao", "wapas karo", "पीछे जाओ", "वापस जाओ", "वापस करो"
            )
        ) {
            return withService { svc ->
                if (svc.goBack()) "Back kar diya." else "Back nahi ho paya."
            }
        }
        if (containsAny(
                text,
                "home screen", "home jao", "home par jao", "home pe jao", "home jana",
                "होम स्क्रीन", "होम जाओ", "होम पर", "होम पे"
            )
        ) {
            return withService { svc ->
                if (svc.goHome()) "Home screen pe aa gayi." else "Home nahi ja payi."
            }
        }

        // --- Open-an-app commands ---
        if (containsWord(text, OPEN_VERBS)) {
            val app = APPS.firstOrNull { info ->
                info.aliases.any { alias -> containsPhrase(text, alias) }
            }
            if (app != null) return openApp(context, app)
        }

        return null
    }

    private fun openApp(context: Context, app: AppInfo): String {
        // Reliable path: launch intent for a known package id.
        val pm = context.packageManager
        for (pkg in app.packages) {
            try {
                val intent = pm.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return "${app.displayName} khol diya."
                }
            } catch (_: Exception) {
                // Try the next candidate package.
            }
        }

        // Special intents for Camera / Settings, whose launch intents vary.
        try {
            when (app.displayName) {
                "Camera" -> {
                    val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return "Camera khol diya."
                }
                "Settings" -> {
                    val intent = Intent(Settings.ACTION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return "Settings khol di."
                }
            }
        } catch (_: Exception) {
            // Fall through to the accessibility path.
        }

        // Fallback: go Home and tap the app's icon by its launcher label.
        val svc = SiaAccessibilityService.instance
            ?: return "${app.displayName} is phone pe nahi mila. $ENABLE_SERVICE_MSG"
        svc.goHome()
        Handler(Looper.getMainLooper()).postDelayed({
            for (label in app.launcherLabels) {
                if (svc.tapByText(label)) break
            }
        }, 900)
        return "${app.displayName} home screen se khol rahi hoon."
    }

    private fun withService(action: (SiaAccessibilityService) -> String): String {
        val svc = SiaAccessibilityService.instance ?: return ENABLE_SERVICE_MSG
        return action(svc)
    }

    /** Lowercases, strips punctuation and collapses whitespace. Devanagari is kept. */
    private fun normalize(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9\u0900-\u097F ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** True if any of [phrases] appears in [text] (already normalized). */
    private fun containsAny(text: String, vararg phrases: String): Boolean =
        phrases.any { containsPhrase(text, it) }

    private fun containsPhrase(text: String, phrase: String): Boolean =
        " $text ".contains(" $phrase ")

    private fun containsWord(text: String, words: List<String>): Boolean =
        words.any { containsPhrase(text, it) }
}
