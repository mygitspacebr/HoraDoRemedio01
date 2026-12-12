package com.example.horadoremedio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tela principal: medicamentos e próxima tomada. O resto fica no menu. */
class MainActivity : AppCompatActivity() {

    private lateinit var listContainer: LinearLayout
    private lateinit var nextView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }

        // Título à esquerda, três pontinhos no canto superior direito.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "💊  Hora do Remédio"
            textSize = 26f
        }, weightParams())
        header.addView(ImageButton(this).apply {
            setImageResource(R.drawable.ic_more_vert)
            contentDescription = "Menu"
            background = null
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { showMenu(this) }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(header)

        nextView = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(6), 0, dp(16))
        }
        root.addView(nextView)

        root.addView(styledButton(this, "+  Adicionar medicamento").apply {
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

        setContentView(ScrollView(this).apply { addView(root) })

        // Garante que tudo esteja agendado ao abrir o app.
        AlarmScheduler.scheduleAll(this)
        requestNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        refreshList()
    }

    private fun showMenu(anchor: ImageButton) {
        PopupMenu(this, anchor).apply {
            menu.add("Configurações")
            menu.add("Ajuda")
            menu.add("Sobre")
            setOnMenuItemClickListener { item ->
                val target = when (item.title) {
                    "Configurações" -> SettingsActivity::class.java
                    "Ajuda" -> HelpActivity::class.java
                    else -> AboutActivity::class.java
                }
                startActivity(Intent(this@MainActivity, target))
                true
            }
            show()
        }
    }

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
            styleSwitch(this)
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
        buttons.addView(styledButton(this, "Editar").apply {
            setOnClickListener {
                val intent = Intent(this@MainActivity, EditMedicationActivity::class.java)
                intent.putExtra(EditMedicationActivity.EXTRA_MED_ID, med.id)
                startActivity(intent)
            }
        }, weightParams())
        buttons.addView(styledButton(this, "Excluir").apply {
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

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}
