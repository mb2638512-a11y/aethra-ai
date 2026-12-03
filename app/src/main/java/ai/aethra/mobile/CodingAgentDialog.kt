package ai.aethra.mobile

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CodingAgentDialog(
    workspaceUri: Uri?,
    onPickWorkspace: () -> Unit,
    sessionProvider: suspend () -> LiteRtModelSession,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var task by remember { mutableStateOf("") }
    var patch by remember { mutableStateOf<CodingPatch?>(null) }
    var status by remember { mutableStateOf("Choose a project folder to begin.") }
    var busy by remember { mutableStateOf(false) }
    var approved by remember { mutableStateOf(false) }

    val workspaceName = remember(workspaceUri) {
        workspaceUri?.let { DocumentFile.fromTreeUri(context, it)?.name } ?: "No project selected"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.96f).heightIn(max = 720.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("AETHRA CODING AGENT", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Local model • project-aware context • reviewed file patches",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedButton(onClick = onPickWorkspace, modifier = Modifier.fillMaxWidth()) {
                    Text(if (workspaceUri == null) "Choose project folder" else "Project: $workspaceName • Change")
                }
                OutlinedTextField(
                    value = task,
                    onValueChange = { task = it; patch = null; approved = false },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("What should the coding agent build or fix?") },
                    minLines = 3,
                    maxLines = 6
                )
                Button(
                    onClick = {
                        val selected = workspaceUri
                        if (selected == null) {
                            status = "Choose a project folder first."
                        } else if (task.isBlank()) {
                            status = "Describe the coding task first."
                        } else {
                            scope.launch {
                                busy = true
                                patch = null
                                approved = false
                                status = "Reading project files and preparing a proposal…"
                                try {
                                    val session = sessionProvider()
                                    patch = CodingAgentHarness.propose(context, selected, task.trim(), session)
                                    status = "Proposal ready. Review every file before applying."
                                } catch (error: Throwable) {
                                    if (error is CancellationException) throw error
                                    status = "Could not prepare patch: ${error.message ?: "unknown error"}"
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    },
                    enabled = !busy && workspaceUri != null && task.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) {
                        CircularProgressIndicator()
                    } else {
                        Text("Analyze project & draft changes")
                    }
                }
                Text(status, style = MaterialTheme.typography.bodySmall)
                patch?.let { proposal ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("PROPOSED PLAN", style = MaterialTheme.typography.labelLarge)
                            Text(proposal.summary, style = MaterialTheme.typography.bodyMedium)
                            proposal.changes.forEach { change ->
                                var expanded by remember(change.path) { mutableStateOf(false) }
                                Text(
                                    (if (change.existedBefore) "UPDATE  " else "CREATE  ") + change.path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "${change.content.lineSequence().count()} lines • ${change.content.length} characters",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    if (expanded) change.content else change.content.take(2400) +
                                        if (change.content.length > 2400) "\n… preview shortened" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (change.content.length > 2400) {
                                    TextButton(onClick = { expanded = !expanded }) {
                                        Text(if (expanded) "Collapse file preview" else "Show full file preview")
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = approved, onCheckedChange = { approved = it })
                                Text("I reviewed and approve these file changes.", style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                onClick = {
                                    val selected = workspaceUri ?: return@Button
                                    scope.launch {
                                        busy = true
                                        status = "Applying approved changes and saving backups…"
                                        try {
                                            val backups = CodingAgentHarness.apply(context, selected, proposal)
                                            status = "Applied ${proposal.changes.size} file change(s). Backups saved in .aethra_backups."
                                            patch = null
                                            approved = false
                                        } catch (error: Throwable) {
                                            status = "Apply failed: ${error.message ?: "unknown error"}"
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                                enabled = approved && !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply approved changes")
                            }
                        }
                    }
                }
                Text(
                    "Safety: no shell/terminal execution, no automatic commits, no secret-file access. Changes are applied only after your approval; existing files are backed up.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Close")
                }
            }
        }
    }
}
