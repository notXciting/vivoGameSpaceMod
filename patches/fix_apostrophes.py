import re
p = r"C:\Coding\Game Center\extraction\decoded\res\values\strings.xml"
s = open(p, encoding="utf-8", errors="ignore").read()

def fix(m):
    attrs, val = m.group(1), m.group(2)
    # escape apostrophes not already escaped
    nv = re.sub(r"(?<!\\)'", r"\\'", val)
    return '<string%s>%s</string>' % (attrs, nv)

new = re.sub(r'<string(\s[^>]*?)>(.*?)</string>', fix, s, flags=re.S)
n = new.count("\\'") - s.count("\\'")
open(p, "w", encoding="utf-8").write(new)
print("added escapes:", n)
