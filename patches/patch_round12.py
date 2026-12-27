import re, sys

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) GameTime enum Chinese titles -> English ----------
p = base + r"\smali_classes6\com\vivo\widget\usage\model\GameHourUsageStats$GameTime.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
repl = {
    '"\\u4e0a\\u5348"': '"Morning"',
    '"\\u4e2d\\u5348"': '"Midday"',
    '"\\u4e0b\\u5348"': '"Afternoon"',
    '"\\u665a\\u4e0a"': '"Evening"',
    '"\\u6df1\\u591c"': '"Late night"',
}
n = 0
for a, b in repl.items():
    c = s.count(a)
    if c:
        s = s.replace(a, b)
        n += c
    sys.stdout.buffer.write(("gametime %r -> %s : %d\n" % (a, b, c)).encode("utf-8"))
open(p, "w", encoding="utf-8").write(s)
print("GameTime replacements:", n)

# ---------- 2) GSMomentActivity: drop the Honor of Kings / Game for Peace tab items ----------
p = base + r"\smali_classes6\com\vivo\gamespace\video\GSMomentActivity.smali"
lines = open(p, encoding="utf-8", errors="ignore").read().splitlines()
# find the ArrayList v7 creation followed by the two adds
idx = None
for i, l in enumerate(lines):
    if "new-instance v7, Ljava/util/ArrayList;" in l:
        # check the next 20 lines contain both adds
        window = "\n".join(lines[i:i + 20])
        if "invoke-virtual {v7, p1}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z" in window and \
           "invoke-virtual {v7, v0}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z" in window:
            idx = i
            break
if idx is None:
    print("GSMomentActivity: list build block not found")
else:
    changed = 0
    for j in range(idx, idx + 20):
        t = lines[j]
        if "invoke-virtual {v7, p1}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z" in t or \
           "invoke-virtual {v7, v0}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z" in t:
            lines[j] = "    nop"
            changed += 1
    open(p, "w", encoding="utf-8").write("\n".join(lines) + "\n")
    print("GSMomentActivity tab adds nop'ed:", changed)

# ---------- 3) GSUsageCommentLayout: keep gs_growth (Realm leaderboard) GONE ----------
p = base + r"\smali_classes6\com\vivo\gamespace\ui\main\usage\component\GSUsageCommentLayout.smali"
lines = open(p, encoding="utf-8", errors="ignore").read().splitlines()
done = False
for i, l in enumerate(lines):
    if l.strip().startswith(":goto_d"):
        # look ahead for iget-object ...->Q: ... and then invoke-virtual {v1, v2}, ...setVisibility(I)V
        q_idx = None
        for j in range(i, min(len(lines), i + 12)):
            if "GSUsageCommentLayout;->Q:Lcom/vivo/widget/usage/GSUsageBaseView;" in lines[j]:
                q_idx = j
                break
        if q_idx is not None:
            for k in range(q_idx, min(len(lines), q_idx + 12)):
                if "invoke-virtual {v1, v2}, Landroid/view/View;->setVisibility(I)V" in lines[k]:
                    lines[k] = lines[k].replace("{v1, v2}", "{v1, v3}")
                    done = True
                    print("GSUsageCommentLayout gs_growth visibility -> v3 (8=GONE) at line", k + 1)
                    break
        break
if done:
    open(p, "w", encoding="utf-8").write("\n".join(lines) + "\n")
else:
    print("GSUsageCommentLayout: gs_growth setVisibility(0) pattern NOT found")

# ---------- 4) Settings -> Game Cube tab: add "Modded by Jee" ----------
tv = ('    <TextView android:textSize="12.0sp" android:textColor="#99ffffff" android:gravity="center" '
      'android:id="@+id/gs_modded_by" android:layout_width="wrap_content" android:layout_height="wrap_content" '
      'android:layout_marginBottom="20.0dp" android:text="Modded by Jee" android:includeFontPadding="false" '
      'app:layout_constraintBottom_toBottomOf="parent" app:layout_constraintEnd_toEndOf="parent" '
      'app:layout_constraintStart_toStartOf="parent" />\n')
for sub in [r"\res\layout\gs_home_setting_cube.xml", r"\res\layout-v22\gs_home_setting_cube.xml"]:
    p = base + sub
    s = open(p, encoding="utf-8", errors="ignore").read()
    if "gs_modded_by" in s:
        print("cube layout already has text:", sub)
        continue
    i = s.rfind("</androidx.constraintlayout.widget.ConstraintLayout>")
    if i < 0:
        print("closing tag not found", sub)
        continue
    s = s[:i] + tv + s[i:]
    open(p, "w", encoding="utf-8").write(s)
    print("Modded by Jee added to", sub)
