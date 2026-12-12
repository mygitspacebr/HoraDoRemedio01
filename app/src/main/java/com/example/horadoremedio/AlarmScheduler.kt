package com.example.horadoremedio

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Agenda os alarmes com o AlarmManager do Android.
 *
 * Não há serviço rodando em segundo plano nem verificação periódica:
 * o app fica fechado e o sistema acorda o alarme na hora certa.
 * Por isso o consumo de bateria é praticamente zero entre as tomadas.
 */
object AlarmScheduler {

    const val EXTRA_MED_ID = "med_id"
    const val EXTRA_TIME = "horario"
    const val EXTRA_SNOOZE = "adiado"
    const val EXTRA_POPUP = "popup"

    /** Código único por medicamento + horário (e outro para o "adiar"). */
    fun requestCode(medId: Long, time: String, snooze: Boolean = false): Int {
        val (hour, minute) = parse(time)
        val base = ((medId % 100000) * 10000 + hour * 100 + minute).toInt()
        return if (snooze) base + 500_000_000 else base
    }

    fun parse(time: String): Pair<Int, Int> {
        val parts = time.split(":")
        return (parts.getOrNull(0)?.toIntOrNull() ?: 0) to
            (parts.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    /** Próxima ocorrência do horário, sempre no futuro. */
    fun nextTrigger(time: String, fromMillis: Long = System.currentTimeMillis()): Long {
        val (hour, minute) = parse(time)
        val cal = Calendar.getInstance()
        cal.timeInMillis = fromMillis
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= fromMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    /** Agenda (ou reagenda) todos os medicamentos ativos. */
    fun scheduleAll(context: Context) {
        for (med in MedicationStore.load(context)) {
            if (med.enabled) scheduleMedication(context, med)
        }
    }

    fun scheduleMedication(context: Context, med: Medication) {
        if (!med.enabled) return
        for (time in med.times) {
            scheduleAt(context, med, time, nextTrigger(time), snooze = false)
        }
    }

    /** Cancela os alarmes de um medicamento (ao editar, desativar ou excluir). */
    fun cancelMedication(context: Context, med: Medication) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (time in med.times) {
            alarmManager.cancel(pendingIntent(context, med.id, time, snooze = false))
            alarmManager.cancel(pendingIntent(context, med.id, time, snooze = true))
        }
    }

    /** "Adiar 10 min": alarme único, sem mexer no horário normal de amanhã. */
    fun snooze(context: Context, med: Medication, time: String, minutes: Int = 10) {
        val trigger = System.currentTimeMillis() + minutes * 60_000L
        scheduleAt(context, med, time, trigger, snooze = true)
    }

    private fun scheduleAt(
        context: Context,
        med: Medication,
        time: String,
        triggerMillis: Long,
        snooze: Boolean
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pendingIntent(context, med.id, time, snooze)
        val canExact = Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
        try {
            if (canExact) {
                // setAlarmClock: dispara na hora certa mesmo em repouso (Doze)
                // e mostra o ícone de alarme na barra de status.
                val showIntent = PendingIntent.getActivity(
                    context, 0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerMillis, showIntent), pending
                )
            } else {
                // Sem permissão de alarme exato: agenda o mais perto possível
                // (a tela principal pede a permissão ao usuário).
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerMillis, pending
                )
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
        }
    }

    private fun pendingIntent(
        context: Context,
        medId: Long,
        time: String,
        snooze: Boolean
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_MED_ID, medId)
            putExtra(EXTRA_TIME, time)
            putExtra(EXTRA_SNOOZE, snooze)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(medId, time, snooze),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
