package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.URLEncoder

/** Pantalla de activación: la app solo funciona en teléfonos aprobados. */
class ActivacionActivity : Activity() {

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Licencia.activada(this)) { abrirApp(); return }
        Ui.ventana(this)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER_HORIZONTAL
        root.setPadding(dp(24), dp(48), dp(24), dp(32))
        scroll.addView(root)
        setContentView(scroll)

        val titulo = texto("🔒  Activa Mis Gastos", 24f, Ui.TXT, true)
        titulo.gravity = Gravity.CENTER
        // Mantener presionado el título abre el acceso de administrador
        titulo.setOnLongClickListener { pedirClaveAdmin(); true }
        root.addView(titulo, LinearLayout.LayoutParams(MATCH, WRAP))
        val sub = texto("Esta app es privada. Para usarla necesitas un código de activación para este teléfono.", 14f, Ui.SUB)
        sub.gravity = Gravity.CENTER
        sub.setPadding(0, dp(8), 0, dp(24))
        root.addView(sub, LinearLayout.LayoutParams(MATCH, WRAP))

        val codigo = Licencia.codigoEquipo(this)
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.background = fondo(Ui.CARD, 16)
        card.setPadding(dp(16), dp(16), dp(16), dp(16))
        card.addView(texto("Código de este teléfono", 12f, Ui.SUB))
        val tc = texto(codigo, 30f, Ui.TXT, true)
        tc.letterSpacing = 0.1f
        tc.setPadding(0, dp(6), 0, dp(6))
        tc.setOnClickListener {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("codigo", codigo))
            Toast.makeText(this, "Código copiado", Toast.LENGTH_SHORT).show()
        }
        card.addView(tc)
        card.addView(texto("Toca el código para copiarlo", 11f, Ui.SUB))
        root.addView(card, LinearLayout.LayoutParams(MATCH, WRAP))

        val nombre = EditText(this)
        nombre.hint = "Tu nombre (para que sepan quién eres)"
        nombre.setTextColor(Ui.TXT)
        nombre.setHintTextColor(Ui.SUB)
        nombre.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        val lpN = LinearLayout.LayoutParams(MATCH, WRAP); lpN.topMargin = dp(16)
        root.addView(nombre, lpN)

        fun abrirWhatsApp(msg: String) {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${Licencia.WHATSAPP}?text=" + URLEncoder.encode(msg, "UTF-8")))
            try { startActivity(i) } catch (e: Exception) {
                Toast.makeText(this, "No se pudo abrir WhatsApp", Toast.LENGTH_LONG).show()
            }
        }
        val pasos = texto("Pide tu acceso en 2 mensajes:", 13f, Ui.SUB)
        pasos.setPadding(0, dp(14), 0, 0)
        root.addView(pasos)
        val pedir = boton("1. Enviar mensaje de solicitud", 0xFF25D366.toInt())
        pedir.setOnClickListener {
            val quien = nombre.text.toString().trim()
            abrirWhatsApp("Hola" + (if (quien.isNotEmpty()) ", soy $quien" else "") +
                ". Quiero acceso a Mis Gastos. En el siguiente mensaje te mando el código de mi teléfono.")
        }
        val lpP = LinearLayout.LayoutParams(MATCH, dp(52)); lpP.topMargin = dp(8)
        root.addView(pedir, lpP)
        val soloCodigo = boton("2. Enviar solo el código", 0xFF1DA851.toInt())
        soloCodigo.setOnClickListener { abrirWhatsApp(codigo) }
        val lpS = LinearLayout.LayoutParams(MATCH, dp(52)); lpS.topMargin = dp(8)
        root.addView(soloCodigo, lpS)

        val sep = texto("¿Ya tienes tu código de activación?", 14f, Ui.TXT, true)
        sep.gravity = Gravity.CENTER
        sep.setPadding(0, dp(28), 0, dp(4))
        root.addView(sep, LinearLayout.LayoutParams(MATCH, WRAP))
        val act = EditText(this)
        act.hint = "XXXX-XXXX"
        act.gravity = Gravity.CENTER
        act.textSize = 22f
        act.setTextColor(Ui.TXT)
        act.setHintTextColor(Ui.SUB)
        act.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        root.addView(act, LinearLayout.LayoutParams(MATCH, WRAP))
        val pegar = boton("📋  Pegar código", Ui.PISTA)
        pegar.setOnClickListener {
            val clip = (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
            val txt = clip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
            val c = Licencia.extraerCodigo(txt)
            if (c == null) Toast.makeText(this, "No encontré un código en lo que copiaste", Toast.LENGTH_LONG).show()
            else {
                act.setText(c)
                if (Licencia.activar(this, c)) {
                    Toast.makeText(this, "¡Listo! App activada ✓", Toast.LENGTH_LONG).show()
                    GastosWidget.refresh(this)
                    abrirApp()
                } else act.error = "Ese código no es de este teléfono"
            }
        }
        val lpPg = LinearLayout.LayoutParams(MATCH, dp(48)); lpPg.topMargin = dp(6)
        root.addView(pegar, lpPg)
        val bAct = boton("Activar", Ui.ACENTO)
        bAct.setOnClickListener {
            if (Licencia.activar(this, Licencia.extraerCodigo(act.text.toString()) ?: act.text.toString())) {
                Toast.makeText(this, "¡Listo! App activada ✓", Toast.LENGTH_LONG).show()
                GastosWidget.refresh(this)
                abrirApp()
            } else {
                act.error = "Código incorrecto para este teléfono"
            }
        }
        val lpA = LinearLayout.LayoutParams(MATCH, dp(52)); lpA.topMargin = dp(8)
        root.addView(bAct, lpA)
    }

    private fun abrirApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun pedirClaveAdmin() {
        val b = AlertDialog.Builder(this, Ui.temaDialogo)
        val e = EditText(b.context)
        e.hint = "Clave maestra"
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val c = LinearLayout(b.context); c.setPadding(dp(20), dp(8), dp(20), 0); c.addView(e, LinearLayout.LayoutParams(MATCH, WRAP))
        b.setTitle("Administrador").setView(c)
            .setPositiveButton("Entrar") { _, _ ->
                if (Licencia.desbloquearAdmin(this, e.text.toString())) {
                    Toast.makeText(this, "Modo administrador activado ✓", Toast.LENGTH_LONG).show()
                    abrirApp()
                } else Toast.makeText(this, "Clave incorrecta", Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun fondo(color: Int, r: Int): GradientDrawable {
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(r).toFloat(); return g
    }

    private fun texto(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s; t.textSize = size; t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun boton(s: String, color: Int): Button {
        val b = Button(this)
        b.text = s; b.isAllCaps = false; b.textSize = 15f; b.setTextColor(Ui.textoSobre(color))
        b.background = fondo(color, 12)
        return b
    }
}

/** Solo para el administrador: genera el código de activación de otro teléfono. */
class AdminActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Licencia.esAdmin(this)) { finish(); return }
        Ui.ventana(this)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ui.BG)
        root.setPadding(dp(20), dp(20), dp(20), dp(20))
        setContentView(root)

        fun texto(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
            val t = TextView(this); t.text = s; t.textSize = size; t.setTextColor(color)
            if (bold) t.setTypeface(t.typeface, Typeface.BOLD); return t
        }
        val atras = texto("‹  Activar teléfonos", 22f, Ui.TXT, true)
        atras.setOnClickListener { finish() }
        root.addView(atras)
        root.addView(texto("Escribe el código del teléfono que te mandaron por WhatsApp y envíale su código de activación.", 13f, Ui.SUB))

        val entrada = EditText(this)
        entrada.hint = "Código del teléfono (ej. K7F3-92QA)"
        entrada.setTextColor(Ui.TXT); entrada.setHintTextColor(Ui.SUB)
        entrada.textSize = 20f
        entrada.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        val lpE = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpE.topMargin = dp(20)
        root.addView(entrada, lpE)
        fun botonAdmin(t: String, color: Int): Button {
            val b = Button(this)
            b.text = t; b.isAllCaps = false; b.setTextColor(Ui.BLANCO)
            val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(12).toFloat()
            b.background = g
            return b
        }
        val pegarA = botonAdmin("📋  Pegar lo que te mandaron", 0xFF37474F.toInt())
        pegarA.setOnClickListener {
            val clip = (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).primaryClip
            val txt = clip?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
            val c = Licencia.extraerCodigo(txt)
            if (c == null) android.widget.Toast.makeText(this, "No encontré un código en lo que copiaste", android.widget.Toast.LENGTH_LONG).show()
            else entrada.setText(c)
        }
        val lpPA = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)); lpPA.topMargin = dp(6)
        root.addView(pegarA, lpPA)

        val resultado = texto("", 32f, Ui.VERDE, true)
        resultado.gravity = Gravity.CENTER
        resultado.setPadding(0, dp(20), 0, dp(10))
        root.addView(resultado, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        val enviar = botonAdmin("1. Enviar mensaje", 0xFF25D366.toInt())
        enviar.isEnabled = false
        root.addView(enviar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)))
        val enviarCodigo = botonAdmin("2. Enviar solo el código", 0xFF1DA851.toInt())
        enviarCodigo.isEnabled = false
        val lpEC = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(52)); lpEC.topMargin = dp(8)
        root.addView(enviarCodigo, lpEC)

        entrada.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val c = Licencia.extraerCodigo(s.toString())
                val ok = c != null
                resultado.text = if (c != null) Licencia.codigoActivacion(c) else ""
                enviar.isEnabled = ok
                enviarCodigo.isEnabled = ok
            }
        })
        fun compartirTexto(t: String) {
            val i = Intent(Intent.ACTION_SEND)
            i.type = "text/plain"
            i.putExtra(Intent.EXTRA_TEXT, t)
            startActivity(Intent.createChooser(i, "Enviar"))
        }
        enviar.setOnClickListener {
            compartirTexto("¡Listo! Ya te di acceso a *Mis Gastos* 🎉\nEn el siguiente mensaje va tu código: cópialo, abre la app y toca \"Pegar código\".")
        }
        enviarCodigo.setOnClickListener { compartirTexto(resultado.text.toString()) }
    }
}
