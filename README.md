# vivo Game Space — standalone mod (Modded by Jee)

A standalone **Game Space** for vivo / iQOO (OriginOS) phones, extracted from **vivo Game Center 7.2.92.4**
(`com.vivo.game`) and repackaged as `com.gamespace.standalone`, so that Game Space can be launched and
used on its own — with Game Center disabled — keeping its original UI, icon, splash animation and
all the Game Space screens.

| | |
|---|---|
| Package | `com.gamespace.standalone` (label **Game Space**) |
| Version | **7.2.92.4** (versionCode 72924) – same version as the original Game Center it was extracted from |
| minSdk / targetSdk | 21 / 36 |
| Signature | own key (not included in this repo) |
| Tested on | iQOO Neo 10 (V2425A), Android 17 (SDK 37), OriginOS 7 |

## Download

Open **Releases → v7.2.92.4** and download `GameSpace-Extracted.apk`. Install it like any APK
(the system asks to confirm; allow installing from unknown sources if prompted).

## What works

### Game Space home
- The original Game Space home screen: red/black theme, logo, background, left rail with your games,
  **Start** button, live **CPU % / GPU %** next to the battery and Wi‑Fi icons, settings gear.
- Original splash animation on launch, original app icon.
- **Two-thumb launch gesture** – on the phone's home screen, hold the phone sideways and rest both thumbs
  on the two ends of the screen for ~0.6 s → Game Space opens. Switch: *Settings → Launch → Launch with a
  two-thumb press*. No overlay windows are used, so icons stay tappable; the service survives
  swiping Game Space out of Recents. Under the switch a red note reads
  *"Needs floating window & autostart permissions - tap to enable"*; tapping it opens a Game Space–styled
  dialog with **Floating window** (shows Allowed / Not allowed, opens Display over other apps) and
  **Autostart** (opens vivo's autostart page) shortcuts.
- Game Center button (top right), Game Center promo card and the planet icon have been removed.

### Game library
- "Playing" list fed from the apps **you** pick (no vivo server list, no Chinese-games-only whitelist).
  Games show their real installed icon and play time from Android usage stats.
- Tabs *Pre-registered*, *Played before* and *Mini games* removed – the library shows the playing list only.
- Game ⋮ menu: **Start**, **Hide app icon / Show app icon**, *Uninstall* etc., fully translated.
  Hide/Show app icon works through **Shizuku** (`pm disable-user` / `pm enable`); a hidden (disabled)
  game stays listed in Game Space so you can bring its icon back.
- The empty-state **Browse** button (which used to open Game Center) is hidden.

### Manage apps – "Apps in Game Space"
*Settings → General → Apps in Game Space → Manage* opens a Game Space–styled app picker:
- every installed app, with the **original Game Space switches**, icons and package names;
- add **any** app to Game Space or remove it (this replaces the original server-side whitelist);
- search box, **Games only / Select all / Clear all**, and **Save & restart** (saves and relaunches
  Game Space so the home rail and library reload with the new list);
- the *Usage access* shortcut opens the OriginOS usage-access page.

### Highlights (Game Memories)
- The bottom **Recommendations** tab was replaced with **Highlights** → the original Game Memories
  screen (your local game screenshots and recordings).
- The *Honor of Kings* and *Game for Peace* tabs were removed; *My moments* remains.
- Permission dialog and all strings translated.

### Game data
- The bottom **Career** tab was replaced with **Game data** – the original Game Space usage screen,
  computed from on-device Android usage statistics (no vivo account needed):
  badges such as "Relaxing afternoon / You mainly play during Afternoon" and "Game master /
  Played 123 times this week".
- The **Realm leaderboard** card was hidden (it needs a vivo account).
- The "(Not signed in - local play data)" hint and its underlined sign-in link next to the title are removed.
- Time-of-day names (Morning / Midday / Afternoon / Evening / Late night) and labels translated.

### Settings
- Fully English; the FAQ (book) icon next to the close button was removed.
- **Launch** tab: original launch sound / vibration settings (sound button labelled **Auto** instead of
  the long *Follow system*) plus the *Launch with a two-thumb press* switch wired to the real gesture
  service (it is shown on every model) and its red permissions note / dialog.
- **Game Cube** tab: opens system Game Cube settings (**Open** button) with a red **"Modded by Jee"**
  credit line.

### Translation / clean-up
- English UI throughout: ~793 string resources, ~1,053 layout text attributes and ~164 hard-coded
  code literals translated, `values-zh-rCN` removed (it overrode the English defaults on Chinese ROMs),
  and baked-in Chinese label images replaced ("Recently added", "Recently played", "Not on this phone",
  "New release", the **"In use"** cover badge and the **"Recent"** rail tag).
- Time units translated ("h", "min").
- Privacy agreement dialog, hide-app dialog, Game Memories "Got it" dialog, permission prompts,
  Settings labels and time-of-day names translated.
- Original Game Center / GameCube rows and buttons removed from Game Space wherever they led to the
  Game Center store/community.

## Requirements / permissions

| Feature | Needs |
|---|---|
| Game list, Start, Game library | nothing |
| Play time / **Game data** | *Usage access* (Settings → Special permissions → Usage access) |
| **Highlights** (Game Memories) | Photos & videos permission |
| **Hide / Show app icon** | **Shizuku** running + Game Space allowed in Shizuku |
| **Two-thumb launch gesture** | **Shizuku** running + Game Space allowed (optionally aShell for manual commands) |
| CPU / GPU % | works directly; falls back to Shizuku if the sysfs node is blocked |

## What does not work (needs vivo system services)

These parts of the original app depend on separate vivo system apps, the platform signature or a
vivo account, so they cannot work in a side-loaded, re-signed app and are left as-is or hidden:

- **Game Cube** boost/monster modes, per-game GameCube settings (the Game Cube tab opens the
  system Game Cube app instead).
- **vivo account** features (profile sync, cloud career data).
- **vivo Cast / multi-device**, peripherals, Steam/Wine, TGP/WZRY records – these still exist in
  the UI but need vivo services that a re-signed app cannot reach.
- **Cloned apps (App Clone, Android user 999)** – not supported: vivo's system always intercepts a
  launch of a cloned package with its own "Complete action using" sheet and that cannot be bypassed
  from the Game Space launch path, so cloned apps are not listed.

## Mods applied (technical summary)

**Repackaging**
- Decoded `Game Center_7.2.92.4.apk` (7 dex, no native libs inside) with apktool 2.12; original native
  libraries pulled from the phone (`/system/custom/app/vivogame/lib/arm64/`, 36 `.so`) and bundled.
- New package `com.gamespace.standalone`; renamed content-provider authorities; declared original
  permission names stripped so nothing collides with the installed Game Center; renamed Shizuku
  provider `com.gamespace.standalone.shizuku`; own signing key.
- Entry activity `GameSpaceSplashActivity` — opens Game Space directly; splash → home (the original
  privacy / READ_PHONE_STATE gate was bypassed).

**Game list and library without the vivo server**
- `LocalGameList` replaces the Game Space game-list request: builds the same JSON the original
  `GameSpaceGameItemParser` expects from the apps selected in Manage apps (name, local icon, version,
  usage time), fills `PackageInfoManager` for all installed apps so cards show **Start** instead of
  *Install*, and removes stale Game Center / GameCube rows.
- `LocalLibrary` replaces `clientRequest/space/gameFolder` so the Game library screen lists the same
  local games.
- `AppsStore` — shared preference store of the chosen packages (`gs_apps_prefs`), excludes Game
  Center / GameCube packages, handles disabled (hidden-icon) apps.

**Manage apps screen**
- `ManageAppsActivity` + `res/layout/gs_manage_apps.xml`, `gs_manage_apps_row.xml`, using the original
  Game Space `SwitchButton`, `GradientTextView` button backgrounds and colours; fullscreen with
  cutout handling; `Save & restart` resets `GSLocalGame` and relaunches the splash.
- Entry points: *Settings → General → Apps in Game Space → Manage* (`gs_home_setting_general.xml`),
  replacing the removed library button.

**Shizuku-based helpers** (bundled Shizuku API 13.1.5 in the helper dex)
- `HideAppBridge` — implements Hide/Show app icon: direct `setApplicationEnabledSetting` first,
  otherwise Shizuku `pm disable-user` / `pm enable`, updates vivo's `vivo_game_disable_list`
  setting and notifies Game Space listeners; asks for Shizuku permission when Manage apps opens.
- `StatusBridge` — real-time **CPU %** (`/proc/stat`) and **GPU %** (`/sys/class/kgsl/kgsl-3d0/...`
  with MediaTek fallbacks) for the home header; reads directly, falls back to Shizuku and caches
  the values (the original used vivo's privileged `vivo_daemon.service` shell).
- `TwoThumbService` / `TwoThumbBridge` / `TwoThumbRestartReceiver` — two-thumb launch gesture:
  reads the touchscreen event device through Shizuku (`getevent`), detects two contacts on the two
  ends of the panel while the phone is physically sideways (accelerometer) and the launcher is in
  the foreground, for 0.6 s hold; no overlay; foreground service with a watchdog alarm and a
  BOOT_COMPLETED / MY_PACKAGE_REPLACED receiver; quiet `IMPORTANCE_MIN` notification channel.
- `GesturePermsBridge` — makes the red permissions note under the two-thumb switch clickable: shows a
  Game Space-styled dialog (`res/layout/gs_gesture_perms_dialog.xml`, original dialog 9-patch + row
  colour + orange button) with **Floating window** (live Allowed / Not allowed, opens
  `ACTION_MANAGE_OVERLAY_PERMISSION`) and **Autostart** (opens vivo Permission Manager autostart pages,
  through Shizuku `am start` if a direct call is refused, else App info).

**Smali / resource patches** (see `patches/`)
- `CommonHelpers.g()` forced true → the *Launch with a two-thumb press* row is shown on every model;
  `GSSwitchManager.f()` → `TwoThumbBridge.isEnabled()`.
- `GameSpaceHomePage`/layout patches: Game Center button, promo card, planet icon removed;
  Recommendations tab → Highlights (Game Memories); Career tab → Game data (usage screen);
  library tabs removed; Realm leaderboard hidden; FAQ icon hidden; time-of-day English;
  "Modded by Jee" credit (red) added to the Game Cube settings tab; launch-sound button shortened
  to **Auto**, Game Cube button to **Open**.
- Translation files and label images in `patches/translate_v3.py`, `patches/apply_translations.py`,
  `patches/make_label_pngs.py`, `patches/make_badge_pngs.py`, `patches/zh_en_map.txt`.

## Repository layout

```
helper/src/com/gamespace/helper/   Java sources of the mod's runtime (compiled into classes8.dex)
helper/shizuku_libs/               Shizuku API 13.1.5 jars (api, aidl, shared, provider)
patches/                           Python patch scripts applied to the apktool-decoded app + translation map
res/layout/                        Extra layouts added to the APK (gs_gesture_perms_dialog.xml, gs_manage_apps*.xml)
tools/                             build_helper.ps1, add_helper_dex.py, sign.ps1
docs/PHASE1_REPORT.md              Analysis of the original Game Center APK (entry points, deps, feasibility)
BUILDING.md                        How to rebuild the APK from Game Center 7.2.92.4
```

The decoded original app itself is **not** in this repository (it is gigabytes of vivo's code);
`BUILDING.md` explains how to recreate the decoded tree from your own copy of
`Game Center_7.2.92.4.apk`.

## Credits

- [Shizuku](https://github.com/RikkaApps/Shizuku) (dev.rikka.shizuku 13.1.5, Apache-2.0) — shell access
  for hide-icon, gesture and CPU/GPU fallback.
- All Game Space code, resources and artwork belong to vivo / BBK. This repository only contains the
  modifications and the patch scripts; the APK is a personal modification of the app already on the
  owner's device, not for redistribution.
