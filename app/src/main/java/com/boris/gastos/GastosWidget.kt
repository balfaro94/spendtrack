package com.boris.gastos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class GastosWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(context, manager, id)
    }

    companion object {
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, GastosWidget::class.java))
            for (id in ids) update(ctx, mgr, id)
        }

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val key = Store.monthKey(System.currentTimeMillis())
            val mes = Store.delMes(Store.all(ctx), key)
            val ing = Store.ingresos(mes)
            val gas = Store.gastos(mes)

            val rv = RemoteViews(ctx.packageName, R.layout.widget_gastos)
            rv.setImageViewBitmap(R.id.w_chart, Draw.widgetBitmap(gas, ing, 300))
            rv.setTextViewText(R.id.w_mes, Fmt.mes(key))
            rv.setTextViewText(R.id.w_restante, "Restante " + Fmt.money(ing - gas))
            rv.setTextViewText(R.id.w_gastado, "Gastado " + Fmt.money(gas))

            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val add = Intent(ctx, QuickAddActivity::class.java)
            add.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            add.putExtra("tipo", "gasto")
            rv.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(ctx, 1, add, flags))

            val ingI = Intent(ctx, QuickAddActivity::class.java)
            ingI.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ingI.putExtra("tipo", "ingreso")
            rv.setOnClickPendingIntent(R.id.w_ingreso, PendingIntent.getActivity(ctx, 3, ingI, flags))

            val open = Intent(ctx, MainActivity::class.java)
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            rv.setOnClickPendingIntent(R.id.w_chart, PendingIntent.getActivity(ctx, 2, open, flags))

            mgr.updateAppWidget(id, rv)
        }
    }
}
