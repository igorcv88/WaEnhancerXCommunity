# Agent handoff

This is shared working state for Codex, Claude, GPT, Antigravity, and subsequent agents. Read `AGENTS.md` and `ARCHITECTURE.md` first. Update this document after each task; preserve decisions and evidence instead of treating earlier plans as completed work.

## Composer motion follow-up (2026-12-19)

PR #192 on `feat/conversation-clear-glass-controls`. The supplied recording shows stationary glass during native icon motion and a diameter change after camera removal. Use 48dp decorations on ordinary rows, keep multiline height and track the clip and camera from pre-draw. The legacy animation clock is a fallback inferred from the video, pending device confirmation. Native hit targets and recorder are unchanged. Nine geometry methods passed in a standalone Java harness. Check CI and test typing, deleting, multiline, reply and recording with the preview before merging.

## Handoff split (2026-12-22)

Branch `ccr-488719fd-9us27p`, documentation only. This file now holds current state. The previous 2,302-line file is kept byte for byte in [docs/handoff-archive/handoff-history-through-2026-12-19.md](docs/handoff-archive/handoff-history-through-2026-12-19.md); its relative links are written from the repository root. The lists below were condensed from it. Older "device check pending" notes there were not all re-triaged. No code, build or device check was run.

## Open pull requests

- [#191](https://github.com/igorcv88/WaEnhancerXCommunity/pull/191), `fix/video-quality-413`: HD video quality, inline search and composer motion. Its handoff entries are on that branch.
- Dependency bumps #193 and #194.
- #192 (the composer motion entry above), #186 and #185 are merged.

## Standing owner decisions

The newest instruction wins. Check the archive entry before reversing one.

- Do not merge, or dispatch the manual release or preview workflows, without an explicit owner request.
- Owner style preference: clinical, direct, no cheerleading.
- Add a pt-BR string (`res/values-pt`) for every new string (stated for the media library work).
- Liquid Glass never draws a static or tinted fallback, Battery Saver included. Without a safe capture it draws no glass.
- The floating navbar look is approved: do not change its optics as a side effect.
- Recorder, pause/resume, draft re-entry, normal input geometry and full-conversation wallpaper were accepted on device (#117). Keep those paths frozen.
- Bubble Colors tints the glass (linear-light colour filter) and never changes its opacity. Darkening or covering needs a new decision.
- The app-chrome profile contour (1.49x the bar's on dark backdrops, below the 1.6x in `tools/test_glass_rim_contrast.py`) is accepted. That check fails for this reason and the script is not in CI.
- Media library: kept copies look and behave like normal received media, without view-once or ephemeral restrictions. Keep-view-once and Restore-into-WhatsApp default on. Manual saves go to `DCIM/WhatsApp View Once` (view-once) or `DCIM/WhatsApp`. View-once has its own chip in WhatsApp's per-contact media screen.
- Screenshots, recordings and device captures with chat content stay local (`Handoff/` is ignored). Diagnostics log metadata only.

## Pending physical tests

Each needs a signed preview and the owner's device; details are under the same date or PR in the archive.

- Composer motion (#192): typing, deleting, multiline, reply, recording.
- Liquid Glass material layers and segmented chrome (#192): the five checks in [docs/LIQUID_GLASS_CLEAR_CONTROLS_2026-12-18.md](docs/LIQUID_GLASS_CLEAR_CONTROLS_2026-12-18.md).
- Dark veil: compare header tint, top wash, blur and refraction on a fixed synthetic background. The projected-underlay change `aa43e30d` is untested and is not a confirmed fix. Tint left unset inherits the legacy opacity wash.
- #186 upstream ports: the four acceptance groups on 2.26.38.74 and 2.26.46.82.
- Media viewer (#185) and view-once bubble metadata (2026-12-11).
- Media library device checks in [docs/MEDIA_LIBRARY.md](docs/MEDIA_LIBRARY.md).
- WhatsApp 2.26.46.82: the port was approved and listed as supported (consumer only). Hide Seen, two-endpoint receipts and tablet panes were not exercised; see [the compatibility report](docs/compatibility/whatsapp-2.26.46.82.md).
- Inline home search, the `fab_second` suppression and the rare Groups page skip (2026-11-04).
- In-chat remote typing/recording indicator glass (2026-11-12): the host view is not yet confirmed.

## Open work and decisions

- Deferred from #186: pending-status transfer and temporary file ownership, extra locked-chat surfaces, WhatsApp 2.26.48. Each needs matched host fixtures.
- Receipt-signal probe (#160): inconclusive. See [docs/RECEIPT_SIGNAL_FEASIBILITY.md](docs/RECEIPT_SIGNAL_FEASIBILITY.md). Do not recolour ticks without a signal linked to a message.
- Text Bubbles gesture failure (#175 differential probe): no root cause established.
- LID-keyed per-contact privacy (upstream `8db37f4`) needs an owner migration decision.
- Upstream framework migrations (Kotlin UI, YukiHookAPI, preference transport, DataStore, status/history) were authorized on 2026-10-06 and are not done. The sequence is under "Pending migration program for a new instance" in the archive; confirm with the owner before starting.
