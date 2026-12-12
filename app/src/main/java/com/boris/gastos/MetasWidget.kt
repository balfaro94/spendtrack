package com.boris.gastos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import kotlin.math.roundToInt

/** Widget 4x1: hasta 4 categorías con el % que llevas de su meta del mes. */
class MetasWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(context, manager, id)
    }

    companion object {
        private val SLOTS = intArrayOf(R.id.m_s0, R.id.m_s1, R.id.m_s2, R.id.m_s3)
        private val IMGS = intArrayOf(R.id.m_img0, R.id.m_img1, R.id.m_img2, R.id.m_img3)
        private val NOMS = intArrayOf(R.id.m_nom0, R.id.m_nom1, R.id.m_nom2, R.id.m_nom3)
        private val VALS = intArrayOf(R.id.m_val0, R.id.m_val1, R.id.m_val2, R.id.m_val3)

        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, MetasWidget::class.java))
            for (id in ids) update(ctx, mgr, id)
        }

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) = Modo.enReal { Ui.enOscuro { dibujar(ctx, mgr, id) } }

        private fun dibujar(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_metas)
            val cats = Categorias.paraWidget(ctx)
            val mes = Store.delMes(Store.all(ctx), Store.monthKey(System.currentTimeMillis()))
            rv.setViewVisibility(R.id.m_vacio, if (cats.isEmpty()) View.VISIBLE else View.GONE)
            for (i in 0 until 4) {
                val c = cats.getOrNull(i)
                if (c == null) { rv.setViewVisibility(SLOTS[i], if (cats.isEmpty()) View.GONE else View.INVISIBLE); continue }
                rv.setViewVisibility(SLOTS[i], View.VISIBLE)
                val g = mes.filter { it.tipo == "gasto" && it.categoria == c.nombre }.sumOf { it.monto }
                val pct = (g / c.meta * 100).roundToInt()
                val pasado = g > c.meta
                val colorUso = when {
                    pasado -> Ui.ROJO
                    pct >= 80 -> 0xFFFFA726.toInt()
                    else -> c.color
                }
                val valores = if (pasado) listOf(1f) else listOf(g.toFloat(), (c.meta - g).toFloat())
                val colores = if (pasado) listOf(Ui.ROJO) else listOf(colorUso, Ui.PISTA)
                // Solo el anillo: el color dice si vas bien (color de la categoría), cerca (naranja) o pasado (rojo)
                // Lo que queda va dentro del aro; el color del aro dice si vas bien, cerca o pasado
                val resto = c.meta - g
                val monto = Fmt.entero(resto)
                rv.setImageViewBitmap(IMGS[i], Draw.bitmapDona(valores, colores, monto, "", 280, 0.11f))
                rv.setTextViewText(NOMS[i], c.nombre)
                rv.setViewVisibility(VALS[i], View.GONE)
            }
            val open = Intent(ctx, MainActivity::class.java)
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            rv.setOnClickPendingIntent(R.id.m_root, PendingIntent.getActivity(
                ctx, 9000 + id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            mgr.updateAppWidget(id, rv)
        }
    }
}
