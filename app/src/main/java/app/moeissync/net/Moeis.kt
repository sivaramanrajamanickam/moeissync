package app.moeissync.net

import app.moeissync.data.Logic
import app.moeissync.data.Reasons
import org.json.JSONArray
import org.json.JSONObject

/** Talks to MOEIS Murid (moeispel.moe.gov.my) using the idMe session cookies. */
object Moeis {
    const val BASE = "https://moeispel.moe.gov.my"
    val TABGURU: String get() = runCatching { app.moeissync.App.instance.prefs.kehadiranUrl }
        .getOrDefault(app.moeissync.data.Prefs.DEFAULT_KEHADIRAN)
    private const val LOAD = "$BASE/sahsiah/kehadiran/ajaxloadkehadiranharian"
    private const val SAVE = "$BASE/sahsiah/kehadiran/tabguru/kemaskiniKehadiranHarian"

    class NotLoggedIn : Exception("MOEIS session has ended. Please log in to idMe again.")
    class MoeisError(msg: String) : Exception(msg)

    data class Page(val token: String, val classes: List<Logic.MoeisClass>)

    data class Student(
        val id: String,
        val name: String,
        val kategori: String?,   // set when MOEIS already has this student absent
        val sebab: String?,
    )

    data class Day(
        val students: List<Student>,
        val absentCount: Int,
        val presentCount: Int,
        val confirmed: Boolean,
        val holidayNote: String?,
    )

    @Volatile
    private var token: String? = null

    private fun ajaxHeaders(t: String) = mapOf(
        "X-Requested-With" to "XMLHttpRequest",
        "X-CSRF-TOKEN" to t,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Origin" to BASE,
        "Referer" to TABGURU,
    )

    /** Opens the attendance page: checks the session, reads the token, classes and reason list. */
    fun openPage(): Page {
        val r = Http.request(TABGURU, headers = mapOf("Accept" to "text/html"))
        if (r.code in 300..399 || r.code == 401 || r.code == 419) throw NotLoggedIn()
        if (r.code != 200) throw MoeisError("MOEIS answered ${r.code} when opening Kehadiran.")
        val html = r.body
        val t = Logic.parseToken(html)
        if (t == null || !html.contains("txtNamakelas")) throw NotLoggedIn()
        token = t
        val sebab = Logic.parseSebab(html)
        if (sebab.size >= 20) Reasons.current = sebab
        return Page(t, Logic.parseClasses(html))
    }

    private fun ensureToken(): String = token ?: openPage().token

    private fun asJson(r: Http.Resp, what: String): JSONObject {
        if (r.code in 300..399 || r.code == 401 || r.code == 419) throw NotLoggedIn()
        if (r.code != 200) throw MoeisError("MOEIS answered ${r.code} while $what.")
        val body = r.body.trim()
        if (!body.startsWith("{")) {
            if (body.contains("idme", ignoreCase = true) || body.contains("<html", ignoreCase = true)) throw NotLoggedIn()
            throw MoeisError("MOEIS sent an unexpected reply while $what.")
        }
        return JSONObject(body)
    }

    fun loadDay(classId: String, moeisDate: String): Day {
        val t = ensureToken()
        val body = Logic.encodeForm(
            listOf(
                "_token" to t,
                "id_profile_kelas" to classId,
                "tarikhpilihan" to moeisDate,
                "draw" to "1",
                "start" to "0",
                "length" to "-1",
            )
        )
        val j = asJson(Http.request(LOAD, "POST", body, ajaxHeaders(t)), "loading the class list")
        return parseDay(j)
    }

    fun parseDay(j: JSONObject): Day {
        val arr = j.optJSONArray("data") ?: JSONArray()
        val list = (0 until arr.length()).map { i ->
            val row = arr.getJSONObject(i)
            val lt = row.optJSONArray("laporan_takhadir")
            var kat: String? = null
            var seb: String? = null
            if (lt != null && lt.length() > 0) {
                val first = lt.getJSONObject(0)
                val th = first.optJSONObject("thadir")
                seb = th?.optString("id_sebab_thadir")?.takeIf { it.isNotEmpty() } ?: first.optString("id_sebab_thadir")
                kat = th?.optString("id_kat_thadir")?.takeIf { it.isNotEmpty() } ?: seb?.take(1)
            }
            Student(
                id = row.optString("id_individu"),
                name = row.optString("namamurid").trim(),
                kategori = kat,
                sebab = seb,
            )
        }
        val hol = j.optJSONArray("allholidays")
        val status = j.optString("statushari", "")
        val holidayNote = when {
            hol != null && hol.length() > 0 && status.isNotBlank() && status != "null" -> status
            else -> null
        }
        return Day(
            students = list,
            absentCount = j.optInt("biltidakhadir", -1),
            presentCount = j.optInt("bilhadir", -1),
            confirmed = j.optInt("rekodSahHadirBulanan", 0) > 0,
            holidayNote = holidayNote,
        )
    }

    data class SaveResult(val absent: Int, val present: Int, val raw: String)

    fun save(classId: String, moeisDate: String, confirm: Boolean, absent: List<Logic.Absent>): SaveResult {
        val t = ensureToken()
        val body = Logic.encodeForm(Logic.saveFields(t, moeisDate, classId, confirm, absent))
        val r = Http.request(SAVE, "POST", body, ajaxHeaders(t))
        val j = asJson(r, "saving attendance")
        return SaveResult(j.optInt("biltidakhadir", -1), j.optInt("bilhadir", -1), r.body.take(500))
    }

    fun forgetToken() { token = null }
}
