package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.ui.agenda.AgendaPreview
import de.myxes.listplusplus.ui.agenda.AgendaScreen
import de.myxes.listplusplus.ui.agenda.PastAgendaPreview
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.preview.emptyPreviewInventory
import org.koin.dsl.module

@PreviewTest
@Phone
@Composable
fun Agenda() = AgendaPreview()

@PreviewTest
@Phone
@Composable
fun AgendaPast() = PastAgendaPreview()

@PreviewTest
@Phone
@Composable
fun AgendaEmpty() = ScreenPreview(module { single { emptyPreviewInventory() } }) {
    AgendaScreen(onBack = {}, onOpenItem = {})
}
