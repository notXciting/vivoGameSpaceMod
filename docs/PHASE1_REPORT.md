# Game Space extraction — Phase 1 report (Steps 1–4)

Date: 2026-12-26
APK: `Game Center_7.2.92.4.apk` (84,309,107 bytes)
Status: static analysis complete; waiting for approval before any build. Phone NOT connected by adb.

## 0. Tools and phone status

Present:
- JDK 25 (Eclipse Adoptium), `adb` 36.0.2 (platform-tools), Android SDK `C:\Android\Sdk` with build-tools 35.0.0 (`aapt2`, `apksigner`, `zipalign`, `d8`, `dexdump`), platforms android-35/36.
- Python 3.14 + androguard 4.1.4.
- Found on disk and used: jadx 1.5.7 (`C:\Coding\FreeBuff\vivo IME pro\tools\jadx\bin\jadx.bat`), apktool 2.12.0 (`C:\Coding\Agile\tools\apktool.jar`).

Missing / not available:
- REA MCP server is not exposed in this harness (no REA tools present).
- Gradle / Kotlin compiler not on PATH (will use/download Gradle wrapper after build approval).
- Ghidra / IDA / Hopper not installed. Not needed yet: the APK contains **zero** `.so` files (see §1.6), so there was nothing native to disassemble. They would only matter if we later analyse downloaded runtime libs.
- ripgrep not installed (used androguard/jadx/findstr instead).

Phone: `adb devices -l` shows no devices and `adb mdns services` finds no wireless-debug service.
To enable USB debugging on OriginOS/iQOO: Settings → System management (系统管理) → About phone (关于手机) → tap Software version / Build number 7 times → Developer options (开发者选项) → enable **USB debugging** (USB 调试). Connect USB, choose File Transfer, accept the "Allow USB debugging" RSA prompt. For wireless: Developer options → Wireless debugging (无线调试) → pair with code (`adb pair host:port` then `adb connect host:port`).

## 1. Target identification

### 1.1 Identity (proven: aapt2 dump badging, manifest)
- package `com.vivo.game`; versionName `7.2.92.4`; versionCode `72924`
- label Game Center / 游戏中心; developer iQOO/vivo (BBK)
- minSdk 21, targetSdk 36, compileSdk 36 (Android 16)
- application class `com.vivo.game.cover.GameCoverApplication` (not GameSpaceApplication; Game Space is a lifecycle sub-module loaded via `AProxyLifeCycleManager`, `GameCoverApplication.attachBaseContext`)
- single APK: no splits (`split` absent), 7 dex (`classes.dex`..`classes7.dex`), 11,718 entries, 11,087 `res/` files, 449 `assets/` files
- **no `lib/` and no `.so` files** in the APK

### 1.2 Signing
`apksigner verify --print-certs`: v1+v2+v3, 1 current signer:
- DN `CN=bbkmobile.com.cn, OU=IQOO, O=BBK, L=Dongguan View, ST=Guangdong, C=CN`, email bbktel@bbktel.com
- SHA-256 `bcc35d4d3606f154f0402ab7634e8490c0b244c2675c3c6238986987024f0c02`
Additionally `META-INF/OLD_PLAT.RSA/.SF` contains an older "vivo platform app" certificate (`CN=vivo platform app, O=vivo Mobile Communication Company Limited`) — platform signing lineage. No `sharedUserId` in manifest. On a retail ROM this is expected to be a preinstalled/privileged app, which is how it gets permission to use `WRITE_SECURE_SETTINGS`, GameCube providers, `CHANGE_COMPONENT_ENABLED_STATE`, `INJECT_EVENTS`, etc. A re-signed side-loaded APK cannot inherit those (proven by manifest requests + code below; exact grant state must be confirmed on the phone).

### 1.3 Where Game Space lives
**Inside this APK.** Evidence:
- package `com.vivo.gamespace` contains **1,767 decompiled classes** plus `com.vivo.game.gamespace` (6 classes: GSSwitchManager, ZGameAIKeyService, ZGameMenuKeyService, AIKey* helpers).
- 810 `gs_*.xml` resources/layouts and 102 `gs_*` strings, Game Space assets (`game_space_bubble.pag`, `gs_*.pag`, etc.).
- manifest declares Game Space activities/services (e.g. `GameSpaceHostActivity`, `GameSpaceSplashActivity`, `GestureSplashActivity`, `ZGameMenuKeyService`, `GSGrowthSystemActivity`, `GsCastActivity`, Steam activities; manifest lines 574–673).
- no code references a separate `com.vivo.gamespace` package; resource string `game_space_shortcut_pkgname = com.vivo.gamespace` is a leftover shortcut pkg id.

### 1.4 It is NOT the same as system Game Cube (游戏魔盒) — but Game Space depends on Game Cube
Game Space's home/screens are in this APK, but several features call the separate system app `com.vivo.gamecube`:
- per-game settings: `GSGameCubeUtil.Companion.b()` starts `ComponentName("com.vivo.gamecube", "com.vivo.gamecube.GameCubeMainActivity")` with game parameter (`ui/main/homepage/GSGameCubeUtil.java:37`), fallback to GameCube's launch intent.
- game review: `GameReviewUtils.d()` queries `content://com.vivo.gamecube.provider/game_mode_heart_rate`; `GuidDialogFragment` sends `com.vivo.gamecube.GAMEREVIEW`/`GAMECUBE`; `GSMomentActivity` and `GSSplashIntentService` read `com.vivo.gamecube` package meta-data (`is_support_gamecube_eight`).
- launch boost / flash launch: `LaunchStationUtils.d()` calls method on `content://com.vivo.gamecube.provider`; `BoostLaunch` posts `hasLinkBoostRight` / `launchGameWithRight` to `content://com.vivo.sdkplugin.provider.UnionProtocolProvider`.
- manifest requests `com.vivo.gamecube.permission.GAME_PROVIDER`; `GameSpaceSplashActivity` handles `jump_from=com.vivo.gamecube`.
- `ScreenModeManager` watches global/secure settings `upnp_cast_connect_status`, `upnpserver_conn_cast_mode` and writes `support_gamecast_mode`.
- "Ultra Game Mode": no separate package referenced; the game modes in play are GameCube `GameMode.BOOST`/"Monster" in `LaunchStationUtils`.
- host also writes `Settings.Global "is_game_space"` on resume/pause (requires WRITE_SECURE_SETTINGS; exception is caught).

