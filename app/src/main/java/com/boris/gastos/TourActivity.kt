package com.boris.gastos

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

/** Tour para nuevos usuarios: explica la app con ejemplos de muestra. */
class TourActivity : Activity() {

    companion object {
        private const val PREFS = "gastos"
        private const val KEY = "tourVisto"

        fun yaVisto(ctx: Context) =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

        fun marcarVisto(ctx: Context) =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }

    private var pagina = 0
    private val total = 9
    private lateinit var contenido: LinearLayout
    private lateinit var puntos: LinearLayout
    private lateinit var bAtras: Button
    private lateinit var bSiguiente: Button
    private lateinit var gestos: GestureDetector

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.ventana(this)

        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        raiz.setBackgroundColor(Ui.BG)
        raiz.setPadding(dp(20), dp(12), dp(20), dp(20))

        val saltar = texto("Saltar", 14f, Ui.SUB)
        saltar.gravity = Gravity.END
        saltar.setPadding(dp(8), dp(8), dp(8), dp(8))
        saltar.setOnClickListener { terminar(false) }
        raiz.addView(saltar, LinearLayout.LayoutParams(MATCH, WRAP))

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        contenido = LinearLayout(this)
        contenido.orientation = LinearLayout.VERTICAL
        contenido.gravity = Gravity.CENTER_HORIZONTAL
        scroll.addView(contenido)
        raiz.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        puntos = LinearLayout(this)
        puntos.orientation = LinearLayout.HORIZONTAL
        puntos.gravity = Gravity.CENTER
        val lpPts = LinearLayout.LayoutParams(MATCH, WRAP)
        lpPts.topMargin = dp(12); lpPts.bottomMargin = dp(12)
        raiz.addView(puntos, lpPts)

        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        bAtras = boton("Atrás", Ui.CARD)
        bAtras.setOnClickListener { if (pagina > 0) { pagina--; render() } }
        bSiguiente = boton("Siguiente", Ui.ACENTO)
        bSiguiente.setOnClickListener { if (pagina < total - 1) { pagina++; render() } else terminar(false) }
        val lp1 = LinearLayout.LayoutParams(0, dp(50), 1f); lp1.marginEnd = dp(6)
        val lp2 = LinearLayout.LayoutParams(0, dp(50), 1f); lp2.marginStart = dp(6)
        nav.addView(bAtras, lp1)
        nav.addView(bSiguiente, lp2)
        raiz.addView(nav)

        setContentView(raiz)

