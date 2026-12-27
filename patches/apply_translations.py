import os, re, glob, sys

base = r"C:\Coding\Game Center\extraction\decoded\res"
mapfile = r"C:\Coding\Game Center\extraction\zh_en_map.txt"
m = {}
for line in open(mapfile, encoding="utf-8"):
    line = line.rstrip("\n")
    if not line.strip():
        continue
    if "|||" not in line:
        print("BAD LINE:", repr(line[:60]))
        continue
    zh, en = line.split("|||", 1)
    m[zh] = en
print("map entries:", len(m))

def strip_quotes(v):
    v = v.strip()
    if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
        return v[1:-1]
    return v

def esc_string(v):
    # escape for Android strings.xml
    out = v.replace("'", "\\'")
    out = out.replace("&", "&amp;")
    # keep <u> ... </u>
    out = out.replace("<u>", "\u0001").replace("</u>", "\u0002")
    out = out.replace("<", "&lt;").replace(">", "&gt;")
    out = out.replace("\u0001", "<u>").replace("\u0002", "</u>")
    return out

changed_map_hits = 0
changed_strings = 0
for f in glob.glob(os.path.join(base, "values*", "strings.xml")):
    s = open(f, encoding="utf-8", errors="ignore").read()
    def repl(mo):
        global changed_strings, changed_map_hits
        attrs, raw = mo.group(1), mo.group(2)
        key = strip_quotes(raw)
        if key in m:
            changed_strings += 1
            return '<string%s>%s</string>' % (attrs, esc_string(m[key]))
        return mo.group(0)
    new = re.sub(r'<string(\s[^>]*?)>(.*?)</string>', repl, s, flags=re.S)
    if new != s:
        open(f, "w", encoding="utf-8").write(new)
        changed_map_hits += 1
print("strings replaced:", changed_strings, "in files:", changed_map_hits)

# layouts: attribute values
changed_layouts = 0
changed_attrs = 0
attr_zh = re.compile(r'android:(text|hint|contentDescription)="([^"]*)"')
for f in glob.glob(os.path.join(base, "layout*", "*.xml")):
    s = open(f, encoding="utf-8", errors="ignore").read()
    def repl_l(mo):
        global changed_attrs
        attr, val = mo.group(1), mo.group(2)
        if val in m:
            en = m[val].replace("&", "&amp;").replace('"', "&quot;").replace("<", "&lt;").replace(">", "&gt;")
            changed_attrs += 1
            return 'android:%s="%s"' % (attr, en)
        return mo.group(0)
    new = attr_zh.sub(repl_l, s)
    if new != s:
        open(f, "w", encoding="utf-8").write(new)
        changed_layouts += 1
print("layout attributes replaced:", changed_attrs, "in files:", changed_layouts)
