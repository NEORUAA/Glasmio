# Toast and top bar implementation notes

The references are iPhone18,3 firmware 24B156 and macOS 26C62 iOSSupport.
[Local static evidence](../.local-research/toast-topbar-20261230/README.md)
includes the UIKitCore identities, paired method addresses, and branch conditions.

## Toast

The layout follows UIKitCore's private `_UIBannerContainerView` and `_UIBannerView`.
The banner is centered with 8 pt side gutters, up to 480 pt wide, and starts 8 pt below
the status area. It has 13 pt continuous corners and a black shadow with 10 pt radius,
5 pt vertical offset and 20% opacity. The title and body use emphasized subheadline
and footnote. The title baseline starts at 28 pt, the body follows at 20 pt, and the
last baseline clears the bottom by 16 pt. Larger fonts can increase these distances.

The minimum-safe-area branch moves from above the window with a critically damped
0.5 s response and a scale of 0.8 to 1. Separate 0.5 s tracks raise opacity and
reduce Gaussian radius from 30 to zero. Glasmio uses Android safe insets, semantic
surface colors and a bounded animated blur. Replacement, accessibility timeout and
the two-line title and three-line body limits are host decisions.

## Top bar

`ScrollEdgeEffectView.v8` can select `thinFilm(floating)` for a bar with floating
elements. Glasmio maps its toolbar controls to that branch. The system area on a
page and the grabber on a sheet count toward the film height but do not increase
the toolbar height used for interpolation.

| Input | Floating bar mapping |
| --- | --- |
| Detail radius | Interpolate 2 to 2.5 dp as the toolbar grows from 54 to 98 dp, clamping at both ends |
| Detail mask | Full until the last 64 dp or the start of the toolbar, whichever comes later, then ease in and out to 40% |
| Blur fill | 16 dp from the same unfaded source |
| Lighten / darken / normal | 60% / 40% / 25% in light mode, 40% / 60% / 0% in dark mode |
| Color | Saturation 1.25, brightness adjustment 0.03 |
| Separator | 1 physical pixel, 10% black in light mode or white in dark mode |

The floating path supplies a two-channel mask to the variable blur filter. The red channel
uses the system ease-in-out timing curve. The green channel stays at one. On Android 13+
Glasmio maps the two radii to levels in one half-resolution mip pyramid. It averages four
samples for detail and two for fill, combines the component minima and maxima with the
specified weights, then applies the normal mix. The keyline clips the result without a tail.
The caller controls scroll reveal. Android 12 retains the uniform blur fallback.

The [paired CPU traces and local Metal analysis](../.local-research/toast-topbar-20261230/README.md#variable-blur-consumer)
cover the floating style and the non-cubic sampling branch. The downsample profile,
color adjustment and scroll reveal are Android adaptations. Other native styles and
runtime sampling choices can differ.

## Scroll-edge visibility

The [visibility traces](../.local-research/toast-topbar-20261230/README.md#scroll-edge-visibility)
show separate alpha targets and no-bounce spring durations. The Android helpers use a
critically damped curve normalized to 250 ms on entry and 350 ms on exit. The trigger follows positive overlap at the header edge,
including upward translation during rebound.
The sheet demo supplies its 8 dp clearance and keeps its title visible.

## Title modes

The [Swift provider and title specification](../.local-research/toast-topbar-20261230/README.md#swift-title-transitions)
separate large-title layout from scroll-edge visibility. Glasmio uses the first measured
list or grid item as the large insert. At zero remaining height the background and
inline title change targets together. The background retains its own reveal curve.
The inline title rises 15 dp and clears a 4 dp blur. Its hidden scale is 92%.
The large title retains 96% scale and 6 dp blur when hidden.

Glasmio maps the two native spring parameters to entry (700 ms) and exit (450 ms).
At 2000 dp/s the duration parameter halves and bounce reaches 0.4. These describe
spring response, not wall-clock completion. The direction mapping and shared trigger
are Android adaptations. Without a large insert, the inline title can remain fixed or
use a 200 ms transition at the content edge. Explicit collapse breakpoints override
the automatic large-title geometry.
