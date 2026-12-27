import re, os, sys

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) ManageAppsActivity theme -> fullscreen ----------
mp = os.path.join(base, "AndroidManifest.xml")
s = open(mp, encoding="utf-8", errors="ignore").read()
old_theme = 'android:name="com.gamespace.helper.ManageAppsActivity" android:exported="false" android:screenOrientation="sensorLandscape" android:theme="@android:style/Theme.Material.NoActionBar"'
new_theme = 'android:name="com.gamespace.helper.ManageAppsActivity" android:exported="false" android:screenOrientation="sensorLandscape" android:theme="@android:style/Theme.Material.NoActionBar.Fullscreen"'
if old_theme in s:
    s = s.replace(old_theme, new_theme)
    print("manifest: ManageAppsActivity theme -> Fullscreen")
elif new_theme in s:
    print("manifest: theme already Fullscreen")
else:
    print("manifest: ManageAppsActivity theme pattern not found")

# ---------- 2) Shizuku provider + permission ----------
if "ShizukuProvider" not in s:
    decl = ('\n        <provider android:name="rikka.shizuku.ShizukuProvider" android:authorities="com.gamespace.standalone.ShizukuProvider" android:enabled="true" android:exported="true" android:multiprocess="false" android:permission="android.permission.INTERACT_ACROSS_USERS_FULL" />')
    anchor = "<application"
    i = s.find(anchor)
    j = s.find(">", i) + 1
    s = s[:j] + decl + s[j:]
    print("manifest: ShizukuProvider added")
else:
    print("manifest: ShizukuProvider already present")

if 'moe.shizuku.manager.permission.API_V23' not in s:
    s = s.replace("<application", '<uses-permission android:name="moe.shizuku.manager.permission.API_V23"/>\n\n    <application', 1)
    print("manifest: Shizuku API_V23 permission added")
else:
    print("manifest: Shizuku permission already present")
open(mp, "w", encoding="utf-8").write(s)

# ---------- 3) PackageDisableManager c/f -> HideAppBridge ----------
pdm = os.path.join(base, r"smali\com\vivo\game\core\disable\PackageDisableManager.smali")
t = open(pdm, encoding="utf-8", errors="ignore").read()
lines = t.splitlines()

def replace_method(lines, header, new_body_lines, marker):
    out = []
    i = 0
    done = False
    while i < len(lines):
        if lines[i].startswith(header):
            # find end
            j = i
            while j < len(lines) and lines[j].strip() != ".end method":
                j += 1
            if not done:
                out.extend(new_body_lines)
                out.append(".end method")
                done = True
            i = j + 1
            continue
        out.append(lines[i])
        i += 1
    return out, done

c_body = [
    ".method public static c(Ljava/lang/String;Ljava/lang/String;)Z",
    "    .locals 1",
    "",
    "    invoke-static {p0}, Lcom/gamespace/helper/HideAppBridge;->hide(Ljava/lang/String;)Z",
    "",
    "    move-result v0",
    "",
    "    return v0",
]
f_body = [
    ".method public static f(Ljava/lang/String;Ljava/lang/String;)Z",
    "    .locals 1",
    "",
    "    invoke-static {p0}, Lcom/gamespace/helper/HideAppBridge;->show(Ljava/lang/String;)Z",
    "",
    "    move-result v0",
    "",
    "    return v0",
]
lines, d1 = replace_method(lines, ".method public static c(Ljava/lang/String;Ljava/lang/String;)Z", c_body, "c")
lines, d2 = replace_method(lines, ".method public static f(Ljava/lang/String;Ljava/lang/String;)Z", f_body, "f")
open(pdm, "w", encoding="utf-8").write("\n".join(lines) + "\n")
print("PackageDisableManager: c replaced", d1, "f replaced", d2)

# ---------- 4) Settings shortcut button strings in d.smali ----------
def esc_uni(s):
    out = []
    for ch in s:
        if ord(ch) > 127:
            out.append("\\u%04x" % ord(ch))
        else:
            out.append(ch)
    return "".join(out)

dp = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\home\view\spacesetting\d.smali")
ds = open(dp, encoding="utf-8", errors="ignore").read()
n = 0
for zh, en in [("已添加", "Added"), ("立即添加", "Add now")]:
    a = '"' + esc_uni(zh) + '"'
    c = ds.count(a)
    if c:
        ds = ds.replace(a, '"' + en + '"')
        n += c
open(dp, "w", encoding="utf-8").write(ds)
print("d.smali strings replaced:", n)
