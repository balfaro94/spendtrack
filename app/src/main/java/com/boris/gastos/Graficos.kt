package com.boris.gastos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min
import kotlin.math.roundToInt

class Paleta(
    val bg: Int, val card: Int, val txt: Int, val sub: Int, val pista: Int, val acento: Int,
    val campo: Int, val borde: Int, val verde: Int, val rojo: Int, val claro: Boolean
)

object Ui {
    val OSCURO = Paleta(0xFF101418.toInt(), 0xFF1B2128.toInt(), 0xFFFFFFFF.toInt(), 0xFF9AA4AE.toInt(), 0xFF2C343C.toInt(),
        0xFF26A69A.toInt(), 0xFF222A31.toInt(), 0xFF56626D.toInt(), 0xFF4CAF50.toInt(), 0xFFEF5350.toInt(), false)
    val CLARO = Paleta(0xFFF3F5F7.toInt(), 0xFFFFFFFF.toInt(), 0xFF15191D.toInt(), 0xFF5F6B76.toInt(), 0xFFE2E7EB.toInt(),
        0xFF00897B.toInt(), 0xFFF0F3F5.toInt(), 0xFFC5CDD3.toInt(), 0xFF2E7D32.toInt(), 0xFFD32F2F.toInt(), true)
    val ROSA = Paleta(0xFFFFF4F7.toInt(), 0xFFFFFFFF.toInt(), 0xFF4A2B38.toInt(), 0xFF9C7183.toInt(), 0xFFF9DDE7.toInt(),
        0xFFEC6A9C.toInt(), 0xFFFFF0F5.toInt(), 0xFFF2BCD0.toInt(), 0xFF66BB6A.toInt(), 0xFFE57373.toInt(), true)

    var paleta: Paleta = OSCURO

    val BG: Int get() = paleta.bg
    val CARD: Int get() = paleta.card
    val TXT: Int get() = paleta.txt
    val SUB: Int get() = paleta.sub
    val VERDE: Int get() = paleta.verde
    val ROJO: Int get() = paleta.rojo
    val ACENTO: Int get() = paleta.acento
    val PISTA: Int get() = paleta.pista
    val CAMPO: Int get() = paleta.campo
    val BORDE: Int get() = paleta.borde
    val BARRA = 0xFFFF8A65.toInt()
    const val BLANCO = 0xFFFFFFFF.toInt()

    /** Estilo de los cuadros de diálogo según el tema. */
    val temaDialogo: Int get() = if (paleta.claro) android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
        else android.R.style.Theme_DeviceDefault_Dialog_Alert

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    /** "oscuro", "claro", "auto" (claro de 6 a. m. a 6 p. m.) o "rosa". */
    fun temaGuardado(c: Context) = c.getSharedPreferences("gastos", Context.MODE_PRIVATE).getString("tema", "oscuro") ?: "oscuro"

    fun elegir(c: Context): Paleta = when (temaGuardado(c)) {
        "claro" -> CLARO
        "rosa" -> ROSA
        "auto" -> {
            val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            if (h in 6..17) CLARO else OSCURO
        }
        else -> OSCURO
    }

    fun aplicar(c: Context) { paleta = elegir(c) }

    /** Aplica el tema y pinta las barras del sistema (iconos oscuros si el tema es claro). */
    @Suppress("DEPRECATION")
    fun ventana(a: android.app.Activity) {
        aplicar(a)
        a.window.statusBarColor = BG
        a.window.navigationBarColor = BG
        var f = a.window.decorView.systemUiVisibility
        f = if (paleta.claro) f or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        else f and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        a.window.decorView.systemUiVisibility = f
    }

    /** Texto legible sobre un fondo: blanco sobre colores fuertes, el del tema sobre tarjetas. */
    fun textoSobre(fondo: Int): Int = if (fondo == CARD || fondo == PISTA || fondo == BG || fondo == CAMPO) TXT else BLANCO

    /** Los widgets siempre son oscuros: dibuja con la paleta oscura. */
    inline fun <T> enOscuro(bloque: () -> T): T {
        val antes = paleta
        paleta = OSCURO
        try { return bloque() } finally { paleta = antes }
    }
}

object Draw {
    fun donut(c: Canvas, rect: RectF, valores: List<Float>, colores: List<Int>, grosor: Float, fondo: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = grosor
        val r = RectF(rect.left + grosor / 2, rect.top + grosor / 2, rect.right - grosor / 2, rect.bottom - grosor / 2)
        p.color = fondo
        c.drawArc(r, 0f, 360f, false, p)
        val total = valores.sum()
        if (total <= 0f) return
        var inicio = -90f
        for (i in valores.indices) {
            val barrido = valores[i] / total * 360f
            p.color = colores[i]
            c.drawArc(r, inicio, barrido, false, p)
            inicio += barrido
        }
    }

