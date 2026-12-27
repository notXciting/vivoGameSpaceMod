p = r"C:\Coding\Game Center\extraction\decoded\smali_classes2\com\vivo\libnetwork\NetWorkEngine.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
old = """    const-string/jumbo v0, "gameFolder"

    invoke-virtual {p1, v0}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v0

    if-eqz v0, :gs_lib_orig

    invoke-static {p3, p2}, Lcom/gamespace/helper/LocalLibrary;->fetch(Ljava/lang/Object;Ljava/util/HashMap;)Ljava/io/Serializable;

    move-result-object v0

    return-object v0

    :gs_lib_orig
"""
new = """    move-object/from16 v0, p1

    const-string/jumbo v1, "gameFolder"

    invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v0

    if-eqz v0, :gs_lib_orig

    move-object/from16 v0, p3

    move-object/from16 v1, p2

    invoke-static {v0, v1}, Lcom/gamespace/helper/LocalLibrary;->fetch(Ljava/lang/Object;Ljava/util/HashMap;)Ljava/io/Serializable;

    move-result-object v0

    return-object v0

    :gs_lib_orig
"""
print("count", s.count(old))
if s.count(old) == 1:
    s = s.replace(old, new)
    open(p, "w", encoding="utf-8").write(s)
    print("patched to low registers")
else:
    print("pattern not found")
