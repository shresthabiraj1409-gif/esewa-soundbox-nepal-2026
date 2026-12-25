package com.projectesewa.soundbox

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private lateinit var amountInput: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
        }

        val heading = TextView(this).apply {
            text = "eSewa Soundbox Nepal"
            textSize = 25f
            gravity = Gravity.CENTER
        }

        amountInput = EditText(this).apply {
            hint = "Enter payment amount (NPR)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("500")
            textSize = 20f
        }

        val speakButton = Button(this).apply {
            text = "Test announcement"
            setOnClickListener { announceAmount() }
        }

        val notificationButton = Button(this).apply {
            text = "Enable eSewa Notifications"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                )
            }
        }

        status = TextView(this).apply {
            text = "Preparing Nepali voice..."
            textSize = 16f
            gravity = Gravity.CENTER
        }

        layout.addView(heading)
        layout.addView(amountInput)
        layout.addView(speakButton)
        layout.addView(notificationButton)
        layout.addView(status)

        setContentView(layout)
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val languageResult = tts?.setLanguage(Locale("ne", "NP"))
            ttsReady = languageResult != null &&
                languageResult != TextToSpeech.LANG_MISSING_DATA &&
                languageResult != TextToSpeech.LANG_NOT_SUPPORTED

            status.text = if (ttsReady)
                "Nepali voice ready."
            else
                "Nepali voice unavailable. Check Text-to-Speech settings."
        } else {
            status.text = "Could not start Text-to-Speech."
        }
    }

    private fun announceAmount() {
        if (!ttsReady) {
            status.text = "Nepali voice is not ready yet."
            return
        }

        val amount = amountInput.text.toString().trim().toLongOrNull()

        if (amount == null || amount < 0 || amount > 999999999) {
            status.text = "Please enter a valid amount."
            return
        }

        val words = NepaliNumber.toWords(amount)
        tts?.speak(
            "$words रुपैयाँ",
            TextToSpeech.QUEUE_FLUSH,
            null,
            "payment-test"
        )
        status.text = "Speaking: $words रुपैयाँ"
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

internal object NepaliNumber {
    private val ones = listOf(
        "", "एक", "दुई", "तीन", "चार", "पाँच", "छ", "सात", "आठ", "नौ",
        "दश", "एघार", "बाह्र", "तेह्र", "चौध", "पन्ध्र", "सोह्र", "सत्र", "अठार", "उन्नाइस"
    )

    private val tens = listOf(
        "", "", "बीस", "तीस", "चालीस", "पचास",
        "साठी", "सत्तरी", "असी", "नब्बे"
    )

    fun toWords(n: Long): String {
        if (n == 0L) return "शून्य"
        if (n < 0 || n > 999999999) return ""

        var value = n
        val parts = mutableListOf<String>()

        val crore = value / 10000000
        if (crore > 0) {
            parts += underThousand(crore) + " करोड"
            value %= 10000000
        }

        val lakh = value / 100000
        if (lakh > 0) {
            parts += underThousand(lakh) + " लाख"
            value %= 100000
        }

        val thousand = value / 1000
        if (thousand > 0) {
            parts += underThousand(thousand) + " हजार"
            value %= 1000
        }

        if (value > 0) parts += underThousand(value)

        return parts.joinToString(" ")
    }

    private fun underThousand(n: Long): String {
        if (n < 20) return ones[n.toInt()]

        if (n < 100) {
            val ten = (n / 10).toInt()
            val unit = (n % 10).toInt()
            return if (unit == 0) tens[ten]
            else tens[ten] + " " + ones[unit]
        }

        val hundred = n / 100
        val remainder = n % 100

        return if (remainder == 0L)
            ones[hundred.toInt()] + " सय"
        else
            ones[hundred.toInt()] + " सय " + underThousand(remainder)
    }
}