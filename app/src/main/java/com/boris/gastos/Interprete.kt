package com.boris.gastos

import java.text.Normalizer

/** Entiende frases como "gasté 50 dólares en efectivo para comprar zapatos". */
object Interprete {

    fun norm(s: String): String {
        val sinAcentos = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return sinAcentos.replace(Regex("[^a-z0-9.,$ ]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    private fun contiene(t: String, frase: String) = " $t ".contains(" $frase ")

    // ---------- respuestas sí / no ----------
    private val SI = listOf("si", "dale", "ok", "okay", "claro", "correcto", "guardalo", "guarda", "simon", "va", "listo", "exacto", "afirmativo", "por favor", "esta bien", "de una")
    private val NO = listOf("no", "nop", "negativo", "nel", "todavia no", "aun no")
    private val SALIDA = listOf(
        "nada", "nada mas", "adios", "chao", "chau", "bye", "salir", "cerrar", "cierra", "olvidalo", "olvidala",
        "olvida", "olvidate", "cancela", "cancelar", "cancelalo", "ya no", "dejalo", "dejalo asi", "eso es todo",
        "es todo", "no gracias", "ninguno", "ninguna", "hasta luego", "termina", "terminar", "basta"
    )

    fun esSi(texto: String): Boolean { val t = norm(texto); return SI.any { contiene(t, it) } && !esNo(texto) && !esSalida(texto) }
    fun esNo(texto: String): Boolean { val t = norm(texto); return NO.any { contiene(t, it) } }
    /** "nada", "adiós", "olvídalo", "cancela"… = quiere salir o cancelar lo que estaba haciendo. */
    fun esSalida(texto: String): Boolean { val t = norm(texto); return SALIDA.any { contiene(t, it) } }

    /** Si la respuesta menciona qué quiere cambiar: "nota", "monto", "categoria", "fuente". */
    fun campoMencionado(texto: String): String? {
        val t = norm(texto)
        return when {
            listOf("concepto", "nota", "descripcion", "comentario", "detalle").any { contiene(t, it) } -> "nota"
            listOf("monto", "cantidad", "cuanto", "precio", "valor").any { contiene(t, it) } -> "monto"
            listOf("categoria").any { contiene(t, it) } -> "categoria"
            listOf("tarjeta", "fuente", "efectivo", "pague con", "cuenta").any { contiene(t, it) } -> "fuente"
            else -> null
        }
    }

    /** Lo que viene después de "es" / "era" / ":" en "la nota es préstamo a Juan". */
    fun valorDespues(texto: String): String {
        val m = Regex("(?i)\\b(?:es|era|seria|sería|pon|ponle|cambia(?:lo)? a|:)\\s+(.+)$").find(texto.trim())
        return (m?.groupValues?.get(1) ?: "").trim().trimEnd('.')
    }

    // ---------- montos ----------
    private val UNIDADES = mapOf(
        "un" to 1, "uno" to 1, "una" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5, "seis" to 6,
        "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10, "once" to 11, "doce" to 12, "trece" to 13,
        "catorce" to 14, "quince" to 15, "dieciseis" to 16, "diecisiete" to 17, "dieciocho" to 18,
        "diecinueve" to 19, "veinte" to 20, "veintiuno" to 21, "veintiun" to 21, "veintidos" to 22,
        "veintitres" to 23, "veinticuatro" to 24, "veinticinco" to 25, "veintiseis" to 26, "veintisiete" to 27,
        "veintiocho" to 28, "veintinueve" to 29, "treinta" to 30, "cuarenta" to 40, "cincuenta" to 50,
        "sesenta" to 60, "setenta" to 70, "ochenta" to 80, "noventa" to 90, "cien" to 100, "ciento" to 100,
        "doscientos" to 200, "trescientos" to 300, "cuatrocientos" to 400, "quinientos" to 500,
        "seiscientos" to 600, "setecientos" to 700, "ochocientos" to 800, "novecientos" to 900
    )

    /** Devuelve el monto y el texto que lo representa (para quitarlo de la nota). */
    fun monto(texto: String): Pair<Double, String>? {
        val t = norm(texto)
        Regex("\\$?\\s?(\\d{1,3}(?:,\\d{3})+|\\d+)(?:[.,](\\d{1,2}))?(?:\\s+con\\s+(\\d{1,2}))?").find(t)?.let { m ->
            val entero = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return@let
            val dec = m.groupValues[2].ifEmpty { m.groupValues[3] }
            val cent = if (dec.isEmpty()) 0.0 else (if (dec.length == 1) dec.toDouble() * 10 else dec.toDouble()) / 100
            return Pair(entero + cent, m.value)
        }
        // En palabras: "treinta y cinco", "mil doscientos"
        val tokens = t.split(" ")
        var i = 0
        while (i < tokens.size) {
            if (tokens[i] in UNIDADES || tokens[i] == "mil") {
                var total = 0; var actual = 0; var j = i; val usados = mutableListOf<String>()
                while (j < tokens.size) {
                    val w = tokens[j]
                    when {
                        w in UNIDADES -> actual += UNIDADES.getValue(w)
                        w == "mil" -> { total += (if (actual == 0) 1 else actual) * 1000; actual = 0 }
                        w == "y" && j + 1 < tokens.size && tokens[j + 1] in UNIDADES -> {}
                        else -> break
                    }
                    usados.add(w); j++
                }
                val v = total + actual
                // "un" o "una" sueltos no son montos ("una cena")
                if (v > 0 && !(usados.size == 1 && usados[0] in listOf("un", "una", "uno"))) return Pair(v.toDouble(), usados.joinToString(" "))
                i = j
            }
            i++
        }
        return null
    }

    // ---------- elegir de un menú numerado ----------
    private val ORDINALES = mapOf(
        "primera" to 1, "primero" to 1, "segunda" to 2, "segundo" to 2, "tercera" to 3, "tercero" to 3,
        "cuarta" to 4, "cuarto" to 4, "quinta" to 5, "quinto" to 5, "sexta" to 6, "sexto" to 6,
        "septima" to 7, "septimo" to 7, "octava" to 8, "octavo" to 8, "novena" to 9, "noveno" to 9,
        "decima" to 10, "decimo" to 10
    )

    /** "2", "la dos", "número tres", "la primera" → índice 0..n-1; null si no dijo un número válido. */
    fun opcion(texto: String, n: Int): Int? {
        val t = norm(texto)
        val num = Regex("\\b(\\d{1,2})\\b").find(t)?.groupValues?.get(1)?.toIntOrNull()
            ?: t.split(" ").let { ws ->
                ws.firstNotNullOfOrNull { w ->
                    ORDINALES[w] ?: if (w in listOf("un", "una", "uno") && ws.size > 2) null else UNIDADES[w]
                }
            }
        return if (num != null && num in 1..n) num - 1 else null
    }

    // ---------- fuentes ----------
    private fun terminosFuente(f: Fuente): List<String> {
        val l = mutableListOf(norm(f.nombre))
        if (f.banco.isNotBlank()) l.add(norm(f.banco))
        f.apodos.split(",").map { norm(it) }.filter { it.isNotEmpty() }.forEach { l.add(it) }
        if (!f.esCredito && f.id == Fuentes.EFECTIVO) l.addAll(listOf("efectivo", "cash", "debito", "billetera", "cartera"))
        return l.filter { it.length >= 3 }
    }

    /** Busca una fuente mencionada. Devuelve la fuente y el término que coincidió. */
    fun fuente(texto: String, fuentes: List<Fuente>, soloCredito: Boolean = false, soloCuentas: Boolean = false): Pair<Fuente, String>? {
        val t = norm(texto)
        var mejor: Pair<Fuente, String>? = null
        for (f in fuentes) {
            if (soloCredito && !f.esCredito) continue
            if (soloCuentas && f.esCredito) continue
            for (term in terminosFuente(f)) {
                if (contiene(t, term) && (mejor == null || term.length > mejor.second.length)) mejor = Pair(f, term)
            }
        }
        if (mejor != null) return mejor
        // "la tarjeta" / "credito" cuando solo hay una tarjeta
        val tarjetas = fuentes.filter { it.esCredito }
        if (!soloCuentas && tarjetas.size == 1 && (contiene(t, "tarjeta") || contiene(t, "credito"))) return Pair(tarjetas[0], "tarjeta")
        return null
    }

    /**
     * Para transferencias: "de efectivo a la negra" → (origen, destino).
     * Busca la fuente que sigue a "de/desde" y la que sigue a "a/al/hacia".
     */
    fun origenDestino(texto: String, fuentes: List<Fuente>): Pair<Fuente?, Fuente?> {
        val t = " " + norm(texto) + " "
        val mDest = Regex(" (?:a la|a mi|al|a|hacia la|hacia mi|hacia) ").findAll(t).lastOrNull()
        val parteDest = if (mDest != null) t.substring(mDest.range.last) else ""
        val antes = if (mDest != null) t.substring(0, mDest.range.first + 1) else t
        val mOrig = Regex(" (?:desde la|desde mi|desde|de la|de mi|del|de) ").findAll(antes).lastOrNull()
        val parteOrig = if (mOrig != null) antes.substring(mOrig.range.last) else ""
        val destino = if (parteDest.isNotBlank()) fuente(parteDest, fuentes)?.first else null
        val origen = if (parteOrig.isNotBlank()) fuente(parteOrig, fuentes)?.first else null
        return Pair(origen, if (destino?.id == origen?.id) null else destino)
    }

    // ---------- categorías ----------
    private val PALABRAS_BASE = mapOf(
        "comida" to listOf("comida", "almuerzo", "almorzar", "cena", "cenar", "desayuno", "pupusas", "restaurante", "cafe", "pizza", "hamburguesa", "pollo", "antojo"),
        "transporte" to listOf("transporte", "gasolina", "uber", "bus", "taxi", "parqueo", "combustible", "pasaje", "indriver"),
        "supermercado" to listOf("super", "supermercado", "despensa", "mandado", "walmart", "selectos"),
        "servicios" to listOf("servicios", "luz", "agua", "internet", "telefono", "cable", "recarga", "celular"),
        "salud" to listOf("salud", "farmacia", "medicina", "doctor", "consulta", "pastillas"),
        "entretenimiento" to listOf("entretenimiento", "cine", "netflix", "spotify", "juego", "concierto", "fiesta"),
        "gym" to listOf("gym", "gimnasio", "proteina"),
        "dates" to listOf("date", "cita", "salida con")
    )

    fun categoria(texto: String, cats: List<Categoria>): Categoria? {
        val t = norm(texto)
        var mejor: Pair<Categoria, Int>? = null
        for (c in cats) {
            val nombre = norm(c.nombre)
            val terms = mutableListOf(nombre)
            terms.addAll(nombre.split(" ").filter { it.length >= 4 })
            c.palabras.split(",").map { norm(it) }.filter { it.isNotEmpty() }.forEach { terms.add(it) }
            for ((clave, lista) in PALABRAS_BASE) if (nombre.contains(clave)) terms.addAll(lista)
            for (term in terms) {
                if (term.length >= 3 && contiene(t, term) && (mejor == null || term.length > mejor.second)) mejor = Pair(c, term.length)
            }
        }
        return mejor?.first
    }

    // ---------- tipo ----------
    private val PALABRAS_INGRESO = listOf(
        "me pagaron", "me pago", "recibi", "me depositaron", "me deposito", "ingreso", "me dieron", "cobre",
        "me abono", "me abonaron", "me transfirieron", "me transfirio", "entraron", "entro", "gane", "salario",
        "sueldo", "quincena", "me devolvio", "me devolvieron", "me cayo", "me cayeron"
    )
    private val PALABRAS_GASTO = listOf(
        "gaste", "gastamos", "gasto", "compre", "compramos", "pague", "pagamos", "me cobraron", "me costo",
        "salio", "invertí", "inverti", "egreso", "consumi"
    )

    /** "gasto", "ingreso", "pago" (a una tarjeta) o null si no está claro. */
    fun tipo(texto: String, fuentes: List<Fuente>): String? {
        val t = norm(texto)
        val tarjeta = fuente(texto, fuentes, soloCredito = true)
        if (tarjeta != null && (contiene(t, "pague") || contiene(t, "abone") || contiene(t, "pago") || contiene(t, "abono") || contiene(t, "deposite"))) {
            val term = tarjeta.second
            val aLaTarjeta = listOf("a la $term", "a mi $term", "al $term", "a la tarjeta $term", "a mi tarjeta $term", "a la tarjeta", "a mi tarjeta", "a $term")
            if (aLaTarjeta.any { contiene(t, it) } || contiene(t, "pago de tarjeta") || contiene(t, "pago de la tarjeta")) return "pago"
        }
        if (listOf("transferi", "transferencia", "pase dinero", "movi dinero", "movi").any { contiene(t, it) }) return "pago"
        if (PALABRAS_INGRESO.any { contiene(t, it) }) return "ingreso"
        if (PALABRAS_GASTO.any { contiene(t, it) }) return "gasto"
        if (contiene(t, "gasto")) return "gasto"
        if (contiene(t, "pago")) return "pago"
        return null
    }

    // ---------- deudores ----------
    fun deudor(texto: String, deudores: List<Deudor>): Deudor? {
        val t = norm(texto)
        return deudores.filter { d ->
            val n = norm(d.nombre)
            contiene(t, n) || (n.split(" ").firstOrNull()?.let { it.length >= 3 && contiene(t, it) } ?: false)
        }.maxByOrNull { it.nombre.length }
    }

    // ---------- nota ----------
    private val RELLENO = listOf("dolares", "dolar", "pesos", "bucks", "varos", "$")

    /** Lo que se compró / de qué fue, quitando monto, fuente y palabras de relleno. */
    fun nota(texto: String, montoTxt: String?, fuenteTerm: String?): String {
        var t = norm(texto)
        if (montoTxt != null) t = t.replaceFirst(montoTxt, " ")
        if (fuenteTerm != null) {
            t = t.replace(Regex("(?:con|en|de|desde|a|al|por)?\\s*(?:la|mi|el)?\\s*(?:tarjeta)?\\s*(?:de credito)?\\s*" + Regex.escape(fuenteTerm)), " ")
        }
        for (r in RELLENO) t = (" $t ").replace(" $r ", " ")
        t = t.replace(Regex("\\s+"), " ").trim()
        val m = Regex("(?:para comprar|para pagar|para|en|por|de)\\s+(.+)$").find(t)
        val r = (m?.groupValues?.get(1) ?: "").trim()
            .removePrefix("la ").removePrefix("el ").removePrefix("unas ").removePrefix("unos ").removePrefix("un ").removePrefix("una ")
            .trim().trimEnd('.', ',')
        return r.replaceFirstChar { it.uppercase() }
    }
}
