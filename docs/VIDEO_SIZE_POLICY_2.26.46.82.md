# WhatsApp 2.26.46.82 (264608200): HD video quality and the HTTP 413 limit

Companion to `VIDEO_FPS_2.26.46.82.md`. Same audited host: `classes6.dex` `7e14bd11…8d9a`,
`classes13.dex` `edf3be56…ab`. Static analysis (jadx on the hashed DEX files) plus the owner's
physical evidence. This profile is not a universal port.

## Revision 4 (2026-12-17): where the modified profile was lost

Device log `WAEX_MEDIAQUALITY_DIAG2.log` (rev 5cabffd4): the tier hook ran (tiers 1/2 -> HD
profile, tier 7 native), yet the encodes were 478x850 @ baseline 1.6 Mbps (request 1.36) and
720x1280 @ 3.0 Mbps (request 2.55), AVC 60 fps. The decompile shows why:

| Step | What it reads |
|---|---|
| `PlayableMediaProcessor` (encoder parameters) | the job's **final** spec `7nl.A06()` (`7nj`/`7nk`/`7ni`): `Ru1.A05(maxEdge=A04, shortEdge=A05, allow2160p=A0F)` gives the size; `RlA.A01 baseline = A03`, `min(A03, sourceBitrate*factor)` when `A0G`; `RlA.A00()` asks the encoder for `0.85*baseline` (High profile) |
| `8hD.A02` Jarvis path (`JarvisIngestionQualitySelector`, upload-risk/MOS model) | builds `new 8oA(limit, edge, bitrate, 30, 0, shortEdge, ...)` from its own ladder, never calling `8bu.A01`: the 478x850 / 1.6 Mbps encode, forced through `videoShortEdge=478` |
| `8hD.A01` shortcut (`8Jj`) | returns `8bu.A01(7)` directly: edge 1280, 3 Mbps, the 720x1280 encode |
| `8oA.A00` copy helper | always carries limit, edge, short edge, allow2160p and keepsSourceBitrate over from the base spec |
| `Ru1.A05` | snaps the edge to the host classes 640/848/1280/1920/3840 (3840 only with allow2160p); a positive short edge overrides the edge |

So the tier-3 profile we modified only fed the quality picker and the size estimates. Adding tiers
cannot fix it: the Jarvis spec is not a tier.

**Fix (`VerifiedSendSpec` + `VideoSendPolicy`)**: the policy is applied to the spec the job carries.
`8hD.A02` (after) covers every branch, Jarvis included, with the real trimmed duration; the job
constructors are a backstop (full source duration, never larger) for specs that bypass it.

- `videoMaxBitrate` = delivered video bitrate that fits the budget on the clip's duration:
  `budget * 0.98 / duration - 160 kbps audio`. `keepsSourceBitrate=true` keeps the host's
  `min(source)` bound, so short clips are not inflated above the source.
- `videoShortEdge=0` (removes the Jarvis 478p lock); `videoMaxEdge` = 2160p class when real
  resolution is on, the hardware AVC encoder runs that size at the target frame rate (fluidity
  first), and the delivered bitrate gives >= 0.05 bits/pixel/frame; otherwise the 1080p class.
  Example: 85.71 s 4K60 at 160 MiB -> ~15.2 Mbps -> 1080p60 (0.03 bpp at 2160p would be softer);
  a 20 s clip -> ~65 Mbps -> 2160p60 when the encoder supports it.
- `videoLimitMb` = budget in decimal MB (raw-upload size check).
- Overshoot: at `Rud.A02` (configure, inside `SKU/SKW.Cwu`) the request becomes
  `min(host request, baseline / 1.24)`, so the delivered bitrate is the baseline instead of
  1.24x it; it never raises the host's request.
- Original-quality specs (`videoMaxBitrate == Integer.MAX_VALUE`) stay native. Editor duration
  (`VerifiedEditorDuration`) and FPS (`VerifiedVideoFrameRate`) are unchanged.
