# Regression notes

Causes and rejected approaches that are easy to reintroduce and are not obvious from the code. Extracted from the archived handoff; "L" numbers refer to [handoff-history-through-2026-12-19.md](handoff-archive/handoff-history-through-2026-12-19.md). Read the area you are changing. Add an entry only when the reason is not already in a code comment, a test or `ARCHITECTURE.md`.

## Receipts and calls

- `sendReceiptForIncomingMessage` sends every delivery receipt. Gate it on Hide Delivered only; gating it on Hide Read leaves the sender on one tick (L1410-1415).
- In `ONLY_UNKNOWN` call blocking, a cold or unavailable contacts database is not proof that a caller is unsaved, so the call may ring (L40).
- An unknown message type can withhold unrelated played receipts while a played-privacy option is on. Accepted trade-off (L57).
- On 2.26.46.82 the edit-timestamp host has two long fields (A01 edited, A02 sender), so a "single long field" rule rejects the real host. Keep the profile bound to the DEX digest there (L32). The call-push hook needs the same digest and signature match (L33).

## Business (FMX) header

- Do not call `setSelection`, cancel draws or feed native translation into the list's top padding: this caused edge jumps and settle stutter. The host owns edge selection (L161-165).
- Do not restore the native fills or divider as soon as the lower block fails the expanded-geometry test: this shows as a dark strip at the compact/expanded switch. They stay suppressed for a capture gap of up to 160 ms (L145-147).
- Size the avatar through WhatsApp's own `setProfilePhotoSize`, not layout params, or it stays clipped (L159).

## Conversation rows

- A row can be on screen without being attached to its window (`isAttachedToWindow()` false): it draws and gets touches, but posted work, including every click, never runs. AbsListView causes it when the adapter refuses a spare row that was already fully detached. `ConversationItemListener.finishStaleDetach` repairs it before the list places the row. Do not work around dead taps per view or at the activity: the fault is the row, not the listener.

## Glass capture and drawing

- `RECORDED`, `PRESENTING_LIVE` or `PANE_DRAW` do not prove visible glass, because an opaque native layer can still cover it. Acceptance needs a screenshot or video.
- For native tick, timestamp or thumbnail updates use the soft `damageCapture`, not `invalidateCapture`. The hard path flashed, and soft damage that also rearmed recovery looped (519 `REVALIDATING->LIVE` transitions, L1826).
- During voice recording `input_layout` stays shown with an opaque backing. Clear it only under live glass, and do not restore it on one failed live check, or a black stripe returns (L1709-1713).
- Clear only native fills the module owns, never by colour or subtree sweep, and keep ripple mask, state and hotspot (L1689-1691).
- A scaled `RenderNode` recording is a display list: it does not downsample or make blur cheaper (L1377).
- WhatsApp redraws itself at about 52 fps with glass off, so stopping recapture at rest saves little (L1398).
- Drawing the wallpaper bitmap and the underlay with different transforms makes a seam. Tiled, skewed and non-bitmap wallpapers keep the native fallback and were not tested (L1681-1693).

## Home and navigation

- Do not redirect hidden tabs using the `originalTabs` menu snapshot, which can omit Groups. Use an order checked against the pager count and leave the target alone when unsure (L473-477).
- The tabs pager is obfuscated: hooks on `androidx.viewpager.widget.ViewPager` never fire. Its position is polled (L798).
- Opening `SearchFragment` reproducibly left untouchable black strips after the keyboard closed. Root cause unknown (L455).

## Media

- The viewer uses platform `MediaPlayer` with a `TextureView` on purpose: no Media3 dependency, private file descriptors, exact fit and no SurfaceView layering problems (L71).
- On 2.26.46.82 `date_wrapper` is inside both `view_once_media_container_*`, so hiding all body children also removes the time and ticks (L92).
- `without_file` view-once entries are media WhatsApp no longer has. They are not a sweep bug (L201).

## Diagnostics and environment

- Glass probe: set `log.tag.WaEXGlassDiag` to DEBUG, filter `WaEXGlassDiag:I` and `WaEnhancerX/GlassState:I`, look for `PROBE_ACTIVE`, and restore INFO afterwards. Events are capped at 450 per minute, and one run spent them in 3.3 s: a missing event does not prove a hook never ran. Use `logcat -d` snapshots, since a background `su -c logcat` can hang (L1628-1644).
- `PorterDuffColorFilter.getColor()` and `Choreographer.getFrameTimeNanos()` are hidden from the public SDK stubs and broke compilation (L490, L1005).
- Run `tools/test_app_only_runtime.py` without Python's `-I` flag: it imports a sibling module (L2012).
- On Windows, `core.autocrlf` corrupts the binary PGM fixtures. Restore them from Git; do not edit the expectations (L1663).
