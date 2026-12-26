package com.privateagent.private_agent.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.CalendarItem
import com.privateagent.private_agent.data.model.DecoupledTask
import com.privateagent.private_agent.data.model.NoteEntry
import com.privateagent.private_agent.data.model.TodoItem
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.theme.JarvisColors

@Composable
fun BrainDumpDialog(
    onProcess: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Brain Dump") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter thoughts on separate lines. JARVIS automatically sorts them into Tasks, Calendar Events, and Notes.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Buy groceries\nCall Alex tomorrow 3pm\nNote: Reactor coil spacing idea") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (text.isNotBlank()) onProcess(text)
                onDismiss()
            }) { Text("Sort & Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun TodoDialog(
    items: List<TodoItem>,
    onAdd: (String) -> Unit,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tasks & To-Do (${items.count { !it.done }} open)") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("New task") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = { if (draft.isNotBlank()) { onAdd(draft.trim()); draft = "" } }) { Text("Add") }
                }
                if (items.isEmpty()) Text("No tasks yet.", style = MaterialTheme.typography.bodySmall)
                items.forEach { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = item.done, onCheckedChange = { onToggle(item.id) })
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun CalendarDialog(
    items: List<CalendarItem>,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calendar & Schedule") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("When (e.g. Tomorrow 9:30 AM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onAdd(title.trim(), time.trim().ifBlank { "Scheduled" })
                        title = ""; time = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Add Event") }
                if (items.isEmpty()) Text("No events scheduled.", style = MaterialTheme.typography.bodySmall)
                items.forEach { ev ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                Text(ev.dateTimeLabel, style = MaterialTheme.typography.bodySmall, color = JarvisColors.ArcCyan)
                            }
                            IconButton(onClick = { onDelete(ev.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun NotesDialog(
    items: List<NoteEntry>,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notes & Knowledge Base") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Content") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    if (title.isNotBlank() || body.isNotBlank()) {
                        onAdd(title.trim().ifBlank { "Untitled Note" }, body.trim())
                        title = ""; body = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Save Note") }
                if (items.isEmpty()) Text("No notes saved.", style = MaterialTheme.typography.bodySmall)
                items.forEach { n ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall)
                                Text(n.content, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDelete(n.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun MultiTaskDialog(
    tasks: List<DecoupledTask>,
    onDispatch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var command by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Multi-Task Decoupler") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Chain multiple instructions with \"and\" or commas:", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    placeholder = { Text("Check battery, flashlight on, add task buy coffee") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = {
                    if (command.isNotBlank()) {
                        onDispatch(command)
                        command = ""
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Decompose & Execute") }
                tasks.take(8).forEach { t ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(t.title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(progress = { t.progress }, modifier = Modifier.fillMaxWidth(), color = JarvisColors.ArcCyan)
                        Text("${t.status}${if (t.resultSummary.isNotBlank()) " — ${t.resultSummary}" else ""}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
