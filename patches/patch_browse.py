p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\gamefolder\PhoneGameFolderFragment.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
old = """    :cond_1
    invoke-virtual {v0, v1}, Landroid/view/View;->setVisibility(I)V"""
new = """    :cond_1
    invoke-virtual {v0, v2}, Landroid/view/View;->setVisibility(I)V"""
print("count", s.count(old))
if s.count(old) == 1:
    s = s.replace(old, new)
    open(p, "w", encoding="utf-8").write(s)
    print("patched jump button visibility -> v2")
else:
    print("no unique match; not patched")

# confirm v2 is 8 in this method
import re
i = s.find(":cond_1\n    invoke-virtual {v0, v2}")
seg = s[max(0, i - 6000):i]
for line in seg.splitlines():
    if "const/16 v2" in line or "const/4 v2" in line:
        print("  ", line.strip())
