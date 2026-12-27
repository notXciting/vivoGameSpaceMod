import os, sys, glob

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) hide the top-right Game Center button permanently ----------
p = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\homepage\GSHomepageShortcutNewLayout.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
needle = """:cond_6
    iget-object v3, v0, Lcom/vivo/gamespace/ui/main/homepage/GSHomepageShortcutNewLayout;->n:Landroid/widget/LinearLayout;

    if-eqz v3, :cond_7

    invoke-virtual {v3, v1}, Landroid/view/View;->setVisibility(I)V"""
repl = """:cond_6
    iget-object v3, v0, Lcom/vivo/gamespace/ui/main/homepage/GSHomepageShortcutNewLayout;->n:Landroid/widget/LinearLayout;

    if-eqz v3, :cond_7

    const/16 v6, 0x8

    invoke-virtual {v3, v6}, Landroid/view/View;->setVisibility(I)V"""
if needle in s:
    s = s.replace(needle, repl)
    open(p, "w", encoding="utf-8").write(s)
    print("GC button: patched cond_6 to visibility 8")
elif "const/16 v6, 0x8\n\n    invoke-virtual {v3, v6}, Landroid/view/View;->setVisibility(I)V" in s:
    print("GC button: already patched")
else:
    print("GC button: PATTERN NOT FOUND")

# ---------- 2) library: drop Pre-registered and Played-before items ----------
p2 = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\gamefolder\PhoneGameFolderFragment.smali")
t = open(p2, encoding="utf-8", errors="ignore").read()
addline = "invoke-virtual {v2, v3}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z"
count = t.count(addline)
print("ArrayList.add occurrences before patch:", count)
if count == 3:
    # keep first (Playing), comment the other two
    first = t.find(addline)
    rest = t[first + len(addline):]
    rest = rest.replace(addline, "# removed: " + addline)
    t = t[:first + len(addline)] + rest
    open(p2, "w", encoding="utf-8").write(t)
    print("library: removed 2 tab items (Pre-registered, Played before)")
else:
    print("library: skipped (count != 3)")

# translate the 小游戏 TypeItem literal
esc_small = '"\\u5c0f\\u6e38\\u620f"'
if esc_small in t:
    t = t.replace(esc_small, '"Mini games"')
    open(p2, "w", encoding="utf-8").write(t)
    print("library: translated 小游戏 literal")

# ---------- 3) layout: hide the small-games tab ----------
for lp in glob.glob(os.path.join(base, "res", "layout*", "fragment_phone_game_folder.xml")):
    u = open(lp, encoding="utf-8", errors="ignore").read()
    changed = False
    if 'android:id="@id/tab_small_game"' in u and 'android:id="@id/tab_small_game" android:visibility="gone"' not in u:
        u = u.replace('android:id="@id/tab_small_game"', 'android:id="@id/tab_small_game" android:visibility="gone"')
        changed = True
    if changed:
        open(lp, "w", encoding="utf-8").write(u)
        print("layout: hid small-games tab in", os.path.relpath(lp, base))
    else:
        print("layout: small-games tab already hidden/none:", os.path.relpath(lp, base))

# ---------- 4) wire the Launch-settings gesture switch to our overlay service ----------
p4 = os.path.join(base, r"smali_classes6\com\vivo\gamespace\ui\main\home\view\spacesetting\StartupView$initGestureData$1.smali")
g = open(p4, encoding="utf-8", errors="ignore").read()
if "com/gamespace/helper/TwoThumbBridge" in g:
    print("gesture switch: already wired")
else:
    anchor = """.method public final a(Z)V
    .locals 2
"""
    insert = """.method public final a(Z)V
    .locals 2

    iget-object v0, p0, Lcom/vivo/gamespace/ui/main/home/view/spacesetting/StartupView$initGestureData$1;->a:Lcom/vivo/gamespace/ui/main/home/view/spacesetting/StartupView;

    invoke-virtual {v0}, Landroid/view/View;->getContext()Landroid/content/Context;

    move-result-object v0

    invoke-static {v0, p1}, Lcom/gamespace/helper/TwoThumbBridge;->set(Landroid/content/Context;Z)V
"""
    if anchor in g:
        g = g.replace(anchor, insert, 1)
        open(p4, "w", encoding="utf-8").write(g)
        print("gesture switch: wired to TwoThumbBridge")
    else:
        print("gesture switch: ANCHOR NOT FOUND")
