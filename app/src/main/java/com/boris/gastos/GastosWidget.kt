package com.boris.gastos

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews

class GastosWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) update(context, manager, id)
        manager.notifyAppWidgetViewDataChanged(ids, R.id.w_stack)
    }

    companion object {
        fun refresh(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, GastosWidget::class.java))
            if (ids.isEmpty()) return
            for (id in ids) update(ctx, mgr, id)
            mgr.notifyAppWidgetViewDataChanged(ids, R.id.w_stack)
        }

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_gastos)
            rv.setTextViewText(R.id.w_mes, Fmt.mes(Store.monthKey(System.currentTimeMillis())))

            // Tarjetas deslizables (StackView)
            val svc = Intent(ctx, WidgetService::class.java)
            svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
            rv.setRemoteAdapter(R.id.w_stack, svc)
            rv.setEmptyView(R.id.w_stack, R.id.w_vacio)

            // Tocar una tarjeta abre la app
            val open = Intent(ctx, MainActivity::class.java)
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val tpl = PendingIntent.getActivity(
                ctx, 2, open, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            rv.setPendingIntentTemplate(R.id.w_stack, tpl)

            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val add = Intent(ctx, QuickAddActivity::class.java)
            add.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            add.putExtra("tipo", "gasto")
            rv.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(ctx, 1, add, flags))

            val ingI = Intent(ctx, QuickAddActivity::class.java)
            ingI.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ingI.putExtra("tipo", "ingreso")
            rv.setOnClickPendingIntent(R.id.w_ingreso, PendingIntent.getActivity(ctx, 3, ingI, flags))

            mgr.updateAppWidget(id, rv)
        }
    }
}
