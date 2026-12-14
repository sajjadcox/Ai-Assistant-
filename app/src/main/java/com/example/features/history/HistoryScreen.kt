package com.example.features.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.database.ChatMessageEntity
import com.example.database.MemoryItemEntity
import com.example.database.SearchHistoryEntity
import com.example.database.TaskScheduleEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    memories: List<MemoryItemEntity>,
    tasks: List<TaskScheduleEntity>,
    searchHistory: List<SearchHistoryEntity>,
    messages: List<ChatMessageEntity>,
    onSaveMemory: (String, String, String) -> Unit,
    onUpdateMemory: (MemoryItemEntity) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTask: (TaskScheduleEntity) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onOpenUrl: (String) -> Unit,
    onExportPersonalData: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryItemEntity?>(null) }
    var todoText by remember { mutableStateOf("") }
    var confirmClearAll by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Memory & History",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportPersonalData,
                        modifier = Modifier.testTag("export_memory_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = "Export JSON")
                        Spacer(Modifier.width(4.dp))
                        Text("Export")
                    }
                    TextButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.testTag("clear_all_data_button")
                    ) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Memories") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Tasks") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Searches") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Chats") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (memories.isEmpty()) {
                            item {
                                Text(
                                    "No saved memories yet. Say \"মনে রেখো ...\" or tap + to add personal notes, preferences, or routines.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(memories, key = { it.id }) { mem ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${mem.category} • ${mem.title}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton(onClick = { editingMemory = mem }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit memory")
                                    }
                                    IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete memory")
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.weight(1f).padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = todoText,
                                onValueChange = { todoText = it },
                                modifier = Modifier.weight(1f).testTag("todo_input"),
                                placeholder = { Text("Add To-Do or Routine...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Button(
                                onClick = {
                                    if (todoText.isNotBlank()) {
                                        onAddTodo(todoText)
                                        todoText = ""
                                    }
                                }
                            ) { Text("Add") }
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tasks, key = { it.id }) { task ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = task.isCompleted,
                                            onCheckedChange = { onToggleTask(task) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            Text(
                                                text = buildString {
                                                    append(task.type)
                                                    if (task.repeatDaily) append(" • Daily")
                                                    if (task.triggerAtMillis > 0L) append(" • ${dateFmt.format(Date(task.triggerAtMillis))}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteTask(task.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete task")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (searchHistory.isEmpty()) {
                            item {
                                Text(
                                    "No web or YouTube searches recorded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(searchHistory, key = { it.id }) { entry ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenUrl(entry.url) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${entry.engine} • ${entry.query}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = entry.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(messages.reversed(), key = { it.id }) { msg ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${msg.role} • ${dateFmt.format(Date(msg.timestamp))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            FloatingActionButton(
                onClick = { showAddMemoryDialog = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("add_memory_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add memory")
            }
        }
    }

    if (showAddMemoryDialog) {
        MemoryEditorDialog(
            initial = null,
            onDismiss = { showAddMemoryDialog = false },
            onSave = { cat, title, content ->
                onSaveMemory(cat, title, content)
                showAddMemoryDialog = false
            }
        )
    }

    editingMemory?.let { mem ->
        MemoryEditorDialog(
            initial = mem,
            onDismiss = { editingMemory = null },
            onSave = { cat, title, content ->
                onUpdateMemory(mem.copy(category = cat, title = title, content = content))
                editingMemory = null
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear All Local Data?") },
            text = { Text("This permanently deletes all local chats, saved memories, tasks, and search history.") },
            confirmButton = {
                Button(onClick = {
                    onClearAllData()
                    confirmClearAll = false
                }) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryItemEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var category by remember { mutableStateOf(initial?.category ?: "NOTE") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Save New Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it.uppercase() },
                    label = { Text("Category (NOTE / PREFERENCE / ROUTINE)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content") },
                    minLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onSave(category.ifBlank { "NOTE" }, title.ifBlank { content.take(30) }, content.trim())
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
