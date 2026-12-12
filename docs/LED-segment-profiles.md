# Odin 3 LED ring controls

The LED page has two independently controlled rings. Each ring has four physical sections: top-left, top-right, bottom-right and bottom-left. Raven maps the controller orientations so both rings line up.

## Editing and power

- **Segments on:** tap a section of the preview to open its color wheel, RGB sliders/numeric fields, hex entry, brightness and on/off switch.
- **Segments off:** tap the ring to choose one color and brightness for all four of its sections. Changing editing mode alone preserves the existing pattern.
- **Enable:** turn the complete ring on or off while retaining its section settings.
- **Cancel / Default / Save:** Cancel restores the previous lighting while Raven still owns it; Default chooses icon orange; Save applies and retains the selected edit. Complete six-digit hex values and picker gestures preview live.

The profile dropdown applies a selected profile. In portrait, Enable and Segments stack below each ring so their labels remain visible. The compact name, Save profile and Delete row manages saved LED profiles. Profiles/export retain all eight section colors, brightness values and enabled flags. Disabled sections keep their saved color/brightness and have their RGB channels disabled. Empty rings also clear the OEM ring-enable flags.

## Independent effects

Tap the center **Effects** button for a ring's controls:

- **Rotate colors** and **Chase** are mutually exclusive; both off leaves the pattern still. New Rotate activation is unavailable with only one visible color.
- **Counterclockwise** off selects clockwise; either ring can use either direction independently.
- **Alignment** chooses a saved quarter-turn offset. A full turn returns to 0°.
- Rotate moves the colors among the enabled sections, keeping them lit and preserving disabled positions.
- Chase lights each position in its selected color/brightness with at most one fading previous section. Its tail uses that previous section's own color at 50%, 33%, 16%, then off. Single-color profiles use the same effect with one color.

Alignment, editing mode and effect choices are stored as per-device ring controls. Saved LED profiles store their section colors, brightness and enabled flags.

## Standby, stock control and recovery

Static profiles use screen/settings events for wake recovery. Optional effects update channels only while the screen is awake and a selected ring is enabled; updates pause in standby. The foreground restoration/safety service remains registered even when routine status notifications are hidden. Recovery alerts remain separate.

While Raven owns a segment frame, its stock wake color is dark to prevent a transient stock-color flash. Original stock colors are retained for handoff. Changing the actual OEM LED settings relinquishes Raven ownership and restores complete stock ring output. Raven does not reassert its pattern after stock takeover. Opening Raven or its tile retries a retained owned frame after a cold process restart; force-stop requires reopening/reapplying.

Ring-segment access requires compatible Odin 3 HTR3212/I2C interfaces and the existing OEM privileged service. It installs no kernel driver or firmware image. Individual ring sections are not exposed on Odin 2. Exact register readback remains unavailable; protected stock settings and Raven's retained frame provide restoration.
