# 0.2.91

Stable release of the tested 0.2.90-preview payload. Fan and LED profile choices use bare text/radio options without filled button backgrounds. Popup containers, selection indicators, responsive three-column grids, usable hit areas and fixed LED controls remain intact. The app fallback is included; the above-shade popup is provided by a separate compatible SystemUI build, not bundled in this APK. CPU chooser layout is unchanged.

Includes the preceding preview's asynchronous CPU/LED boot-and-unlock refresh. Startup requests stop after both tiles publish their actual state, with a bounded retry budget. Shade callbacks do not gain hardware probes or profile application. Profiles, ownership handoff, safeguards and recovery alerts are unchanged.

## Checks and compatibility

- Exact signed stable APK installed on Odin 3 / Android 15, modified AYN firmware 1.0.0.187 (Raven build label 204), with already installed SystemUI 49. No SystemUI downgrade, firmware installation or reboot was needed.
- Stable and 0.2.90-preview APK payloads are byte-identical for compiled code, resources and hardware helpers. Only AndroidManifest version metadata differs, in addition to the APK signing envelope.
- Actual hosted Fan and LED choosers opened with three columns, Smart/Rainbow Rotate selections and fixed LED footer. Live hierarchy/geometry and the active compiled background-clearing styles were checked; no profiles or power controls were applied. No screenshots were captured.
- Original profile/settings maps, Game Assistant device-protected preferences and database, Stick Control data, native correction/mapping data, recovery files and tile layout were verified unchanged. Original Rainbow Rotate remained active. Only expected ART cache and startup-generation bookkeeping changed. Temporary test tools were removed.
- Existing host suites, 63 startup lifecycle checks, 16 boot-receiver checks, compilation, signature verification and alignment passed. The preceding 0.2.89-preview real-reboot evidence covers first-use readiness after unlock; that reboot test was not repeated for this metadata-only stable build.

Other themes, orientations, larger font scales, full fan/CPU workload tests, profile switching and standby were not rerun for this appearance-only change. Existing control qualification remains as documented; no new Odin 2 or unmodified-187 qualification is claimed. Raven labels such as 204 identify modifications of the AYN 187 base, not additional AYN firmware releases. Firmware/SystemUI files and private device backups are excluded.
