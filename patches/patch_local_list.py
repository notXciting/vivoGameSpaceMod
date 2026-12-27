import re
p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\nao\GameInfoNao.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
i = s.find(".method public final a(Ljava/util/ArrayList;Landroid/content/Context;")
j = s.find(".end method", i)
m = s[i:j]
# inspect where v2 is touched
for k, line in enumerate(m.splitlines()):
    if re.search(r'\bv2\b', line):
        print(k, line.strip()[:150])
print("----- v4/p2 occurrences near tail -----")
lines = m.splitlines()
for line in lines[-60:]:
    if ("v2" in line) or ("v4" in line) or ("p2" in line):
        print("  ", line.strip()[:150])