So: Game Space home/logic is bundled here; its system-level game-mode, per-game settings, game review data and boost delegates live in `com.vivo.gamecube` (not in this APK, separate system app). Neither is a downloaded plugin.

### 1.5 App architecture
`GameCoverApplication.attachBaseContext` registers 4 proxy modules (`GameCoreApplication` core, `GameSpaceApplication` gs, `GameApplication` gc, `AppWidgetApplication` widget) via `AProxyLifeCycleManager.d(...)`. Game Space is the "gs" module; it imports the shared "core" module heavily: 2,145 `com.vivo.game.*` imports from Game Space files (432 log, 313 core.utils, 149 core, 135 core.spirit, 113 core.ui.widget, 103 report.commonHelper, 85 core.account, 68 core.sharepreference, 36 appwidget badge model, 31 network, 28 core.pm, 27 launchstation, 17 usage, 6 db.cache, ...). It also imports large third-party/gc code: xiaoji Steam SDK, Gamesir, winemu (Wine), vivo playersdk/upnpsdk/playengine, kxk vv UGC, NetEase epay, Alipay/WeChat/Weibo share, Tangram (store), etc.

### 1.6 Native libraries (critical finding)
The APK has **no `lib/` directory and zero `.so` files**, yet the code loads many native libraries:
- `libmmkv.so` via `GSSp` -> `com.tencent.mmkv.MMKV.n()` -> `ReLinkerInstance` `System.loadLibrary("mmkv")` (not present in APK).
- `libvivo_account_wave.so`, `libvivo_account_sdk.so`, `libvsecbox.so`, `libvivoseckey.so`, `libvivosgmain.so`, `libvmediakit.so`, `libvraplite.so`, `libzstd_ext.so`, `libbrotli.so`, `libpatchutils.so`, `libpatcherV2.so`, `libcrashcollector.so`, `libvct.so`, `libqcrash.so`, ...
- Game Space specific: `libvcap_core.so`, `libvcap_opencl.so` + OCR lib (Game Memory/AI photo, `com.vivo.gamephotomemory.OcrDetectLocal`), `libwinemu.so`, `libxserver.so`, `libgpuinfo.so`, `libwebdav_jni.so` (Steam/Wine), `libsteamkit_core.so` (Steam SDK), `libGamesir.so` (GameSir), `libpag.so` (PAG animations), player/media libs.
- `libglide-webp` / exoplayer ffmpeg etc. also requested in places.
This means the provided APK relies on native libs that are either in the device's system/vendor partitions or in an ABI split/plugin not present in the workspace. Before building we must inspect the installed package on the phone (`pm path com.vivo.game`, `ls` its lib dirs, look for `libmmkv.so`). This directly blocks the "Extract" route unless those libs exist and can be repackaged legally/technically (many are vivo proprietary).

## 2. Entry points / feature inventory

### 2.1 Entry points (manifest + code)
- **GameSpaceSplashActivity** `com.vivo.gamespace.ui.splash.GameSpaceSplashActivity` — exported, MAIN (manifest line 619), theme full screen. Flow `J1()`: privacy (PrivacyDataHelper/ActivationPresenter) → major permission gate (`PermissionManager.PERMISSION_MAJOR = {READ_PHONE_STATE}`) → `GSJumpUtils.b(this, GameSpaceHostActivity.class, mJumpItem)`.
- **GameSpaceHostActivity** `com.vivo.gamespace.ui.main.GameSpaceHostActivity` — not exported, singleTask (line 603), ARouter `/gamespace/hostactivity`; main UI; 4 fragments (Recommend, My, Usage, Career).
- **Normal Game Center launch to Game Space**: `vivogame://game.vivo.com/openjump2?j_type=30` → `SightJumpUtils.jumpToGameSpaceLaunch` → VRouter `/gamespace/GameSpaceEntranceActivity` → `GameSpaceSplashActivity` (`VRouterMapImpl$$gamespace.java`).
- **Home-screen shortcut**: `GSHomepageShortcutLayout` pins shortcut id `com.vivo.vivospace` targeting `vivogame://game.vivo.com/openjump2?j_type=30&source=2` via `ShortcutUtil` (ShortcutManager requestPinShortcut); `GameSpaceHostActivity` constructor fields E/F same.
- **Gesture launch** `gamespace://gesture/launch` → exported **GestureSplashActivity** (VIEW filter, line 606) and exported **GestureLaunchService** (`com.vivo.gamespace.GESTURE_LAUNCH`, lines 613–618); receiver `GestureCancelReceiver` for `com.vivo.gamespace.ACTION_CANCEL_GESTURE_LAUNCH` (protected by signature permission `com.vivo.gamespace.permission.CANCEL_GESTURE`). Trigger intended from system shoulder/pressure keys; service checks foreground/windowing via `ActivityManager.getRunningTasks(1)` + reflection.
- **NFC tag entry** exported **NfcDialogActivity** (line 588, NDEF/TECH/TAG_DISCOVERED, mime `application/com.vivo.game`).
- **ZGameAIKeyService** exported (line 650, action `vivo.settings.JOVI_KEY_SETTINGS_ACTION`, meta `vivo.settings.values=game_space`, process `:aikey`) — Jovi AI key integration; checks top task via `getRunningTasks`, requires `Settings.canDrawOverlays` on API 29+, opens `vivogame://...openjump2?j_type=30`.
- **ZGameMenuKeyService** exported (line 659, permission `com.vivo.game.gamespace.permission.START_ZGAMEMENU` signature, foregroundServiceType specialUse) — cast/TV menu/cursor mode service for UPnP cast; receives broadcasts `com.vivo.gamespace.shoulderbuttons`, `com.vivo.gamespace.homebutton`.
- **Internal screens** (none exported except above): GamePeripheralsActivity, GSMemoryActivity, GSVideoPlayerActivity, GSGalleryActivity, GSMomentActivity, GsCastActivity, GsCastLargeScreenActivity (process `:cast`), VirtualGamepadActivity, SteamLoginActivity, SteamGameDetailActivity, SteamAchievementActivity, SteamWineActivity, SteamWineDependencyInstallActivity, PhotoActivity, ImagePickerActivity, ImagePreviewActivity, GSGameCareerActivity, GSUsageActivity, GSTgpMatchListActivity, GSGrowthSystemActivity, GSGrowthSystemPlanetActivity, GSGrowthWebActivity, GSTempActivity, GSMyGameActivity (manifest lines 574–673).
- **GameSpaceService** ARouter provider `/gamespace/center` returning `GameSpaceHostActivity.class`; `/gamespace/usage` (`GameUsageQueryServiceImpl`); `/gamespace/generate` (`SpaceCenterServiceImpl`, video generation); `/gamespace/hostactivity`.
- **Deep links `vivogame`** handled by Game Center OpenJumpActivity2 (not Game Space itself) and route j_type 30/32/402/403/404 to Game Space routes.

