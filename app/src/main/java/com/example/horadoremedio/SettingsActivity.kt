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
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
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

/**
 * Configurações: tipo de aviso, som do alerta, vibração, tempo de adiamento,
 * backup (exportar/importar) e permissões.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var soundNameView: TextView
    private lateinit var backupStatusView: TextView
    private lateinit var permissionsContainer: LinearLayout
    private var testRingtone: Ringtone? = null
    private val handler = Handler(Looper.getMainLooper())

    private val pickSound = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = result.data
                ?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            MedicationStore.setSoundUri(this, uri)
            refreshSoundName()
            Toast.makeText(this, "Som do alerta atualizado", Toast.LENGTH_SHORT).show()
        }
    }

    private val pickSoundFile = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) saveSoundFile(uri) }

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) exportBackup(uri) }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) confirmImport(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        // ---- Tipo de aviso ----
        root.addView(sectionTitle("Tipo de aviso"))
        val alertTypes = listOf(
            MedicationStore.ALERT_FULL_SCREEN to "Tela cheia (som repetindo)",
            MedicationStore.ALERT_POPUP to "Pop-up (som uma vez)"
        )
        val alertSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                alertTypes.map { it.second }
            )
            setSelection(
                alertTypes.indexOfFirst {
                    it.first == MedicationStore.alertType(this@SettingsActivity)
                }.coerceAtLeast(0)
            )
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?, view: View?, position: Int, id: Long
                ) {
                    MedicationStore.setAlertType(
                        this@SettingsActivity, alertTypes[position].first
                    )
                }

                override fun onNothingSelected(parent: AdapterView<*>?) { }
            }
        }
        root.addView(alertSpinner, matchWidth())
        root.addView(TextView(this).apply {
            text = "Tela cheia: abre a tela do aviso e repete o som até você " +
                "tocar em Tomei ou Adiar. Pop-up: mostra uma faixa no topo da " +
                "tela, toca o som uma vez e fica na barra de notificações com " +
                "os botões Tomei e Adiar."
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })

        // ---- Som do alerta ----
        root.addView(sectionTitle("Som do alerta"))
        soundNameView = TextView(this).apply { textSize = 16f }
        root.addView(soundNameView)
        val soundButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        soundButtons.addView(styledButton(this, "Escolher som").apply {
            setOnClickListener { openSoundPicker() }
        }, weightParams())
        soundButtons.addView(styledButton(this, "Testar som").apply {
            setOnClickListener { testSound() }
        }, weightParams(leftMargin = dp(12)))
        root.addView(soundButtons)
        root.addView(styledButton(this, "Escolher arquivo de áudio...").apply {
            setOnClickListener {
                pickSoundFile.launch(arrayOf("audio/*"))
            }
        }, matchWidth(topMargin = dp(8)))
        root.addView(TextView(this).apply {
            text = "Use um arquivo de qualquer pasta (MP3, OGG, M4A, WAV...). " +
                "O app guarda uma cópia dele, então o som continua funcionando " +
                "mesmo se o arquivo original for apagado, e ele vai junto no backup."
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })

        // ---- Vibração ----
        root.addView(sectionTitle("Vibração"))
        val vibrateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        vibrateRow.addView(TextView(this).apply {
            text = "Vibrar no aviso da tomada"
            textSize = 16f
        }, weightParams())
        vibrateRow.addView(Switch(this).apply {
            isChecked = MedicationStore.vibrateEnabled(this@SettingsActivity)
            styleSwitch(this)
            setOnCheckedChangeListener { _, checked ->
                MedicationStore.setVibrateEnabled(this@SettingsActivity, checked)
            }
        })
        root.addView(vibrateRow)

        // ---- Tempo de adiamento ----
        root.addView(sectionTitle("Tempo de adiamento"))
        val options = listOf(10, 15, 20, 30)
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                options.map { "$it minutos" }
            )
            setSelection(options.indexOf(MedicationStore.snoozeMinutes(this@SettingsActivity))
                .coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?, view: View?, position: Int, id: Long
                ) {
                    MedicationStore.setSnoozeMinutes(this@SettingsActivity, options[position])
                }

                override fun onNothingSelected(parent: AdapterView<*>?) { }
            }
        }
        root.addView(spinner, matchWidth())

        // ---- Backup ----
        root.addView(sectionTitle("Backup"))
        backupStatusView = TextView(this).apply { textSize = 16f }
        root.addView(backupStatusView)
        val backupButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        backupButtons.addView(styledButton(this, "Exportar").apply {
            setOnClickListener {
                // HdoRem-20261211-235959.json
                val timestamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                exportLauncher.launch("HdoRem-$timestamp.json")
            }
        }, weightParams())
        backupButtons.addView(styledButton(this, "Importar").apply {
            setOnClickListener {
                importLauncher.launch(arrayOf("application/json", "*/*"))
            }
        }, weightParams(leftMargin = dp(12)))
        root.addView(backupButtons)
        root.addView(TextView(this).apply {
            text = "O backup guarda os medicamentos cadastrados e as configurações, " +
                "para restaurar numa troca de celular. Importar substitui os dados atuais."
            textSize = 13f
            setPadding(0, dp(8), 0, 0)
        })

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

        setContentView(screenWithFixedHeader(this, "Configurações", root) { finish() })
    }

    override fun onResume() {
        super.onResume()
        refreshSoundName()
        refreshBackupStatus()
        refreshPermissions()
    }

    override fun onPause() {
        stopTestSound()
        super.onPause()
    }

    // ------------------------------------------------------------------ som

    private fun refreshSoundName() {
        MedicationStore.customSoundName(this)?.let { name ->
            soundNameView.text = name
            return
        }
        val uri = MedicationStore.soundUri(this)
        val title = try {
            RingtoneManager.getRingtone(this, uri)?.getTitle(this)
        } catch (e: Exception) {
            null
        }
        soundNameView.text = title ?: "Som de alarme padrão"
    }

    private fun saveSoundFile(uri: Uri) {
        try {
            var name = "Arquivo de áudio"
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) {
                    cursor.getString(index)?.let { name = it }
                }
            }
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Arquivo vazio.")
            if (bytes.isEmpty()) throw IllegalStateException("Arquivo vazio.")
            if (bytes.size > 20 * 1024 * 1024) {
                Toast.makeText(
                    this, "Arquivo muito grande (máximo 20 MB)", Toast.LENGTH_LONG
                ).show()
                return
            }
            MedicationStore.setCustomSound(this, name, bytes)
            refreshSoundName()
            Toast.makeText(this, "Som do alerta atualizado", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(
                this, "Não consegui usar esse arquivo: ${e.message}", Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openSoundPicker() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Som do alerta")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(
                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                MedicationStore.soundUri(this@SettingsActivity)
            )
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

    // --------------------------------------------------------------- backup

    private fun refreshBackupStatus() {
        val count = MedicationStore.load(this).size
        backupStatusView.text = when (count) {
            0 -> "Nenhum medicamento cadastrado."
            1 -> "1 medicamento cadastrado."
            else -> "$count medicamentos cadastrados."
        }
    }

    private fun exportBackup(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use {
                it.write(MedicationStore.exportJson(this).toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("Não consegui abrir o arquivo.")
            Toast.makeText(this, "Backup exportado", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Falha ao exportar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmImport(uri: Uri) {
        val text = try {
            contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: throw IllegalStateException("Arquivo vazio.")
        } catch (e: Exception) {
            Toast.makeText(this, "Falha ao ler o arquivo: ${e.message}", Toast.LENGTH_LONG)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Importar backup?")
            .setMessage(
                "Os medicamentos e as configurações atuais serão substituídos " +
                    "pelos do arquivo de backup."
            )
            .setPositiveButton("Importar") { _, _ -> importBackup(text) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun importBackup(text: String) {
        try {
            // Cancela os alarmes atuais antes de trocar os dados.
            for (med in MedicationStore.load(this)) {
                AlarmScheduler.cancelMedication(this, med)
            }
            val count = MedicationStore.importJson(this, text)
            AlarmScheduler.scheduleAll(this)
            refreshBackupStatus()
            refreshSoundName()
            Toast.makeText(
                this, "Backup importado: $count medicamento(s)", Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            // Se algo falhar, reagenda o que estiver salvo.
            AlarmScheduler.scheduleAll(this)
            Toast.makeText(
                this, "Arquivo de backup inválido: ${e.message}", Toast.LENGTH_LONG
            ).show()
        }
    }

    // ------------------------------------------------------------ permissões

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
            missing.add("Permitir notificações" to {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            })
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
                }
            })
        }

        if (missing.isNotEmpty()) {
            permissionsContainer.addView(sectionTitle("Permissões"))
            for ((label, action) in missing) {
                permissionsContainer.addView(styledButton(this, label).apply {
                    setOnClickListener { action() }
                }, matchWidth(topMargin = dp(8)))
            }
        }
    }

    private fun sectionTitle(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 18f
        setPadding(0, dp(24), 0, dp(8))
    }
}
