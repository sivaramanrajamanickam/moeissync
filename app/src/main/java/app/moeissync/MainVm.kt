package app.moeissync

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.moeissync.data.Creds
import app.moeissync.data.Logic
import app.moeissync.net.EDatang
import app.moeissync.net.Moeis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class Screen { Home, Login, Proof, Settings, Crashes, OtherClass }

enum class Mark { CHECKED_IN, NO_CHECKIN, NOT_IN_EDATANG, NO_DATA }

data class StudentRow(
    val id: String,
    val name: String,
    /** idMe column: true hadir, false tidak hadir, null not marked yet (new day). */
    val present: Boolean?,
    val kategori: String?,
    val sebab: String?,
    val mark: Mark,
    val time: String?,
    val late: Boolean,
    val moeisKategori: String?,
    val moeisSebab: String?,
    /** What eDatang alone suggests; null when eDatang can't tell. */
    val edatangPresent: Boolean?,
) {
    val disagrees get() = edatangPresent != null && present != null && edatangPresent != present
    val complete get() = present == true || (present == false && !kategori.isNullOrEmpty() && !sebab.isNullOrEmpty())
}

data class DayInfo(
    val classId: String,
    val className: String,
    val date: LocalDate,
    val confirmed: Boolean,
    val holidayNote: String?,
    val edatangCount: Int,
    val moeisSaved: Boolean = false,
)

class MainVm : ViewModel() {
    private val app get() = App.instance

    var screen by mutableStateOf(Screen.Home)
    var loggedIn by mutableStateOf<Boolean?>(null)
    var classes by mutableStateOf<List<Logic.MoeisClass>>(emptyList())
    var classId by mutableStateOf<String?>(app.prefs.lastClassId)
    var date by mutableStateOf(LocalDate.now())
    val rows = mutableStateListOf<StudentRow>()
    var day by mutableStateOf<DayInfo?>(null)
    var busy by mutableStateOf<String?>(null)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var showErrors by mutableStateOf(false)
    var askCreds by mutableStateOf(false)
    var proofTarget by mutableStateOf<DayInfo?>(null)

    /** What to do after a successful login. */
    private var afterLogin: (() -> Unit)? = null
    private var studentsCache: List<EDatang.Rec>? = null

    init {
        if (app.creds.load() == null) askCreds = true else checkSession()
    }

    val className get() = classes.firstOrNull { it.id == classId }?.name

    fun checkSession(then: (() -> Unit)? = null) {
        viewModelScope.launch {
            busy = "Checking MOEIS login…"
            val r = withContext(Dispatchers.IO) { runCatching { Moeis.openPage() } }
            busy = null
            r.onSuccess { page ->
                loggedIn = true
                classes = page.classes
                if (classId == null || page.classes.none { it.id == classId }) classId = page.classes.firstOrNull()?.id
                then?.invoke()
            }.onFailure { e ->
                loggedIn = false
                if (e is Moeis.NotLoggedIn) {
                    afterLogin = then
                    if (app.creds.load() != null) screen = Screen.Login else askCreds = true
                } else fail("Opening MOEIS", e)
            }
        }
    }

    fun startLogin(then: (() -> Unit)? = null) {
        afterLogin = then ?: afterLogin
        screen = Screen.Login
    }

    fun onLoginSuccess() {
        screen = Screen.Home
        Moeis.forgetToken()
        val next = afterLogin
        afterLogin = null
        checkSession(next)
    }

    fun onLoginGaveUp(reason: String) {
        screen = Screen.Home
        loggedIn = false
        fail("idMe login", Exception(reason))
    }

    fun selectClass(id: String) {
        classId = id
        app.prefs.lastClassId = id
        rows.clear(); day = null; moeisOnly = emptyList(); edatangOnly = emptyList()
    }

    fun selectDate(d: LocalDate) {
        date = d
        rows.clear(); day = null; moeisOnly = emptyList(); edatangOnly = emptyList()
    }

