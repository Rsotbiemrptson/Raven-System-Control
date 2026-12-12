# Raven System Control 0.2.80

Stable release of the tested 0.2.79-preview code. The APK keeps the existing signing identity for in-place updates.

## Changes

- Shared Raven surfaces, persistent edge-to-edge sidebar, Dark mode with Follow system, and consistent popup framing.
- Synchronized color wheel, RGB sliders/numeric fields, hex and preview. Presets use the five other Raven defaults plus shared cyan; dots and picker actions have no button backgrounds.
- Approved locked Raven icon template with the orange bottom feather and System Gear symbol, matching the app and repository icon.
- Portrait ring controls, narrow navigation and Advanced actions fit their text. About and License use the shared geometry.
- Fan graph supports three to eight draggable points and Add/hold insertion. Fan/Performance save rows are compact. A stock-mode refresh no longer replaces a selected custom fan editor; Active still reports actual cooling.

## Verification

The exact 0.2.80 APK passed guarded 55% fan and conservative CPU/GPU underclock application, safety-guard status, restoration to Smart/Normal, mixed-disabled LED standby/wake and all-disabled wake checks. The owner observed no flash. Original profiles/settings, green lighting, recovery and lighting journals, and tile layout were verified restored; temporary tools were removed.

All 94 compiled classes, resources and hardware helpers are byte-identical to the accepted 0.2.79-preview. Its broader Odin 3 checks include all three stock CPU modes, eight-point fan Save/application, protected stock names, custom-editor/stock-mode synchronization, saved LED profiles from app and actual Raven tile, stock takeover/standby, and all-off wake.

Test platform: Odin 3, Android 15, modified AYN firmware 1.0.0.187 with Raven build label 197. That label is not a separate AYN firmware release. No new firmware component is bundled. Optional above-shade and Game Assistant integrations retain their existing feature-specific requirements.

Odin 2 testing remains paused. Historical coverage remains documented; this release does not claim fresh Odin 2 or unmodified-187 qualification. No sustained workload or induced overheat test was needed for this metadata-only stable promotion. Thermal safeguards and conservative recovery remain enabled; routine successful handoffs are silent and recovery failures retain alerts.

## Artifact

- Package: `dev.odin.controls`
- Version code: `105`
- SHA-256: `e1d8aa2f0234649d386a69bbad10cefca90830ec2a95588628d23adeb4ac0cb0`

No screenshots are included. The repository retains the owner's README arrangement and existing history.
