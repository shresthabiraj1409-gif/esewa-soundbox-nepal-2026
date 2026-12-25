
package com.projectesewa.soundbox

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

class EsewaNotificationListener : NotificationListenerService(),
    TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("ne", "NP"))
            ttsReady = result != null &&
                result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED

            if (ttsReady) {
                pendingSpeech?.let { speak(it) }
                pendingSpeech = null
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            val appLabel = packageManager.getApplicationLabel(appInfo)
                .toString().lowercase(Locale.ROOT)

            if (!appLabel.contains("esewa")) return

            val extras = sbn.notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

            val message = listOf(title, bigText, text)
                .filter { it.isNotBlank() }
                .joinToString("\n")

            val match = INCOMING_PATTERN.find(message) ?: return
            val amountText = match.groupValues[1].replace(",", "")

            val amount = try {
                BigDecimal(amountText)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
            } catch (_: Exception) {
                return
            }

            if (amount < 0 || amount > 999999999) return

            val preferences = getSharedPreferences(
                "esewa_soundbox", MODE_PRIVATE
            )
            val signature = sbn.key + "|" + amountText
            val previousSignature =
                preferences.getString("last_signature", null)
            val previousTime =
                preferences.getLong("last_time", 0L)
            val now = System.currentTimeMillis()

            if (signature == previousSignature &&
                now - previousTime < DEDUPE_WINDOW_MS
            ) return

            preferences.edit()
                .putString("last_signature", signature)
                .putLong("last_time", now)
                .apply()

            val words = NepaliNumber.toWords(amount)
            if (words.isNotBlank()) {
                val announcement = "$words रुपैयाँ प्राप्त भयो"
                if (ttsReady) speak(announcement)
                else pendingSpeech = announcement
            }
        } catch (_: Exception) {
            // Ignore unrelated notifications.
        }
    }

    private fun speak(message: String) {
        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "esewa-payment"
        )
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    companion object {
        private const val DEDUPE_WINDOW_MS = 120_000L

        private val INCOMING_PATTERN = Regex(
            """You\s+have\s+received\s+NPR\.?\s*([0-9,]+(?:\.[0-9]{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
    }
}

