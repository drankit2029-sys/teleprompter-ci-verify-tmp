package com.accessoryTools.teleprompter.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.accessoryTools.teleprompter.data.Script
import com.accessoryTools.teleprompter.data.sanitizeFolder
import com.accessoryTools.teleprompter.data.sanitizeTag

@Composable
fun MoveToFolderDialog(
    script: Script,
    folders: List<String>,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    TrackDialogOpen(true)
    var folder by remember(script.id) { mutableStateOf(script.folder.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
        shape = NeoDialogShape,
        containerColor = Neo.White,
        tonalElevation = 0.dp,
        titleContentColor = Neo.Ink,
        textContentColor = Neo.Ink,
        title = { Text("Move to folder", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Current folder: ${script.folder ?: "none"}",
                    style = MaterialTheme.typography.labelSmall,
                )
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    label = { Text("Folder name (blank = no folder)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (folders.isNotEmpty()) {
                    Text("Existing folders", style = MaterialTheme.typography.labelSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        folders.forEach { existing ->
                            FilterChip(
                                selected = folder.equals(existing, ignoreCase = true),
                                onClick = { folder = existing },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = { Text(existing) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            NeoButton(
                onClick = { onSave(sanitizeFolder(folder)) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Save") }
        },
        dismissButton = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NeoButton(
                    tone = NeoButtonTone.Danger,
                    onClick = { onSave(null) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Clear folder") }
                NeoOutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            }
        },
    )
}

@Composable
fun EditTagsDialog(
    script: Script,
    onDismiss: () -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
) {
    TrackDialogOpen(true)
    var input by remember(script.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
        shape = NeoDialogShape,
        containerColor = Neo.White,
        tonalElevation = 0.dp,
        titleContentColor = Neo.Ink,
        textContentColor = Neo.Ink,
        title = { Text("Edit tags", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (script.tags.isNotEmpty()) {
                    Text("Tags on this script", style = MaterialTheme.typography.labelSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        script.tags.forEach { tag ->
                            AssistChip(
                                onClick = { onRemoveTag(tag) },
                                label = { Text(tag) },
                                modifier =
                                    Modifier
                                        .heightIn(min = 48.dp)
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = "Remove tag $tag"
                                        },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Add a tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            NeoButton(
                onClick = {
                    sanitizeTag(input)?.let(onAddTag)
                    input = ""
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Add tag") }
        },
        dismissButton = {
            NeoOutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Done") }
        },
    )
}

/** Creating a folder assigns it to one existing script (folders are derived from scripts). */
@Composable
fun NewFolderDialog(
    scripts: List<Script>,
    onDismiss: () -> Unit,
    onCreate: (String, Script) -> Unit,
) {
    TrackDialogOpen(true)
    var name by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf(scripts.firstOrNull()?.id.orEmpty()) }
    val target = scripts.firstOrNull { it.id == selectedId }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.neoFrame(cornerRadius = NeoCornerDialog),
        shape = NeoDialogShape,
        containerColor = Neo.White,
        tonalElevation = 0.dp,
        titleContentColor = Neo.Ink,
        textContentColor = Neo.Ink,
        title = { Text("New folder", modifier = Modifier.semantics { heading() }) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Type a folder name and choose the first script to move into it.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Assign script", style = MaterialTheme.typography.labelSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    scripts.take(8).forEach { script ->
                        FilterChip(
                            selected = script.id == selectedId,
                            onClick = { selectedId = script.id },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(script.title, maxLines = 1) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            NeoButton(
                enabled = target != null && sanitizeFolder(name) != null,
                onClick = {
                    val folder = sanitizeFolder(name)
                    if (folder != null && target != null) onCreate(folder, target)
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Create") }
        },
        dismissButton = {
            NeoOutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Cancel") }
        },
    )
}
