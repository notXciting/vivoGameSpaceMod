import os, xml.etree.ElementTree as ET
base = r"C:\Coding\Game Center\extraction\decoded"
man = os.path.join(base, "AndroidManifest.xml")
A = "{http://schemas.android.com/apk/res/android}"
t = ET.parse(man); r = t.getroot()
auths = set()
for e in r.find("application").findall("provider"):
    a = e.get(A + "authorities")
    if a: auths.add(a)
# also authorities referenced in activities? data uri mime etc not authorities attribute. Add content string occurrences only for provider auths.
pairs = sorted([(a, "gsx." + a) for a in auths], key=lambda x: -len(x[0]))
print("authorities to rename:", len(pairs))
changed_files = 0; total = 0
for d, _, fs in os.walk(base):
    for f in fs:
        if not (f.endswith(".smali") or f.endswith(".xml")): continue
        p = os.path.join(d, f)
        try:
            s = open(p, encoding="utf-8").read()
        except Exception:
            continue
        o = s; c = 0
        for old, new in pairs:
            k = s.count(old)
            if k:
                s = s.replace(old, new); c += k
        if s != o:
            open(p, "w", encoding="utf-8").write(s)
            changed_files += 1; total += c
print("changed files:", changed_files, "occurrences:", total)
