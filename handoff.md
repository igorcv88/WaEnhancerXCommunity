# Agent handoff

This is shared working state for Codex, Claude, GPT, Antigravity, and subsequent agents. Read `AGENTS.md` and `ARCHITECTURE.md` first. Update this document after each task; preserve decisions and evidence instead of treating earlier plans as completed work.

## PR #191 • R7 continuation • 2026-12-21

Branch fix/video-quality-413, based on the earlier 997a42f series and current with master at review. Keep the existing 160 MiB default, the user's 200 MiB choice and the full editor range. This entry supersedes the partial status below.

- Video (26c1eef, d9d7503 and follow-up). VerifiedSendSpec follows trimmed duration through 8oA.A00 copies and jobs by weak identity. PlayableMediaProcessor.A04 → 7nl.A06 → Ru1.A05 scopes the existing encoder compensation to owned RlA instances. Unknown duration, infeasible floor and original-quality decisions do not receive an encoder cap. A known infeasible profile bypasses tier promotion. The full editor range remains independent. No global server limit was inferred. The optional video_uhd_trial switch requires real resolution, hardware confirmation and adequate source rate. It compares a narrow near-threshold candidate without spending the audio/mux reserve. Keep off by default pending a blind comparison at equal size. Preserve the existing AVC path, FPS guard and compensation. No new HEVC, remux or retry policy without recipient evidence, track bytes and proof of exclusive ownership before transport.
- Search (eea347c, 2dae421, 211f832). SeparateGroup remains the sole A31 classifier. HomeInlineSearch registers A2T pages and checks the visible fragment root, A0G and the actual list adapter. Snapshot A0b after host classification and copying. A0y before notification reconciles refreshed rows by identity. A worker reads titles per revision. The UI thread checks owner, source, generation and native constraint before publishing and updating empty state. No global Filter replay. Exercise clear, rapid prefix changes, refresh, tab swipe during lookup, native fallback, keyboard back, rotation and opening a conversation. Verify group names, row actions, empty results and auxiliary rows on the host.
- Composer (f25406c, b873ae3, 211f832). Use the measured action rectangle, native slot centres, editor line count and a per-screen fallback motion clock. The decoration merges into the field while native targets remain clickable. Compare 20 typing/reversal cycles in LTR and RTL, multiline, wallpaper refraction, scrolling, IME, reply, draft and recorder. Do not infer display p95 or drawable optical centres from synthetic tests.
- Validation. The fractional-density test initially failed at height 168 px vs expected 132 px. b873ae3 uses measured line count and passed validate. The UHD option commit also passed validate. Check the latest Actions run for the final tests, lint, compilation, signed APK and file digest. No device execution in this workspace.
- Preview only. Use the existing Termux collector until manual Enter. WAEXDiag fields are numeric. V01 route is 1 verified, 0 legacy, -1 rollback. V02–07 cover profile, selection, owned job, resolver, prepare and requested cap. V08 measures output bytes from 8d3.A03 at local validation when off the main thread. fits is 1 in budget, 0 above, -1 unknown. V09 returned describes local method completion only. Job 0 is unlinked. No filenames, chat identifiers or message text. S01–03 cover open, edit and publication. C01–03 count sampled/skipped footer frames, progress in thousandths, geometry, placements and fallbacks. These counters cannot establish network acceptance, individual track sizes or frame deadlines. Recheck the approved 16.278 s/160 MiB and 52.801 s/200 MiB cases first, then compare trial off/on for 52.801 s/160 MiB at identical settings and confirm recipient playback.

## PR #191 R7 partial implementation — 2026-12-21

- Synthetic policy fixtures cover 72001 budgets, simulated 180 MiB, the adjacent-millisecond UHD threshold, the floor and concurrent independent calculations. They reproduce policy values, not encoded output or delivery.
- The budget calculation uses bounded long arithmetic and reports invalid and infeasible inputs separately. If the minimum exceeds the estimate, `VerifiedSendSpec` skips its mutation and logs the result; **this does not restore an unmodified native route**, because other profile, editor and encoder hooks may still run. The editor must not be shortened, and an explicit end-to-end fallback remains to be designed and tested. Budget strings now say estimated MiB.
- Search now ignores inactive editors and invalidates stale posted refreshes; the back callback first hides a visible IME. This is not the R7 source/session/publication architecture: the global source/filter hooks, all-pager refresh, native model ownership, tab isolation, headers and remaining UI lifecycle need work.
- Footer fingerprint now samples attach/camera and the active animation clock. When typing reaches the destination, or the camera is already absent and a non-empty editor is identifiable, the attachment decoration is removed and the text capsule is extended around it; the native touch target is unchanged. This remains a partial transition implementation: reversal, view replacement, loss of focus, C1 geometry and C3 performance need device validation and remaining implementation. Sampling can cause extra footer sync work during motion. No optics or capture feature was disabled.
- V1c remains conditional on an equal-budget perceptual comparison; no new resolution rule was promoted. V1d compensation and V2 codec/retry decisions remain conditional on the evidence in R7. S03 and C01–C03 device evidence is absent. CI and device tests are required. Preserve these changes and continue the remaining R7 units on this PR.

## PR #191 sync with master (2026-12-21)

Merged master b6bfeb6012 into fix/video-quality-413 at ee7af87e12. Keep the scoped rollback for property 14447 and the adaptive final-spec policy. Retain the #192 UI and both compatibility inventories. Local merge checks cover source conflicts and inventory consistency. CI and device validation of this merge are pending. Earlier device build 72001 produced 2160x3840 at 60 fps for a 52.801 s input with 200 MiB configured, versus 1088x1936 at 160 MiB. The reported 208 MB output does not establish the service limit. Verify the merged preview, inline search and composer motion separately.

## HD video quality, revision 4: the final spec (2026-12-17)

- Same branch/PR #191. Trigger: `Handoff/WAEX_MEDIAQUALITY_DIAG2.log` (rev 5cabffd4) still showed 478x850 @1.6 Mbps and 720x1280 @3 Mbps although the tier hook ran.
- Root cause (static, from the existing decompile in the session scratchpad `726023299275/scratchpad/fb6`): the encoder reads the transcode job's final spec (`7nl.A06()` in `PlayableMediaProcessor`), not the `8bu.A01` tier profile. The 478p encode is the Jarvis quality selector in `8hD.A02` (`new 8oA` from its ladder, `videoShortEdge=478`); the 720p one is the `8hD.A01(7)` shortcut. The tier profile only fed the picker/estimates. Details: `docs/VIDEO_SIZE_POLICY_2.26.46.82.md`, "Revision 4".
- Change: `VerifiedSendSpec` (hooks `8hD.A02` after, the `7nj/7nk/7ni` job constructors as backstop, `Rud.A02` inside `SKU/SKW.Cwu` for the overshoot cap, and a `Ru1.A05` resolution probe) applying the pure `VideoSendPolicy`: duration-based delivered bitrate, `keepsSourceBitrate`, short edge 0, 1080p/2160p class by encoder fps support and bits per pixel, limit = budget in MB, encoder request `min(host, baseline/1.24)`. Installed in the same transaction as the HD profile (any shape mismatch rolls back to native). Editor duration and FPS unchanged. Tier hook kept for the picker/estimates.
- HEVC: `7o5` is AV1 (not HEVC); `7o7` is the unforced/HEVC path gated by `7PO`. Not forced (recipient compatibility unverified).
- Validation: `VideoSendPolicyTest` (10) and all media tests pass; inventory updated and checked; compatibility tests OK. Not validated on a device.
- Physical test (before merge): 85.71 s 4K60 clip, HD + real resolution + 60 FPS. Expect log lines `final spec quality=... -> ... edge=1920 short=0 bitrate=~15.2M`, `resolution ... -> 1088x1936` (or similar 1080p class), `encoder ... request=... -> ~12.2M`, FPS 60 verified, file about 160-165 MB, accepted (no 413). Then a 15-20 s 4K60 clip (expect 2160p if the AVC encoder supports it at 60, else 1080p60), a trimmed range, a 30 fps control, a status, and recipient playback. Send the `[WAEX] MediaQuality` lines if anything differs.

## Original video shown as a normal video: investigation pass 1 (2026-12-17)

- Same branch/PR #191; no code changed. Static findings (private notes in the ignored `Handoff/WAEX_VIDEO_AS_VIDEO_FINDINGS.md`): the MMS4 upload URL generator (`X.7kP`, built in `X.8fZ.A04`) takes the route segment (`video`/`document`) as a plain String argument, separate from the derived keys (`PerformUploadParams` holds them apart), so an upload route swap is technically feasible with one constructor hook. No Aura-specific upload path exists, so the larger original-quality allowance is most likely enforced server side per account. The spec's `videoCodecType` supports AV1/AVC/HEVC/VP9, and HEVC is gated by encoder capability and props in `X.7PO` (DualUploadUtil).
- Pending the owner's decision: route swap (account-risk, needs secondary-account test) vs HEVC + exact size-aware rate control under the video cap (native path, lower risk). Nothing implemented.

## HD video quality and the HTTP 413 limit (2026-12-17, revision 3)

- Branch `fix/video-quality-413`, PR #191 targeting `master`. Evidence and rationale: `docs/VIDEO_SIZE_POLICY_2.26.46.82.md`.
- Revision 3 (owner brief "qualidade e transporte de vídeo"): full duration always, no automatic trim, highest quality that fits, single hardware encode, native mechanisms reused.
- **Physical diagnosis of revision 3 (log `Handoff/WAEX_MEDIAQUALITY_DIAG.log`)**: both hooks installed, but the two encodes were 478x850 @1.6 Mbps and 720x1280 @3.0 Mbps (AVC, 60 fps), i.e. the 480p/720p presets. The HD hook only handled tier 3 (the picker's HD toggle), so sends in the default quality never reached it (no `HD profile native` line). The old module forced every spec; revision 3 had narrowed that. Fix: `8bu.A01` tiers 1, 2, 8, 9 (the below-HD presets) are answered with the tier-3 profile (nested call, so the HD policy applies); original (10) and the other special tiers stay native. Every distinct tier seen is logged once (`tier N kept native ...` / `upgraded to the HD profile`).
- **HEVC probe (diagnostic only)**: the encoder MediaFormat is built in `R5e.A00(QgU mime enum, QkB hdr, ..., profile/level flag)`; `RlA` carries no codec, so the spec codec does not reach the encoder directly. Forcing HEVC would mean replacing the mime, dropping the AVC profile/level, and relying on the host's dual-upload variant (`X.7PO`) for recipients without HEVC (WhatsApp Web, old devices); not safe to do blind. The new probe logs `encoder format mime= width= height= bitrate= frame-rate= profile=` and `hevc encoders=`; decide HEVC from that log and a recipient test.
- **Time-limit regression fixed (static)**: the editor shortened the selectable range from `X.8oA.A02` (the size limit also used for the encode budget). `VerifiedEditorDuration` zeroes the file size seen by `VideoComposerViewModel.A00` and `X.8jc.A01` and removes the budget bound of `X.8jc.A00`; status limits and server maximums stay native. Shape-checked; any mismatch rolls back to the native HD profile.
- **Size budget**: `video_limit_size` = worst-case file budget (100..1800, step 20, default 160 MiB). Native `videoLimitMb = floor(budget/1.2)` (observed encoder overshoot 1.238), so the host's `Ru1.A03(limit, realDuration)` lowers the bitrate only when the clip would not fit; clips that fit keep the source bitrate. Real resolution/FPS, intermediate sizes and original-quality tiers unchanged.
- HEVC/AV1/dual upload: the host already picks HEVC (`X.7o7`) under server-controlled props with a compatibility variant (`X.7PO`); the owner's encodes were AVC. Not forced (needs recipient evidence). AV1: no verified path.
- Pre-upload size verification: no confirmed extension point yet (candidate: `C9VQ.DTB` output validators); not implemented.
- Validation: `VerifiedVideoQualityTest`, `VerifiedEditorDurationTest`, FPS tests pass; inventory and anchor census pass. Unrelated local Windows theme failures remain; PR CI is the arbiter. Nothing validated on a device.
- Physical test (do not merge before): (1) 85.71 s vertical 4K60 clip, HD + real resolution + 60 FPS: the editor must offer the full range; expect an encode near 15 Mbps and a file well under 190 MB; send the `[WAEX] MediaQuality` log lines (`HD profile native ... budget=`, `editor duration decoupled`) if anything fails. (2) A short 4K60 clip: expect source-like bitrate, no reduction. (3) A 30 FPS control and HD off (native). (4) Recipient on the official app: playback, audio sync, orientation, colors.
- Transport (P2): the document route remains an investigation only (see `Handoff/WAEX_VIDEO_AS_VIDEO_FINDINGS.md`, private); not implemented, no entitlement simulated.
- Earlier findings that still hold: the server enforces the limit per media category (video refused at 273 MB, document accepted at 1.28 GB); the only native larger-limit route is the entitlement-gated original quality; "Express" is hash reuse.
## Composer motion follow-up (2026-12-19)

PR #192 on `feat/conversation-clear-glass-controls`. The supplied recording shows stationary glass during native icon motion and a diameter change after camera removal. Use 48dp decorations on ordinary rows, keep multiline height and track the clip and camera from pre-draw. The legacy animation clock is a fallback inferred from the video, pending device confirmation. Native hit targets and recorder are unchanged. Nine geometry methods passed in a standalone Java harness. Check CI and test typing, deleting, multiline, reply and recording with the preview before merging.

## Liquid Glass material layers and segmented chat chrome (2026-12-18)

Branch `feat/conversation-clear-glass-controls`, draft PR #192 (preview only, no release). Full notes and the physical test list are in [docs/LIQUID_GLASS_CLEAR_CONTROLS_2026-12-18.md](docs/LIQUID_GLASS_CLEAR_CONTROLS_2026-12-18.md).

- **P0 (capture fidelity).** Static analysis found no path that makes glass bubbles native inside the header or composer capture. Rows re-record on their own canvas and the capture replays their nodes. No guard was changed, and the PR #180 fix was kept. Device proof uses the `WAEXPaneRaw`/`WAEXPaneBlur` log tags and the `Native.CAPTURE` counters, all NOT_TESTED.
- **P1 (material layers).** There is a global layer and one layer per role for 12 parameters, under `liquid_glass_material_<layer>_<param>`.
  - Missing keys inherit, so the default output is unchanged.
  - Values are read once per resume. `Params.key()`, capture padding and `LiveBudget` follow the effective blur.
  - Bubbles accept every parameter except blur, because they share one pre-blurred texture.
  - The Clear / iOS-inspired profile changes only the header and composer, and can be restored exactly.
- **P2/P3 (segmented chrome).** Off by default, under `liquid_glass_segmented_chrome`.
  - Header: Back circle, contact capsule and actions capsule, using translations and clips only. The fallback restores them.
  - Composer: a text capsule plus attach and camera circles, in the typing state only.
  - FMX, search, recorder and reply keep the single capsule.
- **Dark veil investigation (device, 2026-12-18).** WhatsApp 2.26.46.82 on SM-S938B with preview `c23bfa20`: `conversation_background` bounds were y=128–3120 and cover the header. This contradicts the rationale for commit `aa43e30d`; its projected-underlay change is unverified and must not be presented as a confirmed fix. RAW, BLURRED and FINAL screenshots were compared, but scrolling between captures and refraction prevent a definitive pixel-level attribution. The blur visibly reduces wallpaper detail. A later capture log on the same preview reports effective header material `blur=20.0,dynamic_light=1.0,dispersion=0.05` with no tint override: tint inherits the legacy opacity-controlled wash, so a zero-position slider alone does not establish zero tint. Top-wash also remains independent. After explicitly setting header tint to 0% Custom, device logs confirmed `tint=0.0` and the user confirmed that the header looks correct. The settings editor now displays the opacity-derived inherited tint at its actual value rather than positioning the slider at zero. Diagnostic properties are cleared and temporary screenshots were deleted. No physical test of `aa43e30d` has been performed.
- **Next dark-veil step.** Use a fixed synthetic background and verify actual effective per-role tint, top wash, blur and refraction on the installed build, comparing stages without moving content. Determine whether the projected-underlay change is needed before claiming a fix. Do not retain private chat screenshots.
- **Limitations.** Long names are clipped at the capsule edge, not re-ellipsized. Clear values are uncalibrated. Six panes may stress `LiveBudget` on slower GPUs. AGENTS.md asks for non-draft PRs, but this handoff asked for a draft.
- **Next steps.** Run the five physical checks in the doc on 2.26.46.82. Calibrate Clear against iOS 26. Decide whether segmentation should move native views rather than translate them.

## PR #186 target DEX correction (2026-12-14 UTC)

This supersedes the initial single-long timestamp rule and the previously deferred call-push item. The consumer base and all twelve split SHA-256 values matched docs/compatibility/offline-target.json. Only the 2.26.46.82 base was re-inspected. No other build or device result is implied.

- The edit anchor has one writer, X.1BY.A01(X.1D4). Its static call X.Gjh.A00(X.1D4) returns X.HGF. The writer loads edited_timestamp at code-unit 46, reads A01:J at 48 and calls ContentValues.put at 54. It loads sender_timestamp at 57, reads A02:J at 59 and calls put at 65. A00 is an int. A unique-long-only selector would reject the actual host. Require the verified classes.dex digest and both referenced fields for this layout. Other layouts retain the unique candidate rule. The duplicate getter invocation was removed. Test edits across restart on both controls.
- The exact push constant CallingIncomingPushObserver/postPushPayloadWithPing had one method in 15 DEX files, X.HQD.BjP(X.Ggm,String,Map), instance void. The same method reads push_payload and handles the incoming call observer. When DND is enabled, require the matching classes9.dex digest and exact method signature. Otherwise retain just the prior handler. Compare a foreground call and a background push with DND off and on.
- Both runtime digest checks passed against the supplied base, and rejected wrong digests and missing entries. A separate bytecode reader reproduced 170 of the 172 recorded anchor counts. For substring matches it counted 15,682 methods for comma versus 15,677 in the fixture, and 4,662 for read versus 4,661. Exact counts agreed for both. Neither is used to select the two profiled members. No fixture was overwritten. The official live dexdump check still requires Android build tools and the matching control APK.

## PR #186 follow-up on audit/community-dec13 (2026-12-14 UTC)

The [review register](docs/upstream-2026-12-13.csv) supersedes the initial December 13 triage. All 210 source SHAs have a disposition. ADAPTED counts upstream contributions, including overlapping contributions to one implementation. KEEP_LOCAL retains an intentional Community difference. EQUIVALENT covers only the behavior named in that row. MERGE_REVIEW counts merge nodes separately. Candidate paths are name matches, not the implementation inventory. Use the PR diff for actual changes. Each source link carries its original authorship and license. The implementation is Community Java, with no upstream binary or runtime import.

- 7ba317a added APK loss recovery, inherited preference hooks, tab and timestamp fixes, status tap selection, preview cancellation, profile save admission, proximity lock handling and row-binding guards. Its Android checks passed. The follow-up changes contact lookup so that a cold or unavailable database does not count as proof of an unsaved caller. A call can ring while contacts are unavailable in ONLY_UNKNOWN mode. Explicit rules still take precedence for identified phone contacts.
- The provider client closes unstable handles without replay. MenuHome requires acknowledged writes and matching reads before restart. Private contact editing retains unrelated JSON fields. Structural misses are cached for RecoverDeleteForMe, and an ambiguous contact display name cannot disable the other contact accessors. The companion updater verifies same-UID profile scope and stages a unique non-world-writable file. No new root operation or change to signature, digest or downgrade policy.
- Local checks include the provider harness with failed acquisition, dead binder and denied secret writes, both database migration suites, Glass and composer regression scripts, inventory, anchor census and Java selector tests. Android results are attached to the exact head in GitHub Actions. All physical cases are NOT_TESTED. No new host approval.
- Deferred technical work covers pending status transfer and temporary file ownership (71f2a15, 089cbf3), extra locked-chat surfaces (1027217, 05338d5), and 2.26.48 (c380b07). Obtain matched host fixtures for these paths. Current downloads require local host media. No alternate downloader, speculative push hook, or support-list change. Optional features such as Seen Trace, cross-clone export, extra Tasker broadcasts and theme replacement remain separate decisions.

### Acceptance on 2.26.38.74 and 2.26.46.82

1. Cold start and restart. Toggle Ghost, DND, Freeze and Hide Delivered individually. Confirm a failed provider write never restarts the host. Check saved numeric names, LID-only contacts, an unknown caller and calls during startup.
2. Use synthetic direct/group messages and two consenting peers. Compare delivery, read, played and status after reconnect. Test repeated edits, revoke history, double taps after scrolling and rebind, and VO1 menu on first open.
3. Open a preview, dismiss while loading, switch status before tapping Download and verify media identity. Check profile double taps, voice playback and call proximity, HD disabled and enabled, actual 60 FPS, the existing viewer and gallery.
4. Verify explicit hidden Updates with IGStatus, Groups navigation and Glass. Test only a verified upgrade in a disposable work profile when testing the optional root updater. Never use a production downgrade as a test.

## Selective upstream review (2026-12-13)

PR #186 on `audit/community-dec13` from 9198c51b, review only. [Commit inventory](docs/upstream-2026-12-13.csv) covers WaEnhancerX main..nightly (122), Waenhancer-Dev 6c4ee436 inclusive through 88f9e7dc (86, intentionally overlaps November ports), and both archived Mubashar commits. Entries are triage, not proof of parity. Symbols and same-name path hints come from first-parent patches and filename matching. Patch equivalents use stable patch IDs. Merge resolution and semantic duplicates still need review. ADAPTED refers to this branch, PRIOR_SCOPE only to the documented subset.

- Dev4Mod bfcefa1b and Obegg 4823ecaa (GPL-3.0). Resolve a single referenced instance long instead of A00. Reject ambiguity at feature installation. Scope property 14447 to video and restore its previous state on installation failure.
- TheKillerMax deb48b7f and 570366 (Apache-2.0). Independent Community implementations of unknown played protection and status failure redaction. No upstream files imported. Unknown type may withhold unrelated played receipts when any played privacy option is on. Known types retain existing policy. Missing keys or phone JIDs skip history writes after suppression. Check LID-only records on device.
- Local checks passed: Java syntax, inventory (70 registrations, 2754 sites), 11 policy and selector tests via a temporary Java assertion runner, 5 migration tests and 16 compatibility tests (one skipped). Gradle distribution unreachable locally. See PR Actions for Android build, unit tests and lint.
- Physical NOT_TESTED on both consumer builds (2.26.38.74 and 2.26.46.82). Verify edit chronology after restart, negative ambiguous field fixture, HD off/on plus rollback and actual frame cadence, status provider denial without paths in logs, and peer played state with audio/once/Ghost on and off across reconnect. No Business or new version claim. Next review unresolved JID and history collisions, pending status ownership and replaced APK cache recovery. Preserve current runtime, private storage and Glass.

## Media viewer redesign & View Once thumbnail integration (2026-12-11)

- Viewer polish on the same branch and PR #185: the before/after menu references in the ignored `Handoff/` folder show an edge-flush black popup in Community and an inset charcoal surface in WhatsApp. The viewer theme now styles the existing anchored platform menu with rounded corners, exterior inset and row padding. Trash and restore keep their existing handlers for both photos and videos.
- The scrubber keeps the platform `SeekBar` and its seek listeners. Both drawable layers now have explicit centered 2 dp bounds, with green played progress, a translucent neutral remainder and a 9 dp circular thumb. Playback, timestamps, speed, video sizing and transitions follow their existing paths.
- Physical acceptance: compare the track at zero, mid-video and completion, drag it while playing and paused, toggle controls, and open the overflow on both media types. Check edge spacing, ripple, accessibility focus, and trash/restore.
- Full local Windows test attempt ran 928 tests with 24 failures in restore, bubble/theme, capture and optical tests outside the viewer changes. The offline lint attempt could not resolve AndroidX instrumentation or AGP lint dependencies. PR CI runs the full checks on Linux and can issue the official signed preview after its test gate passes.
- Final `:app:assembleWhatsappDebug` passed together with all 5 `ViewerPresentationAndDurationTest` cases. `aapt2` confirmed the packaged viewer popup style and `apksigner` verified the local debug signature. The APK is at `app/build/outputs/apk/whatsapp/debug/WaEnhancerCommunity-v1.8.0-alpha1_debug.apk` (SHA-256 `4C0409D44682565430BE127DCAB7BA23BE72201E6080467FD529A2B4CEE619AD`). Device acceptance remains pending.

- Branch `feat/media-viewer-redesign`, PR #185 targeting `master` (synced with `master@13d3bbf8` after PR #184 merged). Preserves all PR #184 changes intact; does not modify conversation bubble replacement.
- `.gitignore`: added `Handoff/` so local visual reference screenshots are never committed or pushed.
- Technology choice (video player): evaluated AndroidX Media3/ExoPlayer vs Android platform `MediaPlayer` + custom `AspectFitTextureView`. Selected `MediaPlayer` + `AspectFitTextureView` to avoid adding ~2 MB of new dependencies/offline Maven risk while supporting private `ParcelFileDescriptor` streaming (zero temporary public copies), native `PlaybackParams` speed control (`1.0x`/`1.5x`/`2.0x`/`0.5x`), exact proportional viewport fitting for low-res and high-res videos, and zero `SurfaceView` Z-order artifacts behind overlaid controls.
- Changes:
  - `LibrarySchema` (v5): non-destructive `ALTER TABLE blobs ADD COLUMN duration_ms INTEGER NOT NULL DEFAULT 0`.
  - `LibraryItem`, `MediaLibrary`, `LibraryBackup`, `AndroidDecodeProbe`, `MediaLibraryProvider`: extract and persist video duration on import (`DecodeProbe.durationMs`), expose `updateBlobDuration()` for lazy backfill of pre-existing videos, round-trip `durationMs` in backups, and include `durations[]` in `MediaLibraryProvider.listChat()`.
  - `ViewerPresentation` (pure Java, JVM-tested): `fitSize()`, `formatThumbDuration()` (`0:05`, `0:25`, `1:32`, `1:02:15`), `formatPlayerTime()` (`00:03`, `00:13`), `nextPlaybackSpeed()` / `formatSpeed()`, and `senderLabel()` ("You"/"Você" for own messages, contact display name, or clean phone fallback without raw JIDs).
  - `ViewOnceGalleryTab` & `LibraryGridAdapter`: replaced `"▶"` / centered play icon with WhatsApp-native bottom-left white vector video-camera glyph + formatted duration over a subtle bottom gradient scrim, with lazy cached duration backfill and recycle-safe binding; `ViewOnceGalleryTab` now passes the resolved contact name when opening the viewer.
  - `GalleryExportHelper`: shared authorized "Save to gallery" export used by both `MediaLibraryActivity` and `LibraryViewerActivity` (reusing `GallerySaver` and `GalleryAlbums`).
  - `LibraryViewerActivity`, `Theme.WaEnhancer.MediaViewer`, 6 vector drawables (`ic_viewer_*`), EN + pt-BR strings: full-screen black edge-to-edge viewer with translucent top bar (back, sender name, original date/time + collection counter, Save to gallery, overflow menu), overlaid caption below media (preserving newlines/Unicode/scrolling), centered 64dp circular play/pause/replay button, WhatsApp-green (`#25D366`) interactive scrubber with elapsed/total timestamps and `1.0x` playback speed control, coordinated single-tap immersive toggle with system bars + 3s auto-hide during playback, preserved pinch/double-tap zoom & horizontal swipe, proper `MediaPlayer` lifecycle/release, and short scale+alpha enter/exit transitions without intermediate gallery flash.
  - `tools/compatibility/dependencies.json`: updated via `inventory.py --update`.
- PR #185 review follow-up (both P2 Codex findings verified and fixed):
  - `LibraryViewerActivity`: restored `AudioManager` audio-focus handling (`AUDIOFOCUS_GAIN` via `AudioFocusRequest` on API 26+ with legacy fallback, pausing on `AUDIOFOCUS_LOSS`/`AUDIOFOCUS_LOSS_TRANSIENT`, ducking on `AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK`, abandoning on pause/completion/release).
  - `ViewerPresentation.senderLabel()`: distinguishes group chats (`@g.us`) from direct chats so group items resolve the sending participant from `senderJid` instead of reusing the group's `chatTitle` (matching owner preference and WhatsApp's native convention).
- Pending physical validation:
  - Low-res & high-res vertical/horizontal/square video scaling, orientation changes, scrubber seeking, playback speed (`1.0x`–`2.0x`/`0.5x`), auto-hide & single-tap immersive toggle, zoom & swipe, open/close transitions from chat bubble / View Once tab / library grid, sender names, captions, Save to gallery, and View Once tab video thumbnail durations under fast scrolling.

## View-once bubble metadata & presentation (2026-12-11)

- Branch `fix/view-once-bubble-metadata` from `master@2927ea3f2faae434d032ace14e1c9f0f2f202545`.
- Confirmed static causes:
  1. **Caption loss**: `MediaLibraryHook.autoKeep()` and `importCandidate()` omitted `caption`; `WhatsAppViewOnceCandidates` SQL did not select `m.text_data`; `FMessageWpp.getMessageStr()` returned `""` without falling back to `messageWithMediaMethod`; `MediaLibrary.importMedia()` did not complement missing metadata on `ALREADY_PRESENT`, `RESTORED_FROM_TRASH`, or `REPAIRED`.
  2. **Missing view-once indicator**: `presentAsMediaBubble()` painted only `RoundedCopyDrawable` with no view-once badge, and `MediaLibraryProvider.lookup()` / `InlineBinder.Answer` did not pass `view_once` / `view_once_known` / `mediaKind` / `caption` / `message_timestamp`.
  3. **Missing original timestamp**: `aapt2` dump of WhatsApp 2.26.46.82 `res/hvk.xml` and `res/hvj.xml` confirmed that `date_wrapper` (containing `date` and `status`) lives *inside* both `view_once_media_container_large` and `view_once_media_container_small`, so hiding all children of `body` and painting a `ViewOverlay` hid and covered the native timestamp and delivery/read ticks.
- Changes:
  - `ImportRequest`: exposed `MAX_CAPTION` and added surrogate-safe `clampCaption()`.
  - `InitialImport.Candidate`: added `caption` field (preserving 7-arg constructor).
  - `MediaLibrary`: added `complementMissingMetadata()` on `ALREADY_PRESENT`, `RESTORED_FROM_TRASH`, and `REPAIRED` without overwriting existing non-empty values; bumps `generation()` when metadata is complemented.
  - `FMessageWpp.getMessageStr()`: falls back to `messageWithMediaMethod` when `messageMethod` returns empty string.
  - `MediaLibraryProvider.lookup()` & `InlineBinder.Answer`: single-call lookup now returns `kinds`, `captions`, `timestamps`, `view_once`, and `view_once_known`.
  - `InlinePresentation`: added pure decision helpers `showViewOnceBadge()`, `resolveMessageTimestamp()`, and `resolveCaption()`.
  - `MediaLibraryHook`: passes `caption` in `autoKeep()`, `importCandidate()`, `WhatsAppViewOnceCandidates` (`m.text_data`), and `keep()` (with `MessageStore.getCurrentMessageByID()` fallback); replaces the overlay-only `VIEW_ONCE_BODY` presentation with a reversible tagged container (`ViewOnceMediaView` + optional caption `TextView` + `MetaStripView`) that preserves rounded corners, draws a discrete top-start circular "1" view-once badge (`ic_viewonce` native drawable with canvas fallback), centers a video play indicator for videos, renders captions below the media inside the bubble, and renders the original message timestamp + cloned native `status` ticks (over a bottom scrim when uncaptioned, or below the caption when captioned). Uses custom `View` subclasses (not `ImageView`/`TextView`) for media/badge/ticks so `AppLiquidGlass.tintTree()` never recolors them, while letting `captionView` adapt to Liquid Glass and light/dark themes.
  - `tools/compatibility/dependencies.json`: updated via `inventory.py --update` for the new `ic_viewonce` resource site in `MediaLibraryHook.java`.
- Validation (offline, Windows):
  - `com.waenhancer.library.core.*`: 119 run, 111 passed (including 8 new tests in `ViewOnceMetadataAndPresentationTest`); the 8 failures are the pre-existing Windows `OUTSIDE_ROOTS` path-root checks in `SecondReviewFixesTest` (5) and `WhatsAppRestoreAndAlbumsTest` (3).
  - `python tools/compatibility/inventory.py --check`: PASS.
  - `python -m unittest tools/compatibility/test_audit.py tools/compatibility/test_anchor_census.py`: 17 tests OK (1 skipped).
  - `python tools/test_bubble_lifecycle.py` & `tools/test_conversation_glass.py`: PASS.
  - `:app:assembleWhatsappDebug`: built local debug APK; PR CI will run full Linux unit tests, lint, and signed release preview APK.
- Pending physical validation:
  - Verify view-once photo & video (with and without caption, incoming & outgoing, light & dark theme, Liquid Glass on & off) on device, including multiline/emoji captions, original timestamp + sent/delivered/blue-read ticks, fast scrolling/recycling with normal media bubbles, long-press selection, and tap-to-open viewer.

## Liquid Glass perimeter (2026-11-29)

- PR [#180](https://github.com/igorcv88/WaEnhancerXCommunity/pull/180), branch `fix/liquid-glass-perimeter`, now integrates `master@0128d63f` with #179. The owner approved the physical test and authorized merging into master and dispatching the stable APK release. The expanded FMX header, compact header and composer use the shared pane. Run the existing PR checks on the combined tree before merging.
- OneMate records padded inputs with exact placement, preserves blur and tint, and applies a bounded refraction band plus local incident lighting. Coverage recovery uses only the same blurred source. The approved navigation body and selected capsule use their existing optical profiles.
- [Audit and physical checks](docs/GLASS_PERIMETER.md) record the reference SHA, observed routes, test commands and the unresolved on-device distinction between source coverage, native clipping and the area outside the composer's silhouette. Full Android checks and preview signing run in existing PR CI.

- **P0 device follow-up on PR #180.** The S25 Ultra showed readable detail inside both left corners with the improved refraction. The previous shader allowed partly transparent blurred pixels to blend over the original sharp list and the View applied another mask. Conversation panes now back the raw replay with the native window/theme colour, let OneMate own final coverage, and resolve the blurred RGB before SRC_OVER. Explicit Classic keeps its separate path. The owner approved the physical result of the signed follow-up. The combined tree is subject to the existing PR checks. See the [three-stage audit and Inspector instructions](docs/GLASS_PERIMETER.md#p0-follow-up-after-the-s25-ultra-screenshots).

## FMX v2 conversation header glass (2026-11-29)

PR [#179](https://github.com/igorcv88/WaEnhancerXCommunity/pull/179), branch `fix/fmx-v2-conversation-glass`, based on master `e481cf8` after #177 and merged by the owner as `0128d63f`. The remaining text records the development and preview history. PR #180 integrates with the merged FMX implementation.

The owner Inspector confirmed a 1440 × 467 fixed card at y=101 outside the list and the toolbar holder. Its upper block (234 px) and lower block (233 px) use flat fills. The existing 1404 × 168 compact capsule overlapped the top block. The native Back, call and menu controls remained in the toolbar.

| Consumer build | Fixed host ID and XML | Upper and lower IDs and XML |
| --- | --- | --- |
| 2.26.38.74 (263807433) | `0x7f0b1561`, `res/g53.xml` | `0x7f0b15c8`, `0x7f0b15b4`, `res/hr5.xml` |
| 2.26.46.82 (264608200) | `0x7f0b1806`, `res/hla.xml` | `0x7f0b1871`, `0x7f0b185d`, `res/h_c.xml` |

The two original bases match the hashes in the port handoff. AAPT2 and binary XML inspection confirmed the fixed FrameLayout with an optional bottom divider, shared upper/lower LinearLayouts, subtitle carousel, profile photo, and action rows. The later layout adds `fmx_v2_info_separator`. Its `fmx_header_stub` inflates the same fixed host (`res/hla.xml`). Both v2 layouts carry business and safety/contact actions with native conditional binding. DEX inspection found different card binders and morph helpers and explicit native visibility/alpha changes and animated clip bounds. Account rollout and the WhatsApp Business app still need physical evidence.

`ConversationGlassPanes` resolves the fixed FMX v2 resource contract out of the list and toolbar. The existing pre-draw samples the clipped block rectangles, accumulated alpha and search ownership. It switches between the compact pane and one FMX decoration pane, which follows the native transformed bounds and explicit clips between the blocks and the fixed host. Capture enters through the existing `GlassPane`, using the message list and wallpaper with identity/ancestry checks at the card boundary and the existing graph guard. Flat backing fills and semantic text/tints are owned only while live glass can present. Original drawables and colors are restored with ownership checks. Native buttons, ripples, photos and badges retain their original styling and input. The FMX path never reserves extra space in the message list. Inspector events are `FMX_HEADER_EXPANDED`, `FMX_HEADER_GLASS`, and `FMX_HEADER_COLLAPSED`. The Inspector allows these three reasons explicitly. Their payloads contain only state, size or reason.

Device test order after installing the signed preview and restarting WhatsApp in the existing LSPosed scope:

1. On 2.26.46.82, open the known FMX conversation at its start with Conversation header glass enabled. Confirm one continuous surface, readable name/subtitle/details and working Back, call, overflow, profile and catalog controls. Check a bright and a dark wallpaper and check both light and dark app themes.
2. Scroll compact → expanded → compact, repeatedly reversing direction mid-transition. Repeat with fast scrolling and with a retained but hidden card. Confirm that the compact pill returns, with no stacked material, layout jump, text flash or list-padding change attributed to FMX.
3. Open and close conversation search from each state. Switch from the FMX chat to a regular chat and back. Leave the activity, re-enter and repeat after disabling and re-enabling only Conversation header glass. Confirm native fills and colours on disable and no stale glass/tints after rebinding.
4. Replay on 2.26.38.74 and on any account variant with the fixed v2 host and safety/contact actions. Capture Inspector events and geometry only. Check Logcat for RenderThread or RenderNode errors and the Inspector for extra capture/transition activity after settling.

Offline validation includes focused JUnit presentation and graph tests plus the repository source and compositor checks. Local Gradle initially failed while downloading its wrapper distribution. The existing PR workflow runs full Android unit tests, lint, compilation and the owner-signed preview job. Physical animation, hardware rendering and controls remain pending on the preview.

### Follow-up from the first device preview

The phone video showed the expanded photo overlapping Back and the expanded glass extending to the window edges. It also showed a dark horizontal strip around the compact/expanded switch. The native flat top and lower fills were restored as soon as the lower block stopped meeting the expanded geometry test, and both verified host layouts contain a separate, initially hidden FMX bottom divider. The video alone does not isolate the drawable responsible for each dark frame.

The expanded panel uses the compact capsule's 6 dp side inset. The upper layout reserves each native toolbar control lane, a top gap and clearance for the avatar's overscan. It measures the name and subtitle inside the available width and restores the native padding on release or rebind. The FMX flat fills and the optional native divider remain suppressed while either glass surface is covering residual native FMX content. A capture gap of up to 160 ms can expose the existing wallpaper before native fills are restored. Search and release clear the ownership immediately. The Inspector can report `state=handoff` during this interval.

Repeat the same slow drag in both directions and hold slightly before the compact switch. Verify the photo and Back have separate bounds, the expanded sides line up with the capsule, and the divider and flat strip stay out of the transition. Include a long contact name and a normal conversation in the device pass.

### Follow-up from the second device video

Preview `1f2446bd` showed discrete changes in the visible header height during a slow drag, an expanded avatar larger relative to its title than in compact mode, and lower rows leading from the window rather than the photo column. The next preview starts the FMX reveal from the compact capsule, follows the progressively clipped lower row, and keeps the whole material from taking on the lower row's fade. Only the FMX pane coalesces animated size and radius captures. It can draw its own recording at the new bounds for up to 32 ms and requests a fresh frame at the end of that interval. New source, wallpaper, theme and session epochs still discard their old recordings.

The expanded avatar uses the measured compact avatar-to-title ratio, up to the native expanded size. The native info label and the first visible action chip align at the avatar's leading edge. Back gets extra space inside its existing hit box. Layout changes are scoped to the native FMX host and restored on detach or disable. Validate the slow drag in both directions, an interrupted drag, horizontal chip scrolling, and a longer title on the signed preview. Physical frame pacing and placement remain open.

### Follow-up from the expanded-header screenshot

Preview `43ce49d6` preserved the accepted FMX transition and spacing on the reported device. The expanded photo was still oversized and visibly clipped. Both verified APKs draw WDSProfilePhoto from its internal size preset. The native `getProfilePhotoSize` and `setProfilePhotoSize` methods use version-specific enum types, while the `SMALL` preset is 40 dp and the former layout's `LARGE` preset is 64 dp in both. The module now uses that semantic setter and keeps the host's native wrap-content measurement for the avatar and its wrapper. An unsupported preset API leaves the original size available. The expanded title is 92% of its original size and the upper row uses at least 10 dp top padding, up from 8 dp. The original size preset and type size are restored when the binding ends. Validate the full circular image, title size and accepted transitions on the next preview.

### Follow-up from the scroll-settle video

Preview `978d325f` reached the intended avatar and title sizes. The recording showed a list jump at an edge and a brief content stutter as the FMX card settled. At full expansion the visual top gap was about 10 dp and the bottom gap about 16 dp. The overflow glyph was about 6 dp closer to its edge than Back. The top now uses the native lower-block bottom gap, with a 16 dp fallback. The standard toolbar end has a 6 dp inset to match the Back reference.

The previous generic padding path could schedule `setSelection` and cancel a draw after interpreting the last visible row as a settled list. FMX conversations leave edge selection to the host and hold the measured compact chrome reservation for the same list and viewport geometry. Native translation no longer feeds into the top reservation. The card avoids reading row alignment while layout is pending and holds its action-menu reservation across native visibility changes. Its 32 ms capture interval now applies when scroll damage arrives at a settled height too. The animated shape still follows each native frame. Test a slow drag and a fling into both conversation edges, settle on the expanded card, then scroll the chip row independently. Physical frame pacing and exact margins still require the device.

## WhatsApp consumer 2.26.46.82 preview (2026-11-27)

- Draft PR [#177](https://github.com/igorcv88/WaEnhancerXCommunity/pull/177), branch `port/whatsapp-2.26.46.82`, based on master `5bf501ce2bb21235a110fc21f1f3611c52ec0dcb`. PR #175 and #176 were merged before this task. The owner explicitly superseded the ready-for-review preference in AGENTS.md. Keep this PR in draft pending physical validation. Merge is blocked by the owner instruction.
- Pinned upstreams WaEnhancerX `9afc43d9582eb7afa84f9ce45eed746252332241`, legacy Mubashar-dev `0b2f729e91aa1b773cf38ead91ba7bdb3ad2392c`, Dev4Mod `1f581f4b76618a810a2ebfd0863c719a3cddaee7`. Adaptations, exclusions, actual tool versions, measured contracts, and physical steps are in [the compatibility report](docs/compatibility/whatsapp-2.26.46.82.md).
- Exact consumer preview target with the ordinary resolver path, unique shared DexKit lookups, and guarded publication of the Groups tab. Preserved the control and existing module data paths.
- Diagnostics now uses an authenticated session-specific provider write. The private snapshot that previously attempted generic put_preference could not reach the private store. Missing/legacy evidence is unknown. Diagnostic exercise state is scoped by the process/session, installed variant and allowed settings fingerprint. Report core misses and optional misses independently.
- Recomputed both input JSONs. Verified 14 APK signatures and manifest/resource identities. Nine L1 queries returned one candidate on each host. Source inventory and physical matrix cover a larger scope, with unmeasured contracts explicitly pending. Android/LSPosed reflection, device L2–L5, and two-endpoint outcomes remain pending. Retain the existing signed-preview CI path.
- First published commit `fa267b5e1cdc8572432387a6a1a2aa2677e02aa1`. The follow-up corrects the SDK PackageInfo field access and reports the exact official-record key and scope. The registry remains empty pending physical evidence.
- Run `python3 tools/compatibility/inventory.py --check` for source-only upstream audits. Use the private CLI workflow for authorized APKs. The APKs, decompiled source and private logs stay outside Git.
- **2026-11-27, consolidated review round** (triage: `docs/compatibility/pr177-triage.md`, `git add -f`): both reviews checked against the code and the two APKs (dexdump/aapt2, not DexKit). Fixed: message-key fallback (positional pick → unique final field, `MessageKeyContract`); tablet stale JID (per-activity intent JIDs, no hash/global delegate cache, Home fails closed); Separate Groups row JID (`A00` is chat info → `getJid()`, `ChatListClassifier`) and all-or-nothing install (`HookTransaction`); MediaPreview video row (assertion anchor unique in both hosts); MediaQuality transcoder removed (inert on control, fatal on target), image/video independent; shared `HostProps`; AntiRevoke install failures reported degraded; Media Library opens the tapped message's chat; CallType launcher by signature shape (log string ambiguous on control, absent on target); cache keyed on host install identity, schema 3, resource ids from the table.
- Diagnostics rewritten: session bound before features with a replayed buffer; loader records loaded/installed/error and a completion marker (absent → UNKNOWN, timeout → DEGRADED); resolver misses attributed per feature; `reached` vs `acted:<path>`; catalog = all 70 loader features (`FeatureManifest`), probes, gates and required paths pinned to sources by tests; list settings in the config fingerprint; official-record key uses a module code digest excluding the catalog (catalog schema 3).
- New L0 census of all 172 string anchors for both APKs (`tools/compatibility/anchor_census.py`, fixture, parameterized tests, CI). `OfflineDexAudit` gained the video-row contract but the DexKit L1 run was **not repeated** this round.
- Local validation (Windows): `:app:testWhatsappDebugUnitTest` 857 tests, 8 failures, all `OUTSIDE_ROOTS` path-root checks in `SecondReviewFixesTest`/`WhatsAppRestoreAndAlbumsTest` (Windows `C:\` roots; untouched files; Linux CI is the reference). Python: census 13 tests (1 live skipped), audit 3, inventory check OK; `tools/test_app_only_runtime.py` fails identically on the pre-change commit under Windows; `test_glass_rim_contrast.py` needs numpy (not in CI).
- **2026-11-27, physical-test round** (owner report and LSPosed log of 2.26.46.82 used as technical input only; details in `docs/compatibility/pr177-triage.md`, "Physical test round"). Each fix below has its cause confirmed in the log and in both DEX files.
  - **Solved and verified offline:**
    - Inherited Activity callbacks: `HostHooks` hooks the nearest declaration, scoped to the requested class (MenuHome, Channels, Others, HomeInlineSearch).
    - Moved About and SettingsTabActivity (`HostClassNames`); SettingsInjector no longer returns silently.
    - Separate Groups and Floating Bottom Bar on the navigation base's concrete implementations (`HostDexContracts.concreteOverrides`). The bar's `setVisibility` was never hooked on either host and now is.
    - Locked-chats getter rule.
    - Message-key type, image-row and prop-getter contracts made unique.
    - HostProps boolean and integer slots are independent.
    - Install states: `INSTALLER_COMPLETED`, `HOOKS_REGISTERED`, `INSTALLED_NO_HOOKS`, degraded, failed and disabled. Separate Groups and MediaQuality report their hook count.
    - The probe waits for the workers after a loader timeout.
    - `HookTransaction` callbacks are gated until commit; an adopted part follows its owner.
    - Inspector PICK uses a generic content rule. The Inspector history has per-purpose quotas, aggregation and subtree export.
    - `test_glass_rim_contrast.py` runs with numpy and executes the branched shader. A real defect was fixed: the glint tail lifted the body.
    - DexKit 2.2.0 L1: 22 contracts on both base APKs, 20 unique and 2 implementation sets.
  - **Changed, effect needs the device:**
    - Media Library bubbles: the conversation adapter is tracked before listeners register, with late adoption. Stage counters: `ConversationItems`, `MediaLibraryRows`.
    - View-once gallery chip: retry, both JID forms, stage codes in `ViewOnceGalleryTab`.
    - Glass silhouette row probing.
    - AntiRevoke unsupported statements are logged as value-free shapes. The parser is unchanged until a shape is seen.
  - **Follow-up (device log after `5ac3ea63`):** the floating bar and top-bar button are confirmed working. The view-once bubble and gallery chip stopped at the own-account identity: on 2.26.46.82 MeManager keeps the `PhoneUserJid` inside its `Me` record. `SelfJidPath` resolves this by type on both hosts (dexdump: unique). The conversation chain itself reached `row_dispatched` on the device.
  - **Owner decision:** the APP profile contour is 1.49× the bar's on dark backdrops, below the test's 1.6× (the test reports it). The app-chrome rim adds nothing on pure white.
  - **Not changed by design:** persistence and msgstore. The view-once capture triggers stay as they are (row bind with the file present, viewer open, 10-minute sweep). The 1,262 `without_file` candidates in the device log are messages whose media WhatsApp no longer has; they cannot be recovered offline.
  - **Validation:**
    - Windows unit tests: 885 run, 877 pass; the 8 failures are the known Windows `OUTSIDE_ROOTS` cases.
    - Python: audit 4 tests, census 13 tests, inventory check after `--update`, CI glass tests pass.
    - `test_app_only_runtime` fails on Windows as before.
    - The rim test fails only the owner-decision check.
- **2026-11-28, after v0.0.50:** the owner reported ActivityController failing on 2.26.46.82 with `NoSuchMethodError StatusTemporalRecipientsActivity#onCreate`. The device log already contained it. dexdump: the target class declares no methods, while the control declares `onCreate`. It is now hooked with `HostHooks.hookNearest`. A sweep of every literal-class `findAndHookMethod` on both hosts found no other undeclared target. Branch `fix/status-recipients-oncreate`.
- **2026-11-28, approved and merged on the owner's instruction.** The owner tested 2.26.46.82 physically and approved the port: view once, the media-library bubble injection, the view-once media category, Liquid Glass, the bar and the top-bar button all match 2.26.38.74. Hide Seen was not exercised and is still to be tested. `2.26.46.xx` was added to `supported_versions_wpp` (consumer only). The owner then asked for PR #177 to be merged and a stable release, marked latest, to be dispatched. This supersedes the draft/no-merge constraint below for this PR.
- Still pending, not PASS: device L2–L5 on both hosts, tablet pane switches on control and target, runtime read of flag 19148, out-of-chat strip frame cancel, `loadOriginalMessageKey` structural fallback on the target (core probe), two-endpoint receipts. Full 2.26.46.82 compatibility is **not** declared. Draft, no merge.

## CONTINUATION BRIEF — media library, PR #176 (read this first) — 2026-11-26

A previous session became too long; this section is the complete handoff for the next one.
Detailed history follows in the next section and in `docs/MEDIA_LIBRARY.md` (architecture,
acceptance criteria, test matrix, 18 device checks) and `docs/MEDIA_LIFECYCLE_EVIDENCE.md`
(proven persistence vs unknown WhatsApp lifecycle). `docs/` is git-ignored: always
`git add -f docs/MEDIA_LIBRARY.md docs/MEDIA_LIFECYCLE_EVIDENCE.md`.

### State
- **2026-11-27, owner request "merge everything into master":** #176 merged (master
  `b402232`); #175 (gesture diagnostic, inert unless `debug.waex.bubbletouch` is set) merged
  after merging master into it (no conflicts; 105 suites / 817 tests, 0 failures; 5 CI Python
  checks pass). No open PRs remain. The lines below describe the state before the merge.
- Branch `ccr-83a099f4-9o9kki`, PR #176 (open, ready for review; do NOT merge). Head: the commit
  "Style the View once chip natively; show view-once copies as media bubbles" on top of `4f3a2d2`
  (OPEN items 1 and 2 implemented; signed preview artifact name/expiry: see the PR's latest CI run).
  Previous signed preview `WaEnhancerCommunity-PR176-36b6593c` (run 45889148424) is superseded.
- Local validation of the new head: `:app:testWhatsappDebugUnitTest` 103 suites / 809 tests, 0
  failures (+3 tests in `InlinePresentationTest`); `:app:lintWhatsappDebug` ran, no new issue in
  the changed files (remaining ones there are pre-existing: Recycle/DiscouragedApi/
  ClickableViewAccessibility); `:app:compileWhatsappDebugJavaWithJavac` passes; the 5 CI
  `tools/test_*.py` checks pass. `tools/test_glass_rim_contrast.py` fails identically on the
  unmodified head (shader substring moved; not run by CI) — pre-existing, untouched. No device
  validation by the agent.
- Build env in a fresh container: Android SDK not preinstalled; install cmdline-tools from
  dl.google.com into /root/android-sdk (platforms;android-36, build-tools 35/36), write
  `local.properties` (`sdk.dir=...`, git-ignored). Maven Central returns 429: pass a local
  init script with `-I` that rewrites repo.maven.apache.org to
  `https://maven-central.storage-download.googleapis.com/maven2/` (do not commit it; a global
  ~/.gradle/init.d script was refused by the permission classifier).

### Owner decisions (binding, newest wins)
- Goal: definitive copies that look and behave **exactly like normal received media**. Ignore
  every line of the original brief about preserving ephemeral/view-once behaviour.
- "Keep received view-once" (`media_library_keep_view_once`) **on by default**; automatic keep.
- "Restore into WhatsApp" (`media_library_restore_to_whatsapp`) **on by default**, switchable.
- Manual saves: view-once → `DCIM/WhatsApp View Once`; normal media → `DCIM/WhatsApp`.
- View-once must be separated from normal media: own "View once" chip/tab in WhatsApp's
  per-contact media screen (MediaGalleryActivity).
- First-start import of all available view-once (done: `InitialImport`), then incremental.
- PR: owner asked for draft, later marked it ready themselves; keep as is, never merge.
- pt-BR translations for every new string (`res/values-pt` is Brazilian).
- Owner preference: clinical, direct, no cheerleading. AGENTS.md: English in code/commits/PRs,
  update this handoff each task, report blocked checks honestly.

### Upstream ports merged into master (2026-11-27, owner request)
- After an integrated review, #173 (containing #165–#171) and #172 (patch-identical, empty diff)
  were merged: master `672d2f6`. Record: `docs/UPSTREAM_PORTS_2026-11-22.md` (SHAs, adaptations,
  findings, open device checks). master was then merged into this branch; no conflicts, no
  shared files. #175 (diagnostic) and #176 stay open, not merged.

### Owner device report on df361a3 (2026-11-27) and follow-up
- Owner: view-once copies now replace the bubble in the conversation, stable under fast scrolling;
  the "View once" chip is styled but still oversized and the wrong colour; bug: tapping the bubble
  opened the viewer, but Back returned to the module's library instead of the conversation.
- Fixed: `MediaLibraryActivity.openRequestedItem` finishes the gallery after launching the viewer
  for a direct-open request (grid hidden meanwhile; gallery stays if the item is gone).
- Fixed: chip look is read from rendered native chips (`ChipLook`, `ChipLookTest` 3 tests): inset
  pill (native chips are 48dp touch targets around a smaller pill), sampled fill/outline/content
  colours, checked look from the checked chip, 18dp icon. Device check pending.
- Owner video (2026-11-27): after sending, the list scrolled using the pill's height and the
  enlarged bubble then pushed the newest messages off-screen. Fixed in `MediaLibraryHook`:
  synchronous re-presentation in the bind from `SHOWN` (message → thumbnail key, uuid; bitmaps
  stay in `THUMBNAILS`, now 1/8 heap, decoded copies scaled to their bubble via
  `InlinePresentation.coverScale`); async results that no longer hold are withdrawn; first
  presentation on a list at its bottom scrolls by the growth (`scrollListBy` after layout).
  `selectHost` finds a view-once body before layout. Device check 22.

### DONE (2026-11-26, after 4f3a2d2) — items 1 and 2 below, as planned
- Item 1 (`ViewOnceGalleryTab.styledChip`/`pill`): plain `TextView`, `StateListDrawable` of two
  `GradientDrawable` pills (radius height/2, 1.25dp stroke = text colour @ 0x61, selected fill @
  0x26), template `getCurrentTextColor()` forced to full alpha, template text size + bold, template
  height, 16dp horizontal padding, `ic_viewonce` tinted 20dp + 8dp padding when `Utils.getID` finds
  it; all alpha 0.85 code removed; not a Chip, so WDSChipGroup selection is untouched.
- Item 2 (`MediaLibraryHook.bindRow/attachOverlay/presentAsMediaBubble/BubbleState`,
  `InlinePresentation.presentKeptCopy/lookUpKeptCopy/mediaBubbleSize/selectHost(row,min,viewOnce)`):
  view-once rows look up and present the copy regardless of native availability (after `autoKeep`);
  body resized (260dp capped at 3/4 row width; height by aspect, clamped 140–340dp), visible
  children set INVISIBLE, `RoundedCopyDrawable` (BitmapShader, 8dp AA corners, no badge) in the
  body's ViewOverlay with an OnLayoutChangeListener; `redirectClick` applied to the body. Restore on
  every bind is compare-and-restore (only values still equal to what the module set), so a value
  written by WhatsApp's own bind wins. Not done: 1080 px thumbnails (720 sample already gives a
  short side >= 720 px; kept to stay within the 12 MiB LruCache). Device checks 19–21 added.
- Deviation to confirm on device: bold was used per plan; if WDS chips are medium (500), switch to
  `Typeface.create(tf, 500, false)`.

### OPEN — owner report on the 36b6593 build (screenshot of "All media") — implemented, see DONE
1. **"View once" chip is unstyled** (plain grey text, no outline, no icon, wrong weight/alpha)
   next to WhatsApp's outlined WDS chips (Photos/Videos/Docs/Links/Stickers).
   Cause (`xposed/features/media/ViewOnceGalleryTab.addChip`): native chips are `X.G00`
   (Material/WDS Chip; ChipDrawable draws outline, icon and text itself), so copying
   `getBackground()`/text attributes of the TextView does not reproduce them; we also set
   alpha 0.85. Planned fix (no dependency on obfuscated Chip methods, no ChipGroup selection
   side effects): style our own TextView explicitly — `GradientDrawable` pill (radius =
   height/2, 1–1.5dp stroke in the native text colour at ~35–40% alpha, transparent fill;
   selected: translucent fill), bold typeface from the template, full-alpha
   `template.getCurrentTextColor()`, template `getTextSize()`, start icon = WhatsApp drawable
   `ic_viewonce` (`Utils.getID("ic_viewonce","drawable")`) tinted to the text colour, 20dp,
   drawable padding 8dp, horizontal padding ~16dp, same height/margins as the template, no
   alpha. Keep it out of WDSChipGroup selection logic (consume touch ourselves).
   Alternative considered and rejected: instantiating `X.G00` via its Context constructor
   gives the native look but icon/checked APIs are obfuscated and `setChecked` would fire the
   group's selection callback.
2. **View-once bubbles still show WhatsApp's "1 Photo" pill, not the image.**
   Cause (`MediaLibraryHook.bindRow`): when WhatsApp still has the view-once file
   (`nativeAvailable`), the code only auto-keeps and returns, so nothing is presented; the
   overlay path only runs when the native file is gone, and then draws the copy inside the
   small pill (`view_once_media_container*`, ~432x162 px) with a "Library copy" badge.
   Planned fix:
   - For view-once rows (received and own) present the kept copy whenever it exists,
     regardless of native availability: after `autoKeep(message)` continue to
     `BINDER.resolve` instead of returning (`autoKeep` already calls `forget(key)`). Normal
     media keeps the current rule (native first; restore/overlay only when the file is gone).
   - Make the view-once body look like a normal media bubble: for host kind
     `VIEW_ONCE_BODY`, save and change the host's LayoutParams to a media size (width ≈ 260dp
     capped by the parent, height = width × bitmapH/bitmapW clamped to ~140–340dp), set the
     host's children INVISIBLE (save previous visibility), draw the bitmap via ViewOverlay
     with rounded corners (~8dp clip) and **no badge**; keep overlay bounds in sync with an
     OnLayoutChangeListener. Restore LayoutParams, child visibility and remove the listener in
     `clearOverlay` (every rebind; tokens already guarantee no late decoration).
   - Tap on a view-once row with a copy opens the copy (never WhatsApp's view-once viewer,
     which would consume/expire it): `redirectClick` already saves/restores the listener; apply
     it for view-once rows even when the native file exists.
   - Check `AppLiquidGlass` interaction: it clears the `view_once_media_container_large`
     ColorDrawable fill and tints its texts on glass rows; our resize/overlay must not fight it
     (verify on device with Text Bubbles Liquid Glass on).
   - Thumbnails come from `thumbnail()` sampled to ~720 px; for a large bubble consider 1080.
   - Tests: extend `InlinePresentation` with a pure size computation (aspect, clamps) and a
     decision `presentViewOnce(nativeAvailable, hasCopy, viewOnce)` with JVM tests; device
     checks to add: bubble shows the image while the file still exists and after expiry, tap
     opens the copy, scrolling/recycling never leaves a resized pill on another row.
3. Still unverified on device (see docs checks 10–18): sweep SQL / `jid_map` /
   `message_media.file_path` on WhatsApp 2.26.38.74, FD through `ContentResolver.call`,
   restore recognised by WhatsApp's gallery, View-once chip injection, Liquid Glass unchanged.

### Code map (all under app/src/main/java/com/waenhancer/)
- `library/core/` (pure Java, JVM-tested with real SQLite via sqlite-jdbc): `MediaLibrary`
  (import/lookup/identity/trash/reconcile/sweep state/generation), `LibrarySchema` (v4:
  view_once, view_once_known, chat_aliases), `BlobStore` (content-addressed + quarantine),
  `LibraryLock`, `MediaValidator`, `MediaSniffer`, `ImportPolicy`, `ImportRequest`,
  `LibraryIntegrity` (inspect, ambiguity, verifyBatch, canonicalDump), `InitialImport`,
  `InlineBinder`, `InlinePresentation`, `AccessPolicy`, `WhatsAppRestore` (+journal),
  `WhatsAppMediaPaths`, `PendingPublish`, `GalleryAlbums`, `ChatJids`, `StreamingAead`,
  `LibraryBackup`.
- `library/android/`: `AndroidSql`, `MediaLibraryRuntime` (maintenance, 6h verify),
  `AndroidDecodeProbe`, `GallerySaver`, `GalleryAccess` (tokens).
- `provider/MediaLibraryProvider.java` (ops: import, lookup, gallery_token, state, list_chat,
  confirm_origin, sweep_state, sweep_save; openFile needs `?account=`).
- `library/ui/` gallery/management/viewer; `xposed/features/media/MediaLibraryHook.java`
  (menus, row binding, auto-keep, InitialImport sweep, restore), `ViewOnceGalleryTab.java`,
  `DownloadViewOnce.java` (saves to DCIM/WhatsApp View Once).
- Tests: `app/src/test/java/com/waenhancer/library/core/` (13 suites, ~106 tests; includes
  child-process tests for cross-process concurrency, offline reads and a 48 MiB-heap backup).

### Next steps
1. Owner: install the new signed preview, check device items 19–21 (+ the still-open 10–18).
2. If the view-once row layout differs (body not found, bubble not enlarged, glass artefacts), ask
   for an LSPosed log + inspector trace of a view-once row (`conversation_row_*` containing
   `view_once_media_container*`).

## Persistent local media library — 2026-11-26 (branch `ccr-83a099f4-9o9kki`, draft [PR #176](https://github.com/igorcv88/WaEnhancerXCommunity/pull/176))

Owner request: a persistent private library for own media and explicitly authorised copies, with deterministic chat association, inline presentation, viewer and per-contact gallery, independent of WhatsApp's cache; received ephemeral behaviour preserved; no automatic capture or expiry neutralisation. Baseline facts supplied by the owner (not re-measured here): master `acc231d`, installed `0.0.50+pr175.111c1eec`, WhatsApp 2.26.38.74 (263807433), Galaxy S25 Ultra / Android 17; Unlimited View Once has no independent storage, old messages show native "Photo expired", Download View Once exports only on tap; no fixed expiry period proven.

Implemented (details, invariants and test matrix: `docs/MEDIA_LIBRARY.md`):
- `library/core` (pure Java): `Sql`, `LibrarySchema` (v1, transactional steps, integrity + row-count checks, newer schema refused), `BlobStore` (SHA-256 content addressing, staging, fsync, atomic rename, re-verification before reuse, free-space reserve), `LibraryLock` (thread + `FileLock`), `MediaLibrary` (idempotent import, quota after dedup, LID/phone identity, account/flavour isolation, trash → purge, reconciliation), `ImportPolicy` (own media / explicit conventional media only; received view-once and others' status refused), `MediaSniffer`, `StreamingAead` + `LibraryBackup` (chunked AES-256-GCM, streaming export, two-phase restore, merge), `InlinePresentation`.
- Android: `AndroidSql`, `MediaLibraryRuntime` (files/ + databases/, one reconcile/purge per process), `GalleryAccess` tokens, exported `MediaLibraryProvider` (`import` via WhatsApp-opened read-only FD, `lookup`, `gallery_token`, read-only `openFile`; UID-checked, flavour from UID), `MediaLibraryActivity` (+ exported token-gated alias `ChatMediaGallery`), `LibraryViewerActivity`.
- WhatsApp: `MediaLibraryHook` (public pref `media_library`, default off): media-viewer menu "Keep in library" (same resolver as Download View Once), conversation menu "Media library" (`loadBlueOnReplayCreateMenuConversationMethod`), `ViewOverlay` copy on the native thumbnail when WhatsApp's file is gone.
- Settings: `media_library` switch (module + embedded), `media_library_open` entry; schema/FeatureCatalog/strings (English only; other locales fall back — 50 new `MissingTranslation` lint errors, same pattern as the 641 pre-existing ones).
- Not changed: `DeletedMediaVault`, `FullBackupManager` format, `ViewOnce`, `DownloadViewOnce`, `AppLiquidGlass`, `msgstore.db`.

Decisions taken under the request's own constraints (owner may revisit): received view-once is excluded from import and overlay entirely (keeping it would neutralise expiry); native "Media, links and docs" integration not implemented (no demonstrable compatibility without writing `msgstore.db` or hooking unverified obfuscated adapters) — own gallery from the conversation menu instead; library backup is a separate `.waexlib` format, not part of the existing full backup.

Validation in this container (Android SDK 36 installed in-session; Maven Central 429 → local-only init script pointing to Google's Maven Central mirror, not committed): `:app:testWhatsappDebugUnitTest` **97 suites / 750 tests, 0 failures** (master baseline 90 / 700); new 7 suites / 50 tests incl. a second-OS-process concurrency test and a 160 MiB export/restore under `-Xmx48m`; two deliberate mutations (quota before dedup, no import lock) each failed the expected test, then reverted. `:app:lintWhatsappDebug` ran (abortOnError=false; new files: only 3 warnings fixed/accepted). `:app:compileWhatsappDebugJavaWithJavac` passed. `tools/test_app_only_runtime.py`, `test_glass_probe.py`, `test_conversation_glass.py`, `test_composer_backing.py`, `test_composer_finishing.py` pass. No device, no APK installed, no LSPosed run.

Device validation pending (see the 9-item list in `docs/MEDIA_LIBRARY.md`): hook installation on 2.26.38.74, menu presence/absence per message type, FD through `ContentResolver.call`, gallery scoping, inline overlay + recycling + long-press, Liquid Glass Text Bubbles unchanged, video playback, multi-GB backup and interrupted import recovery, `getMyUserJid` resolution.

Follow-up 2026-11-26 (owner screenshot of "Photo expired" on a received view-once; owner chose "Automatic keep" and "Restore into WhatsApp"):
- Diagnosis (superseded, see below): the cause of WhatsApp's "Photo expired" is **not** established; see `docs/MEDIA_LIFECYCLE_EVIDENCE.md`. Proven only: the 512 MiB limit is `DeletedMediaVault`'s and never deletes; no module code ages out media.
- `MediaLibraryPersistenceTest` (6): 1 day–2 years with restarts/deep reconcile, ~600 MiB library, full quota/device never evicting, trash-only expiry, backup restored years later.
- `ImportPolicy`: new basis `auto_view_once` behind module-read switch `media_library_keep_view_once` (schema + both settings screens). Status posts still refused; normal media still needs a tap.
- `MediaLibraryHook`: auto-keep on row bind, view-once viewer, and a read-only msgstore sweep (newest 300, 20 s after start); expired view-once rows show the copy and a tap opens it (saved/restored click listener); normal media restored into WhatsApp's recorded path (`WhatsAppMediaPaths`).
- `ViewOnceKeepAndRestoreTest` (5). Full suite 99 suites / 761 tests, 0 failures.
- Device checks 10–11 added in `docs/MEDIA_LIBRARY.md`; the sweep SQL and view-once file paths are unverified on 2.26.38.74.

Independent review follow-up 2026-11-26 (owner: ignore every brief line about ephemeral behaviour; goal is definitive media behaving like normal received media; keep PR draft, no merge):
- `docs/MEDIA_LIBRARY.md` was never committed: `.gitignore` ignores `docs/` and earlier commits used `git add -A`. Now force-added, with the new `docs/MEDIA_LIFECYCLE_EVIDENCE.md` (proven persistence vs unknown WhatsApp lifecycle).
- Account in every key/operation: provider `lookup`/`gallery_token` require `own_jid`; `openFile` requires `?account=` and `AccessPolicy.mayRead` (package from UID + account); hook attempt sets, lookup cache and thumbnail keys include package + account. Limit documented: accounts inside one package share a UID, so the account is asserted, not authenticated.
- `InlineBinder`: token per row bind including non-media binds (fixes a real bug: the old code returned before re-tagging non-media rows, so a late callback could decorate a recycled text row); answers keyed by state token = persisted `MediaLibrary.generation()` + provider settings; thumbnails keyed by account + item + SHA-256; account/flavour change clears answers.
- Inline host no longer needs a native thumbnail (`InlinePresentation.selectHost`: thumbnail → view-once body → media frame; never the whole bubble); tap redirect for all hosts with original listener restored on rebind.
- Native gallery: normal media via restore-into-WhatsApp; view-once cannot appear natively without changing WhatsApp data (analysis in MEDIA_LIBRARY.md). `media_library_keep_view_once` now defaults to on.
- pt-BR: all 53 new strings in `values-pt` (Brazilian; used for pt-BR), placeholders checked.
- Tests: `InlineBinderTest` (12, incl. delayed/racing callbacks, invalidation, account/flavour, access policy), host-selection tests, offline fresh-process test. Mutation check (no token for non-media binds; cache ignoring state) failed 6 tests, reverted. Full: **100 suites / 776 tests, 0 failures**; lint ran (new: 53 MissingTranslation for non-pt locales, pre-existing pattern); 5 Python checks pass; debug compile passes.

Second review + owner feedback 2026-11-26 (owner: view-once separate from normal media; own "View once" tab in WhatsApp's media screen; manual saves to Pictures/View Once vs DCIM/WhatsApp; inspector trace of MediaGalleryActivity supplied):
- Restore into WhatsApp is now a separate switch `media_library_restore_to_whatsapp`, **off by default**, logic in `WhatsAppRestore` with file-level tests (off ⇒ nothing, exact bytes, never overwrite, never view-once, user-cleared refusal, roots/traversal, interrupted copy). Risks documented; native recognition unproven.
- Doc inconsistency fixed (keep-view-once is on by default).
- Schema 2: `items.view_once` (migration from 1 tested); provider `list_chat` by origin; `ViewOnceGalleryTab` adds a "View once" chip to MediaGalleryActivity (chip_layout / media_hub_fragment_container).
- `GallerySaver` + `GalleryAlbums`: module "Save to gallery" (view-once → Pictures/View Once, normal → DCIM/WhatsApp); Download View Once → Pictures/View Once on Android 10+ with old folder fallback.
- Full: 101 suites / 784 tests, 0 failures; lint ran; device checks 14–15 added.

Owner correction 2026-11-26: "Restore into WhatsApp" is **on by default** (XML + hook default true; can be turned off); manual view-once save album is `DCIM/WhatsApp View Once` (was Pictures/View Once). Normal media stays `DCIM/WhatsApp`.

Third review 2026-11-26 (code findings): restore now publishes with a hard link or exclusive create (never `renameTo`), unique temp names, journal + `WhatsAppRestore.recover` at hook start; `PendingPublish` (publish after close, `update()==1` checked, delete on failure) behind `GallerySaver`; schema 3 `view_once_known` + `confirmOrigin`/provider `confirm_origin` instead of basis-only inference. New `SecondReviewFixesTest` (10); mutations (replacing rename, publish before close) failed 5 tests. The concurrency test exposed a real `mkdirs()` race (fixed). Full: 102 suites / 794 tests, 0 failures, twice.

Acceptance criteria + first-run import 2026-11-26 (review: complete validation, periodic SHA-256, ambiguity detection, orphan reports, JID/LID/update/backup tests, joint backup; owner: first-start import of all available view-once like the SQL optimisation): `MediaValidator` + `AndroidDecodeProbe` (`INCOMPLETE_MEDIA`); `LibraryIntegrity` (inspect, ambiguity groups, resolveIdentical/resolveKeeping, verifyBatch, canonicalDump); schema 4 `chat_aliases`, alias-aware identity, `AMBIGUOUS`; reconcile quarantines instead of deleting; backup carries aliases + limit; `InitialImport` + hook sweep with `jid_map`, provider `sweep_state`/`sweep_save`; Verify screen shows the report. `AcceptanceCriteriaTest` (12). Mutations (no validation, delete orphans, pick-first) failed 6 tests. Full: 103 suites / 806 tests, 0 failures. Device checks 16–18.

Next steps: install the CI-signed preview, enable Media library, run the device checklist; if the FD is stripped by `call`, switch import to a provider `openFile("w")` pipe; add pt-BR strings if wanted.

## Detached media timestamps, view-once download and conversation status — 2026-11-11

Owner-supplied screen recording `91648.mp4` and metadata-only Element Inspector traces show three distinct paths on WhatsApp for Galaxy S25 Ultra / Android 17: `conversation_row_sticker > sticker_root > date_wrapper` carries its *own* `NinePatchDrawable` background and time/status children; incoming `X.Dr5 > main_layout > view_once_media_container_large` includes a native `ColorDrawable` inner fill, download label `view_once_media_type_large`, icon `view_once_control_icon`, and (on receipt) an **unregistered** `NinePatchDrawable` of 432x162 drawn while that view is the native draw host; the typing/recording indicator appears in header `conversation_contact_status` (`TextEmojiLabel`) under `conversation_contact_status_holder`. The last capture also shows `contrast_held=148` and `contrast_restored=2`, consistent with continuing native re-records; it is not proof of another app-wide wallpaper-source error.

Branch `fix/bubble-media-date-viewonce-20261111`, based on `master@be1122a` (PR #155 merged). In `AppLiquidGlass`, the native timestamp drawable factory already resolved by `BubbleColors` now records side metadata, including unique cached `ConstantState` copies. A `date_wrapper` callback-owning drawable is rendered by the same `NativeBubbleGlass` and wallpaper source, scoped to a verified native conversation row and to the user's bubble-side switch, without replacing WhatsApp's drawable. The separately drawn view-once nine-patch can use that renderer when its native host is exactly the named view-once container and the `main_layout` is clearly anchored to the incoming/outgoing side of a known conversation row; ambiguous geometry stays native. Both paths preserve native output on failure and emit bounded success evidence (`detached-date-glass`, `view-once-glass`). Newly bound view-once labels/icons and detached date/status are tinted before their own draw. The view-once ColorDrawable fill is cleared immediately before the specific view draws, rather than waiting for a posted row sync, with the latest native color retained for restoration.

`ConversationGlassPanes` now follows the contact-title foreground for the `conversation_contact_status` label (84% alpha) and its *compound* drawable tint while header glass is enabled. Native text and compound tint are preserved and restored when disabled. The Inspector does **not** say whether the typing/recording glyph is a compound drawable or an inline ImageSpan/custom drawable, so glyph adaptation remains partly device-unverified; no message/contact text is logged. Bubble, native recorders, app-wide images and IME layout are unchanged.

Regression assertions added to `BubbleGlassStabilityTest`, including scope, native fallback, first-draw ColorDrawable clearing, label/icon tint, and header state restoration. Local Gradle `8.14.5` cannot download from `services.gradle.org` in this workspace (network unreachable), so **no local Java compilation, unit suite, lint, APK or device test has completed**. Use the automatic read-only PR CI (no signed preview dispatch), then ask the owner for physical on-device checks before merging. Specifically: scroll over stickers/emoji and view-once received/downloaded/opened, compare time/status, and check both bubble directions and the incoming-only/outgoing-only switch; exercise typing/recording status and header switch off/on, confirming the native style restores. If the glyph itself remains native, obtain the glyph's class/span/compound-drawable metadata and restrict the subsequent hook to that actual contract. No manually signed preview/release workflow may be dispatched without the owner's explicit request.

## Automatic pull request validation — 2026-11-04

The owner explicitly re-authorized automatic CI in public repositories. Branch `ci/restore-pr-validation-20261104` adds `.github/workflows/pr-ci.yml`, triggered by `pull_request` and `workflow_dispatch`, with read-only repository permissions. It runs existing Python smoke/regression scripts, `:app:testWhatsappDebugUnitTest`, `:app:lintWhatsappDebug` and `:app:assembleWhatsappDebug`, without release signing secrets or release publication. The manual official release and manually dispatched signed PR preview workflows are unchanged. `AGENTS.md` and `ARCHITECTURE.md` document this distinction.

Validation: workflow syntax and task names were reviewed against existing manual preview and Gradle setup; no runner has completed yet. Next steps: inspect the first PR check run, fix environment or baseline failures in this branch, and merge only at the owner's direction. Android runtime and signing identity still need physical/manual preview validation.

## Inline home search native list reroute — 2026-11-04 (new follow-up after merged [PR #153](https://github.com/igorcv88/WaEnhancerXCommunity/pull/153), branch `fix/home-inline-list-search-20261104`)

The user tested the corrected PR #153 APK. Screenshot `88490.png` confirms one clean editable search label and the previously reported UI/toggle corrections; entering a known name still leaves the entire home chat list unfiltered. The attached `WAEX_INLINE_SEARCH.txt` has six lines: `pill-bound nativeTextCount=0` twice, `icon-toggle state=open`, then `query-refresh queryLength=2 filterCount=0` and `query-refresh queryLength=4 filterCount=0`. No `native-filter-seen` event occurred. **This directly rules out using the old conversations `Filter.performFiltering` callback as an active refresh path during this reproduction.** It does not establish that the alternative native list method is called on each adapter rebind.

Added a version-aware second path based on `Unobfuscator.loadTabFragmentMethod`: it targets the no-argument `List` method on `com.whatsapp.conversationslist.ConversationsFragment`, already hooked by the existing `SeparateGroup` feature. On a nonempty inline query it returns a filtered copy of the native chat list, decoding the same `A00`/`A01` JID fields that SeparateGroup uses and matching contact/group names or phone digits; any unknown row identity is kept unchanged. The query's 90ms refresh also posts `notifyDataSetChanged()` to existing attached home `WDSList` RecyclerView adapters (no adapter replacement or search-fragment navigation). A per-search-session concurrent title cache avoids repeated contact database lookups. New metadata-only trace events include `home-source-hook`, `home-source-seen`, `home-source-unknown-rows`, `home-source-filtered`, `home-list-refresh` and exception types. No message text, contact names, phone numbers, JIDs, or typed queries are logged.

This is a source-backed **candidate fix, not a device-confirmed search**. PR #153 was merged at head `351744b` before the native-list-reroute commit `f10d376` reached its original branch; the reroute must ship through this new follow-up PR. The adapter might cache its list and skip this fragment method on rebind, or native row types might differ. The next user-operated signed preview should search a known name and phone fragment, verify filtering and back-to-full-list restoration, and capture `su -c 'logcat -d -v time -s WAEX/HomeInlineSearch:I > /sdcard/Download/WAEX_INLINE_SEARCH.txt'`. If no `home-source-filtered` appears, inspect the source and adapter lifecycle before broadening hooks. Syntax parsing and staged diff checks passed; full Gradle remains blocked by the missing 8.14.5 distribution. No Actions were dispatched or PR merged by the agent.

## Inline home search follow-up after merge — 2026-11-04 ([merged PR #153](https://github.com/igorcv88/WaEnhancerXCommunity/pull/153), original branch `fix/home-inline-search-followup-20261104`)

The original inline-search [PR #152](https://github.com/igorcv88/WaEnhancerXCommunity/pull/152) was merged as `3cd2698` from head `1f86125` **before** the placeholder/toggle/telemetry correction `6019798` was pushed to its old branch. Current `master@9997a7f` (including merged #151) demonstrably still has `nativeTextId` single-label hiding and no `WAEX/HomeInlineSearch` trace. The user's subsequent screenshot `88486.png` still shows the two overlapping native/injected hints and an unfiltered conversations list while typing; the filtered `logcat` file is empty. The absent trace is expected for that master source, but the exact installed APK SHA cannot be established from the screenshot. Do not interpret it as proof that the newer instrumented hook fails.

This follow-up puts the previously unmerged corrections on current master, preserving #151: magnifier open/close toggle with a 175ms duplicate callback guard, hide/restore of native text placeholders within the search pill during expansion, and bounded metadata-only logs across native filter discovery, filtering, matching and publishResults. It adds `HomeSearchActionPolicyTest`. No queries, names, numbers, JIDs or message contents are logged. The release ProGuard rules suppress `Log.v`/`Log.d` but not the new `Log.i` trace. **Search matching remains unverified and was broken in the tested old build.** Do not merge this follow-up until the newer device build has working results.

Validation: Java syntax parsing and `git diff --cached --check` passed for the changes in the old branch; full Gradle build was blocked by unavailable Gradle 8.14.5. No GitHub Actions were dispatched by the agent. Next: build this follow-up PR through the user-operated manual signed preview workflow, search a known conversation name and a phone fragment, then capture from Termux using `su -c 'logcat -d -v time -s WAEX/HomeInlineSearch:I > /sdcard/Download/WAEX_INLINE_SEARCH.txt'`. If empty again, check broad `logcat -d -v time | grep -iE 'WAEX/HomeInlineSearch|Xposed|LSPosed'` and verify preview build provenance before changing the filter contract. Also verify hint separation, second-tap collapse, Back/IME and home phantom strips.


## Inline home search prototype — 2026-11-04 ([merged PR #152](https://github.com/igorcv88/WaEnhancerXCommunity/pull/152), original branch `fix/inline-home-search-20261104`)

User request: search icon mode should expand an editable floating glass pill below the home header, filter existing conversations/contact names, numbers and groups in-place, and avoid replacing `pager_holder` with `search_fragment_holder`. This navigation is a reproducible trigger of untouchable black strips behind home header/footer after hiding the IME and returning. The persistent native search pill is used for its existing SEARCH glass host; the main-page list remains WhatsApp's own list. User wants at least twice the prior header-to-search clearance.

Implementation from `master@47d7ace`, kept separate from still-open FAB-only PR #151: `HomeInlineSearch` installs only for `chatfilter=1` if WhatsApp's conversation filter `performFiltering` is uniquely resolvable. It keeps native `my_search_bar` rows, initially collapsed; the menu search action expands one into an editable field, with 190ms fade/slide, 8dp additional top gap, focus/IME and back-to-collapse. A transparent touch guard above the native clickable search pill prevents its normal `SearchFragment` navigation. The unchanged `search_bar_inner_layout` remains the SEARCH glass target. The query is applied to the native conversation filter's `FilterResults` (not visible row widgets), with a 90ms debounced refresh using its last native filter constraint, leaving unknown rows native. `HomeInlineSearchMatcher` provides accent-insensitive name and numeric matching and isolated unit cases. `HomeGlassChrome` also gives the main home-toolbar capsule an 8dp horizontal inset and a 52dp maximum explicit height, saving and restoring original margins/height when Headers glass is disabled. The legacy icon-menu page-index lease in `Others` now restores **page 0** (the previous code restored only nonzero pages), and keeps per-hook-call state rather than mutable fields shared across calls. This is a confirmed source bug and a plausible contributor to home state corruption, but the black strips' root cause is not established by a device trace.

Scope caveat: this prototype filters chats already present in the native home list, not arbitrary contacts without conversations, message contents or media. Native filter row types, search-bar inflation/placement and whether the menu click is intercepted must be verified on the Galaxy/installed WhatsApp; if discovery fails, the original native search remains available. Do not call this a device-validated replacement for search. Groups and name lookups depend on the host's contact/JID representation. The head branch has not been merged, and no Actions workflow was dispatched.

Validation: `git diff --check` clean; changed Java sources parsed with JDK 17's `JavacTask.parse` (syntax only). `./gradlew :app:testWhatsappDebugUnitTest --offline --no-daemon` blocked before compilation because Gradle 8.14.5 is not cached and `services.gradle.org` is unreachable in this environment; no APK or on-device test was run. Next: once a signed preview is built by an explicitly dispatched manual workflow, test icon click → pill → type names/numbers/groups → scroll results under glass → hide IME → Back; verify home bars, header clearance/height and tab index on return, switch Chats/Groups/Calls, and check no `search_fragment_holder` is inflated. If filtering fails for native row types, gather metadata-only native filter and JID class evidence on the device and revise the feature-local resolver before merge.

## Home tabs, search glass and Calls FAB — 2026-11-04 (PR #150, review-ready)

Device follow-up, APK from PR #150: the user confirmed the search glass no longer disappears and the green Calls "Start a call" FAB no longer leaks to other tabs. A separate inert dial-pad FAB still appeared in Groups after Chats/Groups/Calls navigation. The user identified its exact resource ID as `fab_second` with the device inspector and verified that manually setting that view to `GONE` removes it. PR #150 had already been merged as `master@47d7ace`, so the fix was prepared in [PR #151](https://github.com/igorcv88/WaEnhancerXCommunity/pull/151), branch `fix/home-fab-second-suppression-20261104`, review-ready: an observer hides all instances of `fab_second` when first discovered and after subsequent home layouts/reinflations. The observer does not touch the primary FAB (`fab`) or search bar. `HomeSurfacePolicy.isSecondaryFab` and a focused test cover exact ID matching and unresolved IDs. The source also uses `fab_second` for Meta AI's secondary FAB; this is intentionally hidden on home tabs per the user's preference, including Calls, with no dial-pad implementation requested. Device verification remains pending for repeated swipes/reinflations after this commit. `git diff --check` passes; local Gradle unit tests blocked by uncached 8.14.5 distribution and unreachable Gradle endpoint, and `javac` is absent. No merge or workflow dispatch requested.

Request: a focused review-ready PR for three home-screen issues on Galaxy S25 Ultra / WhatsApp: a rare Groups page that becomes visible while dragging but is skipped when the finger is released (only a WhatsApp restart clears it); Calls' native "Start a call" FAB leaking into other tabs; and the search bar occasionally presenting transparent, without its live glass. The user supplied element-inspector metadata and `WAEX_HOME_GLASS.txt`; no message or contact contents were needed. This is a lifecycle/routing change, not a redesign or an Action workflow change.

Original baseline: `master@54130dd` (merge #149). [PR #150](https://github.com/igorcv88/WaEnhancerXCommunity/pull/150), branch `fix/home-tabs-search-fab-lifecycle-20261104`, merged into `master@47d7ace`. The user explicitly approved source publication to this repository after the initial permission check.

- `FloatingBottomBar.decorateFab()` previously forced every discovered FAB from `GONE` to `VISIBLE`, even if its Calls-page owner intentionally hid it after navigation. Styling and scroll animations now respect native visibility; the user's explicitly selected Hidden mode still hides FABs globally. This is a source-backed cause for the leak, pending device confirmation.
- `AppLiquidGlass.Session` now tracks only already-discovered SEARCH hosts in a weak set. `onPreDraw()` reconciles their background when WhatsApp replaces it without issuing a layout callback, and a newly visible SEARCH binding requests an immediate fresh capture. Search visibility transitions and activity resume reset stale visibility state. It preserves the transparent-only behavior when live pixels cannot be safely recorded; no tinted/static fallback and no per-frame whole-view tree scan. The supplied trace observed SEARCH transitions through `PRESENTING_TRANSPARENT` / `INTENTIONALLY_RELEASED` before returning to LIVE, but does not prove a single root cause.
- `HideTabs` formerly used `originalTabs`, a menu-order snapshot that can omit the Groups page subsequently inserted by `SeparateGroup`. The settlement hook now redirects hidden pages only using an order validated against the actual pager adapter count and containing Groups when enabled; if uncertain, it leaves the native target alone. The fragment-view hiding hook uses the same validated mapping. Pure-Java helpers `HomeTabSelection` and `HomeSurfacePolicy` have new unit tests. The Groups failure is rare and not currently reproducible: this is a suspected cause, not a proven device fix.

Validation: `git diff --cached --check` passed before the implementation commit. `./gradlew :app:testWhatsappDebugUnitTest --offline --no-daemon` could not run because Gradle 8.14.5 was not cached and this environment cannot reach `services.gradle.org`; `javac` is also not installed. No APK or device validation; no workflow was dispatched.

Next steps: verify the new `fab_second` suppression over repeated tab transitions, with no search-glass or primary-FAB regression; test the rare Groups skip over an extended session with Hide Tabs / Separate Groups enabled. Do not claim the Groups defect fully solved without a device repro and confirmation. Do not merge or dispatch GitHub Actions without user instruction.

## Upstream porting pass — 2026-11-01

Request: exhaustive audit of `Dev4Mod/WaEnhancer` and `WaEnhancerX/WaEnhancerX` against Community `master@f6f15ab` (PRs #121/#122 merged, handoff reconciliation present) and porting of relevant changes in focused PRs, review-ready, no merge, no Actions.

Upstream HEADs were rechecked with `git ls-remote`: Dev4Mod `36c22aed`, X `8062ecda` — identical to the audited SHAs. X was audited commit by commit (639 non-merge commits) in `docs/UPSTREAM_AUDIT_WAEX_LEDGER_2026-11-01.md`; the Dev4Mod 74-commit ledger now has final dispositions in `docs/UPSTREAM_AUDIT_AND_GLASS_REVIEW_2026-10-31.md` ("Upstream porting pass — 2026-11-01").

PRs (all from `master@f6f15ab`):
- A [#124](https://github.com/igorcv88/WaEnhancerXCommunity/pull/124) `fix/unobfuscator-cache-resilience-20261101`: new `DescriptorCache` + `ReflectionDescriptors` behind `UnobfuscatorCache` (stale-descriptor eviction and one re-resolve, typed method/field descriptors, explicit empty arrays, whole-map rejection, single-flight resolution under the existing `Unobfuscator.class` monitor (Codex review: a separate per-key monitor could invert with the static synchronized loaders and deadlock; fixed in `5b94f78` with a regression test), bounded consistent negative cache cleared by the clear-cache broadcast, schema stamp); lock-free `Utils.getID`; ARCHITECTURE invariant. Sources X `76d85e1`, `45bb199` (60 s retry rejected), Dev4Mod `a0e1c89` subset.
- B [#125](https://github.com/igorcv88/WaEnhancerXCommunity/pull/125) `fix/whatsapp-resolver-compat-20261101`: Dev4Mod `efdd903` (ShareLimit), `b84f5f6`, `02e4fc5`, `2d2301a`, `f2551e7`, `01a8bb7` (AntiRevoke typed results), `790a7e2` (inline-safe PinnedLimit with legacy fallback; no global constructor hooks when the option is off), `1abe476` partial.
- C [#126](https://github.com/igorcv88/WaEnhancerXCommunity/pull/126) `fix/receipt-identity-ports-20261101`: Dev4Mod `015d446` (no rewrite of type-89 read-job dispatch; job cancelled under Hide Read/Hide Delivered/Ghost), `d2c71a5` (newest-50 bounded release, batch mark of older/unresolvable rows, existing ReceiptRelease kept), `1a06ff0` (LID/PN-safe locked-chat matching, single-set fallback), `6813a52`.
- D [#127](https://github.com/igorcv88/WaEnhancerXCommunity/pull/127) `ccr-4a959bc1-xr95er` (prepared as `docs/upstream-porting-audit-20261101`): this handoff and the audit/ledger.
- 0 [#123](https://github.com/igorcv88/WaEnhancerXCommunity/pull/123) `fix/master-compile-porterduff-20261101`: **master `f6f15ab` does not compile** (`ConversationGlassPanes.java:1395` calls `PorterDuffColorFilter.getColor()`, hidden from compileSdk 36 stubs, introduced by #122 `2c6d3ec`). Revised on user request to use public APIs only (no reflection): mic colour from tint list → `BlendModeColorFilter` (API 29+) → colour argument of `setColorFilter(int[, Mode])` captured in the existing `AppLiquidGlass` hook for the identified mic while that filter instance is installed → `ColorDrawable`; otherwise the last reference is kept (initially white `CURRENT_PROFILE_ICON`). Master + #123 alone: `compileWhatsappDebugJavaWithJavac` and `compileWhatsappReleaseJavaWithJavac` pass, 512 unit tests pass (new `MicColorSourceTest`). Device check pending: mic colour propagation to emoji/camera/attach/waveform/reply and native restore on Liquid Glass disable. A/B/C build only on top of this fix; merge it first.

Blocked/not done: WhatsApp APK/DEX for 2.26.39–2.26.42 unavailable (APKMirror/APKPure 403 via proxy), so no resolver was verified against target DEX and no version was added to the compatibility list. `8db37f4` (LID-keyed per-contact privacy) needs a migration design decision: LID-only contacts currently use global privacy settings. `c0cfdd3` (lazy DexKit bridge), `549218e`, status-receipt routing from X (`9dee603`, `13a28ce`, `886f066`) and `2a55b5b` (props resolver) are deferred with reasons in the audit.

Validation: Android SDK 36 + build-tools 35/36 were installed in the cloud container; Maven Central rate-limited (HTTP 429), so a local-only Gradle init script redirected it to Google's Maven Central mirror (not committed). On an integration tree (`master@f6f15ab` + 0 + A + B + C): `:app:testWhatsappDebugUnitTest` **passed, 72 suites / 535 tests, 0 failures** (new: `DescriptorCacheTest` 13, `CompatPolicyTest` 5, `PendingReceiptBatchTest` 4, `JidIdentitySetTest` 3, `ReceiptPolicyTest` +2); `:app:assembleWhatsappDebug` produced `WaEnhancerCommunity-v1.8.0-alpha1_debug.apk`. Without fix 0, `:app:compileWhatsappDebugJavaWithJavac` fails on master. `tools/test_*.py`: 9 pass; `test_glass_rim_contrast.py` fails with 6 Python `SyntaxError`s in its AGSL translator on an untouched shader line (pre-existing, not addressed). The individual PR branches were not compiled separately; each was unit-tested standalone with JDK 21 + JUnit where pure-Java. No APK was installed, no resolver was run against a WhatsApp DEX, no Actions workflow was dispatched.

Merge order: #123 (build fix; nothing else compiles without it) → #124 → #125 → #126 → #127 (docs last, since it describes the others). Sequential `git merge` of the current heads (#123 `9275d52`, #124 `5b94f78`, #125 `7505eaa`, #126 `e2317a4`, #127) onto `master@f6f15ab` is conflict-free; on that final tree `compileWhatsappReleaseJavaWithJavac`, `testWhatsappDebugUnitTest` (73 suites / 541 tests, 0 failures) and `assembleWhatsappDebug` pass, and 9/10 `tools/test_*.py` pass (`test_glass_rim_contrast.py` fails identically on master). Review follow-ups: #124 lock inversion fixed (`5b94f78`), #127 missing ledger committed, #125 record added as `docs/UPSTREAM_PORT_COMPAT_2026-11-01.md`; no open review threads remain. Codex has not re-reviewed the new heads of #123/#124/#125.

Next steps: build a preview APK from each PR (or an integration branch) only when the user requests the manual workflow; on the Galaxy S25 Ultra run the seven checks under "Pending Galaxy S25 Ultra validation" in the audit, capturing `[WAE]` resolver logs (stale-descriptor, PinnedLimit route, LockedChats route, SharedPreferencesWrapper skips) and the module error list. If a resolver route fails, fix it in its PR before merge. Decide on the `8db37f4` LID privacy migration.

## Manual signed APK preview from the latest open PR — 2026-11-01

User needs to install test builds from open PRs without merging, while keeping exactly the certificate of official Community releases. The official `Build APK Release` workflow is left unchanged (manual, tags and GitHub Release publication). A separate workflow `.github/workflows/build-pr-apk-artifact.yml` is manually dispatched from `master`; it selects the most recently created *open* PR, requires its base `master`, its head repository this repository, and its author the repository owner. It then checks out the immutable PR head SHA and verifies that the PR has not closed or moved before running source smoke checks, Gradle unit tests and a release-variant build. The four pre-existing secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` sign the APK; the job verifies package `com.waenhancer.community`, signing certificate, compiled AppOnly profile and version metadata. Preview versionCode is one above the greatest official stable/beta tag code in the current release series, so the APK upgrades the latest published build. It uploads a signed APK, SHA-256 and build-info as an Actions artifact retained 14 days. It has read-only token permissions and creates no tag or release. The preview may fail closed on a fork/external PR rather than run unknown code with the signing secrets. This is an intentionally owner-only design, not a general public PR build service.

Because the user merged #119 while this was being prepared, publish the preview workflow in its own review-ready PR. That infrastructure PR must be merged to `master` before the new manual Actions workflow is selectable. For the actual preview, keep the *feature* PR open, run Actions → `Build Signed APK From Latest Open PR` → `Run workflow` from `master`, and download the artifact from that run. Never dispatch or merge on the user's behalf without authorization. The user's latest device report supersedes older recorder diagnostics: the red blinking mic and black strip are **resolved**; remaining visual defects are black corners on reply while recording, and an incorrectly positioned date chip near the camera. Message bubble stability is untested in the latest build. No composer/date/bubble code is changed by the preview-workflow PR.

New `WaEX_Date_20261101_162525.log` narrows the date chip to a specific native view: `date_divider_header`, resource ID `0x7f0b0f02`, an attached `WDSTextView` owned by `conversation_layout:KeyboardPopupLayout` under the coordinator, **outside** the message list. It was sampled twice at screen bounds `585,0,269,77`, while the diagnostic simultaneously reported `safeTop=128` and `headerBottom=299`. This is direct evidence that the sticky date header is rendered above the safe/contact-header region. Distinguish this from `date_wrapper`/`date` (`0x7f0b0f21`/`0x7f0b0efd`) inside individual message rows; those must not be repositioned. The intended placement is a little below the conversation contact name, preserving the native opaque date chip. Actual repositioning still requires a separate targeted hook and Galaxy validation; this PR only records the diagnosis.

## Current follow-up — zero static glass fallback, persistent OneMate, localized rim and composer icon contrast, 2026-10-30

Same branch and review-ready [PR #102](https://github.com/igorcv88/WaEnhancerXCommunity/pull/102). Physical screenshots 86068/86070/86072 show (1) a flat slate quoted-reply card after dragging out of a conversation, (2) grey attachment and camera glyphs over the blue glass composer while the microphone reads dark on white, and (3) the locally illuminated glass outline of `igorcv88/OneUILiquidGlass` Quick Settings. The user rejects every static fallback, including Battery Saver, and wants soft refraction plus an adjustable, moving-content-responsive rim on the same live glass layer.

Source audit: `GlassMaterialDrawable.draw()` and `GlassPane.onDraw()` still explicitly rendered `GlassRenderer.background(spec.neutralFallback(...))` on any missing recording; `GlassSurface.paint()` reverted to a layered GradientDrawable when a Liquid lens was pending/refused. This was a real source-level cause for the reported flat flash. Moreover, the OneMate default was **not** using the corrected temporal path: both the pane and drawable admission/scheduling were gated on `optics.corrected && optics.temporal`, so OneMate could reallocate its nonsticky budget on every scroll. The earlier statement that fallback was fully removed/persistence guaranteed was unjustified.

Corrections: `GlassMaterialDrawable` and `GlassPane` draw no substitute pixels when live is unavailable and log `PRESENTING_TRANSPARENT`; they never cache another chat's pixels across activity/source/geometry epochs. `GlassSurface` suppresses its layered glass background and unmasked BlurView while an eligible Liquid lens is missing; non-Liquid variants keep their existing material. Default OneMate now enables damage-driven capture plus the persistent shared `LiveBudget` even when experimental classic temporal settings are off; unchanged material objects are reused. Existing `BehindRecorder`/`GlassPaneGraph` cycle protection, capped retries and release-on-suspend remain intact. A temporary transparent interval is still possible if no safe source or effect exists; zero flicker cannot be proven without a device trace.

Optics: inspected `OneUILiquidGlass/main`'s `LiquidGlassShader.java` and `sfhook/refract.h` through GitHub. Its layer division and Quick Settings profile 3 use a base contour plus localized backdrop-luma edge light and slab-edge refraction; WhatsApp has actual same-process source pixels, so adapted the optical goal in the existing `KyantLens` AGSL rather than copying a SystemUI/SurfaceFlinger implementation. The one-pass shader adds localized white-content glint, retains the nonzero all-angle grazing contour and light/white contrast polarity, and reduces surface displacement to 65% for a less magnifying lens; blur/body wash are unchanged. Public float `liquid_glass_rim_intensity` (0–2, default 1) is exposed as a 0–200% slider and published on resume to both app-chrome and bar `KyantLens` paths; animated selected-tab bubble is unchanged.

Composer: scoped ImageView tinting to semantic attach/camera resource names under the footer, following the microphone's actual tint if available, otherwise the glass material's content colour. Original tint lists are restored when the composer is disabled. Absent IDs are logged as a bounded routing diagnostic. No broad recolouring of arbitrary images or message content.

Validation: JDK 21 parsed 12 touched Java files (including the new rim tests), pure settings/preferences compilation and bubble/header/palette smoke passed, and `git diff --check` passed; no Android SDK/compileSdk 36 in the container, so no APK, AGSL GPU compile, LSPosed hook proof, runtime performance measurements or device transition acceptance. No Actions workflow dispatched. Next device run must verify `bubble-factory`, `bubble-attached`, `PRESENTING_LIVE`/`PRESENTING_TRANSPARENT`, `GlassTrace` frame counters, attach/camera routing, and swiping/returning on low battery with messages/photos behind composer/header/replies. If a dark rectangle remains while trace says live, inspect WhatsApp's own quoted-card child backgrounds, not a supposed `GlassMaterialDrawable` fallback. Do not merge until tested.

## Current task — independent contact header and direction-aware bubble glass, 2026-10-30

Branch `feat/glass-bubble-scope-and-header-split-20261030` from `master@be2fed8` (PR #101 merged), review-ready [PR #102](https://github.com/igorcv88/WaEnhancerXCommunity/pull/102) created at `9eedd288`. User reports the existing global bubble-glass switch has **never worked** on their WhatsApp, though the message input glass is approved. Screenshot 86064 is the look reference: dark translucent received bubbles and blue sent bubbles. The separate quoted-reply glass control already exists and must remain independent.

Implementation in progress:
- Separate `liquid_glass_conversation_header` (floating contact-name header with the existing behind-header message scrolling) from `liquid_glass_toolbars` (home/other-page header). Existing header-on installations inherit the old value until saved independently. Generic toolbar binding does not cross into the conversation holder.
- `liquid_glass_bubble_scope` is `off` / `outgoing` / `incoming` / `both`, mapped to the legacy bubble boolean. The Liquid Glass settings page exposes the four choices and links the material conceptually to Change Bubble Colors in Customization.
- Bubble factory uses the cached resolver already used by `BubbleColors`, instead of a stricter unique-match requirement that could disable the previous glass hook. It keeps the direction parameter (3 is right/outgoing), preserves native outline through a drawable mask and can find the factory wrapper in a direct or nested native drawable. `GlassMaterialDrawable.attachOwner` allows the same `BehindRecorder` live effect after native attachment.
- Explicit custom left/right RGB is mixed into the existing app-surface OneMate tint only for that bubble; no chosen colour retains neutral material. Bubble-contained TextViews receive a black/white text colour chosen from the bubble tint, with native ColorStateLists restored when removed/recycled. The composer, bottom bar, quotes and other surfaces are unchanged.

Static evidence supports two possible previous failure routes: ambiguous DexKit string matches prevented hook registration, and view discovery only recognized a factory wrapper used as a *direct* view background; nested drawables had no owner and drew natively. These are hypotheses, **not confirmed causes** without logs from the installed build. Runtime source must record `bubble-factory`, `bubble-attached-*` and live/fallback presentation diagnostics. Wallpaper-dependent contrast and rich-text span colours cannot be guaranteed by the static palette alone. No physical capture, performance measurement or WhatsApp version confirmation is available yet.

Validation during this task: 11 changed Java sources passed a JDK 21 parser-only check; standalone JDK 21 compilation and executable smoke checks passed for `GlassSpec`, `SemanticTheme`, `BottomBarPreferenceSchema`, `LiquidGlassSettings`, `PreferenceSchema` and fake preferences (legacy migrations, direction selection, tint choice, text colour and fallback). `git diff --check` passed. A full Gradle `:app:testWhatsappDebugUnitTest` attempt downloaded Gradle 8.14.5, first failed on Java 21 absent, then passed Java 21 toolchain configuration with a temporary JDK but stopped at **missing Android SDK (compileSdk 36)**. No APK or full unit suite was built; no CI dispatched. Tinted specs are cached by the resolved base material and colour to avoid per-frame fallback reallocation.

Next: build/install PR #102 on the S25 Ultra and test both directions, tinted and default, light/dark, recycled rows, media/quoted messages, scrolled wallpaper, text contrast and contact-header independence. If the factory marker never appears, collect targeted DexKit/WhatsApp resolver logs before widening hooks. Do not merge before runtime validation or dispatch a GitHub Actions workflow without an explicit request.

## Current task — separate navbar, bubble and app-chrome calibration, 2026-10-22

Branch `fix/app-glass-blur-and-rim-20261022`, based on `master@bf513f99`. Screenshot 80850 shows recognizable sticker structure behind the composer and a weak boundary. User requests stronger app-surface blur. Follow-up 6.28s video shows the animated bubble's contour much stronger than the bar's, superseding the earlier request to leave the navbar entirely unchanged. Filmstrip reviewed at 2fps. Do not attribute the difference to placebo or claim the wrong view was targeted: source shows recent surface changes reached `LiquidLens.applyOneMate` for the bar and `LiveBackdrop` for app chrome, while `LiquidBubble` used its separate original recipe. Actual runtime compilation/install is not proven by source inspection.

Implemented three treatments:
- Bar/GlassSurface view route: same 10dp blur and neutral body, contour gain 1.6, width 1.15dp (scroll button shares this route).
- App chrome through LiveBackdrop (composer/header panes and drawable surfaces): 30dp blur, contour gain 1.8, width 1.25dp. Capture and LiveBudget both use appPadding. Same tint/saturation/refraction.
- Animated bubble: existing highlight reduced from glass progress to 0.45 times glass progress. Geometry, refraction/chroma, shadow, selected-tab wash and motion unchanged.

Gain participates in Params.key and is uploaded explicitly. No additional rendering pass or capture source, budget capacity, setting or animation change. Larger app blur carries larger padded work and can cost more GPU time. Large low-frequency colour fields can remain visible even at 30dp.

Validation: six source-extracted numerical shader tests pass, including stronger app contour and unchanged interior. Java parameter tests updated for independent app/bar blur/padding and reduced bubble highlight; not run because the Android toolchain remains absent. A numerical comparison of shader default gain=1 against the old shader was exact for 1000 cases; this proves the uniform alone is neutral, not that the final bar profile remains unchanged (its gain is intentionally 1.6). Diff whitespace check passes. No APK, workflow dispatch, physical aesthetic acceptance or performance measurement.

Next: build focused PR; compare bar at rest and bubble expanded in the same recording, verify less dominant bubble and more persistent full bar outline. Compare input over moving stickers/media with keyboard open/closed and in both themes. Review compilation and frame cost before claiming final acceptance.

## Previous task — PR #99/#100 review follow-up, 2026-10-22

Both PRs are merged in `master@6eacdc0a`. User explicitly authorizes corrections directly on the default branch. PR #99's completed review has no findings. PR #100 has one valid P2 (`discussion_r4353661876`): over a white light-theme body, the reflected target and body are both white, so max-only brightening cannot delimit the surface.

Correction: retain the existing dark-background arithmetic exactly, but gradually switch the narrow contour target toward 55% of the body RGB once composited body luminance rises from 0.65 to 0.95. The polarity transition is smooth. The contour's share of the combined reflection limits darkening to the narrow grazing band; the wider directional bevel remains luminous. Body colour/opacity, blur, refraction, geometry, capture, classic/fallback and bubble are unchanged. No new input uniforms or samples.

Validation: five executable Python tests evaluate the actual extracted production AGSL arithmetic (not a hand-copied model): visible rim on white/near-white, illuminated rim on dark backdrops, unchanged interior, continuous bright transition, and 1000 randomized premultiplied-alpha bounds. They use NumPy and the existing shader extractor. Java/AGSL compilation and APK remain unverified because Android/Gradle/compiler tooling is absent. Physical aesthetics in both themes still require confirmation; no build dispatch.

## Previous task — persistent integrated rim after physical review, 2026-10-22

Branch `fix/persistent-glass-rim-20261022`, based on `master@8a82ad72` after PR #99 merged. User physically approves the blur and body colour but reports the outline disappeared, especially around the composer. Preserve all body, blur and capture parameters.

Cause in #99: the envelope is zero exactly on the outline, directional light can be zero along whole runs, and dark backdrop response plus a mostly dark reflected colour further suppress the remaining light. New treatment joins a narrow Gaussian grazing contour (sigma 0.65dp, minimum 0.75px) to the existing 4dp bevel, using one reflected colour. The contour coefficient has an all-angle 0.085 minimum over black, rising with local pre-wash backdrop luminance; the directional bevel is reduced to 45% of its previous coefficient to avoid a second strong band. Reflection target is neutral white with 15% live backdrop colour. No inset stroke, extra draw, extra sample, timer, body tint/saturation/blur/refraction/capture change. Selected-tab bubble and classic/fallback are untouched.

Reference inspected: `igorcv88/OneUILiquidGlass@2b278cd4cb7dda8e9562d360033fbdbb9320de89`, `LiquidGlassShader.java` COMMON/edge and `sfhook/refract.h`. Heads-up/profile 0 gets persistent module-side contour plus directional lit runs; its compositor shader applies refraction/filtering, not rim lighting. Its module overlay explicitly cannot sample compositor backdrop pixels: do not claim its lighting coefficient dynamically samples that backdrop. Adapted the design principle, not its shader code or cross-process hooks. Excluded geometric RGB fringe, inset hairline geometry, body filtering and lockscreen cool tint to preserve the approved neutral WaE material.

Validation: diff whitespace and numerical contour checks pass (all angles over black retain light, brighter local backgrounds increase contour gain, falloff is continuous and negligible in the body; premultiplied bounds preserved). These are not Java/AGSL compilation. Existing environment still lacks cached Gradle/Android SDK/compiler and glslangValidator; APK and physical acceptance remain pending. No workflow dispatch or merge.

Next: build the focused PR and compare input/navbar over black, white and moving coloured content. Confirm a visible complete contour, smooth corners, no detached/double line, unchanged body/blur and readable input icons. The contour calibration needs device confirmation.

## Previous task — neutral Liquid Glass surfaces, 2026-10-22

Branch `fix/neutral-liquid-glass-20261022`, based on `master@b85d2f5`. Focused PR targeting master; no merge or workflow dispatch.

User screenshots show a blue-grey cast and continuous bright outline on the floating bar and especially the composer. User explicitly approves the existing blur and requests preserving it. The default OneMate path uses `KyantLens.surface` from both `LiveBackdrop` and `LiquidLens`; its old recipe boosts saturation to 1.5 and overlays the theme-derived RGB at 40% default opacity. This is a code-supported explanation, not device proof of the active renderer/settings.

Changes: retain the exact 10dp blur, radius conversion, padding, refraction, capture and recovery paths. Use original backdrop saturation and an achromatic black/white readability wash, 18% at recommended opacity (slider remains active). Remove the body surface's constant stroke; apply a lower-strength directional reflection with a smooth 4dp envelope that fades at the outline and interior. Clamp light-facing normals before raising them to the fourth power, rather than illuminating both sides with a squared signed dot product. Reflection colour and strength follow the live refracted backdrop before the neutral wash, so scrolling content modulates the bevel without a timer or added capture. This incorporates the user clarification: retain a gently illuminated, integrated, dynamic edge, not an absent edge. Preserve the selected-tab bubble's existing material and motion. Classic renderer and fallback remain unchanged. Update material caption and architecture. Existing KyantLens input tests updated and a neutral-wash regression case added.

Validation: `git diff --check` passes. Full Gradle/JUnit execution blocked: Gradle 8.14.5 is not cached and its download fails with network unreachable; Android SDK/JDK compiler unavailable. Shader checker cannot run because glslangValidator is absent. Numerical envelope/neutral transmission checks run separately in Python; these do not compile Java or AGSL and are not device evidence. No APK built or installed.

Next: build this PR, then compare the same composer and home views with current settings, both themes and a bright image behind the input. Confirm readable hint/icons, no blue pigment added over neutral content, softer edge and unchanged blur. Actual aesthetic acceptance remains pending. The source background itself can be blue/green; neutral glass preserves those colours rather than removing them. The 18%/0.32 reflection calibration is provisional until physical review.

## Previous task — WhatsApp emoji rendering follow-up, 2026-10-22

The original emoji picker PR #97 **was merged** into `master` at `92242056f46f3e8ca33bb9b15904c239f98d6e36` at 18:56 UTC. A subsequent span-bypass commit was mistakenly pushed to the already-merged feature branch; it was **not included in master**. Preserve PR #97 as historical. Follow-up must be based on `master` in a new PR (`fix/emoji-span-rendering-lite-20261022`) and must address the outstanding Codex P2 review comment about Lite Mode as well as the physical rendering failure.

The follow-up adds a narrow, temporary `ProviderClient` solely for `openEmojiFont()` when the global bridge is unavailable (notably Lite Mode, which deliberately skips `WppCore.initBridge`). This keeps the font read asynchronous and does not initialize the global bridge or enable unrelated capabilities. Its use is logged as `using independent font bridge`. The independent bridge path and the span interception require an APK build and physical verification.

Review follow-up for PR #98 (P2: spans inserted while the font is still loading): the `setSpan()` hook now acts **after** the original insertion. When `Typeface` is ready, it installs a text-only `TypefaceSpan` before removing the emoji-only WhatsApp bitmap span. When loading has not finished, it keeps the bitmap span temporarily and records weak references to the text and original span (bounded to 256). Successful font loading posts a main-thread pass that checks whether each original span is still attached to an emoji-only range before replacing it; loading failure leaves the original spans untouched. The hook also schedules a flush if loading completes during insertion. Distinct `First emoji replacement span deferred`, `First emoji replacement span bypassed`, and `deferredEmojiSpansApplied=N` messages separate queueing from actual replacement. The old P2 was valid; this change still needs a physical build/test and cannot guarantee that WhatsApp copies no spans into other buffers before the load completes.

## Original task — import user-selected emoji TTF for WhatsApp, 2026-10-22

Branch `feat/user-selected-whatsapp-emoji-font`, based on `master@299fd5c93faef1d1236f6d20cd1c9d0a579c4682`. PR [#97](https://github.com/igorcv88/WaEnhancerXCommunity/pull/97) was merged. The initial import feature reached `master`; the later span-bypass experiment did not. No workflow dispatch or phone installation was performed by the assistant.

Background: One UI 9 FlipFont/ScamsungFonts can display Apple-style glyphs in most fields; WhatsApp still displays its own emoji shapes before sending. In the previous WaEnhancer implementation, `disable_defEmojis()` intercepted a broad set of `ReplacementSpan`/`ImageSpan` draw methods and called `canvas.drawText` with the original WhatsApp `Paint`. The enabled toggle did not prove the hook installed or that a custom typeface had been selected.

Changes in this branch:
- A companion-owned color-emoji TTF picker in Conversation settings, also reachable from the embedded settings interfaces. Import uses Android's document picker, bounded 128 MB copying, SFNT directory checks, Android `Typeface` validation, and atomic replacement in a private fixed path. Choose/remove are explicit actions; imported artwork is never committed or bundled.
- A dedicated, UID-authenticated, read-only `openEmojiFont()` Binder method with no path argument. Existing generic file access remains restricted to shared-storage media/theme paths.
- The emoji span hook starts a one-time asynchronous typeface load, clones `Paint` for emoji-only spans, includes inherited Android `DynamicDrawableSpan.draw`, skips non-emoji spans and fails closed when a resolver or draw fails. One-time diagnostics log install count, font availability and first intercepted draw without message content.
- Preference XML, raw embedded settings map, activity manifest, strings, schema metadata, architecture and JUnit tests updated.

Physical failure and follow-up: User installed the new APK and reported that Apple emojis appeared briefly when a conversation opened, then reverted to WhatsApp emojis after editing text. An LSPosed export at 2026-10-22 16:21 contains three WA process launches at 16:16, 16:18 and 16:19, each reporting `[WAEX][EmojiFont] fontLoaded=true`, `installedDrawHooks=16 spanClasses=18` and **no** `First emoji draw intercepted` marker. The Binder and font load are therefore working; the active WhatsApp render path is not covered by the observed `draw()` hooks. Added a second, guarded intercept on framework `SpannableStringBuilder`/`SpannableString` `setSpan`, suppressing emoji-only `ReplacementSpan`s and applying `TypefaceSpan` for the imported font. It does not touch regular text, other spans, system_server, or GMS. Bounded diagnostic entries show replacement span classes and lengths but never contents. This is a hypothesis-driven fix requiring another phone test; no success claim yet.

Local validation: 8 pure-Java JUnit tests pass on Temurin JDK 21, including optional validation against the user's 42 MB `iOS18.4.ttf`; five changed XML documents parse; embedded settings JSON parses; `git diff --check` passes. Full Android Gradle suite/APK build has **not** passed here: Gradle 8.14.5 is available but this container lacks the Android SDK and initially had only JRE 17. Do not present these tests as an APK/physical success.

Physical acceptance steps (after an Android build): install APK, select `iOS18.4.ttf` from the module app's Conversation settings, leave **Disable Default Emojis** on, force-stop/reopen WhatsApp, compare `😍 🫩 ❤️ 🇧🇷 🧑🏽‍⚕️` before sending, in outgoing/incoming bubbles, captions, and reactions. Inspect LSPosed log entries prefixed `[WAEX][EmojiFont]`: `fontLoaded=true`, `installedSpanHooks=2`, `replacementSpanCandidate=... emojiOnly=...`, and ideally `First emoji replacement span bypassed`; if spans were created before font loading, also expect `First emoji replacement span deferred` and `deferredEmojiSpansApplied=N`. The bypass marker proves span substitution happened, not that every WhatsApp emoji surface looks correct. If candidates remain absent, collect a targeted render-path diagnosis rather than adding broad hooks. Verify non-emoji spans, composer typography, app restart and WhatsApp Business separately. No Google Play Services or system_server hooks, font systemless mount, or external root module is added.

## Previous task — constrain bridge capabilities and restore Knox Matrix parity, 2026-10-22

Branch `review/app-only-no-system-server-20261022`, PR [#96](https://github.com/igorcv88/WaEnhancerXCommunity/pull/96), security follow-up based on head `887b659db1a82c56361be14b1625765ca3b1a8ee`. No merge/public release/phone installation authorized. See [the app-only audit and follow-up](docs/APP_ONLY_REVIEW_2026-10-22.md).

Fixed the UID-only file bridge: canonical primary shared-storage boundary, seven existing media-output categories and extension allowlists, read-only theme/selected-wallpaper images, write-only media outputs, O_NOFOLLOW and opened-descriptor validation before truncate/return. No listFiles capability; no production caller needs it. Configured download/wallpaper paths cannot authorize private module storage. HookProvider writes/removes only schema-known public non-secret keys and validates both declared/raw types. Private controls reuse the companion editor rather than silently editing a host-only mirror. Removed the three spoof controls from the raw injected settings JSON as well as prior XML/search changes.

Failed initial preference hydration and observer registration now retry on later reads with a monotonic 500 ms limit. Notifications preserve invalidation across the throttle; cached values survive failure and an authoritative snapshot restores synchronization. Startup-only feature hooks can still require restarting WhatsApp after an initial configuration outage; this is a physical test item, not an automatic reinstallation claim.

Validation: four local methods passed, including executable production entrypoint, auth, Binder/provider, schema/policies and deferred/provider preference classes against Android stubs. Tests exercise all 26 private keys, valid/malformed public types, private paths/DBs/traversal/symlinks, descriptor modes/rejection before truncation, cold-start retry, settings update and companion loss/recovery. Canonical files/symlinks use real host temporary files; Binder/Os/provider rules are simulated. Full Android build, existing JVM suite, compiled APK gates and physical API-37 operation remain pending. User explicitly prefers no browser; the exposed GitHub connector has no new-run dispatch operation. Provide the final PR-head expected_sha for a manual `mode=lab`, `channel=beta` execution. The previous `887b659...` build input is obsolete after these changes.

Preserved app-only scope/entrypoint, public/private storage and migrations, safe named transcription/Tasker secret operations, media/theme functionality within the supported shared-storage locations, and all existing phone modules/settings. No browser, workflow dispatch, phone change, merge or release performed during this follow-up.

## Previous task — hidden FAB reappearing, stronger blur, 2026-10-15 (ninth recording)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@056cb7c` (PR #94 merged). New PR from this branch.

User report, ninth recording (704×322, 3.85 s):
1. **The call FAB ("Start a call") showed behind the bar while swiping pages**, although the bar's FAB mode is Hidden. It did not appear after tapping a tab.
2. **The glass looked low quality, not like Liquid Glass.** The blur reads as weak; the FAB behind the bar looked pixelated.

Findings:
- **FAB.** Hidden mode was enforced only on:
  - a FAB's own constructor-attach and layout (only for the class names in `FAB_CLASS_CANDIDATES`);
  - the install sweep, 500 ms after install;
  - list-scroll events (`animateFabs`).

  A FAB that WhatsApp shows during a page swipe was hit by none of these.
- **Blur.** The OneMate capture is already 1:1 (no downsampling). The impression comes from miuix's 4dp blur (sigma 1.8dp, ~5 px): the FAB's edge stays hard inside the bar, and the 24dp rim lens drags that hard edge into streaks.

Implemented:
- `FloatingBottomBar.keepFabsHidden(root)`: in Hidden mode, a global-layout listener on the home root sweeps `findFabs` and sets any non-GONE FAB to GONE after every layout pass. Showing a GONE view always requests a layout, and the listener runs before that frame's draw, so the button is never drawn.
- `KyantLens.BLUR_DP` raised from 4 to 10 dp (sigma 4.5dp). The edge mode is CLAMP, so the bar's edges are not darkened. The capture padding grows with it, through `KyantLens.padding` and `LiveBudget`.
- ARCHITECTURE.md and the Liquid Glass page caption are updated.

Validation:
- 463 tests, 0 failures.
- AGSL check passes for all three shaders.
- Debug APK SHA-256 `a142873b0a3abe83b565ffd54daccd411190973b0aa4d65dbe66aca105dc6bac`.
- Not device-validated.

Unknowns:
- Whether the swipe-time FAB is under the same root as the bar (assumed: same activity content).
- Whether WhatsApp shows it in a way that skips a layout pass, for example a FAB kept VISIBLE and animated by alpha only. The mode sets GONE, so it should not.
- The frame cost of the larger blur on app surfaces.

Next:
- Record a swipe across all tabs with FAB mode Hidden.
- Compare the bar glass over the FAB or a colourful wallpaper.
- If 10dp is too soft or too strong, the next step is a user blur slider for the OneMate material.

## Previous task — tap as one continuous gesture, 2026-10-15 (eighth recording)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@6fb33f8` (PR #93 merged). New PR from this branch.

User verdict on #93: the tap now feels stuck ("travado"): it rises, then moves, then closes, like separate steps. The user proposed a different motion: the bubble starts expanding at the origin, keeps expanding toward the tapped tab, arrives large, then collapses, with the collapse a little slower. The swipe is judged right; no change was requested to it.

Measured in the eighth recording (888×270, 273 frames, about 54 fps), tap calls → groups:
- the rise started on Calls at 0.70 s;
- the bubble jumped to Groups with the page between 0.78 and 0.83 s;
- it then **sat fully inflated for ~300 ms** (0.83–1.12 s);
- it shrank by 1.25 s.

Cause: the pager-follow took the tap over, so the glide from #93 did not run as designed. `holdPagerFollow` cleared itself after the pager had been still for 80 ms, and WhatsApp starts its page scroll more than 80 ms after the finger lifts. The follow then lifted the bubble, snapped it with the page, and held it until the pager settled. The stepped design (rise, then travel, then land, each eased to a stop) would also have read as halting.

Implemented:
- **The tap is one gesture** (`BubbleMotion.applyGlide`):
  - travel 0–300 ms on `1-(1-x)^4(1+4x)`: starts from rest, peaks at a quarter of the way, eases in;
  - rise 0–180 ms, ease-out from the current height, so the bubble grows while travelling and arrives full size;
  - collapse 270–500 ms, ease-in-out, slower than the growth as the user suggested;
  - a redirect restarts from the current position and height.
- **The tap hold no longer ends on stillness.** `tapHoldUntil` lasts `EXPECT_MS` (700 ms) from the finger lifting. `pollPager` also never follows while a glide runs. `expect()` (drag commit) keeps its own settle-based hold.

Refraction review (frames at 0.78 s and 0.95 s):
- The lens reads correctly: content is magnified 1.39× and smeared at the rim, with a lit edge.
- The bubble's interior is clearly darker than the bar, because it shows the page without the bar's 40% surface tint, plus OneMate's 15% inner shadow and 3% black. In the dark theme it reads more like a dark hole than clear glass.
- Not changed: the user called the look right. Option offered: a faint light wash inside the bubble while risen.

Codex review on #94: a swipe started within 700 ms of a tap was not followed. Fixed: once the tap's glide starts, the fixed hold gives way to the settle-based hold, which ends as soon as the pager rests on a page.

Validation:
- 463 tests, 0 failures (new or changed: continuous-gesture timing, travel curve, wall-time glide).
- Debug APK SHA-256 `8efc7390c45f886585562fe81e489b537654f425cdc4e314653eb12842b64a30`.
- Not device-validated.

Next: record taps (adjacent and two tabs apart). Check:
- the bubble leaves the old tab at once, growing;
- it arrives full size around 270 ms;
- there is no full-size hold;
- the collapse is smooth and about 230 ms.

## Previous task — tap timing and landing icon, 2026-10-14 (seventh recording)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@03a7e4a` (PR #92 merged). New PR from this branch.

User verdict: the look and the transitions are right; only the speed of a tab tap is wrong ("explodes and compresses at once"). Their phone runs the animator duration scale at 0.33×.

Measured in the seventh recording (1080×262, 645 frames, about 60 fps):
- **Tap chats → groups:** the bubble appeared on Groups at once, peaked at about 80 ms and was back to the pill by about 200 ms. Groups → calls took about 270 ms. **There was no travel.** WhatsApp's click jumps the pager to the new page in about one frame, the bubble followed the pager there, then swelled and collapsed in place.
- **Page swipe groups → chats:** travel about 170 ms, hold about 100 ms, shrink about 200 ms, so about 480 ms visible. The user's reference for "right".
- **Landing defect:** for the last about 100 ms of each landing (taps at 0.90–0.98 s and 1.58–1.66 s, swipe at 4.43–4.53 s) the selected icon showed small and dim inside the pill, then popped to full size when the native indicator returned. Two causes:
  - the morph scaled the canvas, so content shrank to about 60%;
  - the pill copy was drawn over the icon, because the bubble's Z is above the tab row.
- **One frame with no indicator** at the start of a tap (0.699 s). Not specifically fixed; the glide starts on the origin tab, which should cover it. Device check pending.

References checked:
- Apple does not publish the iOS 26 tab bar's spring.
- SwiftUI's `.smooth`, `.snappy` and `.bouncy` default to a 0.5 s duration.
- Material 3 Expressive's default spatial spring has stiffness about 380 (third-party token mirrors), settling in about 0.3–0.35 s.
- The old tap springs (stiffness 1000 for value and press, deflate on arrival) landed in about 0.2 s.

Agreed with the user (AskUserQuestion): a tap takes **about 450 ms, fixed**, not scaled by the animator setting. Animator scale 0 ("remove animations") still snaps.

Implemented:
- `BubbleMotion` glide, a deterministic timeline used by `animateTo` when no finger holds the bubble:
  - rise 0–120 ms, ease-out cubic;
  - travel 120–300 ms, ease-in-out cubic, with analytic velocity so the squash still applies;
  - land 300–450 ms, ease-in-out.
  - The scale springs keep their wobble.
  - A redirect mid-glide continues from the current height and position.
  - `press`, `lift`, `follow` and `snapTo` cancel a glide.
- `LiquidBubble.holdPagerFollow()`:
  - `BubbleTouch` calls it on ACTION_UP over a non-selected tab, so the pager's jump is not followed and the selection report starts the glide.
  - The hold ends when the pager rests on a page, or after `EXPECT_MS` (700 ms). `expect()` shares it.
  - `setTabs` no longer snaps a glide that is already heading to the selected tab.
- `LiquidBubble.onDraw`:
  - the morph now sizes the shape, not its content, so icons are 1:1 at the hand-off;
  - `settleScale` eases the spring scale to exactly 1 over the last 30% of the deflation;
  - `drawIcons` redraws the tab row inside the pill at the pill copy's opacity, so the landing ends as WhatsApp draws its tab: icon over pill.

Codex review on #93, both fixed:
- the glide timeline advances on uncapped wall time; only the springs keep the 50 ms cap;
- the landing pill copy and the redrawn icons are composited in one layer that fades as a unit, as WhatsApp's pill-plus-icon would.

Validation:
- 462 tests, 0 failures (5 new: glide timing, redirect continuity, interruption, wall-time glide, `settleScale`).
- Debug APK SHA-256 `f12a3e14f1b67be59b9ef6f749aa56933b5bbbb6fc6c33efb830404c83f80b5c`.
- **Not device-validated.**

Visual change to confirm on the device: during the rise the content inside the bubble no longer zooms up from about 60%; it starts at 1:1 and magnifies to the pressed scale.

Next:
- Record taps (adjacent and two tabs apart), a swipe, and a drag. Check:
  - travel from the origin tab;
  - total tap time about 450 ms;
  - no small or dim icon on landing;
  - no empty frame at tap start.
- If a tap shows no travel, the pager jump is still being followed. Check that `BubbleTouch` sees ACTION_UP for non-selected tabs on that build.

## Previous task — bubble hand-off polish, 2026-10-14 (fifth recording)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@2fc2c30` (PR #91 merged). New PR from this branch.

User verdict: very close. The fifth recording (1080×234, 11.7 s) showed three defects:
- **Bubble shrank mid-swipe and re-grew** (at 2.0–2.9 s) when the finger paused between pages. Cause: "pager still for 80 ms" ended the follow. Fix: the follow ends only when the pager is still *and* within `PAGE_SETTLED_EPSILON` (0.01 page) of a whole page.
- **Double indicator during motion** (Codex P2 on #91): WhatsApp's pill stayed on the old tab, and the lens recorded it. Fix: the bar listener hides the native indicator views (`findNativeIndicators`: the plain background View beside each tab icon, as INVISIBLE) while press progress > `VISIBLE_PROGRESS`, and shows them when the bubble has shrunk back. The state is re-applied after layouts and restored when the host is removed.
- **"Strange green" flash on landing**: the morph wash was the theme accent at 45%, much lighter than WhatsApp's dark-green pill. Fix: the bubble draws a mutated copy of the native indicator's background drawable (`ConstantState.newDrawable().mutate()`), faded by (1−p)². At zero progress it is the native pill, so the hand-off has no colour jump. The accent wash remains a fallback when the drawable cannot be copied.

Validation: 457 tests, 0 failures. Debug APK SHA-256 `37db5c13e52a5c102755fb5bdb9c847fd7cfa8baee6f75891751cd4dc422e88d`. Not device-validated. Known approximation: the copied drawable is drawn in bubble space and canvas-scaled to the indicator's size, so an absolute corner radius scales with it (slightly less rounded than the native pill at the end of the morph). If visible, draw it at indicator bounds with an inverse scale. The first-swipe-after-start glitch from the previous report is still uninvestigated.

## Previous task — native indicator at rest, bubble morphs from it, 2026-10-14 (fourth report)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@e5a3c61` (PR #90 merged). New PR from this branch.

User report (screenshot plus description): transitions, drag and swipe-follow are now right ("perfect"). The resting state is still bad: a white/grey, opaque, vapour-like bubble. The user's decision: at rest, go back to WhatsApp's small green indicator around the icon, and keep the bubble only for motion. Their ideal: the green indicator grows into the glass bubble, travels, and shrinks back into the green on arrival.

Implemented, a first step of that ideal:
- `suppressNativeIndicator`/`restoreNativeIndicator` were removed. WhatsApp's Material active indicator and the item ripples stay as WhatsApp draws them.
- `LiquidBubble.onDraw` draws nothing below `VISIBLE_PROGRESS` (1% press). At rest only the native indicator shows, and the resting lens no longer redraws with the capture view.
- While rising, the bubble's size morphs from the native indicator's (64×32dp, `INDICATOR_W/H_DP`) to its own, with an ease-out (`morphScale`). An accent wash (45% × (1−p)²) fades out as the glass (lens and rim = press progress) takes over. On landing the same curve runs back. `REST_GLASS` was removed.

Validation: 457 tests, 0 failures (`morphScale` test added). Debug APK SHA-256 `4436ee2e33a63e58511dc28447c22e4b6658c4bf472c43733a2695ff767b9906`. Not device-validated.

Known issue the user reported, not fixed: right after opening WhatsApp, a slow finger swipe on the chat list sometimes snapped the bubble back to the origin tab, then it stabilised. Likely cause: the first frames before `pageToBubble`/`barPagers` are populated by the first `updateBubble`, or a selection report arriving mid-swipe while `following` was not yet set. Investigate with logging of `pagerPosition` and `setTabs` during the first swipe.

### Plan for the full "green becomes the bubble" animation (user's ideal, not implemented)

1. **Measure the real native indicator.** Find the active-indicator view per item (the plain View behind the icon, as the removed heuristic did) and read its bounds and corner radius in host coordinates each layout. Use those instead of the 64×32dp constants, so the bubble is born exactly on top of it.
2. **Hand-off without double drawing.** When progress leaves 0, hide the native indicator for the duration (alpha 0, restored on landing) so the green pill visibly becomes the bubble rather than staying behind. On landing, show the native indicator on the new tab only after the morph-back finishes, to avoid a flash of two pills.
3. **Colour morph.** Interpolate from the indicator's actual drawable colour (sampled from its background `ColorStateList`/`MaterialShapeDrawable` fill), not the theme accent, to the glass wash, in linear light.
4. **Shape morph.** Morph the corner radius and height from the indicator's to the bubble's, which the scale curve already approximates. Optionally add a short overshoot on the way out, using the existing scale springs.
5. **Acceptance:** recordings at 120 Hz of tap, swipe and drag, checked frame by frame for no double pill, no colour jump, and no size pop at the start or end.

## Previous task — bubble glass at rest, pager sync, green flash, 2026-10-14 (third recording)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@d3f4321` (PR #89 merged). New PR from this branch.

Third device recording (1080×262, 8.5 s):
- **Swipes never moved the bubble.** It stayed flat and jumped tab to tab after the page settled. The `setScrollState`/`dispatchOnPageScrolled` hooks on `androidx.viewpager.widget.ViewPager` never fired, so this WhatsApp build's tabs pager is not that class by name (obfuscated). Replaced by polling: `FloatingBottomBar.pagerPosition` reads the pager's scroll offset every window frame through the bubble's pre-draw listener, and every bubble frame while following. It uses `scrollX/width` for a classic pager, or reflective `View.computeHorizontalScrollOffset` on a single horizontally-scrollable child for a RecyclerView-backed one, then maps pages to bubble indices through `getTabIdForIndex`. Movement lifts and follows; two still frames end the follow and deflate the bubble. After a drag commits a tab, the pager's own scroll is ignored until it settles. The dead method hooks were removed.
- **Green flash on page change.** During a selection's brief rise the lens drew the tab row through an accent `SRC_IN` filter, turning every icon green. The row is now recorded in its own colours.
- **Not glass at rest.** The bubble keeps `REST_GLASS` = 35% of the pressed lens at rest (refraction and lit rim, but no inner shadow and no rise). `KyantLens.bubble(dark, press, glass, density)` decouples the wash and shadow (press) from the lens and rim (glass). To keep the resting lens current, it redraws in the same frame whenever the bar's capture view is dirty (`View.isDirty`), so it never starts a frame loop of its own. The hairline edge is now drawn only on the non-lens fallback path.

Validation: 456 tests, 0 failures. AGSL check passes. Debug APK SHA-256 `e8a3542b4416e945eea4cf32823c0efc96a54db8cc64e37f7541e9eafe905b64`. Not device-validated. Unknowns: whether the pager's scroll source is detected correctly (scrollX or the inner RecyclerView); the per-frame cost of the resting lens while the list scrolls.

## Previous task — bubble rest look and swipe glass, 2026-10-14 (second recording)

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@4fea4e5` (PR #88 merged). New PR from this branch.

Second device recording (1080×274, 6.7 s): dragging the bubble with a finger is now stable. Two problems remained:
- **Rest look.** It was a solid accent pill as wide as the tab (the 22% accent wash). The user asked for OneMate's look: a translucent bubble slightly larger than a plain pill, or failing that, the old small indicator. Since WhatsApp's own pill is now hidden, the rest wash is back to OneMate's 10% white (dark) / 10% black (light), plus a hairline edge (16%) that fades out as the lens takes over.
- **Swipe moved flat, with no glass.** `LiquidBubble.follow` now lifts the bubble into the lens for the length of the swipe (`BubbleMotion.lift`, a press without a finger). `endFollow` deflates it onto the tab when the pager goes IDLE.

Validation: 455 tests, 0 failures (bubble rest test reverted to the 10% wash; lift/release test added). Debug APK SHA-256 `0070a5cb17fbe2eefb1cf0de1df3f1312b5e4b94df3cbe4f4eceb7691c22ffce`. Not device-validated.

Next: re-record rest, swipe and tap. If the translucent bubble still reads badly, the user's stated fallback is a small indicator around the icon only.

## Previous task — bubble device fixes, 2026-10-14

Branch `claude/liquid-glass-nav-bar-ktxdge`, restarted from `master@202b58d` (PR #85 merged). New PR opened from this branch. No workflow dispatched.

Device evidence: a screen recording of the bar from the user (1080×280, 10 s, 120 fps). Four defects were found in it, each traced to a cause in the code:
1. **Grey "white bubble" at rest.** WhatsApp's Material active-indicator pill (dark green) was still drawn, and OneMate's 10% white rest wash sat around it as a second pill. Fix: `FloatingBottomBar.suppressNativeIndicator` calls `setItemActiveIndicatorEnabled(false)` by reflection; if that fails, it hides the plain background View beside each tab icon. It also removes the items' press ripples. Everything is restored in `removeGlassHost`. The rest wash is now the accent at 22% (`KyantLens.BUBBLE_REST_ALPHA`), so the bubble is the only indicator.
2. **Two icons inside the bubble** (one white, one green, moving apart). The tab row's own elevation sorted it above the bubble, so the real icons were drawn over the bubble's magnified copy. Fix: the bubble's translationZ is kept 1px above the tab row's Z, re-asserted on every layout. It has no outline, so it casts no shadow.
3. **Solid green slab in the lens.** The accent `SRC_IN` tint of the recorded tab row also filled the native pill and the ripple. Fixed by (1).
4. **Bubble lags the page swipe.** It moved only after `dispatchOnPageSelected` and the page settling. Fix: hooks on androidx `ViewPager.setScrollState` and `dispatchOnPageScrolled`. While a user swipe is in progress (DRAGGING through IDLE), the bubble follows the fractional page flat (`LiquidBubble.follow` / `BubbleMotion.follow`, no rise). The page-to-tab mapping goes through the existing `getTabIdForIndex` and view ids. Tab taps keep the rise→travel→land animation. A swipe ending within 0.05 tab of the selected tab is snapped, not re-animated.

Validation: `:app:testWhatsappDebugUnitTest :app:assembleWhatsappDebug` — 454 tests, 62 suites, 0 failures (the bubble tint test was updated; a page-follow test was added). AGSL check passes. Debug APK SHA-256 `caabf1c90e9d70634e5cc221e083d59a4644ade347f05417d2db3b892de5d88d`. Not device-validated. Unknowns: whether the reflection method exists in the user's WhatsApp (if not, the per-item heuristic must find the indicator view); whether the tabs pager is androidx `ViewPager` or a subclass that overrides those methods; whether removing item ripples loses any WhatsApp press feedback the user wants.

Next: re-record the same gestures (rest, tap between tabs, swipe pages, press-and-drag across tabs) on this build.

## Previous task — OneMate glass material and bar bubble, 2026-10-12

Branch: `claude/liquid-glass-nav-bar-ktxdge`, based on `master@6ae90fb` (PR #84 merged). PR: [#85](https://github.com/igorcv88/WaEnhancerXCommunity/pull/85) (ready for review, not merged). No workflow dispatched.

Request: adopt OneMate's (kalicyh/OneMate) liquid navigation bar (a bubble that rises when pressed and can be dragged) and its glass material on every surface. The user's screenshots show the current app surfaces as dark, near-opaque slabs with a wide grey rim; they called the bar acceptable and the rest ugly.

Implemented (full audit: [docs/ONEMATE_MATERIAL_2026-10-12.md](docs/ONEMATE_MATERIAL_2026-10-12.md)):
- `KyantLens`: the OneMate/Kyant0/miuix material as RenderEffects. Saturation 1.5 → 4dp blur (Skia radius solved for miuix sigma 4dp·0.45) → one AGSL pass with an inward circle-profile edge lens (24dp), a surface tint (40% at Liquid's recommended opacity, moved by the slider, clamped 0.12–0.85) and the miuix dual-peak BloomStroke rim. Ported from the Apache-2.0 upstreams, not from OneMate (which has no licence); NOTICE updated.
- `GlassOptics.oneMate` and the new public key `liquid_glass_renderer` (default `onemate`; `classic` restores the previous renderer and every classic switch exactly). `LiveBackdrop` adds a OneMate capture path (1:1 + 3σ margin) for every pane/drawable surface; `LiquidLens.apply` installs it on the floating bar's and scroll button's BlurViews; `LiveBudget` charges 3 passes and the margin. Refused program → classic paths.
- `BubbleMotion` (pure, tested) + `LiquidBubble` replace `LiquidMorph` on the bar's Liquid style under OneMate: rest tint; on press of the selected tab it rises to 78/56 with lens depth, dispersion 0.5, rim and inner shadow, the bar widens by 16dp; dragging follows with velocity squash and a 4dp rubber band; release selects the settled tab via its own click (a 700 ms guard ignores WhatsApp's stale selection report). Tapping another tab animates rise→travel→land. The bubble records only preceding siblings in the capture-excluded host (BlurView output + accent-filtered tab row).
- Settings: "Material → OneMate material" switch on the Liquid Glass page; the optical-corrections caption says they apply to the classic renderer only. The synthetic lab is forced to the corrected renderer.

Validation: JDK 21/SDK 36 `:app:testWhatsappDebugUnitTest :app:assembleWhatsappDebug` — **453 tests, 62 suites, 0 failures/errors/skips** (+`KyantLensTest` 6, `BubbleMotionTest` 10, 1 OneMate-default test; two classic-default tests now pin `classic`). `tools/agsl_check.py` passes all three shaders under glslangValidator (not proof of AGSL/driver acceptance). Debug APK `com.waenhancer.community` 1.8.0-alpha1/18001, debug-signed, SHA-256 `3e209c00aab4765d9185c20179a6254fa1765535b8d75074074955735fe26e50` (last build before docs-only changes). `git diff --check` clean. Build environment note: Maven Central returned HTTP 429 repeatedly; a machine-local Gradle init script pointing at Google's Maven Central mirror was used (not committed).

Not validated: no device run. Unknown: the real look over WhatsApp content in dark and light themes, bubble frame cost (it re-records while pressed), BlurView drawing into a foreign RenderNode on the user's ROM, and the hidden-API reflection on `mListenerInfo.mOnTouchListener` (if it fails, any WhatsApp item touch listener is not chained).

Open decisions / next steps:
1. Device acceptance per the checklist in the audit doc (S25 Ultra, Liquid style, opacity at the recommended value). Record the APK SHA and versions.
2. Decide whether to hide WhatsApp's native active-indicator pill under the bubble. This needs the view that draws it in the user's build.
3. Optional: tilt-driven highlight (sensor inside WhatsApp; deliberately not ported), and `InteractiveHighlight`.
4. If the tint is too strong or weak on device, tune `KyantLens.SURFACE_ALPHA` and the slider mapping, not the classic `GlassSpec` variants.

## Previous task — optical reconstruction, 2026-10-09

Branch: `feat/glass-optical-reconstruction`, based on latest `master@cbbf20205a6da6ee2bffda2879d1c8245bca1b1e`. Published as ready-for-review **PR #84**: https://github.com/igorcv88/WaEnhancerXCommunity/pull/84. Implementation commit: `f4d39686c916b45992aa1d737b69d2b60f83361d`; its tree `8ccb35807e71123254b67f8af55852402de95a44` exactly matches the locally tested/committed implementation tree. A documentation-only follow-up records this publication; no code changed after the final verified APK. No related open glass PR existed; the six open PRs were dependency updates. No merge or workflow dispatch is authorized here.

The user explicitly selected GPT-6.1 Sol High and authorized autonomous implementation, tests, compilation and an integrated review-ready PR using `LAUDO_DEFINITIVO_OTICA_LIQUID_GLASS_WAENHANCERX_2026-10-09.md` as the complete current specification. The older entries below are history. The reported stable capture behavior is preserved; Search was OFF in the relevant videos and remains user-selected.

Implemented:
- Four runtime profiles: exact V2 baseline transfer, balanced/strong beta-only candidates, and reconstruction. Existing preferences resolve to baseline. An explicit **Apply reconstruction candidate (Clear off)** action sets all optical groups/profile/debug/displacement consistently without changing styles, opacity or enabled surfaces. Changes apply on WhatsApp resume via the existing preference bridge/revision keys; the settings labels and synthetic lab refresh together.
- Reconstruction prefilters residual detail at native resolution, integrates a five-sample Jacobian footprint, mixes linear numeric weighted contributions through PLUS, then applies material tint, directional micro-highlight/broad reflection/internal occlusion and contrast in one final pass, with one output encoding and one shape coverage. This is a two-scale approximation, not EWA/mips or measured Apple equivalence. Existing source selection, warp caps, native controls, transforms, capture graph/recovery/scheduling are retained. The floating bar's established BlurView/View finish stays baseline to preserve the user's convincing reference.
- RAW_INPUT, SHARP_ONLY, SOFT_ONLY, beta, Jacobian, footprint, coverage, final-no-light, final and capture-generation diagnostics in the same APK. Soft isolation works even when Filtering is off. Reconstruction protection diagnostics measure the composed final pixel. Existing grid/displacement/legacy-warp diagnostics remain available; only diagnostic legacy warp folds.
- API33+ synthetic GPU lab renders known native-pixel bars/step/diagonal/colour fields with the actual LensEffect graph and uses PixelCopy to export isolated graphical stages/final PNGs through the document picker. It captures only the module's own synthetic view, never WhatsApp. Private cached PNG/saved state handle rotation during export. Metadata can be copied (profile/groups/radii/physical dimensions/density/API/device/module/generation/status). The lab uses a dark LIQUID spec; actual light-theme/native-control acceptance remains separate.
- LiveBudget charges the reconstruction graph at 6 padded pixel-passes versus historical 3, a conservative work estimate, not GPU time. No shared-source architecture, GPU downsampling or battery improvement is claimed. Blur documentation now distinguishes requested Android radius from an unknown effective HWUI sigma.
- `tools/glass_optics_metrics.py` analyzes native PNG ROI luminance/ESF/LSF/MTF and encoded footprint scales, rejecting invalid inputs and stating the stationary-edge assumptions. CPU pixel goldens cover geometry/transfer/footprint under an explicit ideal-Gaussian reference; they are not driver images.

Validation:
- Full local JDK21/SDK36 Gradle `:app:testWhatsappDebugUnitTest :app:assembleWhatsappDebug` succeeded: **436 tests in 60 suites, zero failures/errors/skips**. The final settings-label/export corrections passed the same full incremental test and APK build. No source/dependency substitutes are used in the full build.
- `tools/agsl_check.py`: both legacy SHADER and corrected SHADER_V2 pass glslangValidator after AGSL-to-GLSL adaptation. This does not establish Android AGSL compiler/driver acceptance.
- PNG-metric synthetic smoke checks pass: native step/DC normalization, zero negative derivative share, rejection of an out-of-bounds ROI. `git diff --check` is clean.
- Debug APK: `com.waenhancer.community`, version `1.8.0-alpha1` / code `18001`, min API28 / compile API36, arm64-v8a and armeabi-v7a; 15,985,124 bytes. ZIP CRC and APK v2 signature verification passed. SHA-256 `ab841647c25940b50f7bd0e016567f078065bd40a0adb39dbebbce37d67058c4`. This is a debug-signed calibration build, not a release-key update.
- No device, GPU readback, visual A/B, frame benchmark or energy experiment was performed in this environment. The lab provides the mechanism to collect that evidence on the S25 Ultra; a shader/JVM/build pass is not visual acceptance.

Device next steps: [docs/GLASS_OPTICAL_CALIBRATION_2026-10-09.md](docs/GLASS_OPTICAL_CALIBRATION_2026-10-09.md) contains exact activation, diagnostic meanings, a compact A0–A6 matrix, native PNG/MTF instructions, capture and native-control regressions, and frame/GPU/energy acceptance. Run LIQUID, Headers/Input/Floating on, Search off, Clear off; compare baseline/balanced/strong/reconstruction before selecting a production material. Record APK SHA, module/WhatsApp versions, physical density/size and profile settings with each result. Validate actual alpha/colour/HWUI PSF and GPU cost, especially the new intermediate linear numeric contract, before declaring appearance complete.

## Historical task — 2026-10-06

Repository: https://github.com/igorcv88/WaEnhancerXCommunity

Unified base: `master` at `a951ab07b9ad0a74258c69bbe4dcd0a5a02a848a`. PR #65 merged as `d93e907133a4b753395cd01839ebf87b836c41be`; PR #64 merged as `a951ab07`. Their receipt/compatibility/glass changes are all carried by the current base. PR #66 merged as `39630849574457e4fadd9966e5b99d4797430c22`. Current working branch: `fix/public-glass-frame-clock`, based on that merged master; published as ready-for-review PR #67. The original #65 implementation was `47ba889050551df0f1128be0b2d70cb9b0e5410c`, followed by `b4bfe43d`.

The user now authorizes the staged upstream migrations and asked to review the unified default branch first, including both merged PRs' review comments. The required full build baseline is currently blocked at the Gradle distribution download and missing JDK 21. Implemented stabilization is documented below; framework migrations have not been represented as complete.

The user confirmed Community `v0.0.8`, ordinary WhatsApp `2.26.33.76`. Initial report said Hide Delivered was off; **the user corrected this: Hide Delivered was enabled**. Correct target behavior: receipts remain hidden before replying, but Send Blue Ticks upon Reply releases delivered/read state when the user sends a reply. Manual Send Blue Tick / Mark Viewed currently releases both, according to the user's two-phone comparison. Treat that as reported device evidence, not a test of this branch.

User decisions:

- Earlier #65 scope: compatible fixes and receipt correction. Current scope: unified runtime review followed by staged Kotlin/UI, Yuki/KavaRef/KSP, preference transport, DataStore and status/history migrations; translation/system emoji/public recordings remain separate features.
- Include all migrations/pending changes here and provide a prompt to start migration in a new instance.
- English reasoning/documentation/replies; ask for missing facts or user-dependent choices.
- Reuse related open PRs; create PRs ready for review, never draft. Workflows stay manual.

Earlier #65 open PR inventory: #64 `feat/app-wide-liquid-glass` at `8bdfbe9e1e583ebf3951cc16e8f56d717d68e5dc`, plus dependency PRs #63, #62, #61, #55, #54, #43. None covers receipts. #64 has since merged. The current review includes its rendering/capture code and comments; new device rendering evidence is still absent. Refreshed open inventory contains dependency PRs #63, #62, #61, #55, #54 and #43, with no related open stabilization/foundation PR.

## Receipt diagnosis and implementation

Source inspection of both the base and `v0.0.8` found:

1. `SeenTick.sendBlueTickMsg` queued an explicitly flagged read job before updating pending hidden-message rows to `viewed=true`. A worker could reach downstream guards before authorization was visible.
2. `HideSeen.hookEnforceHiding`, the direct incoming-message guard added in the previous upstream port, checked privacy flags without honoring a previously authorized/viewed record.
3. The modern dispatch hook suppressed an entire dispatch based on any unviewed hidden row or Hide Seen setting. The protocol hook also returned null for any old unviewed row, independent of receipt type. These broad rules could suppress delivery even when only Hide Read was selected.
4. Outgoing-job discovery used `Contains` for SendE2EMessageJob. Reply handling could route a chat reply into the visible status branch based on stale `currentScreen`.

Changes merged through #65:

- `ReceiptRelease.enqueue` publishes authorization before enqueueing, restores pending flags on authorization/enqueue failure, and preserves rollback errors as suppressed exceptions. `SeenTick` requires a successful DB authorization update before invoking the queue. The existing job `blue_on_reply` marker remains in place.
- The direct guard, dispatch gate, and protocol gate honor per-message authorization. Old unviewed rows are bookkeeping, not an unconditional command to cancel all receipt kinds. Read-specific hiding stays at read job/direct/protocol gates; the broad dispatch gate uses effective Hide Delivered (including custom privacy/ghost mode).
- Protocol bookkeeping records a hidden read only when it actually transforms a read receipt, or when Hide Delivered is active.
- SendE2EMessageJob discovery uses upstream's `EndsWith`, checks the instance, and uses the outgoing destination to choose chat/status handling.

Here `viewed=true` records explicit authorization/request to release a receipt, **not proof of remote acknowledgment**. Queue success is not server receipt success. No host packet trace or post-fix two-phone test has been obtained. Group batches, PN/LID conversion, background/notification replies, voice notes, view-once, and status routes need physical acceptance tests. Media played/view-once and status paths retain their existing separate logic; do not claim the text-receipt regression tests validate all those paths.

## Upstream audit and compatible ports

Full per-commit ledger: [docs/UPSTREAM_AUDIT_2026-10-06.md](docs/UPSTREAM_AUDIT_2026-10-06.md).

The previous original-upstream endpoint came from Community commit `26087b95`: `4d91b33cadd8d389e9b206ac9d31364152bd4460`. Audited `Dev4Mod/WaEnhancer` through `749c3cae4a1f1cffc2572a4a2365517ba6ce0322`, accounting for 55 subsequent commits, including the translation PR merge.

The X lineage URL in `SOURCE_URL`, `mubashardev/WaEnhancer`, returned HTTP 451 with a DMCA block. The user supplied the accessible `Dev4Mod/WaEnhancer` URL in response. A distinct accessible newer X snapshot remains unavailable, so newer X commits are **not audited**. A future agent needs an accessible repository or user-provided source snapshot to complete that part.

Compatible ports in this branch:

- `7cd51141`: exact outgoing message-job suffix.
- `02c63bd2`: slider values normalize before persistence and clamp after step rounding.
- `d42cec04`: shared download-document/tree path resolver accepts `raw:`, `msf:`, numeric IDs.
- `a27a81a8` / `068fa4df`, adapted subset: safe typed locked-contact list field, copies immutable lists and writes replacement. Keep Community's removal of locked contacts; upstream's filter keeps those contacts, the opposite behavior.
- `301a378b`, `1706457c`, `4ffb4204`: independent `MinorFixes`, narrowly initialized before DocumentPickerActivity via Instrumentation. Reuses initialized ML Kit context where available and supplies ProviderInfo if the manifest lookup fails. Failed lookup/initialization remains local to this compatibility fix.
- `bb8d5fb2` / `cdaded2a`: stream media download/decrypt via disk, validate key/length, use MIME-family fallback, separate every preview's dialog/files, and perform UI cleanup on its own UI path. Community retains its WebView preview. `MediaPreviewPayload` handles the encrypted payload excluding the existing 10-byte trailer convention; this port does not introduce MAC verification.
- `b6bbc238`: move online-status/presence work off row binding, bounded one-second cache, suppress repeated pending JID requests and check row JID before applying async results. Add newer last-seen anchor/producer-caller resolver while retaining the old anchor.
- `7e8f3714`: remove broad container layout animation from base/home fragments.
- `ced5040c`, `a4771a0e`, `64aaff6a`, `5290929c`: WA/Business catalog entries 2.26.35.xx–2.26.38.xx. These are candidate compatibility declarations, not device tests.

Already covered or intentionally separate: recording selection share/delete, module-package themed context, schema-aware backup/import/reset, Community versioned release naming/updater, and direct NoScrollListView height assignment. Original-upstream release numbers and reset-on-install behavior are not Community policy. Detailed reasons and remaining partial ports are in the ledger.

## Validation and next acceptance

- 14 focused JUnit tests passed: 5 receipt-policy scenarios, 5 immediate-worker/rollback cases, 4 streamed payload/corruption cases.
- Java 17 compilation check passed for 11 changed/new classes (`HideSeen`, `SeenTick`, `LockedChatsEnhancer`, `ShowOnline`, `MinorFixes`, `MediaPreview`, `MediaPreviewPayload`, `ReceiptPolicy`, `ReceiptRelease`, `RealPathUtil`, `FloatSeekBarPreference`), plus the extracted actual changed DexKit resolver. Android API 36 and DexKit APIs are real cached artifacts; unavailable internal/AndroidX/Material/Kotlin/OkHttp dependencies are represented by signature stubs. This is a partial type/API check, not an APK build or runtime test.
- Full `:app:testWhatsappDebugUnitTest` was attempted and blocked at downloading Gradle 8.14.5 (`Network is unreachable`). Project requires a JDK 21 toolchain while targeting JVM 17; available local runtime here is Java 17.
- `git diff --check` passed. Edited resource XML and the Git-mode-120000 CLAUDE.md symlink were verified.
- No workflow dispatched; no APK built or installed; no new device result.

Next physical check on the affected build: hide delivered + blue on reply enabled, verify one tick while receiving/reading without reply, send a normal chat reply, then verify two blue ticks on the sender without using the manual menu. Repeat with multiple pending messages and a notification reply. Compare with Hide Delivered off / Hide Read on: two gray ticks before reply, blue after reply. Confirm manual release, custom per-contact overrides, ghost mode, groups, self chat, PN/LID contacts, voice/view-once and status routes. Also check document picker, recordings list, online row recycling, concurrent media previews and cancellation.

## Unified review checkpoint — 2026-10-06

Review base: `a951ab07`; current branch: `fix/unified-runtime-review`. Detailed findings, scope and acceptance: [docs/UNIFIED_RUNTIME_REVIEW_2026-10-06.md](docs/UNIFIED_RUNTIME_REVIEW_2026-10-06.md).

Implemented:

- Correct #65's unresolved status-reply routing comment through resumed viewer + matching author PN/LID; keep outgoing contact routing for other jobs. Decouple status tracking from the manual-button toggle and correct `UserJid.getUserRawString()`'s null guard.
- Confirm #64's opacity comment was already fixed in `8bdfbe9e`; retain the 72% no-optics fallback. Fix whole-view capture exclusion so native text/children survive while material backgrounds suppress themselves; retain separate glass-host exclusion.
- Snapshot/concurrent activity and contact callback registration, per-feature dispatch error isolation, locked activity-map iteration, snapshot status menus and registration API for both download/share consumers. Isolate status menu build/click failures.
- Serialize receipt DB/cache reads and writes; prevent delayed hiding callbacks from revoking explicit authorization; report success only after one updated row.
- Preserve known version 4–6 edit history and original receipt rows on history upgrades. Archive the source receipt table, merge duplicates with authorization retained, recreate indexes and validate logical-row counts in the existing SQLiteOpenHelper transaction. Older row-ID schemas and downgrades retain their files instead of destructive resets. Below version 4, mapping remains unresolved and existing recovery can use an empty in-memory store.

Validation: 212 current-source JUnit tests passed across 27 classes, five production-SQL SQLite migration/rollback cases passed, partial Java 17/API 36 checks passed, all resource/manifest XML parsed and `git diff --check` passed. These are offline tests/API checks with the specific shims/signature stubs described in the review report. They do not establish a full APK or device result. No workflow dispatched.

Full build attempt: `./gradlew :app:assembleWhatsappDebug :app:testWhatsappDebugUnitTest --no-daemon` failed at Gradle 8.14.5 distribution download (`Network is unreachable`) before project configuration. Only Java 17 is installed. Need an accessible JDK 21/Android SDK 36 environment with Gradle/dependency access to establish the mandatory baseline. Keep framework stages pending until that is resolved.

Refreshed `Dev4Mod/WaEnhancer/master`: still `749c3cae4a1f1cffc2572a4a2365517ba6ce0322`, zero newer commits. The X-lineage source remains unavailable as previously recorded. Original installed evidence remains Community v0.0.8 / WhatsApp 2.26.33.76; no new installed build evidence was supplied.

Published ready-for-review [PR #66](https://github.com/igorcv88/WaEnhancerXCommunity/pull/66), without merging. Its implementation commit is `be90f84475be867b722fc8aaca16850ea6d14bfe`; the remote implementation tree matches the locally validated tree `a8e757797f2ddcb02afdadc71f8262e81c1983fe`. #64's already-fixed opacity thread is resolved; #65's routing thread remains open until its corrective PR is merged.

Next: establish the full baseline; start the first Kotlin UI slice with Java-compatible signatures, then advance through the dependency order below. Preference transport's eager editor IPC, unacknowledged commit and dropped trailing hydration notifications require correction in that stage. Translation, system emoji, public recording storage, contact-picker and remaining compatibility ports remain separate.

## Pending migration program for a new instance

The user requested a new-instance migration prompt. The foundation migrations below remain **unimplemented**. Current stabilization implements prerequisite runtime/data fixes, with a full build baseline still required before framework adoption. Begin by refreshing origin/upstream refs and reading this branch/PR: carry the receipt fix forward whether it has merged or remains open. Audit commits newer than the pinned upstream head rather than assuming the snapshot is still latest. Reuse related migration PRs if present; otherwise open ready-for-review migration PRs linked to this task.

### Suggested sequence and concrete source anchors

1. **Inventory and build baseline.** Compare the actual current Community tree to the pinned original-upstream snapshot. Map features, Java/Kotlin APIs, injected/standalone contexts, preferences, DB stores, resources, lazy loading and diagnostics. Establish a full JDK 21 APK/test build and document an independently installed version baseline. Update `ARCHITECTURE.md` when an authorized migration changes implementation, while retaining identity, data and trust boundaries.
2. **Kotlin UI and shared infrastructure**, `205ed7b6`, `e94bbe1c`, with `21e46c8c` and `0814d8a4` resource/context fixes. Convert/adapt classes incrementally; retain Community's settings editors, embedded settings, FeatureCatalog, UI search, updater, backup flows and theme controls. Keep Java/Kotlin interop signatures compatible during staged conversion. The upstream UI conversion includes 107 files and is not a drop-in patch for this fork.
3. **YukiHookAPI/KavaRef/KSP**, `9a768f9b`; subsequent loader corrections `0aed9011` and `df47d4f1`. Upstream snapshot adds YukiHookAPI 1.3.2 and KavaRef core/extension 1.0.3; verify current compatible dependencies before adoption. Source build adds the Yuki Xposed KSP generator, reserved package ID `0x64`, and explicit asset/resource merge dependencies on `ksp<Variant>Kotlin`. Establish exactly one functional generated entrypoint, reliable resource loading and per-feature install/error/trigger diagnostics. Preserve lazy feature ordering, module/host class loaders, current receipts fix and Community's app identity. Verify generated assets in the APK; source compilation alone does not prove LSPosed loads it.
4. **Preference bridge**, `92211b6e`, coordinated with step 3. Upstream migrates to crossbowffs RemotePreferences and removes its world-readable workaround. Community already has `HookProvider`, `ProviderPrefs`/schema allowlisting and `private_config`. Compare contracts; retain caller checks and public/private separation in the chosen transport. Verify UI changes reach hooks, hook writes return to the module safely, restart broadcasts remain coherent, and backup/restore includes only intended domains.
5. **Resolver cache/DataStore**, `2d646d00`. Adapt memory-first typed/validated codecs, namespaced keys, serialized/batched writes and cache invalidation across host APK/version/account changes. Evaluate upstream's synchronous initial load (`runBlocking`) in the host startup path. Preserve valid legacy cache data where useful, refresh invalid entries, and scope corruption recovery to regenerable cache. Include WppCore/ReflectionUtils/MediaQuality changes bundled with the cache commit only after comparing their semantics.
6. **Status/provider plumbing**, `be375d38`, and upstream Room-based history/FStatus dependencies where required. Community uses `StatusItemWaex`, adapted `MenuStatusListener`, and SQLite `MessageHistory`. Migrate all providers/consumers together; preserve the existing hidden-receipt rows and explicit authorization semantics. If adopting Room/history entities, write a data-preserving migration from Community's actual schema and validate old/new account stores and rollback. Room adoption is a design/compatibility task, not an already-applied port.
7. **Feature ports after the foundation.** Implement configurable translation/context menu, default emoji, public recording storage, and remaining compatibility subsets below in focused PRs. Update the handoff and source ledger as each item is completed; a migration of file syntax/framework does not automatically complete a feature port.

### Pending feature and compatibility work

- **Translation**: `342c557f`, `9ce0f6be`, `0814d8a4`. Global/per-chat source/target language settings, opt-in automatic translation, context-menu manual translation, inherited settings and reset, PN/LID normalization, full group IDs, view recycling, weak UI references, bounded cache/pending/failure backoff. New Google requests should follow the user's explicit opt-in choice. Community currently hooks UnityMessageTranslation and defaults target to locale; upstream replaces that dependency with its own UI/provider. Carry the shared CopySelectionMessage action behavior forward when adapting ContextMenuActionProvider.
- **Default/system emoji**: `ee54e8f9` and the upstream feature's dependencies. Subclass traversal for draw/getSize spans and emoji-text validation need the full feature, settings/catalog exposure and rendering checks. Community has no DefaultEmoji feature to patch directly.
- **Public storage and call recordings**: `e548ff31`. Adapt MediaStore pending URI lifecycle, failure cleanup and saved-location notifications; align RecordingsFragment discovery, sharing/deleting and backup with URI outputs and fallback paths. Community already supports selection share/delete (`eb0a2ed7` equivalent), so retain that implementation.
- **Contact picker**: remaining `21e46c8c` nullable build/attach/resource fallbacks. ModuleContextWrapper is already module-package themed; incorporate actual missing behavior without duplicating a second module resource context.
- **Audio/resolver/reflection subset**: remaining `a27a81a8`; compare narrower audio-origin strings/primitive matching and audio-type behavior against Community's existing features before porting. Keep argument helpers' supported semantics, including index handling, and record version-specific evidence.
- **Earlier deferred upstream features** recorded in Community commit `26087b95`: account-specific WhatsApp preference reading (`CDSharedPreferences`, `b376762f`) and CaptureDevice (`ce90c7dd`). Community already ports account data directory resolution, intent-based current conversation JID and typed ShowOnline args. Reassess the deferred reader/device feature when its dependencies are present; do not mark them as implemented by this audit.
- **Separate X source availability**: obtain an accessible newer source/commit history for the X lineage if the user wants that audit completed. The DMCA-blocked URL supplies no new source evidence.
- **Liquid Glass #64** is now merged into the unified baseline. Preserve its opt-in adapters and capture/resource contracts during framework conversion; its physical calibration is still pending.

## Conversation log

- 2026-10-06, Codex: fetched current Community and original-upstream histories; recorded the X API block. User supplied installed versions and corrected Hide Delivered to enabled. User selected compatible fixes now, new features/migrations separately, then explicitly requested migration state and a startup prompt for a new instance. Implemented the fixes and validation above. Published PR #65, ready for review. The remote implementation tree was verified to match the locally validated tree (`dac5266ed21bfeec25a36c1f769f35005cb49dc6`).

- 2026-10-06, Codex: user merged #64/#65 and requested immediate unified-runtime review before migration. Implemented the findings above, refreshed upstream and published ready-for-review PR #66 without merging. The framework migration gate remains blocked by the full build environment; no APK or physical validation is claimed.

## PR #66 P1 follow-up — 2026-10-06

Confirmed review thread `PRRT_kwDOT1qrJs6pldOj`: matching only the visible author allowed a delayed reply to status A to release status B from that author. Replaced automatic viewer-based selection with lookup of the outgoing job's `id`, an explicitly outgoing host key and its original quoted status key. Validate the exact incoming status ID and author PN/LID; pass only that item in an immutable list to the receipt worker. No visible-item fallback is permitted. Manual single/all-status actions retain their selected-list behavior. An unavailable outgoing identity skips automatic release for that job; the host `id` field/original-key resolver/lookup must be checked on-device, including ordinary chat replies. Avoid the legacy `Key(String, UserJid, boolean)` constructor here because it currently hardcodes incoming keys, and avoid the original-key wrapper's outgoing-message cache.

Validation: 216 offline JUnit tests across 27 classes passed after compiling the changed selector/test source; four additional regressions cover delayed A/B selection, missing/wrong quote, own/chat quote rejection and immutable queued selection. Partial Java 17/API 36 hook compilation and `git diff --check` passed. Initial harness invocation from the repository root failed three source-path checks; rerunning from the required `app` directory passed. Full APK/device checks remain blocked as recorded above. Update the existing ready-for-review PR #66; do not merge or dispatch workflows. Next physical acceptance: reply to A, advance to B before the queued send runs, and verify only A is released; repeat after closing the viewer and with PN/LID contacts and normal/notification chat replies.

## Public Android SDK build fix — 2026-10-06

The user supplied a runner failure at `:app:compileWhatsappDebugJavaWithJavac`: `Choreographer.getFrameTimeNanos()` is absent from the public SDK. `libdexkit.so` stripping is a nonfatal warning. The prior cached Android 36 artifact was a framework jar exposing hidden APIs, so earlier partial API checks did not establish public-SDK compatibility. The full baseline remains incomplete despite the runner reaching Java compilation.

Replaced the hidden call with a shared UI-thread `GlassFrameClock` fed by public `Choreographer.postFrameCallback` timestamps. Coalesce requests across windows, retain once-per-token pre-draw capture/budgeting, and retain the 100 ms software fallback. Bootstrap handles the initial missing token. An idle-to-active first traversal may retain the previous backdrop until the next callback. Callbacks do not self-schedule or invalidate views and retain no provider references.

Validation: three clock regression tests passed; partial renderer/backdrop/adapters/settings compilation passed using the public API 36 SDK stub jar mirrored by `Sable/android-platforms` at `1e98db1a199e8f7f85541af26bfc27019501b132` (confirmed hidden getter absent). Third-party/module signature stubs remain; full APK and frame/device acceptance remain pending. `git diff --check` passed. No workflow dispatched. Published ready-for-review [PR #67](https://github.com/igorcv88/WaEnhancerXCommunity/pull/67), without merging, because #66 has merged. Implementation commit `ccf46969fc6bcfa3580802466426e4a0b907d9fe` has the validated tree `70a0171d234c8baaba409edb9ac902fe1e8d2ba1`. Next: rerun the user's manual full build on the follow-up head, then validate motion, idle resume, multiple windows and bootstrap before marking the build gate complete.

## Preference-bridge audit — 2026-10-06

Branch `ccr-dd7125c8-r29snt`, based on master `88f5799` (PR #67 merged). User report: none of the eight #64 Liquid Glass surfaces worked inside WhatsApp, while the floating bar did.

Root cause (confirmed in code): `HookProvider.get_all_preferences`/`get_preference` serve only keys that `PreferenceSchema` marks `Store.PUBLIC`, and `put_preference` rejects unknown keys. The `LiquidGlassSettings.Surface` keys (`liquid_glass_{toolbars,search,fab,composer,quotes,bubbles,cards,panels}`) were never registered, so `AppLiquidGlass` always read `false`. Same bug class as PR #60. `AppLiquidGlass` installs its hooks unconditionally and gates at runtime, so registration is the whole bridge fix.

Audit of every literal hook-side read (`prefs|pref|mPrefs|activePrefs.getX("key", …)` under `xposed/`), tile-service keys and key constants found the same defect elsewhere:

- `ghostmode_actual`, `dndmode_actual`: Ghost/DND state toggled by QS tiles and the WhatsApp home menu. Absent from schema → hooks (`HideSeen`, `FreezeLastSeen`, `TypingPrivacy`, `DndMode`, `MenuHome`) always saw `false`; the home-menu toggle's provider write was also rejected. Registered PUBLIC_SETTING/PUBLIC.
- `call_recording_use_root`: written after a successful `su` check, read by `CallRecording`. Registered RUNTIME/PUBLIC (device-local, not exported).
- `custom_versions_wpp`, `custom_versions_business`: user-added supported versions read by `FeatureLoader`. Registered STRING_SET PUBLIC_SETTING/PUBLIC.
- `ContactOnlineNotificationsTileService` toggled nonexistent key `show_toast_on_contact_online`; the real setting is `showonline`. Fixed tile and MainActivity long-press scroll target.
- `BaseTileService` always wrote the default (public) file; `SmartTypingTileService`'s `always_typing_global` is schema-PRIVATE, so tile and settings screen diverged. Tiles now use `PreferenceStores.storeFor`.
- `BasePreferenceFragment` used `waex_color_mode`/`waex_color_preset`; real keys are `wae_*`, so preset disabling under Monet and activity recreation never ran. Renamed.

Regression tests: `LiquidGlassSettingsTest.everySurfaceKeyCrossesTheHookBridge`; `PreferenceSchemaTest.everyHookReadKeyCrossesTheBridge` (source scan with a documented allowlist of no-writer defaults), `everyTileKeyIsInTheSchema`, `hookStateKeysArePublic`. Negative check: with the original schema/tile, all four fail naming the broken keys.

Validation: this container now has JDK 21 + Android SDK 36 (installed in-session). `./gradlew :app:testWhatsappDebugUnitTest` passed: 338 tests, 44 classes, 0 failures. `./gradlew :app:assembleWhatsappDebug` succeeded — first full APK build of the post-#67 tree (confirms the public-SDK `Choreographer` fix compiles). Release variant/signing not built. Maven Central rate-limited (429) twice before succeeding. No workflow dispatched, no device test.

Reported, not fixed (need product decisions):

- `always_typing_global`/`_mode`/`_target`/`_contacts` have UI and a tile but no hook consumer; the global Always Typing feature appears unimplemented in hooks (per-contact `AlwaysTyping` lives in CustomPrivacy JSON).
- `HookBL` reads `bootloader_spoofer_default_xml`, which nothing writes; non-custom bootloader spoofing is a no-op. Embedding key material would violate the invariants.
- Module-only keys absent from the schema (`update_alert_frequency`, `downgrades_enabled`, `obsolete_downgrade_notice`, `community_repo_stats_*`) are not bridge failures, but are excluded from settings backup.
- The source scan only sees literal keys; constant/variable keys are covered by targeted tests (Glass, bottom bar, custom versions).

Next device check: install over the current build without clearing data; enable only Toolbars and Composer, force-stop WhatsApp, reopen. If both render glass, the bridge was the global blocker; then evaluate per-surface discovery (Bubbles DexKit resolver, Panels Dialog/PopupWindow hooks, GlassSurfaceCatalog IDs on 2.26.33.76). Also verify Ghost/DND tiles and home-menu toggles now affect behavior, the contact-online tile toggles `showonline`, and root call recording uses root.

## Liquid Glass startup crash — 2026-10-08

PR #68 merged as `7d62edc`. Branch `ccr-dd7125c8-r29snt` was restarted from that master for this follow-up.

User report (device, after updating to a build containing #68): WhatsApp opens on the last conversation, header/quotes/bubbles show the no-optics fallback material for about one second, then the process dies. The user's screenshot confirms the fallback drawing on toolbar, quotes and bubbles before the crash. No logcat/tombstone was supplied yet.

Diagnosis (from code, not yet confirmed by a log): #68 made the surfaces reach the hook for the first time, so #64's app-surface optics path ran on a device for the first time. `SharedGlassBackdrop` recorded the window into a `RenderNode`; `GlassMaterialDrawable` drew that node inside each bound view's background. On a hardware canvas `View.drawBackground` records the background into the view's cached `mBackgroundRenderNode`, so the window recording references a node that draws the material, which draws the recording: a display-list cycle. HWUI recurses on the RenderThread and crashes natively. The drawChild capture hook cannot prevent this (background nodes do not go through drawChild), and Java try/catch cannot contain it. Timing matches: fallback before the first capture, crash when the first optical frame closes the cycle. The floating bar uses `GlassSurface`, a separate pipeline, which is why it never crashed.

Fix: remove the GPU `RenderNode` capture and its optical branch. App-surface glass now samples the existing software bitmap snapshot (≤400k px, ≤0.35 scale, ≥100 ms between captures), which holds pixels, not references, so no cycle can form. A child that throws during capture (for example a hardware bitmap that a software canvas cannot draw) is now skipped and logged instead of aborting the whole capture. Invariant added to `ARCHITECTURE.md`.

Trade-offs: the backdrop updates at most every 100 ms (a throttled frame schedules one trailing capture so an idle UI does not keep a stale snapshot; Codex P2 on #69) and at reduced resolution, so glass can lag behind fast scrolling; software capture runs on the UI thread (cost not measured on a device). The ripple capture guard now never triggers (hardware canvases only) and is retained as harmless.

Validation: `:app:testWhatsappDebugUnitTest` 338 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded. No device test; the cycle hypothesis is unconfirmed until a crash log or a passing device run.

Next: user builds via the manual workflow and installs over the current build. If WhatsApp is still unreachable, turn the surfaces off in the module app (or disable the module for WhatsApp in LSPosed) and collect `adb logcat -b crash` / the LSPosed log. Then repeat the narrow test (Toolbars + Composer only), then the remaining surfaces one at a time. Consider a crash-loop guard that disables app-surface glass after repeated early process deaths.

## Liquid Glass rebuilt on WaThemer's pane model — 2026-10-08

PR #69 merged as `eaccbfd`. Branch `ccr-dd7125c8-r29snt` restarted from that master.

User device report after #69 (screenshots): no crash, but the glass sampled the wrong content (the composer showed a sticker that had been above it before a scroll), refreshed at roughly 5–10 FPS and was pixelated; the header and search showed nothing behind them. Causes: #69's fallback was a full-window software snapshot at 0.35 scale and at most 10 Hz, so the composer showed a stale snapshot; and in WhatsApp's native layout nothing passes behind the header, because the list starts below it and the bar has an opaque fill.

Upstream review (user request): the port's primary source is WaThemer, `ayane-04/wathemer@d39b293` (GPL-3.0), per `docs/LIQUID_GLASS_PORT_AND_HEADSUP_2026-10-01.md`. WaThemer never samples from a view's own background. Each surface gets a `GlassView` pane added beneath it (index 0, no reparenting). `BackdropCapture` records only the pane's region on the GPU, from a named source subtree (the message list host or coordinator) over the wallpaper underlay. It refuses any source that contains the pane, directly or through another pane (`safeToCapture`), and falls back to underlay only. It refracts and then blurs, recapturing every frame while moving and every 250 ms when idle. `GlassConversation.kt` floats the header holder and footer with negative margins, pads the list with `clipToPadding=false` so rows scroll behind the chrome, and clears WhatsApp's bar fills.

User decisions: port WaThemer's model; messages may scroll behind the header and composer.

Implemented in this PR:
- `theme/GlassPane`: a port of `GlassView`/`BackdropCapture`, with `LiquidLens` (the floating bar's proven shader) as the optics. It does a 1/4-resolution GPU region capture of the source over the underlay, applies the lens as a `RenderEffect` on a full-size node, and draws the static material below Android 13 or when the lens fails.
- `theme/GlassPaneGraph`: the pure-logic loop guard, with 6 JVM tests (sibling allowed; ancestor, self and direct/indirect reach-back refused; underlay-only safe).
- `ConversationGlassPanes`: a header band (wallpaper only, as in WaThemer), a header capsule (source: coordinator) and a composer pane (source: the list host). The holder and footer float, the list is padded and kept at its end, and WhatsApp's fills are cleared. Every change is recorded and restored when TOOLBARS/COMPOSER is switched off. The send button keeps the static material path.
- `AppLiquidGlass`: the drawChild software capture and its sampling were removed. It now has ripple and `AbsListView.drawSelector` guards that apply while a pane records, and it skips views that panes own. `GlassMaterialDrawable` is now static material only.
- Removed the dead live-sampling code: `SharedGlassBackdrop`, `WindowStackBackdrop`, `GlassWindowOrder`, `GlassFrameClock`, `GlassRenderPolicy`, and their 14 tests.
- Settings copy and `ARCHITECTURE.md` updated.

Not ported yet (they use the static material, with no live sampling): the home header and search (WaThemer `GlassToolbars.kt`/`GlassSearch.kt`), bubbles, cards, panels, quotes and FAB. The header band and pill have no underlay if `conversation_background` does not exist in this WhatsApp version; the pane then shows the source or static material. The idle heartbeat recaptures each pane every 250 ms while a chat is open (WaThemer behaviour).

Codex review (3× P2, all confirmed and fixed): screens are released on window close because the weak key was kept alive by its own panes; a replaced footer or list is restored with its own recorded values before the new one is recorded; header geometry is resolved before any mutation, so a renamed toolbar or Back button leaves the header native.

Validation: `:app:testWhatsappDebugUnitTest` 330 tests, 0 failures (338 − 14 removed + 6 new); `:app:assembleWhatsappDebug` succeeded; `git diff --check` clean. No device test. WaThemer's view IDs (`search_fragment_and_toolbar_holder`, `coordinator`, `footer`, `input_layout`, `whatsapp_toolbar_home`, `conversation_background`) and FrameLayout parents come from its source for its WhatsApp build, not from 2.26.33.76 evidence. A mismatch is logged (`[LiquidGlass/App]`) and that pane is skipped.

Next device checks: open a chat with Headers and Message input enabled. Scroll and verify the messages pass behind and are refracted live (not a stale copy), that the first and last messages rest clear of the chrome, and that the keyboard, reply preview, voice recording, selection mode and search in chat all work. Then switch both off and confirm the native layout returns without reopening the chat. Collect the `[LiquidGlass/App]` and `WaEnhancerX/GlassPane` logs.

## Live glass on every surface; neutral fallback — 2026-10-08

PR #70 merged as `2bafc9a`. Branch `ccr-dd7125c8-r29snt` was restarted from that master.

Device feedback on #70 (screenshots): the conversation header and composer look right ("perfect"), with messages passing behind them without lag. The user asked for all surfaces to get the same treatment. Two more reports: (1) the fallback seen in power saving, and briefly on the composer while taking a screenshot, is a flat green slab; they want it transparent or minimal, with no GPU effect. (2) The look is "not exactly iOS": too colourful, less like a pane of glass. They like the colour and could not say what to change. Not changed in this PR; see below.

Root causes:
- The fallback came from `GlassSpec.resolve(..., blurSupported=false)`, which applied a 72% fill floor plus an accent `refractionColor` gradient (WhatsApp green). It is used by the floating bar in power saving (`GlassRenderer.blurSupported` is false) and by `withoutOptics()`.
- The composer flash is most likely a dropped display list during the screenshot overlay. The pane drew the fallback until its next capture.

Implemented:
- `theme/LiveBackdrop`: the GPU recording and lens engine extracted from `GlassPane`, shared by panes and drawables.
- `theme/BehindRecorder`: records what the window draws beneath a view: each ancestor's background, plus the overlapping siblings drawn before the branch (ordered by Z, then index). Ordering makes the relation antisymmetric, so two surfaces never record each other. Siblings containing a live `GlassPane` whose explicit source holds the target are skipped. Pure ordering and overlap logic has 5 JVM tests.
- `GlassMaterialDrawable`: a live mode (`captureBehind`), with the static material when the lens is unavailable. It is used for every non-pane surface: other headers, search, FAB, quotes, bubbles, cards, panels.
- `AppLiquidGlass.Session`: one pre-draw pass per window records all live surfaces on the same draw order. It captures every frame while there is motion (scroll or layout) and every 250 ms at rest. Budget: on-screen surfaces only, top to bottom, until their area reaches one window, at most 32.
- `GlassPane`: uses `LiveBackdrop`, and recaptures immediately when its display list was dropped. It may draw its live glass inside another surface's recording, which ordering makes safe.
- Fallback: no accent glow without blur or optics, and a 58% fill floor (was 72%). This applies to the floating bar's layered path too.
- Settings copy and `ARCHITECTURE.md` updated.

Not in this PR:
- Home header and search have live glass, but nothing scrolls behind them yet. Porting WaThemer's home layout (`GlassToolbars.kt`/`GlassSearch.kt`: list extension, lifts, list card, search overlay) is the next PR.
- iOS-likeness is a tuning question for the user. Candidate levers: lower saturation boost and accent tint, a thinner rim and bevel, less displacement, and more transparency.

Codex review (2× P1, 1× P2, all confirmed and fixed): fallback specs now bypass the live pipeline entirely (`LiveBackdrop.wantsLive`); an intentional release no longer counts as a dropped recording, so idle cadence returns after scrolling; a binding whose capture throws keeps the static material without stopping the others.

Validation: 338 JVM tests, 0 failures. `:app:assembleWhatsappDebug` succeeded. `git diff --check` is clean. No device test. GPU cost with many live bubbles is unmeasured; the area budget bounds it to roughly one window of lens per frame while scrolling.

Next device checks:
- In a chat with bubbles, quotes and the composer enabled, scroll fast and check frame smoothness and that no bubble flickers between live and static.
- Check contact info cards, menus and dialogs, and the FAB on home.
- Turn on power saving and confirm a neutral translucent look on the floating bar and all surfaces.
- Take a screenshot and confirm no green flash.

## Optical report review (user's "Laudo técnico Liquid Glass", 2026-10-08)

PR #71 merged as `224e88c`. Branch `ccr-dd7125c8-r29snt`, restarted from that master; this entry is published as ready-for-review PR #72 (docs only, not merged). The next implementation PR should restart this branch from master once #72 merges, or reuse #72 if it is still open. The user supplied a technical report. It audits `2bafc9a`, which is PR #70, before #71. It keeps the report outside the repo; the user re-attaches it. This entry records the assessment and the agreed starting point for the next session.

Verified against current code (`224e88c`):
- **LG-01 warp fold.** The shader samples `u = s + A(1−s/b)²` with `A = 0.62·b·c` (`MAX_DISPLACEMENT = 0.62`, `MAX_BEVEL_FRACTION = 0.32`). `du/ds` at the rim is 0.008 on flat edges (c = 0.8) and −0.24 at the ends (c = 1). The ends fold back over the first ~19% of the bevel. This explains the stretched or duplicated text at the composer top and the header edge in the user's screenshots. Confirmed.
- **LG-02 / LG-07 input is effectively full resolution.** `LiveBackdrop` records with `scale(1/4)`, then `scale(W/w)` into a `RenderNode`. That is a display list, not a raster, so HWUI rasterises text at full resolution and nothing is downsampled. The "quarter-size recording" wording in `LiveBackdrop`/`GlassPane`/`ARCHITECTURE.md` is therefore wrong. The lens's own blur is `t·uBlur` (zero at the rim, a sparse 9-tap), so text behind the composer stays sharp and readable, and gets stretched at the rim. Confirmed.
- **LG-06 scale rounding.** Net scale `W/(4·ceil(W/4)) ≠ 1` when W is not a multiple of 4. Confirmed; now in `LiveBackdrop.capture`.
- **LG-03 no adaptation for panes and drawables.** `GlassSpec.adaptTo()` is used only by `GlassSurface`. Confirmed.
- **LG-05 colour.** `uSat` reaches 1.55 for LIQUID, plus dispersion of 0.55 (R–B up to 2·uSpread) and a specular gain. This matches the user's "too colourful". Confirmed.
- **Tint.** LIQUID fillScale 0.26 × recommended 10% is about 2.75% tint. Confirmed.
- **LG-11 shader recreated on tint change.** `LiquidLens.apply` keys on `fillColor` and resets the active/press uniforms (floating bar). Code confirmed; the symptom is not reproduced.
- **LG-12 budget.** `GlassBudget` counts only `GlassSurface`. #71 added a per-window area budget for drawables; panes are still uncounted.

Outdated by #71 (the report predates it):
- Non-pane surfaces are no longer static; they are live via `BehindRecorder`.
- The fallback is now neutral, with a 58% floor and no accent glow.
- `LiveBackdrop` now holds the capture engine.
- `wantsLive` skips the GPU path in power saving.

Assessment: the report's diagnosis is correct and its priorities are right (geometry, then filtering and contrast, then colour and finish). Its heavy instrumentation (full telemetry schema, 2D Jacobian tooling, linear-colour pipeline) is sound but should follow the visible fixes, not block them.

Agreed next steps (A/B, one variable at a time; each a focused PR):
1. **Geometry.**
   - Cap the effective `A/b ≤ 0.35` after all multipliers, with a starting range of 0.22–0.32.
   - Fix the scale pair: record with `w/W`, `h/H`.
   - Add a JVM test of `du/ds ≥ 0.30` over the profile.
   - Correct the "quarter-size" docs.
2. **Filtering and legibility.**
   - Give the lens a real low-pass input: a separable Gaussian via a chained `RenderEffect.createBlurEffect`, or a real raster downsample, mixed with the sharp input by depth (β).
   - Make tint and contrast protection independent of the aesthetic slider.
   - Adapt panes and drawables to backdrop luminance (`adaptTo` or local stats, τ 80–160 ms).
3. **Colour.**
   - Saturation at 1.0–1.15.
   - Dispersion off, then R–B at 0.5–1.5 px.
   - `layout(color)` uniforms.
   - Offer "Clear (iOS)" as a separate variant if the user still wants it.
4. **Temporal and budget.**
   - Damage-driven capture instead of the 250 ms heartbeat.
   - Count panes in a budget.
   - Preserve interaction uniforms across tint changes.

Device evidence the user can provide on request:
- Native PNG screenshots (the report notes the earlier ones were JPEG bytes with a `.png` name).
- Screen recordings of the scenarios in report §13.3.
- Optionally `adb shell dumpsys gfxinfo com.whatsapp framestats` or a Perfetto trace while scrolling.
- The installed module build/SHA and WhatsApp version.

## Liquid Glass optical corrections, all groups (LG-01..LG-13) — 2026-10-08

Branch `claude/new-session-l41wpa`, restarted from master `7b86573` (PR #72 merged); published as ready-for-review PR #73 (not merged). One integrated PR, as the user asked; this supersedes the plan above for one PR per step. Focused commits, in order: lens model and Jacobian tests; corrected shader; stored switches; capture, timing and budget; settings UI; calibration image; docs.

**What ships.** There is a second renderer behind experimental switches. It is off by default, and off is the original renderer, unchanged: same shader, quarter-scale capture, transforms and 250 ms heartbeat. To use it: Liquid Glass page → *Optical corrections (experimental)*. The master switch turns it on, and every group defaults to on. The *All improvements* and *Original* presets set the master switch. `AppLiquidGlass` publishes the switches on every WhatsApp resume, so no restart is needed. Dependencies are enforced in `GlassOptics.resolve`: adaptive needs filtering, and Clear needs adaptive.

| Group | Report items | Implementation |
|---|---|---|
| 1 Geometry | LG-01, 06, 08 | `LensModel` + `SHADER_V2`. The warp comes from a geometry shape with corner radius ≥ bevel, so the offset is zero before the medial axis. Amplitude is `lens·0.28·bevel`, capped at 0.35·bevel after the curvature bias (now smooth `n.x²`) and the selected-tab band (now a smooth band of width ≥ max(1.6·bevel, 6px)). Red and blue are the same profile at `A∓Δ`, capped the same way. Recording is 1:1. Placement is exact: `inverse(G_target)·G_view` via `transformMatrixToGlobal`, plus the view's own scroll. |
| 2 Filtering | LG-02, 07 | A two-pass `RenderEffect` graph: lens over the platform Gaussian (σ = blurRadius·0.8dp; LIQUID ≈ 4dp), composited over the lens on the sharp input with β = 0.15 at the rim → 1 at 0.65 bevel. The recording is padded by 3σ+2. The 9-tap blur is used only with filtering off. |
| 3 Adaptive | LG-03 | In-shader contrast protection from the filtered backdrop. It uses a closed-form share toward a protection colour opposite the content colour (target 4.5:1, max 0.70; Clear: 3:1, max 0.85) and is active only in the body (t 0.3→0.8). The tint is pulled 0.55 toward the local backdrop. The bar's sampled colour is smoothed, τ = 120 ms (`ColorSmoother`). No CPU readback was added. |
| 4 Colour | LG-05, 09, 13 | Linear sRGB for saturation/tint/protection (`toLinearSrgb`/`fromLinearSrgb`), and `layout(color)` uniforms. Saturation is 1.10 (was 1.55). R–B separation is ≤ 1.5px total and the hairline separation ≤ 0.75px. Lit gain is 0.18 (was 0.26), away 0.07 (was 0.10), hairline 0.75 (was 0.86), and the flat ×1.06 gain is removed. Lighting stays in encoded values (an artistic term, named as such). |
| 5 Temporal | LG-10, 11, 12 | `CaptureScheduler`: captures the frames the window draws anyway, never invalidates on a timer, captures at rest at most every 33ms with one trailing frame, and recovers a dropped recording at once. Value-keyed effects: `GlassSpec.equals`, and an identical re-resolved material keeps its effect. Selected-tab/press uniforms survive material changes. Live panes count in the per-window budget the drawables spend. |
| Clear profile | user request | `GlassSpec.clearProfile()`: tint ≤ 3%, blur ≤ 3, no dispersion, quieter rim, on app surfaces only (the bar keeps its own style). It uses the same renderer. |

LG-04 (provider contract): both providers (BlurView bar, recorded panes/drawables) now get the same corrected lens and the same filtering graph. They still differ in what reaches the lens: the bar's input is BlurView's downscaled bitmap. A shared provider was not attempted, because merging sources risks recursive capture.

**Diagnostics (developer block).** A view selector: raw input, displacement field, Jacobian heat map (green σ_min ≥ 0.30, yellow lower, red fold), synthetic grid, protection/β. There is also a refraction amount slider, clamped to 0.10–0.35. The `[LiquidGlass/App] optics <key>` log line identifies the active switches. `WaEnhancerX/LiveGlass` logs each surface's corrected parameters (size, padding, σ). `tools/liquid-glass-calibration.png` (generated by `tools/make_calibration.py`) is the calibration backdrop to send to oneself.

**Validation (this container).**
- `:app:testWhatsappDebugUnitTest`: 377 tests in 49 classes, 0 failures (338 before + 39 new).
- `LensJacobianTest`: 5184 surface configurations, 2.5×10⁸ channel samples. Min σ = 0.3006, min det = 0.196 (worst: LIQUID 640×132, r = 0, at the cap). The legacy map is confirmed to fold.
- `:app:assembleWhatsappDebug` succeeded.
- `tools/agsl_check.py`: both shaders pass glslangValidator after an AGSL→GLSL translation.

**Not validated.** None of this has been run on a device.
- AGSL acceptance of `SHADER_V2` on the device compiler is unconfirmed. Half/float rules are not checked by the GLSL translation. If the device rejects the program, the log shows `WaEnhancerX/LensV2 corrected lens rejected` and surfaces fall back to the legacy lens.
- GPU cost of the two-pass graph and of Gaussian blur per surface is unmeasured. With filtering on, each live surface runs two lens passes plus a blur.
- Whether `RenderEffect` snapshots runtime-shader uniforms (the reason `LensEffect` rebuilds the effect wrapper after each uniform write) is inferred from Skia's copy-on-write uniforms, not observed. The legacy `updateActive` path relies on the opposite.
- HWUI rasterisation resolution of the 1:1 recording, and the visual result of every group.

**Unfinished / limitations.**
- Protection estimates luminance from the filtered mean. A small bright feature under a glyph is attenuated, not measured by percentile.
- The sharp pass near the rim applies no protection, by design: its weight is 1−β, and the body is β = 1.
- The bar's adaptive colour still comes from `BackdropSampler`, a 24×8 CPU read of the band above the bar, as before. Only its smoothing is new.
- There is no telemetry schema (report §13.1) beyond the log lines above.
- Home chat list under the header (WaThemer `GlassToolbars.kt`/`GlassSearch.kt`) is not started; it is still the next separate PR.

**Device A/B order.** Use the same chat, wallpaper and the calibration image each time.
1. Original vs master on with only Geometry; Jacobian view, then grid view.
2. Add Filtering.
3. Add Adaptive.
4. Add Colour.
5. Add Temporal, with `gfxinfo framestats` before/after.
6. Clear profile.

Collect `[LiquidGlass/App]`, `WaEnhancerX/LiveGlass` and `WaEnhancerX/LensV2` logs, real PNG screenshots, and the module SHA and WhatsApp version.

### Review round on PR #73 (user's independent review, 2026-10-08)

The user reviewed `65e6a09` and found it not mergeable yet. Each finding was checked against the code; all were confirmed except #12. Fixes are on the same branch:

| # | Finding | Fix | Regression test |
|---|---|---|---|
| 1 | Two passes composited `SRC_OVER`, each with coverage: alpha 0.7125 instead of 0.5 at γ = 0.5, β = 0.15 | Each pass carries its own share including coverage (soft γβ, sharp γ(1−β)) and the graph adds them (`BlendMode.PLUS`). The fallback returns are weighted too. | `compositionAppliesCoverageOnce`, `effectGraphAddsThePasses` |
| 2 | Geometry off combined the folding warp with the other corrections | Stable geometry is now an invariant of the corrected renderer (no switch, pref key removed). The legacy warp is only the `LEGACY_WARP` diagnostic view, labelled as folding. | `everyCombinationRespectsItsDependencies`, `legacyWarpIsOnlyADiagnosticView` |
| 3, 9 | Protection only in the soft pass, before lighting, partly in encoded RGB | Protection runs last, after lighting, in linear light whatever the colour group, in both passes. Composite luminance is the linear (1−β, β) mix, so it holds whenever both passes do. Cap raised to 0.85 (white over white needs 0.82). | `perPassProtectionHoldsAfterComposition`, `protectionCoverageByForeground` |
| 4 | `paintExact` culled siblings against the unpadded rect; the addendum adds that siblings were drawn by index, not Z | Culling uses the rect padded by the blur margin (`Painter` now receives the padding). Eligible siblings are sorted by (Z, index). Custom `getChildDrawingOrder` is not visible and falls back to that order. | `marginOnlySiblingsAreRecorded`, `siblingsAreOrderedByZThenIndex` |
| 5 | Budget counted visible area; panes were never refused | `LiveBudget`: one ledger per window in pixel-passes, `(w+2p)(h+2p)×passes` (3 with filtering), capacity 3 × window area. Panes are admitted in their pre-draw and refused past capacity; drawables get the rest. | `costCountsMarginAndPasses`, `panesAreAdmittedAgainstCapacity` |
| 6 | The bar might keep its old effect after a toggle | `GlassOptics.revision()`. `GlassSurface`'s pre-draw compares it and posts `refresh()`. Panes and drawables key on the optics anyway. | `publishReportsChangesOnce` (revision) |
| 7 | Effect key used a partial hash, which ignored `innerShadow` and others | Rebuild decided by full `GlassSpec.equals` (`LensEffect.sameMaterial`). Identity with the temporal group off. | `everyMaterialFieldTakesPartInEquality` (each field perturbed by reflection) |
| 8 | Docs claimed no timed invalidation; per-frame allocations | Docs corrected: one trailing invalidation at rest, no heartbeat. `Session.onPreDraw` reuses its lists, `Rect` and primitive sort keys. Morph still rebuilds the `RenderEffect` wrapper per animation frame (unmeasured). | — |
| 10 | Optical vs visual corner radius | Not changed. The sweep includes 24×24 and 56×56 surfaces at radius 0 and 4. Whether the rounder optical corner is visible is a device check. | sweep |
| 11 | Jacobian margin 0.0006 | Cap lowered from 0.35 to 0.33 of the bevel. Measured min σ = 0.3347 (was 0.3006). Default 0.28 × selected-tab gain 1.18 reaches it exactly. | `LensJacobianTest` |
| 12 | Codex scroll comment | Kept as answered on the thread. Pixel comparison with a scrolled `ScrollView` is a device test. | — |
| 13 | Global `broken` flag | Compilation failure is permanent; any other failure is retried and becomes permanent after 3. Native RenderThread failures are not catchable and are documented as such. Legacy-equivalence wording corrected (same logic, shared code paths). | — |

Contrast reach, by foreground, within the 0.85 cap (JVM arithmetic, not pixels):
- White content (dark theme) and black content (light theme) reach 4.5:1 over any backdrop.
- The dark-theme hint `#8696A0` falls to about 1.5:1 where the glass is at the white-content limit. WhatsApp's own opaque bar gives it about 4.6:1. Protecting the hint would need near-opaque glass, so it is recorded, not guaranteed.

**Validation.** 387 JVM tests, 0 failures. `tools/agsl_check.py` passes both shaders. `assembleWhatsappDebug` succeeded. Still no device run: first check that the V2 shader compiles on the device and that every surface captures the correct texture without displacement, then calibrate.

## Device feedback after PR #73: flicker, double search rim — 2026-10-08

PR #73 merged as `b471a25`. Branch `claude/new-session-l41wpa` restarted from that master.

**User report (S25 Ultra, all improvements and Clear profile on).**
- The glass switches between live and fallback on every page change, tap and scroll. It never settles.
- The look is "meia boca" (mediocre).
- The home header and search are static pills with nothing passing behind them.
- The Element Inspector records nothing.
- The first report (no change at all) was taken with the corrected renderer still off.

**Cause of the flicker (code reading; not confirmed by a log).** #73's `LiveBudget` charged `(w+2p)(h+2p)×3` per surface against 3 × window area, far less room than the old visible-area budget: an image bubble costs ~1.7M of ~7.6M at FHD+. The session also re-admitted every surface top to bottom on each capture, so any layout change moved the cut-off. Surfaces near it alternated between the live glass and the 58% fallback.

**Fix.**
- Admission is sticky (`admitDrawable`): a live surface keeps its slot while visible, and only new surfaces are refused. Past 1.25 × capacity (a growing pane), only the newest admission is evicted.
- Slots are released when a surface leaves the screen or its binding is restored (weak keys as a backstop).
- Capacity raised to 4 × window area.
- Tests: `LiveBudgetStickyTest`.

**Double rim on the home search field.** `my_search_bar` contains `search_bar`, and both map to SEARCH, so two glass pills were nested. `Session.bind` now keeps one pane per surface, and the innermost view wins.

**Home list under the header/search: not implemented, and design input needed.** WaThemer (`d39b293`, `GlassCards.syncListCard`/`syncListExtension`) does not scroll home rows behind its header either. It puts the list in a glass card below the header and clips the rows to that card. Making rows pass behind the home chrome is new work that needs the home view hierarchy. The Inspector arms only when WhatsApp starts after it is enabled (`InspectorFeature.doHook`), so the likely fix for "nothing happens" is: enable it, then restart WhatsApp (the module's own "Restart WhatsApp" menu entry), then tap.

**Assessment of the screenshots (device, no measurement).**
- Clear profile on: the conversation header carries almost no tint and a light blur, so message text stays readable through it. That is what the profile does, and it looks more like no glass than iOS. Compare with Clear off.
- Home header and search: with nothing behind them, any material reads as a flat dark capsule.
- The floating bar and popup menus look as intended.

**Validation.**
- 390 JVM tests, 0 failures.
- `assembleWhatsappDebug` OK.
- `agsl_check` OK.
- No device run.


## Consolidated report correction — 2026-10-08

Base: `master@cd198492fe23feae3f4fa670ea915d6a1a6e7662`, incorporating #73/#74. Working branch: `fix/glass-session-recovery`. The user supplied the consolidated technical report including its final navigation-trace addendum and instructed execution. No new log collection was requested. No related open glass PR was found in the latest PR inventory.

Implemented:
- `ENDED` remains stop-compatible for existing features; a new `DESTROYED` callback disposes the app-glass session and removes the Activity registry entry. Stop suspends capture/discovery callbacks and observers, retains bindings/layout, and discards captured pixels. Resume revalidates/recaptures in the same session; destroy/detach restores native ownership and cleans up. Deferred discovery collected during suspension is reconciled on return.
- Window-local pane material resolution replaces global foreground/last-material borrowing. Source, underlay, size, radius, material, readiness and visibility changes invalidate recordings. No old-frame image cache is used across chats or resumed visibility epochs.
- Three bounded capture attempts per epoch replace permanent `liveFailed`. Retries occur after 16/64 ms; exhausted transient failures await relevant events. Capability/linkage failures stay disabled. Incomplete recording/effect installation cannot publish live content.
- Header band becomes plain wallpaper continuity with no optics/budget; capsule prefers the resolved list subtree and retains acyclicity guards. Underlays are guarded as well. Composer terminates before the native action disc with a 2 dp minimum gap, in LTR/RTL, without changing touch targets or native foreground controls.
- Battery Saver no longer disables intra-window optics. Temporary capture fallback is explicitly achromatic; V2/legacy shader programs and optics defaults are unchanged.
- Transition/presentation/budget logs (`WaEnhancerX/GlassState`) include timestamps, PID, Activity/root/surface/source identities, reason, optics/material keys, epoch/capture generations, retry count, node/content/capability status, budget status, power-save status and effect rebuild count. No frame-by-frame successful-capture logging. Source dirty flags trigger capture on an already requested frame; identical underlay assignments no longer invalidate panes.

Validation:
- 107 focused JVM tests passed in 12 classes, including 13 new recovery/geometry/neutral-fallback cases. The local harness uses compiled JUnit source and minimal Android class placeholders only for loading graphics-dependent helper classes; these are CPU policy/arithmetic/source checks, not rendered pixels or Android lifecycle instrumentation.
- Partial Java 17/API type check passed for the changed glass pipeline, conversation/session adapters, configuration dependencies, and actual lifecycle callback/registry classes against cached Android API 36 and DexKit. Unavailable app/framework dependencies use signature stubs; the WppCore enum is extracted from the actual source for the lifecycle check. This is not a full app compilation.
- Full Gradle unit-test/APK command attempted; distribution download blocked (`Network is unreachable`, then proxy `Connection refused`). This environment has JDK 17, not the project's required JDK 21. No APK was produced. AGSL programs unchanged; no new GPU acceptance claim.
- `git diff --check` clean. Workflows remain manual-only and none was dispatched.

Acceptance and limits: [docs/GLASS_RECOVERY_ACCEPTANCE.md](docs/GLASS_RECOVERY_ACCEPTANCE.md). A neutral frame is permitted during a genuine unavailable-source/capture failure; persistent fallback after a successful same-root resume is a defect. No retained stale-image workaround, complete source ROI damage tracking, native backdrop experiment, SurfaceFlinger work, or measured energy reduction is claimed. Native geometry, same-process navigation, keyboard/recording transitions, visibility-epoch cleanup, screenshot recovery, and Battery Saver optics still require device verification. Build/test the branch with JDK 21 and a configured SDK before merging. Never merge or dispatch Actions without user instruction.

Publication: the user explicitly approved publication to `igorcv88/WaEnhancerXCommunity` on 2026-10-08. Branch `fix/glass-session-recovery` is published as ready-for-review PR #75: https://github.com/igorcv88/WaEnhancerXCommunity/pull/75. Implementation commit: `4d2fb1320a61df3ca88f14b07dda16fe9e0db732`; its tree exactly matches the locally tested tree `d75bb08e510d2ca385b3e6839db199c3c8838bd6`. Publication used the authenticated GitHub connection because local Git lacks write credentials. No merge or workflow dispatch occurred. The publication approval blocker is resolved; the remaining limits are the full APK build and physical acceptance checks listed above.

## PR #75 independent review corrections — 2026-10-08

Branch/PR: `fix/glass-session-recovery`, https://github.com/igorcv88/WaEnhancerXCommunity/pull/75, correcting reviewed HEAD `da95e7ae03552141de6137110a6d876e7e80c016`. The user explicitly requested all independent-review adjustments plus the GitHub review comments. The two inline Codex findings (discussion IDs `4222748738` and `4222748743`, reviewed implementation `4d2fb13`) match the capture-loop and same-class Activity registry regressions. This entry supersedes the earlier three-attempt exhaustion policy and the previous build-environment blocker.

Changes:
- `RecordingState` distinguishes `UNINITIALIZED`, `RECORDED`, `DROPPED`, `INTENTIONALLY_RELEASED`, `BUDGET_REFUSED` and `TEMPORARILY_UNAVAILABLE`. Only an eligible, visible unexpected drop requests immediate recovery. Missing pixels alone do not force redraw. Pane/drawable budget refusals and intentional releases cannot keep another admitted surface recapturing at rest; hidden panes release their ledger slot and retry callbacks. Static-material policy does not trigger transient retries.
- `SurfaceRecovery` permits autonomous transient recovery: 16/64 ms fast retries, then `BACKOFF` at 1/2/4/5 seconds, capped at 5 seconds. Permanent capability/linkage failure alone disables recovery. Due retries bypass capture throttling without creating immediate damage-driven redraws; legacy scheduling retains its normal heartbeat. A session's earlier callback preserves other surfaces' later retry deadlines. Stop/destroy cancel owned callbacks; no pixels survive a visibility/source epoch.
- `WaCallback` marks the destroyed instance without publishing it into the global class-name association, dispatches `DESTROYED` for that identity, then removes only that instance. A newer same-class resumed Activity and `mCurrentActivity` remain intact. Generic registry `DESTROYED` updates have the same protection.
- Header source is a safe message-list host, never an ancestral coordinator fallback. Conversation panes require `CAPTURE_LIVE_CONTENT`; `CAPTURE_WALLPAPER_ONLY` / `SOURCE_UNAVAILABLE` cannot complete their recovery. The header re-resolves a late safe source on permitted/backoff attempts, so it can recover without another geometry/lifecycle event. Existing source/underlay recursion guards stay active.
- Temporary fallback uses achromatic 18–32% tint, preserving shape, stroke and content colour; permanent renderer loss keeps the existing 58% minimum opacity. These provisional temporary tint bounds still require physical text/icon legibility calibration. V2/legacy shader programs and optical profile defaults are unchanged.
- Resumed window epochs separately log per-surface first presentation, first complete capture, first live presentation and fallback-frame count. Root pre-draw tokens deduplicate draws; nested capture draws are excluded. These timings describe app draw submissions, not confirmed SurfaceFlinger presentation. No successful-capture log stream is emitted every frame.
- Plain `WallpaperUnderlay` architecture is retained. Acceptance instructions explicitly compare the former optical band against wallpaper continuity in static and controlled-scroll scenes; no measured GPU or battery percentage is asserted.

Validation:
- 127 focused JVM regressions passed in 16 classes, including the actual registry/destruction callback with dependency signature substitutes. This includes 20 additional cases relative to the previous 107-test report.
- Full Gradle module test task with JDK 21.0.8 passed: **424 tests, 57 suites, zero failures/errors/skips**, using the real project dependencies and AGP's mockable Android test runtime. New lifecycle tests allocate identity-only Activities through runtime reflection rather than executing Android stub constructors; no device lifecycle/graphics behavior is simulated by those objects.
- The full production sources and all unit-test sources compiled with JDK 21 and JVM 17 target. The build environment now has Gradle 8.14.5, Android SDK 36 and Build-Tools 35/36; public distribution/dependency access uses the environment's proxy and existing system CA trust store. SDK downloads were checked against Google's repository checksums. No source/dependency substitution or project build-setting change was needed for the full Gradle run.
- Full `:app:testWhatsappDebugUnitTest :app:assembleWhatsappDebug --no-daemon` completed successfully. APK: `com.waenhancer.community`, version `1.8.0-alpha1` / code `18001`, arm64-v8a and armeabi-v7a, 15,750,083 bytes. APK v2 signature verification, ZIP CRC and 16 KB ZIP-alignment checks passed. SHA-256: `e94975b7b6482a9ee644bcc06d562c02967ca1c09e935e4155c34f50d782eb61`. This is a debug-signed APK (certificate SHA-256 `3ca8c723404e377a652d3f5f1c9c0c936fb2865f9702fbad6593b7aeff0d56a5`), not a release-key update for an installed release. No install or device run occurred. DexKit debug symbols could not be stripped without an NDK, so Gradle packaged that prebuilt library unchanged; the APK build still succeeded.
- Partial changed-pipeline/API checks also passed; `git diff --check` is clean. Shader source comparison against `da95e7a` is unchanged. No workflow dispatch or merge.

Remaining acceptance: install the appropriate signed test build on the S25 Ultra and run the focused navigation, keyboard/recording, Battery Saver, dropped-recording, late-source and mixed-budget scenarios in [docs/GLASS_RECOVERY_ACCEPTANCE.md](docs/GLASS_RECOVERY_ACCEPTANCE.md). Measure fallback frames and physical GPU/frame time rather than infer them from logical pass counts. Do not expand the architecture without new device evidence.

## Conversation blank with Headers on (post-#75) — 2026-10-08

Branch: `ccr-0fefe1d4-wo0f7v` (ready-for-review PR #76), based on `master@8f11ac5` (PR #75 merged). User device report with screenshots: flicker is gone, but with Liquid Glass *Headers* (TOOLBARS) on, the conversation shows only the header capsule over an empty dark screen (no messages, no composer); the user reports the same "conversations don't load" on home. Headers off: normal and near-correct.

Root cause (code reading, high confidence; no device log): #75 replaced the header band — previously a `GlassPane`, i.e. a childless `FrameLayout` — with `WallpaperUnderlay extends View`, added to `search_fragment_and_toolbar_holder` as MATCH_PARENT. A wrap-content `FrameLayout` measures children under AT_MOST and includes MATCH_PARENT children in its own size. `View.onMeasure` returns the full AT_MOST offer (a childless `FrameLayout` returns 0), so the holder grew to the whole remaining window. With `translationZ = 1` it covered the coordinator, and `syncListPadding` set the list's top padding to that height, pushing every message off-screen. Any screen whose holder `ConversationGlassPanes.sync` picks up (it requires `coordinator`, not the footer) is affected, which matches the home report.

Fix: `WallpaperUnderlay.onMeasure` takes size only under EXACTLY, otherwise 0, like the old band. The holder's second pass measures its MATCH_PARENT children exactly to its final size, so the band still fills the header. Test: `WallpaperUnderlayMeasureTest`.

Validation: `./gradlew :app:testWhatsappDebugUnitTest :app:assembleWhatsappDebug` with JDK 21 and Android SDK 36 installed in-session: 425 tests, 58 suites, 0 failures; debug APK built. `git diff --check` clean. No device run; no workflow dispatch.

Device evidence (user logcat via Termux, 2026-10-08 18:07, build without this fix): `requestLayout() ... MeasuringFrameLayout{... 0,0-1440,3160 #app:id/search_fragment_and_toolbar_holder}` — the header holder measured 3160 px, the full window, while the capsule pane sat at 18,0-1422,174. This confirms the root cause. The conversation capsule pane logged `captureContent=SOURCE_UNAVAILABLE` / `required-source-unavailable` with `sourceId=none` throughout: `listHost()` only accepts children with height > 0, and the squeezed list host had none. The fix should resolve both. No crash, no `WaEnhancerX/GlassPane` warning.

Next: install over the current build, enable Headers, open a chat and the home screen; confirm the list renders, the first message rests below the capsule and the band shows the wallpaper. If home still shows no rows, collect `[LiquidGlass/App]` / `WaEnhancerX/GlassState` logs; the home holder is then a separate path.

## Home header and search diagnostics — 2026-10-08

Branch: `ccr-0fefe1d4-wo0f7v`, restarted from `master@5335d80` (PR #76 merged). User device report after #76: the conversation screen and the floating bar are correct and stable, including in Power Saving. Remaining: (1) the home header capsule shows nothing behind it and looks poor; (2) the SEARCH surface appears to apply only on the Groups tab.

User decision: on home, rows should scroll behind the header (the conversation model), not WaThemer's card-below-header.

Why this PR does not move the home layout yet: #75 shows that a blind layout change can blank a screen. WaThemer (`d39b293`, `GlassHook.kt`/`GlassToolbars.kt`/`GlassCards.extendList`) shows that its home layout has `header` and `pager_holder` as siblings, the chat list is `android:id/list` inside a `ConversationsContainer`, and `my_search_bar` is sometimes seated inside the list as a row and sometimes beside it. That last point is a likely explanation for the per-tab SEARCH difference, but none of it is verified on 2.26.33.76. The `GlassState` log from the device shows one live SEARCH drawable at 1440x144 on home, plus a second drawable (`3d1b788`) stuck in fallback with `budgetStatus=unassigned`; neither line names the view.

Changes (diagnostics only, no layout or rendering change):
- `AppLiquidGlass.bind` logs `BOUND reason=surface-bind role=… name=<resource> size=WxH path=<named ancestors>`, and logs `UNBOUND reason=inner-surface-wins` when the innermost-wins rule drops an outer container.
- `HomeTreeProbe` (`WaEnhancerX/HomeTree`, info level): on the home window (has `pager_holder`, `conversations_coordinator_layout` or `header`) with TOOLBARS on, dumps class, id, bounds, padding, layout params/margins, background, Z and clipToPadding, at most 400 lines per dump and at most 4 dumps per window (a new dump when a tab first adds a list). Read-only.

Validation: `:app:testWhatsappDebugUnitTest` 425 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded; `git diff --check` clean. No device run.

Next: user installs this build and, with Headers + Search on, opens home, switches Chats → Groups → Communities → Calls, then runs `su -c 'logcat -d -v time -s WaEnhancerX/HomeTree:V WaEnhancerX/GlassState:V > /sdcard/Download/home.txt'`. From that: (a) explain the SEARCH per-tab difference from the `BOUND`/`UNBOUND` lines; (b) implement the home float (pull the pager under the header, pad each page's list with clipToPadding=false, keep non-scrolling page content below the header, clear the header fill, record/restore everything, revert if the pager collapses).

## Home rows behind the header; search pill; FAB bind loop — 2026-10-09

Branch: `ccr-0fefe1d4-wo0f7v`, restarted from `master@2aaf484` (PR #77 merged). Evidence: the user's `home.txt` (HomeTree dump + GlassState, 2.26.33.76, S25 Ultra, 1440x2992 content).

Observed layout: `content` (FrameLayout) holds `pager_holder` (0..2992) and `header` (0..168, z=12) as siblings, so the pager already runs under the header. Each chats page is `ConversationsContainer` (vertical LinearLayout): `my_search_bar` (full-width FrameLayout, topMargin 180 = header clearance, no background) holding `search_bar_inner_layout` (the visible pill, GradientDrawable, 36 px side margins), then `WDSList` (`android:list`) at top 348. WaEnhancer's separate Groups page has the same container. Calls already pads its list (paddingTop 168, clipToPadding=false). The header fill is `toolbar_container`'s ColorDrawable; `toolbar` (WDSToolbar) carries our TOOLBARS glass.

Findings and changes:
- **Search "only on Groups"**: both pages' `my_search_bar` were bound and LIVE, but `my_search_bar` is the invisible full-width row, so the glass capsule spanned the screen edges behind the native pill (visible as a rim on one tab, nearly invisible on the other). `search_bar_inner_layout` added to SEARCH; innermost wins, so the pill itself now carries the glass on every chats page.
- **FAB bind loop**: `fab_second` was bound 288 times in seconds. Material's FAB ignores `setBackground`, so each scan saw a "native rebind", restored and rebound, and each bind nulled the button's tint. `bind()` now detects a view that ignores the background, restores its tint, logs `REFUSED reason=background-ignored`, and never retries it in that window.
- **Home rows behind the chrome** (user decision: conversation model): new `HomeGlassChrome`, run on each global layout with TOOLBARS on. Per chats page it pulls the list up to the container top and hands the distance back as top padding (clipToPadding=false), recomputed from `top + shift` each layout (WaThemer `extendList`); raises `my_search_bar` to Z=1 so it draws and takes touches above the list; clears `toolbar_container`'s fill. All recorded and restored when TOOLBARS is off. Guards: header/pager must be siblings with the header over the pager top and at most a third of its height; the container must be a vertical LinearLayout; otherwise the page is left native and logged once.

Validation: `:app:testWhatsappDebugUnitTest` 425 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded. No device run.

Device checks: home Chats and Groups — first chat rests below the search pill as before; scrolling moves rows behind the pill and the header capsule with live refraction; search pill tappable; pull-down, archived row and filters still work; toggling Headers off restores the native layout without restart. Check the FAB keeps WhatsApp's green and the log shows one `REFUSED` line instead of a bind storm. Not handled: Communities/Updates tabs (not in the dump), the header capsule's shape/look itself.

## Home regressions after #78 — 2026-10-09

Branch: `ccr-0fefe1d4-wo0f7v`, restarted from `master@0a08f48` (PR #78 merged). User device report with a screen recording and `home2.txt`: home is sluggish ("todo travado"); chat rows stick to the top as if pulled by a magnet, once settling after a wait and then breaking again after opening and leaving a chat; the header capsule alternates between live glass and the semi-transparent fallback.

Evidence and causes:
- **List oscillation.** The HomeTree dump caught `WDSList ltrb=0,348 margin=-348 pad=348`: the margin was already applied but the list not yet relaid out. `HomeGlassChrome` derived the rest position from `getTop() + shift`; any `scan()` between the mutation and the next layout (discovery runs on `post`) read the stale top and doubled the shift, and the next layout halved it again: a relayout every pass, rows jumping, and `keepAtTop` (scrollBy -1e6) firing each time the list was at the top — the "magnet". Fix: the rest position is computed from the container's padding and the measured heights and margins of the siblings above the list; nothing runs while a layout is pending; the top pin fires only on the first extension; a padding reset by WhatsApp re-bases instead of compounding (logged once).
- **Header fallback flashes.** The home toolbar was re-bound 16 times (each `BOUND` → `DEGRADED` → `LIVE`): WhatsApp replaces WDSToolbar's background on scroll/tab changes, and the scan treated each as a native rebind, building a new drawable that starts without a recording. Fix: when the native background under a bound view is replaced, the existing glass (and its live recording) is reinstalled and the new drawable becomes its mask/restore original (`GlassMaterialDrawable.replaceOriginal`). Logged once as `kept-<SURFACE>`.
- **Diagnostic cost.** `HomeTreeProbe` walked the whole tree on every global layout while the list count stayed below its next dump. Removed; its findings are recorded above.

Validation: `:app:testWhatsappDebugUnitTest` 425 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded. No device run; no frame-time measurement. Remaining: the live glass on the header and the search pill each records the pager subtree every scrolling frame; if scrolling is still heavy after these fixes, measure (`adb shell dumpsys gfxinfo com.whatsapp` / `su -c dumpsys gfxinfo com.whatsapp`) before changing the capture model.

## Root-cause review of the glass flashes; first-capture fix; performance baseline — 2026-10-09

Branch: `ccr-0fefe1d4-wo0f7v`, from `master` after PR #79. The user confirms home is much better, but asks whether the fixes treat causes or symptoms: the search field (and likely menus) still flash to the fallback, and scrolling feels like 60–80 Hz rather than 120 Hz.

Why only some surfaces flashed: there are two pipelines. The conversation header/composer are `GlassPane` children and the floating bar is `GlassSurface`: views the module owns, captured in their own pre-draw at their own size; WhatsApp never touches them. Home header, search, FAB, quotes, cards and panels are `GlassMaterialDrawable` backgrounds installed on WhatsApp's views. That path had two structural defects:
1. Any native background swap discarded the glass and built a new one (fixed in #79 by keeping the glass; not a mask: the rebuild was pure churn).
2. **Every new drawable failed its first capture.** A background gets its bounds only when the view first draws it, after the pre-draw capture pass, so `captureBehind` saw empty bounds and returned false: the first frame always showed the fallback. Device logs: 24 of 27 binds in `home2.txt` and 73 of 307 in `home.txt` logged `REVALIDATING->DEGRADED reason=capture-not-ready` straight after `BOUND`. This is what flashes on every new menu, tab page and search pill. Fixed here: `captureBehind` takes the view's size when the bounds are still empty (the view's own draw sets the same bounds).

Performance baseline (user `gfx.txt`, home scrolling, this build's predecessor): 1548 frames, median frame 19 ms, p90 24 ms, p99 65 ms; **GPU median 9 ms, p90 11 ms**. A 120 Hz frame has 8.3 ms, so the GPU alone exceeds the budget; the user's 60–80 Hz impression matches. Not yet attributed per surface. Likely costs, in order to measure: each live drawable re-records the content behind it and runs the blur/lens `RenderEffect` at full resolution every scrolling frame (LG-02: the "quarter-size" recording is a display list, so nothing is actually downsampled); home has several live surfaces at once (header, search pill, floating bar, FAB, filters). Candidate fixes, each to be measured on the device before/after with `dumpsys gfxinfo`: a real low-resolution capture (render the backdrop into a scaled layer before blurring); one shared backdrop per window instead of one per surface; and moving home header/search to the pane model the conversation screen uses, so both screens share one pipeline.

Validation: `:app:testWhatsappDebugUnitTest` 425 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded. No device run.

## Search-only rows; idle frame rate — 2026-10-09

Device report (user, after #80): with only Search on, nothing scrolls behind the search pill or the header; with only Headers on, rows show around the search row but not behind the header capsule; with both on, both work. The floating bar is independent and unaffected.

- Search only: `HomeGlassChrome` ran only when TOOLBARS was on, so with Search alone the list was never extended. Fixed: the list extension runs when Headers or Search is on; the header fill is cleared only with Headers and restored when Headers is off while Search stays on.
- Headers only, header capsule shows no rows: cause not established. In code, the header capture (`BehindRecorder.paintExact`) draws `pager_holder` as a sibling drawn before `header` regardless of the Search switch. Needs a `GlassState` log and a screenshot with Headers only.
- Idle measurement (`idle_header.txt`, Headers only, untouched home, includes switching back to WhatsApp during the run): 154 frames in 10.1 s (~15 fps), frame p50 8 ms, GPU p50 3 ms. A glass-off idle baseline (`idle_off.txt`) was not supplied, so the share caused by glass is not attributed yet.

Validation: `:app:testWhatsappDebugUnitTest` 425 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded. No device run.

## Headers-only evidence; idle baseline — 2026-10-09 (PR #81, second commit)

Device evidence (user, build before #81): screenshot with Headers only; `header_only.txt` arrived empty (the logcat capture produced nothing); `idle_off.txt`.

- Screenshot, read from pixels: the native search pill is translucent, about 9.5 % white over the app background ((34,38,43) over (10,16,20)). Rows showing through it means the list extension and the Z raise work with Headers only. The header capsule interior is (10,17,21), the app background, and the scrolled row is cut flat at the header's bottom edge. So with Headers only, something opaque in the app-background colour sits between the rows and the toolbar glass. The prime suspect is the `toolbar_container` fill (or our transparent replacement recoloured in place) set by WhatsApp's lift state on scroll without a layout. `HomeGlassChrome.sync` runs only on global layout, so it never sees that change. Not proven.
- Change: `HomeGlassChrome.frame(root)` runs from the window pre-draw before captures. With Headers on, it re-clears a natively replaced fill and resets a recoloured replacement. It logs `state=HOME_CHROME reason=header-chain` whenever the header chain changes, covering the header/fill backgrounds, header Z/alpha, the action taken, and both switches. The pre-draw cost is two cached weak references and three getters; logging happens only on change.
- Idle baseline, glass off (`idle_off.txt`): 526 frames in about 10.1 s (~52 fps), frame p50 11 ms, p90 14 ms, GPU p50 3 ms, 70 % deadline missed. WhatsApp redraws on its own at rest (a "typing…" row was on screen). Idle frames are therefore not caused by the glass, so stopping recaptures at rest is dropped as an optimization. The optimization order is now: (B) one shared backdrop recording per window for the home header and search; (C) real low-resolution blur. Measure each with `dumpsys gfxinfo` before and after.

Validation: `:app:testWhatsappDebugUnitTest` 425 tests, 0 failures; `:app:assembleWhatsappDebug` succeeded. No device run.

Next: the user installs this head with Headers only, scrolls the home list, and sends `logcat -d -v time -s WaEnhancerX/GlassState:V` (captured without `logcat -c` immediately before it) plus a screenshot. If rows now show behind the header and `action=fill-*` lines appear, the cause is confirmed. If not, the `HOME_CHROME` signature shows which header-chain background is opaque.

## Receipts: delivery cancelled under Hide Read; reply release blocked by lookup — 2026-10-09

Branch `ccr-9c2dae1b-1qb2s6`, based on `master@b079ae2`; ready-for-review PR #82 (not merged). User report (screenshots, WhatsApp 2.26.33.76): Hide Blue Ticks on (forced and greyed by Send Blue Ticks upon Reply), Hide Blue Tick in Groups on, **Hide Delivered off**. Replying does not send blue ticks; only the manual "Send blue tick" menu does. Incoming messages appear to stay on one tick for the sender (the user cannot confirm delivered state from their side).

Causes (code reading, confirmed against upstream `Dev4Mod/WaEnhancer@91ba9fc8`; no device log):

1. **Delivery cancelled.** `HideSeen.hookEnforceHiding` hooks `ReadReceipts/sendReceiptForIncomingMessage`, the host method that sends the receipt of every incoming message, and set the result to null when Hide Read *or* Hide Delivered was on (`ReceiptPolicy.suppressRead`). With Hide Read on, no delivery receipt left: one tick. Upstream gates this method on Hide Delivered only. Manual release appeared to fix both because a read receipt implies delivery. The old `hiddenReadDoesNotHideDelivery` test asserted the buggy result.
2. **Reply release blocked.** Since #66, `SeenTick.hookOnSendMessages` returned before releasing anything whenever the outgoing-message lookup failed (missing `id`, key built only from the LID form, lookup miss, or any exception). The chat release therefore depended on the status-quote identity check. The manual path calls the same `sendBlueTick` without that lookup, which matches "manual works, reply doesn't". Which lookup step fails on the device is not proven.

Changes:

- `ReceiptPolicy.suppressIncomingReceipt(hideDelivered, viewed)` replaces `suppressRead`; the direct guard runs only for effective Hide Delivered (custom privacy/ghost included). Hide Read stays enforced by the SendReadReceiptJob hook and the protocol rewrite (`read` → delivery).
- `StatusReplyRouting.route(...)`: status broadcast → nothing; resolved outgoing quoting a status → that status only if it matches, else nothing; anything else (including an unresolved outgoing message) → chat release. Trade-off: if the lookup fails for a status reply, that contact's pending chat receipts are released (never the status). Status receipts still require a resolved quote.
- `findOutgoing` tries the LID and then the PN form of the destination key.
- `WaEnhancerX/Receipts` info logs: one `reply release route=… lookup=… jid=…` line per outgoing job run and one `chat release pending=N rows=M jid=…` line per chat release. Address form only (`lid+pn`, `group`), no numbers or IDs. `getHideSeenMessages` returning null no longer throws.

Validation: 24 JUnit tests (ReceiptPolicy, ReceiptRelease, StatusReplyRouting) compiled with javac and passed under JUnit 4.13.2. `git diff --check` passed. `SeenTick`/`HideSeen` were **not compiled** here: this container has no Android SDK and the wrapper's Gradle 8.14.5 is not cached. No APK, no device run, no workflow dispatched.

Next (device): install this head with the user's current settings. (1) Without opening the chat, have the contact send a message: expect two gray ticks on the sender. (2) Open the chat: still gray. (3) Reply normally (and once with a quote): expect blue on the sender without the manual menu. Capture `logcat -d -v time -s WaEnhancerX/Receipts:V`. If `route=CHAT` and `pending=0 rows=0`, the hidden rows are keyed differently (check `jid=lid` without `+pn`: LID→PN mapping missing). If no `reply release` line appears, `SendE2EMessageJob/onRun` is not the hooked path on this build. Also check a status reply releases only that status.

## Reply release still silent after #82 — 2026-10-09

PR #82 merged as `b718380`. Branch `ccr-9c2dae1b-1qb2s6` restarted from that master; ready-for-review PR #83 (not merged). Device result on #82 (user screenshot, same settings): **delivered now works** (sender sees two gray ticks). Replies (normal and quoted) still do not turn the sender's ticks blue, and the module's own indicator on incoming bubbles stays red. Red means a hidden-read row exists with `viewed=false`. A release through `sendBlueTick` would flip it green, so the reply path never reaches the release with matching rows. No logcat was supplied.

The failure predates #65/#66. The pre-#65 code had no outgoing lookup and the user reported the same symptom, so the lookup removed in #82 was not the only cause. The remaining candidates cannot be told apart by reading the code:

- (a) The method found by the log string `SendE2EMessageJob/onRun` is declared on a helper/lambda class, so `messageSendClass.isInstance(thisObject)` returned false on every send and the hook exited silently.
- (b) The job's `jid` resolves to a LID without a PN mapping, so the `jid=?` query (rows are keyed by PN) found nothing.
- (c) The hooked method is not on this build's send path at all.

Changes:

- At install, the hook logs the declaring class/method and whether it is declared on the job class (`declaredOnJob`).
- `findSendJob` takes the job from `thisObject`, an argument, or an instance field of the hooked object (covers a).
- `chatReleaseJid` uses the job JID when it has a PN form, then the outgoing message's own key (the form the bubble indicator reads), then the open conversation when it is the destination (covers b).
- Every skip and failure logs under `WaEnhancerX/Receipts`; hook exceptions are caught.

Validation: `git diff --check` passed. Not compiled (no Android SDK in this container). No device run.

Next: the user installs the head, force-stops and reopens WhatsApp, receives a message, replies, and sends `logcat -d -v time -s WaEnhancerX/Receipts:V` captured after the reply (no `logcat -c` after WhatsApp starts, so the install line is kept). Read it as:
- No `send hook on` line: the feature did not install.
- `declaredOnJob=false` plus `skipped: no send job`: case (a) needs another way to find the job.
- No line at all on reply: case (c); find another send hook.
- `pending=0 rows=0`: key mismatch; compare with the bubble indicator's key.
- `pending>0` but the sender still sees no blue: the read job is built or queued wrongly.

Also ask whether the manual "Send blue tick" still turns the dot green on this build.

## PR #102 voice recording and reply contrast follow-up — 2026-10-30

Branch `feat/glass-bubble-scope-and-header-split-20261030`, existing ready-for-review PR #102; keep its unrelated bubble/header/optical changes intact and do not merge or dispatch Actions.

User evidence: `86082.mp4` (2.14 seconds) captures the microphone action transition: the existing glass turns into a roughly screen-sized lensed circle before the native opaque black voice-recording panel appears. `86089.png` shows a quoted reply inside the blue-glass composer with low-contrast sender/snippet text. User requests one stable glass material with no static fallback, the same live composer style behind the recorder's native waveform/controls, and readable reply text, all in PR #102.

Source-backed suspected cause of the sphere: `GlassSurfaceCatalog` registered `conversation_entry_action_button` as COMPOSER (1000dp radius), although WhatsApp dynamically expands that action button on voice recording. Removed both this button and `voice_note_lock_container` from generic drawable routing; also excluded the resizing `voice_note_draft_layout_v2` from QUOTES while retaining its nested quote target. Actual runtime binding to the expanding native view has not yet been logged, so the exact source of the ball remains a strong hypothesis, not a device-proven fact.

`ConversationGlassPanes` now routes recording through the already-attached composer `GlassPane`: matches the timer-bearing, visible, wide non-input footer container, measures its bounds, clears its native background and only an optional full-bleed wrapper, and restores original backgrounds on exit/disable. Timer, waveform, trash/pause/send and touch targets are never reparented or recoloured. Unmatched layouts remain native and emit a one-time structural (ID/geometry only, no message content) diagnostic rather than adding a fallback. A visible reply preview receives 96% content-colour sender text and 86% content-colour snippet text, with native colour lists restored when reply closes. The material follows the active theme but does not sample wallpaper luminance continuously. `GlassSurfaceCatalog` regression coverage checks exclusion of animated controls.

Local verification: JDK 21 Java-parser check passed for the three edited Java files, `GlassSurfaceCatalog.java` compiled against the earlier isolated pure-Java test classes, the existing bubble/header/palette `Smoke` passed, and `git diff --check` passed. The Android APK and AGSL program could not be compiled in this environment because the Android SDK / compileSdk 36 is absent. The new voice code has no instrumented/native device test; a JShell test attempt was blocked by sandbox/class-loader setup, so it is not counted as a passing test.

Verification still required on Galaxy S25 Ultra / Android 17 / currently installed WhatsApp: recording route discovery, absence of the transient sphere, no black layer beneath the glass, waveform and controls, live scrolling behind the recorder, reply text in both light/dark and wallpaper themes, input and header glass persistence during swipe-back, no new glass rebuild loops or unavailable frames. Capture `WaEnhancerX/GlassState` and `[LiquidGlass/App]` logs after testing; check for `VOICE_RECORDING`, `voice-glass-bound`, and `voice-panel-route-missing` without exposing chat content. If recorder routing fails, inspect only the footer's reported semantic view IDs and geometry and adapt the bounded matcher; do not widen glass to every animated microphone control.

## PR #102 device follow-up — recorder delay, static footer strip, rim and bubble routing — 2026-10-30

Delivery note: PR #102 was merged by the user at `master@1a982af09240ef24015ce8c9daa9fa696db1595f` before these follow-up fixes were pushed. This work is in review-ready PR #103 (`fix/glass-voice-bubbles-optics-20261030`, base `master`), not appended to the merged branch. Do not treat the static code review below as an installed or validated build. No CI workflow was dispatched and no merge performed.

Static checks for this follow-up: JDK 21 parsed six edited Java files (including the changed KyantLens unit-test source); `git diff --check` passed and the previously compiled pure-Java bubble/header/palette `Smoke` passed. Those smoke classes do not exercise the new Android hooks, recording geometry, AGSL program, or new `uAppChrome` uniform. No Android SDK / compileSdk 36 available locally; full build, GPU shader compilation and phone tests remain pending. No workflow dispatched.

User attached `WaEX_GlassVoice_20261030_193616.txt` and `86121.mp4` (24.22 seconds). The recording shows the glass recorder catching up after its opaque native transition, a wallpaper-only strip under the action/microphone side of a tall reply/recording footer, a weak grey rim, barely perceptible app-chrome refraction, and message bubbles still native. The floating navbar look is explicitly approved and must not change. User also reports distracting content at the top of the conversation header and wants the name to remain legible.

Confirmed by trace: a previous PID (25805) still bound the old `conversation_entry_action_button` COMPOSER surface, but the new PID (31008) after installing the prior fix does *not*; this is earlier log-buffer history, not an active regression. On PID 2869, `VOICE_RECORDING` first bound `voice_note_stub` with geometry `39:25:1229:140` at 19:35:33.612, then `15:15:1425:429` at 19:35:35.354 (1.742s later). Multiple `radius-changed`/`size-changed` invalidations recaptured within milliseconds once they occurred. The delay is predominantly panel selection/geometry progression, not prolonged GPU recovery. Changing reply/input height from 167 to 335px also caused composer capture size changes, but `floatFooter` had frozen the message-list bottom-margin to the original height: this directly explains the no-list-content strip beside the input when the footer grows.

Bubble trace: `bubble-factory side=incoming wrapped` (and one earlier process reported outgoing) but no `bubble-attached` events or BUBBLES bindings. The factory returned glass, but there is no evidence the wrapper became a visible row background. The new code follows the native `Drawable.Callback` chain at first actual draw, schedules adoption on the UI thread, supports callback-owned nested rendering and emits a one-time `bubble-no-host-*` marker if no View callback exists. It also logs the resource IDs/classes/background types of at most three visible `conversation_row_text`/`conversation_row_voice_note` rows. No unverified row-wide glass binding is used. If these probes show the factory drawable was never drawn by the row, a WhatsApp-version-specific bubble hook or explicit verified mask owner is still required.

Implemented: measured footer-height-only margin updates; full-footer glass envelope from the first recognized voice timer (action disc kept native); full-bleed ancestor background clearing and reversible restoration. For the rim, app-surface refraction is 22.8dp instead of 15.6dp at the same 24dp depth and 30dp blur; app-surface local-luminance reflection screens toward clean white with a slight transmitted hue rather than darkening bright backgrounds. An explicit app-chrome shader uniform leaves the approved floating bar's optical branch intact. The header's single clipped pane applies a 12%-to-3% neutral top wash only when live pixels are present, suppressing detail behind the contact name without ever painting a fallback.

Still unverified: whether the callback-owned bubble route attaches on this WhatsApp build; exact colour and refraction after AGSL compilation; whether timer detection fires early enough on short press-to-record (as opposed to locked recording); whether there is any voice black fill outside the cleared ancestor chain; smoothness and absence of new geometry oscillation after reply/voice transitions. Need next build, installation, fresh short recording with scroll and reply, `WaEnhancerX/GlassState` and `[LiquidGlass/App]` logs including `bubble-row-structure`, `bubble-attached`, `bubble-no-host`, `VOICE_RECORDING`, and a few screenshots. Do not dispatch Actions or merge until user explicitly authorizes.

## Post-merge #103 follow-up — recorder event, duplicate quoted preview, native row bubbles, release selector — 2026-10-30

PR #103 was merged at `master@b003dac6631eed61f6c0571f74341a761277b34c` before these edits. New review-ready **PR #104** (`fix/voice-start-reply-bubbles-release-20261030`, initial head `348bc25b2c4af68ea51081c2968577bd8a8a6039`) targets `master`, independent of merged #103. This handoff update is the final documentation follow-up on the same branch. No Actions workflow was dispatched or merge performed.

User video `86153.mp4` (21.07s) and `WaEX_Glass103_20261030_200225.txt`: recorder glass eventually appears, but only after subsequent screen updates; when recording while replying, two native copies of the same quoted preview appear vertically (the lower one overlaps the elapsed-time/waveform section). Scrolling behind the expanded footer, header, bright rim and app-profile refraction are now approved and must stay unchanged. Bubble glass remains absent.

Strongest bubble evidence: `bubble-factory side=incoming/outgoing wrapped` followed by `bubble factory drawable was drawn without a View callback`, with zero `bubble-attached` events. Three visible `conversation_row_text` and `conversation_row_voice_note` rows expose a native `Fyn` drawable in their *row* background plus a `main_layout` child. Thus wrapping the factory alone cannot establish ownership. The new narrowly scoped row binder retains `Fyn` as a native alpha mask, crops glass recording to the measured content's area, and uses relative horizontal alignment to select incoming vs outgoing. It skips unknown row types/classes, missing or ambiguous geometry and disabled bubble scope. It restores native content on disable/recycling. This is a reasoned source+trace adaptation, **not yet proven on a device**; verify that `main_layout` represents the speech bubble and that masking/capture have acceptable performance. If the next trace lacks `bubble-attached-row-*`, collect bounded row child geometry and background class evidence, without harvesting message content.

For voice, `AppLiquidGlass` now hooks semantic recorder `setVisibility`, `ViewStub.inflate`, and the actual `TextView.setText(CharSequence, BufferType)` elapsed-time path. `ConversationGlassPanes.onRecorderSignal` checks the native recorder ancestry, synchronizes the *same existing* composer pane immediately and posts one animation-frame retry. A 900ms signal can select a visible wide `voice_note_stub` before its first timer text. This removes the dependency on unrelated layout/touch events; measured on-device startup latency remains unverified. If both normal composer and draft quoted previews are visible during recording, the distinct `voice_note_draft_quoted_message_frame` is made visually transparent (alpha restored when recording ends), with its layout and WhatsApp reply semantics untouched. Verify on the device which exact quote is preserved and whether native click targets remain sensible.

Release workflow `.github/workflows/build-apk-release.yml`: deleted the `mode` choice, SHA input and complete `lab` job; the one manual release job now always requires `master`. `channel` choices are `stable` (default, first) and `beta`. No workflow execution was requested.

Available local checks: JDK 21 Java-parser validation for three modified Java sources, bubble/header/palette pure-JVM `Smoke`, four app-only runtime regression tests, workflow YAML parsing and `git diff --check`. No SDK / compileSdk 36 locally, so no Android compile, AGSL runtime, frame timing or device test; optic shaders were not touched. The next physical test should record a voice note on a static screen immediately, do the same while a reply is prepared, switch back to input, then scroll rows and test incoming-only/outgoing-only/both glass scopes. Collect `WaEnhancerX/GlassState` and `[LiquidGlass/App]` messages for `voice-recorder-signal`, `VOICE_RECORDING`, `bubble-attached-row-*`, capture budget/refusals and errors. A successful parse is not evidence the Xposed hooks fired.

## Post-merge #104 follow-up — fullscreen, first voice frame, duplicate quote and bubble presentation — 2026-10-30

PR #104 has already been merged into `master@af61aff08898721eba85f6dcb7a15c25b55c9903`. The user reports that bubble pixels still look native, the double quoted reply persists during voice recording, the little blinking red microphone is below its intended position, and the recording's glass still arrives after several seconds (though without requiring a touch). The contact name sits too close to the status bar; the user now explicitly wants the status bar hidden and the conversation to occupy the display. Published ready-for-review **PR #105** (`fix/conversation-fullscreen-voice-bubbles-20261030`, implementation commit `b1cf362140feeb5fe62f284da91f03f8817d101a`) against that merged master. No Actions workflow was dispatched or merge performed. The previously approved clean rim, refraction, input and scroll-under-footer remain unchanged.

Device log `WaEX_PR104_20261030_202147.txt` (20:20–20:21) establishes `Fyn` masked BUBBLES row bindings for both directions and successful GPU captures (`RECORDED`, `hasDisplayList=true`, measured crops), but new bindings frequently entered `BUDGET_REFUSED`. It does *not* establish visible `PRESENTING_LIVE` pixels over WhatsApp's Canvas-owned bubble factory. Two recorder sessions bound an initial short geometry (`15:15:1262:152`), only expanding to `15:15:1425:429` about 0.8–4 seconds later, despite the native voice signal. These facts disprove the former missing-hook explanation for all bubbles and isolate a recorder geometry/first-presentation gap. Old `FATAL EXCEPTION` lines from 10/29 in the supplied log buffer cannot be attributed to this build.

Changes: the same persistent composer pane now extends above a short native recorder footer to an anticipated 140dp voice envelope plus visible quote height, with recorded `clipChildren` settings restored on exit; native recorder visibility also explicitly invalidates the pane/footer to wake the first draw. Exact known composer/draft quote IDs are paired first; otherwise two distinct visible, wide semantic quote containers are matched by ID/geometry without requiring two TextViews, and only the lower duplicate's pixels are temporarily suppressed. Small native recording microphone ImageViews are matched by name or bounded position near the elapsed timer and vertically aligned; absent matches emit resource names/geometry, not text or audio data. Unknown runtime IDs still need a device trace if the heuristics fail.

The Activity window reference comes from the existing RESUMED lifecycle callback. For an enabled conversation contact header only, the code hides the status bar, preserves the navigation bar/IME, allows the cutout's short edges and shifts the header down by the recorded safe top inset plus 8dp. The previous fullscreen flag, cutout mode and view margins are restored when the conversation header is removed. This window behavior is not applied to home, media viewers or calls.

Bubble binding now considers `conversation_row_*` types for photos and captions but still requires native `Fyn`, measured asymmetric `main_layout` and direction scope; generic arbitrary rows are not re-skinned. New rows are budget-ordered from the visible bottom toward the top, while existing sticky admissions stay persistent. On the first successful GPU capture, the row is explicitly invalidated until `GlassMaterialDrawable` records a live draw; this distinguishes a cached background-display-list gap from native overpainting in the next device trace. It **does not establish visual acceptance** of bubbles, which may still be painted over by WhatsApp's Canvas-owned factory. No static/opaque fallback was introduced.

Static validation: JDK 21 parser passed for `ConversationGlassPanes`, `AppLiquidGlass`, `GlassMaterialDrawable`; `Smoke` passed and `python3 tools/test_app_only_runtime.py` passed four tests; `git diff --check` passed. Full Android compile (compileSdk 36), AGSL/GPU and device checks unavailable. Next test on Galaxy: stationary screen → press voice record, verify glass begins on first frame; do reply→record and count previews; verify red mic location; enter/leave a contact chat and confirm status bar restoration; scroll text/media bubbles and check native clipping and performance. Capture `voice-reply-candidates-*`, `double-voice-reply-*`, `voice-mic-*`, `VOICE_RECORDING`, `PRESENTING_LIVE`, `PRESENTING_TRANSPARENT` and budget events for the active process only. No workflow dispatched and no merge requested.

## Review-comment audit and PR #105 follow-up — 2026-10-30

Audited glass-related PR discussions #69–#105, including the open review-ready #105, and checked surviving findings against current sources. Actionable inline comments: #73 (`4220448725`, duplicated own-scroll translation on background capture); #84 (`4234499196`, padded optics lab samples flat margins); #102 (`4428714959`, nested bubble replacement after a recycled row stays unbound); #104 (`4429261622`, native bubble discovered before `main_layout` measurement is never retried); and #105 (`4429378942`, `FLAG_FULLSCREEN` suppresses `SOFT_INPUT_ADJUST_RESIZE`). Older issues regarding fallback/teardown, bubble motion, Home glass restoration, and selector state had been addressed by later changes or their classes were removed; no duplicate patches were applied to those obsolete contexts.

Corrections in the same PR #105: when a nested bubble binding is displaced, detect and adopt a newly mounted wrapped drawable without waiting for another discovery pass. Keep weak pending candidates for measured `Fyn` conversation rows and retry those on the next scan after layout; release candidates after binding or valid measured classification. Remove `FLAG_FULLSCREEN`; use the status-bar-only insets controller with remembered previous bar visibility/behavior and preserve the keyboard's resize capability. Remove redundant own-scroll translations in `GlassPane.drawPlaced` and `BehindRecorder.paintExact`; `View.draw()` already applies its own content scrolling after global placement. Extend optics-lab stripe/colour fields through the padded recording bounds so the lens's synthetic edge samples actual calibration content.

Device confirmation is still required: recycling between message types; first layout and scroll for image/text/voice rows; composer movement with the IME while contact status bar is hidden; swiping away and back to restore prior bar visibility; nonzero-scroll capture alignment and calibration lab edges. The prior PR #105 voice-start, quote duplication and microphone-position work is not claimed fixed by this audit. No release workflow or Actions run is requested as part of the review audit.

## Conversation glass implementation from supplied technical report — 2026-10-30

Branch: `fix/conversation-glass-transitions`, based on `master@5b8f42f82cf92d0bf6c65325ab4154fe319e8017` (merged #105). No related open PR existed at task start; publish a new ready-for-review PR. This implements the supplied `LAUDO_TECNICO_WORK_WAEX_LIQUID_GLASS_2026-10-31 (1).md`; physical observations belong to that report, not to this implementation session. The report's voluntary chat exits are not crashes. No Activity.finish/back/audio-capture hooks, telemetry request, workflow dispatch or merge were added/performed.

Changes by file:

- `ConversationGlassPanes`: sample native footer geometry in one owned pre-draw observer, outside recorder visibility/inflation callbacks; guard reentrancy. First measured voice geometry publishes immediately, then reserve list margin/padding and pane dimensions until 80ms of geometry stability. The two-frame initial input check validates input/action bounds and separation before removing the native input fill. Animated height changes use pane translation, followed by one final layout transaction. The speculative 140dp negative-top envelope is removed in favour of actual native bounds mapped through screen coordinates. Missing routes hide only decoration; decoration errors restore the native composer. Teardown removes observers and restores clipChildren/clipToPadding, margins, backgrounds, quote alpha and microphone offsets.
- `ComposerTransition`: pure state machine for NORMAL / RECORDING_START / RECORDING_STABLE / RECORDING_END / DETACHED. It does not infer or alter the native audio session, distinguish send from cancel, or remove WhatsApp animations. Both completion paths settle identically.
- Top layout: save/restore the window's fit-inset types/sides/visibility policy and system UI flags. Exclude only status/cutout fitting, preserving navigation/IME fitting and adjustResize. Refresh cutout clearance on layout, reduce header spacing from 8dp to 3dp, cancel the full header reservation including its safe-area margin, and compute list resting padding from actual header/list screen coordinates. The wallpaper continuity view is under the entire content, not a wallpaper-only band covering scrolling rows inside the header. It uses the native wallpaper with a viewport-cover transform; its match to native wallpaper cropping needs visual acceptance.
- Reply and mic: prefer the exact `composer_quoted_message_frame` identity rather than a nested quote that may belong to the voice slot. Reconcile visibility/alpha on pre-draw and restore when only one slot remains. Align the small semantically named indicator after measurement, report the waiting state, cache measured alignment, and remove the ambiguous positional ImageView fallback.
- `AppLiquidGlass` / `GlassMaterialDrawable`: observe actual draw/onDraw/dispatchDraw implementations only for identity-verified Fyn conversation rows. The factory wrapper can resolve a Canvas-owned row even without a Drawable.Callback, retain its actual native mask/bounds, and replace the speculative row binding with that actual drawable's single binding. Relative Canvas translation maps recording to row coordinates; scaled/rotated ownership discovery is not accepted. Mask draws and backdrop recordings cannot adopt owners. Keep the original background callback after installation. Emit bounded BOUND/DRAW/guard/presentation events; capture success remains distinct from presentation.
- `PresentationRetry`: at most three initial texture-publication invalidations for an unpresented bubble, followed by 1/2/4/5-second backoff on naturally occurring frames. Release its budget slot during backoff; owner/bind/viewport changes rearm attempts. No periodic presentation-only polling is introduced.
- `CaptureScheduler` / `GlassPane`: global overlay layout no longer declares motion. Source damage does not extend the motion burst; an unchanged idle pane skips capture while preserving pending trailing damage, loss recovery, material/source/size revalidation and scrolling. Existing optical shaders, acyclicity guards, sticky budget and native controls are preserved.
- `WallpaperUnderlay`: optional root viewport coverage and removal of the redundant own-scroll translation before View.draw.

Validation executed:

- `python3 tools/test_conversation_glass.py`: PASS. Compiles and executes the pure Java classes, simulates twenty cancel sequences with 12/16/6/20 moving geometries, two-frame opening, initial voice publication, end-state quiet time, detach, bounded presentation retries and trailing damage. These are logical simulations, not twenty device recordings.
- `python3 tools/test_app_only_runtime.py`: PASS, four existing tests including executable entrypoint/Binder/storage checks.
- JDK compiler parser: PASS for all eight changed/new Java production sources. Parser validation is not Android type checking.
- `git diff --check`: PASS.
- Attempted `./gradlew :app:compileWhatsappDebugJavaWithJavac --offline`: BLOCKED before project configuration because Gradle 8.14.5 is not cached and wrapper download fails with `Network is unreachable`. Android compileSdk 36 and the project's required JDK 21 toolchain are not configured in this environment. No APK or GPU/device verification is claimed. No Actions run was started to bypass this limitation.

Pending acceptance and risks: validate the existing report's scenarios on the target WhatsApp build after an authorized build/install: final composer geometry within 200ms after native animation ends, one reply, semantic microphone ID match, wallpaper/cutout/IME/rotation, live bubble pixels on both sides and recycled/media rows. Canvas draw routing is version-sensitive and a successful capture is not proof no later native layer paints over it. Full Android compilation must precede installation; no new user telemetry is requested by this handoff. The root wallpaper transform may need adjustment to match native cropping on alternate aspect ratios. No measured FPS/latency improvement is claimed.

Rollback: revert this branch's commits together or disable the affected conversation/bubble feature settings. Recorded native values are restored by the existing session teardown. Keep the approved OneMate/Kyant shader and floating navbar unchanged.

Publication status: the user explicitly authorized publication as ready for review on 2026-10-30. Published **PR #106** (https://github.com/igorcv88/WaEnhancerXCommunity/pull/106), branch `fix/conversation-glass-transitions`, implementation commit `39179d23cdc7a97a72919e4ba33c29179edcc020`, targeting `master`, with `draft: false`. Publication used the authenticated GitHub connector because terminal Git HTTPS credentials are unavailable. No merge or workflow dispatch was performed.

## Upstream source audit and post-#106 review — 2026-10-31

Working branch `fix/upstream-audit-glass-20261031`, based on merged `master@380b475e77bee727b0715bc5a9eca683f0bdaae4` (PR #106). The previous Oct-30 local checkout contained uncommitted changes on a stale ancestor; this task uses a separate clean worktree to preserve them. No open related review PR was found when the audit started. Full report and 74-entry original upstream non-merge ledger: [docs/UPSTREAM_AUDIT_AND_GLASS_REVIEW_2026-10-31.md](docs/UPSTREAM_AUDIT_AND_GLASS_REVIEW_2026-10-31.md).

Audited immutable sources: original `Dev4Mod/WaEnhancer@36c22aeda030327704b5ee0b099f060fd42c1120` (**77 commits** after previous `749c3cae` audit endpoint); maintained X `WaEnhancerX/WaEnhancerX@8062ecda7c821bcfd6c794e6d55a25c6e5156be7` (v2.0.5, updated 2026-10-23); unrelated single-commit standalone `mubashardev/WaEnhancer@e3614d70e609b65eb77592fab21f040403d15ab5`. X's new accessible org replaces the previously inaccessible 451 reference; the one-commit standalone URL is **not** an X feature-update stream. X fork ancestry is not established, so no numeric "ahead" claim. Neither upstream provides in-chat voice-note Liquid Glass hooks or a GPU bubble compositor; upstream *call recording* is not a voice-note input implementation.

Review threads inspected: #102 (nested replacement; fixed later), #103 (none), #104 (unmeasured Fyn pending row; fixed in #105), #105 (outdated fullscreen flag; fixed in #105) and #106 (`4429718958`, valid canvas-owned binding stale on recycled row). Earlier #73/#84 optical own-scroll and padding findings had already been applied. This branch addresses only the valid outstanding #106 finding, plus a verified independent upstream performance port:

- `GlassMaterialDrawable.DrawHost` records exact factory drawable identities actually painted in a native row's outer `draw()` frame, including quote + bubble. `AppLiquidGlass` checks `canvasOwned` bindings against that real drawn set and schedules one deferred UI cleanup per displaced row. Cleanup frees live capture budget, restores text colours, drops stale binding, and attempts verified Fyn row rebind (or queues unmeasured candidates). It does **not** assume a row is stale merely because no timer/predraw occurred; no opaque fallback or new per-frame redraw loop.
- `Others.filterItems` no longer hooks every `View.invalidate(boolean)` call. Adapted from original `dcda601`/`b0a8681`, it checks configured IDs on `View.onAttachedToWindow` and holds `GONE` via `View.setFlags` visibility mask, with a public `View.setVisibility` fallback if reflection fails. The existing JSON `gone` filter retains its semantics; unrelated filter behaviours are unchanged.
- Pure-JVM `NativeBubbleDrawLedger` + five JUnit tests and a standalone Java smoke harness. No AGSL/OneMate/rim/floating bar, voice-recorder geometry, `PreferenceSchema`, release workflow or app-only IPC changed.

Validation: standalone `NativeBubbleDrawSmoke` **passed** when compiled with the JDK 17 compiler module (`java --module jdk.compiler/com.sun.tools.javac.Main`, since the container does not expose a `javac` executable); `JavaSyntaxCheck` parsed all six edited/new Java sources successfully without Android dependency resolution; `python3 tools/test_conversation_glass.py` passed its twenty synthetic recorder/reply sequences; `python3 tools/test_app_only_runtime.py` passed all four tests; and `git diff --check` is clean. Android SDK36/JDK21/Gradle distribution were not present here, so the full Android compilation, JUnit task and instrumentation are **pending**, as are all physical tests. Do not interpret syntax parsing as Android type/link checking or a source test as proof that WhatsApp invoked the native row hooks or presented GPU pixels.

Unresolved user issues remain: first-frame voice glass is late while WhatsApp's native panel expands; reply+recording can duplicate/shift its preview; red recording microphone's horizontal position is not validated; messages still do not paint through the entire former status bar area; bubbles sometimes remain native and do not match the iOS-inspired visual material; recording cancellation has costly transitions. Preserve the already approved normal input geometry and floating-navbar optics. Next test must correlate exact native voice-start, first stable geometry and `GlassPane` presentation with actual draw/presentation events (including `canvas-factory-displaced`, `PRESENTING_LIVE`, `PRESENTING_TRANSPARENT`), and record frame timings. Do not guess additional hooks/coordinates without the device trace.

Publication: [PR #107](https://github.com/igorcv88/WaEnhancerXCommunity/pull/107) is **open and ready for review** (`draft: false`) against `master`, from branch `fix/upstream-audit-glass-20261031`. The initial review tree is `a9039e104fc6d60c7da8517ff43418da6fac2f0d` (initial GitHub commit `fb751972246fffb0779450a69ce199a759502dac`); this handoff update is a follow-up documentation-only commit. No merge or GitHub Actions dispatch was performed.

## PR #107 device-trace implementation — composer transitions, recorder lanes, top continuity, 2026-10-31

Branch `claude/new-session-23jpz6`, based on `master@6216b3c` (PR #107 merged). No related open PR existed; a new ready-for-review PR is opened from this branch. Input: the user's `WAEX_PR107_IMPLEMENTATION_LAUDO_HANDOFF_2026-10-31.md` (narrated video transcript, trace geometries, gfxinfo aggregates). The video and raw logs were not re-processed. No merge, no workflow dispatch.

Source-level causes identified and changed (each is a plausible mechanism for an observed symptom, not a device-proven sole cause):

- **Loose icons after cancel / late recorder glass.** `syncFooterFrame` set the composer pane `INVISIBLE` on any frame where neither the recorder nor a visible input resolved, and the normal pill only reappeared after 2 identical frames + 80 ms quiet *and* reservation in one step; during a moving native animation that kept it hidden for the whole animation. `ComposerTransition` is rewritten: routes INPUT / VOICE / UNRESOLVED; `PRESENT` (move pane now) is separated from `RESERVE` (list margin/padding after 2 frames + 80 ms); UNRESOLVED frames `HOLD` the last presented geometry, bounded by a 700 ms bridge then `HIDE`; native recorder visibility/inflation opens one epoch per start/end via `signal()` (timer ticks wake nothing; the 900 ms `voiceSignalUntil` window is removed); a stale old-route frame right after a signal does not reverse it. Timing deltas `startToMeasuredMs` / `endToNormalMs` are emitted in `VOICE_RECORDING` / `NORMAL_RESTORED` trace events. The first input of a session still needs two coherent frames.
- **Recorder resize steps (155→429→444, 323→609→624).** The pane previously stayed at the first transient rect until the quiet period. Now each measured geometry is presented through `GlassPane.placeNow` (layout params updated, direct measure/layout without an extra traversal, immediate recapture). Also, any `GlassPane.revalidate` (size, radius, source, underlay, material, visibility) now forces one capture on the next permitted pre-draw; previously a resize within the 33 ms rest gap could present a transparent frame. A same-frame second capture is deduped by the Choreographer animation clock.
- **Black recorder slab.** Native recorder backing is cleared only once the composer pane has a live recording for its current geometry (≤8 next-frame retries, else native backing is kept and `voice-glass-not-live` is reported). The glass envelope is `union(recorder, visible quote)` clamped to the footer's parent, minus the action disc.
- **Red mic position.** `alignRecordingMic` (Y only, relative to timer) is replaced by `layoutRecordingMic` + pure `RecorderLayout.micOffset`: start side of `voice_note_draft_audio_visualizer`, row-centred within 3 dp, ≥2 dp from every measured recorder leaf control, action disc and quote, packed before a blocking control (e.g. timer) up to 6 steps, RTL mirrored; X and Y recorded from native and recomputed each pass (no accumulation); no valid slot → restored to native. Without a measured waveform only a collision-free vertical centring is applied. A `VOICE_LANES` trace logs M/W/T/Q/G and every obstacle rect with resource names (no text). **The quote lane and timer are not moved**; `quoteAbove` violations are reported only.
- **Black strip above header / first-entry continuity.** The window no longer adds `SYSTEM_UI_FLAG_LAYOUT_STABLE`: with it, legacy `fitsSystemWindows` views receive the hidden status bar's height as insets, leaving an undrawn top padding. The header margin anchor is now `max(statusBarsIgnoringVisibility.top, cutoutSafeTop)` (previously cutout only), so the name's screen top equals the accepted build's *if* its parent was padded by the stable status-bar height; if that parent was already at y=0 on device, the name moves down by `statusBar − cutout` (verify ±2 dp). The wallpaper continuity layer is hosted in the decor (sticky) only when content still starts below y=0. A detached padded list is rebound to the live list. `TOP_CONTINUITY` trace (≤3 distinct measurements per entry/re-entry) logs decor/content/wallpaper/band/list/header tops, insets (visible/stable/cutout), anchor, and list-ancestor clip/padding flags.
- **Per-frame main-thread work.** The footer pre-draw runs every window frame (including scroll) and previously walked the footer tree, built string keys and called `host.report` string concatenation each frame, plus icon tint/reply contrast walks on every stable frame. It now exits early on an allocation-free fingerprint (sizes, screen positions, visibility, alpha, material hash) plus layout generation. The app-wide `View.setVisibility` hook compared resource *names* (`getResourceEntryName` + String per call); it now compares cached integer IDs. `GlassMaterialDrawable.draw` no longer allocates two `Matrix` and a `float[9]` per bubble draw. No capture throttling or budget change was made (the 29 captures/s lead was not attributed per source).

Not addressed (needs device evidence or a product decision): bubble intermittency/overpainting and the iOS-like bubble material (no optics changed; the presentation-coverage ledger eligible→wrapped→captured→presented per row class is still to do); moving the quote into an upper lane; timer position; extending the message list above a still-padded content root; performance numbers (no before/after gfxinfo exists for this build).

Validation in this session:
- Android SDK platform 36 + build-tools 36 installed in the container. `./gradlew :app:compileWhatsappDebugJavaWithJavac` **passes** on the unmodified baseline (clean worktree at `6216b3c`) and on this branch. This is the first full Android Java compile for this work line; it is type/link checking, not runtime.
- `./gradlew :app:testWhatsappDebugUnitTest`: **PASS**, 502 tests in 67 classes, 0 failures/errors/skips (after retrying Maven Central HTTP 429 rate limits through the proxy; no repository/mirror change).
- `python3 tools/test_conversation_glass.py`: PASS — 20 signal/record/cancel sequences using the logged 155-429-444 and 323-609-624 growth, unresolved bridge and expiry, initial geometry, detach, mic lane placement, quote-lane detection, presentation backoff, trailing damage. Logical simulation, not device recordings.
- `python3 tools/test_app_only_runtime.py`: PASS (4). `git diff --check`: clean.
- New JUnit: `ComposerTransitionTest` (8), `RecorderLayoutTest` (7).
- Not done: APK install, AGSL/GPU, LSPosed runtime, screenshots, frame timing.

Next device run (same chat/wallpaper/WA build as the PR #107 test): scenarios A–H of the laudo. Collect `RECORD_START_SIGNAL`, `RECORD_END_SIGNAL`, `VOICE_RECORDING` (startToMeasuredMs, live), `NORMAL_RESTORED` (endToNormalMs), `COMPOSER_HIDDEN`, `VOICE_LANES`, `TOP_CONTINUITY`, `PRESENTING_LIVE/TRANSPARENT`, `BUDGET`, plus fresh `dumpsys gfxinfo` for the same gestures. Specifically confirm: contact-name screen top vs accepted build (±2 dp) and whether `TOP_CONTINUITY` shows `content=0+0` after the LAYOUT_STABLE change; `VOICE_LANES reason=mic-placed` with no overlap; no `COMPOSER_HIDDEN` during ordinary cancel; whether `layoutRecordingMic` picks the right indicator (resource name in trace). If `TOP_CONTINUITY` still shows a padded content root, the next step is identifying the WhatsApp inset consumer from the `ancestors=` field rather than adding more clip overrides.

Rollback: revert this branch's commit(s); the transition, lane and inset changes are confined to `ConversationGlassPanes`, `ComposerTransition`, `RecorderLayout`, `GlassPane` (placeNow/captureNow/dedupe), `AppLiquidGlass.isRecorderAnchor`, and one `GlassMaterialDrawable` allocation.

## Post-PR #108 device regressions and review audit — 2026-10-31

The user reports that #108, now in `master@8af4014`, regressed previously correct ordinary quoted-input glass, still requires external motion before voice glass appears, leaves the normal input distorted after recording cancellation, and still fails to consistently present glass on bubbles. The supplied screenshots show an opaque dark normal reply/input interior despite a live-looking external rim, and in a voice+quote state a black recorder rectangle over the glass with overlapping quote/timer/waveform and a red mic next to the trash. These are device observations, not proof of a single renderer cause. The status/cutout top strip and message-list continuation also remain unresolved.

This follow-up branch `fix/conversation-glass-regression-recovery-20261031` makes narrowly reversible changes:

- `ComposerTransition.signal()` resets its unresolved-bridge clock for each true start/end epoch and route discovery, preventing a stale bridge from hiding a new recording/input immediately. Pure JUnit regressions cover start and cancel after an aged unresolved span.
- `ConversationGlassPanes.onRecorderSignal` schedules one next-loop footer sample as well as an invalidate, without doing glass work on the native visibility stack. A `GlassPane` live-capture callback re-arms footer decoration after the prior eight-frame retry budget, only when the current capture epoch actually published live content. The callback is cleared when the composer pane is disabled.
- While a normal input is measurable, transient `isLayoutRequested()` flags no longer reject its otherwise valid input/action geometry. Restoring native recording decorations no longer depends exclusively on `PRESENT`; the input, footer and visible reply preview backgrounds are reconciled when the glass is live even if the layout/key is unchanged. Named quote containers and background identities are tracked by the footer fingerprint so WhatsApp rebindings are sampled without per-scroll tree work.
- Live voice backing is re-cleared on sampled voice frames, so a replacement native recorder fill cannot permanently obscure a captured lens.
- The outstanding #107 review about canvas-owned bubble factories is addressed: `Binding.restore()` re-arms the `GlassMaterialDrawable` draw-host notification so later draws of the same native factory can adopt it again. The #106 displaced-row review was already addressed by `reconcileCanvasDraw` on `master`; the #105 `FLAG_FULLSCREEN`/IME review was already addressed by hiding status bars through `WindowInsetsController` without `FLAG_FULLSCREEN`. #108's duplicate-quote review was already addressed, and this branch extends its fingerprint to additional named quote containers.

Validation: `python3 tools/test_conversation_glass.py` passes with two additional old-bridge/new-epoch start/cancel regressions; `python3 tools/test_app_only_runtime.py` passes all four tests; `git diff --check` is clean. Full Android compile cannot run in this execution environment: Gradle 8.14.5 downloaded, but the project requires a Java 21 toolchain and only Java 17 is installed. A non-variant `compileDebugJavaWithJavac` task is ambiguous; the correct task is `:app:compileWhatsappDebugJavaWithJavac` once JDK 21 and SDK 36 are available. No workflow was dispatched to work around this.

Do not claim a visual fix until the actual Galaxy S25 Ultra / Android 17 / current WhatsApp build has been exercised: the native quote/timer lane, wrong red-mic location, message-list top above header and bubble pixel overpainting have not been proven fixed by these source changes. The `TOP_CONTINUITY`, `VOICE_LANES`, `COMPOSER_HIDDEN`, `RECORD_*`, `NORMAL_RESTORED`, `BUDGET`, `PRESENTING_LIVE` and `PRESENTING_TRANSPARENT` events plus `gfxinfo framestats` should be collected during a short interactive (~15 s) Termux run. The earlier accepted ordinary reply geometry is the regression baseline. No automatic workflows or merge are authorized.

## Opt-in diagnostic probe, no functional change — 2026-10-31

Base: `master@59cc6a4` (PR #109 merged). Branch: `diag/conversation-glass-hooks-20261031`, review-ready PR #110 (open; do not merge yet). This branch is intentionally instrumentation-only. Functional refactoring, visual changes and UI geometry fixes belong in the separate Work implementation session after analysis of device evidence. No screen behavior, layout decisions, rendering algorithms, public preference keys or Xposed hook targets are changed by the probe.

The new `GlassProbe` logs only when Android's `log.tag.WaEXGlassDiag` property resolves to DEBUG; it is otherwise inactive. The property tag deliberately has no slash (Android property-name constraint); emitted logcat entries retain the `WaEnhancerX/GlassDiag` tag. It has a 450-events-per-minute global cap and a 55-events-per-type cap and does not inspect text, content descriptions, contact identifiers, images, or private message state. View descriptions contain only class, resource layout name, object identity, coordinates, dimensions, visibility/attachment and background drawable identity. Telemetry is produced on WhatsApp's UI thread with no new listener, timer, polling loop or external surface.

- `NATIVE_VISIBILITY_HOOK`, `NATIVE_INFLATE_HOOK`, `NATIVE_TIMER_CANDIDATE` and `RECORDER_SIGNAL_*` establish which native hook ran, whether the signal reached the conversation adapter, whether `transition.signal` accepted it, and the epoch/state. `RECORDER_WAKE` verifies that the queued UI-loop wake actually ran.
- `FOOTER_SAMPLE`, `ROUTE_VOICE`, `ROUTE_UNRESOLVED`, `VOICE_GEOMETRY`, `INPUT_GEOMETRY`, `PANE_COMMIT_*` and `INPUT_BACKING_GATE` distinguish native geometry from our committed pane bounds and show when unchanged-fingerprint fast paths skip work.
- `PANE_PLACE`, `CAPTURE_WAIT`, `CAPTURE_ATTEMPT`, `CAPTURE_RESULT` and `PANE_DRAW` distinguish native detection, safe source, GPU recording and actual Android Canvas draw. `PANE_DRAW` is still not proof that SurfaceFlinger displayed the frame: that requires the device video and framestats.
- `BACKGROUND_HOOK`, `BIND_ATTEMPT`, `BIND_COMMIT`, `VOICE_BG_CLEARED/RESTORED`, `INPUT_BG_CLEARED/RESTORED`, `VOICE_BACKING_GATE`, `VOICE_RESTORE_BEFORE/AFTER` test overlapping AppLiquidGlass drawable and conversation-pane ownership, native backing occlusion, and exact cancel restoration without exposing message content.
- `DISCOVERY_START/END` measures discovery cost; `DRAWABLE_CAPTURE_ATTEMPT/RESULT` and `DRAWABLE_DRAW_STATE` are available if bubble glass is enabled, but bubbles can remain deferred until the composer route is verified.

Device collection procedure: enable the log-tag property; open one conversation; start voice while completely stationary, record/cancel, record with a reply/cancel, then ordinary reply with keyboard. Allow ~15–20 seconds total. End the capture manually by returning to Termux and pressing Enter or Ctrl+C. Save a short process-scoped logcat with `WaEnhancerX/GlassDiag`, `WaEnhancerX/GlassState`, and Android exceptions, plus post-test `dumpsys gfxinfo com.whatsapp framestats`. Restore the log property to INFO after collection. Do not restart WhatsApp mid-capture; confirm the installed APK includes this diagnostic branch before interpreting missing events.

Evidence interpretation: a visibility hook without `RECORDER_SIGNAL` points to the ownership/routing gate; accepted signal without `RECORDER_WAKE` or `FOOTER_SAMPLE` points to scheduling; sampled voice bounds without `CAPTURE_ATTEMPT` points to source/budget/scheduler state; capture success without `PANE_DRAW` points to draw invalidation; live pane draw with opaque native recorder backing points to clearing/ownership/occlusion. An absent `RECORDER_END_SIGNAL` followed by large restored input bounds points to the existing `recorderShown` predicate, but is not sufficient to prove that predicate is wrong without checking the frame events. An input surface that is fully measured and live while the quote remains opaque points to `INPUT_BACKING_GATE` and `BACKGROUND_HOOK` ownership ordering. These are hypotheses pending the device trace, not claimed fixes.

Static checks in this instrumentation session: `python3 tools/test_conversation_glass.py`, `python3 tools/test_app_only_runtime.py`, and `git diff --check` pass. Android Gradle configuration can resolve dependencies, but `:app:compileWhatsappDebugJavaWithJavac` cannot run in this sandbox without a JDK 21 installation; the available host JDK is 17. No CI workflow, installation, or Galaxy verification was performed. Do not merge until device evidence and the Work functional plan have been reviewed.

### PR #110 diagnostic logger correction after device feedback — 2026-10-31

Follow-up branch `diag/glass-probe-tag-fix-20261031` from `master@6a19b8a` (merged #110); review-ready PR #111 is open, without merge or workflow dispatch.

Two physical logs from release 0.0.34 after #110 (15:36 and 15:42) contain `GlassState` but **zero** `WaEnhancerX/GlassDiag` DEBUG events, despite the user's confirmed installation of the PR #110 build and successful property activation. The collected `gfxinfo` has 2,870 frames, 161 missed frame deadlines (5.61%), p99 UI frame 57 ms, p99 GPU 8 ms; aggregate counters cannot attribute individual glitches. The 15:42 run includes five accepted `RECORD_START_SIGNAL` events and zero `RECORD_END_SIGNAL` or `NORMAL_RESTORED` events. Existing `GlassState` reports first voice measurement after 8–16 ms but cannot establish native backing or actual screen presentation.

**Cause found in this instrumentation:** `GlassProbe.enabled()` queried `log.tag.WaEXGlassDiag` but `GlassProbe.event()` wrote `Log.d("WaEnhancerX/GlassDiag", ...)`. Android logging priority is checked against the *emitted* tag, whose default minimum is INFO; a separate DEBUG gate cannot make DEBUG messages under another tag visible. The slash in the old output tag also prevents using that tag in an Android property name. Now both gate and emission use `WaEXGlassDiag`. On the first enabled probe event in each 60-second window, one `PROBE_ACTIVE` INFO event is emitted to disambiguate an active probe from suppressed DEBUG. The diagnostic collection must filter `WaEXGlassDiag:V` (plus existing `WaEnhancerX/GlassState:I`) after this commit.

The prior Termux command also risked indefinite wait on a background `timeout su -c logcat` child or an unbounded `dumpsys gfxinfo`; later collection uses a timestamped `logcat -d` snapshot and explicit timeouts, so no persistent logcat process is required. These are measurement-tooling defects, not evidence of a user's failed procedure or of glass shader behavior. The logger fix must be built into the next APK before expecting any `GlassProbe` telemetry. No functional glass algorithm is changed by this correction.

### Release 0.0.35-beta-1 diagnostic verification and INFO fallback — 2026-10-31

The user supplied `WaEX_Diag111_20261031_155311.txt` (352 lines, ~15:53:13–15:53:59) and explicitly asked to ignore an accidentally attached APK. The log has `I/WaEXGlassDiag ... event=PROBE_ACTIVE ... debugGate=true`, proving the installed PR #111 probe runs and `Log.isLoggable("WaEXGlassDiag", DEBUG)` returns true. Despite that, **zero detailed DEBUG probe events** reach logcat. Six native `RECORD_START_SIGNAL` events are present in `WaEnhancerX/GlassState`, with zero `RECORD_END_SIGNAL` and zero `NORMAL_RESTORED`; the same issue appeared in older runs. This is evidence of missing recorder-end instrumentation or routing, not yet proof of which native call WhatsApp uses to cancel. The current file also repeats top `list=128` with `anchor=128` and multiple successful live captures, but it cannot show native background ownership because the probe's DEBUG events were lost.

Follow-up diagnostic branch `diag/glass-probe-info-fallback-20261031` based on `master@d9c3836` (merged #111) changes only `GlassProbe.event()` from `Log.d(TAG, ...)` to `Log.i(TAG, ...)`. The short-lived INFO stream remains gated by the existing explicit DEBUG property and the 450/minute plus 55/event-type caps. The INFO `PROBE_ACTIVE` marker was physically observed, so this avoids relying on a DEBUG delivery path that the device drops despite a true gate. Whether the native log daemon, process priority or another filter causes the DEBUG suppression is not yet distinguished. No view layout, hook target, renderer, state machine, or user preference changes. New collection should filter `WaEXGlassDiag:I` and `WaEnhancerX/GlassState:I`, then verify both `PROBE_ACTIVE` and `event=RECORDER_SIGNAL`, `FOOTER_SAMPLE` and `CAPTURE_*` before drawing functional conclusions.

### 2026-10-31 — PR #112 physical log and follow-up diagnostic sampling

PR #112 was merged into `master@e1605ce`. The attached `WaEX_Diag112_20261031_161835.txt` contains **659 lines** spanning approximately 16:18:41.772–16:19:18.913. It proves the INFO correction works: one `PROBE_ACTIVE` and exactly **450** detailed `WaEXGlassDiag` events were received. Unfortunately, the complete 450-event budget was consumed **by 16:18:45.111, only 3.33 seconds after activation**, while the test continued for more than 30 seconds. There were 55 each of `NATIVE_TIMER_CANDIDATE` and `RECORDER_SIGNAL_OUTSIDE_FOOTER` (many are message-list dates/descriptions, not recorder timers), 55 each of `CAPTURE_ATTEMPT`/`CAPTURE_RESULT`, 53 `BIND_ATTEMPT`, 37 each of `ROUTE_VOICE`/`FOOTER_SAMPLE`, and 36 `VOICE_GEOMETRY` events. The lack of subsequent detailed events is caused by the probe's own budget, so it **must not be interpreted as the native end/restore code never being reached**.

The independent `WaEnhancerX/GlassState` stream did continue: three accepted `RECORD_START_SIGNAL` events at 16:18:55.918, 16:19:10.359 and 16:19:16.119, with `startToMeasuredMs` of 8/9/9 ms for their first voice geometry, but **zero** `RECORD_END_SIGNAL` and **zero** `NORMAL_RESTORED` entries. This strongly directs investigation toward native recorder-exit visibility/routing or an input route that never becomes eligible. These traces do **not** measure actual on-screen glass-pixel latency; the pane can be live while WhatsApp's native backing still covers it. At the beginning of the sample, `ROUTE_VOICE` already selected visible `voice_note_stub` while `input_layout` was also visible, before any native start signal captured in this session. This raises a **hypothesis**, not a proof, of voice-route misclassification of a persistent stub. `TOP_CONTINUITY` still shows `list=128`/`anchor=128` and `stable=128` even when `status=0`, supporting continued investigation of the top list inset; the present diagnostic patch does not alter UI layout.

The next diagnostic-only branch `diag/glass-probe-signal-budget-20261031` is published as **review-ready PR #113**, targeting `master`, without merge or workflow dispatch. It adds pure-Java `GlassProbeBudget` with tests: limit noisy candidate/discovery/bind events to eight per event type per minute; sample a given capture view at most once every 1.5 seconds; suppress an unchanged same-view event for 2 seconds, while immediately recording changed geometry/route/state; and reserve the final 150 of 450 global slots for recorder, composer and restore transitions. The logging gate remains `log.tag.WaEXGlassDiag=DEBUG` and the emitted priority remains INFO. No WhatsApp hooks, UI classes, shader, recorder state machine, preference, privacy access, or layout geometry are changed. Local checks pass: `tools/test_glass_probe.py` (compiled Java simulation), `tools/test_conversation_glass.py` (20 cycles with `-XX:-UsePerfData`), `tools/test_app_only_runtime.py` (4 tests), and `git diff --check`. Android Gradle compilation requires JDK 21 and physical tests await a new APK. Required next evidence: a new APK incorporating this sampling patch, an ~15–30 s single-window capture containing at least one **cancel without leaving the same chat**, and verification of `RECORDER_SIGNAL`, `RECORDER_WAKE`, `INPUT_GEOMETRY`, `VOICE_RESTORE_*`, `PANE_COMMIT_*`, and live capture after both start and cancel. If no end/restore logs occur even with the reserved budget, inspect parent visibility transitions and the `onRecorderSignal` `isRecorderAnchor`/`isAncestor(footer, changed)` gates; consider the persistent `voice_note_stub` route during normal input. All of these remain Work-side functional investigation topics rather than changes in this diagnostic PR.


## Functional composer reconciliation — 2026-10-31

Branch `fix/composer-functional-reconciliation`, based on `master@c1c1b0a9` (PR #113). The user-authoritative baseline is **broken written reply**, delayed voice backing, residual-stub routing after native exit, and oversized input until navigation. Prior live-draw observations do not establish visual correctness. See [the diagnostic and implementation handoff](docs/HANDOFF_WAEX_REFACTOR_DIAGNOSTICO_2026-10-31.md).

The composer pane no longer participates in native footer measurement; it retains zero measurement/layout dimensions and follows native draw bounds. Layout-derived routing prefers measured draft, usable editor, then stub; same-epoch native events coalesce a reconciliation wake. Quote ownership follows the draft tree rather than vertical sort, restored input includes the quote envelope, structural backing removal preserves padding, and mic placement is scoped to the active recorder and constrained against controls. Only the list host extends into the known top safe strip; header controls remain below the camera and move upward by 2 dp of spacing. Original host identity owns restoration.

PR #109 mitigation keeps a stable single canvas factory per row and promotes a secondary only when a complete native draw displaces the incumbent. Independent simultaneous live factories on one row remain deferred. PR #113 sampling preserves changed capture/presentation state and reserves semantic mode/restore events separately from repetitive geometry. No optics or shader change.

Review covered native measurement feedback, stale epoch callbacks, quote alpha restoration before geometry, background-induced padding changes, replaced list-host cleanup, and secondary-factory cache ownership. Source-level corrections do not constitute Galaxy acceptance. Native controller methods for distinguishing send/cancel or paused/resumed states were not resolved; both exits restore through layout reconciliation, and draft transitions follow the same physical owner. Do not claim distinct action telemetry or measured performance improvements.

No device test, APK installation, GPU measurement, merge, or workflow dispatch. The repository release workflow remains workflow_dispatch-only.

Validation: JDK 21 / Android SDK 36 local Java compilation passed. The full Android unit suite passed 508/508 after restoring the binary PGM fixtures byte-for-byte from Git (Windows autocrlf had expanded their headers; fixture expectations were not changed). Subsequent focused composer/recorder/ledger tests passed. `tools/test_conversation_glass.py`, `tools/test_glass_probe.py`, and `git diff --check` passed. `tools/test_app_only_runtime.py` with UTF-8 passed three tests but its unchanged SecurityHarness failed `forbidden operation accepted`; this separate security harness is not reported as green. Initial online Gradle dependency resolution failed DNS; cached offline resolution succeeded. No dependencies or test expectations were weakened.

Published review-ready PR #114: https://github.com/igorcv88/WaEnhancerXCommunity/pull/114 . Final source Java compilation passed after review fixes; 26 focused unit tests passed in addition to the earlier 508-test full suite. No merge or Actions dispatch.

## Composer finishing from physical evidence — 2026-10-31

Branch `fix/composer-draft-finishing-20261031`, based on actual `master@9e0f342b` (merged PR #114, including analyzed `08b451be`). No related open PR was returned by the public repository API at preparation time. Publication is authorized, but HTTPS push preflight fails with `could not read Username`; the GitHub connector is unavailable in this session. No PR was created, merge performed, or workflow dispatched.

Changes preserve the existing single decoration-only composer pane and native playback/send/cancel controls:

- Prefer the measured draft independently of temporary editor descendants. Keep its committed geometry through a bounded 700 ms same-owner reconstruction gap; expiry remains sampled even without another layout. This is visual ownership, not inferred native pause/resume semantics.
- Reserve semantic composer backgrounds before generic discovery, rearm reconciliation on replacement, and restore only the exact transparent drawable owned by that view. Clearing remains gated on the live pane.
- Clear a compact noninteractive player wrapper only when the known visualizer, elapsed label, playback action and plain backing match together. Apply reversible draw tint to the exact waveform, strict composer emoji IDs and the small noninteractive recording mic; the Android privacy indicator is outside this hierarchy.
- Apply quote palette synchronization to voice and input, clear eligible audio quote wrappers, and use a bounded asynchronous dominant-colour sample of the displayed quote surface for contrast. Stale position, dimensions, footer, quote identity, generation, epoch and material callbacks are rejected. Name colour starts from its original hue, secondary text from the dynamic content colour.
- Extend bitmap-backed wallpaper using its original source projection into the underlay. Native view geometry and status/cutout handling are unchanged; tiled, mirrored and custom renderers retain the native fallback.

Local validation: `tools/test_composer_finishing.py` passes five reconstructed-owner cycles, bridge expiry/removal, sparse-glyph colour sampling and dynamic secondary contrast. `tools/test_conversation_glass.py`, `tools/test_glass_probe.py`, and all four `tools/test_app_only_runtime.py` tests pass. Java syntax parsing and `git diff --check` pass. Android compilation was attempted with `:app:compileWhatsappDebugJavaWithJavac --offline` but stopped before configuration because Gradle 8.14.5 is not cached and the wrapper download is unreachable. Syntax parsing is not Android type checking. No APK, GPU/performance or device acceptance claim is made.

Compatibility limits: the supplied log does not identify the exact paused-player backing resource/drawable. The structural match deliberately fails closed for unsupported native hierarchies, so black-player removal still requires Galaxy confirmation. Waveform draw hooks and emoji IDs also require native-version confirmation. Dominant sampled surface colour is an approximation on patterned backgrounds, not a per-pixel contrast guarantee. Non-bitmap wallpaper fallback may retain the y=128 gap. No native methods proving pause/resume or send/cancel were introduced. Existing aggregate jank numbers are not attributed to these changes.

Galaxy acceptance: repeat paused-draft leave/reentry at least five times, with and without audio reply; check one contour, no black player/corners and readable waveform/quote. Resume/pause/delete and verify native hit targets and original input dimensions. Open/cancel written reply ten times in the same chat. Exercise keyboard, chat switch and theme change for the dynamic palette. Scroll to the top and verify aligned wallpaper, header overlap and cutout. These checks remain pending; publish the preserved commit as review-ready once authenticated GitHub access is available, without merge or manual Actions.

## Post-PR #115 native backing and wallpaper cover — 2026-10-31

Base verified remotely: default branch `master@538729a96ea8909d1a23abb28d503f73af15ad51`, merge of PR #115 (`67f7a5629822302f342a1d5232d008a6f738742c`). The report's intermediate `224763dc` / `f0d1c59b` were not assumed to be the integrated HEAD. No related open PR was found. Work is isolated in `fix/composer-native-backing-cover`; the previous local finishing branch and its untracked files were left untouched.

The physical diagnosis supersedes any claim that the pane disappears: the existing live capsule is covered by native opaque drawing. This patch does not change pane count, Z, geometry, optics, header or navbar layout. `ComposerBacking` owns background, eligible foreground and background tint by exact View/property identity. Known structural owners and exact-bounds empty siblings are reconciled after native background/foreground/tint changes, coalesced to the next frame independently of bounds. Unknown foreground drawings and interactive/content siblings are retained. Overrides are installed only behind the existing LIVE gate, and restored on route change, suspension, disable or replacement only if still owned. Native reassignment becomes the new restoration value. Ripple fill removal clones the drawable, clears only supported fill leaves, and preserves ripple mask, state, level and hotspot bounds; unknown content trees fail closed.

Both draft and compact audio routes resolve a unique visible semantic waveform inside a recognized footer audio tree. Player selection requires waveform, elapsed label and playback control, excludes delete/send/Resume-bearing ancestors and requires containment in the committed capsule. The former 65%-height rejection is removed. The exact `voice_note_draft_stop_btn_v2` gets fill-only ripple treatment. Waveform tint uses `dispatchDraw` for native ViewGroups and `onDraw` for leaf views, leaving native children, playback, seek and listeners intact. There is no second capsule or replacement waveform.

Wallpaper coverage now derives an isotropic cover matrix from the bitmap's effective native projection and measured underlay target. The same matrix paints the continuity underlay and a reversible wrapper in the native bitmap slot, so the overlap does not use a different zoom. It draws the existing bitmap directly: no CLAMP border replication, bitmap copy, per-frame bitmap processing, or new frame listener. Bitmap slot replacement, suspend/detach and feature disable restore conditionally. Non-bitmap, tiled/mirrored, skewed or anisotropically transformed sources keep the native fallback; their top coverage remains unverified.

The exact input-grey emitter remains unidentified by the supplied evidence. An opt-in `WaEXGlassDiag` footer probe arms only for resolved voice exit, quote removal or IME appearance. It takes one snapshot (up to 32 nodes) and observes property changes for 1.5 seconds, with independent per-minute quotas (40 deduplicated gates, 48 property events, 128 nodes). It logs only resource/class/parent/bounds/Z/child order/alpha and drawable/tint identity, never text, contacts, audio or conversation pixels. No general colour-based deletion or per-draw subtree sweep was added. Unsupported custom onDraw backgrounds and unknown native waveform IDs may still need a device-specific adapter; this is an explicit compatibility limit, not a claimed visual fix.

Validation performed locally: `tools/test_composer_backing.py` passes cover/crop cases (portrait, landscape, inset, pre-cropped and IME-height targets), ownership/reassignment/nullable tint restoration, same-bounds rebind coalescing and player acceptance/rejection policy. Existing `test_composer_finishing.py`, `test_conversation_glass.py`, `test_glass_probe.py` and all four `test_app_only_runtime.py` checks pass. Probe source-contract checks now include the extracted backing helpers and their privacy/window bounds. Java syntax parsing and `git diff --check` pass; syntax parsing is not Android type checking.

Android compilation was attempted with `./gradlew :app:compileWhatsappDebugJavaWithJavac --offline`: it stopped before project configuration because Gradle 8.14.5 is not cached and its download fails with `Network is unreachable`. This host has JDK 17, whereas the app requires JDK 21; no configured SDK 36 or device was available. New Android instrumentation tests cover ripple fill/mask, clicks/padding, native background/foreground/tint rebinds, preserved seek children and synthetic native/underlay pixel continuity plus conditional wallpaper restoration. They are **not executed** here. Test-only JUnit/AndroidX runner dependencies and the instrumentation runner are configured; no release runtime dependency was added. On an Android-equipped machine, compile locally, run the host checks and `:app:connectedWhatsappDebugAndroidTest` (no CI dispatch).

Galaxy acceptance remains required: cold-open colour wallpaper; app switch/resume with IME open/closed; record/pause/resume/pause/reenter draft; exercise play/seek/Resume/delete/send; cancel audio then open keyboard; open/cancel written reply; repeat rapid transitions with scroll and suspend/resume; disable/re-enable glass. Compare the three reported failures before/after and verify ripple, touch targets, one unchanged contour and no cancellation stalls. No APK/device/GPU acceptance or performance improvement is claimed. Publish review-ready to master as authorized; do not merge or dispatch Actions manually.

## PR #116 follow-up: voice input backing and focused mic inventory — 2026-10-31

Base: `master@0ba2863` (merged PR #116), isolated branch `fix/composer-voice-native-backing-20261031`. The user's build preserves full-screen wallpaper coverage, but the voice recorder still paints a black stripe, a gray original input background sometimes covers the glass, and re-entered drafts can display incompatible geometry. This patch deliberately leaves wallpaper projection and route/geometry algorithms unchanged.

The on-device `WaEX_PR116_20261031_213240.log` gives a concrete native backing cause. At 21:32:14.404 `ROUTE_VOICE` selects `voice_note_draft_layout_v2` while PR #116's voice-entry handler immediately emits `INPUT_BG_RESTORED` on still-visible `input_layout` (`0x7f0b1a20`), repainting its opaque `3Xk`. Later `COMPOSER_BACKING_NODE` shows `input_layout` still SHOWN with opaque `3Xk` even though its `input_layout_content` child is INVISIBLE. On another re-entry, the same holder carries a native `GradientDrawable` and expands to 313 pixels. This explains the stripe without requiring a speculative mic-ID hide. There are no crash events in that sample.

Changes made:

- Stop restoring `inputBacking` on voice route entry. Once the glass pane has live captured content, clear the still-shown, separate `input_layout` structural background on sampled voice frames, preserving the native view, editor children, hit targets and recorder functionality. Only clear it when the recorder is not a descendant of that holder.
- During temporary live-capture/geometry revalidation in normal input mode, retain existing background ownership while the composer pane remains visible, rather than restoring an opaque input backing on every failed live check. Genuine pane disable/suspension still restores native ownership.
- Clear the named `voice_note_draft_preview_v2` structural fill under live glass in the recorder's own backing owner, retaining its timer, waveform and playback controls. The visual result for all WhatsApp variants remains unverified.
- Add opt-in, privacy-safe `COMPOSER_VOICE_ROOT`, `COMPOSER_VOICE_INPUT`, `COMPOSER_VOICE_NODE` inventory scoped to the selected recorder subtree, covering the red mic candidates and player wrapper missed by the 32-node general footer walk. It logs resource IDs, parent, bounds, visibility, drawable and image tint metadata, but no text, contact or audio content. It runs only with `log.tag.WaEXGlassDiag=DEBUG`, at most four distinct snapshots per minute, 160 examined nodes and 34 selected nodes per snapshot. `VOICE_MIC_FILTER`, `VOICE_MIC_UNRESOLVED` and `VOICE_MIC_INTERACTIVE` record whether the existing mic tint selector found a safe leaf; it does not hide any unverified element.

Host checks: `tools/test_glass_probe.py`, `tools/test_composer_backing.py`, `tools/test_composer_finishing.py`, `tools/test_conversation_glass.py` and all four `tools/test_app_only_runtime.py` cases pass; two changed Java files pass Java parser syntax validation, and `git diff --check` is clean. These are not Android compilation, runtime GPU validation or device acceptance. A real `:app:compileWhatsappDebugJavaWithJavac --offline` was attempted with cached Gradle 8.14.5. Restricted-network mode could not initialize Gradle; after approved execution outside that namespace, Gradle configured the Android project but blocked task creation because this host has only Java 17, not the required Java 21 toolchain. Thus no Android type check/APK is claimed. Android SDK 36/device readiness also remains unverified.

Next Galaxy session: with the new debug APK installed, set `log.tag.WaEXGlassDiag=DEBUG`, open a conversation, record/pause/resume/pause, leave/re-enter a paused draft twice and close a reply; capture `WaEXGlassDiag:I`, `WaEnhancerX/GlassState:I` and `AndroidRuntime:E`, including `COMPOSER_VOICE_*`/`VOICE_MIC_*`. Compare recorder-tree IDs and backgrounds for live vs paused vs re-entered states, then turn the property back to INFO. Verify the black/gray stripes, touch targets, timer and waveform in video before considering the PR accepted. A further native adapter may be needed for the red mic and the variable draft geometry; no visual fix for those is claimed. Do not merge or manually dispatch GitHub Actions.

## Post-PR #117 bubble ownership and left-lane recorder probe — 2026-11-01

User-confirmed Galaxy acceptance of merged #117: voice recording, pause/resume, draft re-entry and normal input now keep the same glass geometry; the wallpaper covers the entire conversation. **Freeze those paths**. The remaining red blinking mic is visible above the trash, with a second faint grey `0:00` nearby; the normal white timer remains desired. The prior `WaEX_Bubbles_20261101_011230.log` observed `voice_note_flashing_recording_view` as GONE/0×0, so it is *not* an identified visible target. `VOICE_MIC_*` logs were starved by the general 450-event budget. Never hide the recorder root, timer, waveform or action controls on the strength of that name alone.

Bubble device evidence: one visible `conversation_row_*` can draw a live row-based glass (`canvasOwned=false`, native Fyn mask) and a distinct factory-owned glass (`canvasOwned=true`, not yet live) during the same frame. Eight `canvas-factory-displaced` events immediately promoted new factories; each new binding needs another capture. Replies and other native redraws can repeatedly replace the factory and temporarily repaint WhatsApp's opaque row. This establishes concurrent ownership and replacement as the correction target, not a confirmed shader or live-budget defect. No exact reply-action/frame correlation was in the old log.

Branch `fix/bubble-row-owner-reply-mic-probe-20261101` from merged `master@3decb63` makes two bounded bubble changes:

- A verified row-based owner is retained if WhatsApp replaces the row background with another Fyn drawable while the directional `main_layout` placement is still valid. The existing glass adopts the new native mask, rather than being destroyed/reallocated on every reply redraw.
- A canvas factory drawn over that verified row is deferred instead of evicting its live owner. Its own pending glass remains transparent; its native mask and independent controls are not modified. On actual removal of the eligible mask, the deferred factory's callback is rearmed. When a canvas-owned binding is displaced, try the verified row mask first and promote the next factory only if necessary. Unknown row geometries still fail closed to their existing factory route.

Focused opt-in diagnosis: `ComposerBackingProbe.voiceSnapshot` now examines a bounded lower-left recorder lane through the *entire footer*, including descendants outside the selected draft root, and emits `COMPOSER_LEFT_LANE_NODE` plus summary. Each candidate reports only ID/class, parent, geometry, visibility/alpha, drawable/tint identity, interactivity and compound-icon count; no text or audio is read. Four distinct voice snapshots/minute, 300 visited nodes per snapshot, 64 candidates collected and at most 30 emitted. The new probe does **not** hide an unidentified mic or clock; physical ID/owner confirmation is necessary before adding the third requested change to the **same PR**.

New 26.29 s video `Screen_Recording_20261101_131909_WhatsApp.mp4` records additional defects for the next implementation pass: the sticky date chip appears behind the camera, instead of just below the contact name; audio-with-reply shows tiny dark corners; the quoted preview switches between dark/light appearances; first audio start briefly paints a second grey timer; emoji, attachment and camera glyphs remain too dark. The icon bug has a concrete code candidate: `syncComposerIcons` mirrors the microphone image's foreground tint, which is black on the white action disk, instead of choosing independent white glyphs for the glass input. The quote palette currently samples live colours asynchronously and restores native text on route changes; distinguish text tint from reappearing native quote fills in a targeted log. These secondary issues are **not fixed by this bubble/diagnostic patch**; do not destabilize the accepted compositor geometry while investigating them. Full aesthetic calibration of message blur/rims is deferred until ownership is stable.

Host checks: Java syntax parsed for three touched sources; `tools/test_glass_probe.py`, `tools/test_conversation_glass.py`, `tools/test_composer_backing.py`, `tools/test_composer_finishing.py`, all four `tools/test_app_only_runtime.py` cases and `git diff --check` pass. They are not Android build, AGSL render or Galaxy verification. This host has Java 17, while the Android project requires Java 21. No workflow dispatch, merge or phone installation was performed.

Next: publish one review-ready PR but do **not** merge. Install its test build, set `log.tag.WaEXGlassDiag=DEBUG`, record a voice-with-reply clip long enough to catch blinking mic/grey duplicate timer, and capture process-scoped `COMPOSER_LEFT_LANE_*`, `COMPOSER_VOICE_*`, `VOICE_MIC_*`, `WaEnhancerX/GlassState` and `AndroidRuntime` lines. Validate that message rows remain glass before/after tapping and opening/closing a reply, without force-touch redraw. Use the exact resulting visible ID or narrowly verified draw owner to suppress only decorative red/grey remnants; update this same PR and re-test recorder functionality before acceptance. Do not change the wallpaper or the successful voice/input surface.

### PR #118 recorder-left-lane result and focused fix — 2026-11-01

The user returned `WaEX_LeftLane_20261101_140200.log`, captured with the PR #118 instrumentation. The first recorder snapshot at 14:01:34.827 independently identifies two sibling, noninteractive native leaves in the footer outside the v2 recorder: `voice_note_pulse` (`0x7f0b3c74`, `WaImageView`, 24,2810,141×141, alpha=0 at the blink sample) and `voice_note_info` (`0x7f0b3c70`, `WDSTextView`, 165,2810,252×141, textColor `ff8d9599`). Their shared parent was `232c9cc`. Later `NATIVE_TIMER_CANDIDATE` confirms the old grey `voice_note_info` becomes GONE, whereas the wanted v2 timer is **a different view**, `voice_note_info_v2` (`0x7f0b3c71`, `WDSTextView`, 36,2706,180×144, textColor `fff7f8fa`). The earlier `voice_note_flashing_recording_view` remains zero-sized/GONE and is not the blink owner.

The third requested change is now implemented in `ConversationGlassPanes.layoutRecordingMic`: only while on the active recorder route, find the two exact legacy IDs in the footer, require their types (image/text), shared parent, noninteractive status, placement and bounded size, ensure they are siblings **outside** the v2 recorder, and confirm the separate v2 timer exists. Set only these two decorative leaves to `INVISIBLE` (never `GONE`, which could change geometry), tracking their original visibility for restoration on recorder exit/footer disable. Continue using the existing fallback mic handler only if these guards fail; preserve all recorder controls, active white timer and waveform. `VOICE_LEGACY_INDICATOR_HIDDEN` provides opt-in confirmation. The new static contract test ensures both exact IDs and restoration paths remain present. This completes the **source-side** third item in the same PR; Galaxy screenshot and function acceptance are still required before merging. The frozen voice/input/wallpaper compositor geometry remains unchanged.

### Follow-up PR after #118 merge — sticky date probe

PR #118 was merged at `bfeb3a8` while the device-confirmed legacy mic/timer fix above was still local. Its head was only `d7e4cb7`, so that fix did **not** reach master. The user authorized a fresh PR from merged `master`, carrying the missing fix and a date-label diagnosis. This is a change in publication plan, not a duplicated patch from PR #118.

The user's date-chip symptom appears tied to the accepted edge-to-edge list extension: `extendListToWindowTop` grows the list host under the cutout, while `syncListPadding` keeps ordinary rows below the floating header. A native sticky date overlay may remain anchored at the list's *viewport top*, ignoring padding. This is a **hypothesis**, not verified ownership or an ID. Repositioning the list or the entire header would risk the accepted wallpaper/scroll/input layout, so no date translation is attempted yet.

New `ConversationDateProbe` performs up to three opt-in geometry-only captures per minute, with an 1.8 s cooldown, max 350 nodes in the list-host walk and max 350 in the semantic-only decor walk. It records the first visible list position, safe/cutout top, header bottom, list origin and top padding, plus at most 26 bounded visible TextViews/date-named views near the header (`TOP_DATE_SUMMARY`, `TOP_DATE_CANDIDATE`). It reads no text or accessibility description. The absence of a credible date-labeled View would support checking native list `Canvas`/overlay drawing on the next pass. Use a new APK of the follow-up PR, enable `log.tag.WaEXGlassDiag=DEBUG`, enter a conversation with the chip visible and scroll slowly, then capture those events before deciding a safe reposition. Do not change the existing message-list padding/scroll behavior based on geometry alone.

## 2026-11-01 — Bubble lifecycle, sticky date and one microphone palette

Branch: `fix/bubble-lifecycle-date-mic-palette`, based on freshly fetched `master@f77a6342b766947640152e14823e8aaf1567c34e` (PR #120 merged; PR #119 already integrated). One review-ready PR targets master; no merge, release or Actions dispatch. Read AGENTS.md, ARCHITECTURE.md, existing handoff and the local `WAEX_LAUDO_BOLHAS_DATA_REPLY_2026-11-01.md` before implementation. The attachment's device observations are supplied evidence, not a new device test by this implementation session.

Changes:
- Bubble capture damage now has a separate revision/attempt ledger. Material-region movement, drawable bounds, native mask replacement, canvas host/offset changes and native row rebinds release obsolete recordings and rearm the existing capture/recovery/presentation scheduler. A successful capture that has not actually been drawn explicitly requests a bounded presentation retry, including its deadline after backoff. Budget refusal consumes the current damage attempt instead of causing an idle retry loop. Native text/image/background setters coalesce row damage; no message content is read.
- Deferred factory drawables remain in the native draw-owner ledger but suppress pixels while the persistent row surface owns the bubble. They cannot overpaint it with a native fallback. Removing the primary promotes/rearms the deferred factory immediately; the existing native-row preference and actual-draw displacement checks remain. Disable/detach restores factory behavior. No cached chat bitmap, opaque fallback, new renderer or shader/rim tuning was introduced.
- Only `date_divider_header` receives a reversible additive translation below the measured contact-header bottom and cutout inset, plus 4dp. It retains its native opaque drawable/text styling and native sticky animation baseline. The session's existing pre-draw handles header/rotation changes without adding another observer.
- Only NinePatch foregrounds on `voice_note_draft_quoted_message_frame` and `composer_quoted_message_frame`, associated with the active preview and intersecting a live committed composer, are made transparent. The dedicated owner restores only its installed replacement and records later native replacements. Generic composer backing cleanup delegates these two foregrounds exclusively to that owner. Media, quoted_color, cancel controls, backgrounds, clipping and reply geometry retain their established paths.
- Composer controls, waveform and reply text/close now share one cached ColorStateList derived from the effective microphone image tint/filter and state. Native rebind setters trigger the existing coalesced footer reconciliation. There is no composer surface sampling, contrast calculation or material-content-color fallback. A temporarily absent mic preserves the last reference; an exposed mic whose glyph color cannot be read uses the explicit white current-profile glyph style with the existing bounded report mechanism. This compatibility fallback needs device confirmation for unsupported mic drawable implementations. Native tint/text state lists are restored conditionally by installed identity.
- Existing opt-in diagnostic mode adds separate bounded lifecycle/presentation event quotas with technical identity, region, capture revision, budget and first-draw delay only. No permanent logging or conversation content/pixels.

Preserved scope: accepted recorder routing/geometry and gestures, player/Resume backing and ripple, input backing reconciliation, wallpaper projection, red legacy microphone suppression, black-strip fixes, header/navbar geometry, and optical shader appearance. The sticky date translation is the only new header-adjacent layout adjustment.

Local validation (passed):
- `python tools/test_bubble_lifecycle.py`: executable host-JVM tests for initial capture, same-size geometry damage, 100 rebind/recycle epochs, budget refusal, presentation deadline/rearm, native owner ledger, repeated/animated/rotated date placement and conditional restoration, and shared microphone palette changes. Supplemental source-wiring assertions are explicitly not device tests.
- `python tools/test_reply_foreground.py`: executes the production reply ownership helper with minimal property-only Android stubs; verifies exact IDs/type guard, idempotence, retention, detach/disable restoration and later native assignments. It does not emulate NinePatch drawing/layout.
- `python tools/test_conversation_glass.py`, `python tools/test_composer_backing.py`, `python tools/test_composer_finishing.py`, `python tools/test_glass_probe.py`: all passed. The historical finishing suite still exercises the standalone sampling/contrast helper, which this compositor no longer calls.
- Java compiler syntax parsing of all 10 modified/new production Java files and `git diff --check`: passed. Syntax parsing is not Android type checking.

Blocked validation: `./gradlew :app:compileWhatsappDebugJavaWithJavac --offline` cannot bootstrap the uncached Gradle 8.14.5 distribution in this environment (download/network unavailable). No APK or full Android compilation/instrumentation result is claimed. No Galaxy S25 Ultra was connected; visual correction and performance acceptance remain unverified.

Required Galaxy acceptance before merge: cold-open messages without tapping, slow/fast scroll and recycled replies/media; repeat reply/audio/IME transitions and confirm every visible bubble reaches live presentation without transparent holes or native overpaint. Check the opaque sticky date below the contact/camera in portrait/landscape and during sticky animation. Exercise text reply and recorded/paused/resumed audio reply, cancel/reenter and toggle the feature: no black tips, stable mic-matched foreground, native media/close/play/seek/resume/delete/send and ripple intact, latest native values restored on disable. Change microphone state/theme and verify the same effective color reaches emoji/camera/attachment/reply/waveform. Recheck all frozen recorder/input/wallpaper/red-mic/black-strip scenarios. Use opt-in lifecycle diagnostics only if a hole remains; unsupported native draw ownership and unreadable mic styles remain device compatibility risks. Do not claim device acceptance from host tests.

### PR #122 independent follow-up review — 2026-11-01

The independently inspected PR #122 diff and all six targeted host tests passed before fetching its completed Codex review. The review had one actionable P2 finding: `captureBehind()` changed a nonempty nested `InsetDrawable`/`LayerDrawable` factory's intentionally smaller bounds to the entire row dimensions. The fix synchronizes host width/height only when `host.getBackground() == this`; nested, image-owned and canvas-owned children keep their container-assigned bounds. A host source assertion guards the condition. This preserves direct row background pre-seeding on first pre-draw without stretching native bubble masks.

Independent review additionally found that some stateful microphone drawables have no current child. Both the footer fingerprint and effective mic palette now null-check `Drawable.getCurrent()` before reading its filter; existing white-profile fallback and single-source mic tint policy remain. No new GPU sampling, independent contrast calculation or colour policy is introduced.

The companion PR #121 (`fix/merged-review-followups-20261101`) was based on the same `master@f77a634` and fixes shared header/recorder clip ownership plus preview SemVer. Its `ConversationGlassPanes.java` code changes auto-merge with PR #122; the append-only `handoff.md` sections are reconciled in the integration commit documented below. This follow-up does not implement upstream porting; the separate source audit guide from #121 records porting candidates and blockers. Galaxy acceptance remains pending.

## Post-merge review audit and current upstream verification — 2026-11-01

Base `master@f77a634` after #120 merged. Active branch `fix/merged-review-followups-20261101`, intended for a new, independent review-ready PR; no merge or Actions dispatch authorized. At the initial remote check there were **no open PRs**, so no Work implementation of the separate bubble/date/reply report had been published; this does not indicate whether Work has an unpublished local diff. The Galaxy user confirms the recorder, normal input, wallpaper, removed red blinking microphone and black stripe, so these behaviors must remain frozen.

Merged PR review threads #69–#120 were inspected. Relevant still-present independent findings:

- #120 (`4437051084`): manually built signed preview `versionName=0.0.N-prNUMBER-SHA` parses as zero in both `UpdateChecker` and `ChangelogActivity`, producing false upgrade offers. The manual workflow now uses `0.0.N+prNUMBER.SHA`, for which both installed-version normalizers remove the `+...` metadata. The preview `versionCode` continues to be computed separately; this change does not promise compatibility with every future beta's Android versionCode.
- #114 (`4433138228`): header's `topClipFlags` and recorder's `recordingClipChildren/recordingClipPadding` independently snapshot overlapping ViewGroups; releasing them in different orders can restore `clipChildren/clipToPadding` incorrectly. `ConversationGlassPanes` now records each group's original flags once, with distinct weak header/recorder owner sets; only the final release restores native values. Native view geometry, clipping target selection and recorder content are unchanged.

Previously reported #113 capture-probe event sampling already emits changed draw/live/geometry signatures (covered by `tools/test_glass_probe.py`); #96's obsolete spoof settings are absent; #97's Lite Mode font fallback is present. #107's deferred factory rearm had a later follow-up. #102/#104/#105 had subsequent compatibility repairs. #118's deferred Canvas factory after detach and #115's written-reply palette reactivation may still be valid but directly overlap the *separate ongoing Work request* for the bubble/reply lifecycle: do not commit parallel changes to those areas until its diff has been inspected. #91 navigation indicator and #100 bright-backdrop optical issues require device/visual judgment and must not be changed opportunistically. Unresolved review thread state alone is insufficient proof of a current bug.

The upstream report at `docs/UPSTREAM_AUDIT_AND_GLASS_REVIEW_2026-10-31.md` has a dated 2026-11-01 status addendum. GitHub compares show **zero new commits** on `Dev4Mod/WaEnhancer` since `36c22aed` or on `WaEnhancerX/WaEnhancerX` since `8062ecda`. Community has 36 commits from the old #106 report baseline to merged #120. The original Dev4Mod ledger covers 77 commits (74 non-merges); the maintained X section is a source-checked *selection*, not a full X history ledger. Cloud's comprehensive porting pass must inspect remaining X commits as well as the older 2026-10-06 audit and test candidate resolvers on actual WA/Business APKs before declaring new version support.

Validation for this branch: `tools/test_preview_version.py`, `tools/test_conversation_glass.py`, `tools/test_glass_probe.py` and all four `tools/test_app_only_runtime.py` tests passed; Java syntax parser passed for `ConversationGlassPanes.java`; `git diff --check` passed. Shared-clip checks in the current Python harness are *source-contract* checks, not an Android UI test. Full Android/JDK21 build, runtime/recorder toggle order and release-updater device behavior remain untested. No signed APK produced.

Next: publish the focused PR review-ready without merging; check Work's PR status again before integration, avoid cherry-picking its overlapping bubble/reply changes, and validate clipping toggle sequences and the preview update UI on a signed, manually built Galaxy test APK.

Publication history: **PR #121** (https://github.com/igorcv88/WaEnhancerXCommunity/pull/121) was opened review-ready from `fix/merged-review-followups-20261101`, originally based on `master@f77a634`. Its code/audit commit was `59351c116be5e3b6822c0c9fbf528bb5bd7788c7`. At initial publication, the separate Work bubble/date/reply PR had not yet appeared; PR #122 was published afterward. PR #121 has since merged into master.

## PR #122 merge reconciliation with merged #121 — 2026-11-01

After #121 merged, `master@422b4f6` and open #122 (`99fd63ba`) had one text conflict in this append-only handoff. Both technical narratives above are preserved in this file, and the old publication-state sentence is now labeled as history. The shared `ConversationGlassPanes.java` implementation combined automatically without manual code changes, retaining #121's shared clip ownership and #122's mic-driven palette, reply-frame and date behavior. This branch incorporates the updated master as a normal merge commit, with no history rewriting or master modifications. The upstream porting audit in `docs/UPSTREAM_AUDIT_AND_GLASS_REVIEW_2026-10-31.md` also remains in the merged tree.

Run focused host tests and `git diff --check` on the merged tree before PR #122 merge; the independent review and Codex P2 nested-bounds fix already landed in #122. Android/Galaxy runtime acceptance is still required. No manual Actions run or release is authorized by this integration.

## Device review follow-up — bubble retention, mic-disc palette, disabled header actions — 2026-11-01

Branch `fix/bubble-stability-mic-disc-palette-20261101` from `master@7bce51b` (#123 merged). Galaxy review of the build containing #121/#122/#123: recorder reply corners **fixed**, sticky date below the header **fixed**. Remaining:

1. **Bubbles applied on open, then destroyed and rebuilt on any scroll or recording start.** Source cause: `GlassMaterialDrawable.invalidateCapture()` always calls `releaseLive()`, so every damage signal presented transparent frames until the next capture. Several signals do not change what lies behind the bubble: `rowContentChanged` (any `setText`/`setImageDrawable`/`setBackgroundDrawable` inside a bound row: ticks, timestamps, thumbnails), canvas offset moves inside the same row, and same-size `onBoundsChange`. These now use `damageCapture()` (epoch damage + capture demand, **no release**): the previous recording stays on screen until the new one is published synchronously by `LiveBackdrop.capture`. Host change (`rowRecycled`), owner change, resize, material region, mask rebind and factory promotion still release. Budget refusal, off-screen and capture-not-ready paths are unchanged; if flicker persists, the next trace must show which `release-*`/`UNBOUND canvas-factory-displaced`/`BUDGET_REFUSED` events precede it.
2. **Adaptive colour followed the black microphone glyph.** The reference is now the action button's **disc fill** (`conversation_entry_action_button` and up to two descendant levels): background tint list for the current state, then ColorDrawable/GradientDrawable/ShapeDrawable fill through selectors, layer (ripple mask skipped) and inset/wrapper drawables; first colour ≥50% opaque (`MicColorSource.selectDisc`). Unknown keeps the last reference (white initially). The glyph colour-filter capture added in #123 is removed (the existing `setColorFilter`/`setBackgroundTintList` observers still trigger resync). Emoji/attach/camera, waveform and paused-recorder controls already follow `palette.color()`.
3. **Call/video/overflow turned grey only while recording.** WhatsApp disables them during recording. While disabled, header action ImageViews (or `ActionMenuItemView` compound drawables) get a state-independent tint equal to the contact title's current text colour; the native tint returns when enabled again or when the header is switched off. Enabled state and clicks are untouched. If WhatsApp also lowers view alpha, a `header-action-disabled-alpha` diagnostic is reported (tint cannot undo alpha).

Validation: `compileWhatsappDebugJavaWithJavac`, `compileWhatsappReleaseJavaWithJavac`, `testWhatsappDebugUnitTest` 70 suites / 517 tests pass (new `BubbleCaptureRetentionTest`, revised `MicColorSourceTest`); `tools/test_bubble_lifecycle.py` updated to the disc contract and passes; 9/10 Python checks pass (`test_glass_rim_contrast.py` fails identically on master). No device run.

Galaxy checks: scroll 30+ messages and start/cancel a voice note — bubbles must not flash transparent; emoji/attach/camera/waveform/paused play+dot follow the white disc; call/video/overflow stay white while recording and become native again afterwards; switching Liquid Glass off restores native tints.

## PR #128 device-log follow-up — bubble presentation feedback — 2026-11-01

The Galaxy owner installed the manually built PR #128 preview `0.0.39+pr128.fd347cd6` (versionCode `58001`) and **confirmed that all adaptive colours, recorder controls, header actions, reply and date are now correct**. The sole reported failure remains bubble glass disappearing/reappearing on scroll or composer/voice movement. Earlier recordings were from an older release or contained no events; the subsequent `WaEX_Bolhas_Final_20261101_201240.log` contains 4,856 lines, including 2,289 target events from 20:12–20:13 local time. Old `AndroidRuntime` OOM lines refer to another application's 2026-10-29 process and are not attributable to this preview.

The active window log contains 519 `REVALIDATING->LIVE` transitions for bubbles, 108 `target-invalidate` events and 31 `soft-row-content` events **within the capped 240-entry lifecycle probe sample**, plus 87 `PRESENTING_TRANSPARENT` states from distinct, unadmitted temporary factory wrappers. The sample's 44 `release-INTENTIONALLY_RELEASED` events are on new, uninitialized/unassigned wrappers (`row=none`), not proof that the row-based live recording released. Two real `UNBOUND canvas-factory-displaced` events remain on scrolled text/image rows; they are independent guarded recycling signals, not evidence for the much more frequent loop. Row-based captures consistently reach `RECORDED` with display lists and many `PRESENTING_LIVE` reports. The log establishes excessive recovery transitions but not a pixel-level guarantee of the user's observed flicker.

Source cause of the repeated recovery transitions: PR #128 softened `rowContentChanged` to `damageCapture("row-content")`, which preserves live pixels, but its `watchBubble()` callback still unconditionally executed `presentation.rearm()` and `recovery.revalidate()` on **every** soft damage signal. Native text/image updates could therefore cancel the native presentation backoff, force `target.invalidate()`, then provoke further row updates, repeatedly moving the recovery state from `REVALIDATING` to `LIVE` even though pixels were never released. The focused follow-up marks drawable capture demand as **hard vs soft**: `invalidateCapture` requests a hard epoch and retains the previous recovery/presentation reset; `damageCapture` requests only a scheduled recapture, preserving the prior presentation deadline and recovery state. First bind and genuine host/size/mask/region resets still rearm, and the native factory/ledger, budget, opacity/optics, capture ordering and all already accepted chrome remain untouched. No opaque fallback or speculative cache of a different conversation is added.

Validation in the present host container: `tools/test_bubble_lifecycle.py`, `test_conversation_glass.py`, `test_glass_probe.py`, `test_composer_backing.py`, `test_composer_finishing.py`, `test_reply_foreground.py`, `test_app_only_runtime.py` and `git diff --check` all pass. `BubbleCaptureRetentionTest` adds a soft/hard demand wiring regression. Full Gradle/Android compile and the Android GPU/device rendering cannot be verified here (host JDK 17, required JDK 21/SDK 36 unavailable). The PR must remain review-ready and unmerged; do not dispatch the manual Actions workflow. Next Galaxy build from PR #128 HEAD: verify that slow/fast scroll and start/pause/cancel recording no longer repeatedly remove row glass, then gather the same bounded probe only if holes remain. Separately investigate rare `canvas-factory-displaced` cases only if this follow-up does not resolve the visual report.


## Shared wallpaper bubble prototype — 2026-11-02

Branch `fix/shared-wallpaper-bubbles`, clean worktree from updated `master@356c10a3` after #128 and #124–#127 merged. Existing unrelated open PR #129 only removes accidental Python bytecode and records merge history; it was not modified. The attached `LAUDO_WAEX_BOLHAS_ARQUITETURA_COMPARTILHADA_2026-11-02.md` was read from the supplied local file. Earlier scratch experiments and the prior worktree were not overwritten or imported. One new review-ready PR; no merge, release or Actions dispatch.

The current failure is not treated as another retry/budget tuning problem. Text rows now have an isolated wallpaper bitmap producer and lightweight consumers, with native presentation until source/material readiness. A static wallpaper's identity/generation, projection, dimensions and blur key share one preparation across all text rows; row movement is absent from that key. Preparation uses a worker-owned HardwareRenderer/ImageReader and a bitmap-only RenderNode, with no root/View drawing and no conversation content. A hardware bitmap is published only to the matching epoch. The worker queue is coalesced per producer; failures keep native and do not retry continuously. Full-resolution admission estimates six RGBA buffers under 128 MiB rather than silently reducing quality. Actual vendor GPU/memory cost is unmeasured.

`WallpaperProjection` exposes a read-only source/matrix snapshot; existing continuity draw behavior remains. The OneMate optical uniform block is extracted verbatim into `KyantLens.configure`, reused by the lightweight consumer; shader source and approved chrome values are unchanged. Each consumer has a native Fyn alpha mask, cached compiled shader and matrix-only scroll sampling. No new `LiveBackdrop`, `captureBehind` or per-row `LiveBudget` admission occurs on the active bubble path. The old factory capture hook is no longer installed; its replacement passes native factory rendering through except the verified outer envelope of a row whose shared material has already drawn. A scoped mask guard preserves factory output when rendering the original silhouette. Failed/unknown paths draw native rather than replacing a bubble with empty pixels. Rebinding/disabling restores only an installed wrapper, never an obsolete native assignment.

Scope is intentionally the report's first text-row prototype: API 33+ OneMate, exact `conversation_row_text`, measured side/geometry, Fyn and supported full-coverage immutable bitmap projection (mutable/stateful/tinted sources retain native). Other message layouts and unsupported/animated sources remain native; this is not a completed media/audio rollout. Native text/checks/touches stay unchanged; bubble side switches and explicit tint overrides remain, with no new fixed color. Composer/input/recording/header palette, reply corners, date, red mic, wallpaper continuity and navbar are unchanged. The older capture implementation remains for other surfaces and historical helpers, but cannot receive new bubble bindings.

Local validation:
- `tools/test_bubble_lifecycle.py` passes, executing revised `BubbleCaptureRetentionTest` methods through host assertions: 100 row moves without source invalidation, late worker rejection after source change/release, failed-source readiness, uniform cover, missing inset rejection, anisotropy rejection, RTL and 90-degree rotation. Supplemental source assertions verify isolation, native failure behavior and no per-row capture/budget route.
- Existing `test_conversation_glass.py`, `test_composer_backing.py`, `test_composer_finishing.py`, `test_glass_probe.py`, `test_reply_foreground.py` pass. Historical sampling helpers remain tested but are not reintroduced into the accepted compositor.
- New source/consumer/projection classes plus the actual KyantLens compile against an Android API 35 jar, with narrow stubs only for unrelated project classes. This verifies Android API signatures but is not a full application build. All 10 changed/new runtime Java files pass javac syntax parsing; `git diff --check` passes.
- Attempted Debug/Release Java compilation through Gradle is blocked before configuration: uncached Gradle 8.14.5 download fails with network unreachable. No APK, full Gradle unit suite, GPU rendering, timing or Galaxy acceptance is claimed.

Device next step: manually build this PR, open static colorful wallpaper with incoming/outgoing TEXT rows without tapping, verify visible body/tail and native fallback, then scroll >30 rows. Enable bounded diagnostics only if needed: SOURCE_READY, SOURCE_INVALIDATED, BUBBLE_BOUND, BUBBLE_FIRST_PIXEL_PRESENTED, BUBBLE_NATIVE_RETAINED/SOURCE_UNAVAILABLE. A draw marker is not final compositing proof. A static wallpaper must not reprocess during scroll. Test ownership/native factory overlap, changed contact/wallpaper/orientation, theme/side toggles, suspend/resume and all frozen composer transitions. Hardware-buffer delivery, actual native Fyn/factory geometry, unmodeled wallpaper overlays, tail/rim shape and GPU cost remain compatibility risks. If a source is unsupported it should visibly retain the original bubble, not claim glass. Only after this evidence should phase C extend the consumer to media/audio and adjust aesthetics against the reference. No request for another diagnostic package is needed before testing this prototype.

### PR #130 review follow-up — 2026-11-02

Review of `218a094` found: (P1) shared consumers recomputed the BitmapShader matrix only in `draw()`, while RecyclerView scrolls by RenderNode offset and replays display lists, so the sampled wallpaper region could stay at the old position; (P1) the factory hook wrapped every result in `BubbleFactoryDrawable` even with glass off; (P1) any missing frame (`syncAndDraw` not delivered, `acquireNextImage()==null`) was recorded as a permanent `failedRevision`; (P2) jobs of a released chat still ran on the single global worker. Fixes: `TextureAlignment` + `BubbleGlassDrawable.realignIfMoved()` called from `Session.onPreDraw` before the bindings early return invalidates only rows whose transform changed (same shared texture, no re-blur); the factory hook verifies the `(int …)` signature and wraps only when bubbles are enabled for that side and OneMate is active; `SourceRetryPolicy` gives transient outcomes 3 attempts (100/400/1600 ms) per revision, permanent failures none, new revisions a fresh budget; the worker skips renders whose token is no longer live, release cancels pending retries, and at most two renders are queued globally. Not changed: rim/tail optics still follow the rounded-rect KyantLens contour under the Fyn mask (visual phase); `updateBubbleText` contrast is not applied to shared rows yet. Realignment re-records each moving row's display list during scroll — frame cost must be measured on the Galaxy (BUB-02/BUB-12).

Validation: Debug/Release compile, `assembleWhatsappDebug`, 75 suites / 556 unit tests pass (new `SharedBubbleReviewTest`, 9 tests), `tools/test_bubble_lifecycle.py` updated and passing; 9/10 Python checks (`test_glass_rim_contrast.py` pre-existing). No device run.

## PR #129 synchronization with merged #130 — 2026-11-02

PR #129 (`ccr-4a959bc1-xr95er`) keeps its original history and merges `master@243be87` without rewriting commits. The cleanup removes two accidentally tracked `tools/__pycache__/*.pyc` files from #128 and adds `__pycache__/` and `*.pyc` to `.gitignore`. No runtime classes, shaders, build scripts, workflows, or Android resources change.

The two upstream audit documents already had identical blob SHA values on both refs; the apparent 802-line documentation diff was only an artifact of the older branch ancestry. The resolved `handoff.md` retains the merged #130 architecture and review follow-up, replacing #129's obsolete merge-state note claiming #127 was still open. PRs #124–#128 and #130 are already merged; #129 remains open for review.

Validation: compared content and blob SHAs on both refs, confirmed the master handoff includes #130 material, and checked the intended ignore rules and two tracked bytecode removals. Git tree/PR diff and GitHub mergeability must be checked after pushing the synchronization commit. No Gradle/JVM/device tests run for this documentation/ignore-only change; no Actions workflow was dispatched. Galaxy visual acceptance for #130 remains pending.

## Native-drawn bubble glass — replaces the #130 row-background prototype — 2026-11-02

Branch `ccr-a55049bc-m310s8` from `master@3302f6f` (#129 and #130 merged; no open PRs). Review-ready PR to `master` (number recorded in the PR itself). No merge, no Actions dispatched.

Evidence: user video `Screen_Recording_20261102_191950_WhatsApp.mp4` (9 s, build with #130 + `594ee23`). Frames show no glass anywhere: bubbles are flat native colours with corrupted geometry — a body sized for a different message (text and time outside the bubble, e.g. "Aaaah, confundi os Leos"), tall empty bodies ("Blzaaa"), heights changing between frames ("Kkkkkkkkkk") and translucent rectangles overlapping native bubbles beside quotes. Interpretation (from code + frames, not from WhatsApp source): `Fyn`, the row background used as the mask, is not the bubble silhouette, so the prototype produced rectangles; WhatsApp's real bubble is the direction-factory drawable painted on the row canvas, and wrapping it (`BubbleFactoryDrawable`) plus forcing bounds/backgrounds on rows interfered with its geometry. The exact WhatsApp-internal mechanism of the stale bounds is not proven.

Decision: stop replacing anything WhatsApp owns. New invariant (see ARCHITECTURE "Native-drawn bubble glass"):
- Factory hook records the returned drawable (weak identity map + side) and hooks its class's concrete `draw(Canvas)`; it never calls `setResult`. With the switch off, classes are only queued (`pendingBubbleClasses`) and hooked on the next resume with the switch on.
- On draw, if the canvas is an observed `conversation_row_*` row's own recording canvas (existing `DrawHost` row hooks), `NativeBubbleGlass` records `saveLayer` → lens `RenderNode` (OneMate app-surface `RenderEffect`) whose child draws the shared blurred wallpaper → native drawable as `DST_IN` mask, and skips the native draw. Every failure path paints native.
- Scroll/item animations: pre-draw `realign()` sets translation/scale on each bubble's wallpaper child from `transformMatrixToGlobal`; no row/list invalidation, no re-blur. (`RenderNode.setAnimationMatrix` is hidden API; the build caught it.)
- `BubbleSilhouette`: body rect, bottom radius and native fill colour from four 1-px CPU strips, once per size/colour filter. `KyantLens` gains gated `uFullCover` (bubbles only) so the tail is plain glass; other surfaces bit-identical at 0. Tint = native colour at `max(slider, 50%)` — provisional, needs device review.
- `ConversationBackdropSource`: keeps the previous texture while revalidating; drops it on unsupported wallpaper, permanent failure or release. Session keeps it across Activity stop.
- Removed `BubbleGlassDrawable`, `BubbleFactoryDrawable`, `TextureAlignment`, row shared binding, `pendingNativeBubbleRows`. Old `GlassMaterialDrawable` bubble paths remain but are unreachable (`bubbleDirections` is never filled); deleting them is a separate cleanup.
- Scope widened from `conversation_row_text` to all `conversation_row_*` rows that paint the factory bubble on their own canvas; a smaller factory drawable inside the bubble in the same row draw stays native (quote heuristic). Text colours are not recoloured.

Not addressed / risks: if WhatsApp paints the bubble from a child view's canvas, those rows stay native (`BUBBLE_UNHOSTED` probe shows the class). Unsupported wallpapers (mutable/tinted/non-bitmap) stay native. Rim follows the measured rounded body, not the tail edge. Header/composer pane captures show native bubbles behind them. GPU cost per visible bubble while frames are drawn: one row layer, one effect layer, one mask layer; zero when the chat is static.

Validation (container, Android SDK 36 installed locally; Maven Central 429 bypassed with a local, uncommitted Gradle init script pointing to Google's mirror): `:app:compileWhatsappDebugJavaWithJavac` and `:app:compileWhatsappReleaseJavaWithJavac` pass; `:app:testWhatsappDebugUnitTest` 561 tests, 0 failures (new `NativeBubbleGlassTest` 9 tests incl. synthetic tailed silhouettes; `SharedBubbleReviewTest` reduced to the 5 source tests still applicable); `tools/agsl_check.py` (glslangValidator) OK for all three shaders; Python checks pass except `test_glass_rim_contrast.py`, which fails identically on unmodified master. No APK, GPU timing or device test.

Device next steps: build the PR APK via the manual workflow; with GlassProbe on, open a chat with a colourful static wallpaper without touching: expect `SOURCE_READY` then `BUBBLE_FIRST_PIXEL_PRESENTED`, bubbles with correct native shape/tail and blurred wallpaper. Then BUB-01..BUB-12 (scroll >30 rows fast/slow, replies/media/voice rows, keyboard, recording, switch off/incoming/outgoing/both, chat/wallpaper change). If bubbles stay native, send the log lines `shared-bubble-draw`, `BUBBLE_UNHOSTED`, `SOURCE_*`. Tune the 50% veil only after seeing it on the device.

Review follow-up (Codex P2 on #131, valid): a scope change (`both`→`incoming`/`outgoing`), opacity, rim or optics change with the same wallpaper did not re-record rows, whose display lists bake in the previous glass or native bubble. `syncSharedBubbles` now keys scope + `NativeBubbleGlass.settingsKey` (surface alpha, rim intensity, optics revision, material) and invalidates the window's observed rows once when it changes. Full suite 562 tests, 0 failures.

### Owner review guidelines on #131 — diagnostics before tuning — 2026-11-02

The user's independent review set six guidelines; all applied without changing the drawing contract:
1. Host rule unchanged (verified row canvas only; no widening to child views, which could include replies). `BUBBLE_GLASS kind=UNHOSTED` logs drawable class, factory primitive args, canvas identity/size, the innermost observed frame view and canvas, its parent chain and descendants whose size equals the recording canvas (`sizeMatches`) — evidence of the real host. `kind=HOSTED` logs verified hosts once per drawable/host class.
2. Alignment kept as the initial hypothesis. `kind=ALIGNMENT phase=first` (entry matrix, computed local transform, host window matrix, scroll, translation, applied wallpaper translation/scale) and `phase=moved` (one sample per moving frame, capped).
3. Quote rule is logged, not trusted: `kind=REJECTED rule=nested-quote|painted-twice` with both rects, area ratio, classes, factory args and same-instance flag. Factory primitives are recorded per drawable as a candidate structural signal to replace the 90% rule once traces show a stable one.
4. Native mask remains the shape authority; 12dp stays the fallback. `kind=SILHOUETTE_FALLBACK reason=too-large|no-opaque-body|raster-*`; measurement is skipped above 4096 px per side (strips are w×1 and 1×h); `kind=SILHOUETTE` reports cost in µs.
5. `VEIL_MIN` stays 0.50 for the geometry/alignment build (test pins it).
6. `kind=FREQUENCY` every 5 s: total hook calls, glass draws and native fallbacks by reason (`not_registered` measures the cost of hooking a framework class). Every unrecognized case paints native; `setResult` only after a recorded glass draw.

Telemetry is `BubbleGlassTelemetry`, enabled only by the existing switch `adb shell setprop log.tag.WaEXGlassDiag DEBUG`, capped at 8 lines per kind per minute, no text/media/JIDs. Validation: Debug/Release compile, 568 unit tests 0 failures, lifecycle script and AGSL check pass. Still no device run.

### PR #131 — on-device Element Inspector and player-scope investigation — 2026-11-02

The existing eye action in the companion had two usability gaps: `InspectorFeature.doHook()` returned without registering the lifecycle listener if WhatsApp started while the inspector was off (arming later while the process survived could not activate it); and picked elements lived only in the current overlay panel, with no searchable/shareable history. The lifecycle observer now remains installed while idle but performs no scans, polling or overlays until the user arms the inspector. Its session retains the existing ten-minute upper bound and is explicitly disarmed on detach/expiry.

The same opt-in session now drives `InspectorTrace`: activity-resume snapshots at 400 and 1600 ms, a manual snapshot by holding the floating blue handle for >=650 ms, and structural metadata of every picked element (including parent/child navigation). View traversal is limited to 350 visits; results prioritize resource names containing `player`, `voice`, `audio` or `playback` ahead of 68 upper-screen nodes. It records class/resource names, parent resource, geometry, alpha, background drawable class and depth. It never reads view text, accessibility descriptions, message content, images, audio payloads or contact identifiers. Samples are meant to find the global voice-player container in HomeActivity versus Conversation; no player view is hidden or destroyed yet.

The #131 bubble diagnostics are also copied to the in-app report when the inspector is armed: `BUBBLE_GLASS_HOSTED/UNHOSTED`, `ALIGNMENT`, `FREQUENCY`, `REJECTED`, `SILHOUETTE*` and lifecycle `SOURCE_*`/`BUBBLE_*`. Existing `WaEXGlassDiag` logcat remains available independently. `HookProvider.append_inspector_trace` is a purpose-specific authenticated write to a private RUNTIME store, separate for WhatsApp and Business, without exposing private keys through generic preference IPC. A bounded queue batches at most 24 records / 28KB per request; companion history is capped at 120 records / 90KB per target and excluded from settings backup. This allows diagnosis without root/logcat and without touching the production rendering path when disarmed.

Device workflow: in companion home, tap the eye, then **Open WhatsApp**; the floating blue handle toggles NAVIGATE/PICK on tap, and holding it takes an immediate player snapshot. Start playing an audio inside chat A, return to chat list and hold handle, enter chat B (where the black global mini-player erroneously persists) and hold handle again; optionally PICK the strip, then go back to companion. Long-press the eye or choose **View captures** in the arming dialog to open a dedicated inspector-only view in Diagnostics; it lists JSON metadata/events and supports copy/share/clear. Captures do not affect playback. Next implementation should match a unique player container from the two snapshots, hide only its view on conversation screens, and leave media playback and in-message audio views intact. (Done in PR #134: see "PR #134 — global player scope" below.)

Local verification in the current environment: `tools/test_bubble_lifecycle.py`, `tools/test_glass_probe.py`, `tools/test_conversation_glass.py`, composer/reply scripts and `tools/test_app_only_runtime.py` pass; added `InspectorTraceStoreTest` covers bounded private history, rejection of unknown batches and separate WhatsApp/Business stores. No Android SDK or Java 21 toolchain is available in this container (Java 17 only), so a full Gradle compilation and the new JVM tests remain to run in a configured build environment. The updated renderer still requires visual Galaxy validation; this commit does not establish host, texture alignment or quote heuristic correctness.

Validation of `a722aa3` in the SDK 36 container (same local-only Maven mirror): `:app:compileWhatsappDebugJavaWithJavac` and `:app:compileWhatsappReleaseJavaWithJavac` pass; `:app:testWhatsappDebugUnitTest` 571 tests, 0 failures (includes `InspectorTraceStoreTest`, 3 tests); `tools/agsl_check.py` OK; Python checks pass except the pre-existing `test_glass_rim_contrast.py` failure that also occurs on master. Still no APK or Galaxy run.

### Post-merge #131 Inspector device-log fix — 2026-11-03

Target: new review-ready PR from `master@69a50b41` because #131 has already merged. The owner installed a #131 build, armed the eye from the companion, and reported no floating blue Inspector handle. The uploaded `WAEX_Inspector_20261102_205945.txt` contains WhatsApp PID 2190 lifecycle errors on 2026-11-02: `Resources$NotFoundException: Resource ID #0x7f0d0062` at 20:59:32.292 and 20:59:39.075, and `WindowManager$BadTokenException: Unable to add window -- token ... is not valid` at 20:59:30.551 and 20:59:33.071. Those errors are logged by the shared `WaCallback` dispatcher without the identity of its failing listener; the overlay's original source matches the resource failure exactly (`LayoutInflater.from(activity).inflate(R.layout.inspector_panel)` uses WhatsApp's Resources for a module resource ID). The BadToken events align with Activity transitions and an attempted application window add, but the log alone does not isolate the responsible listener with certainty.

Fix scope: `InspectorOverlay.attachPanel()` inflates through the existing `ModuleContextWrapper` (module APK resources and theme) and uses that same context to resolve Inspector strings used by host-side toasts/dialogs. The panel uses only Android framework widgets and an explicit framework theme; its action IDs and selection workflow are unchanged. `InspectorFeature` defers overlay installation until the host decor has an attached, non-null window token and its own Activity is still RESUMED. Readiness and BadToken retries are bounded to three attempts, 120 ms apart; failed/partial installations are detached and reported as `INSPECTOR_ARM_SEEN`, `INSPECTOR_ATTACH_FAILED` or `INSPECTOR_ATTACH_OK` into the existing opt-in private trace. Pause/stop/destroy cancels only the matching Activity's pending/current overlay so a delayed old Activity stop cannot undo a newly resumed chat. No changes to actual player visibility, bubble rendering, shaders, preference security or release workflow.

Verification: `tools/test_inspector_overlay.py` (two new static wiring/guard checks), `tools/test_app_only_runtime.py` (four tests with host JVM stubs), `tools/test_bubble_lifecycle.py`, and `git diff --check` pass. These do not execute the Android `WindowManager`; no Galaxy acceptance or Gradle build has been performed here (host JDK 17, no configured SDK/JDK 21). Do not dispatch the manual build, merge or claim the Inspector works until the owner builds this PR and confirms the blue handle appears on Home and Conversation, manual capture records player candidates, and navigation rapidly between two activities does not leave/remove a stale overlay. If the handle remains missing, use the now-specific `WaEnhancer Inspector overlay failed` Xposed line plus the saved `INSPECTOR_*` events; do not presume any new failures are the old resource issue.

### Inspector persistent BadToken root cause after merged #132 — 2026-11-03

PR #132 was merged as `fe6b386c` before this follow-up. The owner built it and exported the new in-app Inspector history. Both `HomeActivity` and `Conversation` report `INSPECTOR_ARM_SEEN` followed by `INSPECTOR_ATTACH_FAILED type=BadTokenException cause=none` on every attempt (0, 1, 2). This proves the preference/lifecycle observer and private telemetry bridge work, and shows that bounded timing retries never fix this failure; there are no successful view-tree/player captures yet. No further full logcat collection is required to identify the mismatch.

Source-level cause: all three Inspector windows passed `DecorView.getWindowToken()` into `WindowManager.LayoutParams.TYPE_APPLICATION`. Android's documented contract requires an **Activity token** for that top-level type, whereas `DecorView.getWindowToken()` supplies a **parent window token**. `TYPE_APPLICATION_PANEL` is an app-scoped sub-window explicitly designed for the latter. The Android API reference (https://developer.android.com/reference/android/view/WindowManager.LayoutParams) states the distinction in `LayoutParams.type` and `FIRST_SUB_WINDOW`. Thus the window type/token pairing, not a missing window token or another layout inflation failure, explains repeatable BadToken on an attached Activity.

Follow-up branch `fix/inspector-subwindow-token` from freshly fetched `master@fe6b386c`: change the three owned windows (content catcher, selection panel, draggable blue handle) to `TYPE_APPLICATION_PANEL` while preserving the existing parent decor token, addView ordering, touch flags, Activity lifecycle cleanup and permission-free app-scoped ownership. Add `attachmentStage` (`content`, `panel`, `handle`, `complete`) to already opt-in `INSPECTOR_ATTACH_FAILED` and Xposed failure logs so any remaining device failure identifies which window failed. The existing static inspector regression test now asserts the three type/token pairs. No player view, bubble optics, WhatsApp-native UI, settings, hooks, privacy boundary, or recording behavior is changed.

Device next step: manually build the new PR and confirm an actual blue handle in Home and Conversation; manual long-press captures player candidates and View captures displays structural snapshots (the previous report contained only failed-attachment events). If BadToken persists, the new `stage=` field narrows it to the failed addView. Native UI acceptance is still pending; do not merge automatically or dispatch Actions.

## PR #134 — global player scope + bubble wallpaper source — 2026-11-03

User instruction: add both the bubble fix and the player fix to PR #134 (`fix/global-audio-player-conversation-scope`). This overrides the laudo's "separate PRs" note. No merge, no Actions.

Player — verified hierarchy (Galaxy Element Inspector): Home `com.whatsapp.home.ui.HomeActivity`: `conversation_list_view_host` → `out_of_chat_playback_holder` → `out_of_chat_layout` (kept visible). Conversation `com.whatsapp.Conversation`: `conversation_root_layout` → `out_of_chat_playback_holder` → `out_of_chat_layout` (hidden). In-message audio `conversation_row_audio_player_view` (untouched). Controls inside the strip: `out_of_chat_playback_btn`, `out_of_chat_close_btn`, `out_of_chat_seekbar`.

Implemented (`OutOfChatPlaybackScope`, registered unconditionally in `FeatureLoader`): on RESUMED of exactly `com.whatsapp.Conversation` (plus a late-registration check), resolve the three IDs (any missing → do nothing), and set the holder GONE only when its direct parent is `conversation_root_layout` and `out_of_chat_layout` is its direct child. `OnGlobalLayoutListener` re-hides after WhatsApp re-shows it; `OnPreDrawListener` (added here) hides before draw and cancels that frame. Both listeners removed on PAUSED/ENDED/DESTROYED. Only visibility changes: playback, Home strip and message audio are untouched. Optional `PLAYER_SCOPE_HIDDEN` probe event.

Pending device acceptance (owner's checklist): (1) play in chat A, back to Home: playback continues and Home strip shows; (2) open chat A while playing: strip gone, no empty band, playback continues; (3) chat B, scroll, keyboard: no second strip or deformed layout; (4) Home strip controls (play/pause/seek/close) work; (5) in-message audio play/pause/seek intact; (6) reopen after lifecycle changes: no leaked observer, Home strip never hidden.

Bubbles: device probe `calls=8340 glass=0 not_registered=541 capture=7651 unhosted=2 no_texture=146`. `no_texture` is only counted after the renderer exists, so `conversation_background`, the switch and OneMate passed; the wallpaper source never produced a texture. Code shows why it could fail silently: `WallpaperSnapshot` required an immutable, unfiltered, alpha-255 `BitmapDrawable` in a view without foreground/tint, whose projection covered the entire window. Which gate failed on the Galaxy is not observed. Fix replaces the gate instead of guessing it: `WallpaperCapture` replays the wallpaper subtree's drawables in window space (dimming/overlays/mutable bitmaps/colour wallpapers included), never views/nodes/consumers; two-pass worker render (covered region, then clamped full window + blur); `WallpaperSnapshot` and `WallpaperProjection.snapshot` removed (continuity underlay untouched); replacement textures debounced 150 ms; source state now in telemetry (`kind=SOURCE`, `FREQUENCY source=...`, and `off` reasons such as `no-wallpaper-view`/`classic-renderer`). `capture=7651` are bubble draws inside header/composer pane recordings and stay native by design.

Validation (SDK 36 container, local-only Maven mirror): Debug/Release compile; 574 unit tests 0 failures; Python checks pass incl. `test_out_of_chat_player_scope.py` (pre-existing `test_glass_rim_contrast.py` failure unchanged); AGSL check OK. No APK/device run.

Device next: player checklist above; bubbles: open a chat with static wallpaper, both sides on — expect `BUBBLE_GLASS kind=SOURCE state=ready` then glass on incoming and outgoing text bubbles; if not, `FREQUENCY source=...(reason)` names the blocking gate.

### PR #134 owner review (on `9c06126`) — 2026-11-03

Four findings, all confirmed in code and fixed:
1. (P1) Consumer guard relied on a class-name substring `RecyclerView`; R8 renames androidx in WhatsApp. `WallpaperCapture.consumerSignals` now checks the whole superclass chain (AbsListView/AdapterView/ScrollView/`*.RecyclerView`/`*.NestedScrollView`/GlassPane), scroll behaviour (`isScrollContainer`, `canScroll*`) and resource names (`conversation_row*`, `footer`, `input_layout`, `conversation_list_view_host`). Any child subtree holding a consumer is skipped at every depth; the search fails closed above 8 levels or 96 nodes. No device evidence that a list was ever captured — this closes the insufficient guard.
2. (P2) The revision key missed in-place changes (`ColorDrawable.setColor`, tint, wrapper state such as `ProjectedDrawable`). The key now also carries a 12×24 CPU rendering of exactly the recorded items (reused bitmap; hardware-bitmap items skipped, their identity/generation stay in the key).
3. (P2) A first unsupported capture returned at `epoch.update(null)` (null initial key) before reporting. The reason is now reported before the revision check.
4. (P2) A stale completion called `start()` without the 150 ms settle. `RenderDebounce` is the single policy, checked inside `start()`, so update, stale completion and retries all obey it; the first texture is immediate.

Tests: new `WallpaperSourceReviewTest` (10) executes the consumer decision (custom-named and obfuscated recyclers, rows/composer, plain wallpaper views), content-key change with same identity, first-unsupported telemetry state, and debounce timing during an active render; source checks cover wiring that needs Android Views/HWUI. Full suite 584 tests, 0 failures; Debug/Release compile; Python and AGSL checks as before. These do not prove drawable selection or texture invalidation on the device.

## Automatic bare-wallpaper copy for bubble glass — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@d4d634a` (#134 merged); new PR. Owner request: option 1 of the discussion — when the module cannot reproduce a chat's wallpaper, it copies the bare wallpaper itself (no user screenshot), once per wallpaper, since chats can have their own.

`WallpaperFallback` (see ARCHITECTURE "Automatic bare-wallpaper copy"): triggered from `syncSharedBubbles` when `WallpaperCapture.plan` is unsupported for a copyable reason or `ConversationBackdropSource.failed()`; hides the covering siblings for one committed frame, verifies no message list/row/pane is visible, `PixelCopy` at half resolution, restores; keyed by `WallpaperCapture.identity(wallpaper)`; cover-mapped on geometry change; memory only; two attempts per identity. Telemetry: `source=fallback-scheduled|fallback-waiting|fallback-capturing|fallback-ready|fallback-failed(reason)`.

Not changed: the replay path from #134 stays first; bubble drawing (#131); composer/header/recorder/player.

Validation: Debug/Release compile; 592 unit tests 0 failures (new `WallpaperFallbackTest`, 8: eligibility, cover geometry, hide→verify→copy order, restore on every path, identity cache, attempts, session wiring); Python checks as before. Not proven locally: PixelCopy result, flash duration, that hiding covers all overlays on the Galaxy.

Device next: test #134 first. If `source=unsupported(...)` or `unavailable`, this PR should show `fallback-ready` and glass after a brief bare-wallpaper flash on first open; switching to a chat with another wallpaper copies again; keyboard reuses it. If `fallback-failed(consumer-visible)`, a view over the wallpaper was not identified — report the log line.

### Device result on #134 and root cause of glass=0 — 2026-11-03

Owner device report (WhatsApp 2.26.38.74, module 0.0.42-beta-4): still no glass. Evidence: `SOURCE_READY 1440x3120` ~70 ms after opening (the #134 source works); `FREQUENCY calls=1327 glass=0 source=ready not_registered=70 capture=1212 switch_off=10 no_texture=35` — the reasons sum exactly to the calls, so after the source was ready no bubble draw reached the glass path. Inspector tree: `conversation_background` (`WDSWallpaper`) and `conversation_layout` → `content` → `list` (`ConversationListViewImpl`) are siblings under `coordinator`; rows `X.DQH`/`X.Dof` with `X.Fyn` backgrounds; bubble drawable `NinePatchDrawable`.

Root cause (code-proven, consistent with the counts): `GlassPane`/`BehindRecorder` capture in pre-draw with `src.draw(captureCanvas)`; dirty rows re-record their own RenderNode inside it (`updateDisplayListIfDirty`), and the real frame reuses that list. The row draw hook and bubble hook bailed on `GlassPane.isCapturing()`, so every row was recorded natively — including the re-record after `SOURCE_READY`, which the pre-draw capture always consumes first. Fix on this branch (PR #135): `LiveBackdrop` tracks the capture's own canvas; only draws straight into it are skipped. New `CaptureCanvasScopeTest` (3); lifecycle check updated. 595 unit tests 0 failures; Debug/Release compile.

Expected on device: `FREQUENCY` shows `glass>0` and `capture` near zero; glass on incoming/outgoing bubbles with the source ready. `switch_off=10` means some draws were for a side the scope excludes (or non-OneMate) — check the incoming/outgoing setting if one side stays native. The PixelCopy fallback in this PR stays inactive while the replay source is ready.


Codex review on #135 (`94c9b4b`), three P2 findings, all confirmed and fixed: (1) a replay that failed for good is remembered per wallpaper identity (`WallpaperFallback.replayFailed/sticky`), so the copy stays selected instead of flipping back to the failing plan on the next scan; (2) a `capture.record()` exception now sets `failed`, making it eligible for the copy; (3) a wallpaper view that hosts messages/panes is never copied (`wallpaper-hosts-consumers`), since only views over it are hidden. Handler created lazily so the object is testable on the host JVM. 598 unit tests 0 failures.

## Bubble glass on device — aesthetics and scroll fixes — 2026-11-03

Owner builds of `master@8cc6c51` (#135): glass applies (`glass=863…1316`, `capture=0`) but (a) some bubbles have no body and more disappear while scrolling, (b) the tail of the first message of a group sticks out, (c) replies inside bubbles show black corner wedges, (d) overall look heavy/dark. Evidence: `switch_off` 270–963 per window with both sides enabled; `SILHOUETTE_FALLBACK no-opaque-body` on a NinePatch (translucent Bubble Colors palette); fallback copy taken ~200 ms after `SOURCE_READY`.

Causes and fixes (branch `ccr-a55049bc-m310s8` from `master@8cc6c51`, new PR):
- (a) `sharedFactoryWanted` read the scope through `prefs.getAll()` on the bridge **per bubble draw**; any failed read meant OFF and the row was recorded native (transparent with a translucent palette); scrolling re-records rows, so more of them disappeared. Scope now cached per resume (`bubbleScopeOrNull` keeps the last good value), no preference access in the draw path. Also the mask used the native alpha, so translucent palettes made the glass itself faint: mask alpha ×8 (shape only); silhouette threshold 16.
- (b) Glass is the rounded body only (`fullCover=0`). Owner offered "remove the tail" or "rim follows the tail"; removal chosen (uniform squircle; a tail-following rim needs a contour derived from the mask and is a larger change).
- (c) Reply frames clipped to an 8dp rounded outline (reversible). A `QUOTE_FRAME` probe logs the frame's class chain/drawables once, in case the wedges come from another view.
- (d) Material = composer/header (`appSurface` + Bubble Colors tint at the slider opacity), lens 12dp/8dp; `VEIL_MIN` removed.
- Fallback copy re-checks before hiding views (`fallback-skipped(replay-ready)`); `FREQUENCY` adds `switch_off_dirs`; `NATIVE_ROW` names rows left native by the side switch.

Validation: Debug/Release compile; 604 unit tests 0 failures; Python/AGSL as before. Device next: scroll fast/slow — `switch_off` should be 0 with both sides on and no bubble should lose its body; check the reply corners and the squircle look; tune the opacity slider for contrast.


## Bubble glass stability — taps, rebinding, chat-open blink — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@e2ca84b` (#137 and #136 merged); new PR.

Owner report on `master` with #137: a blink when a chat opens (glass appears a moment later; earlier builds were instant); every simple tap on a message destroys that glass surface; some other movements destroy random bubbles. Inspector trace (content-free): `SOURCE_INVALIDATED revision=1` → `ready 1440x3120` 65 ms later (`no_texture=184` before it); `FREQUENCY calls=11287 glass=3386 not_registered=329 native_pass=4052 unhosted=432 switch_off=2904 no_texture=184 switch_off_dirs={3=2904}`.

Correction of an earlier assumption: previous entries say "`switch_off` with both sides on". The owner never stated the side setting. In this trace every `NATIVE_ROW switch_off` carries `detail=INCOMING` (the cached scope), so all 2,904 outgoing draws (direction 3) stayed native by design. Owner confirmed (2026-11-03): the side setting is intentionally "Received messages only"; outgoing bubbles stay native by choice. `switch_off` for direction 3 is expected and is not a defect.

No trace evidence pins the tap mechanism (no tap was marked in the log; `UNHOSTED` and `SOURCE unsupported` events are rate-limited and absent). Code-proven paths that leave a row native although glass is possible, all fixed:
1. Slots per drawable instance (4 per row, freed only by GC): rows rebound with new or cached factory drawables painted native (`SLOT_FULL`) until a collection. Now positional per recording (`NativeBubbleGlass.RowSlots.claim`); the recording scope is held weakly (it references the row, the weak map key); the silhouette key includes the drawable identity.
2. A plan unsupported for a single scan withdrew the texture and discarded every bubble's glass until a later scan. Now kept while the wallpaper identity is unchanged and no copy-based source applies (`SOURCE_KEPT`).
3. Rows inflated after the last discovery painted native until the posted discovery bound them. Rows with an already verified `conversation_row_*` ID are now hosted from their first draw.
4. Chat-open blink: a process-wide provisional texture keyed by the wallpaper's look (window size, coverage, fingerprint, blur; no drawable identities) is shown at once; the chat's own render still replaces it. Cost: one extra full-window hardware bitmap stays alive after chats close.
Telemetry added: `LOST` (row that had glass recorded natively: reason, pressed/selected/activated, alpha, layer type, transient state, parent, source state), `NATIVE_ROW` for `no_session`/`no_renderer`, `BUBBLE_GLASS_RESET`.

Inferred, not traced: a tap on an `AbsListView` row runs its tap layout pass, which re-attaches and re-records the visible rows; that is why taps expose any path that records natively.

Validation: Debug/Release compile; 636 unit tests 0 failures (new `BubbleGlassStabilityTest`, 8 tests); Python checks pass except the pre-existing `test_glass_rim_contrast.py`; `test_app_only_runtime.py` must run without `-I` (it imports a sibling module; same on master). Not validated on device.

Device next: open a chat (no blink expected after the first chat with that wallpaper this process), tap several messages, scroll. With the inspector armed, any remaining loss appears as `BUBBLE_GLASS_LOST reason=...`, `NATIVE_ROW reason=no_renderer|no_session` or `BUBBLE_GLASS_RESET`; that names the next fix. Judge only received bubbles; sent ones are native by the owner's setting.

### Codex review on #138 (after merge) — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master` (#138 and #139 merged). One P2 finding, confirmed: `WallpaperCapture.fingerprint` skips drawables the software probe cannot draw (hardware bitmaps) and still returns pixels, and the identity-free look key from #138 could then match two different wallpapers, so a chat could briefly show the previous chat's wallpaper in its bubbles. Fix: the fingerprint reports whether every item was drawn; `lookKeyAllowed` publishes the look key only then. Consequence: a hardware-bitmap wallpaper gets no provisional texture (the open blink remains for it); the replay key, which keeps identities, is unchanged. Validation: Release compile, 637 unit tests 0 failures (`incompleteFingerprintNeverSharesATexture`), Python checks as before (pre-existing `test_glass_rim_contrast.py`). Device next: unchanged from the section above.

### Scrolling copies, quieter rim, readable reply snippets — 2026-11-03

Same branch/PR #140 (still open). Owner device report on `master@64490d0` (#138 + #139): a chat opens perfect (provisional texture visible in the trace); while scrolling, some received bubbles lose rim and blur (semi-opaque fill) or become fully transparent; taps no longer cause it. Reply snippets inside received bubbles are grey and hard to read. The rim reads too strong (reference image supplied: a thin, quiet hairline, iOS-style).

Trace evidence (content-free): no `LOST`, no `BUBBLE_GLASS_RESET` during the chat, `not_registered` 174 → 529 while scrolling, `unhosted` 84 → 119. Both broken looks are native draws. Inference (not proven): rows bound while scrolling receive cached copies of factory bubbles (same `ConstantState`, new instance). Fix: the factory also records the `ConstantState`; a drawable with that state on a verified row canvas is adopted (`ADOPTED_COPY`), anything else on a row canvas is logged (`UNREGISTERED_ON_ROW`) so the next trace confirms or refutes it.

`source=off(no-wallpaper-view)` in later `FREQUENCY` lines came from another session (glass kept being counted and no source was recreated); the telemetry source state is process-global, so it is misleading but harmless.

Also: bubble rim at 0.4× contour gain and highlight with a 0.8dp stroke (still scaled by the rim setting); reply snippet (`quoted_text`) at the material content colour, 86%, following each row's glass state, restored otherwise.

Open item: both screenshots show a light-blue square at the left edge just below the header, at the same screen position while scrolling (so not a row). Unknown source; ask the owner to PICK it with the inspector.

Validation: Debug/Release compile, 640 unit tests 0 failures (3 new in `BubbleGlassStabilityTest`), Python checks as before. Not validated on device.

### Root cause of bubbles breaking while scrolling — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@b0c5e1a` (#140 merged); new PR.

Owner test of `master` with #140: unchanged. While scrolling, received bubbles randomly render either fully transparent (text only) or semi-opaque without blur or rim; others are correct. Reply text and the quieter rim were approved ("the aesthetics improved a lot"). Trace: no `ADOPTED_COPY`, no `UNREGISTERED_ON_ROW`, no `LOST`, `glass` keeps growing. So the #140 cached-copy hypothesis was wrong for this symptom (the adoption code stays: harmless, bounded to verified rows). The broken bubbles are recorded as glass.

Root cause (source-proven against AOSP `libs/hwui/RenderNode.cpp`/`RenderNode.h` main): when a row leaves the frame, `MarkAndSweepRemoved` calls `onRemovedFromTree` → `destroyHardwareResources`, which discards the row's display list and, through `ImmediateRemoved`, those of child nodes whose only parent it was: our lens and wallpaper nodes. The row re-records when it returns; our nodes were re-recorded only on a size/texture change. Empty lens → fully transparent; lens rebuilt (new size) over an empty wallpaper child → wash only. Fix: `Slot.prepare` checks `hasDisplayList()` (= native `mValid`, cleared by `discardStagingDisplayList`) on both nodes each recording and rebuilds them. `FREQUENCY` reports `revived_lens`/`revived_wallpaper`.

Cold-start blink (owner: low priority; only the first chat after WhatsApp restarts): after a process start there is no previous texture to show, so bubbles paint native until the first blur render (~20–170 ms in traces); row draw hooks also install at the first discovery. Options for later, owner decision: accept; keep a small blurred wallpaper texture on disk (wallpaper only, never chat content) to show at once; or draw the glass wash without the wallpaper until the blur is ready instead of the native bubble (changes the "no glass → native" invariant).

Validation: Release compile, 641 unit tests 0 failures (`glassNodesDroppedByHwuiAreRebuilt`), Python checks as before. Not validated on device. Device next: scroll a long chat up and down repeatedly; every received bubble should keep blur and rim; `FREQUENCY` should show `revived_*` > 0.

### Cold-start blink: stored blur + early row hook (owner chose option 2) — 2026-11-03

Same branch/PR #141 (open). Owner: the blink happens on the first chat after WhatsApp restarts (possibly also after a long absence, if the process is killed); chose option 2 (store the blur on disk).

Two causes, both addressed: (1) no row draw hook existed before the first discovery, so the first frame was unhosted; `observeRowsEarly()` hooks `View.draw` at startup (only when bubble glass can run) and resolves row IDs from known names (`KNOWN_ROW_NAMES`). Rows whose class overrides `draw()` are still hooked at discovery; nesting is handled by the existing outermost-scope walk. (2) No texture in memory after a restart; `ConversationBackdropSource.saveDisk` writes a quarter-resolution WEBP (`waex/bubble_backdrop.webp` + `.key` with the look) to WhatsApp's cache directory after each new look, and `preloadDisk` reads it once per process on the worker into a hardware bitmap. `update()` uses it as a provisional texture (`provisional(disk)`) when the look matches; `NativeBubbleGlass` scales it to the window. Storage notes: replayed wallpaper only (copies have no look key), OS-clearable cache, not in backups, deleted at startup when bubble glass is off.

Limits: the first ever chat with a new wallpaper still waits for its render; a wallpaper whose fingerprint is incomplete (hardware bitmap) has no look and is never stored; turning bubble glass on mid-process enables storing only from the next process start.

Validation: Release compile, 644 unit tests 0 failures (3 new), Python checks as before. Not validated on device. Device next: force-stop WhatsApp, open a chat: expect `BUBBLE_GLASS_SOURCE state=provisional reason=disk` and no native flash; then scroll for `revived_*`.

### View-once/call rows, voice-note contrast, rim retune — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@41de3b3` (#141 merged); new PR.

Owner result on #141: stable ("estabilíssimo") through scrolling, entering/leaving chats and app restarts; trace `revived_lens=408 revived_wallpaper=386` confirms the HWUI rebuild path is exercised. Remaining: (1) no glass on view-once messages or calls; (2) received voice notes keep grey play button, duration, time and waveform; (3) rim now too weak ("from one extreme to the other").

(1) Trace: `UNHOSTED ... args=2,-1 / 2,1,true ... canvasSize=1440x222 frame=none` — registered incoming bubbles on full-width row canvases that were not recognised as rows (their IDs are not `conversation_row_*`; exact names unknown). Fix: `rowLists` remembers the parent list of verified rows; any direct child of such a list is a message row in the draw hook (`messageRow`) and in discovery (`bindNativeBubbleRow`). (2) `syncReplyText` now also tints `control_btn` (image tint), `description` and `date` in voice-note rows with the material content colour, and lightens `audio_visualizer` via a hardware-layer colour filter (`WAVE_LIFT=0.5`); all restored when the row is native or glass is released. (3) Rim 0.65× contour, 0.5× highlight, 1dp (was 0.4/0.4/0.8dp).

Not verified: which IDs the view-once/call rows have, and whether their bubble is the same factory drawable (trace says registered direction 2, so yes for at least one type). If they still stay native, the next trace should show `HOSTED` or `NATIVE_ROW` lines for them.

Validation: Release compile, 646 unit tests 0 failures (2 new), Python checks as before. Not validated on device.

### Contrast consistency, call icon, view-once corners — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@46711fa` (#142 merged); new PR.

Owner result on #142: call bubbles have glass ("ficou ótima"); rim intensity approved; glass quality approved. Remaining: call glyph red loses contrast (wants white); view-once bubble shows black corners and a grey label; voice notes and reply snippets are white or grey at random.

Trace: view-once rows are `X.Dr5` (no ID) with `view_once_media_container_large` → `LinearLayout` with a `ColorDrawable` background inset 12px inside the bubble; call rows are `X.2OE` with `call_type_icon` (GradientDrawable circle bg), `call_log_title`, `call_log_subtitle`. Both are now `HOSTED` (the #142 row-list fix works).

Causes/fixes: (a) colours were re-applied only when a row gained/lost glass, but WhatsApp rebinds rows that keep glass and resets its colours → `NativeBubbleGlass` now notifies after every glass recording; the session posts one idempotent `syncReplyText` per row (`contrastPending`); a waveform whose layer type WhatsApp reset is lifted again. (b) call: `call_type_icon` tinted with the content colour, `call_log_subtitle` at 86%. (c) view-once: flat fills of the container and its children set to alpha 0 on glass rows (restorable), texts and icon tinted with the content colour.

Validation: Release compile, 648 unit tests 0 failures (2 new), Python checks as before. Not validated on device.

Same PR #144 (open): owner reports the glass ignores the Bubble Colors palette (incoming should read dark grey, outgoing dark blue; both looked alike). Cause: `KyantLens.surface` keeps only the palette's RGB and washes it at the opacity slider's alpha (18% default), too faint over the bright blue wallpaper. Fix: `NativeBubbleGlass.tintedWashAlpha` = max(slider, min(3× slider, 62%)) for `spec.bubbleTint` only (138/255 at the default slider). The earlier "no forced veil" rule still holds for untinted bubbles; the test was narrowed accordingly. 649 unit tests 0 failures. Device next: confirm both sides now read in their palette colour; if too strong/weak, adjust `BUBBLE_TINT_GAIN`.

### Content colours held at their setters — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@70958e3` (#144 merged); PR [#145](https://github.com/igorcv88/WaEnhancerXCommunity/pull/145).

Owner video after #144: bubble glass itself is stable ("a parte das bolhas em si tá perfeito"); content colours are not: reply snippet text, the voice-note play button, duration/time and similar flicker white → grey → white on every scroll or tap, and sometimes stay grey until the next touch. The composer icons/recorder had the same symptom earlier and were fixed by answering the colour setters (`installTintObserver` → `ConversationGlassPanes.onComposerVisualChanged`).

Cause (source analysis, not traced): the message-row sync ran only after a glass recording of the row (`onGlassChanged`, posted) or a session scan. A WhatsApp `setTextColor`/`setImageTintList` on rebind or playback change invalidates only that child; the row is not re-recorded, so no sync follows (stuck grey). When a sync did follow, it ran after the frame that showed WhatsApp's grey (flicker). The identity check (`current == state[1]`) correctly detected the reset but only at the next sync.

Fix: `installContrastGuards` hooks `TextView.setTextColor`, `ImageView.setImageTintList`, `ImageView.setColorFilter` and `View.setLayerType` (after, UI thread only). Views whose colour the session holds are registered in `contrastOwners` (weak, view → session) when tinted/lifted and unregistered when restored or the session is closed. On a WhatsApp reset of a held view, `Session.reassertContrast` records the new value as the native one (restored later) and re-applies the glass colour in the same call, before any frame. `applyingContrast` keeps the module's own writes (sync, restore, reassert) from being answered. Waveform lift uses one cached `Paint`. A colour filter set on a held icon is not overridden; it is logged as `CONTRAST_FILTER` evidence. `FREQUENCY` now carries `reasserted_text/icon/layer`.

Not covered: a brand-new row (never synced) still gets its colours from the posted sync after its first glass recording, so one native-colour frame is possible for rows created during scroll; recycled rows (the common scroll case) are covered. View-once fills (`ColorDrawable.setColor`) are not guarded.

Validation: debug compile, 650 unit tests 0 failures (1 new source test), `tools/test_bubble_lifecycle.py` passes. Not validated on device.

Device next: scroll and tap through replies and voice notes (play/pause); colours should stay white with no grey frame. In a trace, `reasserted_*` counts show how often WhatsApp resets them; a `CONTRAST_FILTER` line means the play button uses a colour filter and needs a filter-level fix. If one grey frame remains on new rows only, consider syncing in the row's pre-draw.

#### Brighter bubble rim — 2026-11-03 (same PR #145)

Owner report: the bubble rim's weight and thickness are right, but it reads dark, "a dull grey line" rather than a lit edge with dynamic shine, dimmer than the other glass surfaces. Cause (shader arithmetic, `KyantLens` app-chrome branch): the rim blends the body towards near-white by `contour * contourGain`; with 0.65× the chrome contour gain and 0.5× highlight, the blend over a dark/tinted body stays small and lands on grey (e.g. ~8% towards white over a dark wallpaper vs ~13% on the composer). Change: `BUBBLE_RIM_GAIN` 0.65 → 1.0 (composer/header contour peak), `BUBBLE_HIGHLIGHT_GAIN` 0.5 → 0.8 (directional bevel, the light-dependent part), `BUBBLE_STROKE_DP` 1.0 → 0.85 (narrower Gaussian; visible width ≈ σ·√(2 ln(peak/threshold)), so the brighter peak at a smaller σ keeps roughly the previous visible width). Still scaled by the user's rim setting. Shader unchanged; no cost change. Validation: debug compile and unit tests (see PR). Not validated on device.

Device next: compare bubble rim brightness with the composer/header over the same wallpaper. If it is now bright but too wide, lower `BUBBLE_STROKE_DP` (0.75); if bright enough but the inner glow draws attention, lower `BUBBLE_HIGHLIGHT_GAIN` back towards 0.6. If it is still grey over dark wallpapers, the cause is the shader's 0.08 dark floor shared with all app chrome, which needs a bubble-only shader term (not done here).

### Bubble Colors pull the blur's hue, not its opacity — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@e2b1090` (#145 and #143 merged); PR [#146](https://github.com/igorcv88/WaEnhancerXCommunity/pull/146).

Owner screenshots (build before #145): with Bubble Colors off the bubble glass is transparent; with it on, the glass is fully opaque and nothing behind it shows. Owner intent: Bubble Colors must only pull the blur's colour a little towards the chosen colour, never change opacity.

Cause: #144 made tinted bubbles wash with the chosen (dark) colour at 3× the slider alpha, capped at 62% (`tintedWashAlpha`): over the blur that is a dark, nearly opaque plate.

Change: `KyantLens.surface` always uses the neutral wash at the slider alpha (identical to Bubble Colors off). Bubble Colors set `Params.hue`/`hueAmount` (`BUBBLE_HUE_PULL` = 0.35), written as the new `uHue` uniform (zero for every other surface, part of `Params.key()`). The shader, before the wash, mixes the blurred backdrop towards the chosen colour's hue/saturation at the backdrop's own luminance (W3C color blend: SetLum + ClipColor). `tintedWashAlpha` and its constants are removed. The no-blur `neutralFallback` path for tinted specs is unchanged (there is no backdrop to tint there).

Validation:
- Debug compile; unit tests 664, 0 failures (new: hue pull keeps wash alpha/colour and sets the pull only for tinted specs; every `KyantLens` uniform is declared and written).
- `tools/test_bubble_lifecycle.py` passes.
- Shader compiled offline with Skia's SkSL compiler (`skia-python` 144, `RuntimeEffect.MakeForShader`; a deliberately broken shader is rejected), old and new versions both OK. Not an Android AGSL compile; the device's Skia is older.
- Offline render (same Skia, blue wallpaper with white stripes, 18% wash): backdrop detail (luma std inside the glass) 0.124 with Bubble Colors off, 0.069 with the old 54% dark-blue wash, 0.124 with the new pull for dark blue, dark grey, red and purple choices. A first luminance-scaling formula lost detail on bright stripes (0.080) and was replaced by the color blend before commit.
- Not validated on device.

Device next: Bubble Colors on vs off should show the same transparency; the bubble only shifts towards the chosen hue. If the colour is too faint, raise `BUBBLE_HUE_PULL` (0.5); if a dark palette should also darken the glass slightly, that needs an explicit owner decision (it reduces transparency). If all glass falls back to the classic look after this build, the AGSL program failed on device (`OneMate lens unavailable` in logcat).

### Glass-row contrast hysteresis — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@4056a81` (#146 merged); PR [#147](https://github.com/igorcv88/WaEnhancerXCommunity/pull/147).

Owner report on #146: the reply snippet and voice-note play button still flicker white/grey on glass rows. Trace `FREQUENCY`: `reasserted_text=4 reasserted_icon=0` over `calls=5655 glass=2464 no_texture=47`. WhatsApp setter resets are rare, so #145's setter guard is not the missing piece.

Cause (source analysis, not traced): the contrast state followed each single recording. `NativeBubbleGlass.lost` (any native recording of a row that had glass: `NO_TEXTURE`, `MATRIX`, `TOO_SMALL`, `SLOT_FULL`, `ROOT`) notifies, and the posted sync restored WhatsApp's colours. Every session scan (`clipReplyCorners` → `syncReplyText` for all rows) did the same for any row caught between recordings. The next glass recording turned them white again. Separately, the rising edge was posted, so a view WhatsApp replaced on rebind showed one native frame.

Change (`AppLiquidGlass.Session`):
- `contrastGlass`: hysteresis. A row that had glass colours keeps them for `CONTRAST_HOLD_MS` = 500ms from the first observation without glass; a `postDelayed` sync then restores native colours if it still has none.
- `syncTintsInDraw`: text and icon tints applied inside the glass recording (from `onGlassChanged` when `hasGlass`); waveform layer and view-once fills are skipped there (`contrastInDraw`) and stay with the posted sync.
- Telemetry `contrast_held` (gaps bridged), `contrast_restored` (real native transitions), `contrast_fresh` (a view first tinted in a row already holding glass colours: WhatsApp replaced it), `contrast_in_draw`.

Validation: debug compile; unit tests 665, 0 failures (new source test `contrastHasHysteresisAndFollowsTheGlassRecording`); `tools/test_bubble_lifecycle.py` passes. Not validated on device.

Device next: scroll and tap through replies and voice notes. In the trace, high `contrast_held` confirms the cause was single native recordings; high `contrast_fresh` means WhatsApp replaces those views on rebind (now covered by the in-draw tint). If flicker remains with both low, capture `LOST` lines.

Bubble Colors look (final for this PR, supersedes the strength slider below): after the external review, the owner picked option D, an Oklab hue/chroma move with the slider as the colour amount. `uHue` (float3: chosen Oklab a, b, amount) is applied before the wash: the backdrop's L is kept, a/b are mixed towards the choice. The wash is the untinted neutral one. Key `liquid_glass_bubble_colour_amount` (0–1, default 0.7) replaces `liquid_glass_bubble_tint_strength` (never merged). Verified offline with Skia's SkSL compiler and a render through the real shader on the owner's wallpaper: grey vs blue ΔE 15.0 at 70% (8.6 at 40%, 21.6 at 100%); max |ΔL| vs untinted 0.004 (8-bit rounding); detail std 0.0285 vs 0.0286. Cost: about 40 extra ALU ops and 6 `pow` per tinted bubble pixel, only when the amount is above 0. Tests: 668, 0 failures. Superseded intermediate: owner picked "colour replaces the veil" plus a strength setting. `KyantLens.surface` uses the chosen colour as the wash at slider alpha × `liquid_glass_bubble_tint_strength` (0.5–3, default 1; cap 62%); the #146 hue pull (`uHue`) is removed, so the AGSL program is byte-identical to the #145 one (checked). New public float key in `PreferenceSchema`, `LiquidGlassSettings.bubbleTintStrength`, slider "Bubble colour strength" (50–300%) under the bubble scope row, published in `publishOptics`, part of `NativeBubbleGlass.settingsKey`. Tests: settings clamp, wash alpha/colour/cap, no `uHue` left, settings key; 667 tests, 0 failures. Device next: 100% should match Bubble Colors off in transparency; raise the slider until the colour reads. Background below.

Previous state (decision then pending): Bubble Colors look. #146's luminance-locked hue pull reads as a milky veil over the dark wash (owner: "three layers": blur, darkened veil, colour). Measured on the owner's screenshot: incoming pad (47,141,176) vs (1,124,179) with Bubble Colors off, i.e. desaturated, not darker. Offline preview with the real shader on the owner's wallpaper reproduces it. Options shown to the owner: colour replaces the neutral wash at the slider alpha (two layers, the pre-#144 look the owner found too faint), or the same at 1.6×. Dark grey and dark blue at these strengths are hard to tell apart on a saturated blue wallpaper.

External review (owner-supplied, from another instance; treated as hypotheses, not facts), checked against #147:
- "#146's 35% pull too weak": superseded by #147. Measured on the owner's wallpaper (offline render): grey vs blue ΔE ≈ 4 at strength 100%, ≈ 8 at 200% (with darker bodies and less detail behind), ≈ 13 at 300%.
- "Initial sync posted → one native frame": valid for #145/#146; #147 tints inside the glass recording.
- "`setColorFilter` only logged": true, but no `CONTRAST_FILTER` line in the owner's trace. Strongest open hypothesis for the play button (`reasserted_icon=0`): a filter or tint set on the drawable itself, which beats the view tint and passes no hooked setter. Added `ICON_STATE` (posted sync, `control_btn` only, rate-limited per distinct state): drawable class, whether the view tint is ours, drawable filter, view filter.
- "Reply `RippleDrawable` fill": WhatsApp's quote box, native by design (`nested-quote`); not the body veil.
- Its colour proposal (hue/saturation from the chosen colour, keep blur/opacity) rendered done properly: Oklab, wallpaper lightness kept, a/b moved 70% to the chosen colour. Grey vs blue ΔE ≈ 15 at unchanged lightness and detail. Shown to the owner as option D; decision pending.

### Bubble Colors as tinted glass; wash follows the untinted material — 2026-11-03

Branch `ccr-a55049bc-m310s8` restarted from `master@8f09471` (#147 merged); PR [#148](https://github.com/igorcv88/WaEnhancerXCommunity/pull/148).

Owner photos on #147 (colours #002D29 left, #0A2D49 right; amount 70% and 10%, plus a light-colour pair): "it mixes the colour with a whitish tone". Measured:
- dark colours at 70%: saturation 0.45 vs the wallpaper's 0.99. #147's Oklab move lifts the dark choice to the wallpaper's lightness, which makes it pastel.
- light colours: the bubble is lighter than the wallpaper (L* 67 vs 58). Bug: `withBubbleTint` sets the content colour from the chosen colour (dark for a light colour), so `KyantLens` picked a white wash, while glass-row text uses the base material's white.
- 10%: plain glass, as designed.

The numpy model of the #147 shader reproduces the device pixels (teal: model 73,123,137 vs device 76,126,138). Candidates were rendered with the owner's colours; the owner picked the linear-light colour filter.

Change:
- Shader: `uHue` is now float4 (filter rgb, amount); `transmitted` is linearised, multiplied by `mix(1, filter, amount)`, then re-encoded. The Oklab code is removed.
- `KyantLens.glassFilter`: the chosen colour in linear RGB divided by its max channel; neutral for black and greys.
- `NativeBubbleGlass.draw(bubble, canvas, spec, base)`: the wash colour is `KyantLens.neutralWash(base)` (alpha unchanged).
- Slider caption updated; the key and its 0.7 default are kept.

Validation:
- Debug compile; unit tests 669, 0 failures (filter values, wash from the base material, amount and key).
- `tools/test_bubble_lifecycle.py` passes.
- SkSL compile OK. A render through the real shader matches the model within 0.5/255: teal mean (9,126,168), navy (10,97,177), sat 0.94, vs plain glass (21,126,177).
- Not validated on device.

Device next: at 70% the two sides should be saturated teal-blue / deeper blue with no whitish cast, and the wallpaper detail as with plain glass. Light colours: no lighter-than-wallpaper veil. Greys filter nothing by design (a neutral filter); if grey bubbles must read as grey, that needs a separate decision (it requires darkening or covering).

#### Reply snippets still alternate grey/white (same PR #148) — 2026-11-03

Owner report on #147/#148 builds: reply snippets (`quoted_text`) still alternate between grey and white. The trace was exported about 3 s after opening the chat, before the first `FREQUENCY` (every 5 s, `REPORT_MS`), so the #147 counters (`contrast_held/restored/fresh/in_draw`) are absent; no evidence for any path yet. Checked and ruled out by code: a full release (`releaseSharedBubbles` → `restoreReplyTexts`) needs a wallpaper view change or bubble glass off, and would also drop all bubble glass, which the owner does not see.

Leading hypothesis, not yet evidenced: WhatsApp colours the snippet inside the text (a `ForegroundColorSpan` in the Spanned text, e.g. from emoji/format processing on rebind). That beats `TextView.setTextColor` and passes no hooked setter, which fits `reasserted_text` staying near 0.

Added evidence:
- `QUOTE_STATE` (posted sync, glass rows, rate-limited per distinct state): whether the view still holds our colour, the current text colour, the `ForegroundColorSpan` count, alpha.
- `CONTRAST_NATIVE` (rate-limited per reason): each time a held view is returned to WhatsApp's colour, with the reason (`row-without-glass` after the hold, `no-glass-session`).

Validation: 669 tests, 0 failures.

Device next: open a chat with replies, scroll for at least 10 s (past two `FREQUENCY` reports), then export. Reading the trace:
- `colour_spans` > 0 with grey on screen: strip or neutralise colour spans on glass rows.
- `CONTRAST_NATIVE` lines during the flicker: the row loses glass for longer than the 500 ms hold; look at `LOST` reasons.
- `ours=false` without either: an unhooked colour path.

### Glass-row colours enforced at draw time — 2026-11-04

Branch `ccr-a55049bc-m310s8` restarted from `master@e3bdd0b` (#148 merged); PR [#149](https://github.com/igorcv88/WaEnhancerXCommunity/pull/149).

Owner on #148: the coloured glass is right ("a cor ficou linda"); replies and voice notes still alternate, now white while scrolling and grey once scrolling stops. Trace `FREQUENCY`: `reasserted_text=1 contrast_held=0 contrast_restored=0 contrast_fresh=797 contrast_in_draw=1231` (over glass=1231).
- held/restored 0: the module never put the native colour back, so #147's single-native-recording theory was wrong.
- fresh ≈ 65% of glass recordings: in rows that already had glass colours, the watched views were new instances. WhatsApp replaces them.
- Mechanism (inferred from the counters and HWUI; not traced view by view): while scrolling, rows re-record, and the in-draw tint (#147) paints each new view white. At rest, a view WhatsApp swaps in is recorded by its own parent sub-tree. The row's display list only references that node, so the row draw hook never runs and the new view keeps WhatsApp's grey.
- `QUOTE_STATE`/`ICON_STATE` lines are absent although the inspector forwards `BUBBLE_*` reasons. Either the build predates commit b85f590 (pushed one minute before #148 merged), or the posted pass did not reach them. Not settled.

Change: `installContrastGuards` also hooks `TextView.onDraw` and `ImageView.onDraw` (before). The ids are resolved once (`DRAW_WATCH`); on a match, a parent walk (≤ 12 levels) looks for a row in `rowsWithGlassContrast`, and `Session.enforceAtDraw` applies the same colours as `syncContrast` (voice-only ids require a voice row; `call_log_subtitle` requires a call row). An already-held view returns on an identity check. The work runs under `applyingContrast`. New counter `contrast_at_draw`.

Cost: one Xposed callback plus an id compare per TextView/ImageView recording app-wide; a parent walk only for the six ids. At rest, display lists are reused and no recording happens.

Validation: debug compile; 670 tests, 0 failures (new `replacedContentViewsGetTheGlassColourBeforeTheyDraw`); `tools/test_bubble_lifecycle.py` passes. Not validated on device.

Device next: scroll, stop, and wait in a chat with replies and voice notes; the colours should stay white at rest. A rising `contrast_at_draw` confirms the replaced-view path. If grey persists with `contrast_at_draw` rising, the colour is inside the text (spans): check `QUOTE_STATE colour_spans`.


## Sticker/media blue read receipts must stay WhatsApp-native — 2026-11-11

Owner supplied `91763.png`: outgoing detached sticker/photo timestamp has white double ticks while the ordinary text bubble above has blue read ticks. The other PR #156 fixes (sticker timestamp backing glass, timestamp text, view-once media) are visually stable; the user also reports the cold-opening native-blue bubble flash is not currently recurring, so the open #158 first-frame prewarm work remains separate.

Cause in merged #156: `Session.syncContrast()` treated `date_wrapper > status` as a passive visual icon and applied `material.contentColor` (white for dark glass). The new `DRAW_WATCH` + `enforceAtDraw(case "status")` repeated that tint immediately before the ImageView painted. WhatsApp therefore lost the state-dependent read blue while sticker/emoji date backgrounds and their time text correctly became glass.

Focused branch `fix/detached-media-read-receipts-20261111` based on current `master`: remove `status` from draw-watch targets and the at-draw tint case; leave the glass timestamp background and `date` text unchanged; call `tintIcon(status, false, 0)` on detached timestamp sync to restore any previously held native `ColorStateList` and release the image-tint setter guard. In the dedicated view-once/media `tintTree`, likewise skip the named `status` image and restore its previously held tint, but keep the actual download/play/control icons tinted as before. Do not hardcode blue or infer receipt state from message contents. WhatsApp continues to decide whether the tick is sent, delivered or read; AntiRevoke/receipt privacy preferences are untouched.

Added `readReceiptsKeepWhatsAppNativeStateOnStickersAndMedia` to `BubbleGlassStabilityTest`, and adjusted the stale date-wrapper test description. The contract tests assert both date time contrast and native receipt ownership across in-draw, subview-draw and view-once paths.

Validation: automatic PR CI unit tests/lint/compile and owner-only one-day signed preview required; runtime confirmation on WhatsApp is pending. Acceptance: send/receive media, stickers and animated emoji; verify sent/delivered indicators follow native WhatsApp values, blue double ticks return after read, and sticker/date glass + view-once visuals remain stable. Also verify no effect on regular bubbles or typing/recording header status.
### Conversation first-frame native flash — 2026-11-11

Branch `fix/bubble-first-frame-prewarm-20261111` (opened after the merges of #156 and #157).

Evidence: the owner's 4.78-second screen recording shows multiple chats entering with native blue/grey bubbles during the transition, then their glass appearing when the conversation wallpaper is ready. The earlier inspector captured `no_texture=430` in BUBBLE_GLASS_FREQUENCY and a sequence of SOURCE_INVALIDATED/SOURCE_READY. This proves a drawable-to-glass readiness gap, but does not isolate which merged PR increased its visibility. In the source, `NativeBubbleGlass.draw()` explicitly takes the native fallback while `ConversationBackdropSource.texture()==null`. A correctly blurred texture cannot be synthesized from a wallpaper that has not yet been observed.

Mitigation: queue the existing verified wallpaper disk preload at the beginning of `AppLiquidGlass.doHook()`, instead of after hook installation. For WhatsApp's actual `Conversation` activity only, observe the decor/session and call `syncSharedBubbles()` on `STARTED`, before `RESUMED`, so its first global-layout callback can begin the isolated wallpaper render earlier. The normal `RESUMED` path remains and revalidates preferences and materials. Existing strict `contentKey` matching and native fallback remain unchanged; a previous chat's unverified wallpaper must never be painted.

Safety: no wallpaper/image content logged, no rendering on the UI thread, no arbitrary previous-chat texture substitution, no extra per-frame invalidation, and no lifecycle changes for HomeActivity. The source still paints natively if no verified texture has been prepared in time; eliminating that scenario requires further device evidence about first-frame layout timings and cache-key eligibility. Added source-regression tests for lifecycle order and verified preview matching.

Validation: automated PR CI (unit tests, lint and debug compilation, then owner-only signed preview) is required; not yet physically tested on the Samsung device. Device acceptance: enter different chats and return repeatedly, including a chat with a different wallpaper, observing any native blue/grey frame and BUBBLE_EARLY_PREWARM / SOURCE_READY timings. If flashes persist, collect a single bounded Element Inspector capture taken during opening; distinguish `no_renderer` vs `no_texture` vs `unsupported` rather than broadening the fallback unsafely.


## In-chat remote typing/recording indicator glass — 2026-11-12

Owner's new metadata-only Element Inspector capture (2026-11-12; `com.whatsapp.Conversation`, 342 visited, `truncated=false`) coincides with the small **in-chat** transient voice-recording indicator shown while the *other participant* records a voice message. It disappears when their voice note arrives. This is **not** the outgoing/local `voice_note_stub` or `voice_note_btn` and **not** the contact-header `conversation_contact_status` TextEmojiLabel already treated by the merged date/view-once PR. The capture names those other views but does **not** identify a separate indicator host. WhatsApp's in-chat activity bubble may be view-backed or Canvas-only. Do not infer the drawable owner from `shared-bubble-draw` (a framework NinePatch hook), and do not alter the stable message bubble renderer indiscriminately.

Branch `fix/inchat-presence-bubble-glass-20261112` based on merged master. The safe first implementation adds an *incoming-side-only* native-glass path for a view-owned `NinePatchDrawable` when its resource name or class contains a specific typing/recording/composing/presence role, its drawable is **exactly** that view's background or foreground, it is a small left-side host within `conversation_layout`, and no local composer/recorder/header ancestor is involved. It reuses the existing `NativeBubbleGlass` wallpaper source, optics, original native silhouette and native fallback; it never substitutes a drawable, changes content/receipts, or applies a guessed solid fill. On a failed or ambiguous match, the original WhatsApp pixels are drawn normally. Because the capture did not establish the actual indicator ID/draw owner, this route is a *bounded candidate*, not device-verified coverage.

The Element Inspector's previous activity snapshots sampled only the upper 43% of the screen plus audio/player-named views; that excludes unnamed status bubbles just above the composer. It now includes a separate bounded `activity` event with `stage=presence-resume-.../presence-manual-handle` carrying bottom-of-chat small view metadata and a `fg` drawable class. During an explicitly armed inspector session, the native NinePatch draw route also emits deduplicated `BUBBLE_PRESENCE_DRAW` for small callback-owning chat views (ID/class/geometry/backdrop identity/short ancestor chain, no text, contacts, media, bitmap or audio). `BUBBLE_PRESENCE_GLASS` is emitted on a successfully rendered matched host. Existing upper-screen and player samples remain intact.

Static regression tests cover fail-closed scoping, distinct header/local recorder, exact drawable identity, incoming-only scope and bottom-region instrumentation. CI is required for Java unit tests, lint and compilation. Physical coverage remains unverified until the owner captures while the small in-chat microphone bubble is actually visible. If the next `presence-*` / `BUBBLE_PRESENCE_DRAW` trace shows a different native host or custom Canvas path, extend only the proven path in the same PR; do not generalize all NinePatch draws or guess a row ID. Validate disappearance/reappearance, typing bubbles, audio arrival, no blue bubble flash, no changes to blue read ticks and no extra first-frame delay. No merge without owner instruction.


## PR #161 CI failure and native bubble assertion — 2026-11-12

CI run `43233781048` on head `1cfd5b4` failed solely in `:app:testWhatsappDebugUnitTest` (695 tests, 1 failure). `NativeBubbleGlassTest.hookCountsEveryCallAndLeavesUnrecognizedDrawsNative` line 304 asserted the exact previous condition `if (drawDetachedDate(...) || drawViewOnceBackground(...)) {`, which was extended by the new **explicitly scoped** `drawInChatPresenceBubble(...)` route. The production Java code and test classes had compiled; lint, debug compile check and signed 24h preview were skipped because the mandatory test gate failed. Commit `c959315` updates that assertion to verify the three recognized special-native routes while continuing to require exactly two `param.setResult(null)` call sites in the hook and default `NOT_REGISTERED` native fallback. No production change for this CI repair. Await the current head's CI, including lint, debug compilation and signed preview. Physical in-chat recording-indicator coverage remains unconfirmed.
## Receipt signal feasibility and first on-device trace — 2026-11-11

PR #160, branch `feat/receipt-signal-probe-phase1-20261111`. Current main already contains #158 (bubble prewarm) and #159 (native receipt tint restored).

User A tested with consenting test account B, sent messages in one direct chat, reacted to a message *received* from B, then asked B to open the conversation again. The captured log contains only three lines (20:04:16.847, 20:04:23.915, 20:04:32.208, Fortaleza), all `stage=receipt_insert schema=X.9xM ints=A00:5 match=chat_only field_count=5`. The `elapsed_ms` numbers identify session arming at ~19:57:46.736. **No event matched the target outbound message**, and code 5 remains unclassified. The app's `ToastViewer` only responds to code 13 as message read; code 5 is not enough to assert read. Coincidence with recipient opening the chat is inconclusive, especially because multiple messages were sent around 20:04. The export lacked the start/selection lines, likely due to circular-buffer loss, so don't guess which message was originally selected.

First probe revision had an architectural blind spot: it pinned just the first outgoing message, while the user's reaction references a message *from B*. The follow-up on the same PR now anchors the first direct chat, observes up to 12 outbound message IDs/row IDs in RAM (anonymous slots) and adds a strictly opt-in hook to the same `ActionUser(FMessageWpp, String, boolean)` method used by `WppCore.sendReaction`. This records `reaction_attempt` metadata when that host method is invoked by a native or module reaction. It is **an outgoing action attempt**, not a server acknowledgement and not proof B viewed the reaction. If the native WhatsApp UI uses another sender path, the marker may never appear; diagnose, don't speculate. Receipt insert events now emit schema field names/types once per class and `slot` for exact message/row matches. Unknown numeric codes remain unknown, never auto-classified. All logs are metadata-only, names/IDs/JIDs/emoji/message text are not emitted. Bounded to 10min, 128 matched/512 total stored callback observations, 12 outbound target IDs.

Test plan: install the new signed PR preview after CI; start **continuous** tag-filtered Logcat in Termux *before* enabling/restarting the module, so `armed`, `reaction_hook`, `target_selected`, `reaction_attempt`, `receipt_schema` and `receipt_insert` are captured. Run delivery-only negative control; opening chat with read receipts ON/OFF; A reacting to B's message; B opening chat after the reaction; B reacting to A's sent message; keep action timestamps distinct. Use only two controlled accounts and no raw message dumps. Source-of-truth instructions: `docs/RECEIPT_SIGNAL_FEASIBILITY.md`.

Critical limitation: this still **does not** read all server callbacks or decrypted protocol nodes. Phase 2 should locate a validated decoded-ingress dispatch boundary in the actual installed WhatsApp DEX and observe bounded, allowlisted envelope metadata, then independently find reaction-specific incoming updates. An Android broadcast from Tasker is local, not a remote read acknowledgement. Do not recolour ticks until a specific signal is independently linked to a message and calibrated against positive and negative controls.

Validation required: Android CI, signed artifact and device check. No merge. Keep PR independent of visual glass code.

## 2026-11-24 — Text Bubbles gesture diagnostic

- Branch: `diagnostic/liquid-glass-row-touch-20261124`. Base: `acc231dbaa16342e66c226aa6a591cd5c086a0bd` (`master`). Installed module SHA remains unknown. The owner isolated Text Bubbles. The prior logs contain render routes and activity dispatch entry, but no per-row touch outcome. The fill mutation, renderer ownership, rebind, and listener interaction remain hypotheses.
- The diagnostic observes native dispatch, interception, click/long-click, parent interception requests, recycling through adapter getView, and visual route/fill events. It selects the message-list row under a test touch. It records a bounded hierarchy, class and local object identities, drawable state and Boolean results. It reads adapter/view structure without reading adapter items, text, media, message identifiers, touch coordinates in logs, or database records.
- On a test device with synthetic messages, record module and WhatsApp version/build before collecting. Run `adb shell setprop log.tag.WaEXBubbleTouch DEBUG` before entering the test conversation. Start `adb logcat -v threadtime -s WaEXBubbleTouch:D '*:S'`. Each Conversation start arms one window for up to 60 seconds and 600 lines. Leaving the conversation ends it. Compare a fresh window per case, including an ordinary row, a fresh special row and an already unavailable synthetic row. Use tap, long press, swipe-to-reply and scroll/rebind in separate passes if needed. Capture native baseline and Text Bubbles with the same synthetic setup. Use Inspector NAVIGATE only in a separate comparison; use `WaEXGlassDiag` only in a separate probe comparison. Do not use historical messages. Set `adb shell setprop log.tag.WaEXBubbleTouch INFO` when finished.
- Interpret the trace by comparing selected row identities, dispatch/interception results, cancellation, listener identity and bind boundaries. Scope is the native Conversation ListView with `android.R.id.list`; a renamed or different list, unobserved override, hook cap or very large subtree can limit coverage. MOVE payloads are omitted. Framework/override callbacks can nest. Geometry selects a row for observation and does not determine the actual native hit target or media availability.
- This branch is diagnostic only. No root cause or interaction fix is verified. T01–T10 require test-account comparison, including the negative media case and visual parity. T11–T12 include host structure checks and still require runtime trace review. T13 is delegated to PR CI because the local Gradle wrapper cannot download its distribution.

## 2026-11-25 — Differential gesture probe in PR #175

Device result on `111c1eec`: glass off worked. Glass on with `WaEXBubbleTouch=INFO` failed. Glass on with `WaEXBubbleTouch=DEBUG` worked. Each condition used the same APK and a force-stop. Inspector had restored interaction independently. `WaEXGlassDiag=DEBUG` alone had not. The submitted 466-line capture contains no `WaEXBubbleTouch` lines. The old DEBUG property controlled both diagnostic activation and event logging. Missing lines leave the actual hook target, installation status and callback execution unverified.

In that build, the Conversation lifecycle resolved and installed a hook on the concrete or inherited activity dispatch before row/adapter inspection. The first matching ACTION_DOWN could then resolve and install row and adapter hooks, reflect on listeners, format metadata and write it to logcat. A change at either installation boundary may affect ART dispatch or compiled callers through LSPosed. Reflection, handler timing, rebinding and Inspector's overlay/lifecycle are separate explanations. Neither a passing empty hook nor an Inspector comparison proves ART deoptimization: a hook also changes the native entry path and timing. We do not explicitly deoptimize any method, force a rebind, change a view or intercept a gesture.

The replacement driver reads `debug.waex.bubbletouch` once per WhatsApp process. Empty property means dormant. Explicit modes emit a separate WARN marker `WaEXBubbleMode` with the effective mode, glass scope, phase and activity hook installation status. Active callback modes emit a bounded summary on leaving Conversation or after 60 seconds. The `empty` controls use an unoverridden Xposed callback and emit only the activation marker. Detail events go to `WaEXBubbleTouch` at INFO in `log` and `full`. Legacy log-tag settings do not arm this driver. Use a clean process for each trial, because removing the hook may not restore ART compilation state.

| Compare | Isolation |
| --- | --- |
| `off` → `resolve` → `empty` | No touch method resolution → reflective resolution → register the same Activity dispatch hook with empty callbacks |
| `empty` → `late-empty` | Install at Conversation STARTED vs 500 ms after STARTED, with the same resolved target |
| `empty` → `callbacks` → `list` → `row` | Empty callbacks → count activity callbacks → find the list → hit-test visible row |
| `row` → `hierarchy` → `reflect` → `format` → `log` | Walk selected subtree → read listener fields → build payloads without log I/O → emit the same payloads |
| `hierarchy` → `row-resolve` → `row-hooks` → `row-watch` | Resolve list/row/child gesture methods → install empty hooks → execute read-only gesture observers |
| `row` → `adapter-resolve` → `adapter-empty` → `adapter-watch` | Adapter lookup and getView resolution → empty hook → count native rebinds for the selected row |
| `full` | Combined observation plus detailed native/visual events, intended for correlation |

Use Termux with root on the test device. Leave Text Bubbles on and the Inspector off, keep the other settings fixed and use synthetic messages. Prefer long press as a repeatable interaction. Use a fresh equivalent test message in each pass if testing native opening. Wait for a fresh `phase=ready` marker before interpreting a trial and keep taps at the same interval after opening the conversation. For `late-empty`, test after the readiness marker. Repeat off/resolve/empty in both orders before moving to the other branches. For adapter modes, select the test row, then scroll it out and back to exercise recycling. Zero selected row binds means that comparison did not exercise a matching rebind.

```sh
wa_test() {
    su -c "setprop log.tag.WaEXGlassDiag INFO; setprop log.tag.WaEXBubbleTouch INFO; setprop log.tag.WaEXBubbleMode WARN; setprop debug.waex.bubbletouch $1; am force-stop com.whatsapp"
    su -c 'getprop debug.waex.bubbletouch'
    su -c 'logcat -b main -v threadtime -T 1 -s WaEXBubbleMode:W WaEXBubbleTouch:I "*:S"' |
        tee "$HOME/wa-bubble-$1.log"
}
wa_test off
```

Open WhatsApp and enter the test conversation after starting the capture. Leave the conversation to collect a summary, then stop capture with Ctrl+C. Run `wa_test resolve`, `wa_test empty` and the remaining comparisons separately. End with `su -c 'setprop debug.waex.bubbletouch ""; am force-stop com.whatsapp'`. For WhatsApp Business, use `com.whatsapp.w4b` in both commands. A missing marker invalidates the trial for causal comparison. No device actions were performed from the development session.
