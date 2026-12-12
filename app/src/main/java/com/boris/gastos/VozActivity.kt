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
        if (intent.getBooleanExtra("desdeWidget", false)) Modo.practica = false
        if (!Licencia.activada(this)) {
            startActivity(android.content.Intent(this, ActivacionActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            finish(); return
        }
        Ui.ventana(this)
        window.statusBarColor = 0x55000000
        window.navigationBarColor = 0x00000000

        val fondo = android.widget.FrameLayout(this)
        fondo.setBackgroundColor(0x55000000)
        fondo.setOnClickListener { finish() }
        val raiz = LinearLayout(this)
        raiz.orientation = LinearLayout.VERTICAL
        val gb = GradientDrawable()
        gb.setColor(if (Ui.paleta.claro) (Ui.BG and 0x00FFFFFF) or 0xF2000000.toInt() else 0xE6161B21.toInt())   // medio transparente
        gb.cornerRadius = dp(28).toFloat()              // redondeado en las 4 esquinas
        gb.setStroke(dp(1), 0x33FFFFFF)                 // borde sutil
        raiz.background = gb
        raiz.elevation = dp(12).toFloat()
        raiz.clipToOutline = true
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
        val bVoz = texto("Voz", 13f, Ui.SUB)
        bVoz.setPadding(dp(8), dp(6), dp(8), dp(6))
        bVoz.setOnClickListener { menuVoz() }
        cab.addView(bVoz, 1)
        raiz.addView(cab)

        scroll = ScrollView(this)
        chat = LinearLayout(this)
        chat.orientation = LinearLayout.VERTICAL
        chat.setPadding(0, dp(8), 0, dp(8))
        scroll.addView(chat)
        raiz.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))

        // Caja para escribir al estilo de un chat: texto arriba, botones abajo a la derecha
        val caja = LinearLayout(this)
        caja.orientation = LinearLayout.VERTICAL
        val gc = GradientDrawable()
        gc.setColor(Ui.CAMPO)
        gc.setStroke(dp(1), 0x33FFFFFF)
        gc.cornerRadius = dp(22).toFloat()
        caja.background = gc
        caja.setPadding(dp(14), dp(8), dp(8), dp(8))
        entrada = EditText(this)
        entrada.hint = "O escríbelo aquí…"
        entrada.setTextColor(Ui.TXT)
        entrada.setHintTextColor(Ui.SUB)
        entrada.background = null
        entrada.textSize = 16f
        entrada.minLines = 2
        entrada.maxLines = 4
        entrada.gravity = Gravity.TOP or Gravity.START
        entrada.inputType = android.text.InputType.TYPE_CLASS_TEXT or
            android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        caja.addView(entrada, LinearLayout.LayoutParams(MATCH, WRAP))

        val botones = LinearLayout(this)
        botones.orientation = LinearLayout.HORIZONTAL
        botones.gravity = Gravity.CENTER_VERTICAL or Gravity.END
        val mic = android.widget.ImageView(this)
        micBtn = mic
        mic.setImageResource(R.drawable.ic_mic)
        mic.setPadding(dp(11), dp(11), dp(11), dp(11))
        val gm = GradientDrawable(); gm.shape = GradientDrawable.OVAL; gm.setColor(Ui.ACENTO)
        mic.background = gm
        mic.contentDescription = "Hablar"
        mic.setOnClickListener { tts?.stop(); escucharDespues = true; escuchar() }
        botones.addView(mic, LinearLayout.LayoutParams(dp(44), dp(44)))
        val enviar = texto("↑", 20f, if (Ui.paleta.claro) Ui.BLANCO else 0xFF101418.toInt(), true)
        enviar.gravity = Gravity.CENTER
        val ge = GradientDrawable(); ge.shape = GradientDrawable.OVAL; ge.setColor(if (Ui.paleta.claro) Ui.TXT else Ui.BLANCO)
        enviar.background = ge
        enviar.contentDescription = "Enviar"
        enviar.setOnClickListener { enviarTexto() }
        val lpE = LinearLayout.LayoutParams(dp(44), dp(44)); lpE.marginStart = dp(10)
        botones.addView(enviar, lpE)
        caja.addView(botones, LinearLayout.LayoutParams(MATCH, WRAP))
        // Tocar el chat mientras habla la interrumpe y se pone a escuchar
        chat.setOnClickListener {
            if (tts?.isSpeaking == true) { tts?.stop(); escucharDespues = true; escuchar() }
        }
        val lpC = LinearLayout.LayoutParams(MATCH, WRAP); lpC.topMargin = dp(8)
        raiz.addView(caja, lpC)
        val pista = texto("Toca 🎙 para hablar o para interrumpirme", 11f, Ui.SUB)
        pista.gravity = Gravity.CENTER
        pista.setPadding(0, dp(6), 0, 0)
        raiz.addView(pista, LinearLayout.LayoutParams(MATCH, WRAP))
        val alto = (resources.displayMetrics.heightPixels * 0.62).toInt()
        val lpR = android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, alto)
        lpR.gravity = Gravity.BOTTOM
        lpR.setMargins(dp(12), 0, dp(12), dp(20))       // flota, no pegado a las orillas
        fondo.addView(raiz, lpR)
        setContentView(fondo)

        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("es", "US"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts?.setLanguage(Locale("es"))
                tts?.setSpeechRate(velocidad())
                elegirVoz(null)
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
            decir("¡Hola! Dime qué registro. Por ejemplo: gasté 50 dólares en efectivo para comprar zapatos. Si estoy hablando, toca el micrófono para interrumpirme.", preguntar = true)
        }
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown()
        latido?.cancel()
        reconocedor?.destroy()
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
        bt.text = s; bt.isAllCaps = false; bt.setTextColor(Ui.textoSobre(color))
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(30).toFloat()
        bt.background = g
        return bt
    }

    private fun burbuja(s: String, mia: Boolean) {
        val t = texto(s, 15f, if (mia) Ui.BLANCO else Ui.TXT)
        val g = GradientDrawable()
        g.setColor(if (mia) Ui.ACENTO else Ui.CARD)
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
        hablar(s, preguntar)
    }

    private fun hablar(s: String, preguntar: Boolean) {
        if (ttsListo) {
            tts?.speak(s.replace("$", ""), TextToSpeech.QUEUE_FLUSH, null, if (preguntar) "preg" else "info")
        } else if (preguntar && escucharDespues) {
            escuchar()
        }
    }

    // ---------- escuchar dentro de la app (sin la ventana de Google) ----------
    private var reconocedor: android.speech.SpeechRecognizer? = null
    private var escuchando = false
    private var burbujaVivo: TextView? = null
    private var latido: android.animation.ObjectAnimator? = null
    private lateinit var micBtn: android.widget.ImageView
    private val REQ_MIC = 32

    private fun escuchar() {
        if (escuchando) { reconocedor?.stopListening(); return }
        if (!android.speech.SpeechRecognizer.isRecognitionAvailable(this)) { escucharConVentana(); return }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        tts?.stop()
        val r = reconocedor ?: android.speech.SpeechRecognizer.createSpeechRecognizer(this).also { reconocedor = it }
        r.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { indicador(true) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) burbujaVivo?.text = "🎙 $t…"
            }
            override fun onResults(results: Bundle?) {
                indicador(false)
                val t = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) { escucharDespues = false; return }
                escucharDespues = true
                recibir(t)
            }
            override fun onError(error: Int) {
                indicador(false)
                escucharDespues = false   // si no dijiste nada, no insiste; toca el micrófono para seguir
                if (error == android.speech.SpeechRecognizer.ERROR_NETWORK || error == android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
                    burbuja("No pude escuchar: revisa tu conexión a internet.", false)
                else if (error == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
                    burbuja("Necesito permiso para usar el micrófono.", false)
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        val l = Locale.getDefault()
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (l.language == "es") l.toLanguageTag() else "es-419")
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        try { r.startListening(i) } catch (e: Exception) { escucharConVentana() }
    }

    /** Micrófono rojo latiendo + burbuja "Te escucho…" con lo que vas diciendo. */
    private fun indicador(on: Boolean) {
        escuchando = on
        val g = GradientDrawable(); g.shape = GradientDrawable.OVAL
        g.setColor(if (on) 0xFFE53935.toInt() else Ui.ACENTO)
        micBtn.background = g
        latido?.cancel(); micBtn.scaleX = 1f; micBtn.scaleY = 1f
        burbujaVivo?.let { chat.removeView(it) }
        burbujaVivo = null
        if (on) {
            latido = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                micBtn,
                android.animation.PropertyValuesHolder.ofFloat("scaleX", 1f, 1.15f),
                android.animation.PropertyValuesHolder.ofFloat("scaleY", 1f, 1.15f)
            ).apply {
                duration = 550; repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE; start()
            }
            val t = texto("🎙 Te escucho…", 15f, Ui.SUB)
            t.setTypeface(t.typeface, Typeface.ITALIC)
            val gb = GradientDrawable(); gb.setColor(0x3300695C); gb.cornerRadius = dp(16).toFloat()
            gb.setStroke(dp(1), 0x6600695C)
            t.background = gb
            t.setPadding(dp(14), dp(10), dp(14), dp(10))
            val lp = LinearLayout.LayoutParams(WRAP, WRAP); lp.topMargin = dp(8); lp.gravity = Gravity.END; lp.marginStart = dp(48)
            chat.addView(t, lp)
            burbujaVivo = t
            scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) escuchar()
            else escucharConVentana()   // sin permiso, usa la ventana de Google
        }
    }

    private fun escucharConVentana() {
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
                val op = Interprete.opcion(texto, 3)
                b.tipo = when {
                    t.contains("ingreso") || t.contains("me pagaron") || t.contains("entro") -> "ingreso"
                    t.contains("transferencia") || (t.contains("tarjeta") && t.contains("pago")) -> "pago"
                    t.contains("gasto") || t.contains("egreso") -> "gasto"
                    op != null -> listOf("gasto", "ingreso", "pago")[op]
                    else -> Interprete.tipo(texto, fs)
                }
                llenarDesde(texto, fs, cats, soloFaltantes = true)
            }
            "monto" -> b.monto = Interprete.monto(texto)?.first
            "fuente" -> {
                val ops = if (b.tipo == "pago") fs.filter { it.id != b.destino?.id } else opcionesFuente(b.tipo == "gasto")
                b.fuente = Interprete.opcion(texto, ops.size)?.let { ops[it] }
                    ?: Interprete.fuente(texto, fs, soloCuentas = b.tipo != "gasto")?.first
            }
            "destino" -> {
                b.destino = Interprete.opcion(texto, fs.size)?.let { fs[it] } ?: Interprete.fuente(texto, fs)?.first
            }
            "categoria" -> b.cat = Interprete.opcion(texto, cats.size)?.let { cats[it] }
                ?: Interprete.categoria(texto, cats) ?: cats.firstOrNull { Interprete.norm(texto).contains(Interprete.norm(it.nombre)) }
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
            "duplicado" -> {
                if (Interprete.esSi(texto)) { duplicadoConfirmado = true; guardar() }
                else { b = Borrador(); pregunta("mas", "Ok, no lo guardé porque era repetido. ¿Algo más?") }
                return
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
                // Transferencia: "transferí 50 de efectivo a la negra"
                val (o, d) = Interprete.origenDestino(texto, fs)
                if (b.destino == null) b.destino = d ?: Interprete.fuente(texto, fs, soloCredito = true)?.first
                if (b.fuente == null) b.fuente = o?.takeIf { it.id != b.destino?.id }
                termFuente = null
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
            null -> preguntaMenu("tipo", "¿Qué fue?", listOf("Gasto", "Ingreso", "Transferencia entre mis cuentas"))
            "gasto" -> when {
                b.monto == null -> pregunta("monto", "¿Cuánto gastaste?")
                b.fuente == null -> preguntaMenu("fuente", "¿Con qué pagaste?", opcionesFuente(true).map { it.nombre })
                b.cat == null -> preguntaMenu("categoria", "¿En qué categoría lo pongo?", cats.map { it.nombre })
                b.nota.isNullOrEmpty() && b.cat?.notaObligatoria == true -> pregunta("nota", "¿En qué fue el gasto? Es obligatorio para ${b.cat?.nombre}.")
                b.nota.isNullOrEmpty() && !b.preguntoNota -> pregunta("nota", "¿Qué compraste? Si no quieres nota, di nada.")
                else -> confirmar()
            }
            "pago" -> {
                when {
                    fuentes().size < 2 -> { esperando = null; decir("Para transferir necesitas al menos dos cuentas o tarjetas. Agrégalas en Fuentes y tarjetas.", preguntar = false) }
                    b.destino == null -> preguntaMenu("destino", "¿A dónde va el dinero?", fuentes().map { it.nombre })
                    b.fuente == null -> preguntaMenu("fuente", "¿De dónde sale?", fuentes().filter { it.id != b.destino?.id }.map { it.nombre })
                    b.monto == null -> pregunta("monto", "¿Cuánto transferiste a ${b.destino?.nombre}?")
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
            "categoria" -> preguntaMenu("categoria", "¿En qué categoría va?", cats.map { it.nombre })
            else -> if (b.tipo == "pago") preguntaMenu("destino", "¿A dónde va el dinero?", fuentes().map { it.nombre })
            else preguntaMenu("fuente", "¿Con qué fue?", opcionesFuente(b.tipo == "gasto").map { it.nombre })
        }
    }

    /** Aplica lo que el usuario corrigió y vuelve a confirmar. */
    private fun corregir(texto: String, campo: String?, valor: String, fs: List<Fuente>, cats: List<Categoria>) {
        val fuente = valor.ifEmpty { texto }
        var algo = false
        if (campo == "nota") { b.nota = valor.ifEmpty { texto.trim() }.replaceFirstChar { it.uppercase() }; algo = true }
        else {
            Interprete.monto(fuente)?.let { b.monto = it.first; algo = true }
            if (b.tipo == "pago") Interprete.origenDestino(fuente, fs).let { (o, d) ->
                if (d != null) { b.destino = d; algo = true }
                if (o != null) { b.fuente = o; algo = true }
            }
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

    // ---------- voz del asistente ----------
    private fun prefs() = getSharedPreferences("gastos", MODE_PRIVATE)
    private fun velocidad() = prefs().getFloat("vozVelocidad", 1.25f)

    private fun vocesEspanol(): List<android.speech.tts.Voice> =
        (try { tts?.voices?.toList() } catch (e: Exception) { null } ?: emptyList())
            .filter { it.locale.language == "es" }
            .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.locale.country != "US" }, { it.name }))

    private fun pareceHombre(v: android.speech.tts.Voice): Boolean {
        val n = v.name.lowercase()
        if (n.contains("female") || n.contains("mujer")) return false
        if (n.contains("male") || n.contains("hombre")) return true
        if (v.features?.any { it.lowercase() == "male" || it.lowercase().contains("gender=male") } == true) return true
        // Voces masculinas conocidas de Google
        return listOf("es-us-x-esd", "es-es-x-eed", "es-es-x-eef", "es-us-x-esc").any { n.startsWith(it) }
    }

    /** Usa la voz guardada; si no hay, busca una de hombre en español. */
    private fun elegirVoz(nombre: String?) {
        val voces = vocesEspanol()
        val guardada = nombre ?: prefs().getString("vozNombre", null)
        val v = voces.firstOrNull { it.name == guardada } ?: voces.firstOrNull { pareceHombre(it) }
        if (v != null) try { tts?.voice = v } catch (_: Exception) {}
    }

    private fun menuVoz() {
        val voces = vocesEspanol()
        if (voces.isEmpty()) {
            android.widget.Toast.makeText(this, "Tu teléfono no tiene voces en español instaladas", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val nombres = voces.mapIndexed { i, v ->
            "Voz ${i + 1} · ${v.locale.displayCountry}" + (if (pareceHombre(v)) " (hombre)" else "") +
                (if (v.isNetworkConnectionRequired) " · internet" else "")
        }.toMutableList()
        nombres.add("Velocidad: ${String.format(java.util.Locale.US, "%.2f", velocidad())}x (tocar para cambiar)")
        android.app.AlertDialog.Builder(this, Ui.temaDialogo)
            .setTitle("Elige la voz (toca para escucharla)")
            .setItems(nombres.toTypedArray()) { _, i ->
                if (i == voces.size) {
                    val sig = when { velocidad() < 1.1f -> 1.25f; velocidad() < 1.4f -> 1.5f; else -> 1.0f }
                    prefs().edit().putFloat("vozVelocidad", sig).apply()
                    tts?.setSpeechRate(sig)
                    hablar("Así hablo a esta velocidad.", preguntar = false)
                } else {
                    prefs().edit().putString("vozNombre", voces[i].name).apply()
                    elegirVoz(voces[i].name)
                    hablar("Hola, así sueno. ¿Te gusta esta voz?", preguntar = false)
                }
                menuVozDespues()
            }
            .setNegativeButton("Listo", null)
            .show()
    }

    private fun menuVozDespues() { chat.postDelayed({ if (!isFinishing) menuVoz() }, 2500) }

    private fun opcionesFuente(gasto: Boolean) = fuentes().filter { gasto || !it.esCredito }

    /** Pregunta con menú numerado: lo dice en voz alta y muestra botones para tocar. */
    private fun preguntaMenu(campo: String, s: String, opciones: List<String>) {
        esperando = campo
        val hablado = if (opciones.size > 4)
            "$s Toca una opción en la pantalla, o dime el nombre o el número."
        else
            s + " " + opciones.mapIndexed { i, o -> "${i + 1}, $o" }.joinToString(". ") + ". O toca una opción."
        burbuja("$s\n👇 Toca una opción o dímelo", false)
        val lista = LinearLayout(this)
        lista.orientation = LinearLayout.VERTICAL
        opciones.forEachIndexed { i, o ->
            val t = texto("${i + 1}   $o", 15f, Ui.TXT)
            val g = GradientDrawable()
            g.setColor(Ui.PISTA)
            g.cornerRadius = dp(12).toFloat()
            t.background = g
            t.setPadding(dp(14), dp(10), dp(14), dp(10))
            t.setOnClickListener {
                tts?.stop()
                escucharDespues = false
                if (esperando == campo) recibir(o)
            }
            val lp = LinearLayout.LayoutParams(WRAP, WRAP)
            lp.topMargin = dp(6)
            lista.addView(t, lp)
        }
        val lpL = LinearLayout.LayoutParams(WRAP, WRAP)
        lpL.marginEnd = dp(48)
        chat.addView(lista, lpL)
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        hablar(hablado, preguntar = true)
    }

    private fun pregunta(campo: String, s: String) {
        esperando = campo
        decir(s, preguntar = true)
    }

    private fun confirmar() {
        val m = Fmt.money(b.monto ?: 0.0)
        val s = when (b.tipo) {
            "gasto" -> "Gasto de $m con ${b.fuente?.nombre}, en ${b.cat?.nombre}" + (if (!b.nota.isNullOrEmpty()) ": ${b.nota}" else "") + ". ¿Lo guardo?"
            "pago" -> "Transferencia de $m de ${b.fuente?.nombre ?: "otra cuenta"} a ${b.destino?.nombre}. No cuenta como gasto. ¿La guardo?"
            else -> if (b.deudor != null) "Abono de ${b.deudor?.nombre} por $m a ${b.fuente?.nombre}. Le quedaría debiendo ${Fmt.money((b.deudor!!.pendiente - (b.monto ?: 0.0)).coerceAtLeast(0.0))}. ¿Lo guardo?"
            else "Ingreso de $m a ${b.fuente?.nombre}" + (if (!b.nota.isNullOrEmpty()) ": ${b.nota}" else "") + ". ¿Lo guardo?"
        }
        pregunta("confirmar", s)
    }

    private var duplicadoConfirmado = false

    private fun guardar() {
        val ahora = System.currentTimeMillis()
        val monto = b.monto ?: return
        if (!duplicadoConfirmado && b.tipo != null && b.deudor == null) {
            val prueba = Movimiento(ahora, b.tipo!!, monto, if (b.tipo == "gasto") b.cat?.nombre ?: "" else "", "", ahora,
                b.fuente?.id ?: (if (b.tipo == "pago") "" else Fuentes.EFECTIVO), b.destino?.id ?: "")
            val dup = Store.posibleDuplicado(this, prueba)
            if (dup != null) {
                pregunta("duplicado", "Ojo: hoy ya registraste uno igual, ${Store.descripcionCorta(this, dup)}. ¿Lo guardo de todos modos?")
                return
            }
        }
        duplicadoConfirmado = false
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
