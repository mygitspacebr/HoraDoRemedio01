package com.example.horadoremedio

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tela principal: lista de medicamentos, som do alerta e permissões. */
class MainActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private lateinit var nextView: TextView
    private lateinit var soundNameView: TextView
    private lateinit var permissionsContainer: LinearLayout
    private var testRingtone: Ringtone? = null
    private val handler = Handler(Looper.getMainLooper())

    private val pickSound = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            MedicationStore.setSoundUri(this, uri)
            refreshSoundName()
            Toast.makeText(this, "Som do alerta atualizado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        root.addView(TextView(this).apply {
            text = "💊  Hora do Remédio"
            textSize = 26f
        })
        nextView = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(6), 0, dp(16))
        }
        root.addView(nextView)

        root.addView(Button(this).apply {
            text = "+  Adicionar medicamento"
            textSize = 17f
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener {
                startActivity(Intent(this@MainActivity, EditMedicationActivity::class.java))
            }
        }, matchWidth())

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, 0)
        }
        root.addView(listContainer)

        // ---- Som do alerta ----
        root.addView(sectionTitle("Som do alerta"))
        soundNameView = TextView(this).apply { textSize = 16f }
        root.addView(soundNameView)
        val soundButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        soundButtons.addView(Button(this).apply {
            text = "Escolher som"
            setOnClickListener { openSoundPicker() }
        }, weightParams())
        soundButtons.addView(Button(this).apply {
            text = "Testar som"
            setOnClickListener { testSound() }
        }, weightParams(leftMargin = dp(12)))
        root.addView(soundButtons)

        // ---- Permissões (só aparecem as que faltam) ----
        permissionsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(permissionsContainer)

        root.addView(TextView(this).apply {
            text = "O app não fica rodando em segundo plano: ele agenda os alarmes " +
                "no sistema e só acorda na hora da tomada, sem gastar bateria. " +
                "Ao reiniciar o celular, os alarmes são reagendados automaticamente."
            textSize = 13f
            setPadding(0, dp(24), 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(root) })

        // Garante que tudo esteja agendado ao abrir o app.
        AlarmScheduler.scheduleAll(this)
        requestNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        refreshList()
        refreshSoundName()
        refreshPermissions()
    }

    override fun onPause() {
        stopTestSound()
        super.onPause()
    }

    // ---------------------------------------------------------------- lista

    private fun refreshList() {
        listContainer.removeAllViews()
        val meds = MedicationStore.load(this)
        if (meds.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "Nenhum medicamento ainda.\nToque em \"Adicionar medicamento\" para começar."
                textSize = 16f
                gravity = Gravity.CENTER
                setPadding(0, dp(24), 0, dp(24))
            })
        }
        for (med in meds) {
            listContainer.addView(medicationCard(med))
        }
        nextView.text = nextDoseText(meds)
    }

    private fun medicationCard(med: Medication): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundColor(0x1A0E7C7B)
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(TextView(this).apply {
            text = med.name
            textSize = 20f
        }, weightParams())
        header.addView(Switch(this).apply {
            isChecked = med.enabled
            setOnCheckedChangeListener { _, checked ->
                val all = MedicationStore.load(this@MainActivity)
                all.firstOrNull { it.id == med.id }?.let { stored ->
                    if (checked) {
                        stored.enabled = true
                        MedicationStore.save(this@MainActivity, all)
                        AlarmScheduler.scheduleMedication(this@MainActivity, stored)
                    } else {
                        AlarmScheduler.cancelMedication(this@MainActivity, stored)
                        stored.enabled = false
                        MedicationStore.save(this@MainActivity, all)
                    }
                }
                refreshList()
            }
        })
        card.addView(header)

        val details = listOfNotNull(
            med.dose.takeIf { it.isNotBlank() },
            med.times.joinToString("  •  ")
        ).joinToString("\n")
        card.addView(TextView(this).apply {
            text = details
            textSize = 16f
            setPadding(0, dp(4), 0, dp(8))
        })

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(Button(this).apply {
            text = "Editar"
            setOnClickListener {
                val intent = Intent(this@MainActivity, EditMedicationActivity::class.java)
                intent.putExtra(EditMedicationActivity.EXTRA_MED_ID, med.id)
                startActivity(intent)
            }
        }, weightParams())
        buttons.addView(Button(this).apply {
            text = "Excluir"
            setOnClickListener { confirmDelete(med) }
        }, weightParams(leftMargin = dp(12)))
        card.addView(buttons)

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(12))
            addView(card)
        }
    }

    private fun confirmDelete(med: Medication) {
        AlertDialog.Builder(this)
            .setTitle("Excluir ${med.name}?")
            .setMessage("Os alarmes deste medicamento serão cancelados.")
            .setPositiveButton("Excluir") { _, _ ->
                AlarmScheduler.cancelMedication(this, med)
                val all = MedicationStore.load(this)
                all.removeAll { it.id == med.id }
                MedicationStore.save(this, all)
                refreshList()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun nextDoseText(meds: List<Medication>): String {
        var bestTime = Long.MAX_VALUE
        var bestMed: Medication? = null
        var bestClock = ""
        for (med in meds) {
            if (!med.enabled) continue
            for (time in med.times) {
                val trigger = AlarmScheduler.nextTrigger(time)
                if (trigger < bestTime) {
                    bestTime = trigger
                    bestMed = med
                    bestClock = time
                }
            }
        }
        val med = bestMed ?: return "Nenhuma tomada agendada."
        val day = SimpleDateFormat("EEE dd/MM", Locale("pt", "BR")).format(Date(bestTime))
        return "Próxima tomada: ${med.name} às $bestClock ($day)"
    }

    // ------------------------------------------------------------------ som

    private fun refreshSoundName() {
        val uri = MedicationStore.soundUri(this)
        val title = try {
            RingtoneManager.getRingtone(this, uri)?.getTitle(this)
        } catch (e: Exception) {
            null
        }
        soundNameView.text = title ?: "Som de alarme padrão"
    }

    private fun openSoundPicker() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Som do alerta")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, MedicationStore.soundUri(this@MainActivity))
        }
        pickSound.launch(intent)
    }

    private fun testSound() {
        stopTestSound()
        try {
            testRingtone = RingtoneManager.getRingtone(this, MedicationStore.soundUri(this))
            testRingtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            testRingtone?.play()
            handler.postDelayed({ stopTestSound() }, 4_000L)
        } catch (e: Exception) {
            Toast.makeText(this, "Não consegui tocar o som", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopTestSound() {
        try { testRingtone?.stop() } catch (e: Exception) { }
        testRingtone = null
    }

    // ------------------------------------------------------------ permissões

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun refreshPermissions() {
        permissionsContainer.removeAllViews()
        val missing = mutableListOf<Pair<String, () -> Unit>>()

        if (Build.VERSION.SDK_INT >= 31) {
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                missing.add("Permitir alarmes exatos (para tocar na hora certa)" to {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:$packageName"))
                    )
                })
            }
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            missing.add("Permitir notificações" to { requestNotificationPermission() })
        }
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!power.isIgnoringBatteryOptimizations(packageName)) {
            missing.add("Ignorar otimização de bateria (recomendado)" to {
                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                            .setData(Uri.parse("package:$packageName"))
                    )
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                })
            }
        }

        if (missing.isNotEmpty()) {
            permissionsContainer.addView(sectionTitle("Permissões"))
            for ((label, action) in missing) {
                permissionsContainer.addView(Button(this).apply {
                    text = label
                    setOnClickListener { action() }
                }, matchWidth(topMargin = dp(8)))
            }
        }
    }

    // --------------------------------------------------------------- helpers

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 18f
        setPadding(0, dp(24), 0, dp(8))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWidth(topMargin: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { this.topMargin = topMargin }

    private fun weightParams(leftMargin: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { this.leftMargin = leftMargin }
}
