import re, sys

def esc_uni(s):
    out = []
    for ch in s:
        if ord(ch) > 127:
            out.append("\\u%04x" % ord(ch))
        else:
            out.append(ch)
    return "".join(out)

# ---- GsStorageView prompt ----
p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\widget\GsStorageView.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
old_base = '"' + esc_uni("vivo游戏中心需要申请您的照片与视频权限以显示您在游戏中的截图、录屏") + "\\n" + esc_uni("如果使用游戏回忆功能，将定期扫描本设备的游戏截图用于生成回忆") + '"'
new_base = '"Game Space needs photos and video access to show the screenshots and recordings from your games.\\nIf you use Game Memories, screenshots on this device are scanned regularly to build memories."'
n1 = s.count(old_base)
s = s.replace(old_base, new_base)
old_sub = '"' + esc_uni("照片与视频权限") + '"'
n2 = s.count(old_sub)
s = s.replace(old_sub, '"photos "')
open(p, "w", encoding="utf-8").write(s)
print("GsStorageView: base", n1, "sub", n2)

# ---- GSMomentActivity literals ----
p2 = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\video\GSMomentActivity.smali"
t = open(p2, encoding="utf-8", errors="ignore").read()
MAP = {
    "王者荣耀": "Honor of Kings",
    "和平精英": "Game for Peace",
    "我的时刻": "My moments",
    "禁止且不再询问": "Deny, don't ask again",
    "禁止": "Deny",
    "允许": "Allow",
}
for zh, en in MAP.items():
    a = '"' + esc_uni(zh) + '"'
    c = t.count(a)
    if c:
        t = t.replace(a, '"' + en + '"')
    print(" ", zh, "->", en, c)
# also raw Chinese (in case some literals are not escaped)
for zh, en in MAP.items():
    a = '"' + zh + '"'
    c = t.count(a)
    if c:
        t = t.replace(a, '"' + en + '"')
        print("  raw", zh, c)
open(p2, "w", encoding="utf-8").write(t)
