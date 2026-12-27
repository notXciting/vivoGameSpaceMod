import re
p = r"C:\Coding\Game Center\extraction\decoded\AndroidManifest.xml"
s = open(p, encoding="utf-8", errors="ignore").read()

wrong = '<activity android:exported="false" android:name="com.gamespace.helper.UsageChartActivity" />'
# remove any occurrence (including indented variants)
n = s.count(wrong)
s = s.replace("\n        " + wrong, "").replace(wrong, "")
print("removed misplaced entries:", n)

# find end of ManageAppsActivity block: the </intent-filter>\n</activity> after its name
i = s.find('com.gamespace.helper.ManageAppsActivity')
j = s.find("</activity>", i)
k = j + len("</activity>")
decl = "\n        " + wrong
s = s[:k] + decl + s[k:]
open(p, "w", encoding="utf-8").write(s)

# verify structure: count activity tags and ensure declaration is inside <application>
chk = s[s.find("<application"):]
print("inside application:", wrong in chk)
idx = s.find(wrong)
print(s[idx - 200:idx + 90].replace("\n", " | ")[:400])
