package app.moeissync.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moeissync.Mark
import app.moeissync.MainVm
import app.moeissync.StudentRow
import app.moeissync.Screen
import app.moeissync.data.Logic
import app.moeissync.data.Reasons
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: MainVm) {
    var pickDate by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Boolean?>(null) }
    val busy = vm.busy != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("MOEIS Sync", fontWeight = FontWeight.Bold)
                        Text(
                            when (vm.loggedIn) {
                                true -> "Logged in to MOEIS"
                                false -> "Not logged in"
                                null -> "Checking login…"
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { vm.openOtherClass() }) { Text("Kelas lain") }
                    IconButton(onClick = { vm.screen = Screen.Settings }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            if (vm.rows.isNotEmpty()) {
                Surface(shadowElevation = 8.dp) {
                    Column(Modifier.padding(12.dp)) {
                        val hadir = vm.rows.count { it.present == true }
                        val absent = vm.rows.count { it.present == false }
                        val blank = vm.rows.count { it.present == null }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            Chip("$hadir Hadir", Present, PresentBg)
                            Chip("$absent Tidak Hadir", Absent, AbsentBg)
                            if (blank > 0) Chip("$blank belum ditanda", Late, Color(0xFFFFF3E0))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { vm.error = vm.validate(); if (vm.error == null) confirm = false },
                                enabled = !busy, modifier = Modifier.weight(1f),
                            ) { Text("Simpan") }
                            Button(
                                onClick = { vm.error = vm.validate(); if (vm.error == null) confirm = true },
                                enabled = !busy, modifier = Modifier.weight(1f),
                            ) { Text("Simpan & Sahkan") }
                        }
                    }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = pad.calculateTopPadding() + 4.dp, bottom = pad.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { PickerCard(vm, busy, onPickDate = { pickDate = true }) }
            vm.busy?.let { msg ->
                item {
                    Column {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(msg, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
            if (vm.loggedIn == false && !busy) item { LoginCard(vm) }
            vm.error?.let { item { Banner(it, Absent, AbsentBg) } }
            vm.notice?.let { item { Banner(it, Color(0xFF1A237E), Color(0xFFE8EAF6)) } }
            if (vm.day != null) item { DayCard(vm) }
            if (vm.rows.isNotEmpty()) item { ColumnHeader() }
            itemsIndexed(vm.rows, key = { _, r -> r.id }) { i, r -> StudentCard(vm, i, r) }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = vm.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        vm.selectDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }

    if (vm.showNameDiff) NameDiffDialog(vm)

    confirm?.let { sah ->
        val d = vm.day
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (sah) "Simpan & Sahkan?" else "Simpan?") },
            text = {
                Column {
                    Text("${d?.className}, ${d?.let { Logic.moeisDate(it.date) }}")
                    Spacer(Modifier.height(8.dp))
                    val abs = vm.absentRows
                    if (abs.isEmpty()) Text("All ${vm.rows.size} students hadir.")
                    else {
                        Text("Tidak hadir (${abs.size}):", fontWeight = FontWeight.SemiBold)
                        abs.forEach { Text("• ${it.name}: ${Reasons.sebabName(it.sebab)}", fontSize = 13.sp) }
                    }
                    if (d?.confirmed == true) {
                        Spacer(Modifier.height(8.dp))
                        Text("This date is already TELAH DISAHKAN in MOEIS. Uploading will change it.", color = Absent, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = { Button(onClick = { confirm = null; vm.upload(sah) }) { Text("Upload") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun PickerCard(vm: MainVm, busy: Boolean, onPickDate: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Kehadiran Harian", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Dropdown(
                label = "Kelas",
                options = vm.classes,
                selected = vm.classes.firstOrNull { it.id == vm.classId },
                text = { it.name },
                onSelect = { vm.selectClass(it.id) },
                enabled = !busy && vm.classes.isNotEmpty(),
                placeholder = if (vm.classes.isEmpty()) "Log in to load classes" else "Sila pilih",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.selectDate(vm.date.minusDays(1)) }, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day")
                }
                Box(Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = "${Logic.moeisDate(vm.date)}  (${Logic.dayName(vm.date)})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tarikh") },
                        trailingIcon = { Icon(Icons.Default.DateRange, "Pick date") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Whole field opens the calendar.
                    Box(Modifier.matchParentSize().clickable(enabled = !busy) { onPickDate() })
                }
                IconButton(onClick = { vm.selectDate(vm.date.plusDays(1)) }, enabled = !busy) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day")
                }
            }
            Button(
                onClick = { if (vm.loggedIn == true) vm.importDay() else vm.checkSession { vm.importDay() } },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Default.Refresh, null)
                Spacer(Modifier.width(8.dp))
                Text("Muat Turun Kehadiran")
            }
        }
    }
}

@Composable
private fun LoginCard(vm: MainVm) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, tint = Late)
            Spacer(Modifier.width(10.dp))
            Text("Log in to idMe to load your classes.", Modifier.weight(1f))
            TextButton(onClick = { vm.checkSession() }) { Text("Log in") }
        }
    }
}