    private fun fail(step: String, e: Throwable) {
        val msg = e.message ?: e.javaClass.simpleName
        error = "$step failed: $msg"
        CrashReporter.write(app, Thread.currentThread(), e, fatal = false)
        Notifier.failed(app, step, msg)
    }

    fun importDay() {
        val cid = classId
        if (cid == null) { error = "Choose a class first."; return }
        val d = date
        error = null; notice = null; showErrors = false
        viewModelScope.launch {
            var step = "Loading class from MOEIS"
            try {
                busy = "Loading class list from MOEIS…"
                val moeisDay = withContext(Dispatchers.IO) { Moeis.loadDay(cid, Logic.moeisDate(d)) }
                step = "Reading eDatang"
                busy = "Reading eDatang check-ins…"
                val base = app.prefs.edatangBase
                val att = withContext(Dispatchers.IO) { EDatang.attendance(base, Logic.apiDate(d)) }
                val master = studentsCache ?: withContext(Dispatchers.IO) {
                    runCatching { EDatang.students(base) }.getOrNull()
                }?.also { studentsCache = it }
                lastMoeis = moeisDay; lastAtt = att; lastMaster = master
                lastSaved = moeisDay.confirmed || moeisDay.students.any { it.kategori != null }
                val saved = moeisDay.confirmed || moeisDay.students.any { it.kategori != null }
                day = DayInfo(cid, className ?: cid, d, moeisDay.confirmed, moeisDay.holidayNote, att.size, saved)
                buildRows()
                if (moeisOnly.isNotEmpty() || edatangOnly.isNotEmpty()) {
                    showNameDiff = true
                    Notifier.warn(app, "Name differences found", "${moeisOnly.size + edatangOnly.size} name(s) differ between MOEIS and eDatang. Open the app to review.")
                }
                notice = when {
                    moeisDay.students.isEmpty() -> "MOEIS returned no students for this class and date."
                    att.isEmpty() -> "The API has no check-ins for ${Logic.moeisDate(d)} (holiday or weekend?)."
                    !saved -> "New day: the idMe column is empty. Tap \"Ikut API untuk semua\" or mark each student."
                    else -> null
                }
            } catch (e: Moeis.NotLoggedIn) {
                loggedIn = false
                startLogin { importDay() }
            } catch (e: Exception) {
                fail(step, e)
            } finally {
                busy = null
            }
        }
    }

    private var lastMoeis: Moeis.Day? = null
    private var lastAtt: List<EDatang.Rec> = emptyList()
    private var lastMaster: List<EDatang.Rec>? = null
    private var lastSaved = false

    var moeisOnly by mutableStateOf<List<String>>(emptyList())
    var edatangOnly by mutableStateOf<List<String>>(emptyList())
    var showNameDiff by mutableStateOf(false)

    fun linkName(edName: String, moeisId: String) {
        app.prefs.setAlias(Logic.normName(edName), moeisId)
        buildRows(keepEdits = true)
    }

    fun ignoreName(edName: String) {
        app.prefs.setIgnored(Logic.normName(edName), true)
        buildRows(keepEdits = true)
    }

    val moeisStudents get() = lastMoeis?.students ?: emptyList()

