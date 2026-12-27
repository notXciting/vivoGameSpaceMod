p = r"C:\Coding\Game Center\extraction\decoded\smali_classes2\com\vivo\libnetwork\NetWorkEngine.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
i = s.find("    move-object/from16 v0, p1\n\n    const-string/jumbo v1, \"gameFolder\"")
j = s.find(":gs_lib_orig", i)
print(i, j)
if i > 0 and j > 0:
    k = s.find("\n", j)
    s2 = s[:i] + s[k + 1:]
    open(p, "w", encoding="utf-8").write(s2)
    print("reverted")
else:
    print("not found")
