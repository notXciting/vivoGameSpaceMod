import os, re, sys, glob

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) rail: filter out hardcoded Game Center promo item at the adapter entry ----------
p = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\home\adapter\GameListAdapter.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
if "NavBridge;->filter" in s:
    print("adapter: already filtered")
else:
    m = re.search(r"\.method public final i\(Ljava/util/List;ZZ\)V\n((?:    \.[^\n]*\n|\n)*?)(    \.locals \d+)", s)
    if not m:
        # fallback: find method header and .locals line
        idx = s.find(".method public final i(Ljava/util/List;ZZ)V")
        print("adapter: method found at", idx)
        seg = s[idx:idx + 400]
        print(seg[:300])
    else:
        head = m.group(0)
        ins = "    invoke-static {p1}, Lcom/gamespace/helper/NavBridge;->filter(Ljava/util/List;)Ljava/util/List;\n\n    move-result-object p1\n\n"
        # insert right after the .locals line
        loc_end = m.end()
        new_s = s[:loc_end] + "\n\n" + ins + s[loc_end:]
        open(p, "w", encoding="utf-8").write(new_s)
        print("adapter: filter injected into i(List,ZZ)")

# ---------- 2) career tab -> local usage chart ----------
p2 = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\biz\mygame\q.smali")
q = open(p2, encoding="utf-8", errors="ignore").read()
anchor = """    :gs_cont
    .line 1"""
if "openUsage" in q:
    print("q: career already wired")
elif anchor in q:
    rep = """    :gs_cont
    iget v5, p0, Lcom/vivo/gamespace/ui/main/biz/mygame/q;->l:I

    const/4 v6, 0x1

    if-ne v5, v6, :gs_cont2

    invoke-static {p1}, Lcom/gamespace/helper/NavBridge;->openUsage(Landroid/view/View;)V

    return-void

    :gs_cont2
    .line 1"""
    q = q.replace(anchor, rep, 1)
    open(p2, "w", encoding="utf-8").write(q)
    print("q: career tab -> openUsage")
else:
    print("q: anchor not found - dumping head")
    print(q[q.find(".method public final onClick"):][:400])

# ---------- 3) planet (growth) icon: hide container in layouts ----------
for lp in glob.glob(os.path.join(base, "res", "layout*", "gs_homepage_shortcut_new_layout.xml")):
    t = open(lp, encoding="utf-8", errors="ignore").read()
    if 'android:id="@id/fl_growth_container"' in t and 'android:id="@id/fl_growth_container" android:visibility="gone"' not in t:
        t = t.replace('android:id="@id/fl_growth_container"', 'android:id="@id/fl_growth_container" android:visibility="gone"')
        open(lp, "w", encoding="utf-8").write(t)
        print("layout: hid growth container in", os.path.relpath(lp, base))

# and force the growth ImageView hidden in smali wherever it sets visibility
p3 = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\homepage\GSHomepageShortcutNewLayout.smali")
g = open(p3, encoding="utf-8", errors="ignore").read()
pat = re.compile(r"(iget-object (v\d+), (v\d+|p0), Lcom/vivo/gamespace/ui/main/homepage/GSHomepageShortcutNewLayout;->l:Landroid/widget/ImageView;\n\n(?:\s*\.line \d+\n\n)?\s*if-eqz \2, :cond_\w+\n\n)    invoke-virtual \{\2, (v\d+)\}, Landroid/widget/ImageView;->setVisibility\(I\)V")
cnt = 0
def repl(m):
    global cnt
    cnt += 1
    reg = m.group(2)
    return m.group(1) + "    const/16 %s, 0x8\n\n    invoke-virtual {%s, %s}, Landroid/widget/ImageView;->setVisibility(I)V" % ("v8" if reg != "v8" else "v9", reg, "v8" if reg != "v8" else "v9")
g2 = pat.sub(repl, g)
if cnt:
    open(p3, "w", encoding="utf-8").write(g2)
print("smali: growth icon visibility forced hidden at", cnt, "site(s)")

# ---------- 4) manifest: declare UsageChartActivity ----------
mp = os.path.join(base, "AndroidManifest.xml")
mf = open(mp, encoding="utf-8", errors="ignore").read()
if "UsageChartActivity" not in mf:
    anchor = '<activity android:name="com.gamespace.helper.ManageAppsActivity"'
    i = mf.find(anchor)
    if i > 0:
        j = mf.find("/>", i) + 2
        decl = '\n        <activity android:exported="false" android:name="com.gamespace.helper.UsageChartActivity" />'
        mf = mf[:j] + decl + mf[j:]
        open(mp, "w", encoding="utf-8").write(mf)
        print("manifest: UsageChartActivity added")
    else:
        print("manifest: ManageAppsActivity anchor not found")
else:
    print("manifest: UsageChartActivity already present")
