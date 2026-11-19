package com.sanekxarcs.fixerrors.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sanekxarcs.fixerrors.core.Actions
import com.sanekxarcs.fixerrors.data.Store

private fun defaultPrompt(id: String): String = Actions.DEFAULT_PROMPTS[id].orEmpty()

// Empty means "use the default", so it never counts as a customisation and is never stored.
private fun isCustom(id: String, value: String): Boolean {
    val trimmed = value.trim()
    return trimmed.isNotEmpty() && trimmed != defaultPrompt(id).trim()
}

/** Edit the instruction sent to the AI for each action. */
@Composable
fun PromptsTab() {
    val values = remember {
        mutableStateMapOf<String, String>().apply {
            val custom = Store.customPrompts
            for (id in Actions.EDITABLE_PROMPT_IDS) put(id, custom[id]?.takeIf { it.isNotBlank() } ?: defaultPrompt(id))
        }
    }

    fun save() {
        Store.customPrompts = Actions.EDITABLE_PROMPT_IDS
            .filter { isCustom(it, values[it].orEmpty()) }
            .associateWith { values[it].orEmpty().trim() }
    }

    val customCount = Actions.EDITABLE_PROMPT_IDS.count { isCustom(it, values[it].orEmpty()) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Prompts", style = MaterialTheme.typography.headlineSmall)
        SectionHeader("System prompts", "Edit the instruction sent to the AI for each action. Changes save automatically.")

        for (id in Actions.EDITABLE_PROMPT_IDS) {
            val value = values[id].orEmpty()
            val custom = isCustom(id, value)
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Actions.label(id), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    if (custom) {
                        Tag("Custom", MaterialTheme.colorScheme.primary)
                        TextButton(onClick = {
                            values[id] = defaultPrompt(id)
                            save()
                        }) { Text("Reset") }
                    }
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        values[id] = it
                        save()
                    },
                    placeholder = { Text("Leave empty to use the default prompt") },
                    minLines = 2,
                    maxLines = 12,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        SectionHeader("Actions without a prompt", "These actions don't use an editable instruction.")
        SectionCard {
            for ((id, note) in Actions.NO_PROMPT_NOTES) {
                Column {
                    Text(Actions.label(id), style = MaterialTheme.typography.labelLarge)
                    Muted(note)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Muted(
                if (customCount == 0) "All prompts use defaults" else "$customCount customized prompt${if (customCount == 1) "" else "s"}",
                Modifier.weight(1f),
            )
            OutlinedButton(
                enabled = customCount > 0,
                onClick = {
                    for (id in Actions.EDITABLE_PROMPT_IDS) values[id] = defaultPrompt(id)
                    save()
                },
            ) { Text("Reset all prompts") }
        }
    }
}
