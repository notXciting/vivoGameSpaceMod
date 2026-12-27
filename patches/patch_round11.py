import io, sys

p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\widget\phonestatus\PhoneStatusNewLayout.smali"
lines = open(p, encoding="utf-8", errors="ignore").read().splitlines()
hdr = ".method public final c(Lcom/vivo/gamespace/ui/main/biz/other/PhoneStatusModel;Z)V"
idx = -1
for i, l in enumerate(lines):
    if l.startswith(hdr):
        idx = i
        break
if idx < 0:
    print("c() not found"); sys.exit(1)
# skip to the first ".end param" after idx
j = idx
while j < len(lines) and not lines[j].strip().startswith(".end param"):
    j += 1
if j >= len(lines):
    print(".end param not found"); sys.exit(1)
# check not already patched
window = "\n".join(lines[idx:j + 10])
if "StatusBridge" in window:
    print("already patched")
    sys.exit(0)
hook = ["", "    invoke-static {p1}, Lcom/gamespace/helper/StatusBridge;->apply(Ljava/lang/Object;)V"]
lines[j + 1:j + 1] = hook
open(p, "w", encoding="utf-8").write("\n".join(lines) + "\n")
print("patched PhoneStatusNewLayout.c at line", j + 2)