### 2.2 Features, triggers and screens (labels: A normal app; B needs user-granted special access; C Shizuku/adb; D impossible standalone without platform/vivo/account/native runtime)
| # | Feature / screen | Trigger / entry | Depends on (evidence) | Label |
|---|---|---|---|---|
| 1 | Game Space home shell (tab host, landscape, back/exit guide, recents screenshot mask, gamepad key nav, nav-bar hiding) | GameSpaceHostActivity | Local UI + core base activity; writes `Settings.Global is_game_space` (WRITE_SECURE_SETTINGS, caught) (`GameSpaceHostActivity.java:188-193, 402-571, 762-804`); initializes Steam SDK & boost manager | **A** (UI) / **D** for `is_game_space` system hook |
| 2 | Four tabs: Recommend / My / Usage / Career | Host creates GSRecommendSwitcherFragment, GsMyGameNewFragment, GSUsageFragment, GSGameCareerFragment (`GameSpaceHostActivity.java:470-484`) | see below | — |
| 3 | **My Games**: installed game cards, recent/newly installed sorting, cover images, game details, play time, shortcuts row, net error/empty states | My tab (default `J1(1)`) | Package list + UsageStats; game metadata via HTTP POST `main.gamecenter.vivo.com.cn/clientRequest/space/getGameList` (`GameInfoNao.a`), cover request `/api/magicbox/queryGameCardImages` (`GSRequestParams`); `GameInfoNao` builds `installedGameInfos` + openId (empty if logged out), failure → error state. Package visibility via QUERY_ALL_PACKAGES (normal) | **A** online (server must accept re-signed app); offline = error/empty unless we add local fallback |
| 4 | Launch installed game | game card click | `GameCoreComponent.getPackageService().onPackageClicked` (core) / `PackageUnit.k`; standard launch intent. Hidden desktop component enabling uses `PackageManager.setComponentEnabledSetting` (needs CHANGE_COMPONENT_ENABLED_STATE signature) (`LaunchAppHelper.a`) | **A** normal launch; **D** hide/unhide via component state (C via Shizuku `pm enable/disable`) |
| 5 | Flash launch / Link Boost / one-key clear / boost mode / game right list | per-game settings, game card launch actions | `BoostLaunch`, `LaunchStationUtils.d` calls `content://com.vivo.gamecube.provider` method; `LaunchStationUtils.e` calls `content://com.vivo.sdkplugin.provider.UnionProtocolProvider`; `LinkBoostHelper` same; requires signatureOrSystem permissions (`com.vivo.sdkplugin.provider.WRITE_UNION_PROVIDER`, `com.vivo.gamecube.permission.GAME_PROVIDER`); `CommonHelpers.X` reads GameCube settings; `LaunchStationUtils.l()` GameMode BOOST/Monster | **D** (falls back to normal launch when provider call throws) |
| 6 | Per-game settings dialog (general, accelerate, startup, cube, steam) | gear on game card / long press | local switches + `GSGameCubeUtil` starts GameCubeMainActivity for cube settings; link boost via union provider; startup/steam local/steam runtime | local toggles **A**; cube/link boost **D**; Steam **D** |
| 7 | My Games expanded folder / All games / phone+Steam folder tabs / hide & uninstall dialogs | `GSMyGameActivity` (`P()`), "all" button | PackageManager, local usage; uninstall via installer dialog (user confirm); launcher hide queries `content://com.bbk.launcher2.settings` / `com.vivo.game.card` provider (proprietary); Steam folder is Steam runtime | folder/list **A**; launcher hide **D**; Steam **D** |
| 8 | Background customization | home settings / `ImagePickerActivity`, `ImagePreviewActivity`, `BackgroundManager` | system photo picker + local Room `BgDao`/`BgEntity`; optional WebP cache | **A/B** (photo picker; no storage permission on API 33+) |
| 9 | Home shortcut / add widget / exit guide | `GSHomepageShortcutLayout`, `ExitGuideDialog`, `AddWidgetUtils`, `ShortcutUtil` | pinned shortcut to `vivogame://...j_type=30` (OpenJumpActivity2 in Game Center); vivo launcher `content://com.bbk.launcher2.settings/...` and Game Center widget providers (`com.vivo.game.appwidget.addwidget`) | as-is **D**; own launcher shortcut **A**; vivo widget add **D** |
| 10 | Phone status / CPU-GPU monitor / network speed / storage | My tab cards `PhoneStatusNewLayout`, CpuHelper/GpuHelper, ShellManager | reads `/sys/devices/system/cpu/*`, GPU sysfs; `ShellManager` uses `ServiceManager.getService("vivo_daemon.service")` `VivoDmServiceProxy.runShellWithResult` (signature/system service); battery via BatteryManager; network via TrafficStats for own UID | basic battery/net **A**; CPU/GPU temps+clocks **D** (Shizuku could read sysfs → **C**) |
| 11 | Bluetooth/USB gamepad connect + GameSir settings | gamepad fragment/dialog (`GsGamePadFragment`, `GsBtScanDialog`, `ui/gamepad/gamesir`) | `BluetoothAdapter` runtime perms (BLUETOOTH_CONNECT/SCAN), USB permission dialog; GameSir SDK loads `libGamesir.so` (not in APK); gamesir.gcm firmware/network | standard gamepad status **B**; GameSir-specific **D** (missing native lib) |
| 12 | WZRY (Honor of Kings) card + TGP match list / game review | `WZRYNewView/Model`, `GSTgpMatchListActivity`, `TgpMatchSyncList`, `SGameRecordPermissionManager` | vivo APIs `/api/magicbox/tgpRoleInfo`, `/tgpMatchListV2`, `/battleReport/...`; `SGameRecordPermissionManager`/`TgpAuthorizeRepo` Tencent authorization; requires game installed + authorization; account | **D** |
| 13 | New-user recommendation / game feeds | `GSRecommendGameFragment`/`GameListHelper` | network content, Game Center stores/client; out of scope per rules | out of scope / **D** for store download |
| 14 | Recommend tab: 游戏推荐, 新游预约, 高帧率游戏, 支持游戏, START 云游戏, UU 远程 (visible per device/switch) | Recommend fragment subtree | server lists (`queryRecommendGames`, `rankList`, `queryTopicGames`, `queryPersonalAppointmentList`, `gamepad/supportGameListV2`, `tencentCloudGames`); downloads/store/Game Center; START via Tencent START app/cloud sdk; UU tab launches `com.netease.uuremote` or app store | store lists **D/out of scope**; UU/START launching external app **A** if installed |
| 15 | Usage statistics (play time last 7 days/all time, per-game pie, hour chart, data traffic last 7d, share) | Usage tab `GSUsageFragment` + `GSUsageStateManager` + `UsageInfoViewModel` + `GameNetworkStatsManager` | `UsageStatsManager.queryUsageStats` requires `PACKAGE_USAGE_STATS` appop (user grant via Settings, or adb `appops set <pkg> GET_USAGE_STATS allow`); `NetworkStatsManager` (netstats, same appop) `GameNetworkStatsManager` uses tencent `p.open` wrapper; `GameUsageStateManager.a` opens `ACTION_USAGE_ACCESS_SETTINGS` when empty; share bitmap to MediaStore (media permission on older APIs) | **B** (fallback **C** adb/Shizuku appops) |
| 16 | Game Career tab (profile, play time, top games, highlight, achievements, growth system entry, Steam career) | Career tab `GSGameCareerFragment`, `GSGameCareerActivity` | vivo account (`UserInfoManager`) + server `space/myPage`, `space/userPlayTime`, `space/steam/*`; Steam career requires Steam login/native SDK; requires login for profile/server data | local playtime part **A/B**; vivo-account part **D**; Steam **D** |
| 17 | Growth System "秘境" (planets, tasks, pendants, level, account migration) | entry from My/Career (`GSGrowthSystemView`), `GSGrowthSystemActivity/Planet/Web` | `GrowthRequest` endpoints `api/magicbox/config/growthsystem`, `.../userData`, `report*`, `bindAccount`, `rankData`; `UserInfoManager` vivo account; WebView for web activity; gyroscope/sensor; OpenGL; network | **D** (login + server) |
| 18 | Game review / 复盘 (performance, heart rate, highlights, AI media tags) | `GuidDialogFragment` / `GameReviewUtils` / `GSTgpMatchListActivity`; actions from GameCube | `Settings.System` read `use_thai_calendar`; `content://com.vivo.gamecube.provider/game_mode_heart_rate`; Guid launches GameCube actions; writes screenshots to `Pictures/Games` (`GameReviewUtils.b/c/f`), XSpace user id reflection (`RecorderUtils`) | GameCube data **D**; local display of existing screenshots **B** (media perms) |
| 19 | Game Moments / 游戏时刻 (video feed, titles, gallery, player, share/delete) | `GSMomentActivity`, `GSVideoPlayerActivity`, `GSGalleryActivity`, `GSTempActivity` | network feeds (`gameassistant.vivo.com.cn/clientRequest/game-assistant/feed/getFeedChannel`, `getVideoInfo`), MediaStore local media (READ_MEDIA_VIDEO/IMAGES), `com.vivo.playersdk.VivoPlayerView` (native media/ExoPlayer/ijk), `com.vivo.seckeysdk`, share; parent UGC feed from kxk vv | local gallery **B**; network video **A/D** (playersdk native libs missing / server); UGC store-like content out of scope |
| 20 | Game Memory / AI album (highlight photos/videos) | `GSMemoryActivity` (`/video/memory`) + `GSMemoryUtils` + `VivoGamePhoto` | MediaStore query, `com.vivo.gamephotomemory.VivoGamePhoto.getGameMemory`, `OcrDetectLocal` loads `vcap_core`/`vcap_opencl`/OCR lib, AI model assets `det_model.vaimlite`/`rec_model.vaimlite`, algorithm config from `config/global`; requires media perms | local list **B**; AI memory **D** (missing native libs, vivo SDK) |
| 21 | Screen cast / 投屏 (TV/PC/live, device discovery, game cast, mirror cast, cast saved state, TV cursor/setting float) | `GsCastActivity` (`/screen/cast`), `GsCastLargeScreenActivity` (process `:cast`), `GsCastTvFragment`, `GsCastTvManager`, `ZGameMenuKeyService` | `com.vivo.upnpsdk.PushSdkHelper` binds explicit `ComponentName("com.vivo.upnpserver", "com.vivo.upnpserver.sdk.UpnpSdkService")` (`PushSdkHelper.java:388-395`), AIDL callbacks, `com.vivo.upnpserver` SDK; manifest requests `com.vivo.upnpserver.permission.START_UPNP_SERVICE`, `com.vivo.permission.ACCESS_VIVO_CAST_DISPLAY`; `Settings.Global/Secure` cast state (`ScreenModeManager.java:171-172, 468-514`) incl. `Settings.Secure.putInt("support_gamecast_mode")` (WRITE_SECURE_SETTINGS); `ZGameMenuKeyService` signature permission; UPnP network | **D** (vivo service + signature/privileged settings); bindService from user app untested |
| 22 | Virtual gamepad on cast display | `VirtualGamepadActivity`, `InputEventInjector` | `InputManager.injectInputEvent` with displayId 90001 needs `INJECT_EVENTS` (signature) (`InputEventInjector.java:86-100, 130-141`) | **D** |
| 23 | NFC game badges / peripherals (read/write NDEF, badge bind dialog, game association, peripheral list) | NFC tag → exported NfcDialogActivity; GamePeripheralsActivity | `NfcAdapter`, `Ndef` read/write in `NfcUtils` (MIME `application/com.vivo.game`, XOR obfuscation, not security); `PeripheralApiClient` HTTP `w.gamecenter.vivo.com.cn/clientRequest/gameRelatedProduct/{bind,info,list}`; UserInfoManager token; appwidget badge model | local NFC read/write **A/B** (NFC normal permission + foreground); account-bound sync **D** |
| 24 | Gesture/splash entry (shoulder/pressure gesture, gesture animation, screenshot warp) | exported GestureSplashActivity (`gamespace://gesture/launch`), GestureLaunchService, GestureCancelReceiver; system sends intent | `ActivityManager.getRunningTasks(1)` (REAL_GET_TASKS signature for other tasks), reflection `WindowConfiguration.getWindowingMode`, system-triggering app not in APK; deep link itself works | manual/deep link **A**; hardware trigger **D** |
| 25 | Jovi AI key shortcut | ZGameAIKeyService `:aikey` | `SystemProperties`, `getRunningTasks`, `Settings.canDrawOverlays`, `vivogame://...openjump2?j_type=30`; system settings rendezvous (vivo settings key) | **D** (system integration); can be invoked by adb for testing |
| 26 | Game Space home-screen shortcut via vivo launcher | GSHomepageShortcutLayout, ExitGuideDialog, ShortcutUtil | standard ShortcutManager requestPinShortcut with URI resolved by Game Center OpenJumpActivity2; launcher settings provider for checks/removal | original **D**; own shortcut **A** |
| 27 | Steam library / login / achievements / detail / downloads / wine env / PC game launch | Steam items inside My Games/Career; `SteamLoginActivity`, `SteamGameFolderFragment`, `SteamAchievementActivity`, `SteamWineActivity`, `SteamWineDependencyInstallActivity` | bundled `com.xiaoji.sdkdemo`/`com.xiaoji.egggame` Steam SDK loads `libsteamkit_core.so`; `com.winemu.*` loads `libwinemu.so`/`libxserver.so`/`libgpuinfo.so`; downloads runtime/data from `vivo-ota.xiaoji.com` and other URLs; `PartnerWinEmuSdkBridge`, `PartnerRuntimeResource`; network + storage; package install of runtime; virtual gamepad/overlay | **D** (missing proprietary native runtime/SDK components, server, install pipeline). No honest standalone reproduction possible |
| 28 | Per-app/file sharing, payment, login, promotions/welfare links inside Game Space | many buttons (share, welfare helper `com.vivo.game.welfare...`, `com.vivo.game.card.tgp.provider`) | NetEase epay SDK, WeChat/Weibo/QQ SDK, Game Center account/points/welfare; out of scope | out of scope / **D** |
| 29 | Privacy/consent & analytics | splash ActivationPresenter/PrivacyDataHelper; AppTrackUtil/VivoDataReportUtils/GSTraceData everywhere | vivo privacy SDK & UnionProtocol provider `content://com.vivo.sdkplugin.provider.UnionProtocolProvider/protocol`, `com.vivo.sdkplugin.provider.protocol.READ_UNION_PROVIDER` (signatureOrSystem); analytics trackers | replace with own first-run consent **A**; original vivo privacy provider **D**; trackers removed |

