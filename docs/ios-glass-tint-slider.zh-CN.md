# Apple Liquid Glass「Clear ↔ Tinted」滑条底层参数与控制机制详解

> 基于本机 **iOS 27.2 Simulator**（`UIKitCore` / `SwiftUICore` / `DesignLibrary`）与 **macOS 27.3**（`AppKit` / `AppearancePreferencesFramework` / `DesignLibrary`）系统框架逆向验证。  
> 原始二进制分析证据与地址索引见：[FINDINGS.md](../.local-research/glass-legibility/FINDINGS.md)。

---

## 1. 总览：滑条在系统架构中的真实定位

系统设置中的 **Liquid Glass** 滑条（macOS 系统设置「外观」与 iOS「显示与亮度 / Liquid Glass」中的连续滑条，左端为 **Clear / 透明**，右端为 **Tinted / 色调**）本质上控制的并不是单一的透明度或单一模糊半径，而是一个归一化到 **`d ∈ [0.0, 1.0]`、默认值为 `0.5`** 的连续环境参数 **`Environment.diffusion`（SwiftUI 中为 `EnvironmentValues.glassDiffusion = .amount(Float)`）**。

在完整渲染管线中，数据流向如下：

```text
系统设置滑条 UI
  ├── iOS 27.2:  UIKitCore (_UIViewGlassSetTintAmount / "UIViewGlassTintAmount")
  └── macOS 27.3: AppearancePreferencesFramework (GlassStyleModel) -> AppKit ("NSGlassTintAmount")
        │
        ▼
跨进程通知与持久化读取
  ├── iOS 27.2:  Darwin "UIViewGlassTintAmountUpdateNotification"
  │              -> NSNotification "UIViewGlassTintAmountDidChangeNotification"
  └── macOS 27.3: "NSGlassEffectDiffusionDidChangeNotification"
        │
        ▼
UIKit / AppKit -> SwiftUI -> DesignLibrary 桥接
  ├── UIHostingViewBase / UITraitCollection -> EnvironmentValues.glassDiffusion (.amount(d))
  └── SwiftUICore (__Key_glassDiffusion) -> DesignLibrary.Environment.diffusion (+0x70)
        │
        ▼
GlassRecipes 配方求值 (仅 V2 管线生效，以 d = 0.5 为分界分段调制 Spec)
  ├── Spec.blur       (主模糊：blurRadius / distances / opacities)
  ├── Spec.blurFill   (叠层雾面填充：blurRadius / lightenOpacity / darkenOpacity / normalOpacity)
  └── Spec.faceEffect (面层色彩矩阵：ycc.normalFill / ycc.black / maxLuminance / maxLuminanceSDR)
        │
        ▼
QuartzCore DLCAFilter 着色器输入 (-[DLCAFilter setInput:forInput:])
```

**核心结论先行**：
1. **`d = 0.5` 是出厂基准点（零修饰点）**：所有连续滑条修饰器均以 `d = 0.5` 为中性零点——当 `d == 0.5` 时直接沿用配方的默认基准参数，不做缩放或混合。
2. **滑条控制的是 `0.0 ↔ 0.5 ↔ 1.0` 两段式物理曲线**：
   - **`0.0 <= d < 0.5`（向 Clear 方向）**：重点做「减法」——对于标准/菜单/标签栏/侧边栏等高扩散玻璃（`RegularDiffusionAmount` / `SidebarDiffusionAmount`），削弱 `BlurFill` 的 `normalOpacity` 和 `lighten/darkenOpacity`，并把 `Face` 叠色向纯透（`alpha = 0`）插值（暗色大视图还会抬高 `maxLuminance` 让背光更多穿透）；对于透明系玻璃（`ClearDiffusionAmount`）或应用图标/锁屏组件（`DiffusionBlur`），直接把主模糊半径 `blur.blurRadius` 从基准值一路缩放到 `0`。
   - **`0.5 < d <= 1.0`（向 Tinted 方向）**：重点做「加法与盖雾」——增强 `BlurFill.normalOpacity` 直至 `1.0`（哪怕原本没有 `BlurFill` 的 `ClearRecipe` / `DiffusionBlur` 组件也会在 `d > 0.5` 时从 `0.0` 起线性激活一层 `blurRadius = 16.0` 的 `BlurFill` 雾面），并将 `Face` 主叠色向半透中性色（`alpha = 0.5`）插值，以大幅提高文字与图标的可读性对比度。
