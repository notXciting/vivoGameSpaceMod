import os, sys
base = r"C:\Coding\Game Center\extraction\decoded"

edits = [
    (r"smali_classes6\com\vivo\gamespace\ui\main\home\view\HomeGameDefaultView.smali", [
        ('const-string v6, "0\\u5206\\u949f"', 'const-string v6, "0 min"'),
        ('const-string/jumbo v6, "\\u5206\\u949f"', 'const-string/jumbo v6, "min"'),
        ('const-string/jumbo v3, "\\u5c0f\\u65f6"', 'const-string/jumbo v3, "h"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\ui\main\biz\mygame\l.smali", [
        ('const-string/jumbo v3, "\\u5c0f\\u65f6"', 'const-string/jumbo v3, "h"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\ui\main\gamefolder\MyGameHelerKt.smali", [
        ('const-string/jumbo v7, "\\u5c0f\\u65f6"', 'const-string/jumbo v7, "h"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\ui\main\usage\component\GSUsageGameTab.smali", [
        ('const-string/jumbo v6, "\\u5c0f\\u65f6"', 'const-string/jumbo v6, "h"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\ui\widget\a.smali", [
        ('const-string/jumbo v4, "\\u5c0f\\u65f6"', 'const-string/jumbo v4, "h"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\ui\main\gamecareer\UserInfoView.smali", [
        ('const-string/jumbo v1, "\\u5929"', 'const-string/jumbo v1, "d"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\function\gamereview\view\HeartRateChartView.smali", [
        ('const-string/jumbo v2, "\\u5206\\u949f"', 'const-string/jumbo v2, "min"'),
        ('const-string/jumbo v1, "\\u5206\\u949f"', 'const-string/jumbo v1, "min"'),
    ]),
    (r"smali_classes6\com\vivo\gamespace\ui\gamepad\gamesir\FunctionSettingFragment.smali", [
        ('const-string p3, "5\\u5206\\u949f"', 'const-string p3, "5 min"'),
        ('const-string p3, "10\\u5206\\u949f"', 'const-string p3, "10 min"'),
        ('const-string p3, "15\\u5206\\u949f"', 'const-string p3, "15 min"'),
        ('const-string p3, "20\\u5206\\u949f"', 'const-string p3, "20 min"'),
    ]),
]

for rel, pairs in edits:
    p = os.path.join(base, rel)
    if not os.path.exists(p):
        print("missing", rel)
        continue
    s = open(p, encoding="utf-8", errors="ignore").read()
    n = 0
    for a, b in pairs:
        c = s.count(a)
        if c:
            s = s.replace(a, b)
            n += c
    if n:
        open(p, "w", encoding="utf-8").write(s)
    print(os.path.basename(rel), "replaced", n)
