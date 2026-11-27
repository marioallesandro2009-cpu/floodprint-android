package id.bulurebus.floodprint.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.runtime.toMutableStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class Kind { TEXT, NUMBER, LONG, CHOICE, SWITCH }

data class Field(val key: String, val label: String, val kind: Kind = Kind.TEXT, val options: List<Pair<String, String>> = emptyList())

data class Row2(val id: String, val title: String, val detail: String)

/** Daftar + formulir tambah/ubah + hapus. Semua nilai formulir berupa teks. */
@Composable
fun Crud(
    heading: String,
    fields: List<Field>,
    rows: List<Row2>,
    valuesFor: (String?) -> Map<String, String>,
    onSave: suspend (String?, Map<String, String>) -> Unit,
    onDelete: suspend (String) -> Unit,
    header: @Composable ColumnScope.() -> Unit = {},
    formExtra: @Composable ColumnScope.(SnapshotStateMap<String, String>) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Pair<String?, SnapshotStateMap<String, String>>?>(null) }
    var deleting by remember { mutableStateOf<Row2?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun open(id: String?) {
        message = ""
        editing = id to valuesFor(id).map { it.key to it.value }.toMutableStateMap()
    }

    fun run(action: suspend () -> Unit) {
        busy = true
        message = ""
        scope.launch {
            runCatching { action() }
                .onSuccess { editing = null }
                .onFailure { message = it.message ?: "Gagal menyimpan." }
            busy = false
        }
    }

    deleting?.let { row ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Hapus data?") },
            text = { Text("\"${row.title}\" akan dihapus. Tidak bisa dibatalkan.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    run { onDelete(row.id) }
                }) { Text("Hapus", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Batal") } },
        )
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (message.isNotEmpty()) Text(message, color = Danger)
        val form = editing
        if (form != null) {
            BackHandler { editing = null }
            val (id, values) = form
            Heading(if (id == null) "Data baru" else "Ubah data")
            fields.forEach { field ->
                val value = values[field.key].orEmpty()
                when (field.kind) {
                    Kind.CHOICE -> Column {
                        Hint(field.label)
                        field.options.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEach { (key, label) ->
                                    FilterChip(selected = value == key, onClick = { values[field.key] = key }, label = { Text(label) })
                                }
                            }
                        }
                    }
                    Kind.SWITCH -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Switch(checked = value == "1", onCheckedChange = { values[field.key] = if (it) "1" else "" })
                        Text(field.label)
                    }
                    else -> OutlinedTextField(
                        value = value,
                        onValueChange = { values[field.key] = it },
                        label = { Text(field.label) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = field.kind != Kind.LONG,
                        minLines = if (field.kind == Kind.LONG) 3 else 1,
                        keyboardOptions = KeyboardOptions(keyboardType = if (field.kind == Kind.NUMBER) KeyboardType.Decimal else KeyboardType.Text),
                    )
                }
            }
            formExtra(values)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(enabled = !busy, onClick = { run { onSave(id, values.toMap()) } }) { Text(if (busy) "Menyimpan…" else "Simpan") }
                OutlinedButton(onClick = { editing = null }) { Text("Batal") }
            }
        } else {
            header()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Heading(heading)
                Button(onClick = { open(null) }) { Text("+ Tambah") }
            }
            if (rows.isEmpty()) Hint("Belum ada data.")
            rows.forEach { row ->
                Panel {
                    Text(row.title, fontWeight = FontWeight.Bold)
                    Hint(row.detail)
                    Row {
                        TextButton(onClick = { open(row.id) }) { Text("Ubah") }
                        TextButton(onClick = { deleting = row }) { Text("Hapus", color = Danger) }
                    }
                }
            }
        }
    }
}
