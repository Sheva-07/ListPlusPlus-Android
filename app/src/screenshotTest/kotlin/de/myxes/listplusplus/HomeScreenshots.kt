package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.ui.home.FilteredHomePreview
import de.myxes.listplusplus.ui.home.HomeMenu
import de.myxes.listplusplus.ui.home.HomePreview
import de.myxes.listplusplus.ui.home.HomeScreen
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.preview.emptyPreviewInventory
import org.koin.dsl.module

@PreviewTest
@Phone
@Composable
fun Home() = HomePreview()

@PreviewTest
@Phone
@Composable
fun HomeFiltered() = FilteredHomePreview()

@PreviewTest
@Phone
@Composable
fun HomeEmpty() = ScreenPreview(module { single { emptyPreviewInventory() } }) { HomeWith() }

@PreviewTest
@Phone
@Composable
fun HomeAddMenu() = ScreenPreview { HomeWith(HomeMenu.ADD) }

@PreviewTest
@Phone
@Composable
fun HomeMoreMenu() = ScreenPreview { HomeWith(HomeMenu.MORE) }

@Composable
internal fun HomeWith(openMenu: HomeMenu? = null) =
    HomeScreen(onOpenItem = {}, onOpenAgenda = {}, onOpenSearch = {}, openMenu = openMenu)
