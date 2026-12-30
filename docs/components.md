# Components

Glasmio uses state-hoisted Compose APIs: pass a value and handle its change callback. Menus, dialogs, and modal sheets remain present only while the host includes them in composition. Components use the current `GlasmioTheme` and require the backdrop host described in [Backdrop hosting](backdrop.md).

## API catalog

| Area | Public entry points |
| --- | --- |
| Theme | `GlasmioTheme`, `glasmioColorScheme`, `glasmioTypography`, `GlassAppearance`, `GlassColors`, `GlassDimensions`, `GlasmioShapes`, `GlasmioSpacing`, `GlasmioMotion` |
| Text styles | `GlasmioTextStyles`, `glasmioTextStyles`, `rememberGlasmioTextStyles`, `IosTextStyle`, `IosTextVariant`, `IosDynamicTypeSize` |
| Glass | `GlasmioBackdropHost`, `GlasmioBackdropProvider`, `GlassSurface`, `GlassSurfaceStyle`, `GlassEmphasis`, `rememberCrossWindowBackdrop`, `rememberSharedGlassBackdrop`, `rememberRasterizedBackdrop` |
| Buttons | `GlasmioButton`, `GlasmioIconButton`, `GlasmioButtonSize`, `GlasmioButtonDefaults` |
| Controls | `GlasmioSwitch`, `GlasmioSlider`, `GlasmioSliderTrackConfiguration`, `GlasmioSliderStyle`, `GlasmioVolumeSlider`, `GlasmioAdaptiveSlider`, `GlasmioStepper`, `GlasmioSegmentedControl`, `GlasmioScrollableTabRow` |
| Color | `GlasmioColorWell`, `GlasmioColorPicker`, `GlasmioColorPickerLabels` |
| Pickers | `GlasmioPickerView`, `GlasmioPickerComponent`, `GlasmioDatePicker`, `GlasmioDatePickerMode`, `GlasmioDatePickerStyle`, `GlasmioCalendarView` |
| Indicators | `GlasmioActivityIndicator`, `GlasmioPageControl`, `GlasmioPageControlBackgroundStyle`, `GlasmioPageControlDirection`, `GlasmioProgressView`, `GlasmioProgressViewStyle`, `GlasmioProgressIndicator` |
| Unavailable content | `GlasmioContentUnavailableView`, `GlasmioContentUnavailableConfiguration`, `GlasmioContentUnavailableAction` |
| Input | `GlasmioTextField`, `GlasmioSearchBar`, `GlasmioSearchToken`, `GlasmioSearchScopeBar`, `GlasmioSearchToolbar`, `GlasmioEditableText` |
| Messages | `GlasmioMessageBubble`, `MessageBubbleShape`, `MessageBubbleDefaults`, `GlasmioMessageContextMenu`, `GlasmioMessageReaction`, `GlasmioMessageReactionArtwork` |
| Text editing | `GlasmioTextSelectionHost`, `GlasmioTextSelectionMenu`, `GlasmioTextSelectionLabels`, `GlasmioMagnifier`, `GlasmioLoupeMotion`, `GlasmioLoupeFlex`, `rememberGlasmioLoupeFollow`, `GlasmioLoupeFollowState` |
| Lists | `GlasmioSectionIndex`, `GlasmioCard`, `GlasmioGroupedList`, `GlasmioListRow`, `GlasmioCardTitle`, `GlasmioSectionTitle`, `GlasmioGroupedTableFooter`, `GlasmioListValuePill`, `GlasmioListSwipeActions`, `GlasmioSwipeActionsConfiguration`, `GlasmioContextualAction`, `GlasmioContextualActionStyle`, `rememberGlasmioSwipeActionsState`, `GlasmioListSwipeAction`, `GlasmioSwipeActionStyle`, `GlasmioReorderableGroup` |
| Toolbars | `GlasmioTopBarEffect`, `LocalGlasmioTopBarEffect`, `GlasmioTopBar`, `GlasmioTopBarStyle`, `GlasmioToolbarActionGroup`, `GlasmioToolbarActionStyle`, `GlasmioBottomToolbar`, `GlasmioSheetTopToolbar`, `GlasmioSheetToolbarButton`, `GlasmioSheetButton` |
| Navigation | `GlasmioNavigationBar`, `GlasmioNavigationBarWithTrailingItem`, `GlasmioTabItem`, `GlasmioNavigationScrollState`, `rememberGlasmioNavigationScrollState`, `Modifier.glasmioNavigationScrollHint` |
| Badges | `GlasmioBarButtonItemBadge`, `GlasmioBadge`, `GlasmioBadgedBox` |
| Menus | `GlasmioMenu`, `GlasmioMenuItem`, `GlasmioContextMenu`, `GlasmioCascadingMenu`, `GlasmioCascadingMenuItem`, `GlasmioPopUpButton`, `rememberGlasmioMenuAnchorState`, `Modifier.glasmioMenuAnchor` |
| Anchored help and content | `GlasmioTooltip`, `GlasmioPopover` |
| Toasts | `GlasmioToast`, `GlasmioToastHost`, `GlasmioToastHostState`, `rememberGlasmioToastHostState` |
| Alerts | `GlasmioAlertDialog`, `GlasmioAlertButtonSpec`, `GlasmioAlertButtonRole`, `GlasmioAlertButtonLayout`, `GlasmioAlertSurface`, `GlasmioAlertButton`, `GlasmioAlertFieldGroup`, `GlasmioAlertTextField` |
| Sheets and overlays | `GlasmioBottomSheet`, `GlasmioSheetSurface`, `GlasmioActionSheet`, `GlasmioActionSheetContent`, `GlasmioModalOverlay` |
| Pages | `GlasmioNavigationScaffold`, `GlasmioPageBody`, `GlasmioPageTitle`, `GlasmioScaffold`, `GlasmioListPage`, `GlasmioVerticalScrollBar`, `GlasmioPinnedListPage`, `GlasmioPinnedPage`, `rememberGlasmioGridCollapseProgress`, `GlasmioOverscrollHost`, `GlasmioPullToRefreshBox`, `GlasmioProgressIndicator`, `Modifier.pullToRefreshRebound`, `rememberGlasmioAppBarScrollBehavior` |
| Floating search | `GlasmioFloatingSearch`, `GlasmioFloatingSearchButton` |
| Sheet motion | `GlasmioSheetState`, `rememberGlasmioSheetState`, `GlasmioSheetValue`; custom player containers retain `GlasmioBottomSheetState` and `GlasmioSheetDefaults` |
| Preferences | `GlasmioPreferenceEntry`, `GlasmioSwitchPreference`, `GlasmioEditTextPreference`, `GlasmioListPreference`, `GlasmioEnumListPreference`, `GlasmioPreferenceGroupTitle` |
| Icons | `SfIcon`, `SfSymbol`, `SfSymbolCatalog`, `GlasmioIcon`, `GlasmioIconProvider`, `GlasmioIconResolver` |

Button naming follows Apple's Liquid Glass vocabulary through regular/prominent emphasis and Small/Medium/Large sizes. Other component names retain the `Glasmio` prefix while using familiar terms such as Toolbar, Pop-up Button, Alert, Sheet, Stepper, and Segmented Control.