3. **iOS 27.2 与 macOS 27.3 的渲染公式完全一致**：两个平台上 `DesignLibrary` 读取 `Environment.diffusion`（偏移 `+0x70`）的配方修饰器均为同一批 6 个函数，数学常数与插值公式一一对应；唯一显著差异只在系统设置持久化层的量化步长与键名。

---

## 2. 系统设置、持久化键名、量化步长与通知对比

| 维度 | iOS 27.2 Simulator (`UIKitCore`) | macOS 27.3 (`AppKit` + `AppearancePreferencesFramework`) |
| --- | --- | --- |
| **持久化键值** | `_UIKitUserDefaults()` 中的 `"UIViewGlassTintAmount"`（`Float`） | Global Defaults 中的 `"NSGlassTintAmount"`（`Float`） |
| **默认值** | **`0.5`**（未设置或读取异常时返回 `0.5f`） | **`0.5`**（`1056964608` / `0x3F000000`） |
| **连续性 / 量化步长** | 读取函数 `_UIViewGlassGetTintAmount`（`0x1c432b3dc`）会做量化：**`round(d * 20.0) / 20.0`**（步长 **`0.05`**，共 21 档：`0.00, 0.05, ..., 1.00`） | `GlassStyleModel`（`0x2635e86c0`）支持 `[0.0, 1.0]` **连续浮点值**（UI 在 `0.0 / 0.5 / 1.0` 处有刻度提示） |
| **旧版离散键** | `"UIViewGlassLegibilitySetting"`；但在 iOS 27.2 中 `_UIViewGlassGetLegibilitySetting()`（`0x1c432b2a4`）固定返回 `0` | `"NSGlassDiffusionSetting"`（`0` = `.standard`，`1` = `.increased`） |
| **互斥写入行为** | `_UIViewGlassSetTintAmount`（`0x1c432b550`）写入 `"UIViewGlassTintAmount"`；同时记录 `"UIViewGlassEverEditedInSettings"`（Preferences）和 `"UIViewGlassEverEditedInBuddy"` / `round(v * 10.0) / 10.0` -> `"UIViewGlassBuddyTintAmount"`（PurpleBuddy） | 在 `AppKit` 中写入 `.amount(v)` 到 `"NSGlassTintAmount"` 会清除 `"NSGlassDiffusionSetting"`；反之写入离散 `.standard`/`.increased` 会清除 `"NSGlassTintAmount"`。同样记录 `NSGlassEverEditedInSettings` / `NSGlassEverEditedInBuddy` / `NSGlassBuddyTintAmount` |
| **变更通知** | 跨进程 Darwin 通知 `"UIViewGlassTintAmountUpdateNotification"`；`UIKitCore`（`sub_1C4FAE9C0`）监听后在进程内转发 `NSNotification` `"UIViewGlassTintAmountDidChangeNotification"` | `NSNotification` `"NSGlassEffectDiffusionDidChangeNotification"` |
| **API 档位映射** | 若 `_UIViewGlassGetTintAmount()` 返回非空 `NSNumber` 则传递 `.amount(floatValue)`；否则检查 legacy，最终回落 `.automatic` | `NSGlassEffectView.Legibility`：`.standard -> 0.5f`、`.increased -> 1.0f`、`.amount(v) -> v` |

---

## 3. 关键辨析：连续滑条 `.amount(d)` 与离散开关 `TintedCondition (0x1000000)`

在逆向 `DesignLibrary` 时发现了一个极易混淆但非常关键的架构分界：

在 `DesignLibrary.Environment.diffusion`（偏移 `+0x70`，共 5 字节：前 4 字节 `Float`，第 5 字节为枚举 tag）中存在两种完全不同的状态：
- **`tag == 0`：`.amount(Float)`** —— 当用户拖动系统滑条时（**哪怕一直拖到最右端 `1.0`**），UIKit / AppKit 注入 SwiftUI `__Key_glassDiffusion` 的都是 `.amount(d)`。
- **`tag == 1`：离散枚举 `.automatic` / `.increased`** —— 仅当没有使用滑条数值，且触发了显式离散枚举（或系统内部调试开关 `Defaults.tintMask`）时使用。

