# Raven System Control 0.2.75-preview

## Sidebar and fan editor

- Full-height sidebar background extends behind the status and gesture bars. Safe-area padding stays inside the sidebar and page so controls remain clear of system bars. Keyboard spacing is handled separately.
- Visible **Add point** button and live point count. Expand a three-point custom curve up to eight points, then drag the new points. Long-press insertion remains available; Add point disables at eight. Changes edit the draft until saved or applied.
- Standard custom graph shows **0%**, then **50–70%** while running. Extended mode shows Off and **10–100%**. Temperature limits, monotonic curves and safeguards remain enabled. Stock references remain read-only; turn off Manual speed to edit curve points.
- Manual speed sits directly below the graph. Temperature source and Fan speed ramp share a row, with labels above darker selectors and visible arrows.
- Fan and Performance profile save rows match LEDs: name field, **Save profile**, **Delete**. Stock profile names remain protected.

## Targeted device validation

The exact uploaded APK was checked on Odin 3 / Android 15 using **modified AYN firmware 1.0.0.187 (Raven build label 195)**. The Raven label identifies modifications to the 187 base, not a separate AYN firmware release.

- In-place upgrade preserved the saved profile/settings maps and original recovery checksums exactly.
- Sidebar bounds covered the full 1080-pixel landscape window height. The owner confirmed the background reached behind both bars, with no bottom strip and buttons clear of the bars.
- Actual Add point button expanded the draft from three through eight points, then disabled. A newly added point was dragged, and the eight-point draft survived a cold app restart.
- Actual long-press insertion, manual-mode editing guard and read-only stock Smart graph passed.
- With the keyboard open, the profile-name field and Save button remained above it.
- Original profile/state maps and draft were restored exactly; recovery checksums and tile layout matched. Lighting was untouched. Smart cooling and Normal performance remained active throughout. Temporary test reader removed.
- Build, curve expansion/serialization and existing policy checks passed. Fan, LED and CPU/GPU hardware helpers and safety limits are unchanged.

**Scope:** Named fan-profile Save & apply was not exercised; this check verified draft persistence without changing active cooling. Light appearance, portrait and alternate navigation modes still need separate visual coverage. Odin 2 testing remains paused; no new current-build Odin 2 or unmodified-187 qualification is claimed. Existing compatible Game Assistant/SystemUI requirements remain. No screenshots are included.

**Package:** `dev.odin.controls` · **Version code:** `100` · **APK SHA-256:** `b37e10ca53126e168a0e41b2489d75c0cf293e6f0ce5c8e02d38ee83db454534`
