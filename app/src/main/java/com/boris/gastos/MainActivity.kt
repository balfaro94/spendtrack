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
    private val NARANJA = 0xFFFFA726.toInt()
    private val POR_COBRAR = "Pagado por otros 🤝"
    private var filtro: String? = null   // id de fuente para filtrar gráficos y movimientos
    private lateinit var root: LinearLayout
    private lateinit var scroll: ScrollView
    // vistas que señala la guía
    private var gConf: View? = null; private var gMes: View? = null; private var gResumen: View? = null
    private var gTransfer: View? = null
    private var gModo: View? = null
    private var gIngreso: View? = null; private var gGasto: View? = null; private var gVoz: View? = null
    private var gFuentes: View? = null; private var gAgregarFuente: View? = null; private var gCobrar: View? = null
    private var gCat: View? = null; private var gMov: View? = null
    private var guiaActiva = false

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Licencia.activada(this)) {
            startActivity(android.content.Intent(this, ActivacionActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            finish(); return
        }
        if (savedInstanceState == null) { Modo.practica = false; Modo.reiniciarPractica(this) }   // siempre arranca en la cuenta real
        Categorias.lista(this) // primera vez: prepara categorías y migra datos viejos
        Ui.ventana(this)
        scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        val p = dp(16)
        root.setPadding(p, p, p, dp(32))
        scroll.addView(root)
        setContentView(scroll)
        PagosAuto.crearCanal(this)
        PagosAuto.programar(this)

    }

    override fun onPause() {
        super.onPause()
        Respaldo.auto(this)   // si el respaldo automático está activo, guarda la copia al salir
    }

    override fun onResume() {
        super.onResume()
        alVolver()
    }

    private var mesHoy = Store.monthKey(System.currentTimeMillis())

    private fun alVolver() {
        if (Ui.elegir(this) !== Ui.paleta) { recreate(); return }   // cambió el tema (o la hora en modo automático)
        val hoy = Store.monthKey(System.currentTimeMillis())
        if (hoy != mesHoy) { if (mes == mesHoy) mes = hoy; mesHoy = hoy }   // ej. llegó el 1 de enero con la app abierta
        render()
        if (!guiaActiva && ofrecerRestaurar()) return
        if (!guiaActiva && preguntarArrastre()) return
        if (!guiaActiva && pedirNombreSiFalta()) return
        val pide = getSharedPreferences("gastos", MODE_PRIVATE).getBoolean("verGuia", false)
        if (!guiaActiva && (!TourActivity.yaVisto(this) || pide)) {
            getSharedPreferences("gastos", MODE_PRIVATE).edit().putBoolean("verGuia", false).apply()
            root.post { mostrarGuia() }
        }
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
        b.setTextColor(Ui.textoSobre(color))
        b.isAllCaps = false
        b.textSize = 15f
        val bg = GradientDrawable()
        bg.setColor(color)
        bg.cornerRadius = dp(12).toFloat()
        b.background = bg
        return b
    }

    private fun peso(w: Float = 1f) = LinearLayout.LayoutParams(0, WRAP, w)

    private fun menu() {
        val ops = arrayOf("Por cobrar", "Pagos automáticos", "Fuentes y tarjetas", "Categorías y metas", "Respaldo", "Ver tour de la app")
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "" }
        AlertDialog.Builder(this, Ui.temaDialogo)
            .setTitle("Mis Gastos v$version")
            .setItems(ops) { _, i ->
                val c = when (i) {
                    0 -> DeudoresActivity::class.java
                    1 -> PagosAutoActivity::class.java
                    2 -> FuentesActivity::class.java
                    3 -> CategoriasActivity::class.java
                    4 -> RespaldoActivity::class.java
                    else -> TourActivity::class.java
                }
                startActivity(android.content.Intent(this, c))
            }.show()
    }

    /**
     * Pregunta el nombre una vez si no lo tiene, sea instalación nueva o alguien que ya usaba la app.
     * Devuelve true si mostró la pregunta (la guía espera a que conteste).
     */
    /** Modo manual: al empezar el mes pregunta si pasar lo que sobró. */
    private fun preguntarArrastre(): Boolean {
        val hoy = Store.monthKey(System.currentTimeMillis())
        if (Store.arrastreAutomatico(this) || Store.arrastreDecidido(this, hoy) != null) return false
        val sobro = Store.saldoAnterior(this, Store.all(this), hoy, ignorarDecisionDelMes = true)
        if (sobro <= 0.005) { Store.decidirArrastre(this, hoy, false); return false }
        AlertDialog.Builder(this, Ui.temaDialogo)
            .setTitle("Nuevo mes 📅")
            .setMessage("Te sobraron ${Fmt.money(sobro)} de ${Fmt.mes(hoy - 1)}. ¿Los pasas a ${Fmt.mes(hoy)}? Se suman a tu 100% del mes (no se duplica tu efectivo).")
            .setPositiveButton("Sí, pasarlos") { _, _ -> Store.decidirArrastre(this, hoy, true); alVolver() }
            .setNegativeButton("No, empezar en cero") { _, _ -> Store.decidirArrastre(this, hoy, false); alVolver() }
            .setCancelable(false).show()
        return true
    }

    private val REQ_RESTAURAR = 41

    /** La primera vez que se abre sin datos: ofrece restaurar un respaldo antes de todo lo demás. */
    private fun ofrecerRestaurar(): Boolean {
        val prefs = getSharedPreferences("gastos", MODE_PRIVATE)
        if (prefs.getBoolean("restaurarPreguntado", false)) return false
        if (Store.all(this).isNotEmpty()) { prefs.edit().putBoolean("restaurarPreguntado", true).apply(); return false }
        val d = AlertDialog.Builder(this, Ui.temaDialogo)
            .setTitle("¿Tienes un respaldo? 💾")
            .setMessage("Si ya usabas Mis Gastos en otro teléfono o la reinstalaste, puedes recuperar todos tus datos ahora.")
            .setPositiveButton("Restaurar respaldo") { _, _ ->
                prefs.edit().putBoolean("restaurarPreguntado", true).apply()
                val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
                i.addCategory(android.content.Intent.CATEGORY_OPENABLE)
                i.type = "*/*"
                try { startActivityForResult(i, REQ_RESTAURAR) } catch (e: Exception) { alVolver() }
            }
            .setNegativeButton("No, empezar de cero") { _, _ ->
                prefs.edit().putBoolean("restaurarPreguntado", true).apply()
                alVolver()
            }
            .setCancelable(false)
            .create()
        d.show()
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_RESTAURAR) return
        val uri = data?.data
        val txt = if (resultCode == RESULT_OK && uri != null) Respaldo.leer(this, uri) else null
        if (txt != null) {
            val err = Respaldo.restaurar(this, txt)
            getSharedPreferences("gastos", MODE_PRIVATE).edit().putBoolean("restaurarPreguntado", true).apply()
            android.widget.Toast.makeText(this, err ?: "¡Listo! Recuperé tus datos ✓", android.widget.Toast.LENGTH_LONG).show()
            if (err == null) { recreate(); return }
        }
        // onResume se encarga de seguir (nombre y guía)
    }

    private fun pedirNombreSiFalta(): Boolean {
        val prefs = getSharedPreferences("gastos", MODE_PRIVATE)
        if ((prefs.getString("miNombre", "") ?: "").isNotBlank() || prefs.getBoolean("nombrePreguntado", false)) return false
        val b = AlertDialog.Builder(this, Ui.temaDialogo)
        val e = android.widget.EditText(b.context)
        e.hint = "Tu nombre"
        e.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
        val c = LinearLayout(b.context); c.setPadding(dp(20), dp(8), dp(20), 0); c.addView(e, LinearLayout.LayoutParams(MATCH, WRAP))
        val d = b.setTitle("¡Hola! ¿Cómo te llamas? 👋")
            .setMessage("Lo uso para saludarte y para los mensajes cuando divides una cuenta. Puedes cambiarlo en ⚙ Configuración.")
            .setView(c)
            .setPositiveButton("Guardar") { _, _ ->
                prefs.edit().putString("miNombre", e.text.toString().trim()).putBoolean("nombrePreguntado", true).apply()
            }
            .setNegativeButton("Ahora no") { _, _ -> prefs.edit().putBoolean("nombrePreguntado", true).apply() }
            .setCancelable(false)
            .create()
        d.setOnDismissListener { alVolver() }   // vuelve a pintar con el saludo y sigue con la guía si toca
        d.show()
        return true
    }

    private fun mostrarGuia() {
        guiaActiva = true
        val pasos = listOf(
            PasoGuia({ null }, "¡Bienvenido a Mis Gastos! 👋", "Te muestro dónde está cada cosa. Toca Siguiente para ver el recorrido."),
            PasoGuia({ gConf }, "Configuración", "Aquí puedes cambiar el tema (oscuro, claro, automático o rosa), tu nombre, tus categorías y metas, tarjetas, pagos automáticos, respaldo y volver a ver esta guía."),
            PasoGuia({ gModo }, "Real o práctica", "Aquí cambias a Práctica: entra con una copia de tu cuenta real para simular lo que quieras. Al volver a Real se borra todo lo de práctica y tus datos quedan intactos."),
            PasoGuia({ gMes }, "Cambiar de mes", "Aquí puedes moverte entre meses con ‹ ›. Toca el nombre del mes para volver al actual."),
            PasoGuia({ gResumen }, "Tu resumen del mes", "Aquí ves tus ingresos (son el 100%), lo que llevas gastado y lo que te queda."),
            PasoGuia({ gIngreso }, "Registrar un ingreso", "Aquí puedes agregar lo que te entra: salario, quincena, una venta… 🧮 El monto también es calculadora: escribe 300+150 y se guarda 450."),
            PasoGuia({ gTransfer }, "Transferir entre tus cuentas", "Aquí mueves dinero de una cuenta o tarjeta a otra (ej. efectivo → Visa, o pagar una tarjeta). Baja de una y sube en la otra, y no cuenta como gasto."),
            PasoGuia({ gGasto }, "Registrar un gasto", "Aquí puedes anotar un gasto: monto, categoría y con qué pagaste. 🧮 El monto suma y resta solo (ej. 12.50+8-2) y también puedes dividir la cuenta con amigos."),
            PasoGuia({ gVoz }, "Asistente de voz", "Aquí puedes decirlo en vez de escribirlo: \"gasté 10 dólares en efectivo en almuerzo\". Si le falta algo, te pregunta; puedes contestar tocando una opción. Si está hablando, toca el micrófono para interrumpirla."),
            PasoGuia({ gFuentes }, "Tus fuentes", "Aquí ves cuánto tienes disponible en efectivo y en cada tarjeta. Toca una para ver solo sus gráficos y movimientos. Con \"⇄ Transferir\" (junto a + Ingreso y + Gasto) mueves dinero entre ellas sin que cuente como gasto."),
            PasoGuia({ gAgregarFuente }, "Agregar tarjetas", "Aquí puedes agregar tus tarjetas de crédito: nombre, banco, color, tu tope de gasto y apodos para la voz."),
            PasoGuia({ gCobrar }, "Por cobrar", "Aquí llevas lo que te deben, ordenado por cobro (ej. \"TV para papá\") con lo que falta y los abonos de cada persona. Puedes hacer un cobro a varios, una cuenta que pagó un amigo, editar, archivar o borrar, y mandar el detalle por WhatsApp."),
            PasoGuia({ gCat }, "Gastos por categoría", "Aquí ves en qué se te va el dinero. Las metas por categoría aparecen justo debajo."),
            PasoGuia({ gMov }, "Movimientos", "Aquí está todo lo que registraste en el mes. Toca uno para editarlo o borrarlo."),
            PasoGuia({ null }, "Agrega los widgets 📱", "Mantén presionada tu pantalla de inicio → Widgets → Mis Gastos:\n\n💳 Mis Gastos (2×2): total de débito y efectivo, y total de tarjetas de crédito (cambia con ‹ ›).\n\n🎯 Metas (4×1): lo que te queda de la meta de hasta 4 categorías.\n\n➕ ➖ ⇄ 🎙 (1×1): un botón para ingreso, gasto, transferencia o el asistente de voz, sin abrir la app.\n\n🎛 Panel (4×1): los cuatro botones juntos.")
        )
        val contenido = findViewById<android.widget.FrameLayout>(android.R.id.content)
        val guia = GuiaOverlay(this, pasos, { v, listo ->
            // Lleva la sección a la vista antes de iluminarla
            val r = android.graphics.Rect()
            v.getDrawingRect(r)
            root.offsetDescendantRectToMyCoords(v, r)
            scroll.scrollTo(0, (r.top - scroll.height / 3).coerceAtLeast(0))
            scroll.post { listo() }
        }, {
            guiaActiva = false
            TourActivity.marcarVisto(this)
            scroll.smoothScrollTo(0, 0)
        })
        contenido.addView(guia, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
        guia.post { guia.empezar() }
    }

    /** Interruptor Real | Práctica junto al saludo. */
    private fun interruptorModo(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.HORIZONTAL
        val fondo = GradientDrawable(); fondo.setColor(Ui.CARD); fondo.cornerRadius = dp(18).toFloat()
        c.background = fondo
        c.setPadding(dp(3), dp(3), dp(3), dp(3))
        for ((etq, esPractica) in listOf("Real" to false, "Práctica" to true)) {
            val t = texto(etq, 12f, if (Modo.practica == esPractica) Ui.BLANCO else Ui.SUB, true)
            t.gravity = Gravity.CENTER
            t.setPadding(dp(10), 0, dp(10), 0)
            if (Modo.practica == esPractica) {
                val g = GradientDrawable()
                g.setColor(if (esPractica) 0xFFFFA726.toInt() else Ui.ACENTO)
                g.cornerRadius = dp(15).toFloat()
                t.background = g
            }
            c.addView(t, LinearLayout.LayoutParams(WRAP, MATCH))
        }
        c.setOnClickListener { cambiarModo() }
        return c
    }

    /** Práctica = copia de tu cuenta real en ese momento; al salir se borra, no guarda nada. */
    private fun cambiarModo() {
        if (Modo.practica) {
            Modo.practica = false
            Modo.reiniciarPractica(this)
            android.widget.Toast.makeText(this, "Volviste a tu cuenta real. Lo de práctica se borró.", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            Modo.copiarReal(this)
            Modo.practica = true
            android.widget.Toast.makeText(this, "🧪 Práctica con una copia de tu cuenta real", android.widget.Toast.LENGTH_SHORT).show()
        }
        render()
    }

    private fun verPrestamo(m: Movimiento) {
        val personas = Deudas.personasDeMovimiento(this, m.id)
        val detalle = if (personas.isEmpty()) "Ya no hay personas ligadas."
        else personas.joinToString("\n") { "• ${it.first}: ${Fmt.money(it.second)}" }
        AlertDialog.Builder(this, Ui.temaDialogo)
            .setTitle("Pagaste ${Fmt.money(m.monto)} por otros")
            .setMessage("${m.nota}\nCon: ${Fuentes.nombre(this, m.fuente)}\n\n$detalle\n\nPara cambiar montos o registrar abonos, ve a \"Por cobrar\".")
            .setPositiveButton("Compartir cuenta") { _, _ -> Division.compartir(this, m.id) }
            .setNegativeButton("Ir a Por cobrar") { _, _ ->
                startActivity(android.content.Intent(this, DeudoresActivity::class.java))
            }
            .setNeutralButton("Borrar") { _, _ ->
                android.app.AlertDialog.Builder(this, Ui.temaDialogo)
                    .setTitle("¿Borrar esta cuenta dividida?")
                    .setMessage("Se quitan también los cobros de cada persona.")
                    .setPositiveButton("Borrar") { _, _ ->
                        Store.delete(this, m.id)
                        Deudas.quitarCargosDeMovimiento(this, m.id)
                        render()
                    }
                    .setNegativeButton("Cancelar", null).show()
            }
            .show()
    }

    private fun filaFuente(f: Fuente, todos: List<Movimiento>): LinearLayout {
        val cont = LinearLayout(this)
        cont.orientation = LinearLayout.VERTICAL
        cont.setPadding(dp(8), dp(10), dp(8), dp(10))
        if (filtro == f.id) {
            val g = GradientDrawable()
            g.setColor(Ui.PISTA)
            g.cornerRadius = dp(10).toFloat()
            cont.background = g
        }
        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        val punto = View(this)
        val pb = GradientDrawable()
        pb.shape = GradientDrawable.OVAL
        pb.setColor(f.color)
        punto.background = pb
        val lpP = LinearLayout.LayoutParams(dp(12), dp(12)); lpP.marginEnd = dp(10)
        fila.addView(punto, lpP)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(texto(f.etiqueta(), 14f, Ui.TXT, true))
        val disp = Fuentes.disponible(f, todos)
        val detalle = if (f.esCredito) {
            val usado = Fuentes.usado(f, todos)
            if (usado < 0) "Saldo a favor ${Fmt.money(-usado)} · tope ${Fmt.money(f.limite)}"
            else "Usado ${Fmt.money(usado)} de ${Fmt.money(f.limite)}"
        } else "Efectivo / cuenta"
        col.addView(texto(detalle, 12f, if (f.esCredito && Fuentes.usado(f, todos) < 0) Ui.VERDE else Ui.SUB))
        fila.addView(col, peso())
        fila.addView(texto(Fmt.money(disp), 16f, if (disp < 0) Ui.ROJO else Ui.VERDE, true))
        cont.addView(fila)

        if (f.esCredito && f.limite > 0) {
            val usado = Fuentes.usado(f, todos).coerceAtLeast(0.0)
            val frac = (usado / f.limite).coerceIn(0.0, 1.0).toFloat()
            val barra = LinearLayout(this)
            barra.orientation = LinearLayout.HORIZONTAL
            val bg = GradientDrawable()
            bg.setColor(Ui.PISTA)
            bg.cornerRadius = dp(3).toFloat()
            barra.background = bg
            val lleno = View(this)
            val lg = GradientDrawable()
            lg.setColor(if (frac >= 0.9f) Ui.ROJO else f.color)
            lg.cornerRadius = dp(3).toFloat()
            lleno.background = lg
            barra.addView(lleno, LinearLayout.LayoutParams(0, dp(6), frac))
            barra.addView(View(this), LinearLayout.LayoutParams(0, dp(6), 1f - frac))
            val lpB = LinearLayout.LayoutParams(MATCH, dp(6)); lpB.topMargin = dp(8)
            cont.addView(barra, lpB)
        }
        cont.setOnClickListener {
            filtro = if (filtro == f.id) null else f.id
            render()
        }
        return cont
    }

    // ---------- pantalla ----------
    private fun render() {
        root.removeAllViews()
        val todos = Store.all(this)
        val delMes = Store.delMes(todos, mes)
        val saldoPrev = Store.saldoAnterior(this, todos, mes)
        val ingresosMes = Store.ingresos(delMes)
        val ingreso = ingresosMes + saldoPrev          // la base del 100% incluye lo que sobró del mes anterior
        val gastado = Store.gastos(delMes)
        val restante = ingreso - gastado

        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val nombre = getSharedPreferences("gastos", MODE_PRIVATE).getString("miNombre", "") ?: ""
        cab.addView(texto(if (nombre.isBlank()) "Mis Gastos" else "Hola, ${nombre.split(" ")[0]} 👋", 24f, Ui.TXT, true), peso())
        val modo = interruptorModo()
        gModo = modo
        cab.addView(modo, LinearLayout.LayoutParams(WRAP, dp(36)).apply { marginEnd = dp(8) })
        val bConf = boton("⚙", Ui.CARD)
        gConf = bConf
        bConf.textSize = 22f
        bConf.setPadding(0, 0, 0, 0)
        bConf.minWidth = 0; bConf.minimumWidth = 0; bConf.minHeight = 0; bConf.minimumHeight = 0
        bConf.setOnClickListener { startActivity(android.content.Intent(this, ConfigActivity::class.java)) }
        cab.addView(bConf, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(cab)
        if (Modo.practica) {
            val av = tarjeta()
            val g = GradientDrawable(); g.setColor(0x33FFA726); g.setStroke(dp(1), 0xFFFFA726.toInt()); g.cornerRadius = dp(14).toFloat()
            av.background = g
            av.orientation = LinearLayout.HORIZONTAL
            av.gravity = Gravity.CENTER_VERTICAL
            av.addView(texto("🧪 Práctica: es una copia de tu cuenta. Al volver a Real se borra y nada de esto se guarda.", 13f, Ui.TXT), peso())
            val r = texto("Empezar de nuevo", 13f, 0xFFFFA726.toInt(), true)
            r.setPadding(dp(10), dp(6), dp(4), dp(6))
            r.setOnClickListener { Modo.copiarReal(this); render() }
            av.addView(r)
            root.addView(av)
        }

        // Selector de mes
        val fila = LinearLayout(this)
        gMes = fila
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
        gResumen = res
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
        if (saldoPrev > 0.005) {
            col.addView(texto("Saldo del mes anterior", 12f, Ui.SUB))
            col.addView(texto(Fmt.money(saldoPrev), 15f, Ui.TXT, true))
        }
        col.addView(texto(if (saldoPrev > 0.005) "Ingresos de este mes" else "Ingresos", 12f, Ui.SUB))
        col.addView(texto(Fmt.money(ingresosMes), 18f, Ui.TXT, true))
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
        gIngreso = bIng
        bIng.setOnClickListener { Dialogos.agregar(this, "ingreso", mes) { if (it) render() } }
        val bGas = boton("+ Gasto", 0xFFC62828.toInt())
        gGasto = bGas
        bGas.setOnClickListener { Dialogos.agregar(this, "gasto", mes) { if (it) render() } }
        val bTra = boton("Transferir", 0xFF00897B.toInt())
        bTra.setOnClickListener { Dialogos.agregar(this, "pago", mes) { if (it) render() } }
        getDrawable(R.drawable.ic_transfer)?.let { ic ->
            ic.setBounds(0, 0, dp(16), dp(16))
            bTra.setCompoundDrawablesRelative(ic, null, null, null)
            bTra.compoundDrawablePadding = dp(4)
        }
        // los tres en una sola línea, misma altura y alineados
        bots.isBaselineAligned = false
        for (b in listOf(bIng, bTra, bGas)) {
            b.textSize = 14f
            b.isSingleLine = true
            b.setPadding(dp(6), 0, dp(6), 0)
            b.minWidth = 0; b.minimumWidth = 0
        }
        val lp1 = LinearLayout.LayoutParams(0, dp(50), 1f); lp1.marginEnd = dp(4)
        val lp3 = LinearLayout.LayoutParams(0, dp(50), 1f); lp3.marginStart = dp(4); lp3.marginEnd = dp(4)
        val lp2 = LinearLayout.LayoutParams(0, dp(50), 1f); lp2.marginStart = dp(4)
        bots.addView(bIng, lp1)
        bots.addView(bTra, lp3)
        gTransfer = bTra
        bots.addView(bGas, lp2)
        root.addView(bots)
        val bVoz = boton("🎤  Dímelo por voz", Ui.ACENTO)
        gVoz = bVoz
        bVoz.setPadding(0, 0, 0, 0)
        bVoz.setOnClickListener { startActivity(android.content.Intent(this, VozActivity::class.java)) }
        val lpVoz = LinearLayout.LayoutParams(MATCH, dp(50)); lpVoz.topMargin = dp(10)
        root.addView(bVoz, lpVoz)

        // Mis fuentes
        val fuentes = Fuentes.lista(this)
        if (filtro != null && fuentes.none { it.id == filtro }) filtro = null
        val fCard = tarjeta()
        gFuentes = fCard
        fCard.addView(texto("Mis fuentes · disponible", 16f, Ui.TXT, true))
        fCard.addView(texto("Toca una para filtrar los gráficos y movimientos", 12f, Ui.SUB))
        for (f in fuentes) fCard.addView(filaFuente(f, todos))
        val fb = LinearLayout(this)
        fb.orientation = LinearLayout.HORIZONTAL
        val lpFb = LinearLayout.LayoutParams(MATCH, WRAP); lpFb.topMargin = dp(10)
        fb.layoutParams = lpFb
        val bAdm = boton("+ Tarjeta / cuenta", Ui.PISTA)
        gAgregarFuente = bAdm
        bAdm.textSize = 14f
        bAdm.setOnClickListener { startActivity(android.content.Intent(this, FuentesActivity::class.java)) }
        val lpA = LinearLayout.LayoutParams(0, dp(44), 1f)
        fb.addView(bAdm, lpA)
        fCard.addView(fb)
        root.addView(fCard)

        // Por cobrar
        val deben = tarjeta()
        gCobrar = deben
        deben.orientation = LinearLayout.HORIZONTAL
        deben.gravity = Gravity.CENTER_VERTICAL
        val colD = LinearLayout(this)
        colD.orientation = LinearLayout.VERTICAL
        colD.addView(texto("Por cobrar 🤝", 16f, Ui.TXT, true))
        val nDeben = Deudas.lista(this).count { !it.archivado && it.pendiente > 0.005 }
        colD.addView(texto(
            if (nDeben == 0) "Nadie te debe · toca para anotar" else if (nDeben == 1) "1 persona · toca para ver" else "$nDeben personas · toca para ver",
            12f, Ui.SUB))
        deben.addView(colD, peso())
        deben.addView(texto(Fmt.money(Deudas.totalPendiente(this)), 18f, NARANJA, true))
        deben.setOnClickListener { startActivity(android.content.Intent(this, DeudoresActivity::class.java)) }
        root.addView(deben)

        // Pagos automáticos pendientes
        val pendientes = PagosAuto.lista(this).filter { PagosAuto.pendienteHoy(it) }
        if (pendientes.isNotEmpty()) {
            val pa = tarjeta()
            pa.addView(texto("⏰ Pagos automáticos por marcar", 15f, NARANJA, true))
            for (p in pendientes) {
                val f = LinearLayout(this)
                f.orientation = LinearLayout.HORIZONTAL
                f.gravity = Gravity.CENTER_VERTICAL
                f.setPadding(0, dp(6), 0, 0)
                f.addView(texto("${p.nombre} · ${Fmt.money(p.monto)}\n${Fuentes.nombre(this, p.fuente)}", 13f, Ui.TXT), peso())
                val b = boton("Ya se pagó", 0xFF2E7D32.toInt())
                b.textSize = 13f
                b.setOnClickListener { PagosAuto.marcarPagado(this, p.id); render() }
                f.addView(b, LinearLayout.LayoutParams(WRAP, dp(38)))
                pa.addView(f)
            }
            root.addView(pa)
        }

        val fSel = fuentes.firstOrNull { it.id == filtro }
        if (fSel != null) {
            val aviso = tarjeta()
            aviso.orientation = LinearLayout.HORIZONTAL
            aviso.gravity = Gravity.CENTER_VERTICAL
            aviso.addView(texto("Viendo solo: ${fSel.etiqueta()}", 14f, fSel.color, true), peso())
            val q = boton("Ver todo", Ui.PISTA)
            q.textSize = 13f
            q.setOnClickListener { filtro = null; render() }
            aviso.addView(q, LinearLayout.LayoutParams(WRAP, dp(38)))
            root.addView(aviso)
        }
        fun pasaFiltro(m: Movimiento) = filtro == null || m.fuente == filtro || m.destino == filtro

        // Por categoría
        val cat = tarjeta()
        gCat = cat
        cat.addView(texto("Gastos por categoría", 16f, Ui.TXT, true))
        val gastosMes = delMes.filter { Store.esSalida(it) && pasaFiltro(it) }
        val gastadoVista = gastosMes.sumOf { it.monto }
        if (gastosMes.isEmpty()) {
            cat.addView(texto("Sin gastos este mes", 13f, Ui.SUB))
        } else {
            val porCat = gastosMes.groupBy { if (it.tipo == "prestamo") POR_COBRAR else it.categoria }
                .map { (n, l) -> Pair(n, l.sumOf { it.monto }) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }
            val dc = DonutView(this)
            dc.valores = porCat.map { it.second.toFloat() }
            dc.colores = porCat.map { if (it.first == POR_COBRAR) NARANJA else Categorias.color(this, it.first) }
            dc.centro1 = Fmt.money(gastadoVista)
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
                pb.setColor(if (nombre == POR_COBRAR) NARANJA else Categorias.color(this, nombre))
                punto.background = pb
                val lpP = LinearLayout.LayoutParams(dp(12), dp(12)); lpP.marginEnd = dp(10)
                f.addView(punto, lpP)
                f.addView(texto(nombre, 14f), peso())
                val pct = (monto / gastadoVista * 100).roundToInt()
                f.addView(texto("${Fmt.money(monto)}  ·  $pct%", 13f, Ui.SUB))
                cat.addView(f)
            }
        }
        root.addView(cat)

        // Transferencias del mes (no cuentan como gasto)
        val transf = delMes.filter { it.tipo == "pago" && pasaFiltro(it) }
        if (transf.isNotEmpty()) {
            val tc = tarjeta()
            val cabT = LinearLayout(this)
            cabT.orientation = LinearLayout.HORIZONTAL
            cabT.addView(texto("⇄ Transferencias", 16f, Ui.TXT, true), peso())
            cabT.addView(texto(Fmt.money(transf.sumOf { it.monto }), 16f, 0xFF64B5F6.toInt(), true))
            tc.addView(cabT)
            tc.addView(texto("Dinero que moviste entre tus cuentas y tarjetas. No cuenta como gasto.", 12f, Ui.SUB))
            for (m in transf.sortedByDescending { it.fecha }) {
                val f = LinearLayout(this)
                f.orientation = LinearLayout.HORIZONTAL
                f.setPadding(0, dp(6), 0, 0)
                f.addView(texto("${Fuentes.nombre(this, m.fuente)} → ${Fuentes.nombre(this, m.destino)}", 13f, Ui.TXT), peso())
                f.addView(texto(Fmt.money(m.monto), 13f, Ui.SUB))
                f.setOnClickListener { Dialogos.agregar(this, "pago", mes, m) { if (it) render() } }
                tc.addView(f)
            }
            root.addView(tc)
        }

        // Metas por categoría
        val conMeta = Categorias.lista(this).filter { it.meta > 0 }
        if (conMeta.isNotEmpty()) {
            val mc = tarjeta()
            mc.addView(texto("Metas del mes", 16f, Ui.TXT, true))
            mc.addView(texto("Lo máximo que planeas gastar por categoría", 12f, Ui.SUB))
            val gastosPropios = delMes.filter { it.tipo == "gasto" && pasaFiltro(it) }
            for (c in conMeta) {
                val g = gastosPropios.filter { it.categoria == c.nombre }.sumOf { it.monto }
                val frac = (g / c.meta).coerceIn(0.0, 1.0).toFloat()
                val pasado = g > c.meta
                val f = LinearLayout(this)
                f.orientation = LinearLayout.HORIZONTAL
                f.gravity = Gravity.CENTER_VERTICAL
                f.setPadding(0, dp(10), 0, dp(4))
                f.addView(texto(c.nombre, 14f, Ui.TXT, true), peso())
                f.addView(texto("${Fmt.money(g)} de ${Fmt.money(c.meta)}", 13f, if (pasado) Ui.ROJO else Ui.SUB, pasado))
                mc.addView(f)
                val barra = LinearLayout(this)
                barra.orientation = LinearLayout.HORIZONTAL
                val bg = GradientDrawable(); bg.setColor(Ui.PISTA); bg.cornerRadius = dp(3).toFloat()
                barra.background = bg
                val lleno = View(this)
                val lg = GradientDrawable()
                lg.setColor(if (pasado) Ui.ROJO else if (frac >= 0.8f) NARANJA else c.color)
                lg.cornerRadius = dp(3).toFloat()
                lleno.background = lg
                barra.addView(lleno, LinearLayout.LayoutParams(0, dp(6), frac))
                barra.addView(View(this), LinearLayout.LayoutParams(0, dp(6), 1f - frac))
                mc.addView(barra, LinearLayout.LayoutParams(MATCH, dp(6)))
                val resto = c.meta - g
                mc.addView(texto(if (pasado) "Te pasaste por ${Fmt.money(-resto)}" else "Te quedan ${Fmt.money(resto)}",
                    11f, if (pasado) Ui.ROJO else Ui.SUB))
            }
            root.addView(mc)
        }

        // Acumulado por día del mes
        val dia = tarjeta()
        dia.addView(texto("Cómo voy gastando en el mes", 16f, Ui.TXT, true))
        val lineaTxt = when {
            fSel == null -> "línea verde = ingresos del mes"
            fSel.esCredito -> "línea verde = disponible máximo de la tarjeta"
            else -> "línea verde = ingresos a esta cuenta"
        }
        dia.addView(texto("Gasto acumulado por día · $lineaTxt", 12f, Ui.SUB))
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
        val lineaVal = when {
            fSel == null -> ingreso
            fSel.esCredito -> fSel.limite
            else -> delMes.filter { it.tipo == "ingreso" && it.fuente == fSel.id }.sumOf { it.monto }
        }
        if (lineaVal > 0) bd.linea = lineaVal.toFloat()
        if (esActual) bd.resaltar = hoy.get(Calendar.DAY_OF_MONTH) - 1
        val lpBd = LinearLayout.LayoutParams(MATCH, dp(170)); lpBd.topMargin = dp(10)
        dia.addView(bd, lpBd)
        root.addView(dia)

        // Últimos 6 meses
        val seis = tarjeta()
        seis.addView(texto("Últimos 6 meses", 16f, Ui.TXT, true))
        val claves = (mes - 5..mes).toList()
        val b6 = BarView(this)
        b6.valores = claves.map { k -> Store.gastos(Store.delMes(todos, k).filter { pasaFiltro(it) }).toFloat() }
        b6.etiquetas = claves.map { Fmt.mesCorto(it) }
        b6.resaltar = 5
        b6.mostrarValores = true
        val lp6 = LinearLayout.LayoutParams(MATCH, dp(150)); lp6.topMargin = dp(10)
        seis.addView(b6, lp6)
        root.addView(seis)

        // Movimientos
        val mov = tarjeta()
        gMov = mov
        mov.addView(texto("Movimientos", 16f, Ui.TXT, true))
        mov.addView(texto("Toca un movimiento para editarlo o borrarlo", 12f, Ui.SUB))
        val df = SimpleDateFormat("dd/MM", Locale.US)
        val lista = delMes.filter { pasaFiltro(it) }.sortedByDescending { it.fecha }
        val variasFuentes = fuentes.size > 1
        if (lista.isEmpty()) mov.addView(texto("Nada registrado todavía", 13f, Ui.SUB))
        for (m in lista) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            f.setPadding(0, dp(10), 0, dp(10))
            val izq = LinearLayout(this)
            izq.orientation = LinearLayout.VERTICAL
            val esGasto = m.tipo == "gasto"
            val esPago = m.tipo == "pago"
            val esPrestamo = m.tipo == "prestamo"
            val tituloMov = when {
                esGasto -> m.categoria
                esPrestamo -> "Cuenta dividida · ${m.categoria}"
                esPago -> "⇄ ${Fuentes.nombre(this, m.fuente)} → ${Fuentes.nombre(this, m.destino)}"
                else -> "Ingreso"
            }
            izq.addView(texto(tituloMov, 14f, Ui.TXT, true))
            var sub = df.format(java.util.Date(m.fecha))
            if (esPago) sub += " · transferencia (no es gasto)"
            else if (variasFuentes) sub += " · ${Fuentes.nombre(this, m.fuente)}"
            if (m.nota.isNotEmpty()) sub += " · ${m.nota}"
            izq.addView(texto(sub, 12f, Ui.SUB))
            f.addView(izq, peso())
            val signo = when { esGasto || esPrestamo -> "-"; esPago -> "↔ "; else -> "+" }
            val colMonto = when { esGasto -> Ui.ROJO; esPrestamo -> NARANJA; esPago -> 0xFF64B5F6.toInt(); else -> Ui.VERDE }
            f.addView(texto(signo + Fmt.money(m.monto), 15f, colMonto, true))
            f.setOnClickListener {
                if (esPrestamo) verPrestamo(m)
                else Dialogos.agregar(this, m.tipo, mes, m) { if (it) render() }
            }
            f.setOnLongClickListener {
                AlertDialog.Builder(this, Ui.temaDialogo)
                    .setTitle("¿Borrar movimiento?")
                    .setMessage(tituloMov + " · " + Fmt.money(m.monto))
                    .setPositiveButton("Borrar") { _, _ ->
                        Store.delete(this, m.id)
                        if (esPrestamo) Deudas.quitarCargosDeMovimiento(this, m.id)
                        render()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
                true
            }
            mov.addView(f)
        }
        root.addView(mov)
    }
}
