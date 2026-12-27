p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\gamefolder\MyGameHelerKt$initData$1.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
lines = s.splitlines()
out = []
n = 0
for l in lines:
    if "invoke-static/range {v1 .. v12}, Lcom/vivo/libnetwork/NetWorkEngine;->e(" in l:
        out.append("    invoke-static {v4, v3}, Lcom/gamespace/helper/LocalLibrary;->fetch(Ljava/lang/Object;Ljava/util/HashMap;)Ljava/io/Serializable;")
        n += 1
    else:
        out.append(l)
print("replaced", n)
if n == 1:
    open(p, "w", encoding="utf-8").write("\n".join(out) + "\n")
    print("patched initData to LocalLibrary.fetch")
