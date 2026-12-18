# Liquid Glass: capture fidelity, material layers and segmented chat chrome (2026-12-18)

Branch `feat/conversation-clear-glass-controls`, from `master` at cfed59ba. Target host is WhatsApp 2.26.46.82. The renderer, the SurfaceFlinger path, InstallerX and OneUILiquidGlass are unchanged. No reference image or conversation is committed.

## P0: what the header and composer capture

Static analysis only. Nothing below was observed on a device.

- `GlassPane` captures in pre-draw. It records the wallpaper underlay, then `listHost.draw()` through `inverse(G_pane)·G_view`. The list draws its rows through `drawChild`, which replays each row's `RenderNode` by reference.
- A row that is dirty during the capture is re-recorded on its own `RecordingCanvas`, not on the capture canvas. `isCaptureCanvas(canvas)` is false there, so `drawNativeBubble` and the row hook still paint the glass bubble into the row's node. The capture then replays the glass display list.
- Bubble slot `RenderNode` properties (translation, clip) are applied at sync time. `realign()` running after `conversation.onFrame()` in the same pre-draw does not change what the capture references.
- Result: no code path was found that makes bubbles native inside the header or composer capture. No capture guard was changed. `isCaptureCanvas` and `isCapturing` were not removed, and the PR #180 coverage fix was kept.
- One remaining suspect is the ripple and list-selector guard (`AppLiquidGlass`, near the `isCapturing` checks). While any capture runs, it draws non-mask layers on any canvas. It does not touch bubble rows, but check it if a pressed row looks different inside the header.
- How to prove it on a device:
  1. `setprop log.tag.WAEXPaneRaw VERBOSE` shows the raw capture without blur.
  2. `setprop log.tag.WAEXPaneBlur VERBOSE` shows the blurred capture.
  3. The `Native.CAPTURE` counters in `BubbleGlassTelemetry` count native bubble draws on a capture canvas. They should stay at 0.
- These tools log geometry and counters only. They never log message text, names or frames.

## P1: material layers

Storage is `liquid_glass_material_<layer>_<param>` (FLOAT). The layer is `global` or a role key: `conversation_header`, `composer`, `toolbars`, `search`, `fab`, `quotes`, `bubbles_outgoing`, `bubbles_incoming`, `cards`, `panels`.

- A missing key inherits from the global layer, then from the baseline. Nothing is written until a slider is released.
- Every key is a public, exported setting in `PreferenceSchema`.
- `AppLiquidGlass.publishOptics()` reads all keys with one `getAll()` on each Activity start or resume. Glass is rebuilt only if the set changed. Nothing is read per frame or per draw.

| Parameter | Range | Baseline (unchanged output) | Notes |
|---|---|---|---|
| Blur | 0–60 dp | 30 dp (app surfaces) | Not for bubbles: their shared wallpaper texture is blurred once for the chat. Capture padding and `LiveBudget` both use the effective radius. |
| Edge band | 0–32 dp | 24 dp (bubbles 12 dp) | Still limited to 0.40 of the short side and by the corner radius. |
| Edge strength | 0–100 % | 100 % | A share of the safe amplitude, 0.55 × band. |
| Core refraction | 0–100 % | 0 % | Dome scale `k = value × CORE_MAX` (0.30). Zero inside the edge band. The Jacobian stays positive (det = AB + A·b·v + B·a·u > 0). |
| Tint | 0–100 % | the existing opacity slider | Literal alpha of the body wash when set. |
| Body light | 0–100 % | 0 % | Gain of `1 + 0.35·x`, capped at coverage alpha. Adds no white veil. |
| Rim | 0–200 % | 100 % | Multiplies the existing live edge light slider. |
| Rim width | 0–3 dp | 1.25 dp (bubbles 0.85 dp) | |
| Dynamic light | 0–200 % | 100 % | Luminance response and glint. |
| Bevel light | 0–100 % | 100 % | |
| Dispersion | 0–100 % | 0 % | Edge band only. Per-channel shortening by `d·(1 − k·s)`, with `s ≤ 0.35`. Never lengthens the map. |
| Top wash | 0–22 % | 12 % | Contact header only. |

