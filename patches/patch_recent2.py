import os, sys
base = r"C:\Coding\Game Center\extraction\decoded"
files = [
    r"smali_classes6\b8\d.smali",
    r"smali_classes6\com\vivo\gamespace\ui\main\home\adapter\GameListAdapter.smali",
    r"smali_classes6\com\vivo\gamespace\ui\main\home\adapter\GameListLargeScreenAdapter.smali",
]
esc = '"\\u6700\\u8fd1\\u4e0b\\u8f7d"'
for rel in files:
    p = os.path.join(base, rel)
    s = open(p, encoding="utf-8", errors="ignore").read()
    n = s.count(esc)
    if n:
        s = s.replace(esc, '"Recently added"')
        open(p, "w", encoding="utf-8").write(s)
    sys.stdout.buffer.write(("%s: %d\n" % (os.path.basename(rel), n)).encode("utf-8"))