    /** true = rows follow eDatang, false = rows follow what MOEIS has saved. */
    fun buildRows(keepEdits: Boolean = false) {
        val old = if (keepEdits) rows.associateBy { it.id } else emptyMap()
        val moeisDay = lastMoeis ?: return
        val att = lastAtt
        val aliases = app.prefs.aliases()
        val ignored = app.prefs.ignored()
        val idToNorm = moeisDay.students.associate { it.id to Logic.normName(it.name) }
        // eDatang names linked by the user to a MOEIS student count under the MOEIS name.
        fun key(edName: String): String {
            val n = Logic.normName(edName)
            return aliases[n]?.let { idToNorm[it] } ?: n
        }
        val attByName = att.associateBy { key(it.name) }
        val masterNames = lastMaster?.map { key(it.name) }?.toHashSet()
        val moeisNames = idToNorm.values.toHashSet()

        // Name differences between the two lists, for the user to sort out.
        val code = Logic.classCode(day?.className ?: className ?: "")
        moeisOnly = if (masterNames == null) emptyList()
            else moeisDay.students.filter { Logic.normName(it.name) !in masterNames }.map { it.name }
        edatangOnly = (lastMaster ?: emptyList())
            .filter { code != null && it.cls.trim().equals(code, ignoreCase = true) }
            .filter { key(it.name) !in moeisNames && Logic.normName(it.name) !in ignored }
            .map { it.name }
        rows.clear()
        moeisDay.students.forEach { s ->
            val n = Logic.normName(s.name)
            val rec = attByName[n]
            val mark = when {
                att.isEmpty() -> Mark.NO_DATA
                rec != null -> Mark.CHECKED_IN
                masterNames != null && n !in masterNames -> Mark.NOT_IN_EDATANG
                else -> Mark.NO_CHECKIN
            }
            val moeisPresent = s.kategori == null
            val edPresent = when (mark) {
                Mark.CHECKED_IN -> true
                Mark.NO_CHECKIN -> false
                else -> null
            }
            // idMe column starts as MOEIS has it; on a day never saved it starts empty.
            val prev = old[s.id]
            val present: Boolean? = prev?.present ?: if (lastSaved) moeisPresent else null
            rows += StudentRow(
                id = s.id, name = s.name, present = present,
                kategori = prev?.kategori ?: if (present == false) s.kategori else null,
                sebab = prev?.sebab ?: if (present == false) s.sebab else null,
                mark = mark, time = rec?.time, late = rec?.late == true,
                moeisKategori = s.kategori, moeisSebab = s.sebab,
                edatangPresent = edPresent,
            )
        }
        showErrors = false
    }

    fun setPresent(i: Int, present: Boolean) {
        val r = rows[i]
        rows[i] = if (present) r.copy(present = true, kategori = null, sebab = null)
        else r.copy(present = false, kategori = r.moeisKategori, sebab = r.moeisSebab)
    }

    fun setKategori(i: Int, k: String) {
        val r = rows[i]
        if (r.kategori != k) rows[i] = r.copy(kategori = k, sebab = null)
    }

    fun setSebab(i: Int, s: String) { rows[i] = rows[i].copy(sebab = s) }

    fun markAllPresent() { rows.indices.forEach { setPresent(it, true) } }

    val absentRows get() = rows.filter { it.present == false }

    /** Copy the API (eDatang) answer into the idMe column for one student. */
    fun useApi(i: Int) {
        val r = rows[i]
        r.edatangPresent?.let { setPresent(i, it) }
    }

    /** Copy the API answer into the idMe column for every student eDatang knows about. */
    fun useApiForAll() { rows.indices.forEach { useApi(it) } }

    /** Put the idMe column back to what MOEIS has saved. */
    fun resetToIdme() { buildRows(keepEdits = false) }

    /** Returns an error message, or null when ready to upload. */
    fun validate(): String? {
        if (day == null || rows.isEmpty()) return "Import the class first."
        val unmarked = rows.count { it.present == null }
        val noReason = rows.count { it.present == false && !it.complete }
        if (unmarked + noReason > 0) {
            showErrors = true
            return listOfNotNull(
                if (unmarked > 0) "$unmarked student(s) not marked Hadir or Tidak Hadir yet" else null,
                if (noReason > 0) "$noReason absent student(s) need Kategori and Sebab" else null,
            ).joinToString(". ") + "."
        }
        return null
    }