## Message bubbles

`GlasmioMessageBubble` renders a message balloon with arbitrary column content. `outgoing`
places the tail on the logical end; incoming balloons use the logical start. `showTail = false`
supports intermediate messages in a group. The host owns row alignment, maximum width,
sender/time labels, message actions, and the grouping policy.

```kotlin
GlasmioMessageBubble(outgoing = true) {
    Text("See you at 6.")
}
```

Apple's corresponding internal classes are ChatKit's `CKBalloonView` and `CKBubblePath`.
The iOS 27 path implementation is delegated to private `BubbleKit`; this is not a public
UIKit control. `MessageBubbleShape` exposes the same outline used by the surface so a host
can apply a matching lifted shadow without maintaining another tail path. The tail is part
of the measured outline. Its bottom inset follows the fitted radius instead of a fixed
14dp extension. Use `MessageBubbleDefaults.shape` when a lifted shadow must also follow
the host's Dynamic Type settings.

`GlasmioMessageContextMenu` owns long-press recognition, a retained preview, safe-area
placement, the action list, and optional Tapback reactions. Pass flat
`GlasmioCascadingMenuItem` actions; callbacks run after dismissal. Reaction selection and
custom emoji remain host state. Omit `onReaction` for services without reaction support.
The optional `GlasmioMessageReactionArtwork` selects a native classic Tapback animation;
otherwise the reaction displays its host-provided emoji.

See [message balloon geometry](ios-message-bubbles.md) for native implementation references.

## SF Symbols catalog

Both `SfIcon` overloads use the public static SFCompose catalog. The published AAR
includes all nine weights, three optical scales, and public localized variants.
Callers can pass names at runtime without an app plugin. Apps can still supply an
SF Pro Typeface for their original ink measurements and fallback glyphs, and a
`GlasmioIconResolver` for custom vectors.

The compatibility table has 7,151 SF Pro names and 936 legacy aliases. Regenerate it
with `python3 scripts/generate_sf_symbol_catalog.py` and check it with `--check-generated`.

Source builds run the catalog packager with Python 3. Maven consumers receive the assets in the AAR.
For a source dependency, set `glasmio.sfcompose.sourceRoots=app/src/main` in the
host's `gradle.properties` to package the names in the library and selected host
Kotlin, Java, and XML sources. Separate multiple roots with the platform path
separator. Add names constructed at runtime to `glasmio.sfcompose.keep` as a
comma-separated list, or omit source selection to include the entire public catalog.
The Demo builds a selection from the component and sample sources.

## Example host

The examples below share this host and imports. Copy them into an Android Compose source file and call the desired screen from `setContent`. Install `GlasmioIconProvider` above these screens if the application supplies a symbol font or custom resolver.

```kotlin
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.core.*
import io.github.neoruaa.glasmio.glass.*
import io.github.neoruaa.glasmio.icons.*
import io.github.neoruaa.glasmio.preference.*
import io.github.neoruaa.glasmio.scaffold.*
import io.github.neoruaa.glasmio.ui.*

@Composable
fun ExampleHost(content: @Composable () -> Unit) {
    GlasmioTheme {
        val colors = GlasmioTheme.colors
        GlasmioBackdropHost(
            modifier = Modifier.fillMaxSize(),
            sampledContent = {
                Box(Modifier.fillMaxSize().background(colors.groupedBackground))
            },
            overlayContent = { content() },
        )
    }
}
```

## Choosing a component

| Task | Entry point | Host responsibility |
| --- | --- | --- |
| Show an action in progress | `GlasmioButton(loading = busy, ...)` | Keep the label composed to preserve width. |
| Show ongoing or measurable work | `GlasmioActivityIndicator` or `GlasmioProgressView` | Supply a progress fraction only when the total is known. |
| Edit a setting | `GlasmioSwitchPreference` or `GlasmioListPreference` | Store the confirmed value. |
| Search within a category | `GlasmioSearchScopeBar` and `GlasmioSearchBar` | Store the category separately from the text and removable tokens. |
| Browse sections | `GlasmioSectionIndex` | Map each index to a list position, accounting for headers. |
| Choose a color | `GlasmioColorWell` and `GlasmioColorPicker` | Keep the picker composed while it closes. |

```kotlin
GlasmioSearchScopeBar(
    items = listOf(0 to "All", 1 to "Titles"),
    selected = scope,
    onSelected = { scope = it },
)
GlasmioSearchBar(
    query = query,
    onQueryChange = { query = it },
    active = active,
    onActiveChange = { active = it },
    onClose = { active = false },
    placeholder = "Search",
    closeContentDescription = "Close",
    tokens = {
        if (scope == 1) GlasmioSearchToken("Titles", onRemove = { scope = 0 })
    },
)
```

`GlasmioColorPicker` accepts a readable `ImageBitmap` as `eyedropperSource`.
The eyedropper samples the supplied image on release. It stays hidden without a source.
The Sliders panel accepts red, green and blue values from 0 to 255 or a six-digit
hex color. All three channel tracks share the opacity slider's lens and keep alpha unchanged.
The spectrum uses horizontal hue and vertical white-to-color-to-black shading.
The plus button keeps up to nine recent swatches in saveable state. Selecting a swatch keeps the current opacity.

## Controls and input

Values belong to the caller. `GlasmioSlider` also accepts `onValueChangeFinished` for committing a drag or accessibility adjustment. `GlasmioStepper` supports a positive integer `step`, optional `wraps` and hold-to-repeat with `autorepeat`. The default stops at the range boundaries. Search takes `TextFieldValue` so selection and composition are preserved.

`GlasmioVolumeSlider` uses a normalized `0f..1f` value in a 52 dp filled capsule. It provides
local drag feedback, a changing speaker symbol, RTL input, keyboard adjustments, and progress
accessibility. Supply its localized accessibility name through `modifier.semantics` and use
`onValueChangeFinished` to commit an adjustment when needed.

```kotlin
@Composable
fun ControlsScreen() = ExampleHost {
    var enabled by remember { mutableStateOf(true) }
    var level by remember { mutableFloatStateOf(0.5f) }
    var count by remember { mutableIntStateOf(1) }
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf(TextFieldValue()) }
    var searching by remember { mutableStateOf(false) }

    Column(
        Modifier.safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        GlasmioSwitch(checked = enabled, onCheckedChange = { enabled = it })
        GlasmioSlider(value = level, onValueChange = { level = it }, enabled = enabled)
        GlasmioStepper(value = count, onValueChange = { count = it }, range = 0..10)
        GlasmioTextField(value = name, onValueChange = { name = it }, placeholder = "Name")
        GlasmioSearchBar(
            query = query,
            onQueryChange = { query = it },
            active = searching,
            onActiveChange = { searching = it },
            onClose = { searching = false },
            placeholder = "Search",
            closeContentDescription = "Close search",
        )
        GlasmioButton(onClick = { count = 0 }, size = GlasmioButtonSize.Medium) {
            Text("Reset")
        }
    }
}
```

