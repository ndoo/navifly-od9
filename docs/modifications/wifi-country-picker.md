# Wi-Fi country code picker

## Country code picker

`recipes/settings-wifi-country/` adds the picker in both places:

- **Settings → Network → ⋮ → Country code.** A "Country code" entry under Refresh opens a "Wi-Fi country code" list of the 234 codes with country names from `java.util.Locale`, as radio buttons with the current code checked and scrolled into view.
- **The Jancar Wi-Fi dialog.** A "Wi-Fi country code" row under the switch shows the active code and opens the same list.

Choosing a code

- writes `persist.jancar.wificountrycode`,
- calls `setCountryCode`, which both apps may do because they run with the system user id, and
- turns Wi-Fi off and on once when it is enabled, so the driver takes the code even while connected. The unit rejoins the same network by itself.

On the tested OD9 both entries opened the list. Choosing `MY` from either changed the property, the driver and the logged code (`setCountryCode uid=1000`), and the unit reconnected **[OD9]**. After choosing `MY` in the Jancar dialog and rebooting, `MY` was still active **[OD9]**. Clearing the property and setting `CN` again restores the stock state.

### How the patch is built

Neither app ships a `classes.dex`: their code exists only as quickened odex/vdex files, so the recipe deodexes each with baksmali against the V1.1.80R6 framework, applies a small smali diff (the menu entry in `WifiSettings`, the row in `WifiSettingService.initView`), adds the new classes, rebuilds `classes.dex`, re-signs the APK with the AOSP platform test key (`tools/ota/sign_apk.py`; the stock apps carry the same certificate), aligns it (`tools/ota/zipalign.py`) and compiles the odex on the unit as in [boot.md](../software/boot-time.md). Two builds of `ivi-settings` from the stock image gave byte-identical APK and vdex files on the tested OD9, and odex files that differ **[OD9]**. Build steps are in [repacking.md](../guides/repacking.md).

The alignment step is needed for `ivi-settings`. The app loads its native libraries straight from the APK, which works only while each library is stored uncompressed on a 4096-byte boundary, and `sign_apk.py` rewrites the archive without that padding. With the padding missing, `com.jancar.settings` crashed several times during boot on the tested OD9, and the aligned APK starts without a crash **[OD9]**.

An odex left in `/data/dalvik-cache` by an earlier `cmd package compile` belongs to the old APK; ART logs `Dex checksum does not match` for it and runs the APK's dex until the app is compiled again, for example with `cmd package compile -m speed -f com.android.settings` **[OD9]**.
