package de.myxes.listplusplus.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Clock

/** What the screens take today's date from. The previews replace it, so that they look the same on every day. */
val LocalClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }
