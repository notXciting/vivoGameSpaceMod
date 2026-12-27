p = r"C:\Coding\Game Center\extraction\decoded\res\layout\gs_my_game_main_new_fragment.xml"
s = open(p, encoding="utf-8", errors="ignore").read()
k = s.find('<TextView android:id="@+id/gs_manage_apps_home_btn"')
if k >= 0:
    e = s.find("/>", k) + 2
    # also eat trailing newline
    while e < len(s) and s[e] in "\r\n ":
        e += 1
    s2 = s[:k] + s[e:]
    open(p, "w", encoding="utf-8").write(s2)
    print("home button removed")
else:
    print("home button not found (already removed)")
