p = r"C:\Coding\Game Center\extraction\decoded\smali_classes5\com\vivo\game\core\pm\LaunchAppHelper.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
bad = "    .locals 2\n\n    return-object v0\n\n:gs_clone_continue\n\n    .line 1"
good = "    .locals 2\n\n    .line 1"
if bad in s:
    s = s.replace(bad, good, 1)
    open(p, "w", encoding="utf-8").write(s)
    print("cleaned")
else:
    i = s.find(".method public static b(")
    print("pattern not found; region:")
    print(repr(s[i:i + 260]))
print("gs_clone_continue left:", s.count("gs_clone_continue"), "CloneLaunch left:", s.count("CloneLaunch"))
