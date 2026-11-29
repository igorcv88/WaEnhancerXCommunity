# Liquid Glass perimeter

## Runtime routes

Audit base: WaEnhancerXCommunity `b0a04ae2`, with FMX PR #179 at `6172f43e` checked separately. OneUILiquidGlass reference: `942b8fbcceabb2c1766fa163e92a201917d40946`, especially [sfhook/refract.h](https://github.com/igorcv88/OneUILiquidGlass/blob/942b8fbcceabb2c1766fa163e92a201917d40946/sfhook/refract.h) (`OULG_FS_GLOW`, profile 3). That implementation evaluates incident light at the nearest contour and applies it after transmission. WhatsApp uses a same-process blurred child shader with the same separation. Its source, coverage and scheduling stay in HWUI.

| Surface | Source and effect selected with OneMate | Clipping and invalidation |
| --- | --- | --- |
| Floating navigation body | `GlassSurface` → BlurView recording of the parent root → minimal capture blur (RenderEffectBlur on the target device) → `KyantLens.surface` with its nominal 10 dp blur and established contour. Source origin is (0, 0) in the BlurView output. | BlurView pre-draw updates and the existing lens revision. The approved branch retains all parameters and equations. |
| Selected navigation capsule | `LiquidBubble` records the bar's capture view and native tabs into capsule-local bounds. `KyantLens.bubble` uses the animated depth, 7-tap dispersion and the original BloomStroke with no extra Gaussian after the capture. | Capsule SDF and separate foreground clip. The existing tab motion and capture invalidation drive animation. |
| Conversation header, expanded FMX when #179 is installed, composer, voice draft and composer reply | `GlassPane` → isolated wallpaper and verified message-list subtree → 1:1 padded `LiveBackdrop` → nominal 30 dp Gaussian (13.5 dp sigma in the existing calibration) → KyantLens. The header's top wash follows the effect. | Source graph check, damage/scroll scheduling, source and bounds epochs, radius/SDF and final outline. Native controls remain separate. |
| Home and generic toolbars, search, FABs, quote frames, cards and menu/panel targets in `GlassSurfaceCatalog` | `GlassMaterialDrawable` → `BehindRecorder` → same padded `LiveBackdrop` material. Ancestor backgrounds and preceding siblings supply the pixels. | Siblings evaluated in drawing order, with cycle exclusions. The drawable's path, alpha mask and native geometry apply after filtering. Pre-draw budget and invalidation are managed by the activity session. A native popup outside the bound window/runtime catalog cannot acquire these pixels. |
| Scroll-to-bottom button | `GlassSurface` + BlurView as above, with the existing 10 dp blur. The OneMate perimeter now uses the shared app equations. | Circular SDF, existing BlurView scheduling and standalone foreground. BlurView provides a bounded local input and its existing clamp. |
| Native bubble bodies and eligible separate timestamp/media pills | `NativeBubbleGlass` → the shared preblurred `ConversationBackdropSource` wallpaper → same KyantLens app equations with the bubble radius, smaller band, tint and gain. Each slot moves a wallpaper node under the row during pre-draw. | Existing silhouette and native fallback; an unavailable wallpaper stays native. Adjacent chat rows and their text are outside this backdrop source. |
| Explicit Classic or an unavailable OneMate backend | Existing `LiquidLens` legacy, experimental `LensEffect` or capability-specific native/layered fallback, depending on settings and provider. | Classic retains its separate optical calibration, including the legacy edge-graduated blur and optional sharp reconstruction stages. Native/layered paths have no live optical texture. |

## Confirmed defects and changes

- The old app lens used the navigation circle profile on a source with three times the nominal body blur. For the app band the circle's slope becomes unbounded at the contour and the shift can exceed the band on narrow targets. It concentrates displacement in the outer pixels and the inward sampling map can fold. The new app mapping keeps the same input blur and bends it along the actual normal. Its band is bounded by 40% of the shorter dimension and by the rounded corner radius. The displacement peaks at 55% of the band. Smoothstep gives zero displacement and zero displacement slope at the inner boundary and a minimum normal derivative of 0.175. The refracted samples stay inward, so the existing 3-sigma Gaussian margin also covers them.
- Previously the chrome contour used the refracted sample, which can originate well inside the surface and from a different object. The new incident sample projects to the nearest contour, half a pixel inward, in the same blurred texture. Brightness and limited hue follow that segment and the existing low-light contour stays visible. It feeds the existing reflection after the tint. No extra recording, Gaussian layer or GPU readback was added.
- OneMate had allocated overscan while generic `BehindRecorder.paint` culled siblings at the unpadded bounds unless experimental Classic geometry happened to be enabled. The equivalent pane path also applied the translation/scale approximation and cropped alpha-layer bounds to the inset viewport. OneMate now explicitly uses the padded exact-transform placement in both providers. The generic recorder reuses the Z comparator and preserves index order for tied children.
- The old app warp could lower layer coverage when it crossed a partially covered source, allowing sharp on-screen content underneath the pane to show through. The new warp adds only the missing coverage available from the unshifted sample of the same blurred input. It leaves transparent source regions transparent and leaves the exposed pixels outside the final silhouette alone. Top wash, tint, Gaussian radius and foreground remain as configured.
- The submitted recording establishes that the header transmits background colour and that sharp detail is present near the composer edge. At the lower edge some visible text is adjacent to the silhouette. The video does not expose alpha, the source viewport or which exact pixels are inside the live pane. The exact contributor to the reported in-surface leak on the device remains to be confirmed. An Inspector sample paired with a synthetic high-contrast edge recording can resolve that distinction.

