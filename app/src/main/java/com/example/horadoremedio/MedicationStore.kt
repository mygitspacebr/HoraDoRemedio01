package com.example.horadoremedio

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** Um medicamento com seus horários diários de tomada ("HH:mm"). */
data class Medication(
    val id: Long,
    var name: String,
    var dose: String,
    var times: List<String>,
    var enabled: Boolean = true
)

/**
 * Guarda os medicamentos e o som escolhido só no aparelho,
 * em SharedPreferences (JSON). Sem conta e sem nuvem.
 */
object MedicationStore {
    private const val PREFS = "hora_do_remedio"
    private const val KEY_MEDS = "medicamentos"
    private const val KEY_SOUND = "som_alerta"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): MutableList<Medication> {
        val raw = prefs(context).getString(KEY_MEDS, null) ?: return mutableListOf()
        val result = mutableListOf<Medication>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val timesArray = obj.optJSONArray("horarios") ?: JSONArray()
                val times = mutableListOf<String>()
                for (j in 0 until timesArray.length()) times.add(timesArray.getString(j))
                result.add(
                    Medication(
                        id = obj.getLong("id"),
                        name = obj.optString("nome"),
                        dose = obj.optString("dose"),
                        times = times.sorted(),
                        enabled = obj.optBoolean("ativo", true)
                    )
                )
            }
        } catch (e: Exception) {
            // Se algo estiver corrompido, volta vazio em vez de travar o app.
            return mutableListOf()
        }
        return result
    }

    fun save(context: Context, meds: List<Medication>) {
        val array = JSONArray()
        for (med in meds) {
            val obj = JSONObject()
            obj.put("id", med.id)
            obj.put("nome", med.name)
            obj.put("dose", med.dose)
            obj.put("horarios", JSONArray(med.times.sorted()))
            obj.put("ativo", med.enabled)
            array.put(obj)
        }
        prefs(context).edit().putString(KEY_MEDS, array.toString()).apply()
    }

    fun find(context: Context, id: Long): Medication? =
        load(context).firstOrNull { it.id == id }

    /** URI do som de alerta escolhido; padrão = som de alarme do aparelho. */
    fun soundUri(context: Context): Uri {
        val saved = prefs(context).getString(KEY_SOUND, null)
        if (!saved.isNullOrEmpty()) return Uri.parse(saved)
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    fun setSoundUri(context: Context, uri: Uri?) {
        prefs(context).edit().putString(KEY_SOUND, uri?.toString() ?: "").apply()
    }
}
