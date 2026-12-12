package com.boris.gastos

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** Pago automático/recurrente: cada mes en [dia] se cobra [monto] de [fuente]. */
data class PagoAuto(
    val id: Long,
    val nombre: String,
    val monto: Double,
    val categoria: String,
    val fuente: String,
    val dia: Int,
    val ultimoMes: Int,      // monthKey del último mes marcado como pagado (-1 = nunca)
    val ultimoMov: Long      // movimiento (gasto) que se creó al marcarlo
)

object PagosAuto {
    private const val PREFS = "gastos"
    private const val KEY = "pagosAuto"
    const val CANAL = "pagos_auto"
    const val ACCION_REVISAR = "com.boris.gastos.REVISAR_PAGOS"
    const val ACCION_PAGADO = "com.boris.gastos.PAGO_HECHO"

    fun lista(ctx: Context): List<PagoAuto> {
        val s = Modo.datos(ctx).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(s)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            PagoAuto(
                o.getLong("id"), o.getString("nombre"), o.getDouble("monto"), o.optString("categoria", ""),
                o.optString("fuente", Fuentes.EFECTIVO), o.getInt("dia"), o.optInt("ultimoMes", -1), o.optLong("ultimoMov", 0)
            )
        }.sortedBy { it.dia }
    }

    private fun guardar(ctx: Context, l: List<PagoAuto>) {
        val arr = JSONArray()
        for (p in l) {
            val o = JSONObject()
            o.put("id", p.id); o.put("nombre", p.nombre); o.put("monto", p.monto); o.put("categoria", p.categoria)
            o.put("fuente", p.fuente); o.put("dia", p.dia); o.put("ultimoMes", p.ultimoMes); o.put("ultimoMov", p.ultimoMov)
            arr.put(o)
        }
        Modo.datos(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    fun guardarUno(ctx: Context, p: PagoAuto) {
        val l = lista(ctx).toMutableList()
        val i = l.indexOfFirst { it.id == p.id }
        if (i >= 0) l[i] = p else l.add(p)
        guardar(ctx, l)
        programar(ctx)
    }

    fun borrar(ctx: Context, id: Long) {
        guardar(ctx, lista(ctx).filter { it.id != id })
        cancelarNotificacion(ctx, id)
    }

    fun buscar(ctx: Context, id: Long) = lista(ctx).firstOrNull { it.id == id }

    /** Día real de cobro este mes (si pusiste 31 y el mes tiene 30, es el 30). */
    fun diaEsteMes(p: PagoAuto): Int {
        val c = Calendar.getInstance()
        return p.dia.coerceIn(1, c.getActualMaximum(Calendar.DAY_OF_MONTH))
    }

    fun pagadoEsteMes(p: PagoAuto) = p.ultimoMes == Store.monthKey(System.currentTimeMillis())

    /** Ya llegó (o pasó) el día y no se ha marcado. */
    fun pendienteHoy(p: PagoAuto) =
        !pagadoEsteMes(p) && Calendar.getInstance().get(Calendar.DAY_OF_MONTH) >= diaEsteMes(p)

    /** Registra el gasto en la fuente del pago y lo marca como pagado este mes. */
    fun marcarPagado(ctx: Context, id: Long) {
        val p = buscar(ctx, id) ?: return
        if (pagadoEsteMes(p)) return
        val movId = System.currentTimeMillis()
        Store.add(ctx, Movimiento(movId, "gasto", p.monto, p.categoria, "${p.nombre} (automático)", movId, p.fuente))
        guardarUno(ctx, p.copy(ultimoMes = Store.monthKey(movId), ultimoMov = movId))
        cancelarNotificacion(ctx, id)
    }

    /** Deshace la marca de este mes y borra el gasto que se había creado. */
    fun desmarcar(ctx: Context, id: Long) {
        val p = buscar(ctx, id) ?: return
        if (p.ultimoMov != 0L) Store.delete(ctx, p.ultimoMov)
        guardarUno(ctx, p.copy(ultimoMes = -1, ultimoMov = 0))
    }

    // ---------- notificaciones ----------

    fun crearCanal(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            // IMPORTANCE_DEFAULT = suena con el tono de notificación que tengas configurado en el teléfono
            val c = NotificationChannel(CANAL, "Pagos automáticos", NotificationManager.IMPORTANCE_DEFAULT)
            c.description = "Te avisa el día que toca un pago automático"
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(c)
        }
    }

    /** Revisa una vez al día (9 a. m.) si hay pagos que tocan. */
    fun programar(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val i = Intent(ctx, PagosReceiver::class.java)
        i.action = ACCION_REVISAR
        val pi = PendingIntent.getBroadcast(ctx, 7001, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 9); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0)
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, c.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
    }

    fun notificarPendientes(ctx: Context) {
        crearCanal(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 24 && !nm.areNotificationsEnabled()) return
        for (p in lista(ctx).filter { pendienteHoy(it) }) {
            val abrir = Intent(ctx, PagosAutoActivity::class.java)
            abrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val piAbrir = PendingIntent.getActivity(ctx, (p.id % 100000).toInt() * 2, abrir,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val hecho = Intent(ctx, PagosReceiver::class.java)
            hecho.action = ACCION_PAGADO
            hecho.putExtra("id", p.id)
            val piHecho = PendingIntent.getBroadcast(ctx, (p.id % 100000).toInt() * 2 + 1, hecho,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

            val b = android.app.Notification.Builder(ctx, CANAL)
            b.setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("Hoy toca: ${p.nombre}")
                .setContentText("${Fmt.money(p.monto)} · ${Fuentes.nombre(ctx, p.fuente)}")
                .setContentIntent(piAbrir)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .addAction(android.app.Notification.Action.Builder(null, "✓ Ya se pagó", piHecho).build())
            nm.notify(idNotif(p.id), b.build())
        }
    }

    private fun idNotif(id: Long) = (id % 1_000_000).toInt() + 1000

    fun cancelarNotificacion(ctx: Context, id: Long) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(idNotif(id))
    }
}

/** Recibe la revisión diaria, el botón "Ya se pagó" de la notificación y el reinicio del teléfono. */
class PagosReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Modo.enReal { recibir(context, intent) }

    private fun recibir(context: Context, intent: Intent) {
        when (intent.action) {
            PagosAuto.ACCION_PAGADO -> {
                val id = intent.getLongExtra("id", 0)
                if (id != 0L) PagosAuto.marcarPagado(context, id)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                PagosAuto.programar(context)
                PagosAuto.notificarPendientes(context)
                Semanal.revisar(context)
            }
            else -> {
                PagosAuto.notificarPendientes(context)
                Semanal.revisar(context)
            }
        }
    }
}