## Offline verification

From the repository root with NumPy, Pillow, ModernGL and EGL available:

```sh
GLASS_BASELINE_REF=b0a04ae2 python3 tools/test_glass_perimeter.py
python3 tools/test_glass_rim_contrast.py
```

The perimeter suite executes the production shader translated to GLSL under Mesa EGL, with a synthetic Gaussian input. It checks real spatial displacement and order, radial corners, body and SDF invariance, a moving localized light, controlled hue, source coverage repair, and text-frequency suppression at the lower composer edge. App-profile A/B cases cover the dimensions of the routes in the table. The navigation A/B cases compare full float RGBA output across a moving scene for both the body and capsule. Source-level checks exercise app-only runtime, composer presentation/backing, and Inspector logging. Mesa does not exercise Android's shader compiler, reference capture, native masks, HDR blend or presentation timing.

## Physical validation

Use WhatsApp 2.26.46.82 on the S25 Ultra with OneMate. First capture the current installed build, then install the signed PR preview with the same appearance settings and LSPosed scope. Reopen the host after installation. Test with a dedicated conversation containing repeated synthetic text, a contrasting grid and an image with separated yellow, white and black areas. Preserve dark/light setting, display scale, keyboard, opacity and contour intensity between captures.

| Check | Action and acceptance |
| --- | --- |
| Input, highest priority | Slowly scroll the repeated lines through the lower 8–12 px of the composer in both directions. Pause while a line straddles the contour. Crop the original frames at 1:1. Inside the fully covered part of the SDF, the text must remain unreadable wherever the same text is unreadable in the body. Identify exposed text outside the outline separately. Repeat during keyboard open/close, quote and recorder transitions. |
| Local light and distortion | Pause a white/yellow object under the left half of the header, then under the right half. The corresponding section should brighten and subtly pick up hue. A grid line should bend in the band, including around the round ends, and remain diffuse in the body. Test swipe, fling and direction reversal. |
| Other active routes | Repeat bright/dark passes through Home toolbar, search, menu/sheet, card, FAB, scroll button and quotes where enabled. For native bubbles, pan rows across a high-contrast wallpaper and re-enter a conversation with a different wallpaper. Check that contours keep up with offset changes and native controls remain legible. Exercise expanded FMX on a build also containing #179. |
| Navigation A/B | On Home, move an avatar behind the outer body. Press, drag and release the selected tab. Compare shape, appearance and state transitions against the original clip with identical settings. |
| Geometry and recovery | Compare pane/drawable bounds and corner radius in Inspector. Open/close the keyboard, rotate if supported, switch chats and return from background. Confirm native layout and interaction, no mismatched source frame and no persistent loss of live rendering. Repeat the same SDR scene before testing a known HDR image inside the host. |
| 120 Hz | Run five identical 10-second flings with Inspector off for each build. Compare frame deadlines and p95 frame time in Perfetto FrameTimeline for the host layer. Capture the same route/case for both builds. Replay once with Inspector on for diagnosis, since instrumentation changes timing. |

Enable Element Inspector only for the focused repro. Export the composer and header selections plus glass history. Correlate `INPUT_GEOMETRY`, `CAPTURE_RESULT`, and `PANE_DRAW` for the same surface/capture. Expect `shaderStatus=onemate`, positive `paddingPx`, `transform=global-to-local` and `light=blurred-outline`. If the issue persists, collect a paused 1:1 crop at the exact failing lower edge plus this capture metadata and the app/module versions. This distinguishes a sampled source gap, native clipping, and pixels outside the final mask. Inspector events contain geometry, renderer state and opaque identities only.

```sh
adb install -r WaEnhancerCommunity-PR*-signed.apk
adb shell am force-stop com.whatsapp
adb shell dumpsys gfxinfo com.whatsapp reset
# Open WhatsApp and run the fixed scrolling sequence with Inspector off.
adb shell dumpsys gfxinfo com.whatsapp framestats > wa-glass-framestats.txt
```

The `gfxinfo` dump is a companion to FrameTimeline. A 120 Hz frame interval is about 8.33 ms. No frame-time claim can be made from the shader tests.
