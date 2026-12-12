package app.moeissync.data

import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Pure helpers with no Android dependencies, so they can be unit tested. */
object Logic {
    private val MOEIS_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /** MOEIS / idMe style: 11/11/2026 */
    fun moeisDate(d: LocalDate): String = d.format(MOEIS_DATE)

    /** eDatang API style: 2026-11-11 */
    fun apiDate(d: LocalDate): String = d.format(API_DATE)

    private val DAYS = listOf("ISNIN", "SELASA", "RABU", "KHAMIS", "JUMAAT", "SABTU", "AHAD")
    fun dayName(d: LocalDate): String = DAYS[d.dayOfWeek.value - 1]

    /** Upper case, letters and digits only, single spaces. */
    fun normName(s: String): String =
        s.uppercase().replace(Regex("[^A-Z0-9]+"), " ").trim()

    private val FORM_WORDS = mapOf(
        "SATU" to "1", "DUA" to "2", "TIGA" to "3", "EMPAT" to "4", "LIMA" to "5", "ENAM" to "6"
    )
    private val COLOURS = mapOf(
        "BIRU" to "B", "HIJAU" to "H", "KUNING" to "K", "MERAH" to "M", "PERANG" to "P", "UNGU" to "U"
    )

    /**
     * "TINGKATAN TIGA MERAH" -> "3M", "3 MERAH" -> "3M", "PERALIHAN ..." -> "PB".
     * Returns null when the name can't be understood.
     */
    fun classCode(moeisClassName: String): String? {
        val words = normName(moeisClassName).split(" ").filter { it.isNotEmpty() }
        if (words.any { it == "PERALIHAN" }) return "PB"
        val form = words.firstNotNullOfOrNull { w -> FORM_WORDS[w] ?: w.takeIf { it.length == 1 && it[0] in '1'..'6' } }
        val colour = words.firstNotNullOfOrNull { COLOURS[it] }
        return if (form != null && colour != null) form + colour else null
    }

    /** Same encoding jQuery uses for $.ajax({data: {...}}) with an array of objects. */
    fun encodeForm(fields: List<Pair<String, String>>): String =
        fields.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }

    data class Absent(val idPelajar: String, val nama: String, val kategori: String, val sebab: String)

    fun saveFields(
        token: String, tarikh: String, kelas: String, confirm: Boolean, absent: List<Absent>
    ): List<Pair<String, String>> {
        val out = mutableListOf("_token" to token)
        absent.forEachIndexed { i, a ->
            out += "rekodtidakhadir[$i][idpelajar]" to a.idPelajar
            out += "rekodtidakhadir[$i][namamurid]" to a.nama
            out += "rekodtidakhadir[$i][kategori]" to a.kategori
            out += "rekodtidakhadir[$i][sebab]" to a.sebab
        }
        out += "tarikh" to tarikh
        out += "kelas" to kelas
        out += "statussimpan" to (if (confirm) "simpansah" else "simpan")
        return out
    }

    // ---- HTML parsing of the MOEIS tabguru page ----

    fun parseToken(html: String): String? =
        Regex("""name=["']_token["'][^>]*value=["']([^"']+)""").find(html)?.groupValues?.get(1)
            ?: Regex("""value=["']([^"']+)["'][^>]*name=["']_token["']""").find(html)?.groupValues?.get(1)
            ?: Regex("""name=["']csrf-token["'][^>]*content=["']([^"']+)""").find(html)?.groupValues?.get(1)

    data class MoeisClass(val id: String, val name: String)

    fun parseClasses(html: String): List<MoeisClass> {
        val sel = Regex("""<select[^>]*name=["']txtNamakelas["'][^>]*>(.*?)</select>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1) ?: return emptyList()
        return Regex("""<option[^>]*value=["']([^"']*)["'][^>]*>(.*?)</option>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(sel)
            .map { MoeisClass(it.groupValues[1].trim(), it.groupValues[2].replace(Regex("<[^>]+>"), "").trim()) }
            .filter { it.id.isNotEmpty() }
            .distinctBy { it.id }
            .toList()
    }

    fun parseSebab(html: String): List<Reasons.Sebab> {
        val re = Regex(
            """['"]id_sebab_thadir['"]\s*:\s*['"]([^'"]+)['"]\s*,\s*['"]keterangan['"]\s*:\s*['"]([^'"]*)['"]\s*,\s*['"]kategori['"]\s*:\s*['"]([^'"]*)['"]"""
        )
        return re.findAll(html).map { Reasons.Sebab(it.groupValues[1], it.groupValues[2].trim(), it.groupValues[3]) }
            .distinctBy { it.id }.toList()
    }
}
