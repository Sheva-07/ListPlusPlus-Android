package de.myxes.listplusplus.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.theme.ListColors

data class AddAction(val label: String, @param:DrawableRes val icon: Int, val onClick: () -> Unit)

/** The plus button in the lower right corner with its expanding menu and scrim. */
@Composable
fun AddMenu(expanded: Boolean, onExpandedChange: (Boolean) -> Unit, actions: List<AddAction>, modifier: Modifier = Modifier) {
    BackHandler(expanded) { onExpandedChange(false) }
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(expanded, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier.fillMaxSize().background(ListColors.Scrim)
                    .clickable(interactionSource = null, indication = null) { onExpandedChange(false) }
            )
        }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 74.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            actions.forEachIndexed { index, action ->
                // The button nearest the plus appears first, each next one a little later.
                val delay = 40 * (actions.lastIndex - index)
                AnimatedVisibility(
                    expanded,
                    enter = fadeIn(tween(170, delay)) + slideInVertically(tween(170, delay)) { it / 2 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(120)) { it / 2 }
                ) {
                    OutlinedPill(action.label, icon = action.icon, onClick = {
                        onExpandedChange(false)
                        action.onClick()
                    })
                }
            }
        }
        val angle by animateFloatAsState(if (expanded) 45f else 0f, tween(210), label = "plus")
        val description = stringResource(if (expanded) R.string.close_menu else R.string.add)
        FloatingActionButton(
            onClick = { onExpandedChange(!expanded) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 12.dp).size(52.dp),
            shape = ButtonShape,
            containerColor = ListColors.Blue,
            contentColor = ListColors.OnBlue
        ) {
            Icon(painterResource(R.drawable.ic_insert_plus), description, Modifier.size(30.dp).rotate(angle))
        }
    }
}