## 3. Call chains (selected, with file/method evidence)

### 3.1 Entry → home
`vivogame://game.vivo.com/openjump2?j_type=30` (OpenJumpActivity2 / `SightJumpUtils.doJump` case 30 at SightJumpUtils.java:1829-1830)
→ `SightJumpUtils.jumpToGameSpaceLaunch()`
→ VRouter `/gamespace/GameSpaceEntranceActivity` → `VRouterMapImpl$$gamespace` maps to `com.vivo.gamespace.ui.splash.GameSpaceSplashActivity`
→ `GameSpaceSplashActivity.J1()`:
   - `PrivacyDataHelper.b()`? ActivationPresenter dialog (IPrivacyAgreeInterface);
   - `PermissionManager.isMajorPermissionsGranted()` (READ_PHONE_STATE) / `checkMajorPermissions()`;
   - `startActivity(GSJumpUtils.b(this, GameSpaceHostActivity.class, mJumpItem))`;
   - `B1()` + `GSSplashIntentService` (init MMKV migration, read GameCube meta-data `is_support_gamecube_eight`, fetch `config/global`, `GSLocalGame.f()`).
→ `GameSpaceHostActivity.onCreate`:
   - `SpaceGameBoostManager.b()`, `SteamSdkInitializer.b("host")`, `setContentView(plug_game_space_host_activity)`,
   - creates 4 fragments: `GSRecommendSwitcherFragment`, `GsMyGameNewFragment`, `GSUsageFragment`, `GSGameCareerFragment`; `J1(1)` (My) or `J1(2)` if jumpType 32;
   - `ShortcutUtil.b(... com.vivo.vivospace ...)`, `LaunchIdleManager.d("space")`, `UserInfoManager.i().v()`, `GameReviewUtils.a(this)`, `GsMemoryModelSupportManager.c(this)`.
   - onResume: `E1(true)` writes `Settings.Global is_game_space=1`; `TgpMatchSyncList.a()`.
   - onPause: captures root view bitmap for recents mask; `E1(false)`.

