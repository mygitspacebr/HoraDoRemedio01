package com.example.horadoremedio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat

/** Ao reiniciar o celular (ou mudar hora/fuso), reagenda todos os alarmes. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlarmScheduler.scheduleAll(context)
    }
}

/**
 * Quando chega a hora: agenda a próxima tomada e avisa do jeito escolhido
 * nas Configurações — tela cheia (som repetindo) ou pop-up (som uma vez).
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra(AlarmScheduler.EXTRA_MED_ID, -1L)
        val time = intent.getStringExtra(AlarmScheduler.EXTRA_TIME) ?: return
        val snooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false)
        val med = MedicationStore.find(context, medId) ?: return
        if (!med.enabled) return

        if (!snooze) {
            // Já deixa agendada a tomada de amanhã neste horário.
            // (+60 s para não reagendar para o minuto que acabou de disparar)
            val next = AlarmScheduler.nextTrigger(time, System.currentTimeMillis() + 60_000L)
            val tomorrow = med.copy(times = listOf(time))
            // scheduleMedication usa a próxima ocorrência a partir de agora;
            // como o horário de hoje acabou de passar, cai para amanhã.
            if (next > System.currentTimeMillis()) {
                AlarmScheduler.scheduleMedication(context, tomorrow)
            }
        }

        if (MedicationStore.alertType(context) == MedicationStore.ALERT_POPUP) {
            showPopup(context, med, time)
        } else {
            showFullScreen(context, med, time)
        }
    }

    /** Tela cheia: abre a tela do alarme, que toca o som em repetição. */
    private fun showFullScreen(context: Context, med: Medication, time: String) {
        val alarmIntent = Intent(context, AlarmActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_MED_ID, med.id)
            putExtra(AlarmScheduler.EXTRA_TIME, time)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            AlarmScheduler.requestCode(med.id, time),
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Notificação em tela cheia: é o caminho oficial para abrir a tela
        // do alarme com o celular bloqueado ou com outro app aberto.
        // O som quem toca é a própria tela, com o som escolhido pelo usuário.
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Alarme de medicamento",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisa na hora de tomar o medicamento"
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
        val doseText = if (med.dose.isNotBlank()) " — ${med.dose}" else ""
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Hora do remédio: ${med.name}")
            .setContentText("Tomar agora ($time)$doseText")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .setAutoCancel(true)
            .build()
        manager.notify(AlarmScheduler.requestCode(med.id, time), notification)

        // Também tenta abrir direto (funciona em muitos aparelhos);
        // se o sistema bloquear, a notificação em tela cheia abre.
        try {
            context.startActivity(alarmIntent)
        } catch (e: Exception) {
            // A notificação acima continua valendo.
        }
    }

    /**
     * Pop-up (heads-up): faixa no topo da tela, toca o som escolhido uma
     * vez (e vibra, se ligado) e fica na barra de notificações com os
     * botões Tomei/Adiar até o usuário responder. Tocar nela abre a tela
     * do aviso, sem repetir o som.
     */
    private fun showPopup(context: Context, med: Medication, time: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        val soundUri = MedicationStore.soundUri(context)
        val vibrate = MedicationStore.vibrateEnabled(context)

        // O som e a vibração de um canal de notificação não mudam depois de
        // criado; por isso o canal leva o som/vibração no nome (hash).
        val channelId = "popup_" + (soundUri.toString() + "|" + vibrate).hashCode()
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId, "Aviso pop-up de medicamento",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisa na hora de tomar o medicamento (pop-up)"
                setSound(
                    soundUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(vibrate)
                if (vibrate) vibrationPattern = longArrayOf(0, 600, 400, 600, 400)
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, AlarmActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_MED_ID, med.id)
            putExtra(AlarmScheduler.EXTRA_TIME, time)
            putExtra(AlarmScheduler.EXTRA_POPUP, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            AlarmScheduler.requestCode(med.id, time),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozeMinutes = MedicationStore.snoozeMinutes(context)
        val doseText = if (med.dose.isNotBlank()) " — ${med.dose}" else ""
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Hora do remédio: ${med.name}")
            .setContentText("Tomar agora ($time)$doseText")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSound(soundUri)
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.ic_menu_send, "Tomei",
                actionPending(context, med, time, ActionReceiver.ACTION_TAKEN, 1)
            )
            .addAction(
                android.R.drawable.ic_lock_idle_alarm, "Adiar $snoozeMinutes min",
                actionPending(context, med, time, ActionReceiver.ACTION_SNOOZE, 2)
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel, "Pular",
                actionPending(context, med, time, ActionReceiver.ACTION_SKIP, 3)
            )
            .build()
        manager.notify(AlarmScheduler.requestCode(med.id, time), notification)
    }

    private fun actionPending(
        context: Context, med: Medication, time: String, action: String, offset: Int
    ): PendingIntent {
        val intent = Intent(context, ActionReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmScheduler.EXTRA_MED_ID, med.id)
            putExtra(AlarmScheduler.EXTRA_TIME, time)
        }
        return PendingIntent.getBroadcast(
            context,
            AlarmScheduler.requestCode(med.id, time) + offset * 1_000_000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "alarme_medicamento"
    }
}

/** Botões Tomei/Adiar/Pular da notificação pop-up. */
class ActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val medId = intent.getLongExtra(AlarmScheduler.EXTRA_MED_ID, -1L)
        val time = intent.getStringExtra(AlarmScheduler.EXTRA_TIME) ?: return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as NotificationManager
        manager.cancel(AlarmScheduler.requestCode(medId, time))

        if (intent.action == ACTION_SNOOZE) {
            val med = MedicationStore.find(context, medId) ?: return
            AlarmScheduler.snooze(context, med, time, MedicationStore.snoozeMinutes(context))
        }
        // ACTION_TAKEN e ACTION_SKIP: só encerram o aviso, sem adiar;
        // a tomada de amanhã neste horário já está agendada.
    }

    companion object {
        const val ACTION_TAKEN = "com.example.horadoremedio.TOMEI"
        const val ACTION_SNOOZE = "com.example.horadoremedio.ADIAR"
        const val ACTION_SKIP = "com.example.horadoremedio.PULAR"
    }
}
