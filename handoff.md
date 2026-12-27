# Agent handoff

This is shared working state for Codex, Claude, GPT, Antigravity, and subsequent agents. See `AGENTS.md` for the rules. Update this document after each task; preserve decisions and evidence instead of treating earlier plans as completed work.

## Blurred view-once previews and full message footer (2026-12-27)

Branch `ccr-2fb17ef8-d64p7s`, restarted from `master@3fcc8420` after #196 and #191 were merged on the owner's instruction. Their pending device checks below stay open; the owner approved #191 without a recorded device result.

- New setting `media_library_view_once_blur` (Media, under the media library): off, per conversation (default; blurs nothing until a conversation is picked), or all conversations. Read when WhatsApp starts, like the other settings. The two active modes add a "Blur/Show view-once photos" item to the conversation's ⋮ menu; it applies at once. In "all" mode the item exempts one conversation. Each mode stores its own choices in WhatsApp's private preferences (`ViewOnceBlur`), under both the LID and the phone JID.
- Owner test of the PR preview (2026-12-27, screenshot): blur works on a photo and a video, with the time, device glyph and eye in the footer. The setting was hard to find and the look was rejected as "muito grosseiro e amador". The panel inside WhatsApp is built from `res/raw/waex_settings_map.json`, which had no media library entry at all, and the menu item was hidden while the mode was off, the old default. Both fixed; `tools/test_app_only_runtime.py` now checks the map.
- Look (`PreviewVeil`): one smooth Gaussian over the photo, 3.8% of the longer side, original brightness. Owner feedback so far: visible blocks rejected as "grosseiro e amador"; Instagram's "Sensitive Content" cover given as reference for the texture; a match of it (7.5%, darkened by 20%, `e4397cff`) rejected on device as too dark and too diffuse, because a gym photo and a selfie looked the same. Goal: the owner can tell what kind of photo it is, a bystander cannot. The bubble receives only the small blurred bitmap. If blurring fails it receives a plain colour, never the photo.
- **Open:** one received view-once photo does not open on tap; swiping to it from another item works. A native click listener that may be absent was one suspect: the bubble now has its own (`makeBubbleOpen`), but the owner reports on `e327e90f` that the photo still does not open. Token, gallery and viewer code treat it like any other item. The next log decides where the tap stops: no `view_once_bubble_tapped` means the touch never arrives (see `view_once_bubble_covered_by_*`); otherwise `gallery_started`, `gallery_token_missing`, `gallery_start_failed_*` or `gallery_no_activity` follows.
- The owner approved the blur of `e327e90f` ("perfeito esteticamente"): do not retune it. The photo/video label was removed on request; the play symbol on videos is enough.
- PR preview artifacts are now the bare APK (`upload-artifact@v7`, `archive: false`), without zip, checksum or build-info files; commit and SHA-256 are in the run summary.
- Scope: the preview in the conversation. The contact's "View once" tab, the module gallery and the opened photo are not blurred. Tapping the preview opens the original, as before.
- Footer (`ViewOnceMetaLine`): time, sending device, then own ticks or the receipt eye, matching text rows. It follows the switches of the device indicator and the receipt indicator, and the custom time format (`CustomTime.formatOrNull`).
- Eye on view-once rows: `HideSeen`'s receipt gates use the `VIEW_ONCE_TYPE` record for view-once, but the footer eye only looked at `MESSAGE_TYPE`, so it could be missing. The view-once record now decides, in the native footer too, where every `date_wrapper` of the row is bound.
- View-once receipts on demand (owner decision 2026-12-27: "É pra visualizar tudo", and "opened" only when that message's read receipt was sent). A reply, reaction or the manual chat button now also releases reads held as `VIEW_ONCE_TYPE`; before, only `MESSAGE_TYPE` rows were released. With Send Blue Ticks upon Reply on, "opened" is held until the message's own read receipt is released, then sent if the user had opened it, and goes out normally for later openings. This replaces the always-hide of `hideonceseen` and Ghost Mode for view-once in that mode only.
- Opening is recorded as the new `VIEW_ONCE_OPENED_TYPE` (ordinal 2, no schema change). Tapping a presented preview opens the module's copy, which WhatsApp never sees, so that tap counts as opening (`SeenTick.onViewOnceCopyOpened`), in on-demand mode only. Opening from the "View once" tab or the module gallery does not count. Chats known only by LID are not recorded, as with reads.
- Validation: see the PR for checks. `PreviewVeilTest` and `ViewOnceBlurTest` cover the blur and the policy. The new look and the receipts have no device result yet.
- Next, on a device: tap the photo that did not open and read the log; long-press and multi-select on view-once bubbles; set each mode and restart WhatsApp; toggle from the menu in a direct chat and a group; check the first frame when opening the chat and fast scrolling; footer on photos and videos with and without a caption, received and own, light and dark; that the eye matches the text rows. With a second phone as sender: open a view-once without replying (no blue tick, not opened); reply (blue and opened); reply without opening (blue, not opened), then open it (opened); repeat with a reaction and in a group. Logs: `WaEnhancerX/Receipts`, `chat release type=` and `opened release`.

## Receipt indicator and device glyphs (2026-12-27)

Merged as PR #196. Owner report: the receipt indicator (`hide_seen_view`) was greyed out, and its emoji dots and the phone/computer emoji looked bad.

- Cause of the grey switch: `blueonreply` locks `hideread` with `setEnabled(false)`, and AndroidX disables every dependent of a disabled preference. The dependency is removed in both preference XMLs and in `waex_settings_map.json`; the indicator also covers groups, view-once and per-contact hiding. `PreferenceDependencyTest` guards it.
- Receipt state is now `ReceiptGlyphView`: struck-through eye (held), open eye (sent), both in the timestamp colour, with a toast on tap. The view-once play button tint is blue/amber instead of pure green/red.
- Device source is a `TextGlyphSpan` over an invisible marker in the timestamp, tinted from the text paint. It replaces the emoji suffix.
- Owner device result on the first preview (2026-12-27): both eye states and the phone glyph draw on text rows, light on glass. The owner disliked the blue eye and wavered on showing nothing once sent; the grey open eye replaces it, because an empty slot cannot be told apart from a message without a record. Owner has not confirmed this choice.
- Six received messages in that capture had no device glyph. Likely cause, not confirmed: the device exists only on the live message and was stored only when its row was bound. It is now also stored on arrival (`HideSeen.recordDeviceSource`), with a fallback to WhatsApp's `message_details.author_device_jid`. That schema was written from memory and not checked against a host database; if it is missing, one `Message device lookup failed ... (schema)` line is logged and the lookup stops.
- Record lookup is per message on a cache miss. Before, a batch release or LRU eviction removed the indicator until the process restarted.
- "Sent" means the module authorized and queued the receipt, not that the server confirmed it. In a release of more than `PendingReceiptBatch.MAX_SEND` (50) messages, older rows are marked released without being sent and also show as sent.
- Validation: debug compile, unit tests, lint and the CI Python checks. Glyphs were rendered in a browser mock only. Only the first preview ran on a device.
- Next: install the PR preview, restart WhatsApp, then check the switch with Send Blue Ticks upon Reply on; the glyphs in text, media, voice, sticker and view-once rows, light and dark; and the held-to-sent change after a reply and after a reaction, confirming blue ticks on the sender's phone. This doubles as the open **Send Blue Ticks upon Reply** retest below; reaction release is not verified.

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

PR #192 on `feat/conversation-clear-glass-controls`. The supplied recording shows stationary glass during native icon motion and a diameter change after camera removal. Use 48dp decorations on ordinary rows, keep multiline height and track the clip and camera from pre-draw. The legacy animation clock is a fallback inferred from the video, pending device confirmation. Native hit targets and recorder are unchanged. Nine geometry methods passed in a standalone Java harness. It was merged as `b6bfeb6`; typing, deleting, multiline, reply and recording still need the device check below.

## Handoff split (2026-12-22)

Branch `ccr-488719fd-9us27p`, documentation only. This file now holds current state. The previous 2,302-line file is [docs/handoff-archive/handoff-history-through-2026-12-19.md](docs/handoff-archive/handoff-history-through-2026-12-19.md). Its text is unchanged except for 15 relative link targets, rewritten from `docs/` to `../` so they resolve from the new folder; the original is `git show b6bfeb6:handoff.md`. `ONEMATE_MATERIAL_2026-10-12.md`, linked there, was never committed.

The whole file was then read in five segments and compared with this one. That added the decisions, evidence and open items below, plus [docs/REGRESSION_NOTES.md](docs/REGRESSION_NOTES.md), and corrected stale statements in `ARCHITECTURE.md`. "Archive L123" is a line number in the archived file. Whether an old pending check was later done without being recorded is unknown. No code, build or device check was run.

## Open pull requests

- [#191](https://github.com/igorcv88/WaEnhancerXCommunity/pull/191), `fix/video-quality-413`: HD video quality, inline search and composer motion. Its handoff entries are on that branch.
- Dependency bumps #193 and #194.
- #192 (the composer motion entry above), #186 and #185 are merged.

## Standing owner decisions

The newest instruction wins. Check the archive entry before reversing one.

- Do not merge, or dispatch the manual release or preview workflows, without an explicit owner request.
- Owner style preference: clinical, direct, no cheerleading.
- Add a pt-BR string (`res/values-pt`) for every new string (stated for the media library work).
- Liquid Glass never draws a static or tinted fallback, Battery Saver included. Without a safe capture it draws no glass: panes and chrome become transparent, and message bubbles show WhatsApp's native bubble.
- Glass bubbles have a uniform rounded body without a tail (archive L1987). The body, call bubbles and tinted colour are approved on device.
- The owner's bubble side setting was "Received messages only" on 2026-11-03 (archive L2001), so native outgoing bubbles in his captures are not a defect. Check the current setting first.
- The floating navbar look is approved: do not change its optics as a side effect. At rest it shows only WhatsApp's small native green indicator; the glass bubble exists only in motion. A tap is one continuous gesture that grows while travelling and collapses slightly slower, with a fixed duration that ignores the animator scale. Rejected on device: a resting pill or vapour bubble, and separate rise, travel and land steps (archive L661-679).
- On home, rows scroll behind the header and search pill, not in a card below them (archive L1332).
- Conversations with the glass contact header hide the status bar and restore it on exit (archive L1498).
- Scrolling behind the header and expanded footer, the bright rim and the default app-chrome refraction are approved (archive L1486).
- `fab_second` stays hidden on every home tab, Calls included; no dial-pad replacement is wanted (archive L465).
- Icon-mode search filters the home list in place and never opens WhatsApp's `SearchFragment` (archive L455).
- In group chats the media viewer shows the sending participant, not the group title.
- Recorder, pause/resume, draft re-entry, normal input geometry and full-conversation wallpaper were accepted on device (#117), and so were the adaptive composer, recorder and header colours, reply appearance and date position (#128, archive L1824). Keep those paths frozen, except for the scoped #192 composer geometry that still awaits its device check.
- Bubble Colors tints the glass (linear-light colour filter) and never changes its opacity. Darkening or covering needs a new decision.
- The app-chrome profile contour (1.49x the bar's on dark backdrops, below the 1.6x in `tools/test_glass_rim_contrast.py`) is accepted. That check fails for this reason and the script is not in CI.
- Media library: kept copies look and behave like normal received media, without view-once or ephemeral restrictions. Keep-view-once and Restore-into-WhatsApp default on. Manual saves go to `DCIM/WhatsApp View Once` (view-once) or `DCIM/WhatsApp`. View-once has its own chip in WhatsApp's per-contact media screen.
- Screenshots, recordings and device captures with chat content stay local (`Handoff/` is ignored). Diagnostics log metadata only.

## Pending physical tests

Each needs a signed preview and the owner's device; details are under the same date or PR in the archive.

- Composer motion (#192): typing, deleting, multiline, reply, recording.
- Liquid Glass material layers and segmented chrome (#192): the five checks in [docs/LIQUID_GLASS_CLEAR_CONTROLS_2026-12-18.md](docs/LIQUID_GLASS_CLEAR_CONTROLS_2026-12-18.md).
- Dark veil: compare header tint, top wash, blur and refraction on a fixed synthetic background. The projected-underlay change `aa43e30d` is untested and is not a confirmed fix. Tint left unset inherits the legacy opacity wash. With header tint set explicitly to 0% on preview `c23bfa20`, the log showed `tint=0.0` and the owner confirmed the header looked correct. `conversation_background` already covers the header there, which contradicts that commit's rationale (archive L23).
- #186 upstream ports: the four acceptance groups on 2.26.38.74 and 2.26.46.82 (archive L45-50), and call push with DND on and off (L33).
- Media viewer (#185) and view-once bubble metadata (2026-12-11).
- Media library device checks in [docs/MEDIA_LIBRARY.md](docs/MEDIA_LIBRARY.md).
- WhatsApp 2.26.46.82: the port was approved and listed as supported (consumer only). Hide Seen, two-endpoint receipts and tablet panes were not exercised; see [the compatibility report](docs/compatibility/whatsapp-2.26.46.82.md).
- Inline home search, the `fab_second` suppression and the rare Groups page skip (2026-11-04).
- In-chat remote typing/recording indicator glass (2026-11-12): the host view is not yet confirmed. Capture it with the Inspector while the bubble is visible.
- Expanded business (FMX) header: final frame pacing and margins, search from each state, chat switching, 2.26.38.74 and account variants (archive L132-139, L161-165).
- Custom emoji font: the span fix after #97 was never confirmed (steps in archive L604-610).
- Glass on sticker and media timestamps with native ticks (#159), bubble flash on chat entry (#158), reply and voice-note colours after scrolling stops (#149), and the conversation-only hiding of the global audio strip (#134, archive L1936).
- Headers-only home glass: rows did not appear behind the header capsule; the later fix is unconfirmed (archive L1386-1396).

## Open work and decisions

- Deferred from #186: pending-status transfer and temporary file ownership, extra locked-chat surfaces, WhatsApp 2.26.48. Each needs matched host fixtures.
- Receipt-signal probe (#160): inconclusive. See [docs/RECEIPT_SIGNAL_FEASIBILITY.md](docs/RECEIPT_SIGNAL_FEASIBILITY.md). Do not recolour ticks without a signal linked to a message.
- **Send Blue Ticks upon Reply** released nothing for normal or quoted replies on 2.26.33.76 with #82, although delivery receipts worked. #83 added logs and fallbacks without a device result. Retest on the current build; the decision table is in archive L1422-1450 and the wider receipt matrix at L942.
- Text Bubbles gesture failure (#175 differential probe): no root cause established. Same APK: glass off works, glass on fails, and glass on with the touch probe at DEBUG or the Inspector armed works. A pass with diagnostics on is not evidence. Protocol: archive L2274-2302.
- Global Smart Always Typing (`always_typing_global*`) has settings and a tile but no hook reads it. Implement or remove it.
- The first slow swipe after opening WhatsApp sometimes snapped the navbar bubble back; never investigated (archive L783).
- Home scrolling with glass exceeded the 120 Hz GPU budget in October (GPU median 9 ms, before OneMate). Candidate: one shared backdrop recording per window. Measure with `dumpsys gfxinfo` first (archive L1379-1398).
- Not approved, each needs its own decision: Seen Trace, cross-clone export, extra Tasker broadcasts, theme replacement, an alternate downloader. Deferred upstream features: per-chat translation, call recordings through MediaStore, contact-picker fallbacks (archive L983-987).
- LID-keyed per-contact privacy (upstream `8db37f4`) needs an owner migration decision.
- Upstream framework migrations (Kotlin UI, YukiHookAPI, preference transport, DataStore, status/history) were authorized on 2026-10-06 and are not done. The sequence is under "Pending migration program for a new instance" in the archive; confirm with the owner before starting.