### 3.2 My Games data
`GsMyGameNewFragment` → `GsMyGameNewPresent` → `LocalGameManager.c()`:
- `GameUsageManagerKt.g()` → `PackageInfoManager.e()` (installed apps map populated by core PackageInfoManager.j from `GameApplicationProxy.b`; `PackageUtils`)
- builds `installedGameInfos` + `openId` (empty when logged out)
- `GameInfoNao.a()`: `GSHttpRequester.f(POST, GSRequestParams.f49196c = https://main.gamecenter.vivo.com.cn/clientRequest/space/getGameList, map, listener, GameSpaceGameItemParser)`
- on success: `GSLocalGame.f50175c = list`; cover request `GSRequestParams.f49198e = /api/magicbox/queryGameCardImages` via `GSLocalGame$CoverRequest`
- `LocalGameManager.e()`: `UsageStatsManager.queryUsageStats(3, now-2mo, now)` to set launch times (logs "no permission" if empty)
- card click → `GSDownloadBtnViewHolder`/`GSMyGameNewView` → `BoostLaunch.d()` → `realLaunchGame`:
  - `openAppType==2` → `PackageUnit.k` (download/store path)
  - else `LaunchStationUtils.e(bundle, "hasGameRunning")` (UnionProtocolProvider) → if running, `PackageUnit.k`; else `BoostLaunch.e` (request link boost) → `BoostLaunch.c` (`launchGameWithRight` → `LaunchStationUtils.y` → UnionProtocolProvider) → `CorePackageServiceWrapper.c` → `GameCoreComponent.getPackageService().onPackageClicked(...)`.