Supply localized descriptions for icon-only actions and Stepper controls. Use `enabled = false` for disabled controls. Slider values and range endpoints must be finite, with an increasing range.

`GlasmioSliderTrackConfiguration` follows UIKit's `UISlider.TrackConfiguration`.
Use `minimumValueImage` and `maximumValueImage` for painters, or supply
`minimumValueContent` and `maximumValueContent` for custom symbols. Content
takes precedence on the corresponding side. The symbol bounces once when
tracking reaches its endpoint. Repeated samples at the same limit and external
value updates leave the symbol at rest.

The thumb and endpoint symbols follow the displayed track when it stretches.
Dragging beyond an endpoint tick can stretch the track while the value stays
at that tick. A horizontal move from
the thumb starts tracking early on a scrolling page. Once the drag starts,
vertical drift stays with the slider, including when it crosses a detent.
The lifted lens samples the card's painted background, the track and the
slider's endpoint symbols. Each symbol follows its own track edge during
elastic drag so the gap stays fixed. Use
`onDragStateChange` to coordinate a host that owns a separate scroll gesture.
The sample uses decorative endpoint symbols. Start a drag inside the capsule.
Touches outside the capsule leave the lens at rest and the value in place. A cancelled drag restores the starting preview and skips
`onValueChangeFinished`. Persist settings in that callback, keeping
`onValueChange` available for live preview.