@Composable
private fun Banner(text: String, fg: Color, bg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(12.dp)) {
        Text(text, color = fg, modifier = Modifier.padding(12.dp).fillMaxWidth(), fontSize = 14.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayCard(vm: MainVm) {
    val d = vm.day ?: return
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text("${d.className} · ${Logic.moeisDate(d.date)}", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (d.confirmed) Chip("TELAH DISAHKAN", Present, PresentBg) else Chip("MENUNGGU PENGESAHAN", Late, Color(0xFFFFF3E0))
                Chip("eDatang: ${d.edatangCount} check-ins", Indigo, Color(0xFFE8EAF6))
                d.holidayNote?.let { Chip(it, Late, Color(0xFFFFF3E0)) }
            }
            val diffs = vm.moeisOnly.size + vm.edatangOnly.size
            if (diffs > 0) {
                Surface(color = Color(0xFFFFF3E0), shape = RoundedCornerShape(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, null, tint = Late, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("$diffs name difference${if (diffs > 1) "s" else ""} between MOEIS and eDatang", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.showNameDiff = true }) { Text("Review") }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.useApiForAll() }, modifier = Modifier.weight(1f)) { Text("Ikut API untuk semua", fontSize = 13.sp) }
                OutlinedButton(onClick = { vm.resetToIdme() }, modifier = Modifier.weight(1f)) { Text("Reset ikut idMe", fontSize = 13.sp) }
            }
            Row {
                TextButton(onClick = { vm.markAllPresent() }) { Text("Semua hadir") }
                TextButton(onClick = { vm.importDay() }) { Text("Muat semula") }
                TextButton(onClick = { vm.openProof() }) { Text("Lihat di MOEIS") }
            }
        }
    }
}

private const val W_API = 0.30f
private const val W_IDME = 0.32f
private const val W_SEBAB = 0.38f

@Composable
private fun ColumnHeader() {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFFE8EAF6), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("API eDatang\n(panduan)", Modifier.weight(W_API), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
        Text("idMe\n(rasmi)", Modifier.weight(W_IDME), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Indigo, textAlign = TextAlign.Center)
        Text("Sebab\ntidak hadir", Modifier.weight(W_SEBAB), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Absent)
    }
}

