package de.myxes.listplusplus.ui.search

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.ListIconButton
import de.myxes.listplusplus.ui.edit.EditDialog
import de.myxes.listplusplus.ui.edit.EditDialogs
import de.myxes.listplusplus.ui.edit.rememberEditDialogState
import de.myxes.listplusplus.ui.preview.PreviewSearchViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.theme.ListColors
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** How many hits a section shows before it is opened. */
private const val PREVIEW = 3

/**
 * The last search terms until something is typed. From the first character on, entries, tags and
 * comments are always listed, an empty section says so.
 */
@Composable
fun SearchScreen(
    onClose: () -> Unit,
    onOpenItem: (String) -> Unit,
    onOpenComment: (String) -> Unit,
    onSelectTag: (String) -> Unit,
    model: SearchViewModelApi = koinViewModel()
) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val recent by model.recent.collectAsStateWithLifecycle()
    val dialogs = rememberEditDialogState()
    val keyboard = LocalSoftwareKeyboardController.current
    // The field owns its text and cursor, the view model only gets the text.
    val field = rememberTextFieldState(state.query)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(model::search) }

    Column(Modifier.fillMaxSize().imePadding().padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        SearchField(
            field,
            onClear = {
                model.rememberQuery()
                field.clearText()
            },
            onClose = onClose
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            if (state.query.isBlank()) {
                RecentSearches(recent) { term ->
                    field.setTextAndPlaceCursorAtEnd(term)
                    // The term is complete, so make room for the hits.
                    keyboard?.hide()
                }
            } else {
                val terms = state.query.trim().split(Regex("\\s+"))
                Section(stringResource(R.string.entries_heading), state.query, state.entries, terms, onOpenItem)
                Section(
                    stringResource(R.string.tags_heading), state.query, state.tags, terms, onSelectTag,
                    onHold = { dialogs.current = EditDialog.TagOptions(it) }
                )
                Section(stringResource(R.string.comments_heading), state.query, state.comments, terms, onOpenComment)
            }
        }
    }

    EditDialogs(dialogs)
}

@Composable
private fun SearchField(field: TextFieldState, onClear: () -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused) focus.requestFocus()
        focused = true
    }
    val shape = RoundedCornerShape(13.dp)
    Row(
        Modifier.fillMaxWidth().border(1.5.dp, ListColors.Frame, shape).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ListIconButton(R.drawable.ic_back, stringResource(R.string.close_search), onClose)
        BasicTextField(
            state = field,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp).focusRequester(focus).testTag("search"),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = ListColors.Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorator = TextFieldDecorator { input ->
                if (field.text.isEmpty()) {
                    Text(stringResource(R.string.search_hint), color = ListColors.Placeholder, maxLines = 1)
                }
                input()
            }
        )
        if (field.text.isNotEmpty()) {
            ListIconButton(R.drawable.ic_close, stringResource(R.string.clear_search), onClear)
        }
    }
}

/** A tap on one of the [terms] searches for it again. */
@Composable
private fun RecentSearches(terms: List<String>, onClick: (String) -> Unit) {
    if (terms.isEmpty()) return
    Heading(stringResource(R.string.recent_searches))
    for (term in terms) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onClick(term) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_recent), null, Modifier.size(18.dp), tint = ListColors.Placeholder)
            Text(term, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Heading(title: String) {
    Text(
        title,
        Modifier.padding(start = 4.dp, top = 18.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = ListColors.Ink
    )
}

@Composable
private fun Section(
    title: String,
    query: String,
    hits: List<SearchHit>,
    terms: List<String>,
    onClick: (String) -> Unit,
    onHold: ((String) -> Unit)? = null
) {
    Heading(title)
    Column(
        Modifier.semantics { contentDescription = title },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (hits.isEmpty()) {
            Text(
                stringResource(R.string.no_hits),
                Modifier.padding(4.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }
        val shape = RoundedCornerShape(8.dp)
        // A new query starts folded again.
        var all by rememberSaveable(query) { mutableStateOf(false) }
        for (hit in if (all) hits else hits.take(PREVIEW)) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(shape)
                    .border(1.dp, ListColors.QuietOutline, shape)
                    .combinedClickable(
                        onLongClick = onHold?.let { hold -> { hold(hit.id) } },
                        onClick = { onClick(hit.id) }
                    )
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(highlighted(hit.title, terms), maxLines = 2, overflow = TextOverflow.Ellipsis)
                val count = hit.count?.let { pluralStringResource(R.plurals.entries, it, it) }
                for (line in listOfNotNull(count, hit.detail, hit.excerpt).filter { it.isNotBlank() }) {
                    Text(
                        highlighted(line, terms),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!all && hits.size > PREVIEW) {
            DialogButton(pluralStringResource(R.plurals.show_all, hits.size, hits.size), { all = true }, Modifier.fillMaxWidth())
        }
    }
}

private fun highlighted(text: String, terms: List<String>): AnnotatedString = buildAnnotatedString {
    append(text)
    val style = SpanStyle(background = ListColors.BrandContainer, fontWeight = FontWeight.Bold)
    for (term in terms) {
        var at = text.indexOf(term, ignoreCase = true)
        while (at >= 0) {
            addStyle(style, at, at + term.length)
            at = text.indexOf(term, at + term.length, ignoreCase = true)
        }
    }
}

@Preview
@Composable
internal fun SearchPreview() = ScreenPreview {
    SearchScreen(onClose = {}, onOpenItem = {}, onOpenComment = {}, onSelectTag = {})
}

@Preview
@Composable
internal fun RecentSearchesPreview() = ScreenPreview(
    module { viewModel<SearchViewModelApi> { PreviewSearchViewModel(query = "") } }
) {
    SearchScreen(onClose = {}, onOpenItem = {}, onOpenComment = {}, onSelectTag = {})
}
