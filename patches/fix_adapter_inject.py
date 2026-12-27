import re, sys
p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\home\adapter\GameListAdapter.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
ins = "    invoke-static {p1}, Lcom/gamespace/helper/NavBridge;->filter(Ljava/util/List;)Ljava/util/List;\n\n    move-result-object p1\n\n"
# 1) remove previous wrong insertion if still present
if ins in s:
    s = s.replace(ins, "", 1)
    print("removed old injection")
elif "NavBridge;->filter" in s:
    # different formatting: remove any single line blocks inserted
    s = re.sub(r"\n\s*invoke-static \{p1\}, Lcom/gamespace/helper/NavBridge;->filter\(Ljava/util/List;\)Ljava/util/List;\s*\n\s*\n?\s*move-result-object p1\s*\n", "\n", s, count=1)
    print("removed old injection (regex)")

# 2) find method and its first instruction after the annotation header
i = s.find(".method public final i(Ljava/util/List;ZZ)V")
j = s.find(".locals", i)
k = s.find("\n", j) + 1
lines = s[k:].split("\n")
# skip annotation header lines
idx = 0
depth = 0
for n, line in enumerate(lines):
    t = line.strip()
    if t.startswith(".end param") or t.startswith(".end annotation"):
        depth -= 1
        continue
    if t.startswith(".param") or t.startswith(".annotation"):
        depth += 1
        continue
    if depth > 0 or t == "" or t.startswith("#"):
        continue
    idx = n
    break
head = "\n".join(lines[:idx]) + "\n"
rest = "\n".join(lines[idx:])
new = s[:k] + head + ins + rest
open(p, "w", encoding="utf-8").write(new)
print("injected before first instruction:", lines[idx].strip()[:80])
