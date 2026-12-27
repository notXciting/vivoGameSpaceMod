import re, sys, os
p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\h8\a.smali"
s = open(p, encoding="utf-8", errors="ignore").read()

def esc(s):
    out = []
    for ch in s:
        if ord(ch) > 127:
            out.append("\\u%04x" % ord(ch))
        else:
            out.append(ch)
    return "".join(out)

MAP = [
    ("权限申请", "Permission request"),
    ("已禁止游戏空间“使用情况访问权限”。可在“设置”>“安全与隐私”>“更多安全设置”>“有权查看使用情况的应用”",
     "Usage access for Game Space is blocked. Enable it in Settings > Security & privacy > More security settings > Apps with usage access."),
    ("设置", "Settings"),
    ("取消", "Cancel"),
]
n = 0
for zh, en in MAP:
    a = '"' + esc(zh) + '"'
    c = s.count(a)
    if c:
        s = s.replace(a, '"' + en + '"')
        n += c
open(p, "w", encoding="utf-8").write(s)
print("h8/a literals replaced:", n)

# report remaining Chinese escaped literals in this file
for i, l in enumerate(s.splitlines(), 1):
    if "const-string" in l:
        m = re.search(r'"((?:[^"\\]|\\.)*)"', l)
        if m and "\\u" in m.group(1):
            try:
                real = m.group(1).encode("latin-1", "backslashreplace").decode("unicode_escape")
            except Exception:
                real = m.group(1)
            if re.search(r"[\u4e00-\u9fff]", real):
                sys.stdout.buffer.write(("REMAIN %d %s\n" % (i, real[:100])).encode())
