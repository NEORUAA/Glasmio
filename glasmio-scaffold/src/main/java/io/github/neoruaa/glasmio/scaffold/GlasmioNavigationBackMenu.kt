package io.github.neoruaa.glasmio.scaffold

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.rememberGlasmioMenuAnchorState
import io.github.neoruaa.glasmio.glass.render.Backdrop
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.icons.SfSymbol
import io.github.neoruaa.glasmio.ui.GlasmioMenu
import io.github.neoruaa.glasmio.ui.GlasmioMenuItem

/**
 * Supplies a Back action for the leading group of a [GlasmioNavigationScaffold] header.
 * Pass the header's entry key to [content]'s action factory when that page has a Back button.
 *
 * [backStack] contains the active branch's unique entry keys in root-to-current order.
 * [onBackStackChange] receives the retained prefix immediately on a tap or menu selection.
 * Apply the prefix in one update to reuse the nav display's normal pop transition.
 * [pageIcon] can supply a symbol name for individual ancestors.
 */
@Composable
fun <T : Any> GlasmioNavigationBackMenu(
    backStack: List<T>,
    pageTitle: (T) -> String,
    onBackStackChange: (List<T>) -> Unit,
    backdrop: Backdrop = LocalBlurBackdrop.current,
    backLabel: String = "Back",
    pageIcon: (T) -> String? = { null },
    content: @Composable (backAction: (T) -> GlasmioHeaderAction) -> Unit,
) {
    val currentStack by rememberUpdatedState(backStack)
    val updateStack by rememberUpdatedState(onBackStackChange)
    val activeEntry = backStack.lastOrNull()
    val anchor = rememberGlasmioMenuAnchorState().also { it.markNavigationBackPreview() }
    var menu by remember { mutableStateOf<Pair<T, List<T>>?>(null) }
    var expanded by remember { mutableStateOf(false) }

    content { entry ->
        GlasmioHeaderAction(
            key = "navigation.back",
            visualKey = "chevron.backward",
            contentDescription = backLabel,
            onClick = {
                val stack = currentStack
                if (stack.size > 1 && stack.last() == entry) updateStack(stack.dropLast(1))
            },
            menuAnchor = anchor,
            onLongClick = {
                val stack = currentStack
                if (stack.size > 1 && stack.last() == entry && (!anchor.isAcquired || menu?.first == entry)) {
                    menu = entry to stack.dropLast(1).asReversed()
                    expanded = true
                }
            },
        ) { GlasmioBackIcon(null) }
    }

    val session = menu
    if (session != null) key(session.first) {
        val (entry, parents) = session
        val sidebarLeftInset = LocalGlasmioSidebarInsets.current.getLeft(
            LocalDensity.current, LocalLayoutDirection.current,
        )
        GlasmioMenu(
            expanded = expanded && entry == activeEntry,
            onExpandedChange = { expanded = it },
            itemCount = parents.size,
            backdrop = backdrop,
            alignToAnchorStart = sidebarLeftInset > 0,
            expandFromAnchor = Alignment.Start,
            menuAnchorState = anchor,
            onClosed = {
                menu = null
                expanded = false
            },
            anchor = {},
        ) { menuBackdrop, close ->
            val scroll = rememberScrollState()
            Column(Modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0)) {
                parents.forEach { parent ->
                    GlasmioMenuItem(
                        title = pageTitle(parent),
                        systemName = pageIcon(parent),
                        reserveIconSpace = false,
                        onClick = {
                            val stack = currentStack
                            val parentIndex = stack.indexOf(parent)
                            if (expanded && stack.lastOrNull() == entry && parentIndex in 0 until stack.lastIndex) {
                                // Keep the menu session mounted as the destination takes over the header.
                                if (parentIndex == 0) anchor.markNavigationBackSourceRemoved()
                                close()
                                updateStack(stack.take(parentIndex + 1))
                            }
                        },
                        backdrop = menuBackdrop,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GlasmioBackIcon(contentDescription: String?) {
    SfIcon(SfSymbol.ChevronBack, contentDescription, modifier = Modifier.offset(x = (-2).dp), mirrored = true)
}
