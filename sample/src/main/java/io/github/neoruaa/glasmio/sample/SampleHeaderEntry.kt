package io.github.neoruaa.glasmio.sample

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.*
import io.github.neoruaa.glasmio.scaffold.*

/** State belongs to a back-stack instance, including repeated visits to the same route. */
internal class SampleHeaderEntry(val alwaysCompact: Boolean) {
    var collapseProgress by mutableStateOf<State<Float>?>(null)
    val scroll = GlasmioHeaderScrollState(
        collapseProgress = { collapseProgress?.value ?: if (alwaysCompact) 1f else 0f },
    )
    var actions by mutableStateOf<List<GlasmioHeaderAction>?>(null)
    var pageScroll by mutableStateOf<ScrollableState?>(null)
}

@Composable
internal fun BindSamplePageScroll(scroll: ScrollableState) {
    val entry = LocalSampleHeaderEntry.current
    DisposableEffect(entry, scroll) {
        entry.pageScroll = scroll
        onDispose { if (entry.pageScroll === scroll) entry.pageScroll = null }
    }
}
internal val LocalSampleHeaderEntry = staticCompositionLocalOf<SampleHeaderEntry> { error("Missing sample header entry") }
internal val LocalSampleBodyPadding = staticCompositionLocalOf { PaddingValues() }
internal fun sampleEntryKey(route: String, tab: String = route, level: Int = 0) =
    "$route#$tab#${java.util.UUID.randomUUID()}#$level"
internal fun String.sampleRouteName() = substringBefore('#')
internal fun String.sampleTabOwner() = if (count { it == '#' } >= 2) substringAfter('#').substringBefore('#') else sampleRouteName()
private fun String.sampleEntryLevel() = substringAfterLast('#').toIntOrNull()

internal fun sampleUsesTabTransition(from: String, to: String): Boolean {
    if (from.sampleTabOwner() != to.sampleTabOwner()) return true
    val targetLevel = to.sampleEntryLevel() ?: return false
    if (from == to || targetLevel == 0) return false
    val sourceLevel = from.sampleEntryLevel()
    // Legacy entries predate levels. A new first-level entry replacing a legacy
    // detail is a sidebar selection. Legacy parent entries keep their pop motion.
    return sourceLevel == targetLevel ||
        (sourceLevel == null && targetLevel == 1 && from.sampleRouteName() != from.sampleTabOwner())
}
