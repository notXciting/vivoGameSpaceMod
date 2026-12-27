import os
base = r"C:\Coding\Game Center\extraction\decoded\res"
for d in ("layout", "layout-v22"):
    p = os.path.join(base, d, "gs_homepage_shortcut_new_layout.xml")
    if not os.path.exists(p):
        print("missing", p)
        continue
    s = open(p, encoding="utf-8", errors="ignore").read()
    needle = 'android:id="@id/go_to_game_center"'
    if needle in s and 'android:id="@id/go_to_game_center" android:visibility="gone"' not in s:
        s = s.replace(needle, 'android:id="@id/go_to_game_center" android:visibility="gone"')
        open(p, "w", encoding="utf-8").write(s)
        print("hid Game Center button in", d)
    else:
        print("already hidden or not found:", d)
