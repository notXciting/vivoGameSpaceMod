import os, re
base = r"C:\Coding\Game Center\extraction\decoded"
authority_like = []
reverted = 0
others = []
for d, _, fs in os.walk(base):
    for f in fs:
        if not (f.endswith(".smali") or f.endswith(".xml")):
            continue
        q = os.path.join(d, f)
        if os.path.basename(q) == "AndroidManifest.xml":
            continue
        t = open(q, encoding="utf-8", errors="ignore").read()
        if "gsx." not in t:
            continue
        lines = t.splitlines()
        newlines = []
        changed = False
        for line in lines:
            if "gsx." in line:
                s = line.strip()
                # coroutine/kotlin debug metadata class name:  c = "gsx.com.vivo...."  or  -renamed-class or class name positions
                if ('c = "gsx.' in s) or ("renamed-class" in s and "gsx." in s) or ("kotlin/Metadata" in s and "gsx." in s):
                    line = line.replace("gsx.", "")
                    reverted += 1
                    changed = True
                elif "content://gsx." in s or re.search(r'const-string[^,]*, "gsx\.[A-Za-z0-9_.]+"', s):
                    authority_like.append((os.path.relpath(q, base), s[:140]))
                else:
                    others.append((os.path.relpath(q, base), s[:160]))
            newlines.append(line)
        if changed:
            open(q, "w", encoding="utf-8").write("\n".join(newlines) + ("\n" if t.endswith("\n") else ""))
print("debug metadata strings reverted:", reverted)
print("authority-like strings kept:", len(authority_like))
print("other gsx lines:", len(others))
for o in others[:40]:
    print("  OTHER", o[0], o[1])
