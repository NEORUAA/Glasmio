# Changelog

## 0.1.8

### Navigation and scrolling

- Use UIKit-style scroll edges by default on pages and sheets. Keep progressive blur available in Appearance settings.
- Support per-item bottom bar icons and stabilize retained tabs and sidebar placement during back navigation.
- Add search scopes and removable tokens. Keep search results above the keyboard.

### Menus, sheets, and controls

- Refine pop-up anchor transitions, cascading submenu motion and sheet detents. Release touch input when dismissal begins.
- Add toast banners, an activity indicator, a button loading state and a list section index.
- Support unbounded editable text with parent scrolling during selection. Keep wheel gestures and rebound local to the picker.
- Improve adaptive slider handoff, tick placement, switches, segmented controls, date selection, page controls and color magnification.

### Liquid Glass and distribution

- Add single-pass fused control glass, static backdrop caching and reusable highlight and artwork rendering. Preserve live backdrop updates.
- Fuse separated header groups, reuse popover backdrop levels, stabilize HDR highlights and skip idle slider captures.
- Add a workflow to mirror signed Maven Central bundles to GitHub Packages.

**[Full Changelog](https://github.com/NEORUAA/Glasmio/compare/v0.1.7...v0.1.8)**

## 0.1.7

### Navigation and scrolling

- Add a Back history menu that opens on long press. Add the Horizontal bottom bar for short landscape windows with system-bar and hardware-inset handling.
- Refine bottom-bar compaction, end-pull behavior, sidebar alignment, and gesture cancellation when a retained tab is hidden. Add an Always Expand Navigation Bar setting to the Demo.
- Let hosts hide scrollbars and improve fling continuity through release, nested scroll, and the page edge.
- Refine floating search and add optional glass fusion. Add dot, count, and text badges to header actions, tab bars, and sidebar rows.

### Menus, sheets, lists, and controls

- Refine cascading-menu transitions, press-and-drag selection, checkmark alignment, and animated symbol weight. Add an inline menu switch.
- Improve sheet and content drag handoff, independent scroll rebound, and keyboard-driven detent changes.
- Unify grouped-card and preference spacing and accessories. Add the list-row adjustment slot and configurable whole-row switch interaction.
- Add leading and trailing swipe configurations with separate buttons, destructive actions, and optional full-swipe activation.
- Add slider ticks, detents, selectable ranges, endpoint stretch, and a thumbless style. Use the shared slider in the Demo's Liquid Glass settings.
- Refine segmented-control lens motion and color-picker layout and opacity controls.
- Add page controls, determinate progress, multi-column wheels, date and time pickers, calendars, and empty, loading, and search-unavailable views.
- Fix Tapback contour rendering when a lobe shrinks to empty bounds or a path union fails.

### Liquid Glass and rendering

- Add optional toolbar contact fusion and refine merged press highlights, navigation-lens bounds, and SF Symbol ink alignment.
- Sample local card, list, and sheet backgrounds for control lenses and magnifiers. Synchronize sheet material transitions and inherit the host color mode and HDR headroom where supported.
- Reduce animation-state reads and layout allocations. Reuse optical programs, mip textures, and luminance samples. Split menu morph stages and retain rasterized cross-window sheet backdrops.

### Build and distribution

- Preserve the signed Demo's SF Pro fonts and slim SFCompose selection. The Maven icons AAR ships the full public catalog.
- Rebuild precompiled callers of `GlasmioFloatingSearch` and `GlasmioSearchToolbar`. Both APIs now accept an optional `glassFusion` parameter.

**[Full Changelog](https://github.com/NEORUAA/Glasmio/compare/v0.1.6...v0.1.7)**

## 0.1.6

- Keep the navigation lens inside its contour and refresh its backdrop when lens effects change at fixed bounds.
- Build Demo artifacts on branch and tag pushes and update the rolling prerelease from `main`.

## 0.1.5

- Add draggable vertical scrollbars, progressive blur at both bar edges, and window-level sheet overlays.
- Preserve page stacks across tabs and refine navigation, menu transitions, and control gestures.
- Add cascading-menu checkmarks, custom grouped-row labels, and additional sidebar row slots.
- Render SF Symbols through SFCompose and add a Liquid Glass settings preview with a diffusion control.
- Reduce backdrop work and reuse unchanged blur effects.

## 0.1.4

- Support Android 12 and 12L with simplified glass rendering on API 31 and 32.
- Add glass popovers, tooltips, and pull-to-refresh indicators.
- Add press-and-drag menu selection and animated submenu transitions.
- Refine adaptive navigation, sheet layouts, and safe-area handling.
- Reduce cold rendering cost, redundant backdrop recording, and UI updates.

## 0.1.3

- Reuse compiled glass programs across navigation, menu, and header transitions.
- Reduce detached backdrop work and stabilize adaptive toolbar, sidebar, and floating-search transitions.

## 0.1.2

- Add adaptive top tabs, native sidebar transitions, and fullscreen overlays above adaptive navigation.
- Improve sidebar materials, content sampling, and navigation glass rendering performance.

## 0.1.1

- Reduce active navigation tab rendering work by sharing scene and lens programs.
- Reuse tab programs and build atlas shader sources lazily.

## 0.1.0

Initial Android Compose framework extraction from MeiloX.

- Introduce Core, Glass, UI, Scaffold, Preference, and Icons modules with one-way dependencies.
- Add light/dark themes, host-configurable colors and typography, and continuous rounded shapes across the component system.
- Preserve backdrop sampling, liquid refraction, press highlights, shadows, navigation contact effects, and menu morph rendering.
- Provide buttons, switches, sliders, segmented controls, text/search fields, steppers, cards, lists, toolbars, navigation bars, menus, alerts, sheets, a color picker, and reorderable groups.
- Add collapsing large-title pages, lazy content, overscroll, pull-refresh rebound, insets, and generic anchor-based sheet state.
- Collapse large titles on a scroll breakpoint (56 dp enter, 24 dp exit) instead of mapping the scroll offset, and play the collapse with the navigation spring. `rememberGlasmioGridCollapseProgress` keeps its name but returns the animated breakpoint value; `rememberGlasmioHeaderScrollEdge` exposes the still-continuous top-bar material progress.
- Separate preference presentation from persistence and symbol rendering from application resources.
- Provide one root-level SF symbol font provider, a replaceable icon resolver, and a local debug font option for the sample.
- Add an independent interactive sample and documentation for component use, backdrop hosting, and migration.
- Unify standalone glass under the navigation renderer with Regular Small, Regular Medium, Regular Large, and Clear scene presets from Apple's Materials page.
- Preserve the original calibrated navigation defaults and complete outline, side-shadow, inner-shadow and shadow-lift layers; scene overrides remain opt-in.
- Add Home, Materials, Settings, and About tabs, reusable floating search, collapsing titles, progressive edge blur, root-tab fades, and Miuix detail-page transitions.
- Use solid catalog backgrounds and the original light/dark iOS 27 wallpaper in glass demonstrations.
- Match the reference text metrics, tracking, control label weights, and continuous corners.
- Add eleven semantic text styles, 34 emphasis/italic variants, and all twelve Dynamic Type categories.
- Match tall swipe actions, structural separators, reorder handles, Alert field spacing, and Stepper press clipping.
- Return plain Pop-up menus to their live text source, preserve corner tangents on tall menus, and retain four-sided shadows through opening and dismissal.
- Retain source-material shadows and interpolate backdrop frost and tint when glass menus return to their toolbar or button.
- Add compact and expanded text editing menus, real 16 dp selection handles, and a Clear cursor magnifier adapted from AndroidLiquidGlass, with safe-area placement and spring following.
- Match the caret loupe to UIKit's glass implementation: a 115 × 85 dp capsule at 1.25× lifted 75 dp above the finger, a 0.3 low-pass into a damping 0.7 / 0.2 s spring, a two-pass opening, a 0.23 s dismissal that collapses the sampled content towards 0.125×, acceleration-driven body deformation with UIKit's tanh soft clamp and live-bounds leading-edge drift, and a dormant line-break dismissal hook. `GlasmioMagnifier` exposes the timings as `GlasmioLoupeMotion`, `rememberGlasmioLoupeFollow` reuses the follower for other lenses, and `docs/ios-loupe-motion.zh-CN.md` records the recovered parameters. The follower keeps UIKit's model and presentation centres apart, and the deformation differentiates absolute velocity the way `prefersDirectionlessAcceleration` does, so a drag in either direction flattens the body and only the drift mirrors.
- Configure signed Maven artifacts, sources, API documentation, and automated Central publication.
- Apache-2.0 license with third-party notices included in every published module.

MeiloX remains responsible for music playback, product navigation, application settings, and player-specific rendering.