在 `ParametersContext.init`（`sub_1CADD35B4`）中：
- 仅当 `Defaults.tintMask` 为真，或 `Environment.diffusion` 为 **`tag == 1 && payload != 0`（离散 `.increased`）** 时，才会点亮 `ParametersContext.flags` 的 **`0x1000000` 位（`TintedCondition`）**。
- **拖动滑条到 `d = 1.0` 时，`TintedCondition (0x1000000)` 依然为 `0`！**
- 与此同时，`GlassMaterialProvider.State` 解析上下文（`sub_1CADF1318`）在面对 `tag == 1` 时会把 `Resolved+8` 设为 `0.0`（Dark）或 `1.0`（Light），而面对 `.amount(d)` 时则原样传递 `d`。另外 `sub_1CADD98AC` 中存在针对特定内部显示模式（`byte == 8`）将 `Environment.diffusion` 覆写为 `.amount(0.8f)` 或 `.amount(0.6f)` 的逻辑。

这意味着：早期离散模式下的 `IncreaseContrast` / `TintedCondition` 重着色规则（如 `ClearRecipe.IncreasedContrast` 在 `flags & 0x1000000` 时直接替换黑白矩阵与 `0.6/0.8` alpha 填充）**并不是滑条控制的逻辑**；用户日常拖动 **Clear ↔ Tinted** 滑条时，真正生效的是下面第 5 节的 6 个连续修饰器。

---

## 4. `Spec -> Parameters -> DLCAFilter` 渲染参数映射

滑条修饰器修改的是 `GlassMaterialProvider.Spec`，随后经 `sub_1CAD83F3C` 转换为 `Parameters`，最终通过 `sub_1CAD3F2E4` 与 `-[DLCAFilter setInput:forInput:]`（`0x1cae148ac`）送入 QuartzCore 的三组核心通道：

### 4.1 主模糊通道（`Spec.blur` -> `DLCAFilter`）
- **`inputBlurRadius`**（case `19`）：`Parameters.blur.blurRadius * 0.5`  
  *(注意：CA 滤镜内部接收到的半径是 `DesignLibrary` 逻辑 `blurRadius` 的一半。)*
- **`inputBlurDistance0..3`**（cases `11..14`）：`Parameters.blur.distances[0..3]`
- **`inputBlurOpacity0..3`**（cases `15..18`）：`Parameters.blur.opacities[0..3] * Parameters.blur.opacity`
- 说明：`Spec.blur` 支持统一半径模式（`mode == 0`，使用单个 `blurRadius` 浮点，位于 `+360`）以及动态区域模式（`mode == 2`，使用一对 `(minDistance, minDistanceOfLargestArea)`，位于 `+376..+384`）。

### 4.2 雾面填充通道（`Spec.blurFill` -> `DLCAFilter`）
这是滑条调节「通透 vs 磨砂雾化」最核心的独立图层（对应 QuartzCore `BlurFill` 子通道）：
- **`inputBlurFillBlurRadius`**（case `67`）：`Parameters.blurFill.blurRadius * 0.5`（默认典型值为逻辑半径 `16.0`，即给到 CA 的值为 `8.0`）
- **`inputBlurFillLightenOpacity`**（case `68`）：`Parameters.blurFill.lightenOpacity`（浅色提亮混合不透明度）
- **`inputBlurFillDarkenOpacity`**（case `69`）：`Parameters.blurFill.darkenOpacity`（深色压暗混合不透明度）
- **`inputBlurFillNormalOpacity`**（case `70`）：`Parameters.blurFill.normalOpacity`（常规混合模糊填充不透明度）

### 4.3 面层色彩矩阵与亮度上限（`Spec.faceEffect` -> `DLCAFilter`）
- **`inputFaceColorMatrixFillColor`**（case `23`）：由 `faceEffect.ycc.normalFill` 转换得到的 4 分量颜色（`vec4`，线性色彩空间）
- **`inputFaceColorMatrixBlack`**（case `22`）：`face.black`（黑场提升 / 基线黑电平）
- **`inputFaceColorMatrixWhite`**（case `27`）：`face.white`（白场增益）
- **`inputFaceColorMatrixSaturation`**（case `26`）：`face.saturation`（饱和度）
- **`inputFaceColorMatrixMaxLuma`**（case `24`）：`face.maxLuma`（HDR/全局最高亮度钳位）
- **`inputFaceColorMatrixMaxLumaSDR`**（case `25`）：`face.maxLumaSDR`（SDR 内容最高亮度钳位）
- **`inputFaceOpacity`**（case `28`）：`face.opacity`（面层总体不透明度）