        gestos = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                val inicio = e1 ?: return false
                val dx = e2.x - inicio.x
                if (abs(dx) > dp(80) && abs(dx) > abs(e2.y - inicio.y)) {
                    if (dx < 0 && pagina < total - 1) { pagina++; render(); return true }
                    if (dx > 0 && pagina > 0) { pagina--; render(); return true }
                }
                return false
            }
        })
        render()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestos.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (pagina > 0) { pagina--; render() } else terminar(false)
    }

    private fun terminar(abrirCategorias: Boolean) {
        marcarVisto(this)
        if (abrirCategorias) startActivity(Intent(this, CategoriasActivity::class.java))
        finish()
    }

    // ---------- helpers ----------
    private fun dp(v: Int) = Ui.dp(this, v)

    private fun texto(s: String, size: Float = 15f, color: Int = Ui.TXT, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun boton(s: String, color: Int): Button {
        val b = Button(this)
        b.text = s
        b.isAllCaps = false
        b.textSize = 15f
        b.setTextColor(Ui.textoSobre(color))
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(12).toFloat()
        b.background = g
        return b
    }

    private fun fondo(color: Int, radio: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(radio).toFloat()
        return g
    }

    private fun circulo(color: Int): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(color)
        return g
    }

    private fun tarjeta(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.background = fondo(Ui.CARD, 16)
        l.setPadding(dp(16), dp(14), dp(16), dp(14))
        return l
    }

    private fun agregarDemo(v: View, alto: Int = WRAP) {
        val lp = LinearLayout.LayoutParams(MATCH, alto)
        lp.topMargin = dp(8); lp.bottomMargin = dp(18)
        contenido.addView(v, lp)
    }

    private fun titulo(emoji: String, s: String) {
        val e = texto(emoji, 40f)
        e.gravity = Gravity.CENTER
        contenido.addView(e, LinearLayout.LayoutParams(MATCH, WRAP))
        val t = texto(s, 22f, Ui.TXT, true)
        t.gravity = Gravity.CENTER
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(4); lp.bottomMargin = dp(10)
        contenido.addView(t, lp)
    }

    private fun parrafo(s: String) {
        val t = texto(s, 15f, Ui.SUB)
        t.setLineSpacing(0f, 1.2f)
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.bottomMargin = dp(8)
        contenido.addView(t, lp)
    }

    private fun pasos(vararg l: String) {
        l.forEachIndexed { i, s ->
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.setPadding(0, dp(5), 0, dp(5))
            val n = texto("${i + 1}", 13f, Ui.TXT, true)
            n.gravity = Gravity.CENTER
            n.background = circulo(Ui.ACENTO)
            val lpN = LinearLayout.LayoutParams(dp(24), dp(24))
            lpN.marginEnd = dp(12)
            f.addView(n, lpN)
            val t = texto(s, 14f, Ui.TXT)
            t.setLineSpacing(0f, 1.15f)
            f.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
            contenido.addView(f, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    private fun etiquetaDemo(): TextView {
        val t = texto("EJEMPLO", 10f, Ui.SUB, true)
        t.letterSpacing = 0.15f
        t.setPadding(0, 0, 0, dp(6))
        return t
    }

    private fun filaCategoria(nombre: String, color: Int, detalle: String): LinearLayout {
        val f = LinearLayout(this)
        f.orientation = LinearLayout.HORIZONTAL
        f.gravity = Gravity.CENTER_VERTICAL
        f.setPadding(0, dp(6), 0, dp(6))
        val p = View(this)
        p.background = circulo(color)
        val lpP = LinearLayout.LayoutParams(dp(14), dp(14)); lpP.marginEnd = dp(10)
        f.addView(p, lpP)
        f.addView(texto(nombre, 14f, Ui.TXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        f.addView(texto(detalle, 13f, Ui.SUB))
        return f
    }

    private fun campo(etiqueta: String, valor: String): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(0, dp(4), 0, dp(4))
        c.addView(texto(etiqueta, 11f, Ui.SUB))
        val v = texto(valor, 15f, Ui.TXT)
        v.background = fondo(Ui.PISTA, 8)
        v.setPadding(dp(10), dp(8), dp(10), dp(8))
        c.addView(v, LinearLayout.LayoutParams(MATCH, WRAP))
        return c
    }

    // ---------- páginas ----------
    private fun render() {
        contenido.removeAllViews()
        when (pagina) {
            0 -> paginaBienvenida()
            1 -> paginaIngresos()
            2 -> paginaGastos()
            3 -> paginaCategorias()
            4 -> paginaFuentes()
            5 -> paginaDeben()
            6 -> paginaGraficos()
            7 -> paginaPersonaliza()
            8 -> paginaWidget()
        }

        puntos.removeAllViews()
        for (i in 0 until total) {
            val d = View(this)
            d.background = circulo(if (i == pagina) Ui.ACENTO else Ui.PISTA)
            val lp = LinearLayout.LayoutParams(dp(if (i == pagina) 10 else 8), dp(if (i == pagina) 10 else 8))
            lp.marginStart = dp(4); lp.marginEnd = dp(4)
            puntos.addView(d, lp)
        }
        bAtras.visibility = if (pagina == 0) View.INVISIBLE else View.VISIBLE
        bSiguiente.text = if (pagina == total - 1) "Empezar" else "Siguiente"
    }

    private fun paginaBienvenida() {
        titulo("👋", "Bienvenido a Mis Gastos")
        val d = DonutView(this)
        val (v, c) = Draw.porcionesIngreso(350.0, 1000.0)
        d.valores = v; d.colores = c
        d.centro1 = "65%"; d.centro2 = "restante"
        agregarDemo(d, dp(170))
        parrafo("Registra lo que te entra y lo que gastas, y mira en todo momento cuánto te queda del mes.")
        parrafo("¿Prisa? Toca 🎤 y díselo: \"gasté 50 dólares en efectivo para comprar zapatos\", \"pagué 55 a la tarjeta negra\" o \"me pagaron\". Si le falta algo, te pregunta.")
        parrafo("En los próximos pasos te muestro cómo funciona con ejemplos. Desliza o toca Siguiente.")
    }

    private fun paginaIngresos() {
        titulo("💵", "Tus ingresos son el 100%")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        val f = LinearLayout(this)
        f.orientation = LinearLayout.HORIZONTAL
        f.gravity = Gravity.CENTER_VERTICAL
        val d = DonutView(this)
        val (v, c) = Draw.porcionesIngreso(350.0, 1000.0)
        d.valores = v; d.colores = c
        d.centro1 = "65%"; d.centro2 = "restante"
        f.addView(d, LinearLayout.LayoutParams(dp(110), dp(110)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(14), 0, 0, 0)
        col.addView(texto("Ingresos  $1,000.00", 14f, Ui.TXT, true))
        col.addView(texto("Gastado  $350.00", 14f, Ui.ROJO, true))
        col.addView(texto("Restante  $650.00", 14f, Ui.VERDE, true))
        f.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        t.addView(f)
        agregarDemo(t)
        pasos(
            "Toca \"+ Ingreso\" y pon lo que recibes: salario, quincena, un pago extra…",
            "Puedes agregar varios ingresos en el mes; se suman.",
            "Cada gasto se resta: el verde es lo que te queda y el rojo lo que ya gastaste.",
            "Lo que te sobra pasa solo al mes siguiente como \"Saldo del mes anterior\" (no lo vuelvas a registrar como ingreso). Si prefieres que te pregunte cada mes, cámbialo en ⚙ → Saldo del mes anterior."
        )
    }

    private fun paginaGastos() {
        titulo("🧾", "Registrar un gasto")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        t.addView(texto("Nuevo gasto", 17f, Ui.TXT, true))
        t.addView(campo("Monto", "12.50"))
        t.addView(campo("Categoría", "Comida  ▾"))
        t.addView(campo("Nota", "Almuerzo con el equipo"))
        t.addView(campo("Fecha", "09/12/2026"))
        agregarDemo(t)
        pasos(
            "Toca \"+ Gasto\", escribe el monto y escoge la categoría.",
            "🧮 El campo de monto es calculadora: escribe 12.50+8-2 y se guarda el resultado (18.50). Usa los botones + y − si tu teclado no los muestra.",
            "La nota es opcional, salvo en categorías que marques como \"nota obligatoria\".",
            "¿Te equivocaste? En Movimientos toca el gasto para editarlo o borrarlo."
        )
    }

    private fun paginaCategorias() {
        titulo("🏷️", "Crea tus categorías")
        parrafo("Las categorías son tuyas: ponles el nombre que quieras, con emojis incluidos, y el color que más te guste.")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        t.addView(filaCategoria("Comida 🍔", Categorias.PALETA[0], "↑ ↓"))
        t.addView(filaCategoria("Gym 🏋️", Categorias.PALETA[7], "↑ ↓"))
        t.addView(filaCategoria("Mascota 🐶", Categorias.PALETA[8], "↑ ↓"))
        t.addView(filaCategoria("Otros", Categorias.PALETA[11], "nota obligatoria"))
        agregarDemo(t)
        pasos(
            "En la pantalla principal toca ⚙ (arriba a la derecha) → \"Categorías\".",
            "Toca \"+ Nueva categoría\", escribe el nombre y escoge un color.",
            "Marca \"Nota obligatoria\" si quieres que siempre expliques ese gasto (ideal para \"Otros\").",
            "Toca una categoría para renombrarla o borrarla. Si la borras, eliges a cuál pasar sus gastos.",
            "Ponle una meta mensual (lo máximo que planeas gastar) y verás una barra de avance. Te avisa cuando llegas al 80% y si te pasas.",
            "Con las flechas ↑ ↓ ordenas cómo aparecen al registrar un gasto."
        )
        val b = boton("Crear mis categorías ahora", Ui.ACENTO)
        b.setOnClickListener { terminar(true) }
        val lp = LinearLayout.LayoutParams(MATCH, dp(48))
        lp.topMargin = dp(14)
        contenido.addView(b, lp)
    }

    private fun barraUso(frac: Float, color: Int): LinearLayout {
        val b = LinearLayout(this)
        b.orientation = LinearLayout.HORIZONTAL
        b.background = fondo(Ui.PISTA, 3)
        val lleno = View(this)
        lleno.background = fondo(color, 3)
        b.addView(lleno, LinearLayout.LayoutParams(0, dp(6), frac))
        b.addView(View(this), LinearLayout.LayoutParams(0, dp(6), 1f - frac))
        return b
    }

    private fun filaFuenteDemo(t: LinearLayout, nombre: String, color: Int, detalle: String, disp: String, frac: Float?, detColor: Int = Ui.SUB) {
        val f = LinearLayout(this)
        f.orientation = LinearLayout.HORIZONTAL
        f.gravity = Gravity.CENTER_VERTICAL
        f.setPadding(0, dp(8), 0, dp(2))
        val p = View(this)
        p.background = circulo(color)
        val lpP = LinearLayout.LayoutParams(dp(12), dp(12)); lpP.marginEnd = dp(10)
        f.addView(p, lpP)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(texto(nombre, 14f, Ui.TXT, true))
        col.addView(texto(detalle, 12f, detColor))
        f.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        f.addView(texto(disp, 15f, Ui.VERDE, true))
        t.addView(f)
        if (frac != null) {
            val lp = LinearLayout.LayoutParams(MATCH, dp(6)); lp.topMargin = dp(6); lp.bottomMargin = dp(4)
            t.addView(barraUso(frac, color), lp)
        }
    }

    private fun paginaFuentes() {
        titulo("💳", "Efectivo y tarjetas")
        parrafo("Cada gasto sale de una fuente: tu efectivo o débito, o alguna de tus tarjetas de crédito. Así sabes cuánto te queda en cada una sin perder el total.")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        t.addView(texto("Mis fuentes · disponible", 15f, Ui.TXT, true))
        filaFuenteDemo(t, "Efectivo / Débito", Ui.ACENTO, "Efectivo / cuenta", "$420.00", null)
        filaFuenteDemo(t, "Visa Oro · Banco A", Categorias.PALETA[2], "Usado $180.00 de $500.00", "$320.00", 0.36f)
        filaFuenteDemo(t, "Mastercard · Banco B", Categorias.PALETA[6], "Saldo a favor $25.00 · tope $300.00", "$325.00", 0f, Ui.VERDE)
        agregarDemo(t)
        pasos(
            "Toca ⚙ → \"Fuentes y tarjetas\" y agrega tus tarjetas: nombre, banco, color, tu tope y apodos para la voz (ej. \"la negra\").",
            "El tope lo decides tú, no tiene que ser el límite del banco. Úsalo para ponerte un máximo de gasto.",
            "Al registrar un gasto, eliges con qué pagaste. El ingreso eliges a qué cuenta entra.",
            "Con \"⇄ Transferir\" (en la pantalla principal o su widget) mueves dinero entre tus cuentas y tarjetas (ej. efectivo → Visa, o Visa → Mastercard). Baja de una y sube en la otra, y no cuenta como gasto. Si pagas de más una tarjeta, verás saldo a favor.",
            "Toca una fuente en la pantalla principal para ver solo sus gráficos y movimientos."
        )
    }

    private fun paginaDeben() {
        titulo("🤝", "Por cobrar y cuentas divididas")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        t.addView(texto("Cena con amigos · $100.00 · Visa", 14f, Ui.TXT, true))
        t.addView(texto("Partes iguales entre 4 (tú incluido)", 12f, Ui.SUB))
        filaFuenteDemo(t, "Tú (tu gasto)", Categorias.PALETA[0], "Comida", "$25.00", null)
        filaFuenteDemo(t, "Ana", 0xFFFFA726.toInt(), "Te debe", "$25.00", null)
        filaFuenteDemo(t, "Luis", 0xFFFFA726.toInt(), "Abonó $10 · te debe", "$15.00", null)
        filaFuenteDemo(t, "Sofi", 0xFFFFA726.toInt(), "Pagado ✓ (archivado)", "$0.00", null, Ui.VERDE)
        agregarDemo(t)
        pasos(
            "Al registrar un gasto, marca \"Dividir cuenta con otros\".",
            "Elige partes iguales (entre cuántos y si te incluyes) o montos por persona. Si la suma no cuadra con el total, te avisa.",
            "En cada monto puedes sumar platos (ej. 8.50+3) y marcar \"Agregar propina 10%\".",
            "Tu parte queda como tu gasto; lo de los demás pasa solo a \"Por cobrar\". Al guardar puedes mandar el detalle a todos por WhatsApp.",
            "En Por cobrar ves cada cobro como una tarjeta (ej. \"Cena\" o \"TV para papá\") con lo que falta y los abonos de cada persona. Pestaña \"Por persona\" para ver cuánto te debe alguien en total.",
            "\"+ Cobro a varios\": cobrarle a varias personas algo que no es gasto tuyo (rifa, ventas, cooperacha).",
            "Pestaña \"De amigos\": cuando pagó otra persona, reparte la cuenta y manda el mensaje por ella. No toca tu dinero.",
            "Toca \"Abonar\" cuando te paguen: entra como ingreso a tu efectivo. Al completar, archívalo con el check y se va al final.",
            "\"Editar\" cambia el nombre del cobro; toca a una persona para cambiar su monto. \"Borrar este cobro\" lo quita sin tocar tu dinero.",
            "🔔 Ponle a cada persona su número de WhatsApp (en \"Por persona\", mantén presionado su nombre). Cada domingo te aviso quién te debe: marcas a quiénes y se abren sus chats uno tras otro con el mensaje listo."
        )
    }

    private fun paginaGraficos() {
        titulo("📊", "Mira en qué se va tu dinero")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        val d = DonutView(this)
        d.valores = listOf(140f, 90f, 70f, 50f)
        d.colores = listOf(Categorias.PALETA[0], Categorias.PALETA[2], Categorias.PALETA[4], Categorias.PALETA[11])
        d.centro1 = "$350.00"; d.centro2 = "gastado"
        t.addView(d, LinearLayout.LayoutParams(MATCH, dp(130)))
        val b = BarView(this)
        b.valores = listOf(20f, 45f, 45f, 90f, 130f, 150f, 210f, 230f, 290f, 350f)
        b.etiquetas = (1..10).map { it.toString() }
        b.linea = 1000f
        b.resaltar = 9
        val lpB = LinearLayout.LayoutParams(MATCH, dp(110)); lpB.topMargin = dp(10)
        t.addView(b, lpB)
        agregarDemo(t)
        pasos(
            "Gráfico por categoría: cuánto y qué % se lleva cada una.",
            "Día a día: cuánto llevas acumulado frente a tus ingresos (línea verde). Si una barra pasa la línea, se pone roja.",
            "Últimos 6 meses para comparar. Cambia de mes con ‹ › arriba; toca el nombre del mes para volver al actual."
        )
    }

    private fun paginaPersonaliza() {
        titulo("🎨", "Personalización")
        val t = tarjeta()
        t.addView(etiquetaDemo())
        for ((n, col) in listOf("Oscuro" to 0xFF101418.toInt(), "Claro" to 0xFFF3F5F7.toInt(), "Rosa pastel 🌸" to 0xFFFFF4F7.toInt())) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            f.setPadding(0, dp(6), 0, dp(6))
            val p = View(this)
            val g = android.graphics.drawable.GradientDrawable(); g.shape = android.graphics.drawable.GradientDrawable.OVAL
            g.setColor(col); g.setStroke(dp(1), 0xFF9AA4AE.toInt())
            p.background = g
            val lp = LinearLayout.LayoutParams(dp(22), dp(22)); lp.marginEnd = dp(12)
            f.addView(p, lp)
            f.addView(texto(n, 14f, Ui.TXT, true))
            t.addView(f)
        }
        agregarDemo(t)
        pasos(
            "En ⚙ Configuración → Tema eliges Oscuro, Claro, Automático (claro de día, oscuro de noche) o Rosa pastel.",
            "En ⚙ → Tu nombre cambias cómo te saluda la app y cómo sales en los mensajes de cuentas.",
            "🧪 Arriba, el interruptor Real | Práctica: Práctica entra con una copia de tu cuenta real para simular. Al volver a Real se borra y tus datos quedan intactos.",
            "En ⚙ → Respaldo guardas tus datos en el teléfono, a mano o automático, para no perderlos.",
            "Cada domingo te llega el resumen de tu semana (cuánto gastaste y en qué) y el aviso de cobros pendientes. Lo apagas en ⚙ → Avisos de los domingos.",
            "Pagos automáticos (internet, luz, seguros…): te avisa el día que toca y con un toque se descuenta de su fuente."
        )
    }

    private fun paginaWidget() {
        titulo("📱", "Usa los widgets")
        val w = LinearLayout(this)
        w.orientation = LinearLayout.VERTICAL
        w.background = fondo(0xE6101418.toInt(), 20)
        w.setPadding(dp(10), dp(8), dp(10), dp(10))
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        cab.addView(texto("‹", 20f, Ui.TXT, true))
        val tit = LinearLayout(this)
        tit.orientation = LinearLayout.VERTICAL
        val m = texto("Visa Oro · Banco A", 11f, Categorias.PALETA[2], true)
        m.gravity = Gravity.CENTER
        tit.addView(m, LinearLayout.LayoutParams(MATCH, WRAP))
        val pts = texto("○ ● ○", 7f, Ui.SUB)
        pts.gravity = Gravity.CENTER
        tit.addView(pts, LinearLayout.LayoutParams(MATCH, WRAP))
        cab.addView(tit, LinearLayout.LayoutParams(0, WRAP, 1f))
        cab.addView(texto("›", 20f, Ui.TXT, true))
        w.addView(cab, LinearLayout.LayoutParams(MATCH, WRAP))
        val fr = FrameLayout(this)
        val img = ImageView(this)
        img.setImageBitmap(Draw.bitmapDona(listOf(180f, 320f), listOf(Ui.ROJO, Categorias.PALETA[2]), "$320.00", "disponible", 300))
        img.scaleType = ImageView.ScaleType.FIT_CENTER
        fr.addView(img, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(120)))
        for ((txt, col, grav) in listOf(
            Triple("+", 0xFF2E7D32.toInt(), Gravity.BOTTOM or Gravity.START),
            Triple("−", 0xFFC62828.toInt(), Gravity.BOTTOM or Gravity.END)
        )) {
            val b = texto(txt, 20f, Ui.TXT, true)
            b.gravity = Gravity.CENTER
            b.background = circulo(col)
            val lp = FrameLayout.LayoutParams(dp(32), dp(32))
            lp.gravity = grav
            fr.addView(b, lp)
        }
        w.addView(fr)
        val r = texto("Usado $180.00 de $500.00", 10f, Ui.SUB)
        r.gravity = Gravity.CENTER
        w.addView(r, LinearLayout.LayoutParams(MATCH, WRAP))

        val cont = LinearLayout(this)
        cont.gravity = Gravity.CENTER
        cont.addView(w, LinearLayout.LayoutParams(dp(170), WRAP))
        agregarDemo(cont)
        pasos(
            "Mantén presionado un espacio vacío de tu pantalla de inicio y entra a \"Widgets\" → \"Mis Gastos\". Hay 3:",
            "💳 \"Mis Gastos\" (2×2): dos páginas que cambias con ‹ ›: el total disponible de tus cuentas de débito y efectivo, y el total de tus tarjetas de crédito. Abajo: + ingreso, ⇄ transferencia, 🎙 voz y − gasto.",
            "🎯 \"Mis Gastos · Metas\" (4×1): hasta 4 categorías con lo que te queda de su meta dentro del aro. El color avisa: normal vas bien, naranja ya vas en 80%, rojo te pasaste. Escoge cuáles salen en ⚙ → Categorías y metas.",
            "➕ ➖ ⇄ 🎙 Widgets de un botón (1×1): Ingreso, Gasto, Transferencia y Asistente. Un toque y registras sin abrir la app.",
            "🎛 \"Mis Gastos · Panel\" (4×1): los cuatro botones juntos en un solo widget, como un panel de control.",
            "Toca cualquier gráfico de un widget para abrir la app completa.",
            "Pagos automáticos (en ⚙): Netflix, internet, cuotas… El día que toca te llega una notificación; toca \"Ya se pagó\" y se descuenta solo de su fuente."
        )
        parrafo("Puedes volver a ver esta guía cuando quieras en ⚙ Configuración.")
    }
}
