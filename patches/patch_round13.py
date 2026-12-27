import os
base = r"C:\Coding\Game Center\extraction\decoded\res"

def patch(rel, old, new, expect=1):
    p = os.path.join(base, rel)
    s = open(p, encoding="utf-8").read()
    n = s.count(old)
    if n != expect:
        print("SKIP", rel, "count", n, "expected", expect)
        return
    s = s.replace(old, new)
    open(p, "w", encoding="utf-8").write(s)
    print("OK", rel, old, "->", new)

for d in ["layout", "layout-v22"]:
    patch(d + r"\gs_home_setting_startup.xml", 'android:text="Follow system"', 'android:text="Auto"')
    patch(d + r"\gs_home_setting_cube.xml", 'android:text="Open system settings"', 'android:text="Open"')
print("done")