---

## 5. 各玻璃配方家族的精确数学公式

以下所有公式均经过 ARM64 汇编逐指令核验（仅在 **V2 管线** 且 `Environment.diffusion` 为 `.amount(d)` 时生效）。为便于阅读，记：
- `lerp(a, b, t) = a * (1 - t) + b * t`
- `clamp01(x) = min(max(x, 0.0), 1.0)`
- 下半分段归一化因子：**`u = clamp01(2.0 * d)`**（当 `d < 0.5`，`d = 0.0 -> u = 0`，`d = 0.5 -> u = 1`）
- 上半分段归一化因子：**`t = clamp01((d - 0.5) * 2.0)`**（当 `d > 0.5`，`d = 0.5 -> t = 0`，`d = 1.0 -> t = 1`）

### 5.1 家族一：`RegularDiffusionAmount`（标准/常规玻璃家族，最核心）
- **iOS 地址**：`0x1cadb9388` ｜ **macOS 地址**：`0x196239f58`
- **触发阈值**：`fabsf(d - 0.5f) >= 0.00034527f`（即偏离 `0.5` 时才计算修饰）
- **适用配方（15 个）**：  
  `RegularRecipe`、`MenuRecipe`、`NotificationCenterRecipe`、`TabRecipe`、`CampoCardRecipe`、`RegularMapsSignRecipe`、`RegularMapsNavigationSignRecipe`、`WatchSmartStackFaceRecipe`、`WatchSmartStackRecipe`、`HomeLiveActivityRecipe`、`CursorAccessoryRecipe`、`GlassWindowRecipe`、`CartouchePopoverRecipe`、`SiriSnippetRecipe`、`SiriRecipe`。
- **`RegularRecipe` V2 基准参考值**（`sub_1CADB6BF8`）：
  - **Light V2 基准**：`blurFill = { blurRadius: 16.0, lightenOpacity: 0.9, darkenOpacity: 0.0, normalOpacity: 0.5 }`；`faceEffect.ycc.normalFill = RGBA(1.0, 1.0, 1.0, 0.2)`。
  - **Dark V2 基准**：`blurFill = { blurRadius: 16.0, lightenOpacity: 0.0, darkenOpacity: 0.9, normalOpacity: 0.5 }`；`faceEffect.ycc.normalFill = Color(0, 0, 0, alpha=0.0)`（非 `nil`）；`faceEffect.maxLuminance = ClampedLinearMap(minDim_or_48; [64, 104] -> [0.6, 0.35])`。

设进入修饰器前的基准值为 `(L0, D0, N0) = (blurFill.lightenOpacity, blurFill.darkenOpacity, blurFill.normalOpacity)`：

#### (A) 当 `d < 0.5`（Clear 方向，`u = clamp01(2.0 * d)`）：
1. **`blurFill.normalOpacity` 线性归零**：
   ```text
   blurFill.normalOpacity = N0 * u          // 例如 Regular 基准 0.5 -> 0.0
   ```
2. **`blurFill` 的 `lightenOpacity` / `darkenOpacity` 降至基准的 75%**：
   ```text
   blurFill.lightenOpacity = lerp(0.75 * L0, L0, u)   // Light Regular: 0.9 -> 0.675
   blurFill.darkenOpacity  = lerp(0.75 * D0, D0, u)   // Dark  Regular: 0.9 -> 0.675
   ```
   *(注：Apple 没有把 Lighten/Darken 叠层也降到 0，而是保留 75% 即 `0.675`，这是标准 Liquid Glass 即使在最左端 Clear 时依然保持高光/边缘可读性与物理体积感的原因。)*
