package com.boris.gastos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widgets 1x1 de un solo botón: registran sin abrir la app. */
abstract class AccionWidget(
    private val tipo: String, private val icono: Int, private val fondo: Int, private val codigo: Int
) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val rv = RemoteViews(context.packageName, R.layout.widget_accion)
            rv.setImageViewResource(R.id.a_btn, icono)
            rv.setInt(R.id.a_btn, "setBackgroundResource", fondo)
            val i = Intent(context, QuickAddActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            i.putExtra("tipo", tipo)
            rv.setOnClickPendingIntent(R.id.a_btn, PendingIntent.getActivity(
                context, codigo * 1000 + id, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            manager.updateAppWidget(id, rv)
        }
    }
}

class IngresoWidget : AccionWidget("ingreso", R.drawable.ic_mas, R.drawable.btn_verde, 71)
class GastoWidget : AccionWidget("gasto", R.drawable.ic_menos, R.drawable.btn_rojo, 72)
class TransferWidget : AccionWidget("pago", R.drawable.ic_transfer, R.drawable.btn_verde, 73)
