import re, sys

# ---- 1) manifest: remove CloneLaunchActivity declaration
mp = r"C:\Coding\Game Center\extraction\decoded\AndroidManifest.xml"
s = open(mp, encoding="utf-8").read()
decl_re = re.compile(r'<activity android:name="com\.gamespace\.helper\.CloneLaunchActivity"[^>]*/>\s*')
n = len(decl_re.findall(s))
s2 = decl_re.sub("", s)
open(mp, "w", encoding="utf-8").write(s2)
print("manifest CloneLaunchActivity removed:", n)

# ---- 2) LaunchAppHelper.smali: remove clone trampoline hook
sp = r"C:\Coding\Game Center\extraction\decoded\smali_classes5\com\vivo\game\core\pm\LaunchAppHelper.smali"
t = open(sp, encoding="utf-8", errors="ignore").read()
hook_re = re.compile(
    r'\n\s*# Game Space standalone: cloned app entries \("pkg#clone"\).*?:gs_clone_continue\n',
    re.S)
cnt = len(hook_re.findall(t))
t2 = hook_re.sub("\n", t)
open(sp, "w", encoding="utf-8").write(t2)
print("LaunchAppHelper hook removed:", cnt)
print("remaining CloneLaunch refs:", t2.count("CloneLaunch"), "| gs_clone_continue:", t2.count("gs_clone_continue"))
