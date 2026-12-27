import os, glob, sys
base = r"C:\Coding\Game Center\extraction\decoded\res"
for lp in glob.glob(os.path.join(base, "layout*", "gs_usage_comment.xml")):
    s = open(lp, encoding="utf-8", errors="ignore").read()
    if 'android:id="@id/gs_growth"' in s and 'android:id="@id/gs_growth" android:visibility="gone"' not in s:
        s = s.replace('android:id="@id/gs_growth"', 'android:id="@id/gs_growth" android:visibility="gone"')
        open(lp, "w", encoding="utf-8").write(s)
        print("hid realm leaderboard in", os.path.relpath(lp, base))
    else:
        print("no change needed:", os.path.relpath(lp, base))
