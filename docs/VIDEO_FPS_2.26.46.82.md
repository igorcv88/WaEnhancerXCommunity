# WhatsApp 2.26.46.82 (264608200): FPS/bitrate regression

## Reproduction and evidence

With the old forced-60-FPS preference enabled, a HEVC input trimmed inside WhatsApp triggered H.264 transcodes at 1088 x 1936, 30 fps, requested bitrate **60 bps**. Turning off only that preference restored a requested bitrate of 13,855,515 bps, with both resulting videos reported visually good. A gallery-pretrimmed file could take a different processing path and did not reliably reproduce the issue.

Offline DEX audit of the exact supplied APK:

| DEX | SHA-256 |
|---|---|
| classes6.dex | 7e14bd116ffff9c8bf10f5fecebac75dd98f4cf0feec85ab95557b5df39c8d9a |
| classes13.dex | edf3be561fb358ba077817f99dbf375ab312db8a74e46c76b4842a07ee352bab |

- X.RlA.toString() explicitly associates A02:I with frameRate (DEX instruction offset 0x009a); A01:I with baselineBitRate (0x0084); A04:I with mainHighBitRate (0x008f); A00:F with outputAspectRatio (0x003b). The legacy positional mapping skips the aspect-ratio string without skipping its actual field, shifting subsequent field assignments.
- X.RlA.A00() computes encoder bitrate using A01/A04. These must not be changed by the FPS preference.
- X.8oA.toString() associates A00:I with frameRate, A0C:Integer with maxFrameRate and A0D:Integer with sourceFrameRate.
- A call site of X.Ru1.A05(...) overwrites X.RlA.A02 using X.8oA.A00 after resolution correction (classes6 instruction offsets 0x04f3-0x04f5). Correcting only the former return value does not cover that path.
- X.Rhf.A00(X.RkB) serializes RkB.A03:I as fps (0x00b3-0x00b7).
- X.SKU.Cwu and X.SKW.Cwu read RlA.A02 and pass it into X.R5e.A00(...), which sets MediaFormat's frame-rate key independently from bitrate. X.SKq and X.SKr consume the same FPS field for software encoders.

## Proposed behavior

Retain the existing preference in both settings surfaces. Gate the audited profile by both DEX hashes. Raise the relevant FPS target/cap in ProcessVideoQuality and correct the actual frame-rate parameter; reconcile with source FPS at the VideoLite encoder boundary. Hardware paths check the actual selected codec, not a MIME-wide codec list. Known inputs below 60 fps keep their original rate; known inputs above 60 are capped at 60. Unknown metadata requests 60, without any claim of interpolation or actual frame count. No global MediaCodec hook and no FPS-related writes to bitrate fields. Unknown DEX profiles retain native behavior, with a diagnostic warning.

## Selected-encoder review fix

Both hardware Cwu implementations call Rud.A02(MediaFormat, RZq, Qex, Rb8, Rud) synchronously, either directly (SKW) or through Rud.A07 (SKU/SKW). RZq.A01 holds the allocated MediaCodec. Rud.A02 calls configure at DEX offset 0x001a. A scoped, thread-local hook checks that instance's capabilities for the actual MediaFormat size/MIME before configure and synchronizes both the FPS field in RlA and MediaFormat. A lower verified rate is chosen if needed; an unavailable capability query falls back conservatively to at most 30 FPS and lets native configure/error handling proceed. Software and unrelated codec paths are unchanged. Logs distinguish verified capability from conservative fallback.

## Physical acceptance (required before merge)

1. Enable video quality, real resolution and 60 FPS; force-stop/reopen the host.
2. Use a verified 60 fps source, send unedited, then trim inside the host and send in HD. Repeat with a 30 fps control; test AVC and HEVC, both short and long.
3. Compare actual output codec, dimensions, duration, size, avg_frame_rate, frame timestamps and decoded frame count (not just container-declared FPS). Verify 60 fps motion is retained, no frame duplication for known 30 fps input, bitrate remains sane, audio sync and receiver playback work.
4. Confirm the log contains verified FPS profile installed and the per-encoder source/target/bitrate fields. Confirm 60 bps is absent from video encoding.
5. Test preference off, native 30 fps capture, statuses and unrelated calls; no regression. Verify unsupported sizes/rates fail safely.
6. Check CI and signed test APK. The offline audit is not runtime validation.

No raw personal media or logs included. This profile is specific to the audited DEX files, not a universal port for future versions.