### 3.3 Usage
`GSUsageFragment` → `GSUsageStateManager` → `LocalGameManager.d` → usage stats query; `GameUsageStateManager.a/b` queries `UsageStatsManager.queryUsageStats(0/3, ...)`; `GameUsageStateManager.a` opens `Settings.ACTION_USAGE_ACCESS_SETTINGS` if empty; `GSUsageStateManager.d(context,map)` builds `GameUsageStatsQueryResult`; `GameNetworkStatsManager` wraps `NetworkStatsManager` (`getSystemService("netstats")`); `NetworkTrafficMonitor.i()` checks appop `android:get_usage_stats`.
`GameUsageQueryServiceImpl` implements ARouter `/gamespace/usage` for Game Center callers.

### 3.4 Career / account
`GSGameCareerFragment` implements `UserInfoManager.UserInfoListener/UserLoginStateListener`; uses `GameCareerUserInfoViewModel` → `GameCareerUserInfoRepo` → `UserInfoManager.i()`; endpoints `/clientRequest/space/myPage`, `/clientRequest/space/userPlayTime`; Steam subviews use `SteamAuthManager`/`SteamSdkInitializer` (libsteamkit_core.so); `GSGrowthSystemView` → `GSGrowthSystemActivity` → `GrowthRequest` `/api/magicbox/growthsystem/*`; `UserLoginDialogFragment`/`LoginManager` require `UserInfoManager.i().f28991h`.
`UserInfoManager` constructor: `AccountManager.get(app).addOnAccountsUpdatedListener(...)`; `VivoSystemAccount.b()` reads `AccountManager.getAccountsByType("BBKOnLineService")`, `peekAuthToken(account, "BBKOnLineServiceAuthToken")`; login via bundled `BBKAccountManager` (`toVivoAccount(activity)`), which queries `content://com.bbk.account.accountinfo/...` and `content://com.bbk.account.accounts.extras/...`; manifest requests signature permission `com.bbk.account.permission.READ_ACCOUNTINFO`.

### 3.5 Cast
`GsCastActivity` (ARouter `/screen/cast`) → `GsCastTvFragment`/`GsCastTvManager` → `PushSdkHelper.bindSdkService()` → `Intent.setClassName("com.vivo.upnpserver", "com.vivo.upnpserver.sdk.UpnpSdkService")` → `bindService`; callbacks `IBindCallback`, `IConnectResultListener`, `IGameConnectResultListener`, `ICastListener`, `IDeviceListListener`, `IPushListener`.
`GsCastLargeScreenActivity` process `:cast`; `ScreenModeManager` observes `Settings.Global upnp_cast_connect_status` / `Settings.Secure upnpserver_conn_cast_mode` and writes `Settings.Secure support_gamecast_mode` (`ScreenModeManager.java:171-172, 468-514`).
`ZGameMenuKeyService` (foreground service) receives shoulder-button/home-key broadcasts and shows TV cursor settings float; protected by signature permission.

