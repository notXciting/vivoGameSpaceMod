import os, re, sys

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) My Games home layout: Manage apps button top-right below shortcut layout ----------
p1 = os.path.join(base, r"res\layout\gs_my_game_main_new_fragment.xml")
s = open(p1, encoding="utf-8", errors="ignore").read()
if "gs_manage_apps_home_btn" not in s:
    btn = """    <TextView android:id="@+id/gs_manage_apps_home_btn" android:layout_width="wrap_content" android:layout_height="36.0dp" android:layout_marginTop="8.0dp" android:layout_marginEnd="16.0dp" android:paddingStart="14.0dp" android:paddingEnd="14.0dp" android:gravity="center" android:background="@drawable/gs_setting_btn_bg" android:text="Manage apps" android:textColor="#ffffffff" android:textSize="13.0sp" android:textStyle="bold" android:onClick="openManageApps" app:layout_constraintTop_toBottomOf="@id/gs_layout_shortcut_and_helper" app:layout_constraintRight_toRightOf="parent" />
"""
    k = s.rfind("</com.vivo.gamespace.ui.main.biz.mygame.WrapContain>")
    if k < 0:
        # try generic root end: last closing tag
        k = s.rfind("</")
    s = s[:k] + btn + s[k:]
    open(p1, "w", encoding="utf-8").write(s)
    print("patched home layout")
else:
    print("home layout already patched")

# ---------- 2) library activity layout ----------
p2 = os.path.join(base, r"res\layout\gs_activity_my_game.xml")
t = open(p2, encoding="utf-8", errors="ignore").read()
if "gs_manage_apps_lib_btn" not in t:
    btn2 = """        <TextView android:id="@+id/gs_manage_apps_lib_btn" android:layout_width="wrap_content" android:layout_height="36.0dp" android:layout_marginEnd="16.0dp" android:paddingStart="14.0dp" android:paddingEnd="14.0dp" android:gravity="center" android:background="@drawable/gs_setting_btn_bg" android:text="Manage apps" android:textColor="#ffffffff" android:textSize="13.0sp" android:textStyle="bold" android:onClick="openManageApps" app:layout_constraintTop_toTopOf="@id/back_icon" app:layout_constraintBottom_toBottomOf="@id/back_icon" app:layout_constraintEnd_toStartOf="@id/fl_account_info_container" />
"""
    # insert before the closing of fl_top: find '<FrameLayout android:id="@id/fl_account_info_container"' then insert btn2 just before it
    marker = '<FrameLayout android:id="@id/fl_account_info_container"'
    idx = t.find(marker)
    assert idx > 0, "fl_account_info_container not found"
    t = t[:idx] + btn2 + t[idx:]
    open(p2, "w", encoding="utf-8").write(t)
    print("patched library layout")
else:
    print("library layout already patched")

# ---------- 3) GSMyGameActivity: add openManageApps method ----------
targets = []
for d, _, fs in os.walk(base):
    for f in fs:
        if f == "GSMyGameActivity.smali":
            targets.append(os.path.join(d, f))
print("GSMyGameActivity smalis:", targets)
method = """
.method public final openManageApps(Landroid/view/View;)V
    .locals 3

    new-instance v0, Landroid/content/Intent;

    invoke-direct {v0}, Landroid/content/Intent;-><init>()V

    const-string v1, "com.gamespace.standalone.OPEN_MANAGE_APPS"

    invoke-virtual {v0, v1}, Landroid/content/Intent;->setAction(Ljava/lang/String;)Landroid/content/Intent;

    invoke-virtual {p0}, Landroid/content/Context;->getPackageName()Ljava/lang/String;

    move-result-object v1

    invoke-virtual {v0, v1}, Landroid/content/Intent;->setPackage(Ljava/lang/String;)Landroid/content/Intent;

    const/high16 v1, 0x10000000

    invoke-virtual {v0, v1}, Landroid/content/Intent;->addFlags(I)Landroid/content/Intent;

    invoke-virtual {p0, v0}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V

    return-void
.end method
"""
for tp in targets:
    h = open(tp, encoding="utf-8", errors="ignore").read()
    if "openManageApps" in h:
        print("already has openManageApps:", tp)
        continue
    if not h.endswith("\n"):
        h += "\n"
    h += method
    open(tp, "w", encoding="utf-8").write(h)
    print("added openManageApps to", tp)
