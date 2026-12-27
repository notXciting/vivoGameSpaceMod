import os, sys
base = r"C:\Coding\Game Center\extraction\decoded"

pairs = [
    ("smali_classes6\\com\\vivo\\gamespace\\ui\\main\\gamefolder\\PhoneGameFolderFragment.smali", [
        ('const-string/jumbo v9, "\\u5728\\u73a9"', 'const-string/jumbo v9, "Playing"'),
        ('const-string/jumbo v6, "\\u6ca1\\u6709\\u9884\\u7ea6\\u6e38\\u620f\\uff0c\\u53bb\\u6e38\\u620f\\u4e2d\\u5fc3\\u770b\\u770b\\u65b0\\u6e38\\u5427\\uff5e"',
         'const-string/jumbo v6, "No pre-registered games"'),
        ('const-string/jumbo v9, "\\u9884\\u7ea6"', 'const-string/jumbo v9, "Pre-registered"'),
        ('const-string/jumbo v6, "\\u7231\\u8fc7"', 'const-string/jumbo v6, "Played before"'),
        ('const-string/jumbo v12, "\\u7a7a\\u7a7a\\u5982\\u4e5f\\uff0c\\u53bb\\u6e38\\u620f\\u4e2d\\u5fc3\\u901b\\u901b\\uff5e"',
         'const-string/jumbo v12, "Nothing here yet"'),
    ]),
    ("smali_classes6\\com\\vivo\\gamespace\\ui\\main\\gamefolder\\GameFolderReportHelper.smali", [
        ('const-string/jumbo p0, "\\u5728\\u73a9"', 'const-string/jumbo p0, "Playing"'),
    ]),
]

for rel, ps in pairs:
    p = os.path.join(base, rel)
    if not os.path.exists(p):
        print("missing", rel)
        continue
    s = open(p, encoding="utf-8", errors="ignore").read()
    n = 0
    for a, b in ps:
        c = s.count(a)
        if c:
            s = s.replace(a, b)
            n += c
    open(p, "w", encoding="utf-8").write(s)
    print(os.path.basename(rel), "replaced", n)

# layouts: 小游戏 -> Mini games  (only the folder fragment tab)
import glob
for p in glob.glob(os.path.join(base, "res", "layout*", "fragment_phone_game_folder.xml")):
    s = open(p, encoding="utf-8", errors="ignore").read()
    if 'android:text="小游戏"' in s:
        s = s.replace('android:text="小游戏"', 'android:text="Mini games"')
        open(p, "w", encoding="utf-8").write(s)
        print("layout tab translated:", os.path.relpath(p, base))