### 3.6 GameCube / boost
- `LaunchStationUtils.d()`: `getContentResolver().acquireUnstableContentProviderClient(Uri.parse("content://com.vivo.gamecube.provider"))`, `.call(str,null,bundle)` (LaunchStationUtils.java:523).
- `LaunchStationUtils.e()`: `content://com.vivo.sdkplugin.provider.UnionProtocolProvider` `.call(method,null,params)` (line 549).
- `LaunchStationUtils.j()`: `Settings.Secure.getInt("vivo_gamecube_ai_strategy")` / string switch `vivo_gamecube_ai_strategy_switch` (lines 698-708); `o()` reads `gamecube_shorten_nav_bar_key_state` etc. via `CommonHelpers.X`; `k()` reads `game_do_not_disturb`.
- `GSGameCubeUtil`: `ComponentName("com.vivo.gamecube","com.vivo.gamecube.GameCubeMainActivity")` + `intent.putExtra("parameter", game)`; fallback `getLaunchIntentForPackage("com.vivo.gamecube")`.
- `GameReviewUtils.d`: `contentResolver.query(Uri.parse("content://com.vivo.gamecube.provider/game_mode_heart_rate"), null, "game_id =?", ...)`; `GSMomentActivity` checks `getApplicationInfo("com.vivo.gamecube",128).metaData`; `GameSpaceSplashActivity` handles `jump_from=com.vivo.gamecube` + `jump_target`.
- manifest requests `com.vivo.gamecube.permission.GAME_PROVIDER`, `com.vivo.gamecube` not bundled in APK.

### 3.7 Native / storage
- `GSSp.b()` → `MMKV.n(context)` → `ReLinkerInstance` → `System.loadLibrary("mmkv")`; no `libmmkv.so` in APK.
- `GameSpaceApplication.b()` initializes `FileCacheManager`, `BackgroundManager`, `AppForegroundUtils`, `GSViewHolderUnit`, `GSMemoryUtils`, `ScreenModeManager`, `GamepadStateManager`, `SteamSdkInitializer`, `SdkDemoApp`.
- Room DBs core: `business.db` (BusinessDatabase), `itemInfo.db` (GameItemDB), `message.db` (MessageDB), `personalInfoCollection.db`; Game Space also `BgDao` (Room); SharedPreferences `com.vivo.game_preferences`, `com.vivo.game.default_data`, `com.vivo.game_data_cache`, then migrated to MMKV (`GSSp`).

## 4. Feasibility summary and route comparison

### 4.1 What is feasible standalone
**A (normal signed app):**
- Own launcher icon -> Game Space-style home UI (rebuilt); all local UI states, background customisation, local gallery/moments (with B), local game list via PackageManager `CATEGORY_GAME`/FLAG_GAME, standard game launching, share sheet, own pinned shortcut/widget.
- Original "My games" list only if the Game Center HTTP API `clientRequest/space/getGameList` accepts a re-signed/new-package client; otherwise local fallback needed.

**B (user-granted special access):**
- Runtime permissions: READ_MEDIA_IMAGES/VIDEO (gallery, memory, screenshots), POST_NOTIFICATIONS, RECORD_AUDIO/CAMERA if used, BLUETOOTH_CONNECT/SCAN, READ_PHONE_STATE if we keep original gate (not necessary in rebuild), location if any.
- Usage access (`PACKAGE_USAGE_STATS` appop) for play-time/usage/stats; network stats same appop (may still be limited on Android 11+).
- Overlay (`SYSTEM_ALERT_WINDOW`) where original checks `Settings.canDrawOverlays` (AI key, cast).
- `WRITE_SETTINGS` if we implement any Settings.System writes (not yet identified inside Game Space except reads).
- NFC on-device read/write (normal NFC permission, foreground).

**C (Shizuku/adb):**
- Usage access appop can be granted with `adb shell appops set <pkg> GET_USAGE_STATS allow` if Settings UI is hidden.
- Shizuku could replace `ShellManager`'s CPU/GPU sysfs reads and `am force-stop` style actions (real operations, not fake) if we choose.
- Shizuku could enable/disable a hidden game's launcher component (`pm enable/disable`) if that feature is wanted.
- `WRITE_SECURE_SETTINGS`-like settings changes (`settings put global is_game_space 1`, `secure support_gamecast_mode`) can be done from adb/Shizuku shell, but their effect only matters to vivo system services; we should not pretend this restores GameCube integration.

**D (cannot work standalone on non-rooted, non-platform-signed phone):**
- All GameCube-backed features: flash launch/Link Boost/one-key clear/Game mode boost/right list, per-game GameCube settings, GameCube game review (heart rate/provider/actions), GameCube meta-data integration, any `com.vivo.gamecube.provider` call. (`com.vivo.gamecube.permission.GAME_PROVIDER`, UnionProtocol signatureOrSystem.)
- vivo account/Game Center account-dependent features: Career profile/server data, Growth System (秘境), TGP/WZRY match list & records, peripherals server binding, welfare/points/payments, recommendations/store downloads.
- vivo Cast / UPnP system service features: TV/PC cast, large-screen cast mode, TV cursor menu key service, virtual gamepad input injection (`INJECT_EVENTS`), cast status settings.
- vivo AI key/Jovi key system integration, shoulder/pressure gesture system trigger, vivo launcher shortcut/widget add/removal, hidden-launcher-icon management via launcher providers.
- Steam/Wine library, Steam login/achievements, Wine runtime installation & PC game launch (missing proprietary native `libsteamkit_core.so`, `libwinemu.so`, `libxserver.so`, etc. and server components).
- Game Memory AI album/OCR (missing `libvcap_core.so`, `libvcap_opencl.so`, OCR libs), PAG-based animations/playersdk media that rely on missing native `.so` files.
- System writes via signature permissions (`Settings.Global is_game_space`, `Settings.Secure support_gamecast_mode`), GameSir SDK native features (`libGamesir.so`), CPU/GPU monitor via `vivo_daemon.service`.