- Diagnostics: `final spec ...` / `job ... backstop` (before -> after), `resolution src= ... ->
  WxH` (what `Ru1.A05` produced), `encoder ... baseline= request= -> capped`.

The 1088x1936 / ~25 Mbps result of the old Community build came from a constructor hook on every
`8oA` (fixed 24 Mbps, edge 3840; the size is most likely the 1080p class aligned to 16) plus target-size writes after
`Ru1.A05`; it reached the encoder because it changed every spec, including the final copy, and it
overflowed the server limit on long clips because nothing tied the bitrate to the duration.

### HEVC (investigated, still not forced)

`PlayableMediaProcessor` maps the spec codec to the encoder: `7o6` (AVC) -> `forceAvcEncoding`
and, with prop 8074, the AVC High profile/level; `7o5` -> `requiredVideoLiteCodec = QgU.A09`,
which is **AV1** (`video/av01`), not HEVC; `7o7` -> no forced codec (VideoLite chooses, the HEVC
path) and `8Dq` lowers its bitrate by prop `A3X` percent; `7o8` (VP9) throws. `8hD.A02` selects
`7o7` only for request quality 8, and `X.7PO` (DualUploadUtil) gates HEVC on server props and
adds a compatibility variant. The device has `c2.qti.hevc.encoder` (hw), but encoder
availability does not show that recipients (WhatsApp Web/desktop, older phones) receive a
playable variant, nor how the server treats an HEVC upload without the dual variant. Forcing
`7o7` would bypass that gate; it needs a recipient matrix first and is not part of this fix.

## Policy (revision 3, 2026-12-17)

Goal: send the full clip at the highest perceptible quality, with one hardware encode, and never
cut it. Two separate things, previously tangled in one field:

1. **Duration is never limited.** The editor shortened the selectable range of a large clip from
   the same ProcessVideoQuality size limit (`X.8oA.A02`) that feeds the encode budget. Both reads
   are now decoupled: see "Editor duration" below.
2. **Size is a budget on the encode bitrate**, enforced by the host's own adaptive calculation:
   the budget (`video_limit_size`, default 160 MiB worst case) is converted to the native
   `videoLimitMb`, and `Ru1.A03(limit, durationMs)` yields the highest bitrate whose file fits
   it for the clip's real duration. A clip that already fits keeps its source bitrate (the native
   `keepsSourceBitrate` bound), so quality is lowered only when the server limit demands it.
   Nothing is silently trimmed or converted; a server refusal still shows the host's Retry.

## What was wrong

`X.8hD.A02` (final spec builder) computes the encode bitrate natively and returns a **copy** of
the ProcessVideoQuality spec built through its constructor:

```
videoMaxBitrate = min(spec.A03, w*h*Ru1.A00(limitMb, w, h, 9, durationMs))          // adaptive
keepsSourceBitrate: also min(Ru1.A03(limitMb, durationMs), sourceBitrate)
```

A constructor hook (the original one, and the first version of this PR) ran *after* that copy and
overwrote the native result with a fixed 24 Mbps (`baseline` equalled 24,000,000 in the logs), so
the native adaptive budget never governed the encode. The encoder also overshot its VBR request by
23.8%. That is how an 85.7 s 4K60 clip became about 273 MB and was refused with HTTP 413.

## What changed

- The ctor hook is gone on the verified host. `VerifiedVideoQuality` adjusts only the profile that
  `X.8bu.A01(int, long)` returns for the HD tier (3), before the native calculation:
  `keepsSourceBitrate=true`, `videoMaxBitrate=max(native, 200 Mbps)` (a ceiling the native `min()`
  applies), `videoLimitMb = floor(budget / 1.2)` and with "real resolution" `allow2160p=true` +
  `videoMaxEdge=max(native, 3840)` (the host's own switch for output above 1080p; its tiering and
  codec clamps still choose the size, including intermediate sizes between FHD and UHD).
