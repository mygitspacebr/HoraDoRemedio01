package com.example.horadoremedio

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.util.Base64
import java.io.File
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
    private const val KEY_VIBRATE = "vibrar"
    private const val KEY_SNOOZE = "adiamento_min"
    private const val KEY_ALERT_TYPE = "tipo_aviso"
    private const val KEY_SOUND_FILE_NAME = "som_arquivo_nome"
    private const val CUSTOM_SOUND_FILE = "som_alerta_personalizado"

    const val ALERT_FULL_SCREEN = "tela_cheia"
    const val ALERT_POPUP = "popup"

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
        // Arquivo escolhido pelo usuário: a cópia guardada no app tem prioridade.
        val custom = customSoundFile(context)
        if (custom.exists() && custom.length() > 0) return Uri.fromFile(custom)
        val saved = prefs(context).getString(KEY_SOUND, null)
        if (!saved.isNullOrEmpty()) return Uri.parse(saved)
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    fun setSoundUri(context: Context, uri: Uri?) {
        // Escolher um som do aparelho substitui o arquivo personalizado.
        clearCustomSound(context)
        prefs(context).edit().putString(KEY_SOUND, uri?.toString() ?: "").apply()
    }

    private fun customSoundFile(context: Context): File =
        File(context.filesDir, CUSTOM_SOUND_FILE)

    /** Nome do arquivo de som escolhido pelo usuário, ou null se não houver. */
    fun customSoundName(context: Context): String? {
        val name = prefs(context).getString(KEY_SOUND_FILE_NAME, null)
        return if (!name.isNullOrEmpty() && customSoundFile(context).exists()) name else null
    }

    /**
     * Guarda uma cópia do arquivo de áudio escolhido em qualquer pasta,
     * para o som continuar funcionando mesmo se o original for apagado.
     */
    fun setCustomSound(context: Context, name: String, bytes: ByteArray) {
        customSoundFile(context).writeBytes(bytes)
        prefs(context).edit().putString(KEY_SOUND_FILE_NAME, name).apply()
    }

    private fun clearCustomSound(context: Context) {
        try { customSoundFile(context).delete() } catch (e: Exception) { }
        prefs(context).edit().remove(KEY_SOUND_FILE_NAME).apply()
    }

    /** Vibrar na tela de aviso da tomada (padrão: ligado). */
    fun vibrateEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_VIBRATE, true)

    fun setVibrateEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_VIBRATE, enabled).apply()
    }

    /** Tempo do "Adiar", em minutos: 10, 15, 20 ou 30 (padrão: 10). */
    fun snoozeMinutes(context: Context): Int =
        prefs(context).getInt(KEY_SNOOZE, 10)

    fun setSnoozeMinutes(context: Context, minutes: Int) {
        prefs(context).edit().putInt(KEY_SNOOZE, minutes).apply()
    }

    /** Tipo de aviso: tela cheia (som repetindo) ou pop-up (som uma vez). */
    fun alertType(context: Context): String =
        prefs(context).getString(KEY_ALERT_TYPE, ALERT_FULL_SCREEN) ?: ALERT_FULL_SCREEN

    fun setAlertType(context: Context, type: String) {
        prefs(context).edit().putString(KEY_ALERT_TYPE, type).apply()
    }

    /** Backup em JSON: medicamentos e configurações, para troca de celular. */
    fun exportJson(context: Context): String {
        val medsArray = JSONArray()
        for (med in load(context)) {
            medsArray.put(JSONObject().apply {
                put("id", med.id)
                put("nome", med.name)
                put("dose", med.dose)
                put("horarios", JSONArray(med.times.sorted()))
                put("ativo", med.enabled)
            })
        }
        val root = JSONObject().apply {
            put("app", "Hora do Remédio")
            put("versaoBackup", 1)
            put("medicamentos", medsArray)
            put("configuracoes", JSONObject().apply {
                put("somAlerta", prefs(context).getString(KEY_SOUND, "") ?: "")
                put("vibrar", vibrateEnabled(context))
                put("adiamentoMin", snoozeMinutes(context))
                put("tipoAviso", alertType(context))
                customSoundName(context)?.let { name ->
                    put("somArquivoNome", name)
                    put(
                        "somArquivoBase64",
                        Base64.encodeToString(
                            customSoundFile(context).readBytes(), Base64.NO_WRAP
                        )
                    )
                }
            })
        }
        return root.toString(2)
    }

    /**
     * Importa um backup, substituindo medicamentos e configurações.
     * Devolve quantos medicamentos foram importados.
     * Quem chama deve cancelar os alarmes antigos antes e reagendar depois.
     */
    fun importJson(context: Context, text: String): Int {
        val root = JSONObject(text)
        val medsArray = root.getJSONArray("medicamentos")
        val meds = mutableListOf<Medication>()
        for (i in 0 until medsArray.length()) {
            val obj = medsArray.getJSONObject(i)
            val timesArray = obj.optJSONArray("horarios") ?: JSONArray()
            val times = mutableListOf<String>()
            for (j in 0 until timesArray.length()) times.add(timesArray.getString(j))
            meds.add(
                Medication(
                    id = obj.optLong("id", System.currentTimeMillis() + i),
                    name = obj.optString("nome"),
                    dose = obj.optString("dose"),
                    times = times.sorted(),
                    enabled = obj.optBoolean("ativo", true)
                )
            )
        }
        save(context, meds)
        root.optJSONObject("configuracoes")?.let { config ->
            prefs(context).edit()
                .putString(KEY_SOUND, config.optString("somAlerta", ""))
                .putBoolean(KEY_VIBRATE, config.optBoolean("vibrar", true))
                .putInt(KEY_SNOOZE, config.optInt("adiamentoMin", 10))
                .putString(KEY_ALERT_TYPE, config.optString("tipoAviso", ALERT_FULL_SCREEN))
                .apply()
            val soundName = config.optString("somArquivoNome", "")
            val soundBase64 = config.optString("somArquivoBase64", "")
            if (soundName.isNotEmpty() && soundBase64.isNotEmpty()) {
                setCustomSound(
                    context, soundName, Base64.decode(soundBase64, Base64.NO_WRAP)
                )
            } else {
                clearCustomSound(context)
            }
        }
        return meds.size
    }
}
