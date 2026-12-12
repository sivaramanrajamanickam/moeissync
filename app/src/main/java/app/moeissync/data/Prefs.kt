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

    // ---- Login pathway (editable in Settings, learned when the user taps through) ----
    var idmeLoginUrl: String
        get() = p.getString("idmeLoginUrl", null) ?: DEFAULT_IDME_LOGIN
        set(v) = p.edit().putString("idmeLoginUrl", v.trim()).apply()

    var idmeAppsUrl: String
        get() = p.getString("idmeAppsUrl", null) ?: DEFAULT_IDME_APPS
        set(v) = p.edit().putString("idmeAppsUrl", v.trim()).apply()

    var appLinkText: String
        get() = p.getString("appLinkText", null) ?: DEFAULT_APP_LINK
        set(v) = p.edit().putString("appLinkText", v.trim()).apply()

    var kehadiranUrl: String
        get() = p.getString("kehadiranUrl", null) ?: DEFAULT_KEHADIRAN
        set(v) = p.edit().putString("kehadiranUrl", v.trim()).apply()

    fun resetPathway() = p.edit().remove("idmeLoginUrl").remove("idmeAppsUrl")
        .remove("appLinkText").remove("kehadiranUrl").apply()

    companion object {
        const val DEFAULT_EDATANG = "https://www.chsmelaka.com"
        const val DEFAULT_IDME_LOGIN = "https://idme.moe.gov.my/login"
        const val DEFAULT_IDME_APPS = "https://idme.moe.gov.my/list_aplikasi"
        const val DEFAULT_APP_LINK = "Pengurusan Murid"
        const val DEFAULT_KEHADIRAN = "https://moeispel.moe.gov.my/sahsiah/kehadiran/tabguru"
    }
}