- The 1.2 divisor is the encoder overshoot headroom: the Qualcomm AVC encoder in VBR was seen
  producing 1.238x its request (asked 20.4 Mbps, got 25.2). Native fits 95% of the limit, so the
  worst-case file is `limit * 0.95 * 1.238 <= budget` (unit-tested for every slider position).
  Default 160 MiB -> limit 133 -> worst case about 165 MB, below the 189,480,326-byte video the
  server accepted (the refusal threshold lies between that and 239,844,409 bytes; not exact).
- Entitled original-quality tiers (`8bu.A01` other cases) and every other quality are untouched.
- Prop `14447` is forced false only inside the video gate. Prop `5549` is read only by
  `StatusPrivacyBottomSheetDialogFragment` (status HD option).
- The CBR write is removed: it targeted a field that does not exist in `X.8oA`.
- `video_limit_size` keeps key/type/schema; range 100..1800 (step 20), default 160. Legacy stored
  30..90 never had an effect and now mean 160. Accounts with the original-quality entitlement can
  raise it; others should stay under the server limit.
- FPS is unchanged (`VerifiedVideoFrameRate`).
- Unverified hosts keep the previous behavior (limit 90, 24 Mbps, legacy resolution hook).

## Which tier reaches the encoder (physical log, revision 3)

The device log showed AVC encodes at 478x850/1.6 Mbps and 720x1280/3.0 Mbps: the 480p/720p
presets (`8bu.A01` tiers 1/2; 8/9 are their enum-carrying variants). The HD toggle in the picker
requests tier 3 only. "HD by default" therefore needs the lower presets answered with the HD
profile: the hook calls `8bu.A01(3, durationMs)` for tiers 1, 2, 8, 9 and returns that spec, so the
native HD profile and the policy both apply. Original (10), the 15 fps preset (4) and the other
tiers stay native; each tier seen is logged once.

## Editor duration (`VerifiedEditorDuration`)

`VideoComposerViewModel.A00(spec, vm, long fileBytes, long durationMs)` and `X.8jc.A01(media,
spec, long fileBytes, bool x4)` shrink the selectable range to `duration * limit / fileBytes` when
the source is larger than the spec limit; `X.8jc.A00(media, spec, double)` is the duration that
fits the limit at the estimated bitrate, folded by `min()` into `X.8jc.A04`'s range (tiers 11 and
6). With a 133 MB native limit an 85 s 4K60 clip (1.28 GB) would be cut to about 8 s without this.
The first two now receive a zero file size, the third reports no bound; the status 30 s limit,
the server maximum durations and the minimum range stay native. Methods are found by exact shape;
any mismatch rolls the whole profile back to the native HD behavior. Static only: confirm on
device that the trim handles span the full clip and that the encode log shows the full duration.

## HEVC and dual upload (investigated, not forced)