@Composable
private fun StudentCard(vm: MainVm, i: Int, r: StudentRow) {
    val missing = vm.showErrors && !r.complete
    var picking by remember { mutableStateOf(false) }
    val bg = when (r.present) { true -> Color.White; false -> Color(0xFFFFF7F7); null -> Color(0xFFFFFBF2) }
    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        border = if (missing) BorderStroke(2.dp, Absent) else if (r.disagrees) BorderStroke(1.dp, Late) else null,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(24.dp).background(Color(0xFFE8EAF6), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Indigo) }
                Spacer(Modifier.width(8.dp))
                Text(r.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // 1: API guidance
                ApiPanel(r, Modifier.weight(W_API)) { vm.useApi(i) }
                // 2: official idMe status
                Box(Modifier.weight(W_IDME)) { PresenceToggle(r.present) { vm.setPresent(i, it) } }
                // 3: reason
                Box(Modifier.weight(W_SEBAB)) { ReasonCell(r, missing) { picking = true } }
            }
            if (r.moeisSebab != null) {
                Text(
                    "Dalam idMe sekarang: ${Reasons.kategoriName(r.moeisKategori)} · ${Reasons.sebabName(r.moeisSebab)}",
                    fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
    if (picking) ReasonDialog(
        name = r.name, kategori = r.kategori, sebab = r.sebab,
        onPick = { k, sb -> vm.setKategori(i, k); vm.setSebab(i, sb); picking = false },
        onDismiss = { picking = false },
    )
}

@Composable
private fun ReasonCell(r: StudentRow, missing: Boolean, onClick: () -> Unit) {
    when (r.present) {
        true -> Text("—", color = Color.LightGray, modifier = Modifier.padding(start = 8.dp))
        null -> Text("Tanda dahulu", color = Color.Gray, fontSize = 11.sp)
        false -> {
            val chosen = r.sebab != null
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(10.dp))
                    .border(if (missing && !chosen) 2.dp else 1.dp, if (chosen) Indigo else Absent, RoundedCornerShape(10.dp))
                    .clickable { onClick() }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                if (chosen) {
                    Text(Reasons.kategoriName(r.kategori), fontSize = 10.sp, color = Indigo, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(Reasons.sebabName(r.sebab), fontSize = 11.sp, maxLines = 2)
                } else {
                    Text("Pilih sebab ▾", fontSize = 12.sp, color = Absent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReasonDialog(
    name: String, kategori: String?, sebab: String?,
    onPick: (String, String) -> Unit, onDismiss: () -> Unit,
) {
    var kat by remember { mutableStateOf(kategori ?: Reasons.kategori.first().code) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Kategori", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Reasons.kategori.forEach { k ->
                        val on = kat == k.code
                        Box(
                            Modifier
                                .background(if (on) Indigo else Color.White, RoundedCornerShape(50))
                                .border(1.dp, Indigo, RoundedCornerShape(50))
                                .clickable { kat = k.code }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text(k.name, color = if (on) Color.White else Indigo, fontSize = 11.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Sebab", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(Reasons.sebabFor(kat), key = { it.id }) { sb ->
                        val on = sb.id == sebab && kat == kategori
                        Text(
                            (if (on) "● " else "○ ") + sb.name,
                            fontSize = 14.sp,
                            color = if (on) Indigo else Color.Unspecified,
                            modifier = Modifier.fillMaxWidth().clickable { onPick(kat, sb.id) }.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
    )
}

@Composable
private fun ApiPanel(r: StudentRow, modifier: Modifier, onUse: () -> Unit) {
    val (title, sub, fg, bgc) = when (r.mark) {
        Mark.CHECKED_IN -> Quad(if (r.late) "✓ Hadir (lewat)" else "✓ Hadir", r.time ?: "", if (r.late) Late else Present, if (r.late) Color(0xFFFFF3E0) else PresentBg)
        Mark.NO_CHECKIN -> Quad("✕ Tiada rekod", "tidak imbas masuk", Absent, AbsentBg)
        Mark.NOT_IN_EDATANG -> Quad("? Nama tiada", "dalam senarai API", Late, Color(0xFFFFF3E0))
        Mark.NO_DATA -> Quad("– Tiada data", "API kosong hari ini", Color.Gray, Color(0xFFF1F2F6))
    }
    Column(
        modifier.background(bgc, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(title, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (sub.isNotEmpty()) Text(sub, color = fg, fontSize = 11.sp)
        if (r.edatangPresent != null && r.present != r.edatangPresent) {
            Text(
                "← Guna",
                color = Indigo, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onUse() }.padding(top = 2.dp),
            )
        }
    }
}

private data class Quad(val a: String, val b: String, val c: Color, val d: Color)

@Composable
private fun PresenceToggle(present: Boolean?, onChange: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(true to "✓ Hadir", false to "✕ Tidak").forEach { (value, label) ->
            val on = present == value
            val col = if (value) Present else Absent
            Box(
                Modifier.fillMaxWidth().height(32.dp)
                    .background(if (on) col else Color.White, RoundedCornerShape(50))
                    .border(1.dp, col, RoundedCornerShape(50))
                    .clickable { if (!on) onChange(value) },
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (on) Color.White else col, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickKategori(selected: String?, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Reasons.kategori.take(3).forEach { k ->
            val on = selected == k.code
            Box(
                Modifier
                    .background(if (on) Indigo else Color.White, RoundedCornerShape(50))
                    .border(1.dp, Indigo, RoundedCornerShape(50))
                    .clickable { onPick(k.code) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) { Text(k.name, color = if (on) Color.White else Indigo, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
        }
    }
}


@Composable
private fun NameDiffDialog(vm: MainVm) {
    AlertDialog(
        onDismissRequest = { vm.showNameDiff = false },
        title = { Text("Name differences") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.moeisOnly.isNotEmpty()) {
                    item {
                        Text("In MOEIS, but not in eDatang (${vm.moeisOnly.size})", fontWeight = FontWeight.Bold)
                        Text("eDatang can't tell if they came. Check them and tick Hadir or Tidak yourself.", fontSize = 12.sp, color = Color.Gray)
                    }
                    items(vm.moeisOnly.size) { Text("• " + vm.moeisOnly[it], fontSize = 14.sp) }
                }
                if (vm.edatangOnly.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("In eDatang for this class, but not in MOEIS (${vm.edatangOnly.size})", fontWeight = FontWeight.Bold)
                        Text("If it's the same student spelled differently, link it to the MOEIS name (remembered for next time). If the student left or moved class, ignore it. Students can only be added or removed in MOEIS itself.", fontSize = 12.sp, color = Color.Gray)
                    }
                    items(vm.edatangOnly.size) { idx ->
                        val name = vm.edatangOnly[idx]
                        Column {
                            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Dropdown(
                                    label = "Same as MOEIS student",
                                    options = vm.moeisStudents,
                                    selected = null,
                                    text = { it.name },
                                    onSelect = { vm.linkName(name, it.id) },
                                    placeholder = "Link…",
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { vm.ignoreName(name) }) { Text("Ignore") }
                            }
                        }
                    }
                }
                if (vm.moeisOnly.isEmpty() && vm.edatangOnly.isEmpty()) item { Text("All names match now. ✓") }
            }
        },
        confirmButton = { TextButton(onClick = { vm.showNameDiff = false }) { Text("Done") } },
    )
}
