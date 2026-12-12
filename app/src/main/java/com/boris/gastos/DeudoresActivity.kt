package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** "Por cobrar": personas que me deben, sus abonos, archivar y compartir por WhatsApp. */
class DeudoresActivity : Activity() {

    private lateinit var root: LinearLayout
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val TEMA: Int get() = Ui.temaDialogo
    private val NARANJA = 0xFFFFA726.toInt()
    private val abiertos = mutableSetOf<Long>()
    private val cobrosAbiertos = mutableSetOf<String>()
    private var propinaVarios: CheckBox? = null
    private var propinaAmigo: CheckBox? = null
    private var vista = "cobro"   // "cobro" o "persona"
    private val df = SimpleDateFormat("dd/MM", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.ventana(this)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(32))
        scroll.addView(root)
        setContentView(scroll)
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

    private fun boton(s: String, color: Int): Button {
        val b = Button(this)
        b.text = s
        b.isAllCaps = false
        b.textSize = 13f
        b.setTextColor(Ui.textoSobre(color))
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(10).toFloat()
        b.background = g
        return b
    }

    private fun tarjeta(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable()
        g.setColor(Ui.CARD)
        g.cornerRadius = dp(16).toFloat()
        l.background = g
        l.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(10)
        l.layoutParams = lp
        return l
    }

    private fun leer(e: EditText): Double? = Calculadora.evaluar(e.text.toString(), true)

    private fun leerViejo(e: EditText): Double? {
        val t = e.text.toString().trim()
        return t.toDoubleOrNull() ?: t.replace(",", ".").toDoubleOrNull()
    }

    private fun campoMonto(ctx: android.content.Context, hint: String, valor: Double?): EditText {
        val e = EditText(ctx)
        e.hint = hint
        e.inputType = InputType.TYPE_CLASS_PHONE   // números con + − * para sumar platos y propina
        if (valor != null) e.setText(String.format(Locale.US, "%.2f", valor))
        return e
    }

    private fun botonFecha(ctx: android.content.Context, cal: Calendar): Button {
        val b = Button(ctx)
        val f = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        b.text = "Fecha: " + f.format(cal.time)
        b.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                cal.set(y, m, d)
                b.text = "Fecha: " + f.format(cal.time)
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        return b
    }

