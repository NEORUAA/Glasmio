# Glass anchor menu motion

`LiquidMenuMorphMotion` targets the two-item Liquid Morph path. The separate
[dropdown transition](dropdown-motion.md) and the stacked submenu transition
have different timelines.

## Runtime behavior

The [shared geometry](dropdown-motion.md#shared-v2-geometry) selects the spring
by area. The larger layer's impulse returns after a 70 ms deadline. During
absorption the smaller layer returns after 105 ms. The lens and portal blur
release after 84 ms on ejection and 70 ms on absorption. Display callbacks
dispatch due actions at the current spring state.

Glasmio derives both lens height and displacement from a single depth spring.
It starts at zero on initialization and targets 30% of the arriving layer's
short side, capped at 75 dp. Displacement uses the negative height with a small
negative floor. The list scales to the moving viewport width. The trigger
preview is centered and scales uniformly to fit its changing bounds.

## Simulator presentation samples

These historical measurements describe UIKit's presentation in one calibration run on the iOS 27.2 iPhone 18 Pro simulator at 60 Hz, `UIButton` glass style,
primary-action menu, programmatic dismissal. Local [probe and trace format](../.local-research/menu-alignment/ios/FINDINGS.md),
[12 presentation fits](../.local-research/menu-alignment/ios/evidence/fit.txt),
[open](../.local-research/menu-alignment/ios/evidence/repeat.open.csv) and
[close](../.local-research/menu-alignment/ios/evidence/repeat.close.csv) samples.
These files are local research, not build inputs.

| Channel | Open | Close |
| --- | --- | --- |
| Main spring (damping ratio / response) | 0.75 / 350 ms | 0.80 / 490 ms |
| Menu impulse | 1 / 140 ms, return with main at 78 ms | 1 / 140 ms, return with main at 72 ms |
| Button impulse | None | Opposite half amplitude, main both ways, return at 122 ms |
| Gaussian union | 1 / 70 ms to 20 pt, release at 210 ms | Same, release at 72 ms |
| Lens and portal blur release | 95 ms | 72 ms |
| Lens release spring | 1 / 420 ms | 1 / 280 ms |

Response is not completion time. The effective responses include AnimationKit's
0.7 multiplier. The kick and optical release times are rounded **presentation**
medians, not the earlier model-layer writes or exact deadlines from the binary.
Keep velocity when switching targets. Use elapsed time, not a frame counter.

The signed vertical impulse is `clamp((menuHeight - 60) * 4/7, 40, 80)` in
points, multiplied by the corresponding live scale. The placement edge sets the
sign. Do not merge the centers on dismissal. Local bounds and scale change
concurrently, including for wide buttons. The list portal inherits uniform scale
and is attached at the top of its changing mask; the shared zoom is separate.
In the [simultaneous UIKit measurements](../.local-research/menu-device-validation-20261226/lens-audit/samples.csv),
lens height starts at 20 pt on open and 0 on close. Map displacement starts
neutral. Both target 30% of the arriving short side, capped at 75 pt.

For a numerical comparison, [replay](../.local-research/menu-alignment/replay.sh)
uses the compiled JVM motion class with the same input rectangles and fitted
sample times. [Channel errors](../.local-research/menu-alignment/results.txt)
cover the first 400 ms, excluding the initial held sample. This compares the
motion model before platform compositing, not touch latency, rendering cost,
or pixel equivalence. The timing sample used for calibration is not an
independent validation set.

Two [held-out runs](../.local-research/menu-alignment/validation.txt) used a
52 pt button with six rows and a 100 × 48 pt button with three rows. The
[observed switches](../.local-research/menu-alignment/ios/evidence/validation.txt)
were earlier than the calibration medians. Mean absolute menu Y error fell
from 6.92 to 3.59 pt on open and 7.35 to 0.30 pt on close. The opening
portal blur error rose from 0.19 to 0.30 pt. Fixed elapsed-time targets
cannot reproduce every simulator scheduling variation.