Use `numberOfTicks` for even spacing or pass explicit `Tick` positions.
`allowsTickValuesOnly` with a nonempty tick list confines adjustments to enabled ticks and both selectable endpoints. If the interval excludes every tick, the two endpoints remain selectable. Tick positions,
`neutralValue`, and `enabledRange` are fractions along the track. Value callbacks use
the slider's `valueRange`. During a stepped drag, the fill follows the elastic
presentation value between stops. With magnetic ticks, the fill can continue
from the endpoint tick centers to the track edges while the value stays at its
limit. With an unticked track, empty and full fill coincide with the minimum and
maximum values. Accessibility advances through irregular stops in order
and announces the tick title or its formatted value. Set `allowsTickValuesOnly = false`
for continuous values with elastic drag inside a window of five percentage
points on either side of the nearest tick, including interior ticks. Arrow keys move by
one percentage point on a continuous track with ticks. The lifted lens keeps
its shape as the track stretches and settles at an endpoint. In `GlasmioSliderStyle.Thumbless`, drag
from anywhere on the track to adjust the current value. The track expands under
the finger and stretches at the endpoints. Set `isContinuous = false` to report
a drag's value on release.
[iPhone 13 mini measurements](../.local-research/ios/native-slider-swipe/FINDINGS.md#uislider)

```kotlin
var speed by remember { mutableFloatStateOf(1.25f) }
val stops = remember {
    GlasmioSliderTrackConfiguration(numberOfTicks = 5, allowsTickValuesOnly = true)
}
GlasmioSlider(
    value = speed,
    onValueChange = { speed = it },
    valueRange = 0.5f..2f,
    trackConfiguration = stops,
)
```

`GlasmioSegmentedControl` accepts `disabledItems` and an optional `onReselect` callback. Repeated taps on the selected item do not call `onSelected`. It keeps its 32 dp text layout by default. Set `height` and `itemContent`
for taller icon segments; each pair's label remains its accessibility name. The content slot is
rendered in both the optical source and the visible row, so icons refract with the lens. The
indicator uses the bottom bar's glass and motion. Tapping another segment moves the lens on release.
`selected = null` (or a value absent from `items`) shows no selected surface. Use
`deferSelection = true` when a device must confirm a request: releasing a drag calls `onSelected`
and returns the lens to the last external selection until `selected` changes.

```kotlin
GlasmioSegmentedControl(
    items = listOf(0 to "Quiet", 1 to "Balanced", 2 to "Open"),
    selected = confirmedMode,
    onSelected = ::requestMode,
    modifier = Modifier.fillMaxWidth(),
    height = 50.dp,
    enabled = !requestPending,
    deferSelection = true,
    itemContent = { mode, selected ->
        SfIcon(modeSymbols[mode], contentDescription = null, modifier = Modifier.size(25.dp))
    },
)
```

`GlasmioAdaptiveSlider` is a 56 dp continuous slider with nullable confirmed selection. Taps and
dragging report normalized preview values through `onValueChange`; `onValueChangeFinished` marks a
completed adjustment. A cancelled drag restores the confirmed preview without finishing. With
`deferSelection = true`, the renderer owns the local draft during a gesture and returns to the
external value after release. Values such as `0.4f` remain continuous in both geometry and progress
accessibility. `labels`, `showLabels`, and `captionOverride` provide captions.

## Pickers

Use `GlasmioPickerView` for one or more wheel columns. Give each
`GlasmioPickerComponent` its localized labels, selected row and accessibility
name. The callback gives the component and row indices. Each enabled wheel owns its
vertical drag and snap, including unused distance and velocity at either end. This also
applies to date, time and countdown wheels inside a scrolling page or sheet.
Each wheel rebounds independently at its bounds. Set the optional unitLabel on a
component to keep one unit beside the selected value while its numeric rows move.
The selection capsule stays centered across all columns. Countdown uses localized
hour and minute units with bounded rows and a configurable minute interval.
See the [local UIKit notes](../.local-research/toast-topbar-20261230/README.md#picker-wheels).

`GlasmioDatePicker` uses `LocalDateTime` for date and time and `Duration` for
countdown. The date picker supports `Wheels`, `Compact`, and `Inline` presentations,
with localized labels and optional date bounds. Set `minuteInterval` to a divisor
of 60. Use `GlasmioCalendarView` for a standalone calendar. Pass `selectedDates` to mark multiple days and toggle the tapped day in `onDateChange`. Set `visibleMonth` and `onVisibleMonthChange` together to control browsing. The optional `decoration` slot draws below each day.
[Apple's picker guide](https://developer.apple.com/design/human-interface-guidelines/pickers)

## Page, progress, and unavailable content

`GlasmioPageControl` reports zero-based page indices. Bind its current page and
callback to a Compose pager. Pass `pageOffset = pager.currentPageOffsetFraction` to blend the adjacent indicator colors. Use `allowsContinuousInteraction` to control scrubbing
and `hidesForSinglePage` to hide a lone indicator. The default tints follow the
theme. Set both indicator tints when placing the control over a photo.
[UIPageControl](https://developer.apple.com/documentation/uikit/uipagecontrol)

`GlasmioProgressView` takes a fraction from 0 to 1. Use `GlasmioProgressIndicator`
while the total amount of work is unknown.
[UIProgressView](https://developer.apple.com/documentation/uikit/uiprogressview)

```kotlin
GlasmioContentUnavailableView(
    GlasmioContentUnavailableConfiguration.search(
        text = "No Results",
        secondaryText = "Try another search.",
    ),
)
```

Use the `empty`, `loading`, and `search` configurations with localized strings.
The empty and search configurations can carry an image and up to two actions.
[UIContentUnavailableConfiguration](https://developer.apple.com/documentation/uikit/uicontentunavailableconfiguration-swift.struct)

`GlasmioTabItem`, `GlasmioHeaderAction`, and `GlasmioSidebarRow` accept a
`GlasmioBarButtonItemBadge`. Use `indicatorBadge`, `badgeWithCount`, or
`badgeWithString`, and supply a localized accessibility description where a
dot or bare count needs context. Attach a badge to a custom icon with `GlasmioBadgedBox`.
[UIBarButtonItemBadge](https://developer.apple.com/documentation/uikit/uibarbuttonitembadge)

For a device capability that supports only three positions, opt in with `discrete = true`, or
`adaptiveDiscrete = true` on the grouped overload. Interaction selects `0f` below `.31f`, `1f`
above `.7f`, and `.5f` between those bounds; repeated movement in one position emits no duplicate
preview. The thumb uses the native value spring. Incoming reports remain unchanged, so a reported
`0.4f` still displays 40% until the user interacts. The default remains continuous.

The grouped `GlasmioSegmentedControl` overload expands its confirmed `adaptiveItem` to three
ordinary cell widths within the same capsule. Main-item and adaptive-value callbacks remain
separate. A drag starting in the expanded group can move the lens beyond an end detent
toward a visible neighbor. The value stays within 0–1. When the lens center travels half a
cell beyond the detent, the control requests the adjacent visible mode once and ends
strength updates for that gesture. Standalone sliders and sides without a neighbor stop at
the detent. Collapsed ordinary cells are tap targets. `hiddenItems`
controls capabilities independently of expansion. Its `showLabels` captions follow the animated
cell widths; a nonblank `captionOverride` replaces the caption row at the same 5 dp gap.

```kotlin
GlasmioSegmentedControl(
    items = modes,
    selected = confirmedMode,
    onSelected = ::requestMode,
    adaptiveItem = adaptiveMode,
    adaptiveValue = confirmedStrength,
    onAdaptiveValueChange = ::requestStrength,
    modifier = Modifier.fillMaxWidth(),
    deferSelection = true,
    showLabels = true,
)
```

Expansion, hidden-item layout, value motion, and drag scale use the recovered native spring
response/damping pairs. The adaptive thumb uses the existing Clear material, a separate white
resting fill, and one sharp foreground glyph. Its recording source contains the track and
stationary content. Ordinary modes retain a separate semantic-background matched pill. Interactive motion
preserves velocity with the native response and damping; SwiftUI's nonzero transaction blend
duration is not emulated.

## Text editing

Wrap each window's content in `GlasmioTextSelectionHost` to use the compact Edit Menu and its expanded actions panel. The host forwards Foundation's actual clipboard and selection callbacks. `additionalItems` accepts application-owned editing actions and cascading submenus. `GlasmioAlertDialog` installs its own window-local host when the activity uses one.

```kotlin
@Composable
fun EditingScreen() = ExampleHost {
    var value by remember { mutableStateOf(TextFieldValue("Hello World")) }
    GlasmioTextSelectionHost {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(24.dp)) {
            GlasmioEditableText(
                value, { value = it }, Modifier.fillMaxSize(),
                singleLine = false,
            )
        }
    }
}
```

`GlasmioEditableText`, text fields, search fields and Alert fields use the Clear magnifier and 16 dp selection lollipops. The lens follows UIKit's glass caret loupe: `115 × 85 dp` at `1.25×`, centred `75 dp` above the finger, a `0.3` low-pass feeding a `damping 0.7 / 0.2 s` spring, the two opening passes started together, a `0.23 s` dismissal that collapses the sampled content towards `0.125×`, and acceleration-driven body deformation while tracking, as recovered in [the native loupe motion reference](ios-loupe-motion.zh-CN.md). The opening shape is the caret rect, a caret-to-selection swap replays the opening passes, and a selection widget taller than the lens body suppresses the lens. The lens and its sample stay inside status-bar, navigation-bar and IME insets, a body larger than the viewport is scaled down, and a body that would leave the container on its lift side is hidden instead of flipped. The magnified content opens through a rounded mask with an inset that decreases from half the short side to 2 dp. The host owns status bar visibility. Expanded editing menus stay within the same viewport and scroll when space is limited. Foundation continues to own text input, selection recognition, transformations and IME sessions. Set `singleLine = false` to wrap text and scroll vertically while retaining the same editing chrome. Constrain the editor with a height, `fillMaxSize()`, or `maxLines`; `maxLines` limits the visible lines without truncating the document. Selection handles support cross-line dragging and vertical edge scrolling, and editing menus anchor to the visible selection. The editor owns its scroll container, so avoid wrapping it in another vertical scroller. Apply IME insets at the screen level so the viewport can shrink above the keyboard. Without a host, fields use their normal Foundation behavior.

`GlasmioMagnifier` can also be used independently in a bounded overlay. Pass its source position, the shape it grows out of, and optional viewport bounds in physical pixels relative to that overlay. Its backdrop must exclude the lens itself. `lensSize`, `verticalOffset`, `orientation`, `magnification`, `collapsedMagnification` and `horizontalInset` override the recovered geometry; `motion` replaces every timing constant at once, `tracking` selects the tracking deformation spring, `identity` replays the opening passes when the attached widget changes, and `onDismissed` reports the end of the dismissal spring. `dismissalProgress` closes the lens without ending the caller's gesture; UIKit only writes that progress when `YukonMagnifiersDisabled` is set, so hosts keep it at its `0f` default. `backgroundColor` fills sampling beyond the source window near its edges. The lens uses Glasmio's [owned material renderer](native-materials.md) with Clear edges and shadows, a local zero-frost override, preserved source colors and explicit 8/24 dp refraction overrides. Those retained optical values originated in the AndroidLiquidGlass adaptation; they are separate from the default native-calibrated Clear profile. `GlassSurface.frostRadius` and `preserveBackdropColors` affect only the specified surface. A lens with its own placement can reuse only the follower through `rememberGlasmioLoupeFollow`, which needs the same `GlasmioLoupeMotion`.

## Lists, insets, and preferences

Glasmio scaffolds apply horizontal hardware-safe spacing only to page content. With the
sidebar closed, both sides use `max(left, right)`, including floating search results and
the content padding and edge-to-edge expansion of horizontal scrollers. An expanded
sidebar replaces the hardware-safe margin on its facing side; the outer side keeps that
margin. During sidebar animation, each side reserves the larger of the sidebar's occupied
width and the hardware-safe margin. Page toolbars, navigation bars and floating search
chrome do not add horizontal hardware-safe spacing. Sidebar content keeps its independent
physical-side insets; its occupied width is never mirrored.

`LocalGlasmioHorizontalSafeAreaEnabled` defaults to `true`. Provide `false` around an app
or screen to omit horizontal hardware-safe spacing from page content, sidebars, sheets and
editing overlays. Horizontal scrollers stop adding hardware-safe padding or expanding
through it, while adaptive sidebar space remains reserved. Vertical system-bar and IME
insets are unchanged. Sheet surfaces retain their full width; the setting only changes
their foreground spacing. Outside scaffolds, `WindowInsets.glasmioSafeDrawing` follows
the same switch while retaining independent left and right values. Override the local
with `true` around any surface that must always retain its existing safe-area behavior.

`GlasmioPinnedListPage` owns a collapsing large title and its fixed toolbar. Its content uses `LazyListScope`, so item keys and lazy content remain under application control. The page owns its top inset; `bottomPadding` can include the space occupied by an application bottom bar.

Both `GlasmioListPage` and `GlasmioPinnedListPage` display a draggable indicator while scrolling. Drag its thumb to move through a long list. For a custom vertical list, grid or column, pass its state to `GlasmioPageBody(scrollBarState = state, …)` or `GlasmioPinnedPage(scrollBarState = state, …)`. For a standalone scrollable, overlay `GlasmioVerticalScrollBar(state, Modifier.align(Alignment.CenterEnd))` in its bounding `Box`. Use `trackPadding` to clear fixed bars and `reverseScrolling = true` for a reversed `ScrollState`. Lazy lists and grids supply their own direction.

Set `showScrollBar = false` on `GlasmioPinnedListPage` or on a `GlasmioPageBody` or `GlasmioPinnedPage` bound to `scrollBarState` to hide the indicator. A nested `GlasmioListPage` sharing that state follows the page's setting. Scrolling and title collapse continue to work.

`GlasmioListPage` and `GlasmioPinnedListPage` advance the Android fling curve on the first frame after release. For a custom `LazyColumn` or `LazyVerticalGrid` inside `GlasmioPageBody`, `GlasmioPinnedPage` or `GlasmioOverscrollHost`, pass `flingBehavior = rememberGlasmioFlingBehavior()` inside the content lambda to use the same timing. Keep the existing `flingBehavior` on lists that snap to items.

The default large title occupies the first list or grid item. When its measured height scrolls out, the background and inline title start together. The inline title rises from 15 dp below its resting position and clears 4 dp of blur. Faster scrolling shortens the spring response. Explicit collapse breakpoints remain available.

With `showsLargeTitle = false`, the inline title stays visible by default. Set `showTitleAtScrollEdge = false` to reveal it only when content overlaps the bar. The background appears over 250 ms and disappears over 350 ms in all three modes. Upward rebound counts toward the same threshold.

```kotlin
@Composable
fun PreferencesScreen() = ExampleHost {
    var notifications by remember { mutableStateOf(true) }
    var displayName by remember { mutableStateOf("Guest") }

    GlasmioPinnedListPage(
        title = "Preferences",
        verticalArrangement = Arrangement.spacedBy(IosCardGroupSpacing),
    ) {
        item {
            GlasmioPreferenceGroupTitle("General")
            GlasmioGroupedList {
                GlasmioSwitchPreference(
                    title = { Text("Notifications") },
                    checked = notifications,
                    onCheckedChange = { notifications = it },
                    switchContentDescription = "Notifications",
                )
                GlasmioEditTextPreference(
                    title = { Text("Display name") },
                    value = displayName,
                    onValueChange = { displayName = it },
                    isInputValid = { it.isNotBlank() },
                )
            }
        }
    }
}
```

`GlasmioCardTitle` is the shared label for card section titles and preference group titles. It uses body typography at weight 590 and the theme's secondary content color, with 8 dp above and 6 dp below the text. `GlasmioGroupedTableFooter` uses small body typography and sits 8 dp below its card. Both use a 20 dp inset that aligns with iconless framed rows, or 36 dp from a page edge with the standard page inset. The unchecked switch track uses `#C5C5C7` in light mode and `#59595E` in dark mode.

Framed and unframed option rows start 20 dp from the row edge, with a 16 dp gap between a leading icon and its label. Trailing details, accessories and disclosure indicators are spaced 12 dp apart. Trailing SF Symbol slots and the 8 dp disclosure slot end 22 dp from the row edge. Trailing text and the end of separators sit at 20 dp; switches, steppers and value pills sit at 18 dp. Custom trailing icons should apply their own 2 dp end inset.

Use the `GlasmioListRow` overload with `adjustment` for a control below the row title and optional subtitle. It keeps the icon centered on the labels, gives the adjustment 20 dp on each side, and keeps 12 dp above the labels and below the control.

Use `IosCardGroupSpacing` (20 dp) between card groups in page layouts. Keep a card and its footer in the same group. When a footer is present, the gap to the next group starts at the bottom of that footer.

`GlasmioSwitchPreference` defaults to switch-only interaction. Set
`rowClickable = true` to enable whole-row toggling and press feedback.
Use `switchContentDescription` to label the switch for accessibility.

For independently measured bars, use `GlasmioScaffold` and pass its `PaddingValues` to `GlasmioListPage(contentPadding = padding)`. The list applies and consumes that padding once. For a custom list or grid, use `val header = rememberGlasmioTitleTransitionState(state, GlasmioTitleMode.Large)`. Pass `topBarBlurProgressProvider = header` and `collapseProgressProvider = { header.title.value }` to `GlasmioPinnedPage`. Use `GlasmioTitleMode.OnScroll` or `GlasmioTitleMode.Fixed` for a compact bar without an insert.

Wrap a vertically scrollable child in `GlasmioPullToRefreshBox`. Set `isRefreshing` to true in `onRefresh` when accepting a pull, then reset it when the work completes. The control reveals the bold `progress.indicator` glyph from the host symbol font and rotates it while the request is active. With a fixed toolbar, pass its top content inset as `indicatorPadding` and apply the page content padding to the scrollable child as usual.

Use `GlasmioProgressIndicator` for standalone loading states. It starts in the same eight-step rotation and accepts a custom size and color.

The sample's Lists page demonstrates the pull gesture in a lazy list and an adaptive grid. The pull gesture and toolbar button share the same refresh callback. `Modifier.pullToRefreshRebound` is available for callers that provide their own refresh indicator and want the body to return immediately after release.

Preferences present values and report edits. The host chooses DataStore, database, network, or in-memory storage. Disable a row's content without dimming its separator. Set `showTopSeparator = false` on the first preference row in a group.

Wrap the row in `GlasmioListSwipeActions` and pass `leadingSwipeActions`,
`trailingSwipeActions`, or both. The sides follow the layout direction. In each
`GlasmioSwipeActionsConfiguration`, the first action sits at the outer edge and runs
when the user swipes all the way across. Set `performsFirstActionWithFullSwipe = false`
to require a tap. Give icon-only actions a localized `contentDescription`.
Pass the same `rememberGlasmioSwipeActionsState()` to rows across groups to let
opening one row close the previous row.

```kotlin
GlasmioListSwipeActions(
    leadingSwipeActions = GlasmioSwipeActionsConfiguration(
        listOf(GlasmioContextualAction(title = "Flag", systemName = "flag.fill", handler = onFlag)),
        performsFirstActionWithFullSwipe = false,
    ),
    trailingSwipeActions = GlasmioSwipeActionsConfiguration(
        listOf(
            GlasmioContextualAction(
                style = GlasmioContextualActionStyle.Destructive,
                systemName = "trash",
                contentDescription = "Delete",
                handler = onDelete,
            ),
        ),
    ),
) {
    GlasmioListRow("Receipt")
}
```

The slot-based swipe-action overload accepts `SymbolOnly`, `SymbolAndLabel`, and
`SymbolAndLabelTall`. Reorderable groups keep separators attached to fixed list slots
while the grabbed row moves.
[iPhone 13 mini measurements](../.local-research/ios/native-slider-swipe/FINDINGS.md#uitableview-swipe-actions)

## Menus

The menu owns its popup lifecycle while the application owns `expanded`. Render actions through `GlasmioMenuItem` and invoke the supplied `close` callback after choosing an action. Nested actions can use `GlasmioCascadingMenuItem.children`. Tap or long-press the submenu trigger to open it, and tap or long-press its heading to collapse it.

`GlasmioCascadingMenu.itemHeight` and `separatorHeight` select row and section geometry. The defaults are 44 dp per row and 20 dp per separator. The Edit Menu uses Apple's 40/21 dp variant, with 60 dp for the explicit two-line Paste and Match Style row. `viewportBounds` constrains expanded menus in window pixels; their contents scroll when that viewport is shorter than the menu.

Pop-up Buttons and Cascading Menus use the native source-preview morph by default.
Inline Pop-up labels inherit the host's body typography, including font family,
size, weight and letter spacing, with a 6 dp gap before the chevrons and a 44 dp interaction height.
Standalone sources transfer their own foreground; toolbar sources retain the complete
button group. For an external anchor, pass a `GlasmioMenuAnchorState` attached through
`Modifier.glasmioMenuAnchor` to preserve its foreground throughout dismissal.
`morphFromAnchor = false` selects the separate compact-menu transition. See
[the native motion reference](dropdown-motion.md) for the branch and spring sources.

```kotlin
@Composable
fun MenuScreen() = ExampleHost {
    var expanded by remember { mutableStateOf(false) }
    var favorite by remember { mutableStateOf(false) }

    Box(Modifier.safeDrawingPadding().padding(24.dp)) {
        GlasmioMenu(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            itemCount = 2,
            anchor = { open ->
                GlasmioIconButton(onClick = open) { SfIcon("ellipsis", "Actions") }
            },
        ) { backdrop, close ->
            GlasmioMenuItem("Favorite", { favorite = !favorite; close() },
                systemName = "heart", backdrop = backdrop)
            GlasmioMenuItem("Delete", { close() },
                systemName = "trash", destructive = true, backdrop = backdrop)
        }
    }
}
```

## Tooltips and popovers

`GlasmioTooltip` wraps an anchor and shows a brief, noninteractive hint after
pointer hover or touch and hold. The hint can flip below its anchor to stay
within the safe area. Touch and hold also works with a stylus.

`GlasmioPopover` takes a caller-owned `visible` value, a dismissal callback,
an anchor, and arbitrary column content. Its rounded pointer and panel share
one outline for the shadow, highlight, and refraction. The panel uses the
Regular glass color response with adaptive contrast and springs from the
pointer tip. It prefers the direction with the most visible area and closes
on outside tap or Back. In windows narrower than
600dp or shorter than 480dp it uses the existing sheet presenter by default.
Pass `adaptToSheet = false` to keep it anchored in compact windows.

Glasmio's contour and material were informed by a native popover probe on an
iPhone 13 mini. The `probe` and `native` notes under
`.local-research/ios/anchored-presentations/` record the geometry, motion, and
material observations. The touch tooltip is specific to Glasmio.

## Toasts

Place one host above the content of a window. A new message replaces the current one and restarts
the timeout, including when the text is identical. The default is three seconds, extended by the
system accessibility timeout. Call `host.dismiss()` to close early.

```kotlin
val host = rememberGlasmioToastHostState()
Box(Modifier.fillMaxSize()) {
    GlasmioButton(onClick = {
        host.show("Saved", "Your changes are ready to share.") {
            SfIcon("checkmark.circle.fill", null, size = 24.dp)
        }
    }) { Text("Save") }
    GlasmioToastHost(host)
}
```

The title alone is sufficient. The host centers the banner 8 dp below the safe top edge with
8 dp side gutters and a 480 dp width limit. Use `GlasmioToast` directly for caller-managed
placement and timing. For a dialog, place the host in that window's overlay.

## Top bar effects

`LocalGlasmioTopBarEffect` selects the background for page headers, sheet headers, and the top
bar of `GlasmioScaffold(edgeBlur = true)`. It leaves title collapse, toolbar actions, body padding,
and bottom bars unchanged. The sample saves this choice under **Settings → Appearance → TopAppBar Progressive Blur**.

```kotlin
CompositionLocalProvider(LocalGlasmioTopBarEffect provides GlasmioTopBarEffect.ProgressiveBlur) {
    AppNavigation()
}
```

The default `GlasmioTopBarEffect.UIKit` uses the floating navigation bar's
thin film treatment. It samples unfaded content and ends at a one-pixel separator at the header
boundary. It uses a height-dependent detail blur and a broader fill, with a uniform detail blur
on Android 12. Both modes respect Reduce Transparency and use the same reveal timing. Explicit progress values still control the background directly.
See the [implementation reference](toast-top-bar.md) for the native inputs and Android mapping.

## Alerts and sheets

`GlasmioAlertButtonSpec` carries the action, role, and enabled state. Keep alerts and sheets in composition and drive their `visible` state so the window and its backdrop remain mounted through dismissal.

`GlasmioBottomSheet` owns its modal window, detents, drag resistance, projected release and scroll handoff. Enable Medium and Large with `skipPartiallyExpanded = false`. Medium defaults to a fraction of the available height. A custom `mediumHeight` excludes the bottom safe area. When the window cannot fit Medium, the sheet uses Large.

Upward scrolling from the leading edge expands the sheet before the list moves. A reversal in that same pan can return from the list to the sheet at the leading edge. A pan that starts inside scrolled content keeps its own rebound. Set `prefersScrollingExpandsWhenScrolledToEdge = false` to allow scrolling at either detent and drag the header to change detents.

Set `showsGrabber = false` to hide the grip and keep the header spacing. Set `dragEnabled = false` to disable manual sheet dragging. An editor that uses `fitContent = true` can also set `expandFittedForKeyboard = true` on its sheet state. The editor then expands to full height as the keyboard appears and returns to the fitted height when the keyboard closes.

The medium background is glass; the large background uses the system background color. Crossing the native full-height threshold retargets a separate background spring. `fitContent = true` presents a short action panel with floating insets. Vertical spacing includes the IME by default and can be overridden through `contentWindowInsets` and `contentNavigationBarInsets`. See the [native sheet reference](ios-sheet-motion.md) for the recovered implementation and device measurements.

The page-sheet layout follows the available window size. In regular height, a wide window presents a centered platter with a shared bottom edge for Medium and Large. A narrower window presents a bottom sheet. Compact-height windows use a full-screen modal by default, or a bottom-attached sheet inside the horizontal safe area with `edgeAttachedInCompactHeight = true`. Medium is unavailable at compact height and resumes when it becomes available again if it was the selected detent.

The floating platter is centered in the window after reserving `max(left, right)` on both
sides. Floating and compact edge-attached platters already sit within the horizontal safe area.
Edge-to-edge layouts reserve `max(left, right)` on both sides of the foreground content
according to `LocalGlasmioHorizontalSafeAreaEnabled`. In full-screen mode this setting
also keeps toolbar controls inside the hardware insets. Backgrounds span the full platter.
The custom player sheet retains its separate layout and motion contract.

Inside a sheet, grouped rows inherit UIKit's material context. At the Medium detent, dark rows use backplate vibrancy and light rows use a translucent fill. Large rows use opaque semantic colors. Labels and separators follow their own native color roles. With `topBar`, the host keeps the grouped-table canvas separate from fading content. Use `contentBackground` for custom backgrounds, rather than painting a background on the foreground scroll container. Without `topBar`, apply `GlasmioTheme.colors.groupedBackground` to the table container as before. The sheet's own backing, the table canvas and its cells are separate layers.

Sheet body and `windowOverlay` controls sample their local background. Cards and grouped rows add their own painted layer over the sheet backdrop, which includes `contentBackground`. The same local sampling rule applies on regular pages. Use `Modifier.glasmioControlBackground` for a custom color or brush that should participate in this composition. Lifted lenses draw above the toolbar, outline, and window overlay.

At the light glass detent, the sheet canvas uses `#E2E2E7` and cards use `#FFFFFF`, both at 55% opacity. At the expanded detent, the light canvas uses opaque `#F5F5F4` and cards use opaque white. In dark mode the content background uses `#1C1C1E` and expanded cards use `#272729`. The sheet body puts 20 dp between adjacent direct children that are cards or framed grouped lists. `GlasmioSheetCardGroups` and `GlasmioSheetCardList` provide the same spacing for stacks and scrollable lists inside the body. The sheet content padding controls the outer edges.

Put `GlasmioSheetTopToolbar` in the modal's `topBar` slot for a pinned header.
Only the body is recorded into the header's backdrop, excluding the toolbar and grabber.
`GlasmioSheetToolbarButton` and `GlasmioSheetButton` use the native navigation platter's
interactive Regular glass material over that body-only source. Action groups retain their
shared glass field while sheet content scrolls behind them.
The header follows the same [top bar effect](#top-bar-effects) as a page.
Reduce Transparency uses a solid canvas color. With this slot, content draws
behind the handle, header and system navigation bar. Read `LocalGlasmioSheetContentPadding`:
apply its top value to the list's **content padding**, and its bottom value inside the footer's
background. Padding the whole list would prevent rows from scrolling beneath the header.
Without `topBar`, the existing automatic handle/navigation insets remain unchanged.
Sheets avoid the keyboard by default. Pass `avoidKeyboard = false` to let it cover the content.
Closing the keyboard returns an automatically expanded sheet to medium. A manually expanded sheet stays at large.
Header material starts clear by default. Supply the actual scroll edge through
`topBarBlurProgress = rememberGlasmioHeaderScrollEdge(listState)`; compact titles
do not imply an already visible blur. The same scroll-edge default applies to page
and shared navigation headers.

The scroll-edge effect and the title belong to each page. `GlasmioNavigationScaffold` keeps
only the toolbar buttons shared; it does not draw a shared title or a combined blur over
multiple navigation entries. Put `GlasmioPageTitle(entryKey)` after the page body inside
each navigation entry's root Box, outside its content mask and blur recording. Use the
actual entry key, including repeated instances of the same destination. The title follows
the page's transition and its own collapse state. It reserves space from that entry's
measured left/right button widths, so changing or merging shared actions cannot cover it.

```kotlin
NavEntry(key = entryKey, contentKey = entryKey) {
    Box(Modifier.fillMaxSize()) {
        GlasmioPageBody(padding, topBarBlurProgress = scrollEdge) { contentPadding ->
            PageContent(contentPadding)
        }
        GlasmioPageTitle(entryKey)
    }
}
```

Pass the page's edge value to `GlasmioPageBody(topBarBlurProgress = edge)` inside each
entry. Each body records its own background and foreground. Its scroll-edge effect
follows the page during push, pop, tab changes and predictive Back. `GlasmioPinnedPage`
uses the same page-owned implementation; its standalone toolbar is already inside the page.
Glass controls keep their existing independent
backdrop source; the header's recording excludes its own foreground.

The optional progressive blur preserves the sampled colors and the full spatially variable radius profile.
The foreground opacity mask retains alpha 1 at the Reduce Transparency header block's
bottom. Its alpha 0.25 endpoint starts at the toolbar's top, below the status bar on a
page or below the grabber in a sheet. It rises linearly between those endpoints and
stays at 0.25 above the toolbar. The blur's separate 34dp
extension remains unchanged. Scroll progress blends this content fade in
from a fully visible foreground. Background color, brush and the `GlasmioPageBody.background`
slot stay outside the mask, so wallpaper and page canvas remain intact. Place wallpaper
in that background slot, rather than inside the scrollable foreground.
The two Gaussian passes sample this already-masked result. Their output has no second
spatial opacity mask, which would mix sharp detail back in and weaken the original blur.
No dim or tint color is added.
Reduce Transparency still uses a solid canvas that follows the same scroll reveal.

When migrating an explicit `sheetState`, replace `rememberModalBottomSheetState` with `rememberGlasmioSheetState` and Material3 `SheetValue` with `GlasmioSheetValue`. The new state's `show`, `hide`, `expand` and `partialExpand` are suspending commands. The separate `GlasmioBottomSheetState` in Scaffold retains its custom player/miniplayer contract.

Alerts enter from 1.2× scale using UIKit's 404 ms critical spring and dismiss with a fade.
The panel and dimming view share the timing; reopening during dismissal retains the current
presentation. See the [native motion reference](alert-motion.md) for the recovered parameters.

```kotlin
@Composable
fun ModalScreen() = ExampleHost {
    var alert by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    val detailsList = rememberLazyListState()

    Column(Modifier.safeDrawingPadding().padding(24.dp)) {
        GlasmioButton(onClick = { alert = true }) { Text("Show alert") }
        Spacer(Modifier.height(16.dp))
        GlasmioButton(onClick = { sheet = true }) { Text("Show sheet") }
    }
    GlasmioAlertDialog(
        visible = alert,
        title = "Save changes?",
        onDismissRequest = { alert = false },
        buttons = listOf(
            GlasmioAlertButtonSpec("Cancel", { alert = false }, role = GlasmioAlertButtonRole.Cancel),
            GlasmioAlertButtonSpec("Save", { alert = false }),
        ),
    )
    GlasmioBottomSheet(
        visible = sheet,
        skipPartiallyExpanded = false,
        onDismissRequest = { sheet = false },
        topBar = { GlasmioSheetTopToolbar(title = "Details") },
        topBarBlurProgress = rememberGlasmioHeaderScrollEdge(detailsList),
    ) {
        val safePadding = LocalGlasmioSheetContentPadding.current
        GlasmioSheetCardList(
            Modifier.fillMaxWidth().weight(1f),
            state = detailsList,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp,
                top = safePadding.calculateTopPadding() + 8.dp,
                bottom = safePadding.calculateBottomPadding() + 16.dp),
        ) {
            item {
                GlasmioGroupedList {
                    GlasmioListRow("Notifications", showTopSeparator = false)
                    GlasmioListRow("Privacy", subtitle = "Details")
                }
            }
        }
    }
}
```

`GlasmioActionSheet` is a surface/content primitive. Place it in a modal container when dismissal and window behavior are needed. `GlasmioColorPicker` already manages its sheet presentation and accepts localized `GlasmioColorPickerLabels`.

## Navigation and reorderable content

`GlasmioNavDisplay` uses iOS spring push/pop, parallax, dimming and shadows by
default. `swipeBackEnabled` allows a pushed page to return from a horizontal drag
anywhere in the content: rightward in LTR and leftward in RTL. Root and tab
transitions do not pop this way. Child controls retain their gestures; mark
application-owned pagers, charts or embedded views with
`Modifier.swipeBackExcluded()` from `glasmio-core` when they need the full region.
The host continues to own the back stack and `onBack`. Custom transition
metadata remains supported. See the [native navigation reference](ios-navigation-motion.md).

`GlasmioFloatingSearch` combines the floating input toolbar, results overlay, keyboard
insets and focus cleanup. The host owns its route, query and results; its navigation
handles Back by default so the first Back can dismiss the IME. Set `handleBack = true`
when no navigation host owns dismissal. Use
`GlasmioFloatingSearchButton` beside the navigation bar with the same compact progress.

`GlasmioNavigationBar` takes caller-owned `GlasmioTabItem<T>` keys, selection, compact progress, and an expand callback. It does not define destinations or install a navigation runtime. The compact progress is a stable `State<Float>` with expanded and compact targets at `0f` and `1f`; retain the spring's overshoot for material geometry.

`compactItem` can replace the compact expansion target when a separate auxiliary item owns the current route. The replacement keeps the expand action and is not marked selected; it does not change the caller's route.

`GlasmioNavigationBarWithTrailingItem` shares that contract and adds one caller-owned `trailingItem`. With `detachTrailingItem = true`, it occupies a separate icon-only capsule; with `false`, its expanded form is a normal item with its icon and label in the main capsule. Compact mode gives the trailing role its own icon-only button in either configuration. The main and trailing geometries use the same compact progress and spring, preserving the supplied key and `onSelected` callback through retargeting. The wrapper owns their `BottomNavigationContact`; supply outer padding and window insets on its modifier.

Both bottom bar functions accept an `iconOverrides` map keyed by
`GlasmioTabItem.key` (with `style` defaulting to `GlasmioNavigationBarStyle.Portrait`).
Only the listed items replace their icon; other items still render their SF Symbol.
The bar continues to own badges, accessibility, and selection. Use
`GlasmioIconProvider` instead if you only need to map a symbol name to a fallback
vector throughout a subtree.

```kotlin
// Pass this map as iconOverrides; homeVector is the app's ImageVector.
val iconOverrides = mapOf<String, GlasmioNavigationIcon>(
    "home" to { modifier, size, tint ->
        Icon(homeVector, contentDescription = null, modifier = modifier.size(size), tint = tint)
    },
)
```

Apply the given modifier to the icon root and honor the supplied `size`. Use the
given tint for monochrome vectors; full-color artwork can keep its own colors.
Keep the renderer non-interactive: the bar handles taps, and may compose the same
artwork in its glass sampling layer.

`GlasmioNavigationBarStyle.Horizontal` uses the same 44 dp capsule height as
`GlasmioTabBar`. The icon and label sit side by side at the cascading menu's
header sizes: a 20 dp icon and `IosTypography.footnote` (13 sp at default type
size) at weight 400. Each selection capsule matches its tab width, with 8 dp
before the icon, 6 dp between icon and label, and 12 dp after the label. The joined
bar is content-sized and centered.
When the auxiliary item separates, the main and auxiliary capsules sit at the
logical start and end of the available width, with RTL mirroring their positions.

`onItemBoundsChanged` reports the visible item's measured bounds in window pixels in either presentation. A host can pass a search item's rectangle to `GlasmioFloatingSearch(sourceBoundsInWindow = ...)` so its opening capsule starts at that actual item. The source is frozen for the open/close cycle, while routes, selection and the search query remain caller-owned.

The bottom search field and its close button share a glass contact surface by default.
Pass `glassFusion = false` to `GlasmioFloatingSearch` or a standalone `GlasmioSearchToolbar` for separate glass surfaces.

`rememberGlasmioNavigationScrollState(listState)` supplies a non-consuming `nestedScrollConnection`,
`compactProgress`, `scrollHintProgress`, and `expand()`. Attach the connection above the active list
and pass the compact state and expand callback to the bar. User scrolling first drives an independent
five-percent hint; 64 dp of forward movement changes the compact target when the list has at least
96 dp of scroll range. An interior reverse scroll keeps the compact bar; crossing the actual top
boundary reveals it. At the bottom of a scrollable list, each fresh upward pull toggles the bar once.
A partial gesture resets only the hint. Changing the bound list preserves the compact
target and cancels the old gesture, while `enabled = false` prevents secondary pages from driving it.

Apply `Modifier.glasmioNavigationScrollHint(state.scrollHintProgress)` once to the common bottom
navigation root. Its layer includes the detached item, foreground glyphs, and bottom window-inset
allocation. Put application margins outside the modifier and `navigationBarsPadding()` after it;
scaling each capsule separately would move their centers differently from UIKit's shared wrapper.

The default range comes from Compose's official lazy scroll indicator, which estimates unmeasured
rows. Supply `scrollableRangePx` when the host knows the exact extent. The target uses the recovered
`.8 / .3 s` spring; tracking, decelerating and resetting hints use `.8 / .1 s`, `.8 / .5 s` and
`.8 / .3 s`. Android's motion-duration setting remains active. Compose retargeting preserves velocity;
AnimationKit's conditional projection, smoothing and impulse integrator are a separate adapter
boundary. The [local native scroll reference](../.local-research/ios/control-lenses/ida/nav-compact/native-scroll-contract.md)
records the UIKit caller and iPhone geometry.

`GlasmioReorderableGroup` reports the complete reordered list through `onReorder`. Its grabber owns the drag target, leaving the rest of the row available for vertical scrolling. Supply localized drag, move-up, and move-down labels for accessibility actions.

The [sample source](../sample/src/main/java/io/github/neoruaa/glasmio/sample/MainActivity.kt) contains complete navigation, color-picker, reorder, toolbar, and menu examples.

## Text Styles and Dynamic Type

`GlasmioTheme.textStyles` exposes all eleven Apple semantic roles. Indexed access
adds the exact emphasis and italic variants available for each role:

```kotlin
Text("Body", style = GlasmioTheme.textStyles.body)
Text("Emphasis", style = GlasmioTheme.textStyles[IosTextStyle.Body, IosTextVariant.Emphasized])
```

The default Large presets follow Android font scaling. Pass
`dynamicTypeSize = IosDynamicTypeSize.AX1` to `GlasmioTheme` to select an explicit
Apple category, or use `rememberGlasmioTextStyles` for a local preview. Explicit
categories account for the host density once, without scaling the selected category
a second time. See [the source metrics](design/typography.md) for all twelve sizes.
