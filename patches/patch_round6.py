import re, sys
p = r"C:\Coding\Game Center\extraction\decoded\smali_classes2\com\vivo\libnetwork\NetWorkEngine.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
if "LocalLibrary;->fetch" in s:
    print("already patched")
else:
    anchor = ".method public final b(Ljava/lang/String;Ljava/util/HashMap;Lcom/vivo/libnetwork/GameParser;ILcom/vivo/game/network/EncryptType;JZZZZZLkotlin/coroutines/Continuation;)Ljava/io/Serializable;\n    .locals 21\n"
    i = s.find(anchor)
    j = s.find("    .line 1\n", i)
    assert i > 0 and j > 0
    ins = ("""    const-string/jumbo v0, "gameFolder"

    invoke-virtual {p1, v0}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z

    move-result v0

    if-eqz v0, :gs_lib_orig

    invoke-static {p3, p2}, Lcom/gamespace/helper/LocalLibrary;->fetch(Ljava/lang/Object;Ljava/util/HashMap;)Ljava/io/Serializable;

    move-result-object v0

    return-object v0

    :gs_lib_orig
""")
    s = s[:j] + ins + s[j:]
    open(p, "w", encoding="utf-8").write(s)
    print("NetWorkEngine.b patched for gameFolder")
