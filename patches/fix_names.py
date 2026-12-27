import re, os
p = r"C:\Coding\Game Center\extraction\decoded\AndroidManifest.xml"
s = open(p, encoding="utf-8").read()
n = len(re.findall(r'android:name="gsx\.', s))
s = re.sub(r'android:name="gsx\.', 'android:name="', s)
open(p, "w", encoding="utf-8").write(s)
print("fixed android:name gsx prefixes:", n)
left = sorted(set(re.findall(r'gsx\.[A-Za-z0-9_.]+', s)))
print("remaining distinct gsx strings in manifest:", len(left))
for x in left[:25]:
    print("  ", x)
# audit smali/xml references to gsx.
base = r"C:\Coding\Game Center\extraction\decoded"
hits = []
for d, _, fs in os.walk(base):
    for f in fs:
        if not (f.endswith(".smali") or f.endswith(".xml")):
            continue
        q = os.path.join(d, f)
        t = open(q, encoding="utf-8", errors="ignore").read()
        if "gsx." in t:
            for i, line in enumerate(t.splitlines(), 1):
                if "gsx." in line:
                    hits.append((os.path.relpath(q, base), i, line.strip()[:160]))
print("total gsx lines in smali/xml:", len(hits))
for h in hits[:60]:
    print(h[0], h[1], h[2])
