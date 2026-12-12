package com.boris.gastos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlin.math.roundToInt

/** Widget 2x2: muestra una fuente a la vez (efectivo, tarjeta 1, tarjeta 2…) y se cambia con ‹ ›. */
class GastosWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(context, manager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val delta = when (intent.action) {
            ACCION_PREV -> -1
            ACCION_NEXT -> 1
            else -> 0
        }
        if (delta != 0) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val n = Fuentes.lista(context).size
                if (n > 0) {
                    val nuevo = ((pagina(context, id) + delta) % n + n) % n
                    guardarPagina(context, id, nuevo)
                }
                update(context, AppWidgetManager.getInstance(context), id)
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for (id in ids) e.remove("w_pagina_$id")
        e.apply()
    }

    companion object {
        private const val PREFS = "gastos"
        const val ACCION_PREV = "com.boris.gastos.WIDGET_PREV"
        const val ACCION_NEXT = "com.boris.gastos.WIDGET_NEXT"

        private fun pagina(ctx: Context, id: Int) =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("w_pagina_$id", 0)

        private fun guardarPagina(ctx: Context, id: Int, p: Int) =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("w_pagina_$id", p).apply()

        fun refresh(ctx: Context) {
            MetasWidget.refresh(ctx)
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, GastosWidget::class.java))
            for (id in ids) update(ctx, mgr, id)
        }

        private fun flecha(ctx: Context, id: Int, accion: String, codigo: Int): PendingIntent {
            val i = Intent(ctx, GastosWidget::class.java)
            i.action = accion
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            return PendingIntent.getBroadcast(
                ctx, codigo, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) = Ui.enOscuro { dibujar(ctx, mgr, id) }

        private fun dibujar(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_gastos)
            val fuentes = Fuentes.lista(ctx)
            val todos = Store.all(ctx)
            var p = pagina(ctx, id)
            if (fuentes.isNotEmpty() && p >= fuentes.size) { p = 0; guardarPagina(ctx, id, 0) }
            val f = fuentes.getOrNull(p)

            if (f != null) {
                val disp = Fuentes.disponible(f, todos)
                val valores: List<Float>
                val colores: List<Int>
                val linea: String
                if (f.esCredito) {
                    val usado = Fuentes.usado(f, todos)
                    val u = usado.coerceAtLeast(0.0)
                    if (f.limite <= 0 || u >= f.limite) { valores = listOf(1f); colores = listOf(Ui.ROJO) }
                    else { valores = listOf(u.toFloat(), (f.limite - u).toFloat()); colores = listOf(Ui.ROJO, f.color) }
                    linea = if (usado < 0) "Saldo a favor ${Fmt.money(-usado)}"
                    else "Usado ${Fmt.money(usado)} de ${Fmt.money(f.limite)}"
                } else {
                    val entr = Fuentes.entradas(f, todos)
                    val sal = entr - disp
                    if (entr <= 0) { valores = if (sal > 0) listOf(1f) else emptyList(); colores = if (sal > 0) listOf(Ui.ROJO) else emptyList() }
                    else if (sal >= entr) { valores = listOf(1f); colores = listOf(Ui.ROJO) }
                    else { valores = listOf(sal.toFloat().coerceAtLeast(0f), (entr - sal).toFloat()); colores = listOf(Ui.ROJO, f.color) }
                    val pct = if (entr > 0) (disp / entr * 100).roundToInt() else 0
                    linea = if (entr > 0) "Te queda el $pct% de lo que entró" else "Sin ingresos registrados"
                }
                rv.setImageViewBitmap(R.id.w_chart, Draw.bitmapDona(valores, colores, Fmt.money(disp), "disponible", 300))
                rv.setTextViewText(R.id.w_titulo, f.etiqueta())
                rv.setTextColor(R.id.w_titulo, f.color)
                rv.setTextViewText(R.id.w_linea, linea)
                rv.setTextColor(R.id.w_linea, if (disp < 0) Ui.ROJO else Ui.SUB)
                rv.setTextViewText(R.id.w_puntos, fuentes.indices.joinToString(" ") { if (it == p) "●" else "○" })
            }

            rv.setOnClickPendingIntent(R.id.w_prev, flecha(ctx, id, ACCION_PREV, id * 10 + 4))
            rv.setOnClickPendingIntent(R.id.w_next, flecha(ctx, id, ACCION_NEXT, id * 10 + 5))

            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val open = Intent(ctx, MainActivity::class.java)
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            rv.setOnClickPendingIntent(R.id.w_chart, PendingIntent.getActivity(ctx, id * 10 + 2, open, flags))

            // + y − registran con la fuente que estás viendo ya seleccionada
            val add = Intent(ctx, QuickAddActivity::class.java)
            add.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            add.putExtra("tipo", "gasto")
            add.putExtra("fuente", f?.id ?: "")
            rv.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(ctx, id * 10 + 1, add, flags))

            val ing = Intent(ctx, QuickAddActivity::class.java)
            ing.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ing.putExtra("tipo", "ingreso")
            ing.putExtra("fuente", if (f != null && !f.esCredito) f.id else "")
            rv.setOnClickPendingIntent(R.id.w_ingreso, PendingIntent.getActivity(ctx, id * 10 + 3, ing, flags))

            val voz = Intent(ctx, VozActivity::class.java)
            voz.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            rv.setOnClickPendingIntent(R.id.w_voz, PendingIntent.getActivity(ctx, id * 10 + 6, voz, flags))

            mgr.updateAppWidget(id, rv)
        }
    }
}
