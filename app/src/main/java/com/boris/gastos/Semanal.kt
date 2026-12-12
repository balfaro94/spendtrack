package com.boris.gastos

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Cada domingo: resumen de la semana y recordatorio de cobros pendientes. */
object Semanal {
    private const val CANAL = "semanal"
    private const val PREFS = "gastos"

    fun activo(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("avisosSemanales", true)
    fun activar(ctx: Context, on: Boolean) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("avisosSemanales", on).apply()

    private fun claveSemana(c: Calendar) = c.get(Calendar.YEAR) * 100 + c.get(Calendar.WEEK_OF_YEAR)

    /** Lo llama la revisión diaria; solo actúa el domingo y una vez por semana. */
    fun revisar(ctx: Context, forzar: Boolean = false) {
        val hoy = Calendar.getInstance()
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!forzar) {
            if (!activo(ctx) || hoy.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) return
            if (prefs.getInt("semanaAvisada", 0) == claveSemana(hoy)) return
        }
        prefs.edit().putInt("semanaAvisada", claveSemana(hoy)).apply()
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CANAL, "Resumen semanal", NotificationManager.IMPORTANCE_DEFAULT))

        // 1) Resumen de los últimos 7 días
        val desde = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val semana = Store.all(ctx).filter { it.fecha >= desde && it.tipo == "gasto" }
        if (semana.isNotEmpty()) {
            val total = semana.sumOf { it.monto }
            val top = semana.groupBy { it.categoria }.mapValues { e -> e.value.sumOf { it.monto } }.maxByOrNull { it.value }
            val abrir = PendingIntent.getActivity(ctx, 7101, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = android.app.Notification.Builder(ctx, CANAL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("📊 Tu semana: gastaste ${Fmt.money(total)}")
                .setContentText(if (top != null) "En lo que más: ${top.key} (${Fmt.money(top.value)})" else "")
                .setContentIntent(abrir).setAutoCancel(true).build()
            nm.notify(7101, n)
        }

        // 2) Cobros pendientes
        val pend = Deudas.pendientes(ctx)
        if (pend.isNotEmpty()) {
            val total = pend.sumOf { it.pendiente }
            val abrir = PendingIntent.getActivity(ctx, 7102, Intent(ctx, RecordatorioActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = android.app.Notification.Builder(ctx, CANAL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("🤝 ${if (pend.size == 1) "1 persona te debe" else "${pend.size} personas te deben"} ${Fmt.money(total)}")
                .setContentText("Toca para escoger a quién mandarle un recordatorio por WhatsApp")
                .setContentIntent(abrir).setAutoCancel(true).build()
            nm.notify(7102, n)
        }
    }
}
