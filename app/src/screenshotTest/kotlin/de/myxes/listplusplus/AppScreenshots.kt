package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.ui.app.SaveProblems
import de.myxes.listplusplus.ui.preview.PreviewAppViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview

@PreviewTest
@Phone
@Composable
fun LoadFailed() = ScreenPreview { SaveProblems(PreviewAppViewModel(loadFailed = true)) }

@PreviewTest
@Phone
@Composable
fun Unsaved() = ScreenPreview {
    HomeWith()
    SaveProblems(PreviewAppViewModel(unsaved = true))
}