3. **`faceEffect.ycc.normalFill` 向零透明目标色线性混合**（仅当 `normalFill != nil` 时，通过 `sub_1CAE06F40` 在线性色彩通道做插值）：
   ```text
   lum = isDark ? faceEffect.ycc.black : 1.0
   T_clear = Color(L=lum, a=lum, b=lum, alpha=0.0)
   faceEffect.ycc.normalFill = lerp(T_clear, baseNormalFill, u)
   ```
4. **仅 Dark Mode 生效的 `maxLuminance` 放宽**（已通过 `0x1cadb9808..0x1cadb9824` ARM64 汇编确认插值方向）：
   ```text
   // 从 Environment.dimensions 取较小边 minDim；未提供尺寸时按 48.0 计算
   M_clear = ClampedLinearMap(minDim_or_48; in=[64.0, 104.0], out=[0.6, 0.45])
   faceEffect.maxLuminance    = M_clear * (1 - u) + baseMaxLuminance * u
   faceEffect.maxLuminanceSDR = faceEffect.maxLuminance
   ```
   以大面积暗色玻璃（`minDim >= 104pt`）为例：基准 `maxLuminance = 0.35`，滑条拉到 `d = 0.0` 时上升到 **`0.45`**，允许更多背景亮度在暗色模式下透出。

#### (B) 当 `d >= 0.5`（Tinted 方向，`t = clamp01((d - 0.5) * 2.0)`）：
1. **`blurFill.normalOpacity` 从基准值推高至 `1.0`**：
   ```text
   blurFill.normalOpacity = lerp(N0, 1.0, t)          // Regular: 0.5 -> 1.0
   ```
2. **`blurFill` 的 `lightenOpacity` / `darkenOpacity` 向 `0.9` 补齐（非零通道才目标 `0.9`）**：
   ```text
   targetL = (L0 > 0.0) ? 0.9 : 0.0
   targetD = (D0 > 0.0) ? 0.9 : 0.0
   blurFill.lightenOpacity = lerp(L0, targetL, t)
   blurFill.darkenOpacity  = lerp(D0, targetD, t)
   ```
   *(对已经是 `0.9` 的 `RegularRecipe` 而言，该值在 `d >= 0.5` 区间保持 `0.9` 不变；若某些派生配方把基准 `L0/D0` 调小了，拉向 Tinted 会把它补回 `0.9`。)*
3. **`faceEffect.ycc.normalFill` 向 `alpha = 0.5` 的强着色目标色混合**（仅当 `normalFill != nil` 时）：
   ```text
   lum = isDark ? faceEffect.ycc.black : 1.0
   T_tinted = Color(L=lum, a=lum, b=lum, alpha=0.5)
   faceEffect.ycc.normalFill = lerp(baseNormalFill, T_tinted, t)
   ```
   注意：在 Dark Mode 下 `T_tinted` 的亮度并不是固定 `0`，而是取 `faceEffect.ycc.black`（例如 `RegularRecipe` Dark V2 下按当前设置写入的 black level），并把 `alpha` 从基准推高到 **`0.5`**。
4. 在 `d >= 0.5` 分支中，**主模糊半径 `Spec.blur.blurRadius` 不受 `RegularDiffusionAmount` 修改**（`Regular` 家族本就带有较强的默认主模糊和 `blurRadius = 16.0` 的 `BlurFill` 雾化层，向 Tinted 推进主要依靠拉满 `BlurFill.normalOpacity` 和 `Face` 的 `normalFill alpha -> 0.5`）。

---

### 5.2 家族二：`ClearDiffusionAmount`（透明玻璃家族）
- **iOS 地址**：`0x1cad9752c` ｜ **macOS 地址**：`0x196215c6c`
- **适用配方（11 个）**：  
  `ClearRecipe`、`HomescreenCloseAndResizeRecipe`、`PosterSwitcherRecipe`、`WatchPasscodeRecipe`、`ClearEntryFieldRecipe`、`HomeModularFaceRecipe`、`HomescreenFolderAndAppLibraryPodRecipe`、`ControlCenterFallbackRecipe`、`ControlCenterRecipe`、`DockRecipe`、`DockAppSwitcherRecipe`。
