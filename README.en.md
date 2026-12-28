# DunDun

DunDun adjusts the mobile data APN used for Android tethering. Hotspot access and data usage depend on your device, carrier, and plan. Setup runs on the phone without a PC or root.

The name comes from `dun`, the APN type it adds.

[한국어](README.md) · [Download the latest APK](https://github.com/ohseyong/dundun/releases/latest) · [Website](https://seyong.me/dundun/en/)

<p>
  <img src="docs/screenshots/en-steps.png" width="250" alt="Setup steps">
  <img src="docs/screenshots/en-code.png" width="250" alt="Code notification over the pairing dialog">
  <img src="docs/screenshots/en-done.png" width="250" alt="Example APN result by SIM">
</p>

The per-SIM result screenshot uses sample data.

## 1.6.2

**Hotspot bypass configured** means the phone applied the settings. **Hotspot bypass connection verified** also requires an observed hotspot connection on the same mobile APN at check time. Check usage in your carrier app.

SKT 5G setup checks the SIM list and stored APN separately. The two views can display the same profile differently. Setup stops if the original record changes or another SIM shares the profile.

- Set up hotspot bypass checks the active data SIM, applies the APN change and reads the system profile and tethering route. A read-only option is also available.
- For Samsung Android 16+ on SKT (45005), the app can create and select a separate APN when the preferred address is `5g.sktelecom.com` with `default,supl,rcs` and optional `dun`. This follows a [Fold8 field report](https://github.com/naijun0403/DunUnlocker/issues/15#issuecomment-6607856704). It stops if carrier identity, protocols, custom fields or duplicate checks make creation unsafe.
- Stored types, the system preferred profile and live upstream are separate observations. Missing or ambiguous data stays unknown.
- Hotspot data may still count on SKT Galaxy Z Fold8. Carrier limits and terms apply.
- Live route checks require concurrent wireless debugging and tethering. A Wi-Fi upstream cannot establish cellular usage.

The screenshots below show an older release.

## Install

Version 1.6.0 requires Android 14 or newer. On Android 13, keep your current version. Update in place to retain recovery records.

## How to use

1. The app shows the next required step. Enable Developer options by tapping Build number seven times in About phone. Connect to Wi-Fi.
2. Tap [Pair and set up bypass] and allow notifications. Enable Wireless debugging and tap its label. Open “Pair device with pairing code” and keep it open. Enter the six digits in the DunDun notification. You can also choose to pair and check only.
3. If already paired, tap [Set up hotspot bypass]. With notifications enabled, turn on Wireless debugging within two minutes to start automatically. Cancel from the notification while waiting. Otherwise return to the app after enabling debugging. The app turns debugging off at the end, which may disconnect other sessions.

Tap [Check bypass status] for current status. Use [Show SIM details] on the result or [Show previous settings] on Home. Restore previous settings switches back to the previous APN and removes the new entry only if its identity and contents match the creation record. It also checks and restores earlier edits.

<details>
<summary>Step-by-step screenshots (11)</summary>

Taken on an emulator (stock Android 15) set to Korean. Galaxy menus look a little different, but the order is the same. The blue box is where to tap.

**1. Turn on Developer options**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-01.webp" width="220" alt="Open the app and tap [Open About phone]."><br>Open the app and tap [Open About phone].</td><td width="33%" valign="top"><img src="docs/tutorial/tut-02.webp" width="220" alt="Tap Build number 7 times. On Galaxy it is inside Software information."><br>Tap Build number 7 times. On Galaxy it is inside Software information.</td></tr>
</table>

**2. Turn on Wireless debugging**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-03.webp" width="220" alt="Back in the app, tap [Open Wireless debugging]."><br>Back in the app, tap [Open Wireless debugging].</td><td width="33%" valign="top"><img src="docs/tutorial/tut-04.webp" width="220" alt="In Developer options, open Wireless debugging."><br>In Developer options, open Wireless debugging.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-05.webp" width="220" alt="Turn on Use wireless debugging."><br>Turn on Use wireless debugging.</td></tr>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-06.webp" width="220" alt="Tap Allow. On Wi-Fi you use a lot, tick Always allow."><br>Tap Allow. On Wi-Fi you use a lot, tick Always allow.</td></tr>
</table>

**3. Enter the code**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-07.webp" width="220" alt="Back in the app, tap [Start code entry]."><br>Back in the app, tap [Start code entry].</td><td width="33%" valign="top"><img src="docs/tutorial/tut-08.webp" width="220" alt="When the notification shows up, tap Pair device with pairing code."><br>When the notification shows up, tap Pair device with pairing code.</td><td width="33%" valign="top"><img src="docs/tutorial/tut-09.webp" width="220" alt="When the 6 digits appear, tap [Enter code] in the notification. Leave the pairing dialog open."><br>When the 6 digits appear, tap [Enter code] in the notification. Leave the pairing dialog open.</td></tr>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-10.webp" width="220" alt="Type the digits and send."><br>Type the digits and send.</td></tr>
</table>

**4. Done**

<table>
<tr><td width="33%" valign="top"><img src="docs/tutorial/tut-11.webp" width="220" alt="Open the hotspot settings and check internet access on a connected device."><br>Open the hotspot settings and check internet access on a connected device.</td></tr>
</table>

</details>

## Two SIMs

The active data SIM is preselected. Shared or ambiguous APNs are protected. Restore checks all saved changes and retains conflicts.

## Checking the APN

Find the current APN in Settings → Connections → Mobile networks → Access Point Names. DunDun lists the APN name and type recorded for each SIM. Outside the separate APN path, DunDun edits the existing type in place. Android interprets a blank type and `*` as supporting multiple uses, so they are preserved.

## Also

- The app shows the last recorded APN result.
- In App settings, opt in to automatic updates on launch and daily from GitHub stable releases. Android may ask for installation permission or confirmation. The previous check-only preference never enables installation.
- New diagnostic messages use English or Korean. Other locales fall back to English.

## Safety

- All the code is in this repo. Read it or build it yourself.
- There is no server behind it and no ads or analytics in it. The only thing the app talks to online is GitHub, for release checks and APK downloads.
- The app attempts to turn wireless debugging off after the operation. Turn it off in Settings if the app cannot confirm it.
- Restore before uninstalling or clearing data. Earlier APN copies with insufficient ownership information will not be deleted.
- Updates only install if signed with the same key. The signing certificate SHA-256 is `4B:4B:E3:6B:A7:5E:D7:EA:5D:86:2D:23:8D:FC:C0:7A:10:0E:57:5C:19:49:75:05:D1:12:55:F9:17:F0:C1:66`. Check a downloaded APK with `apksigner verify --print-certs dundun-*.apk`; each release also lists the APK's SHA-256.

Main permissions and their uses follow.

| Permission | Used for |
|---|---|
| Internet | GitHub release checks and APK downloads, local wireless debugging |
| App installation and self-update | Optional installs after digest, package, signer and version checks |
| Boot completed and wake lock | WorkManager scheduling and execution |
| Network and Wi-Fi state | Check the Wi-Fi connection |
| Wi-Fi multicast | Find the wireless debugging address on the phone |
| Notifications | Pairing input and results |
| Foreground service | Keep the app running while you enter the code and apply |

The app uses the authorized shell to read active SIM information and data profiles. DunDun stays under Paired devices in wireless debugging; remove it if you won't apply or restore again.

## FAQ

**Does this make tethering unlimited?**
Your plan still sets data limits and speeds.

**Will the tethering allowance stop going down?**
That depends on your carrier and plan. Check internet access on the connected device and data usage in your carrier app separately.

**How is this different from NetShare?**
NetShare shares the connection through a proxy, so you set up a proxy on the laptop and some programs can't log in. DunDun only changes the phone's APN and you use the normal hotspot, with nothing to set up on the laptop.

**Only on Galaxy?**
The app installs on Android 14 and later. Devices and carriers can restrict APN changes.

**What about One UI or carrier updates?**
Check the current APN in Settings after an update. DunDun shows the result recorded at the time of the last operation.

**Can I undo it?**
Use Restore original when the app has saved changes. The app verifies the restore and keeps recovery records if the current APN cannot be matched or restored.

## Notes

Using the hotspot past your tethering allowance may break your carrier's terms, and your line could be restricted.

The tests cover failed APN edits, repeated edits, and partial restore failures. Hotspot access and data usage have to be checked for each device, carrier, and plan.

## How it works

1. The app pairs and connects to the phone's wireless debugging with [libadb-android](https://github.com/MuntashirAkon/libadb-android).
2. From that shell it starts its own worker (`ApnBroker`) with `am instrument --no-restart`.
3. The worker temporarily adopts WRITE_APN_SETTINGS and READ_PRIVILEGED_PHONE_STATE. It records the original row, subscription and verified edit state. Diagnostics read filtered current profile and upstream output without storing or uploading raw dumps.
4. It checks that wireless debugging was turned off after the operation.

Restore compares the APN identity and type with the saved record. Verified changes are removed from the recovery record.

## Build

```bash
JAVA_HOME=/path/to/jdk-17-or-later ./gradlew :app:assembleRelease
```

Release builds require a signing configuration in `keystore.properties`. Use `:app:assembleDebug` for development. The signed artifact is `app/build/outputs/apk/release/app-release.apk`.

## Thanks

- [DunUnlocker](https://github.com/naijun0403/DunUnlocker) found the way to add `dun` to the APN. DunDun uses the same approach with new code.
- The settings shortcuts and notification code entry came from studying [ShutterSoundZero](https://github.com/hoons1994/ShutterSoundZero).
- Built with [libadb-android](https://github.com/MuntashirAkon/libadb-android), [Conscrypt](https://github.com/google/conscrypt) and [Bouncy Castle](https://www.bouncycastle.org).

## Also from the maker: ExcelKOSPI

Services run by the person who made DunDun (in Korean).

- 📶 [Korean MVNO plan comparison](https://excelkospi.ai/mvno?utm_source=dundun&utm_medium=github&utm_campaign=readme_en_mvno)
  If you keep running out of data, a different plan might be better. It collects official MVNO plans every 6 hours so you can compare price, data, network and perks, including the price after discounts end.
- 📊 [ExcelKOSPI](https://excelkospi.ai/?utm_source=dundun&utm_medium=github&utm_campaign=readme_en_promo)
  Korean stock prices in a sheet that looks like Excel, so you can check the market at work.

## License

[Apache License 2.0](LICENSE)
