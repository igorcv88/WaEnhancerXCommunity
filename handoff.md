# Agent handoff

This is shared working state for Codex, Claude, GPT, Antigravity, and subsequent agents. See `AGENTS.md` for the rules. Update this document after each task; preserve decisions and evidence instead of treating earlier plans as completed work.

## Receipt indicator and device glyphs (2026-12-27)

Branch `ccr-2fb17ef8-d64p7s`. Owner report: the receipt indicator (`hide_seen_view`) was greyed out, and its emoji dots and the phone/computer emoji looked bad.

- Cause of the grey switch: `blueonreply` locks `hideread` with `setEnabled(false)`, and AndroidX disables every dependent of a disabled preference. The dependency is removed in both preference XMLs and in `waex_settings_map.json`; the indicator also covers groups, view-once and per-contact hiding. `PreferenceDependencyTest` guards it.
- Receipt state is now `ReceiptGlyphView`: struck-through eye (held), open eye (sent), both in the timestamp colour, with a toast on tap. The view-once play button tint is blue/amber instead of pure green/red.
- Device source is a `TextGlyphSpan` over an invisible marker in the timestamp, tinted from the text paint. It replaces the emoji suffix.
- Owner device result on the first preview (2026-12-27): both eye states and the phone glyph draw on text rows, light on glass. The owner disliked the blue eye and wavered on showing nothing once sent; the grey open eye replaces it, because an empty slot cannot be told apart from a message without a record. Owner has not confirmed this choice.
- Six received messages in that capture had no device glyph. Likely cause, not confirmed: the device exists only on the live message and was stored only when its row was bound. It is now also stored on arrival (`HideSeen.recordDeviceSource`), with a fallback to WhatsApp's `message_details.author_device_jid`. That schema was written from memory and not checked against a host database; if it is missing, one `Message device lookup failed ... (schema)` line is logged and the lookup stops.
- Record lookup is per message on a cache miss. Before, a batch release or LRU eviction removed the indicator until the process restarted.
- "Sent" means the module authorized and queued the receipt, not that the server confirmed it. In a release of more than `PendingReceiptBatch.MAX_SEND` (50) messages, older rows are marked released without being sent and also show as sent.
- Validation: debug compile, unit tests, lint and the CI Python checks. Glyphs were rendered in a browser mock only. Only the first preview ran on a device.
- Next: install the PR preview, restart WhatsApp, then check the switch with Send Blue Ticks upon Reply on; the glyphs in text, media, voice, sticker and view-once rows, light and dark; and the held-to-sent change after a reply and after a reaction, confirming blue ticks on the sender's phone. This doubles as the open **Send Blue Ticks upon Reply** retest below; reaction release is not verified.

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