`X.8hD.A02` already sets the spec codec to the `X.7o7` type (not AVC `X.7o6`) under host
conditions, and `X.7PO` (DualUploadUtil) gates HEVC with encoder capability plus server props
(`AbstractC80688Ca.A2h/A2i`) and sends a second, compatible variant for recipients that cannot
decode it. The owner's encodes used `c2.qti.avc.encoder`, so the native conditions were not met.
HEVC is therefore left to the host: forcing it would require overriding server-controlled props
and the recipient-compatibility fallback, which cannot be validated statically. AV1 has no
verified encode/transport/playback path (the spec's codec enum lists it, nothing selects it).
The encoder MediaFormat is built in `R5e.A00` (mime enum `QgU`, bitrate, frame rate, optional
AVC profile/level); `RlA` has no codec field. A probe now logs the mime/bitrate that reach the
encoder and the device's HEVC encoders, as the evidence for any HEVC decision.

## Transport findings (static)

| Topic | Evidence |
|---|---|
| Raw (no transcode) upload | `PlayableMediaProcessor`: skip reasons are `TranscodeRequired` (kept unless the source is host-compatible, not flagged, and the spec codec is AVC `C7o6`), `FileSizeOverLimit` (`fileBytes/1e6 > spec.A02`, unit "Mb"), `BitrateOverLimit` (skipped when `keepsSourceBitrate`; else `sourceKbps > spec.A03/1024 * (headroom+100)/100`), frame rate over `maxFrameRate`, plus two further validators (`X.8Me`, `X.8Md`). An HEVC source (the 4K60 test file) always needs a transcode to AVC. |
| Original quality | `8bu.A01` case 10 (`OriginalQualityVideoTuning`): JSON props `size_limit_mb` (clamped to 1800, default 180), `max_edge` (3840), `max_frame_rate` (240); `maxBitrate=Integer.MAX_VALUE`, `keepsSourceBitrate=true`, `allow2160p=true`. |
| Eligibility | `X.8fu.A01/A02` + `X.8QW`: option 6 requires `C17960qZ.BqN(ORIGINAL_QUALITY_MEDIA)`, a member of the subscription-entitlement enum `X.1Et` (themes, icons, profile badge, ...). Without it the host logs `MediaQualityOriginalOption/send/original-downgraded-to-hd` and opens `AuraUpsellBottomSheet`. The entitlement comes from the account's subscription state, not from a local setting. |
| Express | The "express path" is the hash-reuse (dedup) path, with telemetry `express_path_bytes_saved_sla` / `overall_leverage_express_path_type`; it is not a larger-file route. The test uploads had `uploadIsReuse=false`. |
| Category | WAM `overallMediaType`: 3 (video) was refused at 273,063,928 bytes with 413; 8 (document) accepted 1,282,763,089 bytes, both with upload mode 8, MMS version 4, streaming false. The limit is therefore enforced per media category by the server. Accepted video: 189,480,326 B; refused: 239,844,409 B. The exact value is unknown. |

## Conclusion on the remote limit

Nothing found in the client sets or can raise the server's limit for a conventional video message.
The only native route to a larger video limit is the entitlement-gated original-quality option;
forcing it, changing the media type, the endpoint, the 413 handling, or faking sizes would be a
bypass of a remote restriction and was not done. A 4K60 HEVC clip transcoded to AVC at source-like
quality is far above the accepted size, so on an account without that entitlement it is expected
to hit 413 again.

## Alternatives (none implemented, none lowers quality silently)

1. If the account is entitled, pick the native "Original" quality in the composer (untouched here).
2. Send as a document (validated: 1.28 GB accepted), at the cost of the inline video presentation.
3. Lower the slider (explicit ceiling), which feeds the native budget, if smaller files are wanted.

## Owner account (confirmed 2026-12-17)

The quality picker offers only the boolean HD toggle; there is no "Original" option. The account
therefore lacks the `ORIGINAL_QUALITY_MEDIA` entitlement, so HD (tier 3) is the only native
quality path, and its ceiling is the server's limit for the video category. For this account:

- Videos under that limit (accepted: 189 MB) go through HD at the native adaptive quality.
- A long 4K60 clip transcoded near source quality will most likely exceed it and show Retry
  (HTTP 413). No policy in this module changes that, and none silently re-encodes smaller.
- The only route proven to carry 1.28 GB is sending as a document.

## Open decision (owner)

A hardware-only, single-pass encode with the bitrate bound above is implemented. Still open:
HEVC (needs device evidence that recipients on the official app play it and what dual upload
sends) and a pre-upload size check (see below).

## Open questions

- The exact server limit for the video category; only a physical A/B can show it (the new build
  with the 85.71 s clip will give one more data point).
- Output-size verification before upload has no confirmed extension point (candidates: native
  `C9VQ.DTB` output validators).
