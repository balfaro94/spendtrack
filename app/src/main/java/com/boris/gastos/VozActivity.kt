package com.boris.gastos

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** Asistente por voz: "gasté 50 en efectivo para comprar zapatos", "me pagaron", "pagué 55 a la tarjeta negra". */
class VozActivity : Activity() {

    private class Borrador {
        var tipo: String? = null
        var monto: Double? = null
        var fuente: Fuente? = null
        var destino: Fuente? = null
        var cat: Categoria? = null
        var nota: String? = null
        var deudor: Deudor? = null
        var preguntoNota = false
    }

    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var entrada: EditText
    private var tts: TextToSpeech? = null
    private var ttsListo = false
    private var b = Borrador()
    private var esperando: String? = null   // tipo, monto, fuente, destino, categoria, nota, quien, confirmar, mas
    private var escucharDespues = true
    private val REQ_VOZ = 31
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG

        val fondo = android.widget.FrameLayout(this)
        fondo.setBackgroundColor(0x99000000.toInt())
        fondo.setOnClickListener { finish() }
        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        val gb = GradientDrawable()
        gb.setColor(Ui.BG)
        gb.cornerRadii = floatArrayOf(dp(24).toFloat(), dp(24).toFloat(), dp(24).toFloat(), dp(24).toFloat(), 0f, 0f, 0f, 0f)
        raiz.background = gb
        raiz.isClickable = true   // que tocar dentro no cierre
        raiz.setPadding(dp(16), dp(16), dp(16), dp(12))

        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = texto("‹", 26f, Ui.TXT, true)
        atras.setPadding(dp(4), 0, dp(14), 0)
        atras.text = "✕"
        atras.textSize = 20f
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Asistente de voz", 20f, Ui.TXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val abrir = texto("Abrir app", 13f, Ui.SUB)
        abrir.setPadding(dp(8), dp(6), dp(8), dp(6))
        abrir.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }
        cab.addView(abrir)
        raiz.addView(cab)

        scroll = ScrollView(this)
        chat = LinearLayout(this)
        chat.orientation = LinearLayout.VERTICAL
        chat.setPadding(0, dp(8), 0, dp(8))
        scroll.addView(chat)
        raiz.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        entrada = EditText(this)
        entrada.hint = "O escríbelo aquí…"
        entrada.setTextColor(Ui.TXT)
        entrada.setHintTextColor(Ui.SUB)
        entrada.imeOptions = EditorInfo.IME_ACTION_SEND
        entrada.setSingleLine()
        entrada.setOnEditorActionListener { _, _, _ -> enviarTexto(); true }
        fila.addView(entrada, LinearLayout.LayoutParams(0, WRAP, 1f))
        val enviar = boton("➤", Ui.PISTA)
        enviar.setOnClickListener { enviarTexto() }
        fila.addView(enviar, LinearLayout.LayoutParams(dp(48), dp(48)))
        val mic = android.widget.ImageView(this)
        mic.setImageResource(R.drawable.ic_mic)
        mic.setPadding(dp(16), dp(16), dp(16), dp(16))
        val gm = GradientDrawable(); gm.shape = GradientDrawable.OVAL; gm.setColor(Ui.ACENTO)
        mic.background = gm
        mic.contentDescription = "Hablar"
        mic.setOnClickListener { escucharDespues = true; escuchar() }
        val lpM = LinearLayout.LayoutParams(dp(60), dp(60)); lpM.marginStart = dp(8)
        fila.addView(mic, lpM)
        raiz.addView(fila)
        val alto = (resources.displayMetrics.heightPixels * 0.62).toInt()
        val lpR = android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, alto)
        lpR.gravity = Gravity.BOTTOM
        fondo.addView(raiz, lpR)
        setContentView(fondo)

        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("es", "US"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts?.setLanguage(Locale("es"))
                ttsListo = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == "preg" && escucharDespues) runOnUiThread { escuchar() }
                    }
                })
            }
            decir("¡Hola! Dime qué registro. Por ejemplo: gasté 50 dólares en efectivo para comprar zapatos.", preguntar = true)
        }
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown()
        super.onDestroy()
    }

    // ---------- UI ----------
    private fun dp(v: Int) = Ui.dp(this, v)

    private fun texto(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s; t.textSize = size; t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun boton(s: String, color: Int): Button {
        val bt = Button(this)
        bt.text = s; bt.isAllCaps = false; bt.setTextColor(Ui.TXT)
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(30).toFloat()
        bt.background = g
        return bt
    }

    private fun burbuja(s: String, mia: Boolean) {
        val t = texto(s, 15f, Ui.TXT)
        val g = GradientDrawable()
        g.setColor(if (mia) 0xFF00695C.toInt() else Ui.CARD)
        g.cornerRadius = dp(16).toFloat()
        t.background = g
        t.setPadding(dp(14), dp(10), dp(14), dp(10))
        val lp = LinearLayout.LayoutParams(WRAP, WRAP)
        lp.topMargin = dp(8)
        lp.gravity = if (mia) Gravity.END else Gravity.START
        if (mia) lp.marginStart = dp(48) else lp.marginEnd = dp(48)
        chat.addView(t, lp)
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun decir(s: String, preguntar: Boolean) {
        burbuja(s, false)
        if (ttsListo) {
            tts?.speak(s.replace("$", ""), TextToSpeech.QUEUE_FLUSH, null, if (preguntar) "preg" else "info")
        } else if (preguntar && escucharDespues) {
            escuchar()
        }
    }

    private fun escuchar() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        val l = Locale.getDefault()
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (l.language == "es") l.toLanguageTag() else "es-419")
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Te escucho…")
        try {
            startActivityForResult(i, REQ_VOZ)
        } catch (e: ActivityNotFoundException) {
            escucharDespues = false
            burbuja("Tu teléfono no tiene reconocimiento de voz disponible. Puedes escribirlo abajo.", false)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_VOZ) return
        val t = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (resultCode != RESULT_OK || t.isNullOrBlank()) {
            escucharDespues = false   // si no dijiste nada, no insiste; toca el micrófono para seguir
            return
        }
        escucharDespues = true
        recibir(t)
    }

    private fun enviarTexto() {
        val t = entrada.text.toString().trim()
        if (t.isEmpty()) return
        entrada.setText("")
        escucharDespues = false
        recibir(t)
    }

    // ---------- conversación ----------
    private fun fuentes() = Fuentes.lista(this)
    private fun cuentaEfectivo(): Fuente? = fuentes().firstOrNull { it.id == Fuentes.EFECTIVO } ?: fuentes().firstOrNull { !it.esCredito }

    private fun recibir(texto: String) {
        burbuja(texto, true)
        val fs = fuentes()
        val cats = Categorias.lista(this)

        // "nada", "adiós", "olvídalo", "cancela"… funciona en cualquier momento
        val salir = Interprete.esSalida(texto) && Interprete.monto(texto) == null
        val notaOpcional = esperando == "nota" && b.cat?.notaObligatoria != true
        if (salir && !notaOpcional) {
            if (esperando == null || esperando == "mas") { despedirse(); return }
            b = Borrador()
            pregunta("mas", "Ok, lo olvido y no guardo nada. ¿Quieres registrar otra cosa?")
            return
        }
        when (esperando) {
            null, "mas" -> {
                if (esperando == "mas" && Interprete.esNo(texto) && Interprete.monto(texto) == null) {
                    despedirse(); return
                }
                b = Borrador()
                llenarDesde(texto, fs, cats)
            }
            "tipo" -> {
                val t = Interprete.norm(texto)
                b.tipo = when {
                    t.contains("ingreso") || t.contains("me pagaron") || t.contains("entro") -> "ingreso"
                    t.contains("tarjeta") && t.contains("pago") -> "pago"
                    t.contains("gasto") || t.contains("egreso") -> "gasto"
                    else -> Interprete.tipo(texto, fs)
                }
                llenarDesde(texto, fs, cats, soloFaltantes = true)
            }
            "monto" -> b.monto = Interprete.monto(texto)?.first
            "fuente" -> b.fuente = Interprete.fuente(texto, fs, soloCuentas = b.tipo != "gasto")?.first
            "destino" -> b.destino = Interprete.fuente(texto, fs, soloCredito = true)?.first
            "categoria" -> b.cat = Interprete.categoria(texto, cats) ?: cats.firstOrNull { Interprete.norm(texto).contains(Interprete.norm(it.nombre)) }
            "nota" -> {
                b.preguntoNota = true
                val req = b.cat?.notaObligatoria == true
                val sinNota = Interprete.esNo(texto) || Interprete.esSalida(texto) || Interprete.norm(texto).contains("sin nota")
                val v = Interprete.valorDespues(texto).ifEmpty { texto.trim() }
                b.nota = if (!req && sinNota) "" else v.replaceFirstChar { it.uppercase() }
            }
            "quien" -> {
                b.deudor = Interprete.deudor(texto, Deudas.lista(this).filter { it.pendiente > 0.005 })
                if (b.deudor == null) b.nota = texto.trim().replaceFirstChar { it.uppercase() }
                if (b.monto == null) b.monto = Interprete.monto(texto)?.first
            }
            "confirmar", "corregir" -> {
                if (esperando == "confirmar" && Interprete.esSi(texto)) { guardar(); return }
                // "no, la nota está mal" → pregunta solo ese dato; "no" solo → pregunta qué cambiar;
                // cualquier otra cosa → la toma como corrección
                val campo = Interprete.campoMencionado(texto)
                val valor = Interprete.valorDespues(texto)
                when {
                    campo != null && valor.isEmpty() -> { preguntarCampo(campo); return }
                    Interprete.esNo(texto) && campo == null && Interprete.norm(texto).split(" ").size <= 3 -> {
                        pregunta("corregir", "¿Qué cambio: el monto, la categoría, con qué pagaste o la nota? Si prefieres, di cancelar.")
                        return
                    }
                    else -> corregir(texto, campo, valor, fs, cats)
                }
            }
        }
        siguiente()
    }

    private fun llenarDesde(texto: String, fs: List<Fuente>, cats: List<Categoria>, soloFaltantes: Boolean = false) {
        if (b.tipo == null) b.tipo = Interprete.tipo(texto, fs)
        val m = Interprete.monto(texto)
        if (b.monto == null) b.monto = m?.first
        var termFuente: String? = null
        when (b.tipo) {
            "pago" -> {
                val d = Interprete.fuente(texto, fs, soloCredito = true)
                if (b.destino == null) { b.destino = d?.first }
                termFuente = d?.second
                val desde = Interprete.fuente(texto.replace(d?.second ?: "\u0000", " "), fs, soloCuentas = true)
                if (b.fuente == null) b.fuente = desde?.first
            }
            "ingreso" -> {
                val f = Interprete.fuente(texto, fs, soloCuentas = true)
                if (b.fuente == null) b.fuente = f?.first
                termFuente = f?.second
                if (b.deudor == null) b.deudor = Interprete.deudor(texto, Deudas.lista(this).filter { it.pendiente > 0.005 })
            }
            else -> {
                val f = Interprete.fuente(texto, fs)
                if (b.fuente == null) b.fuente = f?.first
                termFuente = f?.second
                if (b.cat == null) b.cat = Interprete.categoria(texto, cats)
            }
        }
        if (b.nota.isNullOrEmpty() && !soloFaltantes || b.nota.isNullOrEmpty()) {
            val n = Interprete.nota(texto, m?.second, termFuente)
            if (n.isNotEmpty()) b.nota = n
        }
        if (b.tipo == "gasto" && b.cat == null && !b.nota.isNullOrEmpty()) b.cat = Interprete.categoria(b.nota!!, cats)
    }

    private fun listaFuentes(credito: Boolean?, cuentas: Boolean): String {
        val l = fuentes().filter { (credito == null || it.esCredito == credito) && (!cuentas || !it.esCredito) }
        return l.joinToString(", ") { it.nombre }
    }

    private fun siguiente() {
        val cats = Categorias.lista(this)
        when (b.tipo) {
            null -> pregunta("tipo", "¿Fue un gasto, un ingreso o un pago a tu tarjeta?")
            "gasto" -> when {
                b.monto == null -> pregunta("monto", "¿Cuánto gastaste?")
                b.fuente == null -> pregunta("fuente", "¿Con qué pagaste? ${listaFuentes(null, false)}.")
                b.cat == null -> pregunta("categoria", "¿En qué categoría lo pongo? ${cats.joinToString(", ") { it.nombre }}.")
                b.nota.isNullOrEmpty() && b.cat?.notaObligatoria == true -> pregunta("nota", "¿En qué fue el gasto? Es obligatorio para ${b.cat?.nombre}.")
                b.nota.isNullOrEmpty() && !b.preguntoNota -> pregunta("nota", "¿Qué compraste? Si no quieres nota, di nada.")
                else -> confirmar()
            }
            "pago" -> {
                if (b.fuente == null) b.fuente = cuentaEfectivo()
                when {
                    fuentes().none { it.esCredito } -> { esperando = null; decir("No tienes tarjetas de crédito registradas. Agrégalas en Fuentes y tarjetas.", preguntar = false) }
                    b.destino == null -> pregunta("destino", "¿A qué tarjeta le pagaste? ${listaFuentes(true, false)}.")
                    b.monto == null -> pregunta("monto", "¿Cuánto le pagaste a ${b.destino?.nombre}?")
                    else -> confirmar()
                }
            }
            "ingreso" -> {
                if (b.fuente == null) b.fuente = cuentaEfectivo()
                when {
                    b.deudor == null && b.nota.isNullOrEmpty() -> pregunta("quien", "¿Quién te pagó o de qué fue?")
                    b.monto == null -> pregunta("monto", if (b.deudor != null) "¿Cuánto te pagó ${b.deudor?.nombre}?" else "¿Cuánto te pagaron?")
                    else -> confirmar()
                }
            }
        }
    }

    private fun despedirse() {
        escucharDespues = false
        esperando = null
        b = Borrador()
        decir("¡Listo! Hasta luego.", preguntar = false)
        chat.postDelayed({ finish() }, 1500)
    }

    private fun preguntarCampo(campo: String) {
        val cats = Categorias.lista(this)
        when (campo) {
            "nota" -> pregunta("nota", "¿Cuál es la nota correcta?")
            "monto" -> pregunta("monto", "¿Cuál es el monto correcto?")
            "categoria" -> pregunta("categoria", "¿En qué categoría va? ${cats.joinToString(", ") { it.nombre }}.")
            else -> if (b.tipo == "pago") pregunta("destino", "¿A qué tarjeta? ${listaFuentes(true, false)}.")
            else pregunta("fuente", "¿Con qué fue? ${listaFuentes(if (b.tipo == "gasto") null else false, b.tipo != "gasto")}.")
        }
    }

    /** Aplica lo que el usuario corrigió y vuelve a confirmar. */
    private fun corregir(texto: String, campo: String?, valor: String, fs: List<Fuente>, cats: List<Categoria>) {
        val fuente = valor.ifEmpty { texto }
        var algo = false
        if (campo == "nota") { b.nota = valor.ifEmpty { texto.trim() }.replaceFirstChar { it.uppercase() }; algo = true }
        else {
            Interprete.monto(fuente)?.let { b.monto = it.first; algo = true }
            if (b.tipo == "pago") Interprete.fuente(fuente, fs, soloCredito = true)?.let { b.destino = it.first; algo = true }
            else Interprete.fuente(fuente, fs, soloCuentas = b.tipo != "gasto")?.let { b.fuente = it.first; algo = true }
            if (b.tipo == "gasto") Interprete.categoria(fuente, cats)?.let { if (campo == "categoria" || it != b.cat) { b.cat = it; algo = true } }
        }
        // Si no reconoció nada, lo que dijo es la nota nueva (ej. "dinero que le llevé")
        if (!algo) {
            val limpio = texto.trim().removePrefix("no,").removePrefix("No,").removePrefix("no ").removePrefix("No ").trim()
            b.nota = limpio.replaceFirstChar { it.uppercase() }
        }
        b.preguntoNota = true
        siguiente()
    }

    private fun pregunta(campo: String, s: String) {
        esperando = campo
        decir(s, preguntar = true)
    }

    private fun confirmar() {
        val m = Fmt.money(b.monto ?: 0.0)
        val s = when (b.tipo) {
            "gasto" -> "Gasto de $m con ${b.fuente?.nombre}, en ${b.cat?.nombre}" + (if (!b.nota.isNullOrEmpty()) ": ${b.nota}" else "") + ". ¿Lo guardo?"
            "pago" -> "Pago de $m a ${b.destino?.nombre}, desde ${b.fuente?.nombre ?: "otra cuenta"}. ¿Lo guardo?"
            else -> if (b.deudor != null) "Abono de ${b.deudor?.nombre} por $m a ${b.fuente?.nombre}. Le quedaría debiendo ${Fmt.money((b.deudor!!.pendiente - (b.monto ?: 0.0)).coerceAtLeast(0.0))}. ¿Lo guardo?"
            else "Ingreso de $m a ${b.fuente?.nombre}" + (if (!b.nota.isNullOrEmpty()) ": ${b.nota}" else "") + ". ¿Lo guardo?"
        }
        pregunta("confirmar", s)
    }

    private fun guardar() {
        val ahora = System.currentTimeMillis()
        val monto = b.monto ?: return
        when (b.tipo) {
            "gasto" -> {
                val m = Movimiento(ahora, "gasto", monto, b.cat?.nombre ?: "", b.nota ?: "", ahora, b.fuente?.id ?: Fuentes.EFECTIVO)
                Store.add(this, m)
                Dialogos.avisarMeta(this, m)
            }
            "pago" -> Store.add(this, Movimiento(ahora, "pago", monto, "", b.nota ?: "", ahora, b.fuente?.id ?: "", b.destino?.id ?: ""))
            else -> {
                val d = b.deudor
                val cuenta = b.fuente?.id ?: Fuentes.EFECTIVO
                if (d != null) Deudas.abonar(this, d.id, monto, ahora, cuenta)
                else Store.add(this, Movimiento(ahora, "ingreso", monto, "", b.nota ?: "", ahora, cuenta))
            }
        }
        b = Borrador()
        pregunta("mas", "Guardado ✓. ¿Algo más?")
    }
}
