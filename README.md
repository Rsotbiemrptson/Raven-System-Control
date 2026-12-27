# Raven System Control

<img src="docs/images/icon.png?v=0.2.86" alt="Raven System Control" width="112">

**Your system. Your way.**

Fan curves, independent lighting profiles and quick controls for AYN Odin 2 and Odin 3 while preserving the stock OS.

**Current preview: 0.2.89-preview** · Latest stable: [0.2.86](https://github.com/Rsotbiemrptson/Raven-System-Control/releases/tag/v0.2.86) · Package: `dev.odin.controls` · Version code: `114` · License: **GPL-3.0-only**

[Download the APK](https://github.com/Rsotbiemrptson/Raven-System-Control/releases/download/v0.2.89-preview/Raven-System-Control-0.2.89-preview.apk) · [Release notes and checksums](https://github.com/Rsotbiemrptson/Raven-System-Control/releases/tag/v0.2.89-preview)

**Preview update:** 0.2.89-preview refreshes Odin 3 CPU/LED tiles after boot and unlock, with asynchronous requests and bounded retries that stop once both tiles publish. Both were Active before first use after a real reboot; the hosted choosers opened with profiles/settings preserved. Fan/LED fallback popups use responsive three-column grids with fixed bottom controls; the over-shade grid needs a separate compatible SystemUI update. See the [release notes](docs/release-0.2.89-preview.md).

**Stable update:** 0.2.86 restores owned Odin 3 LED sessions after unlock and returns an ended per-game override to global lighting after reboot. Real reboot, app/tile saved-profile standby, all-off wake and stock takeover passed on the identical preview payload; the exact stable APK passed mixed-disabled and all-off standby checks. Original profiles, correction, per-game settings and recovery data were preserved. See the [release notes](docs/release-0.2.86.md).

**Hardware tested:** The preceding stable 0.2.80 APK passed guarded fan/CPU application and restoration, saved mixed-disabled LED standby/wake and all-segments-off wake checks on Odin 3 using modified AYN firmware 1.0.0.187 (Raven build label 197). No wake flash was observed. Its 94 compiled classes, resources and hardware helpers match the fully checked 0.2.79-preview; only version/signing metadata differ. That preview also covered three stock CPU modes, eight-point fan Save/apply, protected stock names, live editor synchronization, app/tile LED restoration and stock takeover. Original profiles, settings, green lighting, recovery data and tile layout were verified restored. Odin 2 testing remains paused; no new unmodified-187 qualification is claimed.

0.2.54-preview prevents the brief stock teal flash when a saved Odin 3 segment profile returns after standby. Mixed-disabled profiles were checked from both the app and Raven LED tile, together with all-segments-off wake behavior. Original lighting, saved profiles and recovery data were restored and verified.

0.2.55-preview preserves active segment profiles through a cold Raven process restart and restores complete stock ring colors when the OEM LED tile takes over. Cold restart, saved-profile standby, stock takeover and stock standby, and all-segments-off wake checks passed on Odin 3 before publication; original lighting and recovery data were restored.

0.2.56-preview adds separate notification controls for fan, LED and CPU/GPU status, with recovery alerts kept separate. Custom profiles continue working when routine status notifications are hidden; foreground safety monitoring and independent recovery safeguards remain enabled. Hidden-status fan/CPU recovery and saved-segment standby checks passed on Odin 3 using modified AYN firmware 1.0.0.187 (Raven build label 190); original settings, lighting and recovery backups were preserved.

0.2.60 is the stable release following final Odin 2 and Odin 3 validation. It includes faster Odin 2 LED group switching while retaining independent colors/brightness, saved-profile wake restoration and stock-control takeover, plus the fan cleanup and Odin 3 segment-wake fixes tested during the preview. Original profiles, settings and recovery backups are preserved. After a full Odin 2 reboot, lighting remains off until Raven or its LED tile starts.

0.2.61 adds the Raven CPU Quick Settings tile on Odin 3. Tap for the three stock modes and saved custom profiles; hold the icon to open Performance. It uses the existing guarded CPU/GPU controls and compatible firmware popup, with a standard-dialog fallback. Shade updates use cached state rather than waiting for a hardware probe. The native chooser, guarded custom underclock, Normal restoration and icon long-press were checked on Odin 3 using modified AYN firmware 1.0.0.187 (Raven build label 190); original settings and recovery data were restored.

0.2.62 fixes Raven CPU subtitles showing Normal after selecting Performance or High Performance. The tile reads the actual vendor mode asynchronously, retains saved profile names when their base mode matches, and stays usable while the mode refreshes. Completed profile changes also request an explicit tile refresh so the caption remains correct after its service unbinds. CPU profile validation, clock limits and safeguards are unchanged.

0.2.63-preview reports the per-game OEM fan mode from compatible Game Assistant builds instead of displaying only the global fan setting. Quiet, Smart and Sport refresh the Raven Fan subtitle without tapping its tile; Follow global and leaving the game restore the global caption. Runtime status is cleared across reboot and when a global Raven fan profile takes over. This reporting update does not alter fan curves, hardware controls, safety limits or recovery helpers. The OEM popup fix is part of the separate modified Game Assistant app update (tested app version: 2.0-raven.190.3), not bundled in this APK.

0.2.64-preview removes recovery notifications for successful stock-control handoffs and confirmed safety fallbacks. Failed or unconfirmed recovery still raises a separate Recovery alert, including unsuccessful explicit stops. Successful recovery clears an older fan alert. Session status uses plain language, while diagnostic reasons remain available internally for per-game safety handling. Fan limits, watchdogs, hardware controls and recovery helpers are unchanged.

0.2.65-preview applies a one-time hidden default to untouched routine fan, LED and CPU/GPU notification categories through the existing OEM privileged service. Explicit Android notification choices are preserved, including a choice to keep a category visible. Recovery alerts and the app-wide notification permission are not changed. A fresh-configuration test exercised all three foreground-service categories, a visible-choice override, recovery alerts and unavailable OEM access. An installed upgrade retained hidden status while LED restoration continued. If default configuration is unavailable, existing choices remain and the Android category settings are still available.

## Features

- Individual Odin 3 stick-ring segments: tap each section in the larger preview to edit its color, brightness and enabled state. Each ring has its own **Enable** and **Segments** switches; turn Segments off to edit the whole ring together. Save section settings in LED profiles and select them from the app or Raven LED tile. The center **Effects** button offers mutually exclusive Rotate and Chase toggles, Counterclockwise (off means clockwise), and an Alignment dropdown. Chase uses each section's color with exactly one fading tail; Rotate keeps the lit colors moving around the ring. See [segment controls](docs/LED-segment-profiles.md).

- Performance tab on compatible Odin 3 devices: CPU-cluster and GPU minimum/maximum sliders with supported frequency steps, three protected stock modes and separate custom profiles. Stock settings can be edited as drafts but must be saved under a custom name.
- Custom performance profiles use a foreground safety monitor and independent watchdog. At 78°C, invalid sensors or monitoring loss, recovery lowers ceilings to conservative limits; stock restoration after recovery requires valid temperatures below 60°C. Platform thermal protections remain enabled.
- Odin 3 compatibility uses live platform, frequency-table and control-interface checks instead of a firmware-number whitelist. After an update, Guided Setup verifies the existing original recovery backup without replacing it with an active custom profile.
- Odin 3 LED editing previews color and brightness live, and saved profiles can enable either stick ring independently. Raven tile subtitles observe stock settings changes without waiting for hardware reads before opening.
- A restricted Game Assistant bridge exposes saved fan, LED and CPU profiles to compatible system Game Assistant builds. It reuses guarded application paths; support depends on the installed Game Assistant.

- Fan profile selector with protected OEM Quiet, Smart and Sport references, displayed without stock suffixes; save custom profiles separately without overwriting the stock names.
- Editable temperature-curve graph and optional manual speed. Standard custom operation requests off or 50–70% PWM; optional extended range allows 10–100% while running with safeguards retained. Odin 2 follows OEM sensor discovery. Odin 3 defaults to CPU average, with CPU hottest, GPU hottest and battery sources where available. Optional directional ramping uses 1–20 percentage points per second. Screen-off custom fan sessions park in OEM Smart and resume after wake checks, yielding to an external OEM mode change.
- On Odin 2 firmware 400, four independently controlled zones: left side, left stick, right stick and right side. Each zone has its own color and brightness.
- Color-wheel selectors with synchronized RGB sliders, numeric RGB fields, complete six-digit hex entry, five other Raven defaults plus shared cyan presets, an icon-orange default and Save-to-selected-light behavior. Color popup actions are **Cancel**, **Default** and **Save**.
- Separate saved fan and LED profiles. Selecting an LED profile applies it immediately.
- Raven Fan and Raven LED Quick Settings tiles. Tap for profiles; long-press opens the corresponding app tab. Selections leave the chooser open. Only its profile list scrolls; controls stay fixed. Back or an outside tap dismisses it.
- Separate analog/side-light switches in the Odin 2 LED tile chooser. Switch controls and selection indicators follow the app accent; popup titles, profile names and light-switch labels use neutral text. Redundant on/off buttons are removed from the Fan chooser and Odin 2 LED chooser.
- Responsive analog/side switching: one switch no longer locks the other. Shared-color profiles skip the extra observer wait; independent colors retain it to preserve per-LED brightness and color. Group on/off settings persist through standby.
- Orange Raven icon with flat #1F2228 charcoal and rounded corners matching Raven Backup, shared with GitHub, adjustable accent, Dark mode with Follow system, and compact About/License popups.
- First-launch guided setup with a fan-control warning, an optional permission prompt for recovery alerts, and an option to skip fan control. Original recovery backups are retained outside app storage. Settings → Advanced contains setup and recovery actions.

## Device support

**Odin 3 base: AYN firmware 187.** Raven labels such as 188/189/190/191/192/195/197 describe modified 187-based test builds, not additional AYN releases. Core controls use the OEM privileged service; modified Game Assistant/SystemUI are needed only for their integrations. Recent complete testing on modified 187 does not certify every feature on current unmodified 187. See the [per-version compatibility and firmware requirements](docs/FIRMWARE-COMPATIBILITY.md).

| Device | Accepted software | Status |
| --- | --- | --- |
| Odin 2 (`Odin2`) | Android 13 / API 33, firmware 400 | Live fan, four-zone LED, profile, recovery and tile checks performed. Physical colors and independent brightness were also confirmed by the owner during development. |
| Odin 3 (`Odin3`) | Android 15 / API 35 with expected stock interfaces | Firmware 1.0.0.187 tested for cooling, two-ring LEDs, standby and Quick Settings; modified AYN firmware 1.0.0.187 (Raven build label 189 r2) tested for stock/custom CPU/GPU profiles, conservative recovery, fan control and firmware-update backup verification. CPU/GPU tuning also requires the expected CQ8725S platform and stock/recovery frequency steps. |
| Other devices | — | Hardware controls are blocked; compatibility is not assumed. |

Hardware controls currently require the primary Android user (user 0).

**Fan safety:** manipulating fan settings can cause overheating and device damage. Use supervised tests and keep platform thermal protections enabled. Custom fan control requests OEM Smart cooling on temperature reaching 80°C, sensor loss, a missed heartbeat or user switch; its safeguards do not guarantee protection. A stock fan-mode change ends Raven's custom control. There is no automatic boot start.

### Quick Settings popup permissions

The app uses AYN's existing `PServerBinder` privileged service for hardware commands. On Odin 2/API 33, it also attempts to launch a temporary **UID 0 window renderer** through that service so the chooser can appear above the open shade. The main app keeps its normal Android UID and validates profile requests. The renderer closes on dismissal, screen-off/lock, parent-app exit or inactivity.

This does not install root software, unlock the bootloader, modify SystemUI or firmware, disable SELinux, or add a boot hook. Access still depends on the OEM service and runtime policy. If startup is denied, the helper exits or startup times out after eight seconds, Raven falls back to Android's normal tile dialog, which closes the shade.

Odin 2 above-shade rendering and forced helper-exit/timeout fallbacks were tested. Stock Odin 3 uses Android’s normal tile dialog, which closes the shade. A compatible modified SystemUI profile host can show the chooser above the shade; its absence falls back to the normal dialog.

### Lighting limits

- Odin 2 four-zone writes use the verified stock controller groups. Individual segments inside a stick ring are not exposed.
- Odin 3 supports separate left/right stick ring colors and brightness. The Odin 2 side-light switches are specific to Odin 2.
- RGB charging-indicator control is not exposed in this release.
- OEM lighting changes can override Raven colors. The app observes stock settings to reflect external changes; driver-only changes may not be readable.

## Getting started

1. Install the APK on the supported device and complete the first-launch guided setup. Fan control can be skipped.
2. Routine status defaults to hidden where OEM configuration is available; explicit Android choices take priority. Change each category in **Settings → Notifications**; keep **Recovery alerts** enabled for warnings. Begin with a short supervised test; **Use Smart** hands control to OEM Smart cooling.
3. In **LEDs**, tap a ring section or disable **Segments** and tap the whole ring. Choose color/brightness and press **Save**; a section's on/off switch is inside its picker. On Odin 3, edits preview live and Cancel restores the previous lighting while Raven still owns it. Use each ring's **Enable** switch for power and its center **Effects** button for alignment and animation.
4. Save fan and LED profiles in their respective tabs. Add **Raven Fan** and **Raven LED** from Android's Quick Settings tile editor.
5. Use **Settings → Advanced → Rerun Guided Setup** to repeat checks. Recovery actions are in the same section.

## Recovery and uninstalling

**Factory Restore Fan** and **Factory Restore LEDs** restore the original settings retained during setup, not a universal firmware default. Repeating setup does not replace a valid original backup with an active Raven profile. The root-owned recovery backup under `/data/local/odin-controls/recovery` is retained across normal uninstall/reinstall; damaged or incompatible backups are rejected.

Before uninstalling, choose **Use Smart** or the appropriate recovery action and confirm the result. Uninstall cannot run app cleanup. LED restoration is not automatic after uninstall or force-stop. An existing compatible recovery backup can be used after reinstalling; this is recovery support, not a guarantee that an uninstall callback runs.

## Build and verification

See [BUILDING.md](BUILDING.md). Java sources, Android resources, shell helper, GPL text and host tests are included in [Source](Source). OEM APKs, firmware images, private signing keys, raw device logs and personal data are not distributed.

The build runs fan-policy, editable-curve and 4,096 appearance-contrast checks, and protected Performance profile checks, then verifies APK signing/alignment. Host shell fixtures cover fan leases, takeover/recovery, four-zone colors and brightness, independent group masks, invalid input and immutable setup backups. Odin 2 checks include saved-profile application, single-zone saves, separate analog/side toggles, native fallback dialogs, above-shade popups and dismissal. Odin 3 checks include CPU-average cooling, Smart handoff, separate ring colors and brightness, standby and standard tile dialogs. The first-launch notification prompt was tested on Odin 2.

The APK retains the previous release's signing identity, so it can update 0.1.6-preview in place. A build signed with your own development key cannot update the published APK directly.

The 0.2.49-preview Odin 3 checks covered all three stock performance modes, guarded conservative CPU/GPU caps, conservative recovery, Quiet/Smart/Sport, manual and curve cooling, Smart handoff, and the firmware-change notice. Saved profiles/settings and the original recovery backup were preserved. Compatibility fixtures accept matching interfaces across firmware labels and reject changed topology, GPU ordering, PWM periods and corrupted backups.

The 0.2.50-preview update fixes late CPU-session cleanup changing restored stock controls back to read-only, which could block the next custom profile when reentering a game. Cleanup for a disarmed or replaced token now leaves the current controls unchanged. Live Odin 3 using modified AYN firmware 1.0.0.187 (Raven build label 189 r2) checks passed for repeated game entry/exit, custom fan/LED/CPU overrides, restoration of active Raven global profiles, and Follow global selections. Isolated and live recovery checks confirm that current-session safety recovery still applies conservative limits and stock permissions remain intact afterward. Original saved profiles, settings and recovery backups were retained. These new checks were performed on Odin 3 with the compatible custom Game Assistant; Odin 2 regression checks were completed on 0.2.49-preview.

The 0.2.51-preview update adds mapped individual stick-ring segments on compatible Odin 3 hardware. Live single-section previews, Save/profile reload, off/on, standby restoration, stock takeover, the actual Raven LED chooser and separate left-ring switching were checked on modified AYN firmware 1.0.0.187 (Raven build label 189 r2). Existing profiles and the recovery backup were preserved; test profiles were removed and both rings restored off. The compact Power spacing is included in the app fallback chooser; the matching firmware-hosted popup change is prepared for a later firmware update.

The 0.2.52-preview update makes individual segment switches apply live, merges successive switch changes, and preserves neighboring sections. Disabled sections now have zero PWM and their RGB driver channels disabled; their saved colors and brightness return when switched on. Live on/off and rapid-switch checks passed on Odin 3 using modified AYN firmware 1.0.0.187 (Raven build label 189 r2). Original lighting, the four existing saved profiles and the recovery backup were preserved.

The 0.2.53-preview update fixes the brief wake flash when all ring sections are disabled by also clearing the stock ring-enable flags for empty rings. Each stick toggle switches off with its last enabled section and back on when a section is re-enabled. Both mixed-disabled and all-disabled standby/wake checks passed without flashes on the exact final APK on Odin 3 using modified AYN firmware 1.0.0.187 (Raven build label 189 r2) before publication. Original rainbow lighting, all four saved profiles and the recovery backup were verified restored.

## License and attribution

Created by **Rsotbiemrptson**. Source and project artwork are licensed under **GNU GPL version 3 only**; see [LICENSE](LICENSE) and [NOTICE](NOTICE).

The icon, portions of the interface, color wheel and contrast helpers are adapted from [Raven Backup](https://github.com/Rsotbiemrptson/RavenBackup), also GPL-3.0-only. Raven Backup, Raven App Control and Raven Gamepad are separate applications.
