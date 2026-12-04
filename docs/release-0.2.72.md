# Raven System Control 0.2.72

Stable release following Odin 3 validation of the recent fan, LED and notification updates.

## Included features

- Compact LED page with touchable ring segments, independent ring power, whole-ring editing and separate saved LED profiles.
- Independent alignment, Rotate and multicolor Chase in either direction. Chase has one fading tail; disabled sections remain off.
- Fan temperature-source selection and optional directional speed ramps. Screen-off custom cooling parks in OEM Smart, then resumes after wake checks.
- Protected stock fan/CPU profiles, separate custom profiles, safety monitoring and independent watchdogs remain enabled.
- Routine fan, CPU/GPU and LED notifications default to hidden while recovery failures retain their separate alerts.
- Compatible Game Assistant profile selection, Follow global and passive Raven tile subtitles.

## Validation and compatibility

Tested on Odin 3 / Android 15 using **modified AYN firmware 1.0.0.187 (Raven build label 192)** and Game Assistant **2.0-raven.192.2**. Raven labels describe modifications to the AYN 187 base, not separate AYN firmware releases.

- The final preview completed 21 live fan lifecycle checks and 30 game-bridge/safety checks: sensors, ramps, background/sleep guards, Smart standby handoff, wake resume, game entry/exit, custom global-profile restoration, stock takeover and independent lease recovery.
- A real zero-valued diagnostic temperature source was substituted only in the temporary fan-session configuration to exercise the production safety fallback without heating the device or writing sensor values. The actual Game Assistant test app remained foreground afterward; repeated updates and reopening the profile picker did not restart custom cooling. Successful recoveries remained silent. Recovery-failure alert classification was checked; a real hardware recovery failure was not induced.
- The **exact stable APK** passed an in-place upgrade with saved profile/settings maps and recovery checksums intact, Sport-to-Smart switching, and a saved mixed-disabled Rainbow profile through standby/wake. The two disabled positions stayed dark from the first instant, with no flash or second blackout. Original settings and lighting were restored and visually confirmed; the temporary profile and tools were removed.
- Stable APK code, resources and hardware helpers are byte-identical to 0.2.71-preview. Only Android version metadata and signing entries differ. The unchanged preview LED checks also cover app/tile profile application, all-disabled wake, both-ring effects and stock takeover. CPU/GPU safeguards are unchanged; the full CPU workload suite was not repeated for this metadata-only promotion.

Odin 2 testing remains paused; its older coverage is retained without claiming a new current-build qualification. Current direct-segment behavior on unmodified AYN 187 has not been separately qualified. Game Assistant integration and above-shade choosers require their compatible optional system components. See [firmware compatibility](FIRMWARE-COMPATIBILITY.md).

No screenshots are included.

**Package:** `dev.odin.controls` · **Version code:** `97` · **APK SHA-256:** `21e4ddde9848f934eb14ccead72d1d21fcba9ca4cd01635dbe8d28eef06e5786`