### Clear / iOS-inspired profile

It sets these values on the contact header and the composer only:

| Parameter | Value |
|---|---|
| Blur | 20 dp |
| Tint | 5 % |
| Top wash | 0 (header) |
| Edge band | 10 dp |
| Edge strength | 40 % |
| Core refraction | 15 % |
| Body light | 0 |
| Rim | 75 % |
| Rim width | 1 dp |
| Dynamic light | 80 % |
| Bevel light | 60 % |
| Dispersion | 0 |

- The profile also turns on the segmented layout.
- The state before the first application is saved in `liquid_glass_material_previous`. Restore puts it back exactly.
- These are starting values to calibrate on a device, not a measurement of iOS.

## P2 and P3: segmented chrome (`liquid_glass_segmented_chrome`, off by default)

### Header

The header splits into three surfaces:

1. A Back circle of up to 48 dp.
2. The contact capsule, which is `screen.capsule`.
3. An actions capsule. A single action gets a circle.

How the native views are treated:

- WhatsApp's views are never reparented or re-laid out.
- The Back arrow, the avatar group and the title group get a recorded `translationX`.
- The title group gets a draw clip at the end of its capsule. A long name is cut at the capsule edge, not re-ellipsized.
- Touch areas stay those of WhatsApp's parents.

When it falls back to the single capsule:

- business (FMX) headers;
- search;
- a missing Back arrow or title;
- a band under 36 dp;
- a contact capsule narrower than two segments.

The fallback restores every translation and clip. RTL is handled by mirroring.

### Composer

In the plain typing state, the committed pill is drawn as a text capsule plus circles around the native attach and camera buttons. The buttons do not move.

- Recorder, reply preview, unresolved routes and unknown layouts keep the single pill.
- `ComposerGeometry`, `ComposerTransition` and `RecorderLayout` still decide the committed pill.

### Cost

Three header panes and up to three composer panes each capture their own region. `LiveBudget` charges each one.

The blurred area of the header grows by about 40 % at 30 dp. It grows less with Clear at 20 dp.

## Validation

- New JVM tests:
  - `LiquidGlassMaterialsTest`: baseline identity, inheritance, per-role independence, clamping, exact profile restore, schema coverage and `key()` per parameter.
  - `SegmentedChromeLayoutTest`: header and composer splits, RTL mirroring and fallbacks.
- Gradle unit tests, lint and compile were run on an LF checkout, because CI runs on Linux. The repository's Python checks were also run.
- Checks that fail on Windows only, and identically on master:
  - the `SecurityHarness` case in `tools/test_app_only_runtime.py` ("forbidden operation accepted");
  - source-text and golden tests in a CRLF checkout.

## Physical tests (all NOT_TESTED)

1. **P0.** Open a chat with glass bubbles. Scroll so that bubbles pass under the header and the composer. With `WAEXPaneRaw`, confirm the captured rows show the glass bubbles. Confirm the `Native.CAPTURE` counters stay at 0.
2. **Defaults.** With no material key stored, compare screenshots with the previous build. They should match pixel for pixel, apart from capture noise.
3. **Per surface.** Change blur, core and dispersion separately on the header, the composer and the outgoing bubbles. Confirm the other surfaces do not change. Confirm the values apply after returning to WhatsApp and need no restart.
4. **Clear profile.** Apply it, then compare the header and composer with iOS 26. Tune the values. Restore, and confirm that the previous values and the segmented switch come back.
5. **Segmented chrome.** Check:
   - a long name, an RTL locale, and a contact without a photo;
   - typing, then send;
   - voice recording, cancel and draft;
   - a reply preview;
   - a business chat with FMX, which must stay single;
   - search;
   - turning the switch off, which must restore the native layout without reopening the chat;
   - frame time with three and six panes.
