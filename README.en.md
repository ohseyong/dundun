# DunDun

**Android & Samsung Galaxy hotspot tethering APN (`dun`) setup app — no PC, no root, no Shizuku, no proxy**

[![Latest Release](https://img.shields.io/github/v/release/ohseyong/dundun?label=Download%20APK)](https://github.com/ohseyong/dundun/releases/latest)
[![Android 14+](https://img.shields.io/badge/Android-14%2B-3DDC84?logo=android&logoColor=white)](https://github.com/ohseyong/dundun/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Website](https://img.shields.io/badge/Website-seyong.me%2Fdundun-2457d6)](https://seyong.me/dundun/en/)

[한국어](README.md) · [Download Latest APK](https://github.com/ohseyong/dundun/releases/latest) · [Official Website](https://seyong.me/dundun/en/)

DunDun is a free, open-source Android app that adds `dun` to your mobile data APN directly on your phone so mobile hotspot traffic uses your regular data path instead of a separate tethering APN. Built with Samsung Galaxy (One UI, S series, Z Fold / Flip) and dual-SIM phones in mind.

The name comes from `dun` (Dial-Up Networking), the Android APN type for tethering.

<p>
  <img src="docs/screenshots/en-steps.png" width="250" alt="DunDun Android hotspot APN setup steps">
  <img src="docs/screenshots/en-code.png" width="250" alt="DunDun 6-digit wireless debugging pairing code notification">
  <img src="docs/screenshots/en-done.png" width="250" alt="DunDun per-SIM APN dun result screen">
</p>

## Highlights

- **No PC, no root, no Shizuku**: Pairs directly with Android's built-in Wireless debugging on your phone.
- **Native hotspot, no proxy**: Unlike NetShare and proxy apps, you use your phone's normal hotspot—nothing to configure on your laptop or tablet, and no broken logins or VPNs.
- **Samsung One UI & SKT 5G support**: Edits the existing internet APN on most devices, and on Samsung Android 16+ SKT 5G (`5g.sktelecom.com`) automatically creates and selects a separate APN (based on a [Galaxy Z Fold8 report](https://github.com/naijun0403/DunUnlocker/issues/15#issuecomment-6607856704)).
- **Live bypass verification**: Checks the stored APN, system preferred data profile, and active hotspot route to clearly show **Hotspot bypass active** or **Hotspot bypass ready**.
- **Dual-SIM safe & one-tap restore**: Only touches your active mobile data SIM, leaves shared APNs untouched, and lets you revert changes (including created APNs) with **Restore original**.
- **Verified GitHub auto-updates**: Optional in-app updates verify SHA-256 digest and signing certificate before installing.

## What's new in 1.6.3

- Rewrote all Korean and English UI copy, buttons, and error messages to be shorter, clearer, and easier to follow.
- Unified status reporting between the result screen and notifications (**Hotspot bypass active** vs **Hotspot bypass ready**).
- Improved SKT 5G dual-SIM verification and separate APN creation/restore safety.

## Install

- **Requirements**: Android 14 or newer (Android 13 users should stay on 1.5.2).
- **Download**: Grab `dundun-*.apk` from [GitHub Releases](https://github.com/ohseyong/dundun/releases/latest). Update over your existing install without uninstalling so your restore records stay intact.

## How to use

1. **Enable Developer options**: Tap **[Open About phone]**, open Software information, and tap Build number 7 times.
2. **Connect to Wi‑Fi & pair once**: Connect to Wi‑Fi (internet access isn't required), tap **[Pair and set up now]**, and allow notifications. Turn on Wireless debugging, open **Pair device with pairing code**, keep it on screen, and type the 6 digits into the DunDun notification. (Use **[Pair and check only]** to inspect without changing anything.)
3. **One-tap reuse**: Next time, just tap **[Set up hotspot bypass]** and toggle Wireless debugging on within 2 minutes. DunDun runs automatically and turns Wireless debugging back off when done.

Tap **[Check bypass status]** or expand **[SIM details]** anytime to inspect your APN, system profile, and active tethering route.

<details>
<summary>Step-by-step screenshots (11)</summary>

Taken on a stock Android 15 emulator (Korean UI). Galaxy One UI menus look slightly different, but the order is the same. The blue box highlights where to tap.

**1. Turn on Developer options**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-01.webp" width="220" alt="Tap Open About phone"><br>Tap [Open About phone].</td><td width="33%" valign="top"><img src="docs/tutorial/tut-02.webp" width="220" alt="Tap Build number 7 times"><br>Tap Build number 7 times (inside Software information on Galaxy).</td></tr>
</table>

**2. Turn on Wireless debugging**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-03.webp" width="220" alt="Open Wireless debugging"><br>Tap [Open Wireless debugging].</td><td width="33%" valign="top"><img src="docs/tutorial/tut-04.webp" width="220" alt="Select Wireless debugging"><br>Open Wireless debugging in Developer options.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-05.webp" width="220" alt="Toggle Wireless debugging on"><br>Turn on Wireless debugging.</td></tr>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-06.webp" width="220" alt="Tap Allow"><br>Tap Allow (optionally check Always allow on home Wi‑Fi).</td></tr>
</table>

**3. Enter the 6-digit pairing code**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-07.webp" width="220" alt="Start pairing"><br>Start pairing in DunDun.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-08.webp" width="220" alt="Tap Pair device with pairing code"><br>Tap "Pair device with pairing code".</td><td width="33%" valign="top"><img src="docs/tutorial/tut-09.webp" width="220" alt="Tap Enter code in notification"><br>Keep the dialog open and tap [Enter code] in the notification.</td></tr>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-10.webp" width="220" alt="Send 6-digit code"><br>Type all 6 digits and send.</td></tr>
</table>

**4. Test hotspot**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-11.webp" width="220" alt="Open hotspot settings"><br>Tap [Open hotspot settings] and test internet on a connected device.</td></tr>
</table>

</details>

## FAQ

**Does this guarantee hotspot data won't count?**
No—billing depends on your carrier and plan. Most carriers distinguish tethering by APN, but some use other detection methods. Check your carrier app after testing.

**Does this make tethering unlimited or faster?**
Your plan's main data cap and throttle speeds still apply.

**How is DunDun different from NetShare?**
NetShare creates a proxy, so you must configure a proxy on every client device and some apps or VPNs won't connect. DunDun edits your phone's APN so you use the native hotspot with zero client setup.

**Does it only work on Samsung Galaxy?**
It installs on any Android 14+ phone, though some manufacturers or carriers restrict APN changes.

**Can I undo it?**
Yes. Tap **[Restore original]** on the home screen to revert your APN and delete any APN DunDun created. Always restore before uninstalling or clearing app data.

## Safety & Permissions

- **100% open source**: Every line of code is in this repository.
- **No servers, ads, or analytics**: The only network calls are to GitHub for release checks and APK downloads.
- **Signature-verified updates**: Only APKs matching the SHA-256 digest and signing key are installed.
  - Signing certificate SHA-256: `4B:4B:E3:6B:A7:5E:D7:EA:5D:86:2D:23:8D:FC:C0:7A:10:0E:57:5C:19:49:75:05:D1:12:55:F9:17:F0:C1:66`
  - Verify with `apksigner verify --print-certs dundun-*.apk`
- **Auto-disable Wireless debugging**: Turns Wireless debugging off automatically when finished.

| Permission | Purpose |
|---|---|
| Internet | GitHub update checks/downloads and local wireless debugging |
| Network / Wi‑Fi state & Multicast | Check Wi‑Fi and discover the local wireless debugging port |
| Notifications | Pairing code input and setup results |
| Foreground service | Keep setup running reliably while pairing/applying |
| Request install packages | Optional in-app updates from GitHub |
| Boot completed & Wake lock | Daily background update check when enabled |

> Does not request contacts, location, files/photos, camera, or microphone permissions.

## How it works

1. Connects to local Wireless debugging using [libadb-android](https://github.com/MuntashirAkon/libadb-android).
2. Launches its internal instrumentation worker (`ApnBroker`) via `am instrument --no-restart`.
3. Temporarily adopts `WRITE_APN_SETTINGS` and `READ_PRIVILEGED_PHONE_STATE` to update or create the APN while recording the original row for safe restoration.
4. Verifies the system data profile and live tethering upstream, then turns Wireless debugging off.

## Note

Bypassing carrier tethering limits may violate your carrier's terms of service and result in line restrictions.

## Build from source

```bash
JAVA_HOME=/path/to/jdk-17-or-later ./gradlew :app:assembleRelease
```

Release builds require `keystore.properties`. Use `./gradlew :app:assembleDebug` for local development.

## Credits

- [DunUnlocker](https://github.com/naijun0403/DunUnlocker) — pioneered the `dun` APN approach; DunDun is a clean-room implementation.
- [ShutterSoundZero](https://github.com/hoons1994/ShutterSoundZero) — inspired the settings shortcuts and notification pairing UX.
- Built with [libadb-android](https://github.com/MuntashirAkon/libadb-android), [Conscrypt](https://github.com/google/conscrypt), and [Bouncy Castle](https://www.bouncycastle.org).

## Also by the maker

- 📶 **[Korean MVNO Plan Comparison](https://excelkospi.ai/mvno?utm_source=dundun&utm_medium=github&utm_campaign=readme_en_mvno)** — Compares official Korean MVNO plans every 6 hours, including post-promo pricing and 1-year total cost.
- 📊 **[ExcelKOSPI](https://excelkospi.ai/?utm_source=dundun&utm_medium=github&utm_campaign=readme_en_promo)** — Korean stock prices disguised as a spreadsheet.

## License

[Apache License 2.0](LICENSE)
