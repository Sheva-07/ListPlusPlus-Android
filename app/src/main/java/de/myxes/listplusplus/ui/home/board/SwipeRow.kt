package de.myxes.listplusplus.ui.home.board

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.ui.components.ButtonShape
import de.myxes.listplusplus.ui.components.ListIconButton
import de.myxes.listplusplus.ui.theme.ListColors
import kotlinx.coroutines.launch

private val ButtonSize = 56.dp
private val IconSize = 30.dp

data class SwipeAction(@param:DrawableRes val icon: Int, val description: String, val onClick: () -> Unit)

/**
 * Swiping left only reveals the buttons. The card gets the revealed width, so that it can
 * reserve room and keep its name readable.
 */
@Composable
fun SwipeRow(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    rename: SwipeAction,
    delete: SwipeAction,
    modifier: Modifier = Modifier,
    card: @Composable (revealed: Dp) -> Unit
) {
    val density = LocalDensity.current
    val limit = with(density) { (ButtonSize * 2).toPx() }
    val offset = remember { Animatable(if (open) limit else 0f) }
    val scope = rememberCoroutineScope()
    val currentOpen by rememberUpdatedState(open)

    suspend fun settle(value: Boolean) = offset.animateTo(if (value) limit else 0f, tween(190))
    LaunchedEffect(open, limit) { settle(open) }

    Box(
        modifier.draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { delta ->
                scope.launch { offset.snapTo((offset.value - delta).coerceIn(0f, limit)) }
            },
            onDragStopped = {
                val target = offset.value >= limit * .4f
                if (target != currentOpen) onOpenChange(target) else settle(target)
            }
        )
    ) {
        card(with(density) { offset.value.toDp() })
        if (offset.value > 0f) {
            // Clipped to the inside of the card, so that the buttons come out of the entry itself
            // and never show over the column around it.
            Box(Modifier.matchParentSize().padding(2.dp).clip(RoundedCornerShape(6.dp))) {
                Box(
                    Modifier.align(Alignment.CenterEnd).graphicsLayer {
                        val fade = (offset.value / limit * 3.1f).coerceAtMost(1f)
                        alpha = fade * fade * (3f - 2f * fade)
                        translationX = limit - offset.value
                    }.width(ButtonSize * 2).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    // The gradient frame around both buttons, with a short divider between them.
                    Box(
                        Modifier.matchParentSize().padding(1.dp)
                            .background(ListColors.Surface, ButtonShape)
                            .border(1.5.dp, ListColors.Frame, ButtonShape)
                    )
                    Box(Modifier.size(width = 1.dp, height = 24.dp).background(ListColors.RowOutline))
                    Row {
                        ListIconButton(rename.icon, rename.description, rename.onClick, Modifier.size(ButtonSize), ListColors.Blue, IconSize)
                        ListIconButton(delete.icon, delete.description, delete.onClick, Modifier.size(ButtonSize), ListColors.Danger, IconSize)
                    }
                }
            }
        }
    }
}
