# Raven System Control 0.2.71-preview

## LED controls

- Compact Odin 3 LED page with the profile selector on one row, larger ring previews and a compact profile name/Save profile/Delete row.
- Tap a preview section to edit it. Each ring has independent Enable and Segments switches; Segments off makes the ring one color target.
- Center Effects buttons use a dark background. Each popup has mutually exclusive Rotate colors and Chase toggles, one Counterclockwise toggle and a clear Alignment dropdown. Added space below the profile selector.
- Either ring can run alone or use a different effect/direction. Rotate keeps the enabled colors lit; multicolor Chase uses each section's own color with one fading previous section at 50%, 33%, 16%, then off. Disabled positions stay dark.
- Color popup actions are Cancel, Default and Save. Save retains only the selected light edit; Apply to all lights is removed.

## Included fan policy update

This release also includes the fan sensor/ramp and sleep-handoff work validated during local 0.2.66 development: CPU average remains the default; compatible Odin 3 devices can choose CPU hottest, GPU hottest or battery. Optional directional ramps use 1–20 percentage points per second. Screen-off custom sessions park in OEM Smart, cancel their heartbeat and resume after wake checks, yielding to an external mode change. Existing thermal, sensor-loss and expired-lease safeguards remain enabled. Compatible Game Assistant backup support for these fields was previously checked with app version 2.0-raven.192.2.

## Validation

The exact 0.2.71-preview APK was checked on Odin 3 / Android 15, using **modified AYN firmware 1.0.0.187, Raven build label 192**. This is not a separate AYN firmware release.

- Saved a mixed-disabled LED profile and applied it through both the app dropdown and the actual Raven LED tile. After standby, the same six sections returned and the two disabled positions stayed dark from the first instant, without flashes or a second blackout.
- Saved an all-disabled profile; all eight sections and both parent ring switches stayed off through standby and wake, with no flash.
- Original profiles, settings, lighting journal, recovery checksums and notification-shade layout were preserved. Temporary profiles and the test reader were removed, and the owner confirmed original Rainbow colors/brightness restored.
- Host build/policy checks, 29 hardware regression groups and four fan policy fixture groups passed. Public source recompiles to the exact tested Java class bytes.
- Both-ring Rotate/Chase, opposite directions and stock LED takeover/standby passed during the preceding 0.2.70 feature checks. The 0.2.71 changes simplify the power labels and picker footer; the final saved-profile/all-off checks above use the uploaded 0.2.71 APK.

Odin 2 live testing remains paused; no new current-build Odin 2 or unmodified-187 qualification is claimed. Game Assistant integrations and above-shade choosers still need their compatible optional system components. Screenshots are not included.

**Package:** `dev.odin.controls` · **Version code:** `96` · **APK SHA-256:** `1543f1c6f2f3a70ae656ae6fff0cb2888fed5eece2ec365a3046c0701213e83b`
