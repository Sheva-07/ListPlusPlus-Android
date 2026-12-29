package de.myxes.listplusplus.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.InventoryState
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.GradientChip
import de.myxes.listplusplus.ui.components.ListSheet

@Composable
internal fun NameSheet(
    request: InventoryDialog.Name,
    inventory: InventoryViewModel,
    state: InventoryState,
    onDismiss: () -> Unit
) {
    val isTag = request.isTag
    val id = request.id
    val current = remember(request) {
        when {
            id == null -> ""
            isTag -> inventory.tagName(id)
            else -> inventory.itemName(id)
        }
    }
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(current, TextRange(0, current.length)))
    }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var askNamesake by rememberSaveable { mutableStateOf(false) }
    // A new entry inherits the active filters. Each can be removed before saving.
    var inherited by rememberSaveable {
        mutableStateOf(if (!isTag && id == null) state.activeTags.map { it.id } else emptyList())
    }
    val focus = remember { FocusRequester() }
    val title = when {
        isTag && id == null -> R.string.new_tag
        isTag -> R.string.rename_tag
        id == null -> R.string.new_entry
        else -> R.string.rename_entry
    }

    ListSheet(onDismiss) { close ->
        fun submit(allowNamesake: Boolean = false) {
            val name = value.text.trim()
            when {
                name.isBlank() -> error = R.string.name_missing
                isTag -> if (inventory.submitTag(id, name)) close {} else error = R.string.name_taken
                inventory.submitItem(id, name, inherited.toSet(), allowNamesake) -> close {}
                else -> askNamesake = true
            }
        }
        Column(
            Modifier.imePadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
        ) {
            Text(
                stringResource(title),
                Modifier.padding(vertical = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = value,
                onValueChange = {
                    if (it.text != value.text) error = null
                    value = it
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("nameField"),
                label = { Text(stringResource(R.string.name)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                isError = error != null,
                supportingText = error?.let { { Text(stringResource(it, value.text.trim())) } },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
            val chosen = state.allTags.filter { it.id in inherited }
            if (chosen.isNotEmpty()) {
                Text(
                    stringResource(R.string.inherited_tags),
                    Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (tag in chosen) {
                        GradientChip(
                            tag.name,
                            removeDescription = stringResource(R.string.do_not_assign, tag.name),
                            onRemove = { inherited = inherited - tag.id }
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                DialogButton(stringResource(R.string.cancel), { close {} })
                DialogButton(stringResource(R.string.save), { submit() }, primary = true)
            }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }

        if (askNamesake) {
            val name = value.text.trim()
            val tags = inventory.namesakeTags(name, id)
            val exists = if (tags.isEmpty()) stringResource(R.string.namesake, name)
            else stringResource(R.string.namesake_in, name, tags.joinToString(", "))
            val question = stringResource(if (id == null) R.string.create_anyway else R.string.rename_anyway)
            AlertDialog(
                onDismissRequest = { askNamesake = false },
                text = { Text("$exists $question") },
                dismissButton = { DialogButton(stringResource(R.string.cancel), { askNamesake = false }) },
                confirmButton = {
                    DialogButton(
                        stringResource(if (id == null) R.string.create_new else R.string.rename),
                        onClick = {
                            askNamesake = false
                            submit(allowNamesake = true)
                        },
                        primary = true
                    )
                }
            )
        }
    }
}
