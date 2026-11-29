package io.github.neoruaa.glasmio.sample

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.*
import io.github.neoruaa.glasmio.scaffold.*

/** State belongs to a back-stack instance, including repeated visits to the same route. */
internal class SampleHeaderEntry {
    var scroll by mutableStateOf<GlasmioHeaderScrollState?>(null)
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
internal fun sampleEntryKey(route: String, tab: String = route) = "$route#$tab#${java.util.UUID.randomUUID()}"
internal fun String.sampleRouteName() = substringBefore('#')
internal fun String.sampleTabOwner() = if (count { it == '#' } >= 2) substringAfter('#').substringBefore('#') else sampleRouteName()
