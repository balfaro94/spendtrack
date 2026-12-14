package com.boris.gastos

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.Gravity
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.URLEncoder

/**
 * Escoges a quién mandarle recordatorio y se abre el chat de WhatsApp de cada uno,
 * uno tras otro, con el mensaje ya escrito. Tú solo tocas "Enviar" en cada chat.
 */
class RecordatorioActivity : Activity() {

    companion object {
        const val AVISO = "\n\n_Este es un recordatorio automático. Si ya acordamos una fecha de pago, puedes ignorar este mensaje. ¡Gracias!_ 🙌"
    }

    private lateinit var root: LinearLayout
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val marcados = mutableSetOf<Long>()
    private var cola = mutableListOf<Long>()
    private var totalCola = 0
    private var enviando = false
    private var esperandoContactoDe: Long = 0
    private val REQ_CONTACTO = 51

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Licencia.activada(this)) {
            startActivity(Intent(this, ActivacionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish(); return
        }
        Ui.ventana(this)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(32))
        scroll.addView(root)
        setContentView(scroll)
        // por defecto, marcados los que tienen número
        for (d in Deudas.pendientes(this)) if (d.telefono.isNotBlank()) marcados.add(d.id)
    }

    override fun onResume() {
        super.onResume()
        if (enviando) {
            // regresaste de WhatsApp: abre el siguiente chat
            if (cola.isEmpty()) {
                enviando = false
                Toast.makeText(this, "¡Listo! Recordatorios enviados ✓", Toast.LENGTH_LONG).show()
            } else {
                render()
                root.postDelayed({ if (enviando && !isFinishing) abrirSiguiente() }, 900)
                return
            }
        }
        render()
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun texto(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s; t.textSize = size; t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun render() {
        root.removeAllViews()
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = texto("‹", 26f, Ui.TXT, true)
        atras.setPadding(dp(4), 0, dp(14), 0)
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Recordatorios de cobro", 21f, Ui.TXT, true))
        root.addView(cab)

        if (enviando) {
            val hecho = totalCola - cola.size
            val card = tarjeta()
            card.addView(texto("Enviando ${hecho + 1} de $totalCola…", 18f, Ui.TXT, true))
            val sig = Deudas.buscar(this, cola.firstOrNull() ?: 0)
            card.addView(texto("Siguiente: ${sig?.nombre ?: ""}. Se abre su chat; tú solo toca Enviar en WhatsApp.", 13f, Ui.SUB))
            card.addView(avisoRegresa())
            val det = boton("Detener", Ui.PISTA)
            det.setOnClickListener { enviando = false; cola.clear(); render() }
            card.addView(det, lpBoton())
            root.addView(card)
            return
        }

        root.addView(texto("Marca a quién mandarle recordatorio. Se abrirá el chat de cada persona, uno tras otro, con su detalle ya escrito.", 13f, Ui.SUB))
        val pend = Deudas.pendientes(this)
        if (pend.isEmpty()) {
            val c = tarjeta(); c.addView(texto("Nadie te debe nada 🎉", 15f, Ui.SUB)); root.addView(c); return
        }
        val card = tarjeta()
        for (d in pend.sortedByDescending { it.pendiente }) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            f.setPadding(0, dp(6), 0, dp(6))
            val chk = CheckBox(this)
            chk.isChecked = d.id in marcados
            chk.setOnCheckedChangeListener { _, on -> if (on) marcados.add(d.id) else marcados.remove(d.id); render() }
            f.addView(chk)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(texto(d.nombre, 15f, Ui.TXT, true))
            val tel = texto(if (d.telefono.isBlank()) "Sin número · toca para asignar" else "📱 ${d.telefono}", 12f,
                if (d.telefono.isBlank()) 0xFFFFA726.toInt() else Ui.SUB)
            col.addView(tel)
            col.setOnClickListener { elegirContacto(d.id) }
            f.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(texto(Fmt.money(d.pendiente), 15f, 0xFFFFA726.toInt(), true))
            card.addView(f)
        }
        root.addView(card)

        val n = marcados.count { id -> pend.any { it.id == id } }
        val enviar = boton(if (n == 0) "Marca al menos una persona" else "Enviar a $n ${if (n == 1) "persona" else "personas"}", 0xFF25D366.toInt())
        enviar.isEnabled = n > 0
        enviar.alpha = if (n > 0) 1f else 0.5f
        enviar.setOnClickListener { empezar() }
        root.addView(enviar, lpBoton())
        root.addView(texto("A cada mensaje se le agrega: \"Este es un recordatorio automático. Si ya acordamos una fecha de pago, puedes ignorar este mensaje.\"", 12f, Ui.SUB))
    }

    private fun tarjeta(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable(); g.setColor(Ui.CARD); g.cornerRadius = dp(16).toFloat()
        l.background = g
        l.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP); lp.topMargin = dp(12)
        l.layoutParams = lp
        return l
    }

    private fun boton(s: String, color: Int): TextView {
        val b = texto(s, 16f, Ui.textoSobre(color), true)
        b.gravity = Gravity.CENTER
        val g = GradientDrawable(); g.setColor(color); g.cornerRadius = dp(12).toFloat()
        b.background = g
        return b
    }

    private fun lpBoton(): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(MATCH, dp(50)); lp.topMargin = dp(12); return lp
    }

    private fun empezar() {
        val pend = Deudas.pendientes(this).map { it.id }.toSet()
        cola = marcados.filter { it in pend }.toMutableList()
        totalCola = cola.size
        if (cola.isEmpty()) return
        android.app.AlertDialog.Builder(this)
            .setTitle("📲 Después de enviar, regresa aquí")
            .setMessage("Se va a abrir el chat de WhatsApp con el mensaje listo.\n\n1. Toca Enviar en WhatsApp.\n2. Regresa aquí con la flecha ← (Atrás) del teléfono.\n\nAsí se abre solo el siguiente chat" +
                (if (totalCola > 1) " hasta completar los $totalCola." else "."))
            .setPositiveButton("Entendido, empezar") { _, _ -> enviando = true; abrirSiguiente() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Recuadro grande que le recuerda al usuario regresar a la app después de enviar. */
    private fun avisoRegresa(): TextView {
        val t = texto("← Después de enviar, regresa aquí", 17f, 0xFF04210F.toInt(), true)
        t.gravity = Gravity.CENTER
        val g = GradientDrawable(); g.setColor(0xFF25D366.toInt()); g.cornerRadius = dp(12).toFloat()
        t.background = g
        t.setPadding(dp(12), dp(14), dp(12), dp(14))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP); lp.topMargin = dp(12)
        t.layoutParams = lp
        return t
    }

    private fun abrirSiguiente() {
        val id = cola.removeFirstOrNull() ?: run { enviando = false; render(); return }
        val d = Deudas.buscar(this, id) ?: run { abrirSiguiente(); return }
        val msg = Deudas.mensaje(d) + AVISO
        val num = Deudas.numeroWhatsApp(d.telefono)
        try {
            if (num != null) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=" + URLEncoder.encode(msg, "UTF-8"))))
                avisoToast()
            } else {
                // sin número: WhatsApp te deja escoger el chat
                val i = Intent(Intent.ACTION_SEND)
                i.type = "text/plain"
                i.setPackage("com.whatsapp")
                i.putExtra(Intent.EXTRA_TEXT, msg)
                try { startActivity(i) } catch (e: Exception) {
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), "Enviar a ${d.nombre}"))
                }
                avisoToast()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir WhatsApp", Toast.LENGTH_LONG).show()
            enviando = false
            render()
        }
    }

    /** Aviso que se ve encima de WhatsApp al abrir cada chat. */
    private fun avisoToast() {
        val hecho = totalCola - cola.size
        val extra = if (cola.isNotEmpty()) " ($hecho de $totalCola)" else ""
        Toast.makeText(this, "Después de enviar, regresa aquí ←$extra", Toast.LENGTH_LONG).show()
    }

    // ---------- asignar número desde contactos ----------
    private fun elegirContacto(deudorId: Long) {
        esperandoContactoDe = deudorId
        val i = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        try { startActivityForResult(i, REQ_CONTACTO) } catch (e: Exception) { pedirNumeroAMano(deudorId) }
    }

    private fun pedirNumeroAMano(deudorId: Long) {
        Telefonos.pedirAMano(this, deudorId) { render() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_CONTACTO) return
        val uri = data?.data
        if (resultCode == RESULT_OK && uri != null) {
            Telefonos.leerDeContacto(this, uri)?.let {
                Deudas.asignarTelefono(this, esperandoContactoDe, it)
                marcados.add(esperandoContactoDe)
            }
        }
        render()
    }
}

/** Ayudas para asignar el número de una persona. */
object Telefonos {
    fun leerDeContacto(a: Activity, uri: Uri): String? = try {
        a.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) { null }

    fun pedirAMano(a: Activity, deudorId: Long, listo: () -> Unit) {
        val b = android.app.AlertDialog.Builder(a, Ui.temaDialogo)
        val e = android.widget.EditText(b.context)
        e.hint = "Número (ej. 7777 7777)"
        e.inputType = android.text.InputType.TYPE_CLASS_PHONE
        e.setText(Deudas.buscar(a, deudorId)?.telefono ?: "")
        val c = LinearLayout(b.context); c.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0); c.addView(e)
        b.setTitle("Número de WhatsApp").setView(c)
            .setPositiveButton("Guardar") { _, _ -> Deudas.asignarTelefono(a, deudorId, e.text.toString()); listo() }
            .setNegativeButton("Cancelar", null).show()
    }
}
