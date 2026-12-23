package es.insiteweb.dondeaparque

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Recordatorio de zona azul/verde/naranja: notificación local 10 minutos antes de
 * la hora límite indicada al guardar, con vibración. Sin permisos sensibles:
 * alarma inexacta (setAndAllowWhileIdle) y POST_NOTIFICATIONS pedido en
 * contexto al guardar con recordatorio; si se deniega, la app sigue igual
 * (solo no llega el aviso). Tras un reinicio se vuelve a programar desde
 * el aparcamiento actual.
 */
object Recordatorio {

    private const val CANAL_ID = "zona_azul"
    private const val REQUEST_CODE = 2201
    private const val NOTIF_ID = 2201
    const val MINUTOS_ANTES = 10

    private fun pendingIntent(context: Context, limite: Long): PendingIntent {
        val intent = Intent(context, RecordatorioReceiver::class.java).apply {
            action = RecordatorioReceiver.ACTION_AVISO
            putExtra(RecordatorioReceiver.EXTRA_LIMITE, limite)
        }
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Programa el aviso 10 min antes de [limite] (si aún queda margen). */
    fun programar(context: Context, limite: Long) {
        if (limite <= 0L) return
        val ahora = System.currentTimeMillis()
        if (limite <= ahora) return
        val aviso = limite - MINUTOS_ANTES * 60_000L
        if (aviso <= ahora) {
            // Ya estamos en la ventana de aviso (p. ej. tras un reinicio).
            mostrar(context, limite)
            return
        }
        val alarmas = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            alarmas.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, aviso, pendingIntent(context, limite)
            )
        } catch (_: Exception) {
            // Sin alarma no pasa nada: el recordatorio es una ayuda, no un requisito.
        }
    }

    /** Vuelve a dejar el aviso vigente más próximo tras un reinicio. */
    fun reprogramarTrasReinicio(context: Context) {
        val ahora = System.currentTimeMillis()
        val limite = SpotStore.load(context)
            .map { it.limite }
            .filter { it > ahora }
            .minOrNull() ?: return
        programar(context, limite)
    }

    /** Cancela el aviso pendiente (al recoger el coche o guardar otro). */
    fun cancelar(context: Context) {
        val alarmas = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            alarmas.cancel(pendingIntent(context, 0L))
        } catch (_: Exception) {
        }
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
    }

    /** Muestra la notificación del aviso (la llama el receptor). */
    fun mostrar(context: Context, limite: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID, "Recordatorio de zona azul/verde/naranja",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Aviso 10 minutos antes de que acabe el tiempo de aparcamiento"
                enableVibration(true)
            }
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(canal)
        }
        val hora = SimpleDateFormat("HH:mm", Locale("es", "ES")).format(Date(limite))
        val abrir = PendingIntent.getActivity(
            context, REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Te quedan $MINUTOS_ANTES minutos de aparcamiento")
            .setContentText("La zona azul/verde/naranja acaba a las $hora. Vuelve a por el coche o renueva el tique.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "La zona azul/verde/naranja acaba a las $hora. " +
                        "Vuelve a por el coche o renueva el tique para evitar la multa."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(longArrayOf(0, 400, 200, 400))
            .setAutoCancel(true)
            .setContentIntent(abrir)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, notificacion)
        } catch (_: SecurityException) {
            // Sin permiso de notificaciones: no se muestra y no pasa nada.
        }
    }
}

/**
 * Receptor de la alarma del recordatorio. No exportado en el manifiesto:
 * solo lo disparan el sistema (BOOT_COMPLETED) y el PendingIntent de
 * alarma de la propia app (ACTION_AVISO); cualquier otra acción se ignora.
 */
class RecordatorioReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> Recordatorio.reprogramarTrasReinicio(context)
            ACTION_AVISO ->
                Recordatorio.mostrar(context, intent.getLongExtra(EXTRA_LIMITE, 0L))
        }
    }

    companion object {
        const val EXTRA_LIMITE = "limite"
        const val ACTION_AVISO = "es.insiteweb.dondeaparque.RECORDATORIO"
    }
}
