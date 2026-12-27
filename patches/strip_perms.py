import re
p = r"C:\Coding\Game Center\extraction\decoded\AndroidManifest.xml"
s = open(p, encoding="utf-8").read()
before = len(re.findall(r'\s*<permission[^>]*/>', s))
s2 = re.sub(r'\s*<permission[^>]*/>', '', s)
print("removed declared permissions:", before, "->", len(re.findall(r'\s*<permission[^>]*/>', s2)))
open(p, "w", encoding="utf-8").write(s2)
