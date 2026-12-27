import os, re

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) GameInfoNao: replace network call with local list delivery ----------
p = os.path.join(base, r"smali_classes6\com\vivo\gamespace\nao\GameInfoNao.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
if "LocalGameList;->deliver" not in s:
    m = re.search(r'[ \t]*sget-object v0, Lcom/vivo/gamespace/network/HttpMethod;->POST.*?invoke-static \{v0, v5, v1, v2, v4\}, Lcom/vivo/gamespace/network/loader/GSHttpRequester;->f\([^\n]*\)V\n', s, re.S)
    assert m, "network call block not found"
    repl = '    invoke-static {p2, v2}, Lcom/gamespace/helper/LocalGameList;->deliver(Landroid/content/Context;Ljava/lang/Object;)V\n'
    s = s[:m.start()] + repl + s[m.end():]
    open(p, "w", encoding="utf-8").write(s)
    print("GameInfoNao patched: network -> LocalGameList.deliver")
else:
    print("GameInfoNao already patched")

# ---------- 2) GameSpaceHostActivity: add openManageApps(View) ----------
hosts = []
for d, _, fs in os.walk(base):
    for f in fs:
        if f == "GameSpaceHostActivity.smali":
            hosts.append(os.path.join(d, f))
assert hosts, "host activity smali not found"
hp = hosts[0]
h = open(hp, encoding="utf-8", errors="ignore").read()
if "openManageApps" not in h:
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
    if not h.endswith("\n"):
        h += "\n"
    h += method
    open(hp, "w", encoding="utf-8").write(h)
    print("GameSpaceHostActivity: openManageApps added ->", hp)
else:
    print("openManageApps already present")

# ---------- 3) settings layout row ----------
row = """    <androidx.constraintlayout.widget.ConstraintLayout android:id="@+id/cl_gs_manage_apps" android:background="#382a29" android:layout_width="match_parent" android:layout_height="80.0dp" android:layout_marginTop="8.0dp" android:layout_marginLeft="30.0dp" android:layout_marginRight="30.0dp" android:paddingStart="24.0dp" android:paddingEnd="24.0dp" android:onClick="openManageApps">
        <ImageView android:id="@+id/gs_manage_apps_icon" android:background="@drawable/gs_setting_shortcut" android:layout_width="60.0dp" android:layout_height="60.0dp" app:layout_constraintBottom_toBottomOf="parent" app:layout_constraintStart_toStartOf="parent" app:layout_constraintTop_toTopOf="parent" />
        <LinearLayout android:orientation="vertical" android:layout_width="0.0dp" android:layout_height="wrap_content" android:layout_marginStart="12.0dp" android:layout_marginEnd="12.0dp" app:layout_constraintBottom_toBottomOf="parent" app:layout_constraintEnd_toStartOf="@+id/gs_manage_apps_btn" app:layout_constraintStart_toEndOf="@+id/gs_manage_apps_icon" app:layout_constraintTop_toTopOf="parent">
            <TextView android:textSize="14.0sp" android:textColor="@color/white" android:id="@+id/gs_manage_apps_tv" android:layout_width="wrap_content" android:layout_height="wrap_content" android:text="Apps in Game Space" android:includeFontPadding="false" />
            <TextView android:textSize="11.0sp" android:textColor="@color/gs_color_white_70" android:id="@+id/gs_manage_apps_sub_tv" android:layout_width="wrap_content" android:layout_height="wrap_content" android:layout_marginTop="6.0dp" android:text="Add or remove any app" android:includeFontPadding="false" />
        </LinearLayout>
        <TextView android:textSize="14.0sp" android:textStyle="bold" android:textColor="@color/gs_color_ff_ffffff" android:gravity="center" android:id="@+id/gs_manage_apps_btn" android:background="@drawable/gs_setting_btn_bg" android:layout_width="90.0dp" android:layout_height="29.0dp" android:text="Manage" android:includeFontPadding="false" app:layout_constraintBottom_toBottomOf="parent" app:layout_constraintEnd_toEndOf="parent" app:layout_constraintTop_toTopOf="parent" />
    </androidx.constraintlayout.widget.ConstraintLayout>
"""
for rel in [r"res\layout\gs_home_setting_general.xml", r"res\layout-v22\gs_home_setting_general.xml"]:
    lp = os.path.join(base, rel)
    if not os.path.exists(lp):
        continue
    t = open(lp, encoding="utf-8", errors="ignore").read()
    if "cl_gs_manage_apps" in t:
        print("layout already patched:", rel)
        continue
    k = t.rfind("</LinearLayout>")
    assert k > 0, rel
    t = t[:k] + row + t[k:]
    open(lp, "w", encoding="utf-8").write(t)
    print("layout patched:", rel)

# ---------- 4) manifest: ManageAppsActivity ----------
mp = os.path.join(base, "AndroidManifest.xml")
mm = open(mp, encoding="utf-8", errors="ignore").read()
if "com.gamespace.helper.ManageAppsActivity" not in mm:
    act = """        <activity android:name="com.gamespace.helper.ManageAppsActivity" android:exported="false" android:screenOrientation="sensorLandscape" android:theme="@android:style/Theme.Material.NoActionBar">
            <intent-filter>
                <action android:name="com.gamespace.standalone.OPEN_MANAGE_APPS"/>
                <category android:name="android.intent.category.DEFAULT"/>
            </intent-filter>
        </activity>
    """
    k = mm.rfind("</application>")
    assert k > 0
    mm = mm[:k] + act + mm[k:]
    open(mp, "w", encoding="utf-8").write(mm)
    print("manifest: ManageAppsActivity added")
else:
    print("manifest already patched")
