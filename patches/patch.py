import re, io
p = r"C:\Coding\Game Center\extraction\decoded\AndroidManifest.xml"
txt = open(p, encoding="utf-8").read()

# 1) package id
old = 'package="com.vivo.game" platformBuildVersionCode="36"'
assert txt.count(old) == 1, txt.count(old)
txt = txt.replace(old, 'package="com.gamespace.standalone" platformBuildVersionCode="36"')

# 2) application icon + label
old = 'android:icon="@drawable/game_app_icon" android:label="@string/game_apk_name" android:name="com.vivo.game.cover.GameCoverApplication"'
assert txt.count(old) == 1
txt = txt.replace(old, 'android:icon="@drawable/game_space_icon" android:label="Game Space" android:name="com.vivo.game.cover.GameCoverApplication"')

# 3) LogoActivity: remove its launcher intent-filter (MAIN + LAUNCHER + DEEP_SHORTCUT) so Game Center logo is not the entry
m = re.search(r'(<activity[^>]*android:name="com\.vivo\.game\.ui\.LogoActivity"[^>]*>)(.*?)(</activity>)', txt, re.S)
assert m, "LogoActivity block not found"
block = m.group(2)
assert 'android.intent.category.LAUNCHER' in block
newblock = re.sub(r'\s*<intent-filter>.*?</intent-filter>', '', block, count=1, flags=re.S)
# also drop the shortcuts meta-data that references Game Center launcher
newblock = re.sub(r'\s*<meta-data android:name="android\.app\.shortcuts"[^/]*/>', '', newblock)
txt = txt[:m.start()] + m.group(1) + newblock + m.group(3) + txt[m.end():]

# 4) GameSpaceSplashActivity: make it the launcher entry
m = re.search(r'(<activity[^>]*android:name="com\.vivo\.gamespace\.ui\.splash\.GameSpaceSplashActivity"[^>]*>)(.*?)(</activity>)', txt, re.S)
assert m, "splash block not found"
block = m.group(2)
assert 'android.intent.action.MAIN' in block
if 'android.intent.category.LAUNCHER' not in block:
    block = block.replace('<action android:name="android.intent.action.MAIN"/>',
                          '<action android:name="android.intent.action.MAIN"/>\n                <category android:name="android.intent.category.LAUNCHER"/>')
head = m.group(1)
head = re.sub(r'android:label="[^"]*"', 'android:label="Game Space"', head)
txt = txt[:m.start()] + head + block + m.group(3) + txt[m.end():]

open(p, "w", encoding="utf-8").write(txt)
print("manifest patched")

# 5) smali: bypass privacy + permission in GameSpaceSplashActivity.J1()
sp = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\splash\GameSpaceSplashActivity.smali"
s = open(sp, encoding="utf-8").read()
sig = ".method public final J1()V\n    .locals 6\n"
i = s.find(sig)
assert i >= 0, "J1 signature not found"
after = i + len(sig)
# ensure we do not double patch
if "goto :cond_6" not in s[after:after+80]:
    s = s[:after] + "\n    goto :cond_6\n" + s[after:]
open(sp, "w", encoding="utf-8").write(s)
print("smali patched: J1 jumps straight to launch-host block (:cond_6)")