    private fun contenedor(ctx: android.content.Context): LinearLayout {
        val c = LinearLayout(ctx)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(20), dp(8), dp(20), 0)
        return c
    }

    // ---------- pantalla ----------
    private fun render() {
        root.removeAllViews()
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = texto("‹", 26f, Ui.TXT, true)
        atras.setPadding(dp(4), 0, dp(14), 0)
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Por cobrar", 22f, Ui.TXT, true))
        root.addView(cab)

        val todos = Deudas.ordenados(this)
        val activos = todos.filter { !it.archivado }

        val res = tarjeta()
        res.addView(texto("Total pendiente", 12f, Ui.SUB))
        res.addView(texto(Fmt.money(Deudas.totalPendiente(this)), 26f, NARANJA, true))
        res.addView(texto(if (activos.size == 1) "1 persona" else "${activos.size} personas", 12f, Ui.SUB))
        root.addView(res)

        // Los tres botones para crear, juntos y explicados
        root.addView(botonDoble("+ Deuda de una persona", "Una persona te debe algo", Ui.ACENTO) { nuevaDeuda(null) })
        root.addView(botonDoble("+ Cobro a varios", "Varias personas te deben (rifa, ventas, algo que pagaste tú)", 0xFF1565C0.toInt()) { cobroVarios() })
        root.addView(botonDoble("+ Cuenta que pagó un amigo", "Pagó otra persona · solo arma el mensaje, no toca tu dinero", 0xFF6A1B9A.toInt()) { cuentaAmigo() })
        root.addView(texto("💡 Si tú pagaste una cuenta con tu tarjeta o efectivo, regístrala como gasto y marca \"Dividir cuenta\": aparece aquí sola.", 12f, Ui.SUB))
        if (Deudas.pendientes(this).isNotEmpty()) {
            root.addView(botonDoble("🔔 Mandar recordatorios", "Escoge a quién y se abren sus chats de WhatsApp uno tras otro", 0xFF25D366.toInt()) {
                startActivity(Intent(this, RecordatorioActivity::class.java))
            })
        }

        if (todos.isEmpty() && vista != "amigos") {
            val v = tarjeta()
            v.addView(texto("Nadie te debe nada todavía 🎉", 14f, Ui.SUB))
            root.addView(v)
            if (CuentasAmigos.lista(this).isEmpty()) return
            vista = "amigos"
        }

        // Pestañas: por cobro / por persona
        val tabs = LinearLayout(this)
        tabs.orientation = LinearLayout.HORIZONTAL
        val lpT = LinearLayout.LayoutParams(MATCH, dp(42)); lpT.topMargin = dp(16)
        tabs.layoutParams = lpT
        for ((clave, nombre) in listOf("cobro" to "Por cobro", "persona" to "Por persona", "amigos" to "De amigos")) {
            val t = boton(nombre, if (vista == clave) Ui.ACENTO else Ui.CARD)
            t.textSize = 13f
            t.setOnClickListener { vista = clave; render() }
            val lp = LinearLayout.LayoutParams(0, dp(42), 1f)
            lp.marginStart = dp(3); lp.marginEnd = dp(3)
            tabs.addView(t, lp)
        }
        root.addView(tabs)

        if (vista == "cobro") { renderCobros(); return }
        if (vista == "amigos") { renderAmigos(); return }

        var tituloArchivo = false
        for (d in todos) {
            if (d.archivado && !tituloArchivo) {
                tituloArchivo = true
                val t = texto("ARCHIVADOS", 12f, Ui.SUB, true)
                t.setPadding(dp(4), dp(18), 0, 0)
                root.addView(t)
            }
            root.addView(tarjetaDeudor(d))
        }
    }

    /** Botón grande con título y una línea que explica para qué es. */
    private fun botonDoble(titulo: String, sub: String, color: Int, accion: () -> Unit): LinearLayout {
        val b = LinearLayout(this)
        b.orientation = LinearLayout.VERTICAL
        b.gravity = Gravity.CENTER
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(14).toFloat()
        b.background = g
        b.setPadding(dp(14), dp(10), dp(14), dp(10))
        val t = texto(titulo, 16f, Ui.BLANCO, true); t.gravity = Gravity.CENTER
        val st = texto(sub, 12f, 0xDDFFFFFF.toInt()); st.gravity = Gravity.CENTER
        b.addView(t, LinearLayout.LayoutParams(MATCH, WRAP))
        b.addView(st, LinearLayout.LayoutParams(MATCH, WRAP))
        b.isClickable = true
        b.setOnClickListener { accion() }
        val lp = LinearLayout.LayoutParams(MATCH, WRAP); lp.topMargin = dp(8)
        b.layoutParams = lp
        return b
    }

    // ---------- cuentas que pagó un amigo (no tocan tu dinero) ----------
    private fun renderAmigos() {
        root.addView(texto("Para repartir una cuenta que pagó otra persona y mandarles el detalle. No cambia tus ingresos ni tus gastos; lo que tú le pagues, regístralo aparte como gasto.", 12f, Ui.SUB))
        val l = CuentasAmigos.lista(this)
        if (l.isEmpty()) {
            val v = tarjeta(); v.addView(texto("Todavía no tienes cuentas de amigos.", 14f, Ui.SUB)); root.addView(v); return
        }
        for (c in l) {
            val card = tarjeta()
            val fila = LinearLayout(this)
            fila.orientation = LinearLayout.HORIZONTAL
            fila.gravity = Gravity.CENTER_VERTICAL
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(texto(c.concepto.ifBlank { "Sin descripción" }, 16f, Ui.TXT, true))
            col.addView(texto("Pagó ${c.pagador} · ${df.format(Date(c.fecha))} · ${c.partes.size} personas", 12f, Ui.SUB))
            fila.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            fila.addView(texto(Fmt.money(c.total), 17f, Ui.TXT, true))
            card.addView(fila)
            for ((n, m) in c.partes) {
                val f = LinearLayout(this)
                f.orientation = LinearLayout.HORIZONTAL
                f.setPadding(dp(8), dp(4), 0, dp(4))
                f.addView(texto(n, 13f, Ui.TXT), LinearLayout.LayoutParams(0, WRAP, 1f))
                f.addView(texto(Fmt.money(m), 13f, Ui.SUB))
                card.addView(f)
            }
            val bots = LinearLayout(this)
            bots.orientation = LinearLayout.HORIZONTAL
            val lpBt = LinearLayout.LayoutParams(MATCH, WRAP); lpBt.topMargin = dp(8)
            bots.layoutParams = lpBt
            val comp = boton("Compartir", 0xFF1E88E5.toInt())
            comp.setOnClickListener {
                val i = Intent(Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, CuentasAmigos.mensaje(c))
                startActivity(Intent.createChooser(i, "Compartir la cuenta"))
            }
            bots.addView(comp, LinearLayout.LayoutParams(0, dp(40), 1f))
            val editarA = boton("Editar", Ui.PISTA)
            editarA.setOnClickListener { editarCuentaAmigo(c) }
            val lpEA = LinearLayout.LayoutParams(0, dp(40), 1f); lpEA.marginStart = dp(6)
            bots.addView(editarA, lpEA)
            val borrar = boton("Borrar", Ui.PISTA)
            borrar.setOnClickListener {
                AlertDialog.Builder(this, TEMA)
                    .setTitle("¿Borrar \"${c.concepto.ifBlank { "esta cuenta" }}\"?")
                    .setPositiveButton("Borrar") { _, _ -> CuentasAmigos.borrar(this, c.id); render() }
                    .setNegativeButton("Cancelar", null).show()
            }
            val lpBo = LinearLayout.LayoutParams(0, dp(40), 1f); lpBo.marginStart = dp(6)
            bots.addView(borrar, lpBo)
            card.addView(bots)
            root.addView(card)
        }
    }

    private fun editarCobro(c: Cobro) {
        val b = AlertDialog.Builder(this, TEMA)
        val cont = contenedor(b.context)
        val e = EditText(b.context)
        e.hint = "Nombre del cobro"
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        e.setText(c.concepto)
        cont.addView(e)
        val n = TextView(b.context)
        n.text = "Para cambiar lo que le toca a alguien, toca su nombre dentro del cobro."
        n.textSize = 12f
        n.setPadding(0, dp(8), 0, 0)
        cont.addView(n)
        b.setTitle("Editar cobro").setView(cont)
            .setPositiveButton("Guardar") { _, _ ->
                val t = e.text.toString().trim()
                if (t.isNotEmpty()) { Deudas.renombrarCobro(this, c, t); render() }
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun editarCuentaAmigo(cu: CuentaAmigo) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val c = contenedor(ctx)
        val concepto = EditText(ctx)
        concepto.hint = "Lugar o concepto"
        concepto.setText(cu.concepto)
        concepto.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        c.addView(concepto)
        val pagador = EditText(ctx)
        pagador.hint = "¿Quién pagó?"
        pagador.setText(cu.pagador)
        pagador.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        c.addView(pagador)
        val estado = TextView(ctx); estado.textSize = 13f; estado.setPadding(0, dp(6), 0, dp(6))
        c.addView(estado)
        val filas = LinearLayout(ctx); filas.orientation = LinearLayout.VERTICAL
        c.addView(filas)
        val nombres = mutableListOf<EditText>()
        val montos = mutableListOf<EditText>()
        fun recalcular() { estado.setTextColor(Ui.SUB); estado.text = "Total: ${Fmt.money(montos.sumOf { leer(it) ?: 0.0 })}" }
        val vig = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { recalcular() }
        }
        fun agregarFila(n: String, m: Double?) {
            val f = LinearLayout(ctx); f.orientation = LinearLayout.HORIZONTAL; f.gravity = Gravity.CENTER_VERTICAL
            val nom = EditText(ctx); nom.hint = "Nombre"; nom.setText(n)
            nom.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            val mon = campoMonto(ctx, "$", m)
            mon.addTextChangedListener(vig)
            val q = TextView(ctx); q.text = "✕"; q.textSize = 18f; q.setPadding(dp(10), 0, dp(4), 0)
            f.addView(nom, LinearLayout.LayoutParams(0, WRAP, 1.4f))
            f.addView(mon, LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(q)
            q.setOnClickListener { filas.removeView(f); nombres.remove(nom); montos.remove(mon); recalcular() }
            filas.addView(f); nombres.add(nom); montos.add(mon)
        }
        for ((n, m) in cu.partes) agregarFila(n, m)
        recalcular()
        val mas = Button(ctx); mas.text = "+ Agregar persona"; mas.isAllCaps = false
        mas.setOnClickListener { agregarFila("", null); recalcular() }
        c.addView(mas)
        val sc = ScrollView(ctx); sc.addView(c)
        val dlg = b.setTitle("Editar cuenta").setView(sc)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val malN = nombres.firstOrNull { it.text.isBlank() }
                val malM = montos.firstOrNull { (leer(it) ?: 0.0) <= 0.0 }
                when {
                    concepto.text.isBlank() -> concepto.error = "Escribe el lugar o concepto"
                    pagador.text.isBlank() -> pagador.error = "¿Quién pagó?"
                    nombres.size < 2 -> { estado.text = "Deja al menos 2 personas"; estado.setTextColor(Ui.ROJO) }
                    malN != null -> malN.error = "Escribe el nombre"
                    malM != null -> malM.error = "Monto inválido"
                    else -> {
                        CuentasAmigos.reemplazar(this, cu.copy(
                            concepto = concepto.text.toString().trim(),
                            pagador = pagador.text.toString().trim(),
                            partes = nombres.indices.map { i -> Pair(nombres[i].text.toString().trim(), leer(montos[i]) ?: 0.0) }
                        ))
                        dlg.dismiss(); render()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun cuentaAmigo() {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val c = contenedor(ctx)
        val concepto = EditText(ctx)
        concepto.hint = "Lugar o concepto (ej. Cafetería San Martín)"
        concepto.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        c.addView(concepto)
        val pagador = AutoCompleteTextView(ctx)
        pagador.hint = "¿Quién pagó?"
        pagador.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        pagador.threshold = 1
        pagador.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(this)))
        c.addView(pagador)
        val cal = Calendar.getInstance()
        c.addView(botonFecha(ctx, cal))

        val modo = android.widget.RadioGroup(ctx)
        val rIg = android.widget.RadioButton(ctx); rIg.text = "Partes iguales (repartir un total)"; rIg.id = android.view.View.generateViewId()
        val rDi = android.widget.RadioButton(ctx); rDi.text = "Un monto distinto por persona"; rDi.id = android.view.View.generateViewId()
        modo.addView(rIg); modo.addView(rDi); modo.check(rIg.id)
        c.addView(modo)
        val total = campoMonto(ctx, "Total de la cuenta ($)", null)
        c.addView(total)
        val estado = TextView(ctx); estado.textSize = 13f; estado.setPadding(0, dp(6), 0, dp(6))
        c.addView(estado)

        val miNombre = getSharedPreferences("gastos", MODE_PRIVATE).getString("miNombre", "")?.ifBlank { "Yo" } ?: "Yo"
        val filas = LinearLayout(ctx); filas.orientation = LinearLayout.VERTICAL
        c.addView(filas)
        val nombres = mutableListOf<AutoCompleteTextView>()
        val montos = mutableListOf<EditText>()
        fun recalcular() {
            val n = nombres.size
            estado.setTextColor(Ui.SUB)
            val f = if (propinaAmigo?.isChecked == true) 1.1 else 1.0
            val cp = if (f > 1.0) " (con propina)" else ""
            estado.text = if (modo.checkedRadioButtonId == rIg.id) {
                val t = (leer(total) ?: 0.0) * f
                if (n > 0) "${Fmt.money(t)} ÷ $n = ${Fmt.money(t / n)} cada uno$cp" else ""
            } else "Total: ${Fmt.money(montos.sumOf { leer(it) ?: 0.0 } * f)}$cp"
        }
        val vig = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { recalcular() }
        }
        total.addTextChangedListener(vig)
        fun agregarFila(pre: String = "") {
            val f = LinearLayout(ctx); f.orientation = LinearLayout.HORIZONTAL; f.gravity = Gravity.CENTER_VERTICAL
            val nom = AutoCompleteTextView(ctx)
            nom.hint = "Nombre"; nom.setText(pre)
            nom.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            nom.threshold = 1
            nom.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(this)))
            val mon = campoMonto(ctx, "$", null)
            mon.addTextChangedListener(vig)
            mon.visibility = if (modo.checkedRadioButtonId == rDi.id) android.view.View.VISIBLE else android.view.View.GONE
            val q = TextView(ctx); q.text = "✕"; q.textSize = 18f; q.setPadding(dp(10), 0, dp(4), 0)
            f.addView(nom, LinearLayout.LayoutParams(0, WRAP, 1.4f))
            f.addView(mon, LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(q)
            q.setOnClickListener { filas.removeView(f); nombres.remove(nom); montos.remove(mon); recalcular() }
            filas.addView(f); nombres.add(nom); montos.add(mon); recalcular()
        }
        agregarFila(miNombre); agregarFila(); agregarFila()
        val mas = Button(ctx); mas.text = "+ Agregar persona"; mas.isAllCaps = false
        mas.setOnClickListener { agregarFila() }
        c.addView(mas)
        modo.setOnCheckedChangeListener { _, id ->
            val di = id == rDi.id
            total.visibility = if (di) android.view.View.GONE else android.view.View.VISIBLE
            for (m in montos) m.visibility = if (di) android.view.View.VISIBLE else android.view.View.GONE
            recalcular()
        }
        val propA = CheckBox(ctx)
        propA.text = "Agregar propina 10% a cada monto"
        propA.setOnCheckedChangeListener { _, _ -> recalcular() }
        c.addView(propA)
        propinaAmigo = propA
        val tipA = TextView(ctx)
        tipA.text = "Tip: en cada monto puedes sumar, ej. 8.50+3 (comida + bebida)."
        tipA.textSize = 12f
        c.addView(tipA)

        val nota = TextView(ctx)
        nota.text = "No cambia tus ingresos ni tus gastos. Incluye a quien pagó si también le toca su parte."
        nota.textSize = 12f
        c.addView(nota)

        val sc = ScrollView(ctx); sc.addView(c)
        val dlg = b.setTitle("Cuenta que pagó un amigo").setView(sc)
            .setPositiveButton("Guardar y compartir", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val ns = nombres.map { it.text.toString().trim() }
                val malN = nombres.firstOrNull { it.text.toString().isBlank() }
                val di = modo.checkedRadioButtonId == rDi.id
                val t = leer(total)
                val malM = if (di) montos.firstOrNull { (leer(it) ?: 0.0) <= 0.0 } else null
                when {
                    concepto.text.isBlank() -> concepto.error = "Escribe el lugar o concepto"
                    pagador.text.isBlank() -> pagador.error = "¿Quién pagó?"
                    nombres.size < 2 -> { estado.text = "Agrega al menos 2 personas"; estado.setTextColor(Ui.ROJO) }
                    malN != null -> malN.error = "Escribe el nombre"
                    !di && (t == null || t <= 0.0) -> total.error = "Escribe el total"
                    malM != null -> malM.error = "Monto inválido"
                    else -> {
                        val fa = if (propinaAmigo?.isChecked == true) 1.1 else 1.0
                        val partes = if (di) ns.mapIndexed { i, n -> Pair(n, Math.round((leer(montos[i]) ?: 0.0) * fa * 100) / 100.0) } else {
                            val cent = Math.round((t ?: 0.0) * fa * 100)
                            val cuota = cent / ns.size
                            ns.mapIndexed { i, n -> Pair(n, (cuota + if (i == ns.size - 1) cent - cuota * ns.size else 0L) / 100.0) }
                        }
                        val cuenta = CuentaAmigo(System.currentTimeMillis(), concepto.text.toString().trim(), cal.timeInMillis,
                            pagador.text.toString().trim(), partes)
                        CuentasAmigos.agregar(this, cuenta)
                        dlg.dismiss()
                        vista = "amigos"
                        render()
                        val i = Intent(Intent.ACTION_SEND)
                        i.type = "text/plain"
                        i.putExtra(Intent.EXTRA_TEXT, CuentasAmigos.mensaje(cuenta))
                        startActivity(Intent.createChooser(i, "Compartir la cuenta"))
                    }
                }
            }
        }
        dlg.show()
    }

    // ---------- vista por cobro ----------
    private fun renderCobros() {
        val lista = Deudas.cobros(this)
        val activos = lista.filter { !Deudas.cobroArchivado(this, it.clave) }
        val archivados = lista.filter { Deudas.cobroArchivado(this, it.clave) }
        for (c in activos.sortedWith(compareBy<Cobro> { it.resta <= 0.005 }.thenByDescending { it.fecha })) root.addView(tarjetaCobro(c, false))
        if (archivados.isNotEmpty()) {
            val t = texto("ARCHIVADOS", 12f, Ui.SUB, true)
            t.setPadding(dp(4), dp(18), 0, 0)
            root.addView(t)
            for (c in archivados) root.addView(tarjetaCobro(c, true))
        }
    }

    private fun tarjetaCobro(c: Cobro, archivado: Boolean): LinearLayout {
        val card = tarjeta()
        if (archivado) card.alpha = 0.55f
        val abierto = if (archivado) c.clave in cobrosAbiertos else c.clave !in cobrosAbiertos

        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        val chk = CheckBox(this)
        chk.isChecked = archivado
        chk.setOnClickListener {
            if (chk.isChecked && c.resta > 0.005) {
                AlertDialog.Builder(this, TEMA)
                    .setTitle("Aún faltan ${Fmt.money(c.resta)}")
                    .setMessage("¿Archivar \"${c.concepto.ifBlank { "este cobro" }}\" de todos modos?")
                    .setPositiveButton("Archivar") { _, _ -> Deudas.archivarCobro(this, c.clave, true); render() }
                    .setNegativeButton("Cancelar") { _, _ -> render() }
                    .setOnCancelListener { render() }.show()
            } else { Deudas.archivarCobro(this, c.clave, chk.isChecked); render() }
        }
        fila.addView(chk)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(texto(c.concepto.ifBlank { "Sin descripción" }, 16f, Ui.TXT, true))
        val tipo = when { c.movId != 0L -> "Cuenta dividida"; c.partes.size > 1 -> "Cobro a varios"; else -> c.partes[0].first.nombre }
        col.addView(texto("$tipo · ${df.format(Date(c.fecha))} · total ${Fmt.money(c.total)}", 12f, Ui.SUB))
        fila.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val colR = LinearLayout(this)
        colR.orientation = LinearLayout.VERTICAL
        colR.gravity = Gravity.END
        if (c.resta <= 0.005) colR.addView(texto("Pagado ✓", 15f, Ui.VERDE, true))
        else {
            colR.addView(texto(Fmt.money(c.resta), 17f, NARANJA, true))
            colR.addView(texto("te falta", 11f, Ui.SUB))
        }
        fila.addView(colR)
        fila.setOnClickListener { if (!cobrosAbiertos.remove(c.clave)) cobrosAbiertos.add(c.clave); render() }
        card.addView(fila)

        // barra de lo cobrado
        val frac = if (c.total > 0) (c.cobrado / c.total).toFloat().coerceIn(0f, 1f) else 0f
        val barra = LinearLayout(this)
        barra.orientation = LinearLayout.HORIZONTAL
        val bg = GradientDrawable(); bg.setColor(Ui.PISTA); bg.cornerRadius = dp(3).toFloat()
        barra.background = bg
        val lleno = android.view.View(this)
        val lg = GradientDrawable(); lg.setColor(Ui.VERDE); lg.cornerRadius = dp(3).toFloat()
        lleno.background = lg
        barra.addView(lleno, LinearLayout.LayoutParams(0, dp(6), frac))
        barra.addView(android.view.View(this), LinearLayout.LayoutParams(0, dp(6), 1f - frac))
        val lpB = LinearLayout.LayoutParams(MATCH, dp(6)); lpB.topMargin = dp(8)
        card.addView(barra, lpB)
        card.addView(texto("Cobrado ${Fmt.money(c.cobrado)} de ${Fmt.money(c.total)}", 11f, Ui.SUB))

        if (!abierto) return card

        for ((d, cargo) in c.partes) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            f.setPadding(dp(8), dp(8), 0, dp(8))
            val ci = LinearLayout(this)
            ci.orientation = LinearLayout.VERTICAL
            ci.addView(texto(d.nombre, 14f, Ui.TXT, true))
            val r = c.restaDe(cargo)
            ci.addView(texto("Le toca ${Fmt.money(cargo.monto)}" + if (r <= 0.005) " · pagó ✓" else " · debe ${Fmt.money(r)}",
                12f, if (r <= 0.005) Ui.VERDE else Ui.SUB))
            f.addView(ci, LinearLayout.LayoutParams(0, WRAP, 1f))
            if (r > 0.005) {
                val ab = boton("Abonar", 0xFF2E7D32.toInt())
                ab.setPadding(dp(12), 0, dp(12), 0)
                ab.setOnClickListener { abonar(d, cargo, r) }
                f.addView(ab, LinearLayout.LayoutParams(WRAP, dp(36)))
            }
            f.setOnClickListener { editarCargo(d, cargo) }
            card.addView(f)
        }

        val bots = LinearLayout(this)
        bots.orientation = LinearLayout.HORIZONTAL
        val lpBt = LinearLayout.LayoutParams(MATCH, WRAP); lpBt.topMargin = dp(6)
        bots.layoutParams = lpBt
        if (c.partes.size == 1 && c.movId == 0L) {
            val mas = boton("+ Persona", Ui.PISTA)
            mas.setOnClickListener { agregarAPersonaDelCobro(c) }
            val lp = LinearLayout.LayoutParams(0, dp(40), 1f); lp.marginEnd = dp(6)
            bots.addView(mas, lp)
        }
        val comp = boton("Compartir", 0xFF1E88E5.toInt())
        comp.setOnClickListener {
            when {
                c.movId != 0L -> Division.compartir(this, c.movId)
                c.grupo != 0L -> compartirGrupo(c.grupo)
                else -> compartir(c.partes[0].first)
            }
        }
        bots.addView(comp, LinearLayout.LayoutParams(0, dp(40), 1f))
        val editar = boton("Editar", Ui.PISTA)
        editar.setOnClickListener { editarCobro(c) }
        val lpEd = LinearLayout.LayoutParams(0, dp(40), 1f); lpEd.marginStart = dp(6)
        bots.addView(editar, lpEd)
        card.addView(bots)

        val borrar = texto("Borrar este cobro", 13f, Ui.ROJO)
        borrar.gravity = Gravity.CENTER
        borrar.setPadding(0, dp(12), 0, dp(2))
        borrar.setOnClickListener {
            val abonos = c.cobrado
            val extra = if (c.movId != 0L)
                "\n\nLa \"Cuenta dividida\" sigue en tus movimientos; si también quieres quitarla, bórrala desde ahí."
            else ""
            AlertDialog.Builder(this, TEMA)
                .setTitle("¿Borrar \"${c.concepto.ifBlank { "este cobro" }}\"?")
                .setMessage(
                    "Se quita de Por cobrar junto con sus personas" +
                        (if (abonos > 0.005) " y el registro de sus abonos" else "") +
                        ". Tu disponible no cambia: no se quita ni se pone dinero." + extra
                )
                .setPositiveButton("Borrar") { _, _ -> Deudas.borrarCobro(this, c); render() }
                .setNegativeButton("Cancelar", null).show()
        }
        card.addView(borrar, LinearLayout.LayoutParams(MATCH, WRAP))
        return card
    }

    /** Convierte una deuda suelta en cobro a varios agregándole otra persona con el mismo concepto. */
    private fun agregarAPersonaDelCobro(c: Cobro) {
        val (d0, c0) = c.partes[0]
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val cont = contenedor(ctx)
        val nombre = AutoCompleteTextView(ctx)
        nombre.hint = "Nombre"
        nombre.threshold = 1
        nombre.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(this)))
        cont.addView(nombre)
        val monto = campoMonto(ctx, "Monto ($)", null)
        cont.addView(monto)
        val dlg = b.setTitle("Agregar a \"${c0.concepto.ifBlank { "este cobro" }}\"").setView(cont)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = nombre.text.toString().trim()
                val m = leer(monto)
                when {
                    n.isEmpty() -> nombre.error = "Escribe el nombre"
                    m == null || m <= 0.0 -> monto.error = "Monto inválido"
                    else -> {
                        val grupo = System.currentTimeMillis()
                        // el cargo original pasa a ser parte del nuevo grupo
                        Deudas.editarCargo(this, d0.id, c0.copy(grupo = grupo))
                        Deudas.agregarCargo(this, n, c0.concepto, m, c0.fecha, 0, grupo)
                        dlg.dismiss(); render()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun tarjetaDeudor(d: Deudor): LinearLayout {
        val card = tarjeta()
        if (d.archivado) card.alpha = 0.55f
        val abierto = if (d.archivado) d.id in abiertos else d.id !in abiertos

        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        val chk = CheckBox(this)
        chk.isChecked = d.archivado
        chk.setOnClickListener { cambiarArchivo(d, chk.isChecked) }
        fila.addView(chk)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(texto(d.nombre, 16f, Ui.TXT, true))
        val sub = if (d.abonos.isEmpty()) "Total ${Fmt.money(d.total)}"
        else "Total ${Fmt.money(d.total)} · abonado ${Fmt.money(d.abonado)}"
        col.addView(texto(sub, 12f, Ui.SUB))
        fila.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val p = d.pendiente
        fila.addView(
            if (p <= 0.005) texto("Pagado ✓", 15f, Ui.VERDE, true)
            else texto(Fmt.money(p), 17f, NARANJA, true)
        )
        fila.setOnClickListener {
            if (d.archivado) { if (!abiertos.remove(d.id)) abiertos.add(d.id) }
            else { if (!abiertos.remove(d.id)) abiertos.add(d.id) }
            render()
        }
        fila.setOnLongClickListener { opcionesPersona(d); true }
        card.addView(fila)

        if (!abierto) return card

        // Detalle
        for (c in d.cargos.sortedBy { it.fecha }) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.setPadding(dp(8), dp(6), 0, dp(6))
            val etiqueta = df.format(Date(c.fecha)) + " · " + c.concepto.ifBlank { "Sin descripción" } +
                if (c.movId != 0L) "  🧾" else ""
            f.addView(texto(etiqueta, 13f, Ui.TXT), LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(texto(Fmt.money(c.monto), 13f, Ui.TXT))
            f.setOnClickListener { editarCargo(d, c) }
            card.addView(f)
        }
        for (a in d.abonos.sortedBy { it.fecha }) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.setPadding(dp(8), dp(6), 0, dp(6))
            f.addView(texto(df.format(Date(a.fecha)) + " · Abono", 13f, Ui.VERDE), LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(texto("-" + Fmt.money(a.monto), 13f, Ui.VERDE))
            f.setOnClickListener {
                AlertDialog.Builder(this, TEMA)
                    .setTitle("¿Borrar este abono de ${Fmt.money(a.monto)}?")
                    .setMessage("También se quita el ingreso que se registró en tu cuenta.")
                    .setPositiveButton("Borrar") { _, _ -> Deudas.borrarAbono(this, d.id, a.id); render() }
                    .setNegativeButton("Cancelar", null).show()
            }
            card.addView(f)
        }

        val bots = LinearLayout(this)
        bots.orientation = LinearLayout.HORIZONTAL
        val lpB = LinearLayout.LayoutParams(MATCH, WRAP); lpB.topMargin = dp(8)
        bots.layoutParams = lpB
        if (p > 0.005) {
            val ab = boton("Abonar", 0xFF2E7D32.toInt())
            ab.setOnClickListener { abonar(d) }
            bots.addView(ab, LinearLayout.LayoutParams(0, dp(40), 1f))
        }
        val mas = boton("+ Cargo", Ui.PISTA)
        mas.setOnClickListener { nuevaDeuda(d.nombre) }
        val lpM = LinearLayout.LayoutParams(0, dp(40), 1f); lpM.marginStart = dp(6); lpM.marginEnd = dp(6)
        bots.addView(mas, lpM)
        val comp = boton("Compartir", 0xFF1E88E5.toInt())
        comp.setOnClickListener { compartir(d) }
        bots.addView(comp, LinearLayout.LayoutParams(0, dp(40), 1f))
        card.addView(bots)
        return card
    }

    // ---------- acciones ----------
    private fun cambiarArchivo(d: Deudor, archivar: Boolean) {
        if (archivar && d.pendiente > 0.005) {
            AlertDialog.Builder(this, TEMA)
                .setTitle("${d.nombre} aún debe ${Fmt.money(d.pendiente)}")
                .setMessage("¿Archivar de todos modos?")
                .setPositiveButton("Archivar") { _, _ -> Deudas.archivar(this, d.id, true); render() }
                .setNegativeButton("Cancelar") { _, _ -> render() }
                .setOnCancelListener { render() }
                .show()
        } else {
            Deudas.archivar(this, d.id, archivar)
            render()
        }
    }

    private fun nuevaDeuda(nombrePre: String?) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val c = contenedor(ctx)
        val nombre = AutoCompleteTextView(ctx)
        nombre.hint = "¿Quién te debe?"
        nombre.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        nombre.threshold = 1
        nombre.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(this)))
        if (nombrePre != null) nombre.setText(nombrePre)
        c.addView(nombre)
        val concepto = EditText(ctx)
        concepto.hint = "Concepto (ej. Audífonos, préstamo)"
        concepto.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        c.addView(concepto)
        val monto = campoMonto(ctx, "Monto ($)", null)
        c.addView(monto)
        val cal = Calendar.getInstance()
        c.addView(botonFecha(ctx, cal))
        val nota = TextView(ctx)
        nota.text = "Esto no se registra como gasto: solo anota lo que te deben."
        nota.textSize = 12f
        nota.setPadding(0, dp(6), 0, 0)
        c.addView(nota)

        val dlg = b.setTitle(if (nombrePre != null) "Nuevo cargo a $nombrePre" else "Nueva deuda").setView(c)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = nombre.text.toString().trim()
                val m = leer(monto)
                when {
                    n.isEmpty() -> nombre.error = "Escribe el nombre"
                    m == null || m <= 0.0 -> monto.error = "Monto inválido"
                    else -> {
                        Deudas.agregarCargo(this, n, concepto.text.toString().trim(), m, cal.timeInMillis, 0)
                        dlg.dismiss()
                        render()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun compartirGrupo(grupo: Long) {
        val txt = Deudas.mensajeGrupo(this, grupo) ?: return
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, txt)
        startActivity(Intent.createChooser(i, "Compartir el cobro"))
    }

    /** Un mismo cobro para varias personas (rifa, cooperacha, ventas…). No es un gasto tuyo. */
    private fun cobroVarios() {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val c = contenedor(ctx)
        val concepto = EditText(ctx)
        concepto.hint = "Concepto (ej. Rifa navideña, cooperacha)"
        concepto.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        c.addView(concepto)
        val cal = Calendar.getInstance()
        c.addView(botonFecha(ctx, cal))

        val grupoModo = android.widget.RadioGroup(ctx)
        val rMismo = android.widget.RadioButton(ctx); rMismo.text = "Mismo monto a cada uno"; rMismo.id = android.view.View.generateViewId()
        val rTotal = android.widget.RadioButton(ctx); rTotal.text = "Repartir un total en partes iguales"; rTotal.id = android.view.View.generateViewId()
        val rCada = android.widget.RadioButton(ctx); rCada.text = "Un monto distinto por persona"; rCada.id = android.view.View.generateViewId()
        grupoModo.addView(rMismo); grupoModo.addView(rTotal); grupoModo.addView(rCada)
        grupoModo.check(rMismo.id)
        c.addView(grupoModo)

        val monto = campoMonto(ctx, "Monto por persona ($)", null)
        c.addView(monto)
        val estado = TextView(ctx)
        estado.textSize = 13f
        estado.setPadding(0, dp(6), 0, dp(6))
        c.addView(estado)

        val filas = LinearLayout(ctx)
        filas.orientation = LinearLayout.VERTICAL
        c.addView(filas)
        val nombres = mutableListOf<AutoCompleteTextView>()
        val montos = mutableListOf<EditText>()

        fun recalcular() {
            val n = nombres.size
            val m = leer(monto) ?: 0.0
            estado.setTextColor(Ui.SUB)
            val f = if (propinaVarios?.isChecked == true) 1.1 else 1.0
            val conProp = if (f > 1.0) " (con propina)" else ""
            estado.text = when (grupoModo.checkedRadioButtonId) {
                rMismo.id -> "$n personas × ${Fmt.money(m * f)} = ${Fmt.money(m * f * n)}$conProp"
                rTotal.id -> if (n > 0) "${Fmt.money(m * f)} ÷ $n = ${Fmt.money(m * f / n)} cada uno$conProp" else ""
                else -> "Total: ${Fmt.money(montos.sumOf { leer(it) ?: 0.0 } * f)}$conProp"
            }
        }
        val vigilante = object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { recalcular() }
        }
        monto.addTextChangedListener(vigilante)

        fun agregarFila() {
            val f = LinearLayout(ctx)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            val nom = AutoCompleteTextView(ctx)
            nom.hint = "Nombre"
            nom.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            nom.threshold = 1
            nom.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(this)))
            val mon = campoMonto(ctx, "$", null)
            mon.addTextChangedListener(vigilante)
            mon.visibility = if (grupoModo.checkedRadioButtonId == rCada.id) android.view.View.VISIBLE else android.view.View.GONE
            val quitar = TextView(ctx)
            quitar.text = "✕"; quitar.textSize = 18f
            quitar.setPadding(dp(10), 0, dp(4), 0)
            f.addView(nom, LinearLayout.LayoutParams(0, WRAP, 1.4f))
            f.addView(mon, LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(quitar)
            quitar.setOnClickListener {
                filas.removeView(f); nombres.remove(nom); montos.remove(mon); recalcular()
            }
            filas.addView(f); nombres.add(nom); montos.add(mon)
            recalcular()
        }
        agregarFila(); agregarFila()
        val mas = Button(ctx)
        mas.text = "+ Agregar persona"
        mas.isAllCaps = false
        mas.setOnClickListener { agregarFila() }
        c.addView(mas)

        grupoModo.setOnCheckedChangeListener { _, id ->
            val cada = id == rCada.id
            monto.visibility = if (cada) android.view.View.GONE else android.view.View.VISIBLE
            monto.hint = if (id == rTotal.id) "Total a repartir ($)" else "Monto por persona ($)"
            for (m in montos) m.visibility = if (cada) android.view.View.VISIBLE else android.view.View.GONE
            recalcular()
        }

        val propina = CheckBox(ctx)
        propina.text = "Agregar propina 10% a cada monto"
        propina.setOnCheckedChangeListener { _, _ -> recalcular() }
        c.addView(propina)
        propinaVarios = propina
        val tip = TextView(ctx)
        tip.text = "Tip: en cada monto puedes sumar, ej. 8.50+3 (comida + bebida)."
        tip.textSize = 12f
        c.addView(tip)

        val nota = TextView(ctx)
        nota.text = "No se registra como gasto tuyo: solo anota lo que te debe cada persona."
        nota.textSize = 12f
        c.addView(nota)

        val scroll = ScrollView(ctx); scroll.addView(c)
        val dlg = b.setTitle("Cobro a varios").setView(scroll)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val ns = nombres.map { it.text.toString().trim() }
                val malNombre = nombres.firstOrNull { it.text.toString().isBlank() }
                val m = leer(monto)
                val cada = grupoModo.checkedRadioButtonId == rCada.id
                val malMonto = if (cada) montos.firstOrNull { (leer(it) ?: 0.0) <= 0.0 } else null
                when {
                    concepto.text.isBlank() -> concepto.error = "Escribe el concepto"
                    nombres.isEmpty() -> { estado.text = "Agrega al menos una persona"; estado.setTextColor(Ui.ROJO) }
                    malNombre != null -> malNombre.error = "Escribe el nombre"
                    !cada && (m == null || m <= 0.0) -> monto.error = "Monto inválido"
                    malMonto != null -> malMonto.error = "Monto inválido"
                    else -> {
                        val grupo = System.currentTimeMillis()
                        val fp = if (propinaVarios?.isChecked == true) 1.1 else 1.0
                        val montosBase: List<Double> = when (grupoModo.checkedRadioButtonId) {
                            rMismo.id -> ns.map { m ?: 0.0 }
                            rTotal.id -> {
                                // reparte en centavos exactos; el resto va al último
                                val cent = Math.round((m ?: 0.0) * 100)
                                val cuota = cent / ns.size
                                ns.indices.map { i -> (cuota + if (i == ns.size - 1) cent - cuota * ns.size else 0L) / 100.0 }
                            }
                            else -> montos.map { leer(it) ?: 0.0 }
                        }
                        val montosFinales = montosBase.map { Math.round(it * fp * 100) / 100.0 }
                        ns.forEachIndexed { i, n ->
                            Deudas.agregarCargo(this, n, concepto.text.toString().trim(), montosFinales[i], cal.timeInMillis, 0, grupo)
                        }
                        dlg.dismiss()
                        render()
                        AlertDialog.Builder(this, TEMA)
                            .setTitle("Cobro guardado ✓")
                            .setMessage("¿Mandar el detalle a todos por WhatsApp? Puedes escoger varios contactos o el grupo.")
                            .setPositiveButton("Compartir") { _, _ -> compartirGrupo(grupo) }
                            .setNegativeButton("Ahora no", null).show()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun editarCargo(d: Deudor, c: Cargo) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val cont = contenedor(ctx)
        val concepto = EditText(ctx)
        concepto.hint = "Concepto"
        concepto.setText(c.concepto)
        cont.addView(concepto)
        val monto = campoMonto(ctx, "Monto ($)", c.monto)
        cont.addView(monto)
        if (c.movId != 0L) {
            val t = TextView(ctx)
            t.text = "Viene de una cuenta dividida. Si cambias el monto, también se ajusta lo que pagaste por los demás."
            t.textSize = 12f
            t.setPadding(0, dp(6), 0, 0)
            cont.addView(t)
            val comp = Button(ctx)
            comp.text = "Compartir la cuenta completa"
            comp.isAllCaps = false
            comp.setOnClickListener { Division.compartir(this, c.movId) }
            cont.addView(comp)
        }
        if (c.grupo != 0L) {
            val comp = Button(ctx)
            comp.text = "Compartir el cobro completo"
            comp.isAllCaps = false
            comp.setOnClickListener { compartirGrupo(c.grupo) }
            cont.addView(comp)
        }
        val dlg = b.setTitle("Cargo de ${d.nombre}").setView(cont)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null)
            .setNeutralButton("Borrar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val m = leer(monto)
                if (m == null || m <= 0.0) monto.error = "Monto inválido"
                else {
                    Deudas.editarCargo(this, d.id, c.copy(concepto = concepto.text.toString().trim(), monto = m))
                    dlg.dismiss(); render()
                }
            }
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                Deudas.borrarCargo(this, d.id, c.id)
                dlg.dismiss(); render()
            }
        }
        dlg.show()
    }

    private fun abonar(d: Deudor, cargo: Cargo? = null, restaCargo: Double? = null) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val cont = contenedor(ctx)
        val monto = campoMonto(ctx, "¿Cuánto te abonó?", restaCargo ?: d.pendiente)
        cont.addView(monto)
        val lbl = TextView(ctx)
        lbl.text = "¿A dónde entra el dinero?"
        lbl.textSize = 12f
        lbl.setPadding(0, dp(10), 0, 0)
        cont.addView(lbl)
        val cuentas = Fuentes.cuentas(this)
        val sp = Selector.crear(ctx, cuentas.map { it.etiqueta() })
        val iEf = cuentas.indexOfFirst { it.id == Fuentes.EFECTIVO }
        if (iEf >= 0) sp.setSelection(iEf)
        cont.addView(sp)
        val cal = Calendar.getInstance()
        cont.addView(botonFecha(ctx, cal))
        val nota = TextView(ctx)
        nota.text = "Se registra como ingreso en esa cuenta."
        nota.textSize = 12f
        cont.addView(nota)

        val titulo = "Abono de ${d.nombre}" + if (cargo != null && cargo.concepto.isNotBlank()) " · ${cargo.concepto}" else ""
        val dlg = b.setTitle(titulo).setView(cont)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val m = leer(monto)
                val cuenta = cuentas.getOrNull(sp.selectedItemPosition)
                when {
                    m == null || m <= 0.0 -> monto.error = "Monto inválido"
                    cuenta == null -> monto.error = "No tienes cuentas"
                    else -> {
                        Deudas.abonar(this, d.id, m, cal.timeInMillis, cuenta.id, cargo?.id ?: 0)
                        dlg.dismiss()
                        val act = Deudas.buscar(this, d.id)
                        // ¿Se completó el cobro?
                        val cobro = if (cargo != null) Deudas.cobros(this).firstOrNull { cb -> cb.partes.any { it.second.id == cargo.id } } else null
                        if (cobro != null && cobro.resta <= 0.005) {
                            AlertDialog.Builder(this, TEMA)
                                .setTitle("¡\"${cobro.concepto.ifBlank { "Este cobro" }}\" ya está pagado! 🎉")
                                .setMessage("¿Archivarlo y mandarlo al final de la lista?")
                                .setPositiveButton("Sí, archivar") { _, _ -> Deudas.archivarCobro(this, cobro.clave, true); render() }
                                .setNegativeButton("Ahora no") { _, _ -> render() }
                                .show()
                        } else if (cargo == null && act != null && act.pendiente <= 0.005) {
                            AlertDialog.Builder(this, TEMA)
                                .setTitle("¡${d.nombre} ya pagó todo! 🎉")
                                .setMessage("¿Marcarlo como pagado y mandarlo al final de la lista?")
                                .setPositiveButton("Sí, archivar") { _, _ -> Deudas.archivar(this, d.id, true); render() }
                                .setNegativeButton("Ahora no") { _, _ -> render() }
                                .show()
                        }
                        render()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun opcionesPersona(d: Deudor) {
        AlertDialog.Builder(this, TEMA)
            .setTitle(d.nombre)
            .setItems(arrayOf("Cambiar nombre", "Borrar persona y su historial",
                if (d.telefono.isBlank()) "Asignar número de WhatsApp" else "Cambiar número (${d.telefono})")) { _, i ->
                if (i == 2) { elegirNumero(d.id); return@setItems }
                if (i == 0) {
                    val b = AlertDialog.Builder(this, TEMA)
                    val e = EditText(b.context)
                    e.setText(d.nombre)
                    val c = contenedor(b.context); c.addView(e)
                    b.setTitle("Cambiar nombre").setView(c)
                        .setPositiveButton("Guardar") { _, _ ->
                            if (e.text.isNotBlank()) Deudas.renombrar(this, d.id, e.text.toString())
                            render()
                        }.setNegativeButton("Cancelar", null).show()
                } else {
                    AlertDialog.Builder(this, TEMA)
                        .setTitle("¿Borrar a ${d.nombre}?")
                        .setMessage("Se borran sus cargos. Los abonos que ya registraste como ingreso se quedan en tus movimientos.")
                        .setPositiveButton("Borrar") { _, _ -> Deudas.borrarDeudor(this, d.id); render() }
                        .setNegativeButton("Cancelar", null).show()
                }
            }.show()
    }

    private fun compartir(d: Deudor) {
        val num = Deudas.numeroWhatsApp(d.telefono)
        if (num != null) {
            // tiene número: abre directo su chat de WhatsApp
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/$num?text=" +
                    java.net.URLEncoder.encode(Deudas.mensaje(d), "UTF-8"))))
                return
            } catch (_: Exception) {}
        }
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, Deudas.mensaje(d))
        startActivity(Intent.createChooser(i, "Enviar detalle a ${d.nombre}"))
    }

    // ---------- número de WhatsApp de cada persona ----------
    private var numeroPara: Long = 0
    private val REQ_CONTACTO = 52

    private fun elegirNumero(deudorId: Long) {
        AlertDialog.Builder(this, TEMA)
            .setTitle("Número de WhatsApp")
            .setItems(arrayOf("Escoger de mis contactos", "Escribirlo")) { _, i ->
                if (i == 0) {
                    numeroPara = deudorId
                    try {
                        startActivityForResult(Intent(Intent.ACTION_PICK, android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI), REQ_CONTACTO)
                    } catch (e: Exception) { Telefonos.pedirAMano(this, deudorId) { render() } }
                } else Telefonos.pedirAMano(this, deudorId) { render() }
            }.show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_CONTACTO) return
        val uri = data?.data
        if (resultCode == RESULT_OK && uri != null) Telefonos.leerDeContacto(this, uri)?.let { Deudas.asignarTelefono(this, numeroPara, it) }
        render()
    }
}