    fun upload(confirm: Boolean) {
        val info = day ?: return
        val absent = absentRows.map { Logic.Absent(it.id, it.name, it.kategori!!, it.sebab!!) }
        val stepName = if (confirm) "Simpan & Sahkan" else "Simpan"
        error = null; notice = null
        viewModelScope.launch {
            try {
                busy = "Uploading to MOEIS…"
                val res = withContext(Dispatchers.IO) {
                    Moeis.save(info.classId, Logic.moeisDate(info.date), confirm, absent)
                }
                busy = "Checking what MOEIS saved…"
                val check = withContext(Dispatchers.IO) { Moeis.loadDay(info.classId, Logic.moeisDate(info.date)) }
                val savedAbsent = check.students.filter { it.kategori != null }.map { it.id }.toSet()
                val wanted = absent.map { it.idPelajar }.toSet()
                val ok = savedAbsent == wanted
                val summary = "${info.className}, ${Logic.moeisDate(info.date)}: " +
                    "${check.students.size - savedAbsent.size} hadir, ${savedAbsent.size} tidak hadir"
                if (ok) {
                    notice = "✓ Saved to MOEIS. $summary" + if (confirm && check.confirmed) " (disahkan)" else ""
                    Notifier.done(app, "MOEIS updated", summary)
                    day = info.copy(confirmed = check.confirmed)
                    if (confirm && app.prefs.showProof) {
                        proofTarget = info
                        screen = Screen.Proof
                    }
                } else {
                    val msg = "MOEIS accepted the upload but now shows ${savedAbsent.size} absent instead of ${wanted.size}. Please check the page."
                    fail(stepName, Exception(msg))
                }
            } catch (e: Moeis.NotLoggedIn) {
                loggedIn = false
                startLogin { upload(confirm) }
            } catch (e: Exception) {
                fail(stepName, e)
            } finally {
                busy = null
            }
        }
    }

    // ---- "Semak kelas lain": eDatang only, any class ----
    data class ApiStudent(val name: String, val present: Boolean, val time: String?, val late: Boolean)

    var otherClasses by mutableStateOf<List<String>>(emptyList())
    var otherClass by mutableStateOf<String?>(null)
    var otherDate by mutableStateOf(LocalDate.now())
    var otherList by mutableStateOf<List<ApiStudent>>(emptyList())
    var otherBusy by mutableStateOf(false)
    var otherError by mutableStateOf<String?>(null)

    fun openOtherClass() {
        screen = Screen.OtherClass
        if (otherClasses.isEmpty()) loadOther()
    }

    fun loadOther() {
        otherError = null
        viewModelScope.launch {
            otherBusy = true
            try {
                val base = app.prefs.edatangBase
                val master = studentsCache ?: withContext(Dispatchers.IO) { EDatang.students(base) }.also { studentsCache = it }
                otherClasses = master.map { it.cls.trim() }.filter { it.isNotEmpty() }.distinct().sortedWith(compareBy({ if (it == "PB") "0" else it.take(1) }, { it }))
                val cls = otherClass ?: Logic.classCode(className ?: "")?.takeIf { it in otherClasses } ?: otherClasses.firstOrNull()
                otherClass = cls
                if (cls != null) {
                    val att = withContext(Dispatchers.IO) { EDatang.attendance(base, Logic.apiDate(otherDate)) }
                    val byName = EDatang.byName(att)
                    otherList = master.filter { it.cls.trim() == cls }
                        .map { st ->
                            val r = byName[Logic.normName(st.name)]
                            ApiStudent(st.name, r != null, r?.time, r?.late == true)
                        }
                        .sortedWith(compareBy({ it.present }, { it.name }))
                }
            } catch (e: Exception) {
                otherError = "Couldn't read eDatang: ${e.message}"
                Notifier.failed(app, "Semak kelas lain", e.message ?: "error")
            } finally { otherBusy = false }
        }
    }

    fun openProof() {
        proofTarget = day
        screen = Screen.Proof
    }

    fun saveCreds(ic: String, pw: String) {
        app.creds.save(Creds.Login(ic.trim(), pw))
        askCreds = false
        startLogin(afterLogin)
    }
}

