package app.moeissync

import app.moeissync.data.Logic
import app.moeissync.data.Reasons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogicTest {
    @Test fun classCodes() {
        assertEquals("3M", Logic.classCode("TINGKATAN TIGA MERAH"))
        assertEquals("1B", Logic.classCode("Tingkatan Satu Biru"))
        assertEquals("5U", Logic.classCode("5 UNGU"))
        assertEquals("PB", Logic.classCode("PERALIHAN BIRU"))
        assertNull(Logic.classCode("KELAS KHAS"))
    }

    @Test fun dates() {
        val d = LocalDate.of(2026, 11, 11)
        assertEquals("11/11/2026", Logic.moeisDate(d))
        assertEquals("2026-11-11", Logic.apiDate(d))
        assertEquals("RABU", Logic.dayName(d))
    }

    @Test fun names() {
        assertEquals("SIVARAMAN A L P RAJAMANICKAM", Logic.normName(" Sivaraman a/l p.rajamanickam "))
    }

    @Test fun saveFieldsLikeJquery() {
        val f = Logic.saveFields("T", "11/11/2026", "K1", true,
            listOf(Logic.Absent("ID1", "ALI", "N", "N0040027")))
        val body = Logic.encodeForm(f)
        assertTrue(body.startsWith("_token=T&rekodtidakhadir%5B0%5D%5Bidpelajar%5D=ID1"))
        assertTrue(body.endsWith("tarikh=11%2F11%2F2026&kelas=K1&statussimpan=simpansah"))
    }

    @Test fun parsePage() {
        val html = """
            <input type="hidden" name="_token" value="abc123">
            <select class="x" name="txtNamakelas" id="txtNamakelas"><option value="">Sila Pilih</option>
            <option value="KLS0001" selected>TINGKATAN TIGA MERAH</option></select>
            <script>sebabArray = [ {'id_sebab_thadir' : 'N0040027', 'keterangan' : 'MALAS KE SEKOLAH', 'kategori' : 'N', 'status' : '1'}, ];</script>
        """
        assertEquals("abc123", Logic.parseToken(html))
        assertEquals(listOf(Logic.MoeisClass("KLS0001", "TINGKATAN TIGA MERAH")), Logic.parseClasses(html))
        assertEquals(Reasons.Sebab("N0040027", "MALAS KE SEKOLAH", "N"), Logic.parseSebab(html).single())
    }

    @Test fun builtInReasons() {
        assertEquals(98, Reasons.builtIn.size)
        assertEquals("PONTENG", Reasons.kategori[0].name)
        assertEquals("MASALAH KELUARGA", Reasons.kategori[1].name)
        assertTrue(Reasons.builtIn.all { r -> Reasons.kategori.any { it.code == r.kategori } })
    }
}
