import os
base = r"C:\Coding\Game Center\extraction\decoded"

# 1) remove added method from GSMyGameActivity.smali
p = os.path.join(base, r"smali_classes2\com\vivo\gamespace\ui\main\gamefolder\GSMyGameActivity.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
i = s.find("\n.method public final openManageApps(Landroid/view/View;)V")
if i >= 0:
    j = s.find(".end method", i)
    j += len(".end method")
    # also strip trailing newline after
    k = j
    while k < len(s) and s[k] in "\r\n":
        k += 1
    s2 = s[:i] + "\n" + s[k:]
    open(p, "w", encoding="utf-8").write(s2)
    print("removed openManageApps from library activity, removed chars:", len(s) - len(s2))
else:
    print("openManageApps not found in GSMyGameActivity")

# 2) remove library button from layout
lp = os.path.join(base, r"res\layout\gs_activity_my_game.xml")
t = open(lp, encoding="utf-8", errors="ignore").read()
k = t.find('        <TextView android:id="@+id/gs_manage_apps_lib_btn"')
if k >= 0:
    e = t.find("/>", k)
    e += 2
    t2 = t[:k] + t[e:]
    open(lp, "w", encoding="utf-8").write(t2)
    print("removed library button")
else:
    print("library button not found")
