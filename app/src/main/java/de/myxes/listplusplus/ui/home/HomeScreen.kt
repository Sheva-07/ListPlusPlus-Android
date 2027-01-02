package de.myxes.listplusplus.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.model.ListState
import de.myxes.listplusplus.domain.model.TagSummary
import de.myxes.listplusplus.ui.backup.BackupActions
import de.myxes.listplusplus.ui.backup.rememberBackupActions
import de.myxes.listplusplus.ui.components.AddAction
import de.myxes.listplusplus.ui.components.AddMenu
import de.myxes.listplusplus.ui.components.FilterTagChip
import de.myxes.listplusplus.ui.components.ListIconButton
import de.myxes.listplusplus.ui.components.MessageBar
import de.myxes.listplusplus.ui.components.OutlinedPill
import de.myxes.listplusplus.ui.edit.EditDialog
import de.myxes.listplusplus.ui.edit.EditDialogs
import de.myxes.listplusplus.ui.edit.EditViewModelApi
import de.myxes.listplusplus.ui.edit.rememberEditDialogState
import de.myxes.listplusplus.ui.home.board.Board
import de.myxes.listplusplus.ui.home.board.BoardState
import de.myxes.listplusplus.ui.home.board.OpenSwipes
import de.myxes.listplusplus.ui.home.board.RowRef
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.preview.previewLists
import de.myxes.listplusplus.ui.theme.ListColors
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.dsl.module

/** The menus of the overview. */
enum class HomeMenu { ADD, MORE }

/** [openMenu] is the menu that is open at first, for the previews. */
@Composable
fun HomeScreen(
    onOpenItem: (String) -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenSearch: () -> Unit,
    model: HomeViewModelApi = koinViewModel(),
    edit: EditViewModelApi = koinViewModel(),
    openMenu: HomeMenu? = null
) {
    val state = model.state.collectAsStateWithLifecycle().value ?: return
    val showConnections by model.showConnections.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val tagList = rememberLazyListState()
    val entryList = rememberLazyListState()
    val board = remember(tagList, entryList, scope) { BoardState(tagList, entryList, scope) }
    val openSwipes = remember { OpenSwipes() }
    LaunchedEffect(state) { openSwipes.keepShown(state) }
    val dialogs = rememberEditDialogState()
    var menuExpanded by rememberSaveable { mutableStateOf(openMenu == HomeMenu.ADD) }
    val backup = rememberBackupActions()
    val messages = remember { SnackbarHostState() }
    val moved = stringResource(R.string.entry_moved)
    val undo = stringResource(R.string.undo)

    // At the root, consume Back instead of sending the task to the launcher.
    BackHandler {
        if (openSwipes.any) openSwipes.close()
        else state.activeTags.lastOrNull()?.let { model.onEvent(HomeEvent.ToggleTag(it.id)) }
    }

    // A changed filter starts at the top again, coming back from another screen does not.
    val filter = state.activeTags.joinToString(",") { it.id }
    var shownFilter by rememberSaveable { mutableStateOf(filter) }
    LaunchedEffect(filter) {
        if (filter != shownFilter) {
            shownFilter = filter
            // Undoing would change a list that is no longer shown.
            messages.currentSnackbarData?.dismiss()
            tagList.scrollToItem(0)
            entryList.scrollToItem(0)
        }
    }

    // Scroll to a new entry and briefly light up its connections.
    LaunchedEffect(board) {
        edit.created.collect { id ->
            val index = model.state.filterNotNull().first().items.indexOfFirst { it.id == id }
            if (index >= 0) {
                entryList.animateScrollToItem(index)
                board.pulse(RowRef(false, id))
            }
        }
    }

    // Only the last move can be undone, so its message replaces the previous one.
    LaunchedEffect(board) {
        model.moved.collectLatest {
            val result = messages.showSnackbar(moved, undo, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                // The list otherwise follows a moved first row and scrolls.
                entryList.requestScrollToItem(entryList.firstVisibleItemIndex, entryList.firstVisibleItemScrollOffset)
                model.onEvent(HomeEvent.UndoMove)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            HomeTopBar(state, showConnections, backup, model::onEvent, onOpenAgenda, menuOpen = openMenu == HomeMenu.MORE)
            if (state.activeTags.isNotEmpty()) {
                FilterBar(
                    state.activeTags,
                    onRemove = { model.onEvent(HomeEvent.ToggleTag(it)) },
                    onOptions = { dialogs.current = EditDialog.TagOptions(it) }
                )
            }
            Board(
                state = state,
                board = board,
                openSwipes = openSwipes,
                showConnections = showConnections,
                onEvent = model::onEvent,
                onOpenItem = onOpenItem,
                // Leave the filter, keep the tag on top of the tag column and point at it.
                onPin = { id ->
                    model.onEvent(HomeEvent.PinTag(id))
                    scope.launch {
                        tagList.scrollToItem(0)
                        board.pulse(RowRef(true, id))
                    }
                },
                dialogs = dialogs,
                modifier = Modifier.weight(1f).padding(bottom = 12.dp)
            )
            OutlinedPill(
                text = stringResource(R.string.search_all),
                onClick = onOpenSearch,
                icon = R.drawable.ic_search_24px,
                textColor = ListColors.Placeholder,
                bold = false,
                arrangement = Arrangement.Start,
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 78.dp, bottom = 12.dp).height(52.dp)
            )
        }
        // Covers the search field for a moment, never the rows that were just reordered.
        MessageBar(
            messages,
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 14.dp, end = 78.dp, bottom = 12.dp)
        )
        AddMenu(
            expanded = menuExpanded,
            onExpandedChange = { menuExpanded = it },
            actions = listOf(
                AddAction(stringResource(R.string.create_entry), R.drawable.ic_add_small) {
                    dialogs.current = EditDialog.Name(isTag = false)
                },
                AddAction(stringResource(R.string.create_tag), R.drawable.ic_add_small) {
                    dialogs.current = EditDialog.Name(isTag = true)
                }
            )
        )
    }

    EditDialogs(dialogs, model = edit)
}

