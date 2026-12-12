package app.moeissync.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moeissync.MainVm
import app.moeissync.Screen
import app.moeissync.data.Logic
import java.time.Instant
import java.time.ZoneOffset

/** Read-only eDatang attendance for any class, for checking other classes quickly. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherClassScreen(vm: MainVm) {
    var pickDate by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Semak kelas lain (API)", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.screen = Screen.Home }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Dropdown(
                            label = "Kelas (eDatang)",
                            options = vm.otherClasses,
                            selected = vm.otherClass,
                            text = { it },
                            onSelect = { vm.otherClass = it; vm.loadOther() },
                            enabled = !vm.otherBusy && vm.otherClasses.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { vm.otherDate = vm.otherDate.minusDays(1); vm.loadOther() }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day")
                            }
                            Box(Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = "${Logic.moeisDate(vm.otherDate)}  (${Logic.dayName(vm.otherDate)})",
                                    onValueChange = {}, readOnly = true, label = { Text("Tarikh") },
                                    trailingIcon = { Icon(Icons.Default.DateRange, "Pick date") },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Box(Modifier.matchParentSize().clickable { pickDate = true })
                            }
                            IconButton(onClick = { vm.otherDate = vm.otherDate.plusDays(1); vm.loadOther() }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day")
                            }
                        }
                    }
                }
            }
            if (vm.otherBusy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            vm.otherError?.let { item { Text(it, color = Absent) } }
            if (!vm.otherBusy && vm.otherList.isNotEmpty()) {
                val hadir = vm.otherList.count { it.present }
                val late = vm.otherList.count { it.late }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("$hadir Hadir", Present, PresentBg)
                        Chip("${vm.otherList.size - hadir} Tiada rekod", Absent, AbsentBg)
                        if (late > 0) Chip("$late Lewat", Late, Color(0xFFFFF3E0))
                    }
                }
            }
            itemsIndexed(vm.otherList) { i, st ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (st.present) Color.White else AbsentBg, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}.", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(end = 8.dp))
                    Text(st.name, Modifier.weight(1f), fontSize = 14.sp)
                    if (st.present) Chip(if (st.late) "Lewat ${st.time ?: ""}" else "✓ ${st.time ?: ""}", if (st.late) Late else Present, if (st.late) Color(0xFFFFF3E0) else PresentBg)
                    else Chip("✕ Tiada", Absent, Color.White)
                }
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = vm.otherDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { vm.otherDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                    vm.loadOther()
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Batal") } },
        ) { DatePicker(state) }
    }
}
