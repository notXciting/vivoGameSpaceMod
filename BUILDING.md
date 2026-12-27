# Building the mod

This describes how the signed APK in the Releases page was produced from vivo's
`Game Center_7.2.92.4.apk` (`com.vivo.game`, 7.2.92.4 / 72924).

The decoded original app (≈86,000 files, ~1.3 GB) is not stored in this repository — it is vivo's code.
Recreate it from your own copy of the APK and apply the same scripts.

## Requirements

| Tool | Used for |
|---|---|
| [apktool](https://apktool.org) 2.12+ | decode / rebuild the APK |
| JDK 17 | `javac` for the helper |
| Android SDK build-tools 35.0.0 | `aapt2` (inside apktool), `d8`, `zipalign`, `apksigner` |
| Android SDK platforms `android-35` | `android.jar` for compiling the helper |
| Python 3 | patch scripts, dex merging |
| `adb` | pulling the original native libs from the phone |

Working layout assumed by the scripts (same as the original build):

```
<workspace>/
  Game Center_7.2.92.4.apk        your copy of vivo Game Center 7.2.92.4
  extraction/
    decoded/                      apktool d output (the modified copy)
    helper/src/...                the helper sources from this repo (helper/src)
    helper/shizuku_libs/          the four Shizuku jars
    helper/dex/classes.dex        built helper dex
    unsigned.apk, unsigned_with_helper.apk, aligned.apk
  repo/                           this repository (scripts, tools)
```

`patches/*.py` contain absolute paths from the original machine (`C:\Coding\Game Center\extraction\...`);
if your workspace lives elsewhere, replace that prefix before running them.
`tools/build_helper.ps1`, `tools/add_helper_dex.py` and `tools/sign.ps1` use paths relative to the
repo + environment variables (`JAVA_HOME`, `ANDROID_SDK_ROOT`).

## Steps

### 1. Decode the original APK

```powershell
java -Xmx6g -jar apktool.jar d "Game Center_7.2.92.4.apk" -o extraction\decoded
```

### 2. Pull the native libraries from the phone

The APK references `libmmkv.so`, `libpag.so`, `libwinemu.so`, `libocr.so` … but ships **no** `.so` files
inside; they live on the device. With USB debugging enabled:

```powershell
adb shell "ls /system/custom/app/vivogame/lib/arm64"      # 36 libs, ~51 MB
adb pull /system/custom/app/vivogame/lib/arm64 extraction\libpull
# copy them into the decoded tree:
mkdir extraction\decoded\lib\arm64-v8a
copy extraction\libpull\*.so extraction\decoded\lib\arm64-v8a\
```

### 3. Copy the helper sources and Shizuku jars

```
repo\helper\src  ->  extraction\helper\src
repo\helper\shizuku_libs  ->  extraction\helper\shizuku_libs
```

### 4. Apply the patches

Run the Python scripts against `extraction\decoded` in this order (the order they were applied when the
mod was built; each script is a small, readable transform and can be re-inspected before running):

```
patch.py                 fix_layouts.py           strip_perms.py
rename_auths.py          fix_names.py             revert_debug.py
apply_translations.py    patch_card.py            patch_local_list.py
patch_all.py             fix_reg.py               patch_manifest_service.py
stub_nao.py              translate_v2.py          translate_v3.py
patch_manage_buttons.py  fix_apostrophes.py       revert_lib.py
remove_home_btn.py       patch_time_units.py      hide_gc_button.py
patch_lib_strings.py     patch_settings_strings.py
patch_round3.py          patch_recent.py          patch_recent2.py
patch_highlights.py      patch_round4.py          fix_adapter_inject.py
fix_manifest.py          patch_round5.py          patch_h8a.py
patch_realm.py           patch_round6.py          patch_round7.py
make_label_pngs.py       patch_browse.py          fix_netengine.py
patch_initdata.py        fix_ne_cleanup.py        patch_round8.py
patch_round9.py          patch_round10.py         patch_round11.py
patch_round12.py         patch_modded_by.py
patch_round13.py         patch_round13b.py          make_badge_pngs.py
patch_round14.py         patch_round14b.py
patch_round15.py
```

(Some patches only apply once; a script that prints "already applied" or "not found" after a later
round has changed the same method is expected. `revert_*.py` are the rollback scripts used while
working and are kept for reference; `revert_clone_all.py` + `fix_launchapphelper.py` undo the aborted
App Clone experiment and leave the tree in the final state.)

### 5. Build the helper dex

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-17...'
$env:ANDROID_SDK_ROOT = 'C:\Android\Sdk'
powershell -File repo\tools\build_helper.ps1        # -> helper\dex\classes.dex
```

This compiles `com.gamespace.helper.*` (13 classes) and dexes them together with the Shizuku API.

### 6. Rebuild the APK and merge the helper

```powershell
cd extraction
java -Xmx6g -jar apktool.jar b decoded -o unsigned.apk     # ~10 minutes (aapt2 on the huge resource set)
python repo\tools\add_helper_dex.py unsigned.apk unsigned_with_helper.apk helper\dex\classes.dex
```

`add_helper_dex.py` appends the helper dex as `classes8.dex` (the original has 7 dex: classes..classes7).

### 7. Align and sign with your own key

Generate a personal keystore once (keep it **outside** the repo):

```powershell
keytool -genkeypair -v -keystore signing\gamespace-release.jks -alias gamespace `
        -keyalg RSA -keysize 2048 -validity 10000
```

Then:

```powershell
powershell -File repo\tools\sign.ps1 -Keystore signing\gamespace-release.jks `
          -KeyAlias gamespace -StorePass <pass> -KeyPass <pass>
# -> GameSpace-Extracted.apk
adb install -r GameSpace-Extracted.apk
```

The resulting APK has `package com.gamespace.standalone`, `versionName 7.2.92.4`, `versionCode 72924`.

## Notes about the device

- **Shizuku** (https://shizuku.rikka.app) must be installed and running (start it over Wireless
  debugging / adb) for *Hide app icon* and the *two-thumb gesture*; when Manage apps is opened the
  first time, Shizuku asks to allow **Game Space**.
- Grant **Usage access** (Settings → Special permissions → Usage access) for play time and the
  **Game data** screen, and **Photos & videos** for Highlights.
- No "Display over other apps" permission is needed — the gesture reads the touch input device
  through Shizuku and draws no overlay.