- **底层基准特征（`ClearSpec`，`sub_1CAD99BF4` / `sub_196217EF4` / `sub_1962187CC`）**：
  - iOS 主模糊基准：`blur.blurRadius = environment.pixelLength * 6.0`（即 3x 屏下为 `2.0pt`、2x 屏下为 `3.0pt`；macOS 基准部分为 `3.5`）。
  - `blur.opacities = [1.0, 1.0, 0.5, 0.5]`，`blur.opacity = 3.0`。
  - `faceEffect`：无 `normalFill`（`isNil = true`），`opacity = 1.0`，`black = 0.48`（Light）/ `0.075`（Dark），`white = 1.1` / `1.15`，`saturation = 1.0` / `1.06`，`maxLuminance = 1.0`。
  - 默认无 `blurFill`。

#### 滑条调制公式：
- **`d == 0.5`**：无操作。
- **当 `d < 0.5`**（直接削减主模糊，无 `BlurFill`）：
  - 若 `blur.mode == 0`（统一半径）：
    ```text
    blur.blurRadius *= (2.0 * d)      // d = 0.0 时完全归 0（零模糊纯折射玻璃）
    ```
  - 若 `blur.mode == 2`（双距离模式）：
    ```text
    blur.(minDistance, minDistanceOfLargestArea) *= (2.0 * d)
    ```
- **当 `d > 0.5`**（保持主模糊，从无到有叠加标准雾化填充层 `BlurFill`）：
  ```text
  spec.blurFill = BlurFill(
      blurRadius     = 16.0,
      lightenOpacity = 0.0,
      darkenOpacity  = 0.0,
      normalOpacity  = (d - 0.5) * 2.0   // 从 0.0 线性升至 1.0
  )
  ```
*(注意：这解释了用户上传的系统设置预览图中，`Clear` 样式按钮在滑动向右时不会变脏变黑，而是会在原始清透折射之上平滑生长出一层大半径 `16.0` 的 `BlurFill` 磨砂垫层。)*

---

### 5.3 家族三：`DiffusionBlur`（锁屏控件 / 应用图标 / Chiclet 家族）
- **iOS 地址**：`0x1cad97600` ｜ **macOS 地址**：`0x196215d44`
- **适用配方（4 个）**：  
  `ChicletRecipe`、`AppIconsRecipe`、`LockScreenControlsRecipe`、`LockScreenNotificationsRecipe`。（这些组件在 V2 下普遍基于 `ClearSpec`）
- **底层参数配置**：每个实例携带 `(minVal, maxVal)`（由 `flags & 0x4000` 区分常规或紧凑视图两组取值）和布尔标志 `scaleByPixelLength`。
- **滑条调制公式**：
  1. **主模糊 `blur.blurRadius`**：
     - 归一化系数：若为离散枚举则取等效 `d = 0.5`；否则按 `d` 计算：
       ```text
       s = (d <= 0.0) ? 0.0 : (d <= 0.5 ? 2.0 * d : 1.0)
       mult = (scaleByPixelLength && (isDiscrete || d <= 0.5)) ? environment.pixelLength : 1.0
       blur.blurRadius = mult * (minVal + (maxVal - minVal) * s)
       ```
     - 也就是说：在 `0.0 -> 0.5` 区间主模糊从 `minVal` 线性升到 `maxVal`；到了 `d > 0.5` 后主模糊停止继续增大（停在 `maxVal`，不再乘额外缩放变化）。
  2. **当 `.amount(d)` 且 `d > 0.5` 时叠加 `BlurFill`**：
     ```text
     spec.blurFill = BlurFill(
         blurRadius     = 16.0,
         lightenOpacity = 0.0,
         darkenOpacity  = 0.0,
         normalOpacity  = (d - 0.5) * 2.0
     )
     ```

---

### 5.4 家族四：`SidebarDiffusionAmount`（侧边栏专用）
- **iOS 地址**：`0x1cadc27c4` ｜ **macOS 地址**：`0x196243c64`
- **适用配方（1 个）**：`SidebarRecipe`（基于 `RegularBase` + `SidebarDiffusionAmount` + `Shadow` + `Planar` + `FaceEffect`）。
- **触发阈值**：`fabsf(d - 0.5f) >= 0.00034527f`。
- **当 `d < 0.5`**（`u = clamp01(2.0 * d)`）：
  ```text
  blurFill.normalOpacity    = lerp(0.25, N0, u)   // 保底保留 0.25，不像 Regular 降到 0.0！
  blurFill.lightenOpacity   = lerp(0.75 * L0, L0, u)
  blurFill.darkenOpacity    = lerp(0.75 * D0, D0, u)
  // 注：d < 0.5 时不修改 faceEffect.ycc.normalFill，也不改 Dark maxLuminance
  ```
