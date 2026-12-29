package de.myxes.listplusplus.ui.app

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
import de.myxes.listplusplus.ui.item.ItemScreen
import de.myxes.listplusplus.ui.search.SearchScreen
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ListPlusPlusApp(
    model: AppViewModelApi = koinViewModel(),
    navigation: NavHostController = rememberNavController()
) {
    val loaded by model.loaded.collectAsStateWithLifecycle()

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
                    onOpenItem = { open(ItemRoute(it)) },
                    onOpenAgenda = { open(AgendaRoute) },
                    onOpenSearch = { open(SearchRoute) }
                )
            }
            screen<ItemRoute> {
                if (loaded) ItemScreen(
                    onBack = ::back,
                    onEditComment = { open(CommentRoute(it)) },
                    onOpenTag = {
                        model.selectTag(it)
                        navigation.popBackStack(HomeRoute, inclusive = false)
                    }
                )
            }
            screen<CommentRoute> {
                if (loaded) CommentScreen(onClose = ::back)
            }
            screen<AgendaRoute> {
                if (loaded) AgendaScreen(onBack = ::back, onOpenItem = { open(ItemRoute(it)) })
            }
            screen<SearchRoute> {
                if (loaded) SearchScreen(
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
                        model.selectTag(id)
                        back()
                    }
                )
            }
        }
        SaveProblems(model)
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
internal fun SaveProblems(model: AppViewModelApi) {
    val loadFailed by model.loadFailed.collectAsStateWithLifecycle()
    val unsaved by model.unsaved.collectAsStateWithLifecycle()
    var hidden by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(unsaved) { if (!unsaved) hidden = false }

    if (loadFailed) {
        AlertDialog(
            onDismissRequest = {},
            text = { Text(stringResource(R.string.load_failed)) },
            confirmButton = {
                DialogButton(stringResource(R.string.retry), model::load, primary = true)
            }
        )
    }
    if (unsaved && !hidden) {
        AlertDialog(
            onDismissRequest = { hidden = true },
            text = { Text(stringResource(R.string.unsaved)) },
            dismissButton = { DialogButton(stringResource(R.string.close), { hidden = true }) },
            confirmButton = {
                DialogButton(stringResource(R.string.retry), model::retrySave, primary = true)
            }
        )
    }
}
