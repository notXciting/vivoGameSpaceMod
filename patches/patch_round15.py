import os

base = r"C:\Coding\Game Center\extraction\decoded\res"
old_color = 'android:textColor="#FF6FB8FF"'
new_color = 'android:textColor="#FFFF3B30"'
old_text = 'android:text="Needs floating window &amp; autostart permissions, plus background power usage allowed - tap to enable"'
new_text = 'android:text="Needs floating window &amp; autostart permissions - tap to enable"'

for rel in [r"layout\gs_home_setting_startup.xml", r"layout-v22\gs_home_setting_startup.xml"]:
    p = os.path.join(base, rel)
    s = open(p, encoding="utf-8").read()
    c1 = s.count(old_color)
    c2 = s.count(old_text)
    if c1 == 1:
        s = s.replace(old_color, new_color)
    if c2 == 1:
        s = s.replace(old_text, new_text)
    open(p, "w", encoding="utf-8").write(s)
    print(rel, "color", c1, "text", c2)
print("done")
