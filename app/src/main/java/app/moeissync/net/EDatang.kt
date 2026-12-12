package app.moeissync.net

import app.moeissync.data.Logic
import org.json.JSONArray
import org.json.JSONObject

/** eDatang (chsmelaka.com) student list and daily check-ins. */
object EDatang {
    data class Rec(val id: String, val name: String, val cls: String, val time: String?, val late: Boolean)

    private fun array(body: String): JSONArray {
        val t = body.trim()
        if (t.startsWith("[")) return JSONArray(t)
        val o = JSONObject(t)
        for (k in listOf("data", "students", "attendance")) o.optJSONArray(k)?.let { return it }
        throw IllegalStateException("eDatang sent an unexpected reply.")
    }

    private fun get(url: String): JSONArray {
        val r = Http.request(url, headers = mapOf("Accept" to "application/json"), withCookies = false)
        if (r.code != 200) throw IllegalStateException("eDatang answered ${r.code}.")
        return array(r.body)
    }

    private fun JSONObject.str(vararg keys: String): String {
        for (k in keys) {
            val v = opt(k)
            if (v != null && v != JSONObject.NULL && v.toString().isNotBlank()) return v.toString().trim()
        }
        return ""
    }

    private fun parse(a: JSONArray): List<Rec> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Rec(
            id = o.str("id", "student_id"),
            name = o.str("name"),
            cls = o.str("class"),
            time = o.str("attendance_time").ifEmpty { null },
            late = (o.optString("late_count").toIntOrNull() ?: 0) > 0,
        )
    }

    fun students(base: String): List<Rec> = parse(get("$base/api/school/getStudents"))

    fun attendance(base: String, apiDate: String): List<Rec> =
        parse(get("$base/api/school/edatang/getAttendance?date=$apiDate"))

    /** Map of normalised name -> record, for matching MOEIS names. */
    fun byName(list: List<Rec>): Map<String, Rec> = list.associateBy { Logic.normName(it.name) }
}
