package com.example.horadoremedio

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Tela do alarme: mostra qual medicamento tomar, toca o som escolhido
 * (em repetição, no volume de alarme) e vibra, até tocar em
 * "Tomei", "Adiar" ou "Pular esta dose".
 */
class AlarmActivity : AppCompatActivity() {

    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var med: Medication? = null
    private var time: String = ""
    private lateinit var titleView: TextView
    private lateinit var doseView: TextView
    private val handler = Handler(Looper.getMainLooper())

    // Se ninguém atender em 5 minutos, para o som (a tela continua aberta).
    private val stopSoundRunnable = Runnable { stopSound() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val label = TextView(this).apply {
            text = "⏰  Hora do remédio"
            textSize = 20f
            gravity = Gravity.CENTER
        }
        titleView = TextView(this).apply {
            textSize = 34f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
        }
        doseView = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(32))
        }

        val takenButton = styledButton(this, "✓  Tomei").apply {
            textSize = 22f
            setPadding(dp(24), dp(18), dp(24), dp(18))
            setOnClickListener { finishAlarm() }
        }
        val snoozeMinutes = MedicationStore.snoozeMinutes(this)
        val snoozeButton = styledButton(this, "Adiar $snoozeMinutes min").apply {
            textSize = 18f
            setPadding(dp(24), dp(14), dp(24), dp(14))
            setOnClickListener {
                med?.let { AlarmScheduler.snooze(this@AlarmActivity, it, time, snoozeMinutes) }
                finishAlarm()
            }
        }

        root.addView(label)
        root.addView(titleView)
        root.addView(doseView)
        // Pular: encerra o aviso sem tomar e sem adiar; a próxima
        // tomada (amanhã, neste horário) continua agendada.
        val skipButton = styledButton(this, "Pular esta dose").apply {
            textSize = 18f
            setPadding(dp(24), dp(14), dp(24), dp(14))
            setOnClickListener { finishAlarm() }
        }

        root.addView(takenButton, matchWidth())
        root.addView(snoozeButton, matchWidth(topMargin = dp(16)))
        root.addView(skipButton, matchWidth(topMargin = dp(16)))
        setContentView(root)

        showMedication(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        showMedication(intent)
    }

    private fun showMedication(intent: Intent) {
        val medId = intent.getLongExtra(AlarmScheduler.EXTRA_MED_ID, -1L)
        time = intent.getStringExtra(AlarmScheduler.EXTRA_TIME) ?: ""
        med = MedicationStore.find(this, medId)
        titleView.text = med?.name ?: "Medicamento"
        val dose = med?.dose?.takeIf { it.isNotBlank() }
        doseView.text = listOfNotNull(dose, time.takeIf { it.isNotBlank() })
            .joinToString("  •  ")
        // Vindo do pop-up, o som já tocou uma vez: a tela abre em silêncio.
        if (intent.getBooleanExtra(AlarmScheduler.EXTRA_POPUP, false)) {
            stopSound()
        } else {
            startSound()
        }
    }

    private fun startSound() {
        stopSound()
        try {
            val uri = MedicationStore.soundUri(this)
            ringtone = RingtoneManager.getRingtone(this, uri)
                ?: RingtoneManager.getRingtone(
                    this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                )
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= 28) ringtone?.isLooping = true
            ringtone?.play()
        } catch (e: Exception) {
            // Sem som disponível, a vibração e a tela continuam avisando.
        }
        if (MedicationStore.vibrateEnabled(this)) try {
            @Suppress("DEPRECATION")
            vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            val pattern = longArrayOf(0, 600, 400, 600, 400)
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        } catch (e: Exception) {
            // Aparelho sem vibração: ignora.
        }
        handler.removeCallbacks(stopSoundRunnable)
        handler.postDelayed(stopSoundRunnable, 5 * 60_000L)
    }

    private fun stopSound() {
        try { ringtone?.stop() } catch (e: Exception) { }
        ringtone = null
        try { vibrator?.cancel() } catch (e: Exception) { }
    }

    private fun finishAlarm() {
        stopSound()
        med?.let {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE)
                as NotificationManager
            manager.cancel(AlarmScheduler.requestCode(it.id, time))
        }
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacks(stopSoundRunnable)
        stopSound()
        super.onDestroy()
    }

    @Deprecated("Evita fechar o alarme sem querer pelo botão Voltar")
    override fun onBackPressed() {
        // Não faz nada: é preciso tocar em "Tomei", "Adiar" ou "Pular esta dose".
    }

}