### 4.2 Route comparison
**Route 1: Extract** (reuse original gs code/resources, strip Game Center code/ads, stub deps, new package + own key)
- Pros: exact original UI/behavior/assets; could keep A/B features without rewriting 1,767 classes + 810 layouts.
- Cons / blockers:
  1. Game Space imports 2,145 shared `com.vivo.game.*` references and 100+ libraries (xiaoji/winemu/webview/tangram/ePay/kxk...). "Core" is itself entangled with Game Center store (`GameApplicationProxy` references GameTabActivity/GameDetailFragment/Tangram; 7,121 files in `com.vivo.game` + 2,281 in `com.kxk.vv` + 950 xiaoji + 290 winemu). Removing store/ads/community is not a clean module cut.
  2. No native libs in APK (`libmmkv.so` etc.); GSSp/MMKV/Steam/OCR/PAG depend on them. Repackaging requires supplying proprietary/unavailable libs and fixing `System.loadLibrary` failures; smali editing at this scale is unfeasible and jadx output (378 decompile errors) is not recompilable.
  3. Renaming package (required: new package name + own key) breaks thousands of hardcoded `"com.vivo.game"` checks, authorities, process names, ARouter/VRouter maps, shared prefs, permission names, vivo settings metadata.
  4. Even if repacked, signature-protected permissions/providers remain denied to own-key app; D features stay broken; several A/B features silently fail because original code paths expect Game Center's core/prefs initialized.
  5. Stripping ads/tracking from 7 dex (33,914 classes) without breaking code is a huge manual smali job; keeping all classes violates your "remove ads/tracking" rule.
- Verdict: **not recommended** (high risk, cannot honestly deliver "all features", likely crash-laden, massive effort).

**Route 2: Rebuild** (clean Kotlin app, new package + own key, reproduce working Game Space behavior feature by feature)
- Pros: full control; no store/ads/tracking; no reliance on Game Center; feasible A/B features can be solid and actually tested; can reuse selected Game Space resources/layout ideas for personal use; Shizuku optional for C items; clear scope.
- Cons: cannot reproduce D features (no platform signature/GameCube/vivo account/native Wine/Steam/UPnP/OCR); "My Games" original server catalog may be replaced with local game detection; UI needs reimplementation (we can port key look & feel).
- Verdict: **recommended**, with an explicit feature scope:
  - Phase A: home with My Games (installed games, launch, usage stats, background settings), Usage tab, local Career stats (playtime/top games without vivo account), Settings/permissions onboarding, own launcher icon & shortcut.
  - Phase B: local gallery/moments (media permissions), NFC badge read/write (local), gamepad status/Bluetooth, share screenshots, exit guide, app widget/shortcut.
  - Phase C (optional): Shizuku-backed helpers for usage-appops/sysfs/force-stop/hidden-component where you approve.
  - Explicitly not claimed: GameCube boost/flash launch, GameCube settings/review, vivo account Career/Growth, TGP/WZRY, vivo Cast/virtual gamepad, Steam/Wine, Game Memory AI, vivo Jovi key/hardware gesture triggers, store Recommend tab (out of your scope).
- If you want a different trade-off, extraction can still be attempted as a spike, but I expect it to fail on native libs/signature permissions and am not recommending it.

## 5. Blockers / unknowns to resolve with the phone
1. Phone not connected: cannot read Android/OriginOS version, confirm package state (`pm path com.vivo.game`, `cmd package dump com.vivo.game`), split APKs, whether `libmmkv.so` etc. exist in ROM/system or installed lib dir.
2. Whether the installed Game Center is privileged (it should be) and whether `com.vivo.gamecube`/`com.vivo.upnpserver` enforce signature permissions when called from a user-signed app (static evidence says yes for GameCube/Union provider; cast bind needs test).
3. Whether vivo HTTP APIs accept a new package/re-signed client (`getGameList`, images, config). If not, My Games fallback will be local-only.
4. Exact normal Game Space entry on your ROM (launcher icon shortcut vs GameCube gesture) can be observed once adb works.
5. No Shizuku app/server detected yet; if you choose it later, need Shizuku installed and authorised over wireless debugging (no root).
6. Native `.so` availability for any extraction attempt.
7. 378 jadx decompile errors in some obfuscated classes (e.g., `GSMomentViewModel$getVideoList$1`, `GestureSplashActivity.onCreate`) — mostly network/UI glue; not blocking current conclusions.

## 6. What I need from you before building
- Connect the phone via USB debugging (steps in §0) or pair wireless debugging; then I will read Android/OriginOS version and confirm package/split/native-lib facts.
- Approve the route: **Rebuild** (recommended) or **Extract** (spike attempt).
- Confirm scope for rebuild: drop Recommend/store tabs and all vivo-account/GameCube/Cast/Steam/Wine features as listed (honest "unavailable" state), or tell me if you want any C-level Shizuku alternatives included.
- Confirm brand-new package name and that I should generate a personal signing key (keystore kept locally, not shared).
- Reminder for Phase 6: I will ask before `adb shell pm disable-user --user 0 com.vivo.game` (restore: `adb shell pm enable com.vivo.game`); never uninstall/delete.

## 7. Analysis artifacts in workspace
- `analysis/apktool/AndroidManifest.xml` (decoded manifest), `analysis/AndroidManifest.xmltree.txt` (aapt2 tree)
- `analysis/gs_components.txt`, `analysis/components.json` (all manifest components)
- `analysis/deps_report_u.txt`, `analysis/core_deps_out.txt`, `analysis/api_usage_report.txt`, `analysis/perm_checks.txt`, `analysis/urls_gs.txt`, `analysis/loadlibrary_hits.txt`, `analysis/gs_component_classes.txt`
- `analysis/jadx/sources/` full decompiled Java (33,914 files; use as evidence index)
- scripts: `analysis/*.py` (apk_info, inventory, deps, api_usage, perm_checks, core_deps, findref, g)
