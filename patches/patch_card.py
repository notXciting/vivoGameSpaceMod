import re
p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\biz\mygame\GSMyGameNewView.smali"
s = open(p, encoding="utf-8").read()
sig = ".method public final a0(Lcom/vivo/gamespace/ui/main/newuser/GSRecommendCardData;)V"
i = s.find(sig)
assert i >= 0
j = s.find(".end method", i)
block = s[i:j+len(".end method")]
if "return-void" in block.split(".locals")[0] + block[-120:]:
    pass
# keep header through .end param, then return-void
mend = block.find(".end param")
header = block[:mend+len(".end param")]
newblock = header + "\n\n    return-void\n.end method"
s = s[:i] + newblock + s[j+len(".end method"):]
open(p, "w", encoding="utf-8").write(s)
print("patched showRecommendCard -> no-op")
print(newblock[:400])
