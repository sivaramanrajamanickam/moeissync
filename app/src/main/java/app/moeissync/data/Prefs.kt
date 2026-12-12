package app.moeissync.data

import android.content.Context

class Prefs(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var autoLogin: Boolean
        get() = p.getBoolean("autoLogin", true)
        set(v) = p.edit().putBoolean("autoLogin", v).apply()

    /** After "Simpan & Sahkan", open the MOEIS page and take a screenshot. */
    var showProof: Boolean
        get() = p.getBoolean("showProof", true)
        set(v) = p.edit().putBoolean("showProof", v).apply()

    var edatangBase: String
        get() = p.getString("edatangBase", DEFAULT_EDATANG) ?: DEFAULT_EDATANG
        set(v) = p.edit().putString("edatangBase", v.trim().trimEnd('/')).apply()

    var lastClassId: String?
        get() = p.getString("lastClassId", null)
        set(v) = p.edit().putString("lastClassId", v).apply()

    /** eDatang name (normalised) -> MOEIS student id, for names spelled differently. */
    fun aliases(): Map<String, String> =
        p.getStringSet("aliases", emptySet())!!.mapNotNull { e ->
            e.split("\u0001").takeIf { it.size == 2 }?.let { it[0] to it[1] }
        }.toMap()

    fun setAlias(edName: String, moeisId: String?) {
        val m = aliases().toMutableMap()
        if (moeisId == null) m.remove(edName) else m[edName] = moeisId
        p.edit().putStringSet("aliases", m.map { it.key + "\u0001" + it.value }.toSet()).apply()
    }

    /** eDatang names (normalised) the user chose to ignore. */
    fun ignored(): Set<String> = p.getStringSet("ignored", emptySet())!!.toSet()

    fun setIgnored(edName: String, ignore: Boolean) {
        val s = ignored().toMutableSet()
        if (ignore) s += edName else s -= edName
        p.edit().putStringSet("ignored", s).apply()
    }

    fun clearNameLinks() = p.edit().remove("aliases").remove("ignored").apply()

    companion object {
        const val DEFAULT_EDATANG = "https://www.chsmelaka.com"
    }
}
