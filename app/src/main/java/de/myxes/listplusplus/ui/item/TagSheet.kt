package de.myxes.listplusplus.ui.item

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.TagSummary
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.GradientChip
import de.myxes.listplusplus.ui.components.ListSheet
import de.myxes.listplusplus.ui.components.OutlinedPill
import de.myxes.listplusplus.ui.theme.ListColors

/** The same rounding for everything in the sheet, like the search bar and the columns. */
private val SheetCorner = 13.dp

/** Choose the tags of an entry. Existing and new tags stay local until the selection is saved. */
@Composable
fun TagSheet(
    assigned: Set<String>,
    all: List<TagSummary>,
    onSave: (tagIds: Set<String>, newNames: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by rememberSaveable { mutableStateOf(assigned.toList()) }
    var created by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    fun showSelection() {
        searching = false
        query = ""
    }

    fun choose(name: String) {
        if (name.isBlank()) return
        val tag = all.firstOrNull { it.name.equals(name, true) }
        if (tag != null) {
            if (tag.id !in selected) selected = selected + tag.id
        } else if (created.none { it.equals(name, true) }) created = created + name
        showSelection()
    }

    ListSheet(onDismiss) { close ->
        BackHandler(searching) { showSelection() }
        Column(Modifier.imePadding().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
            Text(
                stringResource(if (searching) R.string.add_tag else R.string.choose_tags),
                Modifier.padding(bottom = 10.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                if (!searching) {
                    if (selected.isEmpty() && created.isEmpty()) {
                        Text(stringResource(R.string.no_tags_selected), Modifier.padding(vertical = 10.dp))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (tag in all.filter { it.id in selected }) {
                            GradientChip(
                                tag.name,
                                removeDescription = stringResource(R.string.remove_named, tag.name),
                                onRemove = { selected = selected - tag.id },
                                corner = SheetCorner
                            )
                        }
                        for (name in created) {
                            GradientChip(
                                name,
                                removeDescription = stringResource(R.string.remove_named, name),
                                onRemove = { created = created - name },
                                corner = SheetCorner
                            )
                        }
                    }
                } else {
                    val search = query.trim()
                    if (search.isEmpty()) {
                        Text(stringResource(R.string.tag_search_help), Modifier.padding(vertical = 10.dp))
                    } else {
                        val names = all.map { it.name } + created
                        val matches = names.filter { it.contains(search, true) }
                            .sortedByDescending { it.startsWith(search, true) }
                        for (name in matches) {
                            val chosen = name in created || all.any { it.name == name && it.id in selected }
                            val label = if (chosen) stringResource(R.string.already_selected, name) else stringResource(R.string.add_named, name)
                            MatchRow(label, highlighted = false) { choose(name) }
                        }
                        if (matches.none { it.equals(search, true) }) {
                            MatchRow(stringResource(R.string.create_named, search), highlighted = true) { choose(search) }
                        }
                    }
                }
            }
            if (searching) {
                val focus = remember { FocusRequester() }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).focusRequester(focus).testTag("tagSearch"),
                    placeholder = { Text(stringResource(R.string.tag_search_hint)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search_24px), null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { choose(query.trim()) })
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
                DialogButton(stringResource(R.string.back), ::showSelection)
            } else {
                OutlinedPill(
                    stringResource(R.string.add_tag),
                    onClick = { searching = true },
                    icon = R.drawable.ic_add_small,
                    arrangement = Arrangement.Start,
                    elevated = false,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DialogButton(stringResource(R.string.cancel), { close {} }, Modifier.weight(1f))
                    DialogButton(
                        stringResource(R.string.save),
                        onClick = {
                            val ids = selected.toSet()
                            val names = created.toSet()
                            close { if (ids != assigned || names.isNotEmpty()) onSave(ids, names) }
                        },
                        modifier = Modifier.weight(1f),
                        primary = true
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchRow(label: String, highlighted: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth()
            .background(if (highlighted) ListColors.RowHighlight else ListColors.Surface)
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .wrapContentHeight()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodyLarge
    )
}