    fun centro(c: Canvas, cx: Float, cy: Float, s: Float, t1: String, t2: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textAlign = Paint.Align.CENTER
        p.color = Ui.TXT
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = when {
            t1.length > 8 -> s * 0.095f
            t1.length > 5 -> s * 0.13f
            else -> s * 0.2f
        }
        // que el texto quepa dentro del aro
        val maxAncho = s * 0.62f
        val ancho = p.measureText(t1)
        if (ancho > maxAncho) p.textSize = p.textSize * maxAncho / ancho
        c.drawText(t1, cx, cy + p.textSize * 0.35f - (if (t2.isEmpty()) 0f else 0f), p)
        if (t2.isEmpty()) return
        p.typeface = Typeface.DEFAULT
        p.color = Ui.SUB
        p.textSize = s * 0.085f
        c.drawText(t2, cx, cy + s * 0.18f, p)
    }

    /** Ingreso = 100%. Devuelve porciones gastado (rojo) / restante (verde). */
    fun porcionesIngreso(gastado: Double, ingreso: Double): Pair<List<Float>, List<Int>> = when {
        ingreso <= 0 -> if (gastado > 0) Pair(listOf(1f), listOf(Ui.ROJO)) else Pair(emptyList(), emptyList())
        gastado >= ingreso -> Pair(listOf(1f), listOf(Ui.ROJO))
        else -> Pair(listOf(gastado.toFloat(), (ingreso - gastado).toFloat()), listOf(Ui.ROJO, Ui.VERDE))
    }

    fun textoIngreso(gastado: Double, ingreso: Double): Pair<String, String> =
        if (ingreso <= 0) Pair("—", "sin ingresos")
        else Pair("${((ingreso - gastado) / ingreso * 100).roundToInt()}%", "restante")

    fun bitmapDona(valores: List<Float>, colores: List<Int>, t1: String, t2: String, size: Int, grosor: Float = 0.15f): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        donut(c, RectF(0f, 0f, size.toFloat(), size.toFloat()), valores, colores, size * grosor, Ui.PISTA)
        centro(c, size / 2f, size / 2f, size.toFloat(), t1, t2)
        return bmp
    }

    fun widgetBitmap(gastado: Double, ingreso: Double, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val (v, col) = porcionesIngreso(gastado, ingreso)
        donut(c, RectF(0f, 0f, size.toFloat(), size.toFloat()), v, col, size * 0.15f, Ui.PISTA)
        val (t1, t2) = textoIngreso(gastado, ingreso)
        centro(c, size / 2f, size / 2f, size.toFloat(), t1, t2)
        return bmp
    }
}

class DonutView(c: Context) : View(c) {
    var valores: List<Float> = emptyList()
    var colores: List<Int> = emptyList()
    var centro1 = ""
    var centro2 = ""

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = min(width, height).toFloat()
        val l = (width - s) / 2f
        val t = (height - s) / 2f
        Draw.donut(canvas, RectF(l, t, l + s, t + s), valores, colores, s * 0.15f, Ui.PISTA)
        Draw.centro(canvas, width / 2f, height / 2f, s, centro1, centro2)
    }
}

class BarView(c: Context) : View(c) {
    var valores: List<Float> = emptyList()
    var etiquetas: List<String> = emptyList()
    var linea: Float? = null
    var resaltar = -1
    var mostrarValores = false
    var color = Ui.BARRA

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (valores.isEmpty()) return
        val d = resources.displayMetrics.density
        val abajo = 18 * d
        val arriba = if (mostrarValores) 16 * d else 6 * d
        val h = height - abajo - arriba
        val w = width.toFloat()
        var max = valores.maxOrNull() ?: 0f
        linea?.let { if (it > max) max = it }
        if (max <= 0f) max = 1f
        val n = valores.size
        val slot = w / n
        val ancho = slot * 0.7f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG)
        tp.textAlign = Paint.Align.CENTER
        tp.textSize = 10 * d

        for (i in valores.indices) {
            val v = valores[i]
            val x = i * slot + (slot - ancho) / 2
            if (v > 0f) {
                val bh = v / max * h
                val lim = linea
                p.color = when {
                    lim != null && v > lim -> Ui.ROJO
                    i == resaltar -> Ui.ACENTO
                    else -> color
                }
                canvas.drawRoundRect(RectF(x, arriba + h - bh, x + ancho, arriba + h), 3 * d, 3 * d, p)
                if (mostrarValores) {
                    tp.color = Ui.TXT
                    canvas.drawText(Fmt.corto(v.toDouble()), x + ancho / 2, arriba + h - bh - 4 * d, tp)
                }
            }
            if (i < etiquetas.size && (n <= 12 || i == 0 || (i + 1) % 5 == 0)) {
                tp.color = if (i == resaltar) Ui.TXT else Ui.SUB
                canvas.drawText(etiquetas[i], i * slot + slot / 2, height - 4 * d, tp)
            }
        }

        linea?.let {
            val y = arriba + h - it / max * h
            p.color = Ui.VERDE
            p.strokeWidth = 2 * d
            p.style = Paint.Style.STROKE
            p.pathEffect = DashPathEffect(floatArrayOf(8 * d, 6 * d), 0f)
            canvas.drawLine(0f, y, w, y, p)
        }
    }
}
