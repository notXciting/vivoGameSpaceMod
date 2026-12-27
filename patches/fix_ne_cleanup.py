p = r"C:\Coding\Game Center\extraction\decoded\smali_classes2\com\vivo\libnetwork\NetWorkEngine.smali"
lines = open(p, encoding="utf-8", errors="ignore").read().splitlines()
out = []
i = 0
removed = 0
while i < len(lines):
    l = lines[i]
    if l.strip() == "move-object/from16 v0, p3" and i + 1 < len(lines) and lines[i + 1].strip() == "":
        # scan forward to :gs_lib_orig and the following .line 1
        j = i
        found = False
        while j < min(len(lines), i + 40):
            if lines[j].strip() == ":gs_lib_orig":
                found = True
                break
            j += 1
        if found:
            removed += 1
            i = j + 1
            continue
    out.append(l)
    i += 1
print("removed blocks:", removed, "lines", len(lines), "->", len(out))
if removed == 1:
    open(p, "w", encoding="utf-8").write("\n".join(out) + "\n")
    print("cleaned")
