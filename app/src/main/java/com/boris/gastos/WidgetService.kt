package com.boris.gastos

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import kotlin.math.roundToInt

/** Da al widget una tarjeta por página: total del mes + una por cada fuente. */
class WidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Fabrica(applicationContext)
}

private class Pagina(
    val titulo: String,
    val valores: List<Float>,
    val colores: List<Int>,
    val centro1: String,
    val centro2: String,
    val linea1: String,
    val color1: Int,
    val linea2: String
)

private class Fabrica(private val ctx: Context) : RemoteViewsService.RemoteViewsFactory {
    private var paginas: List<Pagina> = emptyList()

    override fun onCreate() {}
    override fun onDestroy() {}

    override fun onDataSetChanged() {
        val todos = Store.all(ctx)
        val mes = Store.delMes(todos, Store.monthKey(System.currentTimeMillis()))
        val ing = Store.ingresos(mes)
        val gas = Store.gastos(mes)
        val out = mutableListOf<Pagina>()

        val (v, c) = Draw.porcionesIngreso(gas, ing)
        val (t1, t2) = Draw.textoIngreso(gas, ing)
        out.add(Pagina("Total del mes", v, c, t1, t2,
            "Restante " + Fmt.money(ing - gas), if (ing - gas < 0) Ui.ROJO else Ui.VERDE,
            "Gastado " + Fmt.money(gas)))

        for (f in Fuentes.lista(ctx)) {
            val disp = Fuentes.disponible(f, todos)
            if (f.esCredito) {
                val usado = Fuentes.usado(f, todos)
                val usadoPos = usado.coerceAtLeast(0.0)
                val vals: List<Float>
                val cols: List<Int>
                if (f.limite <= 0 || usadoPos >= f.limite) {
                    vals = listOf(1f); cols = listOf(Ui.ROJO)
                } else {
                    vals = listOf(usadoPos.toFloat(), (f.limite - usadoPos).toFloat()); cols = listOf(Ui.ROJO, f.color)
                }
                val pct = if (f.limite > 0) (disp / f.limite * 100).roundToInt() else 0
                out.add(Pagina(f.etiqueta(), vals, cols, "$pct%", "disponible",
                    "Disp. " + Fmt.money(disp), if (disp < 0) Ui.ROJO else Ui.VERDE,
                    if (usado < 0) "Saldo a favor " + Fmt.money(-usado) else "Usado " + Fmt.money(usado) + " de " + Fmt.money(f.limite)))
            } else {
                val entr = Fuentes.entradas(f, todos)
                val sal = entr - disp
                val (cv, cc) = Draw.porcionesIngreso(sal, entr)
                val pct = if (entr > 0) (disp / entr * 100).roundToInt() else 0
                out.add(Pagina(f.etiqueta(), cv, cc.map { if (it == Ui.VERDE) f.color else it },
                    if (entr > 0) "$pct%" else "—", "disponible",
                    "Disp. " + Fmt.money(disp), if (disp < 0) Ui.ROJO else Ui.VERDE,
                    "Salidas " + Fmt.money(sal)))
            }
        }
        paginas = out
    }

    override fun getCount() = paginas.size

    override fun getViewAt(position: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_item)
        val p = paginas.getOrNull(position) ?: return rv
        rv.setTextViewText(R.id.i_titulo, p.titulo)
        rv.setImageViewBitmap(R.id.i_chart, Draw.bitmapDona(p.valores, p.colores, p.centro1, p.centro2, 260))
        rv.setTextViewText(R.id.i_linea1, p.linea1)
        rv.setTextColor(R.id.i_linea1, p.color1)
        rv.setTextViewText(R.id.i_linea2, p.linea2)
        rv.setOnClickFillInIntent(R.id.i_root, Intent())
        return rv
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 1
    override fun getItemId(position: Int) = position.toLong()
    override fun hasStableIds() = true
}
