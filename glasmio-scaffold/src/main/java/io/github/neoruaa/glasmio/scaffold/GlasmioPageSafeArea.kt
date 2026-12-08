package io.github.neoruaa.glasmio.scaffold

import android.os.Build
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.areStatusBarsVisible
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.LocalGlasmioHorizontalSafeAreaEnabled

/**
 * Minimum usable width before page content relaxes hardware-safe margins, after reserving the
 * sidebar and any caller-provided content padding. Defaults to 280 dp. Provide at the page host
 * so the body and its scrollers use the same threshold.
 */
val LocalGlasmioHorizontalSafeAreaMinWidth = compositionLocalOf { 280.dp }

internal val LocalGlasmioHideStatusBar = compositionLocalOf { false }

private val HiddenStatusBarToolbarTopMargin = 12.dp

/** The portrait bottom margin is also the baseline for horizontal tabs and bottom search. */
internal val WindowInsets.Companion.glasmioBottomControlInsets: WindowInsets
    @Composable
    get() = navigationBars.union(displayCutout).only(WindowInsetsSides.Bottom)
        .union(WindowInsets(bottom = GlasmioAdaptiveNavigationDefaults.PortraitLayoutSideMargin))

/**
 * Extra space below a portrait or horizontal bottom bar, beyond [insets].
 * The total bottom clearance is at least the portrait side margin and the bottom system inset.
 * Pass the same insets used to place the bottom bar and reserve space for it in page content.
 */
@Composable
fun glasmioNavigationBarBottomMargin(insets: WindowInsets = WindowInsets.navigationBars): Dp =
    (WindowInsets.glasmioBottomControlInsets.asPaddingValues().calculateBottomPadding() -
        insets.asPaddingValues().calculateBottomPadding()).coerceAtLeast(0.dp)

/** Inset shared by page headers and the scroll edge in fullscreen and freeform windows. */
@OptIn(ExperimentalLayoutApi::class)
internal val WindowInsets.Companion.glasmioPageHeaderInsets: WindowInsets
    @Composable
    get() {
        val insets = statusBars.union(captionBar.only(WindowInsetsSides.Top))
        // The inset can reach zero before Android reports the bar hidden.
        return if (usesHorizontalNavigationBar() && (LocalGlasmioHideStatusBar.current || !areStatusBarsVisible)) {
            insets.union(displayCutout.only(WindowInsetsSides.Top))
                .union(WindowInsets(top = HiddenStatusBarToolbarTopMargin))
        } else insets
    }

/** Total body insets; parents that reserve the sidebar have already consumed that space. */
internal val WindowInsets.Companion.glasmioPageSafeDrawing: WindowInsets
    @Composable
    get() = safeDrawing.only(WindowInsetsSides.Vertical)
        .union(glasmioPageHorizontalInsets(includeSidebar = true))

/** Sidebar space replaces the facing hardware-safe margin without enlarging the opposite side. */
@Composable
internal fun glasmioPageHorizontalInsets(
    insets: WindowInsets = WindowInsets.safeDrawing,
    includeSidebar: Boolean = false,
    extraHorizontalPadding: Dp = 0.dp,
): WindowInsets {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val (left, right) = resolvePageHorizontalInsets(
        insets, density, layoutDirection, includeSidebar,
        extraHorizontalPaddingPx = with(density) { extraHorizontalPadding.roundToPx() },
    )
    return WindowInsets(left = left, top = 0, right = right, bottom = 0)
}

internal data class HorizontalInsets(val left: Int, val right: Int)

internal fun resolvePageHorizontalInsets(
    hardwareLeft: Int,
    hardwareRight: Int,
    horizontalSafeAreaEnabled: Boolean,
    sidebarLeft: Int = 0,
    sidebarRight: Int = 0,
    includeSidebar: Boolean = true,
    viewportWidth: Int = Int.MAX_VALUE,
    minWidth: Int = 0,
): HorizontalInsets {
    // Test the total space even if this caller only needs the part beyond its sidebar.
    fun fits(left: Int, right: Int): Boolean =
        viewportWidth.toLong() - maxOf(left, sidebarLeft) - maxOf(right, sidebarRight) >= minWidth

    var left = sidebarLeft
    var right = sidebarRight
    if (horizontalSafeAreaEnabled) {
        val symmetric = maxOf(hardwareLeft, hardwareRight)
        if (fits(symmetric, symmetric)) {
            left = maxOf(symmetric, sidebarLeft)
            right = maxOf(symmetric, sidebarRight)
        } else if (fits(hardwareLeft, hardwareRight)) {
            left = maxOf(hardwareLeft, sidebarLeft)
            right = maxOf(hardwareRight, sidebarRight)
        }
    }
    return if (includeSidebar) HorizontalInsets(left, right)
    else HorizontalInsets(left - sidebarLeft, right - sidebarRight)
}

@Composable
internal fun resolvePageHorizontalInsets(
    insets: WindowInsets,
    density: Density,
    layoutDirection: LayoutDirection,
    includeSidebar: Boolean = false,
    extraHorizontalPaddingPx: Int = 0,
): HorizontalInsets {
    val sidebar = LocalGlasmioSidebarInsets.current
    val sidebarLeft = sidebar.getLeft(density, layoutDirection)
    val sidebarRight = sidebar.getRight(density, layoutDirection)
    val enabled = LocalGlasmioHorizontalSafeAreaEnabled.current
    if (!enabled) return resolvePageHorizontalInsets(0, 0, false, sidebarLeft, sidebarRight, includeSidebar)

    val insetLeft = insets.getLeft(density, layoutDirection)
    val insetRight = insets.getRight(density, layoutDirection)
    // Use the app window, not the physical display or a child that already consumed these insets.
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val viewportWidth = if (windowWidth > 0) (windowWidth - extraHorizontalPaddingPx).coerceAtLeast(0)
        else Int.MAX_VALUE
    val minWidth = with(density) { LocalGlasmioHorizontalSafeAreaMinWidth.current.roundToPx() }.coerceAtLeast(0)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        return resolvePageHorizontalInsets(
            insetLeft, insetRight, true, sidebarLeft, sidebarRight, includeSidebar, viewportWidth, minWidth,
        )
    }

    // A page consumes its Compose insets before nested scrollers expand through that area.
    // Retain the physical root values so both consumers resolve the same page margin.
    val rootInsets = LocalView.current.rootWindowInsets
    val systemInsets = rootInsets?.getInsetsIgnoringVisibility(
        android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
    )
    val cutout = rootInsets?.displayCutout
    return resolvePageHorizontalInsets(
        hardwareLeft = maxOf(insetLeft, systemInsets?.left ?: 0, cutout?.safeInsetLeft ?: 0),
        hardwareRight = maxOf(insetRight, systemInsets?.right ?: 0, cutout?.safeInsetRight ?: 0),
        horizontalSafeAreaEnabled = true,
        sidebarLeft = sidebarLeft,
        sidebarRight = sidebarRight,
        includeSidebar = includeSidebar,
        viewportWidth = viewportWidth,
        minWidth = minWidth,
    )
}
