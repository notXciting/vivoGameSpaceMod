import os, sys, glob

base = r"C:\Coding\Game Center\extraction\decoded"

# ---- 1) Recommendations tab click -> open Game Memories (GSMomentActivity) ----
p = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\biz\mygame\q.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
if "NavBridge;->openMoments" in s:
    print("q.smali already patched")
else:
    anchor = """.method public final onClick(Landroid/view/View;)V
    .locals 7

    .line 1"""
    ins = """.method public final onClick(Landroid/view/View;)V
    .locals 7

    iget v5, p0, Lcom/vivo/gamespace/ui/main/biz/mygame/q;->l:I

    if-eqz v5, :gs_cont

    invoke-static {p1}, Lcom/gamespace/helper/NavBridge;->openMoments(Landroid/view/View;)V

    return-void

    :gs_cont
    .line 1"""
    if anchor in s:
        s = s.replace(anchor, ins, 1)
        open(p, "w", encoding="utf-8").write(s)
        print("q.smali: tab-recommend click now opens Game Memories")
    else:
        print("q.smali: ANCHOR NOT FOUND")

# ---- 2) rename the tab label ----
for lp in glob.glob(os.path.join(base, "res", "layout*", "gs_my_game_fragment_tab_new.xml")):
    t = open(lp, encoding="utf-8", errors="ignore").read()
    if 'android:text="Recommendations"' in t:
        t = t.replace('android:text="Recommendations"', 'android:text="Highlights"')
        open(lp, "w", encoding="utf-8").write(t)
        print("renamed tab label in", os.path.relpath(lp, base))
    elif 'android:text="Highlights"' in t:
        print("already renamed:", os.path.relpath(lp, base))
    else:
        print("no Recommendations text in", os.path.relpath(lp, base))
