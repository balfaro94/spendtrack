package com.boris.gastos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widget 4x1 "panel de control": voz, gasto, ingreso y transferencia. */
class PanelWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        for (id in ids) {
            val rv = RemoteViews(context.packageName, R.layout.widget_panel)
            val voz = Intent(context, VozActivity::class.java).putExtra("desdeWidget", true)
            voz.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            rv.setOnClickPendingIntent(R.id.p_voz, PendingIntent.getActivity(context, 90000 + id * 10, voz, flags))
            for ((vista, tipo, n) in listOf(Triple(R.id.p_gasto, "gasto", 1), Triple(R.id.p_ingreso, "ingreso", 2), Triple(R.id.p_transfer, "pago", 3))) {
                val i = Intent(context, QuickAddActivity::class.java)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                i.putExtra("tipo", tipo)
                rv.setOnClickPendingIntent(vista, PendingIntent.getActivity(context, 90000 + id * 10 + n, i, flags))
            }
            manager.updateAppWidget(id, rv)
        }
    }
}
