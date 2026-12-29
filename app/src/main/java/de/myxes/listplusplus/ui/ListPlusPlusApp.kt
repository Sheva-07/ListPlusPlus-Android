package de.myxes.listplusplus.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.agenda.AgendaScreen
import de.myxes.listplusplus.ui.comment.CommentScreen
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.home.HomeScreen
import de.myxes.listplusplus.ui.home.InventoryEvent
import de.myxes.listplusplus.ui.home.InventoryViewModel
import de.myxes.listplusplus.ui.item.ItemScreen
import de.myxes.listplusplus.ui.search.SearchScreen
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ListPlusPlusApp(navigation: NavHostController = rememberNavController()) {
    // Scoped to the activity: every screen works on the same inventory.
    val activity = LocalActivity.current as ViewModelStoreOwner
    val inventory: InventoryViewModel = koinViewModel(viewModelStoreOwner = activity)
    val state by inventory.state.collectAsStateWithLifecycle()

    // A screen can be on its way out while a tap on it is still being handled.
    fun open(route: Any) = navigation.navigate(route) { launchSingleTop = true }
    fun back() {
        if (navigation.previousBackStackEntry != null) navigation.popBackStack()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        NavHost(
            navigation,
            startDestination = HomeRoute,
            modifier = Modifier.safeDrawingPadding(),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            // The back gesture has transitions of its own.
            predictivePopEnterTransition = { EnterTransition.None },
            predictivePopExitTransition = { ExitTransition.None }
        ) {
            screen<HomeRoute> {
                HomeScreen(
                    inventory,
                    onOpenItem = { open(ItemRoute(it)) },
                    onOpenAgenda = { open(AgendaRoute) },
                    onOpenSearch = { open(SearchRoute) }
                )
            }
            screen<ItemRoute> {
                if (state != null) ItemScreen(
                    inventory,
                    onBack = ::back,
                    onEditComment = { open(CommentRoute(it)) },
                    onOpenTag = {
                        inventory.onEvent(InventoryEvent.SelectTag(it))
                        navigation.popBackStack(HomeRoute, inclusive = false)
                    }
                )
            }
            screen<CommentRoute> {
                if (state != null) CommentScreen(onClose = ::back)
            }
            screen<AgendaRoute> {
                if (state != null) AgendaScreen(onBack = ::back, onOpenItem = { open(ItemRoute(it)) })
            }
            screen<SearchRoute> {
                if (state != null) SearchScreen(
                    inventory,
                    onClose = ::back,
                    onOpenItem = { id ->
                        back()
                        open(ItemRoute(id))
                    },
                    onOpenComment = { id ->
                        back()
                        open(ItemRoute(id))
                        navigation.navigate(CommentRoute(id))
                    },
                    onSelectTag = { id ->
                        inventory.onEvent(InventoryEvent.SelectTag(id))
                        back()
                    }
                )
            }
        }
        SaveProblems(inventory)
    }
}

/** Screens are opaque: during the back gesture the previous one is already composed underneath. */
private inline fun <reified T : Any> NavGraphBuilder.screen(crossinline content: @Composable () -> Unit) {
    composable<T> {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
    }
}

/** Saving happens silently after every change. Only failures are reported. */
@Composable
private fun SaveProblems(inventory: InventoryViewModel) {
    val loadFailed by inventory.loadFailed.collectAsStateWithLifecycle()
    val unsaved by inventory.unsaved.collectAsStateWithLifecycle()
    var hidden by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(unsaved) { if (!unsaved) hidden = false }

    if (loadFailed) {
        AlertDialog(
            onDismissRequest = {},
            text = { Text(stringResource(R.string.load_failed)) },
            confirmButton = {
                DialogButton(stringResource(R.string.retry), { inventory.onEvent(InventoryEvent.Load) }, primary = true)
            }
        )
    }
    if (unsaved && !hidden) {
        AlertDialog(
            onDismissRequest = { hidden = true },
            text = { Text(stringResource(R.string.unsaved)) },
            dismissButton = { DialogButton(stringResource(R.string.close), { hidden = true }) },
            confirmButton = {
                DialogButton(stringResource(R.string.retry), { inventory.onEvent(InventoryEvent.RetrySave) }, primary = true)
            }
        )
    }
}