- **当 `d >= 0.5`**（`t = clamp01((d - 0.5) * 2.0)`）：
  ```text
  blurFill.normalOpacity = lerp(N0, 1.0, t)
  // blurFill.lightenOpacity 与 darkenOpacity 保持基准不变（无目标 0.9 强制收敛）

  if faceEffect.ycc.normalFill != nil {
      lum = isDark ? 0.0 : 1.0
      T_tinted = Color(L=lum, a=lum, b=lum, alpha=0.5)
      faceEffect.ycc.normalFill = lerp(baseNormalFill, T_tinted, t)
  }
  if isDark {
      faceEffect.ycc.black = lerp(baseBlack, 0.15, t)   // 暗色侧边栏提升黑电平至 0.15，防止死黑透明
  }
  ```

---

### 5.5 家族五：`KeyboardDiffusionAmount`（键盘玻璃专用）
- **iOS 地址**：`0x1cadab194` ｜ **macOS 地址**：`0x19622b18c`
- **适用配方（1 个）**：`KeyboardRecipe`（基于 `RegularBase`）。
- **行为特点**：仅在 **`d > 0.5`** 时生效（`d <= 0.5` 为空操作，保证按键背板不会在 Clear 档位变得过于通透影响打字辨识度）：
  ```text
  t = clamp01((d - 0.5) * 2.0)
  targetBlur = (colorScheme == light) ? 4.0 : 7.0
  blur.blurRadius = lerp(currentBlurRadius, targetBlur, t)
  ```

---

### 5.6 家族六：`CarPlayUltra`（车载仪表/Dock）
- **iOS 地址**：`0x1cad93be0` ｜ **macOS 地址**：`0x196211cf8`
- **适用配方（3 个）**：`CarPlayUltraClusterRecipe`、`CarPlayUltraSecondaryClusterRecipe`、`CarPlayUltraDockRecipe`。
- **行为特点**：`V2` 管线下基准 `blur.blurRadius = 1.2`；仅当 **`d > 0.5`** 时线性增大主模糊半径：
  ```text
  t = clamp01((d - 0.5) * 2.0)
  blur.blurRadius = 1.2 + 2.8 * t    // 范围 1.2 .. 4.0
  ```

---

### 5.7 不受连续滑条控制的配方
以下组件/效果未挂载上述 6 个修饰器（不受连续滑条 `d` 直接调控，仅受自身独立配方、无障碍开关或 `frost` 调节控制）：
- `ControlRecipe` / `ControlSliderRecipe` / `ControlLoupeRecipe`（基于 `ControlClearSpec`）
- `AlarmSliderRecipe` / `AlarmSliderRedRecipe`、`ContactsQuickActionRecipe`、`FocusedButtonFillRecipe`、`MonogramRecipe`、`ScrimRecipe`、`FocusBorderRecipe`、`RegularEntryFieldRecipe`、`CameraRecipe`、`CameraHDRRecipe`、`IdentityRecipe`、`VibrantFillRecipe`
- 全部 `TextRecipe` / `TextFrostMixRecipe`（如 `TextRegularRecipe`、`FlowStencilTextRecipe` 等）

---

## 6. 关键参数随滑条变化速查表

以最常见的 **`RegularRecipe` V2** 与 **`ClearRecipe` V2**（假设 3x 屏幕 `pixelLength = 1/3`、视图最小边 `>= 104pt`）为例：

