p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\video\memory\MemoryOpenDialog.smali"
s = open(p, encoding="utf-8").read()
old = 'const-string/jumbo v0, "\\u77e5\\u9053\\u4e86"'
new = 'const-string/jumbo v0, "Got it"'
n = s.count(old)
print("found", n)
if n == 1:
    s = s.replace(old, new)
    open(p, "w", encoding="utf-8").write(s)
    print("patched")
