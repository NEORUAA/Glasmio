# Native menu motion reference

The [V2 reference](../.local-research/glass-audit-20261230/README.md) pairs the iOS
24B156 firmware with the 26C62 iOSSupport framework. The historical entry points
below refer to the 24A434 simulator. UIKitCore and AnimationKit retain their virtual
addresses. SpringBoard.framework uses image base zero.

| Owning implementation | Entry | Behavior |
| --- | --- | --- |
| SpringBoard `SBMenuBarMainMenuView` | `0x632774` | Obtains the superclass menu style, then sets `shouldMenuOverlapSourcePreview` to false at `0x63281c`. |
| UIKit `_UIContextMenuLiquidMorphPresentationAnimation` | `0x1c54ea49c` | Tests `sourcePreviewMorphsToMenu` at `0x1c54eb090`. The overlap path uses `morph(from:to:through:)`; the separate menu path uses `morph(to:parameters:alongsideAnimations:completion:)` at `0x1c54eb3c4`. |
| UIKit attachment preview | `0x1c54ec21c` | The separate menu path can create a 10 × 10 point preview with radius 5, positioned in the menu attachment coordinate space. |
| UIKit dismissed menu layout | `0x1c54ec6b0` | Outside Reduce Motion, preserves the compact menu bounds and position, sets transform scale to 0.2 and alpha to zero. |
| AnimationKit `LiquidMorphAnimation.morph(to:)` | `0x1de4095d4` | Uses the shared item engine at `0x1de410324`. UIKit passes no kick, disables intermediate shapes, and enables position match-move for dismissal. |
| AnimationKit `MorphAnimationSettings.setDefaultValues` | `0x1de43594c` | Sets the regular content spring to damping ratio 0.8 and response 0.3 seconds, then copies it to width, height, position X/Y and transform. |
| AnimationKit content application | `0x1de41fe9c` → `0x1de41a03c` | Runs content morphing and writes alpha at `0x1de41a1b0`; the alpha protocol setter is confirmed by `0x1de432180` using slot `0x60`. |

Response is converted to a unit-mass spring as `stiffness = (2π / response)²`.
Popup lifetime follows physical completion so interrupted dismissal can retain its
current geometry and velocity. The foreground recorder retains the source content
until the return animation finishes.

The SpringBoard menu-bar style is one caller's explicit choice. It does not
establish the default overlap behavior of every UIButton Pop-up Button. Material,
source geometry and the selected animation branch must be checked together.

## Pop-up Button branch

Real taps on a connected iPhone 13 mini running iOS 27.2, build 24B119, were checked
with stock gray and plain UIButton configurations. Both used
`showsMenuAsPrimaryAction` and `changesSelectionAsPrimaryAction`. Both reported
`sourcePreviewMorphsToMenu = true`, no attachment preview, V2 enabled and speed 0.7.
The live settings were eject 0.75/0.5, absorb 0.8/0.7, blur-in 1/0.3 and blur-out
0.8/0.45 (damping ratio/response). These are the existing V2 physical channels.

The closing 0.2 transform and zero alpha belong to the menu parent. Its root list
keeps its resting bounds, identity transform and alpha 1. They must not be applied
again to the list contents. The measured source-preview flag selects the overlap
branch in the analyzed UIKit code; the private Swift overload was not directly
intercepted on the device.

## Shared V2 geometry

The [24B156 and 26C62 comparison](../.local-research/menu-device-validation-20261226/README.md)
covers buttons, row values, Back, grouped toolbar items and Cascading Menu roots.
An explicit `morphFromAnchor = false` uses the separate compact-menu spring.
Submenu navigation retains its own geometry and appearance transitions.

On iOS a control chooses its preferred edge from the preview center in window
coordinates. The layout arbiter then constrains the menu to its content bounds.
For grouped controls, keep the full plate separate from the activating item's
continuing preview. The preview supplies the panel's origin and return point.
The weighted pivot uses 75% of that center and 25% of the larger surface's center.

Area determines which element expands from a scaled square. The smaller element
animates its local bounds and scale separately. On equal areas the departing
element contracts. Both elements retain their current geometry and velocity on
reversal. A new presentation creates two portals. An interrupted transfer can
reuse a portal and briefly keep the previous content on its original layer.

The list and control have independent clips. Each uses one uniform content
scale, choosing the axis with the smaller relative size change. Ties use width.
The comparison for a grouped control uses the activating item's preview. The
receiving clip has continuous corners when its source provides a rounded
configuration. A raw, unstyled trigger starts with zero corner radius. Pop-up
Buttons supply the configured 17 pt radius, capped at half the short side.

The [action queue](../.local-research/glass-audit-20261230/clock-model.csv)
checks deadlines every 16 ms after setup. Springs run on display time.
The first presentation after a target change uses the current animated values
and velocities. Interrupting a transition discards its queued deadlines.

Plain and glass previews contribute geometry to the same distance field. A plain
preview starts with transparent material and zero background blur. The Gaussian
pass follows the union, whose smoothness stays at zero. Material and foreground
share the same boundary with gradient ovalization of 0 and 0.5 respectively.
The clip follows the filtered field through narrow joins and separate contours.
Selection changes retarget the closing preview without restarting the animation.
The foreground lens starts at 20 pt with a neutral displacement of −0.001 pt.
The backdrop separately animates the receiving material's inner refraction.

Plain-source material opacity records into an explicit graphics layer that includes
the material's shadow support, rather than a menu-sized canvas alpha layer. The
transparent Popup shell preserves that backing outside the visible menu; placement
constrains the visible menu and compensates the shell separately for each direction.

Glass anchors retain their source material and any explicit frost override. During
the morph, the source exterior shadow fades into the menu shadow and returns before
the live anchor is revealed. The source pass uses the static renderer's full resolution;
default navigation retains its 15 dp / 2% shadow, while an Edit Menu toolbar retains
Regular Medium. Backdrop frost follows the same material progress between the source
radius and the menu's 5 dp radius without recreating the source capture. The native
source, foreground and portal blur channels remain independent.

Source anchors retain their ordered material-paint operations. Ordinary tints
share a single pass. Prominent tint matrices use two groups on the runtime
shader path. The departing material keeps a sharp union and the receiving
material follows the Gaussian field. Their premultiplied results are weighted
by the corresponding content opacities.

The source also declares whether its static surface uses shadow lifting and inner
shadows. Their coverage interpolates to the menu rather than switching at the last
frame. Prominent and custom surfaces therefore retain their own optical backing
instead of inheriting navigation-only treatment before the live anchor returns.

## Cascading lists

Each list behind the front one uses a scale of `max(0.5, 0.97^depth)` about the
attachment edge. [Stacked layout](../.local-research/glass-audit-20261230/evidence/ios-hierarchy.txt)
measures a child relative to its selected row in the transformed parent.
The host encloses the scaled frames. The opening anchor and bounds interpolate
together. A back step returns the heading to its row. Dismissing the whole stack
hands the visible rear-list transform to the root morph, keeping the button in
window coordinates.
