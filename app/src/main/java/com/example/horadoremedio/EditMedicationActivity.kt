package com.example.horadoremedio

import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

/** Cadastro/edição: nome, dose (opcional) e horários de cada tomada. */
class EditMedicationActivity : AppCompatActivity() {

    private var medId: Long = -1L
    private val times = mutableListOf<String>()
    private lateinit var nameInput: EditText
    private lateinit var doseInput: EditText
    private lateinit var timesContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        medId = intent.getLongExtra(EXTRA_MED_ID, -1L)
        val existing = if (medId > 0) MedicationStore.find(this, medId) else null
        existing?.let { times.addAll(it.times) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        root.addView(label("Nome do medicamento"))
        nameInput = EditText(this).apply {
            hint = "Ex.: Losartana"
            setText(existing?.name ?: "")
            textSize = 18f
        }
        root.addView(nameInput, matchWidth())

        root.addView(label("Dose (opcional)"))
        doseInput = EditText(this).apply {
            hint = "Ex.: 1 comprimido de 50 mg"
            setText(existing?.dose ?: "")
            textSize = 18f
        }
        root.addView(doseInput, matchWidth())

        root.addView(label("Horários das tomadas"))
        timesContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(timesContainer)
        root.addView(styledButton(this, "+  Adicionar horário").apply {
            setOnClickListener { pickTime() }
        }, matchWidth(topMargin = dp(8)))

        root.addView(styledButton(this, "Salvar").apply {
            textSize = 18f
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { save() }
        }, matchWidth(topMargin = dp(28)))
        root.addView(styledButton(this, "Cancelar").apply {
            setOnClickListener { finish() }
        }, matchWidth(topMargin = dp(8)))

        setContentView(screenWithFixedHeader(
            this,
            if (existing == null) "Adicionar medicamento" else "Editar medicamento",
            root
        ) { finish() })
        refreshTimes()
    }

    private fun refreshTimes() {
        timesContainer.removeAllViews()
        if (times.isEmpty()) {
            timesContainer.addView(TextView(this).apply {
                text = "Nenhum horário ainda."
                textSize = 15f
                setPadding(0, dp(4), 0, dp(4))
            })
        }
        for (time in times.sorted()) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(TextView(this).apply {
                text = "⏰  $time"
                textSize = 20f
                setPadding(0, dp(10), 0, dp(10))
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(styledButton(this, "Editar").apply {
                setOnClickListener { pickTime(time) }
            })
            row.addView(styledButton(this, "Remover").apply {
                setOnClickListener {
                    times.remove(time)
                    refreshTimes()
                }
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(8) })
            timesContainer.addView(row)
        }
    }

    /** Adiciona um horário novo ou, se [editing] vier preenchido, altera esse horário. */
    private fun pickTime(editing: String? = null) {
        val now = Calendar.getInstance()
        val (startHour, startMinute) = if (editing != null) {
            AlarmScheduler.parse(editing)
        } else {
            now.get(Calendar.HOUR_OF_DAY) to now.get(Calendar.MINUTE)
        }
        TimePickerDialog(
            this,
            { _, hour, minute ->
                val time = "%02d:%02d".format(hour, minute)
                if (editing != null) times.remove(editing)
                if (time !in times) times.add(time)
                refreshTimes()
            },
            startHour,
            startMinute,
            true // formato 24 h
        ).show()
    }

    private fun save() {
        val name = nameInput.text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Informe o nome do medicamento", Toast.LENGTH_SHORT).show()
            return
        }
        if (times.isEmpty()) {
            Toast.makeText(this, "Adicione pelo menos um horário", Toast.LENGTH_SHORT).show()
            return
        }

        val all = MedicationStore.load(this)
        val existing = all.firstOrNull { it.id == medId }
        if (existing != null) {
            // Cancela os alarmes antigos antes de trocar os horários.
            AlarmScheduler.cancelMedication(this, existing)
            existing.name = name
            existing.dose = doseInput.text.toString().trim()
            existing.times = times.sorted()
            MedicationStore.save(this, all)
            AlarmScheduler.scheduleMedication(this, existing)
        } else {
            val med = Medication(
                id = System.currentTimeMillis(),
                name = name,
                dose = doseInput.text.toString().trim(),
                times = times.sorted(),
                enabled = true
            )
            all.add(med)
            MedicationStore.save(this, all)
            AlarmScheduler.scheduleMedication(this, med)
        }
        Toast.makeText(this, "Medicamento salvo", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun label(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        setPadding(0, dp(16), 0, dp(4))
    }

    companion object {
        const val EXTRA_MED_ID = "med_id"
    }
}
