package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private var mes = Store.monthKey(System.currentTimeMillis())
    private lateinit var root: LinearLayout

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Categorias.lista(this) // primera vez: prepara categorías y migra datos viejos
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val p = dp(16)
        root.setPadding(p, p, p, dp(32))
        scroll.addView(root)
        setContentView(scroll)
        if (!TourActivity.yaVisto(this)) startActivity(android.content.Intent(this, TourActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    // ---------- helpers ----------
    private fun dp(v: Int) = Ui.dp(this, v)

    private fun texto(s: String, size: Float = 14f, color: Int = Ui.TXT, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun tarjeta(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Ui.CARD)
        bg.cornerRadius = dp(16).toFloat()
        l.background = bg
        val p = dp(16)
        l.setPadding(p, p, p, p)
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(12)
        l.layoutParams = lp
        return l
    }

    private fun boton(s: String, color: Int): Button {
        val b = Button(this)
        b.text = s
        b.setTextColor(Ui.TXT)
        b.isAllCaps = false
        b.textSize = 15f
        val bg = GradientDrawable()
        bg.setColor(color)
        bg.cornerRadius = dp(12).toFloat()
        b.background = bg
        return b
    }

    private fun peso(w: Float = 1f) = LinearLayout.LayoutParams(0, WRAP, w)

    // ---------- pantalla ----------
    private fun render() {
        root.removeAllViews()
        val todos = Store.all(this)
        val delMes = Store.delMes(todos, mes)
        val ingreso = Store.ingresos(delMes)
        val gastado = Store.gastos(delMes)
        val restante = ingreso - gastado

        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        cab.addView(texto("Mis Gastos", 24f, Ui.TXT, true), peso())
        val bCat = boton("Categorías", Ui.CARD)
        bCat.textSize = 13f
        bCat.setOnClickListener { startActivity(android.content.Intent(this, CategoriasActivity::class.java)) }
        cab.addView(bCat, LinearLayout.LayoutParams(WRAP, dp(40)))
        val bAyuda = boton("?", Ui.CARD)
        bAyuda.textSize = 16f
        bAyuda.setOnClickListener { startActivity(android.content.Intent(this, TourActivity::class.java)) }
        val lpAy = LinearLayout.LayoutParams(dp(40), dp(40)); lpAy.marginStart = dp(8)
        cab.addView(bAyuda, lpAy)
        root.addView(cab)

        // Selector de mes
        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        val lpFila = LinearLayout.LayoutParams(MATCH, WRAP)
        lpFila.topMargin = dp(8)
        fila.layoutParams = lpFila
        val prev = boton("‹", Ui.CARD)
        prev.textSize = 22f
        prev.setOnClickListener { mes -= 1; render() }
        val next = boton("›", Ui.CARD)
        next.textSize = 22f
        next.setOnClickListener { mes += 1; render() }
        val titulo = texto(Fmt.mes(mes), 18f, Ui.TXT, true)
        titulo.gravity = Gravity.CENTER
        titulo.setOnClickListener { mes = Store.monthKey(System.currentTimeMillis()); render() }
        fila.addView(prev, LinearLayout.LayoutParams(dp(52), dp(44)))
        fila.addView(titulo, peso())
        fila.addView(next, LinearLayout.LayoutParams(dp(52), dp(44)))
        root.addView(fila)

        // Resumen
        val res = tarjeta()
        val resFila = LinearLayout(this)
        resFila.orientation = LinearLayout.HORIZONTAL
        resFila.gravity = Gravity.CENTER_VERTICAL
        val dona = DonutView(this)
        val (v, c) = Draw.porcionesIngreso(gastado, ingreso)
        dona.valores = v; dona.colores = c
        val (t1, t2) = Draw.textoIngreso(gastado, ingreso)
        dona.centro1 = t1; dona.centro2 = t2
        resFila.addView(dona, LinearLayout.LayoutParams(dp(130), dp(130)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), 0, 0, 0)
        col.addView(texto("Ingresos", 12f, Ui.SUB))
        col.addView(texto(Fmt.money(ingreso), 18f, Ui.TXT, true))
        col.addView(texto("Gastado", 12f, Ui.SUB))
        col.addView(texto(Fmt.money(gastado), 18f, Ui.ROJO, true))
        col.addView(texto("Restante", 12f, Ui.SUB))
        col.addView(texto(Fmt.money(restante), 18f, if (restante < 0) Ui.ROJO else Ui.VERDE, true))
        resFila.addView(col, peso())
        res.addView(resFila)
        root.addView(res)

        // Botones
        val bots = LinearLayout(this)
        bots.orientation = LinearLayout.HORIZONTAL
        val lpB = LinearLayout.LayoutParams(MATCH, WRAP)
        lpB.topMargin = dp(12)
        bots.layoutParams = lpB
        val bIng = boton("+ Ingreso", 0xFF2E7D32.toInt())
        bIng.setOnClickListener { Dialogos.agregar(this, "ingreso", mes) { if (it) render() } }
        val bGas = boton("+ Gasto", 0xFFC62828.toInt())
        bGas.setOnClickListener { Dialogos.agregar(this, "gasto", mes) { if (it) render() } }
        val lp1 = LinearLayout.LayoutParams(0, dp(50), 1f); lp1.marginEnd = dp(6)
        val lp2 = LinearLayout.LayoutParams(0, dp(50), 1f); lp2.marginStart = dp(6)
        bots.addView(bIng, lp1)
        bots.addView(bGas, lp2)
        root.addView(bots)

        // Por categoría
        val cat = tarjeta()
        cat.addView(texto("Gastos por categoría", 16f, Ui.TXT, true))
        val gastosMes = delMes.filter { it.tipo == "gasto" }
        if (gastosMes.isEmpty()) {
            cat.addView(texto("Sin gastos este mes", 13f, Ui.SUB))
        } else {
            val porCat = gastosMes.groupBy { it.categoria }
                .map { (n, l) -> Pair(n, l.sumOf { it.monto }) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
            val dc = DonutView(this)
            dc.valores = porCat.map { it.second.toFloat() }
            dc.colores = porCat.map { Categorias.color(this, it.first) }
            dc.centro1 = Fmt.money(gastado)
            dc.centro2 = "gastado"
            val lpDc = LinearLayout.LayoutParams(MATCH, dp(170))
            lpDc.topMargin = dp(12); lpDc.bottomMargin = dp(8)
            cat.addView(dc, lpDc)
            for ((nombre, monto) in porCat) {
                val f = LinearLayout(this)
                f.orientation = LinearLayout.HORIZONTAL
                f.gravity = Gravity.CENTER_VERTICAL
                f.setPadding(0, dp(5), 0, dp(5))
                val punto = View(this)
                val pb = GradientDrawable()
                pb.shape = GradientDrawable.OVAL
                pb.setColor(Categorias.color(this, nombre))
                punto.background = pb
                val lpP = LinearLayout.LayoutParams(dp(12), dp(12)); lpP.marginEnd = dp(10)
                f.addView(punto, lpP)
                f.addView(texto(nombre, 14f), peso())
                val pct = (monto / gastado * 100).roundToInt()
                f.addView(texto("${Fmt.money(monto)}  ·  $pct%", 13f, Ui.SUB))
                cat.addView(f)
            }
        }
        root.addView(cat)

        // Acumulado por día del mes
        val dia = tarjeta()
        dia.addView(texto("Cómo voy gastando en el mes", 16f, Ui.TXT, true))
        dia.addView(texto("Gasto acumulado por día · línea verde = ingresos", 12f, Ui.SUB))
        val cal = Calendar.getInstance()
        cal.set(mes / 12, mes % 12, 1)
        val dias = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val hoy = Calendar.getInstance()
        val esActual = mes == Store.monthKey(hoy.timeInMillis)
        val porDia = DoubleArray(dias)
        for (g in gastosMes) {
            val cg = Calendar.getInstance(); cg.timeInMillis = g.fecha
            porDia[cg.get(Calendar.DAY_OF_MONTH) - 1] += g.monto
        }
        val acum = ArrayList<Float>()
        var suma = 0.0
        for (i in 0 until dias) {
            suma += porDia[i]
            acum.add(if (esActual && i + 1 > hoy.get(Calendar.DAY_OF_MONTH)) 0f else suma.toFloat())
        }
        val bd = BarView(this)
        bd.valores = acum
        bd.etiquetas = (1..dias).map { it.toString() }
        if (ingreso > 0) bd.linea = ingreso.toFloat()
        if (esActual) bd.resaltar = hoy.get(Calendar.DAY_OF_MONTH) - 1
        val lpBd = LinearLayout.LayoutParams(MATCH, dp(170)); lpBd.topMargin = dp(10)
        dia.addView(bd, lpBd)
        root.addView(dia)

        // Últimos 6 meses
        val seis = tarjeta()
        seis.addView(texto("Últimos 6 meses", 16f, Ui.TXT, true))
        val claves = (mes - 5..mes).toList()
        val b6 = BarView(this)
        b6.valores = claves.map { k -> Store.gastos(Store.delMes(todos, k)).toFloat() }
        b6.etiquetas = claves.map { Fmt.mesCorto(it) }
        b6.resaltar = 5
        b6.mostrarValores = true
        val lp6 = LinearLayout.LayoutParams(MATCH, dp(150)); lp6.topMargin = dp(10)
        seis.addView(b6, lp6)
        root.addView(seis)

        // Movimientos
        val mov = tarjeta()
        mov.addView(texto("Movimientos", 16f, Ui.TXT, true))
        mov.addView(texto("Toca un gasto o ingreso para editarlo o borrarlo", 12f, Ui.SUB))
        val df = SimpleDateFormat("dd/MM", Locale.US)
        val lista = delMes.sortedByDescending { it.fecha }
        if (lista.isEmpty()) mov.addView(texto("Nada registrado todavía", 13f, Ui.SUB))
        for (m in lista) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            f.setPadding(0, dp(10), 0, dp(10))
            val izq = LinearLayout(this)
            izq.orientation = LinearLayout.VERTICAL
            val esGasto = m.tipo == "gasto"
            izq.addView(texto(if (esGasto) m.categoria else "Ingreso", 14f, Ui.TXT, true))
            val sub = df.format(java.util.Date(m.fecha)) + if (m.nota.isNotEmpty()) " · ${m.nota}" else ""
            izq.addView(texto(sub, 12f, Ui.SUB))
            f.addView(izq, peso())
            f.addView(texto((if (esGasto) "-" else "+") + Fmt.money(m.monto), 15f, if (esGasto) Ui.ROJO else Ui.VERDE, true))
            f.setOnClickListener {
                Dialogos.agregar(this, m.tipo, mes, m) { if (it) render() }
            }
            f.setOnLongClickListener {
                AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("¿Borrar movimiento?")
                    .setMessage((if (esGasto) m.categoria else "Ingreso") + " · " + Fmt.money(m.monto))
                    .setPositiveButton("Borrar") { _, _ -> Store.delete(this, m.id); render() }
                    .setNegativeButton("Cancelar", null)
                    .show()
                true
            }
            mov.addView(f)
        }
        root.addView(mov)
    }
}