| 滑条位置 `d` | 语义阶段 | `Regular` (Light) | `Regular` (Dark) | `Clear` (Light / Dark) |
| --- | --- | --- | --- | --- |
| **`0.00`**（最左） | Clear 极限 | `blurFill.normal = 0.0`<br>`blurFill.lighten = 0.675`<br>`face.normalFill alpha = 0.0` | `blurFill.normal = 0.0`<br>`blurFill.darken = 0.675`<br>`face.normalFill alpha = 0.0`<br>`maxLuminance = 0.45` | `blurRadius = 0.0`<br>无 `blurFill`（纯折射透底） |
| **`0.25`** | Clear 过渡 | `blurFill.normal = 0.25`<br>`blurFill.lighten = 0.7875`<br>`face.normalFill alpha ≈ 0.1` | `blurFill.normal = 0.25`<br>`blurFill.darken = 0.7875`<br>`maxLuminance = 0.40` | `blurRadius = base * 0.5`（约 `1.0pt` @3x）<br>无 `blurFill` |
| **`0.50`**（默认） | 标准平衡点 | `blurFill.normal = 0.50`<br>`blurFill.lighten = 0.90`<br>`face.normalFill alpha = 0.20` | `blurFill.normal = 0.50`<br>`blurFill.darken = 0.90`<br>`face.normalFill alpha = 0.00`<br>`maxLuminance = 0.35` | `blurRadius = base`（约 `2.0pt` @3x）<br>无 `blurFill` |
| **`0.75`** | Tinted 过渡 | `blurFill.normal = 0.75`<br>`blurFill.lighten = 0.90`<br>`face.normalFill alpha ≈ 0.35` | `blurFill.normal = 0.75`<br>`blurFill.darken = 0.90`<br>`face.normalFill alpha -> 0.25` | `blurRadius = base`<br>`blurFill(16.0).normal = 0.50` |
| **`1.00`**（最右） | Tinted 极限 | `blurFill.normal = 1.00`<br>`blurFill.lighten = 0.90`<br>`face.normalFill alpha = 0.50` | `blurFill.normal = 1.00`<br>`blurFill.darken = 0.90`<br>`face.normalFill alpha = 0.50` | `blurRadius = base`<br>`blurFill(16.0).normal = 1.00` |

---

## 7. 对 Glasmio 增加滑条调节的参考设计要点（仅参数原理）

后续在本项目接入“透明 ↔ 模糊/色调”可调滑条时，如果希望手感与视觉反馈尽量贴近 Apple 原生 Liquid Glass，可以重点复刻以下 4 条设计规律：

1. **采用双段式归一化变量，而不是单一线性乘数**：  
   将设置滑条定义为 `[0.0, 1.0]`，默认值锁定为 **`0.5`**。所有参数曲线围绕 `0.5` 拆为 **`u = clamp(2 * d, 0, 1)`**（`0.0..0.5`）和 **`t = clamp((d - 0.5) * 2, 0, 1)`**（`0.5..1.0`），确保默认值点与现有基准样式严格对齐。
2. **区分“折射底盘主模糊”与“磨砂填充层 `BlurFill`”两条独立轴**：  
   Apple 并不是简单把主模糊从 `0` 一路拉到极大值；而是：
   - 对 **Clear 样式**，用 `0.0..0.5` 调整底盘 `blurRadius`（可归零得到纯透明折射），用 `0.5..1.0` 从 `0 -> 1` 渐入一个大半径的 `BlurFill`（`blurRadius = 16.0` 逻辑值 / `8.0` 着色器半径）填充层。
   - 对 **Regular 样式**，主模糊不动，在 `0.0..0.5` 内把 `BlurFill.normalOpacity`（`0.5 -> 0.0`）与面层叠色透明度（`0.2 -> 0.0`）抽走，但保留 75% 的提亮/压暗混合（`0.9 -> 0.675`）以防立体感坍塌；在 `0.5..1.0` 内把 `BlurFill.normalOpacity` 推满到 `1.0`，并把面层叠色推向半透明 `0.5`。
3. **暗色模式下的防过暗与透光平衡**：  
   在暗色模式下，常规玻璃在 `d < 0.5`（偏向透明）时可适当放宽 `maxLuminance` 上限（例如大型容器从 `0.35` 提到 `0.45`），而在侧边栏（`Sidebar`）向 `d > 0.5` 推进时抬高黑电平 `black`（向 `0.15` 插值），避免纯黑背景透射造成发灰发脏。
4. **量化步长选择**：  
   若复用类似 iOS 的离散感或配置存储，可按 `0.05` 步长做吸附或存储（21 档），视觉过渡足够平滑；若需要丝滑预览（如 macOS 设置滑条），可在滑动过程中直接透传连续浮点 `[0.0, 1.0]`。