/** Number of shown entries as the subtitle, while a filter is active. */
@Composable
private fun HomeTopBar(
    state: ListState,
    showConnections: Boolean,
    backup: BackupActions,
    onEvent: (HomeEvent) -> Unit,
    onOpenAgenda: () -> Unit,
    menuOpen: Boolean
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (state.activeTags.isNotEmpty()) {
                Text(
                    pluralStringResource(
                        R.plurals.shown_of_total, state.totalCount, state.items.size, state.totalCount
                    ),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        val soon = state.appointmentSoon
        val description = stringResource(if (soon) R.string.appointments_soon else R.string.appointments)
        IconButton(onClick = onOpenAgenda) {
            Icon(
                painterResource(R.drawable.ic_menu_calendar),
                description,
                // A dot marks an open appointment today or tomorrow.
                Modifier.size(24.dp).drawWithContent {
                    drawContent()
                    if (soon) drawCircle(ListColors.Danger, 4.dp.toPx(), Offset(size.width - 4.dp.toPx(), 4.dp.toPx()))
                },
                tint = ListColors.Ink
            )
        }
        Box {
            var expanded by remember { mutableStateOf(menuOpen) }
            ListIconButton(R.drawable.ic_more, stringResource(R.string.more_options), { expanded = true })
            DropdownMenu(expanded, { expanded = false }) {
                fun close(action: () -> Unit): () -> Unit = {
                    expanded = false
                    action()
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.connection_lines)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_menu_lines), null) },
                    trailingIcon = { Checkbox(showConnections, onCheckedChange = null) },
                    onClick = close { onEvent(HomeEvent.ToggleConnections) }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        val day = backup.lastBackup
                        Text(
                            if (day == null) stringResource(R.string.backup_create)
                            else stringResource(R.string.backup_create_last, day)
                        )
                    },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_menu_backup), null) },
                    onClick = close(backup.create)
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.backup_load)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_menu_restore), null) },
                    onClick = close(backup.load)
                )
            }
        }
    }
}

/** The active filters. A tap removes one, a long press opens its options. */
@Composable
private fun FilterBar(tags: List<TagSummary>, onRemove: (String) -> Unit, onOptions: (String) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(tags.size) { state.scrollToItem(tags.lastIndex.coerceAtLeast(0)) }
    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(tags, key = { it.id }) { tag ->
            val description = stringResource(R.string.remove_filter, tag.name)
            FilterTagChip(
                tag.name, description, { onRemove(tag.id) }, { onOptions(tag.id) }
            )
        }
    }
}

@Preview
@Composable
internal fun HomePreview() = ScreenPreview {
    HomeScreen(onOpenItem = {}, onOpenAgenda = {}, onOpenSearch = {})
}

@Preview
@Composable
internal fun FilteredHomePreview() = ScreenPreview(module { single { previewLists(filter = "Urlaub") } }) {
    HomeScreen(onOpenItem = {}, onOpenAgenda = {}, onOpenSearch = {})
}
