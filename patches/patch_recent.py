import os, sys
base = r"C:\Coding\Game Center\extraction\decoded"
files = [
    r"smali_classes6\b8\d.smali",
    r"smali_classes6\com\vivo\gamespace\ui\main\home\adapter\GameListAdapter.smali",
    r"smali_classes6\com\vivo\gamespace\ui\main\home\adapter\GameListLargeScreenAdapter.smali",
]
for rel in files:
    p = os.path.join(base, rel)
    s = open(p, encoding="utf-8", errors="ignore").read()
    n = s.count("最近下载")
    if n:
        s = s.replace('"最近下载"', '"Recently added"').replace("最近下载", "Recently added")
        open(p, "w", encoding="utf-8").write(s)
    sys.stdout.buffer.write(("%s: %d\n" % (os.path.basename(rel), n)).encode("utf-8"))
