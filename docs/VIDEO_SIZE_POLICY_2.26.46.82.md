# WhatsApp 2.26.46.82 (264608200): HD video size policy (HTTP 413)

Companion to `VIDEO_FPS_2.26.46.82.md`. Same audited host: `classes6.dex`
`7e14bd11…8d9a`, `classes13.dex` `edf3be56…ab`. This profile is not a universal port.

## Cause (physical evidence, not re-investigated)

HD sends of a 85.7 s 4K60 clip failed with `MediaUploadTransfer/upload-error/response-code=413`
(`failed_too_large`). The transcode asked the encoder for 20.4 Mbps (0.85 x the 24 Mbps ceiling the
module forced) and the VBR encoder overshot by 23.8%, giving about 273 MB. A 189,480,326-byte
file was accepted on the same route; 239,844,409 bytes was rejected. The same file sent as a
document was accepted, so the limit is category-specific, not a universal file-size limit. The
exact threshold is unknown; no value (200 MB or 200 MiB) is assumed.

## Static findings (jadx on the hashed DEX files)

| Target | Finding |
|---|---|
| `X.Ru1.A03(int sizeMiB, long durationMs)` | `sizeMiB*1048576*8*0.95*1000/durationMs - 96000` bps, clamped to int, null when not positive. Units are MiB. Reproduced by `VerifiedVideoBudget.targetVideoBps`. |
| `X.8hW.A00`, `X.8jc.A00` | Estimators: `min(maxBitrate, w*h*Ru1.A00(...))`; with `keepsSourceBitrate` also `min(..., Ru1.A03, sourceBitrate)`. They size the *estimate*; they were not what set the encode bitrate in the observed runs (baseline equalled the forced 24,000,000). |
| `X.8oA` (ProcessVideoQuality) `toString` | A02 videoLimitMb, A04 videoMaxEdge, A03 videoMaxBitrate, A00 frameRate, A0G keepsSourceBitrate, A0F allow2160p, A0C maxFrameRate, A0D sourceFrameRate. Verified positional against the 19 fields; the module now addresses them by exact name and type. |
| `X.8bu.A01(int,long)` case 3 (HD) | `allow2160p=false`, edge/bitrate from server props (3659, 4685, 8bh.A01). This is why the output is FHD (1088x1936) even with `videoMaxEdge=3840`: `Ru1.A05` maps the edge through `AbstractC120087l.A00(edge, allow2160p)`. |
| `X.8bu.A01` case 10 (original quality) | `size_limit_mb` up to 1800 (default 180), `max_edge` up to 3840, `max_frame_rate` default 240, `maxBitrate=Integer.MAX_VALUE`, `keepsSourceBitrate=true`, `allow2160p=true`. Server-configured and entitlement-gated; not forced. |
| Prop `5549` | Read only by `StatusPrivacyBottomSheetDialogFragment` (the status HD option). Default false. |
| Prop `14447` | Read only in `X.8hD.A02`; it gates the native profile-selection path (`r11`), blocking the original-quality route when true. |
| `X.RlA.A00()` | Encoder bitrate: baseline A01 or main/high A04 by profile level; A04 defaults to `max(0.85*A01, 655000)` and is cached on first call. |
| `X.RkB` | A08 durationMs (long), A07 bitrate, A00 audioTrackBitRate, A06/A04/A05 width/height/rotation, A03 fps. |
| `Cwu` of `X.SKU/SKW/SKq/SKr` | Encoder preparation; receives `(Context, RkB source, RlA params, Qju, RNO)`. Already hooked for FPS; the last point where source duration and the final bitrate are both known. |

## Policy

- `videoquality` off: nothing is touched, including props `5549` and `14447` (previously `14447`
  was forced false even with HD off).
- Budget = `video_limit_size` slider, 90..160 MiB, default 160. Legacy stored 30..90 all produced
  90 before, so they map to 90 (no regression). 160 MiB (about 168 MB) sits below the
  189,480,326-byte accepted file.
- At encoder preparation the effective bitrate (`RlA.A00()`) is lowered, never raised, to
  `((budget*MiB*8*0.95*1000/durationMs) - max(audio, 96000)) / 1.2`. 1.2 is the headroom under the
  observed 1.238 overshoot. Worst case for 160 MiB stays under 189 MB for any duration (unit tests).
  Unknown duration applies no cap. Floor is the host's 655,000 bps.
- `ProcessVideoQuality` (verified host): limit = budget; `videoMaxBitrate = max(native, 24M)`;
  real resolution on: `videoMaxEdge = max(native, 3840)` and `allow2160p = true`, so the host's
  own tiering and codec clamps pick the resolution (no custom dimension math, no upscaling). Real
  resolution off: native edge and `allow2160p`.
- No CBR forcing: the previous attempt wrote a field that does not exist in `X.8oA`, so it never
  applied (logs show `bitrate-mode=1`, VBR).
- FPS is unchanged and independent (`video_maxfps`).
- Unverified hosts keep the previous behavior (limit 90, 24 Mbps, legacy resolution hook) with the
  dead CBR code removed.

## Known gaps

- Final output size is not verified before upload: no host extension point was confirmed. The
  native output validators (`C9VQ.DTB`, e.g. `X.93O`) are a candidate, unexplored. The cap is
  instead proactive and calibrated to the observed overshoot; the log records the nominal size.
- For a trimmed clip the metadata duration may be the untrimmed one, which only lowers the bitrate.
- `allow2160p` plus codec limits: whether the selected AVC encoder accepts 2160x3840 at 60 fps is
  decided by the host's clamps and the FPS hook's capability check; verify on device.
- Raising `videoLimitMb` above 90 also widens the host's direct-send eligibility
  (`FileSizeOverLimit`), so unprocessed files up to the budget may be sent as is. Not validated.
