# WhatsApp 2.26.46.82 (264608200): HD video quality and the HTTP 413 limit

Companion to `VIDEO_FPS_2.26.46.82.md`. Same audited host: `classes6.dex` `7e14bd11…8d9a`,
`classes13.dex` `edf3be56…ab`. Static analysis (jadx on the hashed DEX files) plus the owner's
physical evidence. This profile is not a universal port.

## Policy

No size, duration or bitrate cap is imposed on a send. The module only feeds the host's own
adaptive calculation with the most permissive inputs the host defines for its original-quality
profile, and never lowers a native value. If the server refuses the upload, the host's native
failure (Retry) is shown; nothing is silently re-encoded smaller, trimmed or converted.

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
  `keepsSourceBitrate=true` (native bound: never above the source bitrate),
  `videoMaxBitrate=max(native, 200 Mbps)` (a ceiling the native `min()` applies),
  `videoLimitMb` = the slider (default 1800, the host's own clamp for its original-quality tuning),
  and with "real resolution" `allow2160p=true` + `videoMaxEdge=max(native, 3840)` (the host's own
  switch for output above 1080p; its tiering and codec clamps still choose the size).
- Entitled original-quality tiers (`8bu.A01` other cases) and every other quality are untouched.
- Prop `14447` is forced false only inside the video gate. Prop `5549` is read only by
  `StatusPrivacyBottomSheetDialogFragment` (status HD option).
- The CBR write is removed: it targeted a field that does not exist in `X.8oA`.
- `video_limit_size` keeps key/type/schema; range 100..1800 (step 100), default 1800 = no extra
  limit. Legacy stored 30..90 never had an effect and now mean 1800. Lowering it is an explicit
  user choice that feeds the native budget and the raw-upload size check.
- FPS is unchanged (`VerifiedVideoFrameRate`).
- Unverified hosts keep the previous behavior (limit 90, 24 Mbps, legacy resolution hook).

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

A quality-reducing fallback is deliberately not implemented. If wanted, the least intrusive form
is an explicit opt-in setting (off by default) that applies a duration-aware size budget, using
the native `Ru1.A03` formula, only to HD sends, and is shown as such. Without it, the owner
chooses per send: HD (may fail on long clips) or document.

## Open questions

- The exact server limit for the video category; only a physical A/B can show it (the new build
  with the 85.71 s clip will give one more data point).
- Output-size verification before upload has no confirmed extension point (candidates: native
  `C9VQ.DTB` output validators).
