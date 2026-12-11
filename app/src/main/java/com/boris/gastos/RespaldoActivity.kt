package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Respaldo manual (crear / restaurar archivo) y automático (en una carpeta elegida). */
class RespaldoActivity : Activity() {

    private lateinit var root: LinearLayout
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val TEMA = android.R.style.Theme_DeviceDefault_Dialog_Alert
    private val REQ_CREAR = 21
    private val REQ_ABRIR = 22
    private val REQ_CARPETA = 23

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(32))
        scroll.addView(root)
        setContentView(scroll)
        render()
    }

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
        b.textSize = 14f
        b.setTextColor(Ui.TXT)
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(12).toFloat()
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
        l.setPadding(dp(16), dp(14), dp(16), dp(14))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(12)
        l.layoutParams = lp
        return l
    }

    private fun agregarBoton(card: LinearLayout, b: Button) {
        val lp = LinearLayout.LayoutParams(MATCH, dp(46))
        lp.topMargin = dp(10)
        card.addView(b, lp)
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
        cab.addView(texto("Respaldo", 22f, Ui.TXT, true))
        root.addView(cab)
        root.addView(texto("Tus datos solo viven en este teléfono. Respáldalos para no perderlos si desinstalas la app o cambias de celular.", 12f, Ui.SUB))

        // Automático
        val auto = tarjeta()
        auto.addView(texto("Respaldo automático", 16f, Ui.TXT, true))
        val carpeta = Respaldo.carpeta(this)
        if (carpeta == null) {
            auto.addView(texto("Elige una carpeta una sola vez (por ejemplo Documentos, o crea una carpeta \"Mis Gastos\"). Android no deja usar Descargas directamente. Cada vez que cierres la app se guarda ahí una copia actualizada.", 13f, Ui.SUB))
            val b = boton("Elegir carpeta y activar", Ui.ACENTO)
            b.setOnClickListener {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                startActivityForResult(i, REQ_CARPETA)
            }
            agregarBoton(auto, b)
        } else {
            val u = Respaldo.ultimo(this)
            val cuando = if (u == 0L) "todavía no" else SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(u))
            auto.addView(texto("✓ Activado · último respaldo: $cuando", 13f, Ui.VERDE, true))
            auto.addView(texto("Archivo: ${Respaldo.NOMBRE_AUTO}", 12f, Ui.SUB))
            val ahora = boton("Respaldar ahora", Ui.ACENTO)
            ahora.setOnClickListener {
                val ok = Respaldo.auto(this)
                Toast.makeText(this, if (ok) "Respaldo guardado" else "No se pudo guardar. Elige la carpeta de nuevo.", Toast.LENGTH_LONG).show()
                render()
            }
            agregarBoton(auto, ahora)
            val off = boton("Desactivar", Ui.PISTA)
            off.setOnClickListener { Respaldo.desactivarAuto(this); render() }
            agregarBoton(auto, off)
        }
        root.addView(auto)

        // Manual
        val man = tarjeta()
        man.addView(texto("Respaldo manual", 16f, Ui.TXT, true))
        man.addView(texto("Guarda un archivo con todo (movimientos, categorías, tarjetas, por cobrar y pagos automáticos) donde quieras: el teléfono, Google Drive, o mándatelo por WhatsApp.", 13f, Ui.SUB))
        val crear = boton("Crear archivo de respaldo", Ui.ACENTO)
        crear.setOnClickListener {
            val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            i.addCategory(Intent.CATEGORY_OPENABLE)
            i.type = "application/json"
            i.putExtra(Intent.EXTRA_TITLE, Respaldo.nombreManual())
            startActivityForResult(i, REQ_CREAR)
        }
        agregarBoton(man, crear)
        val restaurar = boton("Restaurar desde un archivo", 0xFF1565C0.toInt())
        restaurar.setOnClickListener {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            i.addCategory(Intent.CATEGORY_OPENABLE)
            i.type = "*/*"
            startActivityForResult(i, REQ_ABRIR)
        }
        agregarBoton(man, restaurar)
        root.addView(man)

        val nota = texto("Además, si tienes activado el respaldo de Google en tu teléfono, Android guarda una copia de la app en tu cuenta de Google.", 12f, Ui.SUB)
        nota.setPadding(dp(4), dp(14), dp(4), 0)
        root.addView(nota)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            REQ_CREAR -> {
                val ok = Respaldo.escribir(this, uri, Respaldo.generar(this))
                Toast.makeText(this, if (ok) "Respaldo guardado ✓" else "No se pudo guardar el archivo", Toast.LENGTH_LONG).show()
            }
            REQ_ABRIR -> {
                val txt = Respaldo.leer(this, uri)
                if (txt == null) {
                    Toast.makeText(this, "No se pudo leer el archivo", Toast.LENGTH_LONG).show()
                    return
                }
                AlertDialog.Builder(this, TEMA)
                    .setTitle("¿Restaurar este respaldo?")
                    .setMessage("Se reemplazan TODOS los datos actuales de la app por los del archivo. Esto no se puede deshacer.")
                    .setPositiveButton("Restaurar") { _, _ ->
                        val err = Respaldo.restaurar(this, txt)
                        Toast.makeText(this, err ?: "Datos restaurados ✓", Toast.LENGTH_LONG).show()
                        render()
                    }
                    .setNegativeButton("Cancelar", null).show()
            }
            REQ_CARPETA -> {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                } catch (_: Exception) {}
                Respaldo.activarAuto(this, uri)
                val ok = Respaldo.ultimo(this) > 0
                Toast.makeText(this, if (ok) "Respaldo automático activado ✓" else "No se pudo escribir en esa carpeta. Prueba con Documentos o una carpeta nueva.", Toast.LENGTH_LONG).show()
                if (!ok) Respaldo.desactivarAuto(this)
                render()
            }
        }
    }
}
