import re, sys, os

base = r"C:\Coding\Game Center\extraction\decoded"

def esc_uni(s):
    out = []
    for ch in s:
        if ord(ch) > 127:
            out.append("\\u%04x" % ord(ch))
        else:
            out.append(ch)
    return "".join(out)

def smali_replace(rel, mapping):
    p = os.path.join(base, rel)
    s = open(p, encoding="utf-8", errors="ignore").read()
    total = 0
    for zh, en in mapping.items():
        a = '"' + esc_uni(zh) + '"'
        c = s.count(a)
        if c:
            s = s.replace(a, '"' + en + '"')
            total += c
        # plain (raw) form
        a2 = '"' + zh + '"'
        c2 = s.count(a2)
        if c2:
            s = s.replace(a2, '"' + en + '"')
            total += c2
    if total:
        open(p, "w", encoding="utf-8").write(s)
    print(os.path.basename(rel), "replaced:", total)

# ---------- 1) My Games (library) screen: menu items, play time ----------
smali_replace(r"smali_classes6\com\vivo\gamespace\ui\main\gamefolder\MyGameHelerKt.smali", {
    "绑定到账号": "Link to account",
    "从列表删除": "Remove from list",
    "卸载游戏": "Uninstall game",
    "取消隐藏应用图标": "Show app icon",
    "隐藏应用图标": "Hide app icon",
    "还没玩过哦": "Not played yet",
    "<1分钟": "<1 min",
    "分钟": " min",
})

smali_replace(r"smali_classes6\com\vivo\gamespace\ui\main\gamefolder\GameListAdapter.smali", {
    "已玩": "Played ",
    "玩过": "Played ",
    "已预约": "Pre-registered",
    "秒玩": "Quick play",
    "镜像玩": "Mirror play",
    "已取消": "Cancelled",
    "取消校正": "Cancel correction",
    "用户取消安装": "User cancelled install",
})

# ---------- 2) Launch settings (StartupView) ----------
smali_replace(r"smali_classes6\com\vivo\gamespace\ui\main\home\view\spacesetting\StartupView.smali", {
    "在桌面，双手同时按压设备两侧区域，启动游戏空间（注意：有浮窗时无法生效）":
        "On the home screen, hold both thumbs on both sides of the screen to launch Game Space (does not work while a floating window is open)",
    "开启游戏空间时，展示平板灯效": "Show tablet light effect when Game Space is opened",
    "开启游戏空间时，展示手机灯效": "Show phone light effect when Game Space is opened",
    "跟随系统": "Follow system",
    "不支持": "Not supported",
    "无": "None",
    "关": "Off",
    "开": "On",
})

# ---------- 3) privacy dialog strings in resources ----------
priv = {
    "main_privacy_title": "Full game services need Game Center's privacy agreement",
    "account_privacy_title": "Full game services need Game Center's privacy agreement",
    "game_privacy_and_use_content_has_net_no_imei":
        "Game Space offers game downloads, game benefits and game community services. It reads your app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game User Agreement, vivo Game Privacy Policy and Permission Notice. If you disagree, some core features may be unavailable.",
    "game_privacy_and_use_content":
        "Game Space offers game downloads, game benefits and game community services. It reads your device ID, network state, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game User Agreement, vivo Game Privacy Policy and Permission Notice. If you disagree, some core features may be unavailable.",
    "game_privacy_and_use_content_has_net":
        "Game Space offers game downloads, game benefits and game community services. It reads your device ID, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game User Agreement, vivo Game Privacy Policy and Permission Notice. If you disagree, some core features may be unavailable.",
    "game_privacy_and_use_content_not_imei":
        "Game Space offers game downloads, game benefits and game community services. It needs network, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game User Agreement, vivo Game Privacy Policy and Permission Notice. If you disagree, some core features may be unavailable.",
    "game_privacy_content":
        "Game Space offers game downloads, game benefits and game community services. It reads your device ID, network state, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game Privacy Policy and Permission Notice.",
    "game_privacy_content_not_imei":
        "Game Space offers game downloads, game benefits and game community services. It needs network, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game Privacy Policy and Permission Notice.",
    "game_use_content":
        "Game Space offers game downloads, game benefits and game community services. It reads your device ID, network state, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game User Agreement and Permission Notice.",
    "game_use_content_not_imei":
        "Game Space offers game downloads, game benefits and game community services. It needs network, app list, media files and calendar. By tapping \\\"Agree\\\" you accept the above and the vivo Game User Agreement and Permission Notice.",
    "game_agree_privacy": "Agree, enjoy full service",
    "game_disagree": "Disagree",
    "game_disagree_read": "Disagree",
    "disallowprivacy": "Disagree",
    "agree_open_privacy": "Agree",
    "retain_content": "To use all vivo Game Center features you need to accept the vivo Game User Agreement, vivo Game Privacy Policy and Permission Notice.",
    "game_privacy_secondary_dialog_agree": "Agree",
    "game_privacy_secondary_dialog_content": "Agree to the privacy statement and user agreement to play games and use Game Center",
    "game_user_privacy_new_dialog_content": "By tapping Agree you accept the above. See the Privacy Statement and User Agreement for details.",
}

def unquote(v):
    v = v.strip()
    if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
        return v[1:-1]
    return v

def esc_xml(v):
    # unescape our \\\" back to \" for android string escaping (quotes must be escaped as \")
    v = v.replace('\\"', '\\"')
    v = v.replace("&", "&amp;")
    v = v.replace("'", "\\'")
    return v

p = os.path.join(base, "res", "values", "strings.xml")
s = open(p, encoding="utf-8", errors="ignore").read()
cnt = [0]
def repl(m):
    attrs, raw = m.group(1), m.group(2)
    nm = re.search(r'name="([^"]+)"', attrs)
    n = nm.group(1) if nm else None
    if n in priv:
        cnt[0] += 1
        val = priv[n]
        # android xml requires quotes escaped with backslash and leading/trailing quote avoided
        val = val.replace('\\"', '\\"')
        if val.startswith('"') or val.endswith('"'):
            val = val.replace('"', '\\"')
        val = val.replace("'", "\\'")
        return '<string%s>%s</string>' % (attrs, val)
    return m.group(0)
new = re.sub(r'<string(\s[^>]*?)>(.*?)</string>', repl, s, flags=re.S)
open(p, "w", encoding="utf-8").write(new)
print("privacy strings replaced:", cnt[0])

# ---------- 4) CommonHelpers.g() -> always true (show two-thumb row on any vivo model) ----------
p = os.path.join(base, r"smali_classes2\com\vivo\gamespace\core\utils\CommonHelpers.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
start = s.find(".method public static g()Z")
end = s.find(".end method", start)
if start > 0 and "TwoThumb" not in s[start:end] and "always true" not in s[start:end]:
    body = ".method public static g()Z\n    .locals 6\n\n    const/4 v0, 0x1\n\n    return v0\n"
    s = s[:start] + body + s[end:]
    open(p, "w", encoding="utf-8").write(s)
    print("CommonHelpers.g patched -> always true")
else:
    print("CommonHelpers.g: start", start, "already patched?", "always true" in s[start:end] if start > 0 else "n/a")

# ---------- 5) GSSwitchManager.f() -> TwoThumbBridge.isEnabled() ----------
p = os.path.join(base, r"smali_classes5\com\vivo\game\gamespace\GSSwitchManager.smali")
s = open(p, encoding="utf-8", errors="ignore").read()
start = s.find(".method public static f()Z")
end = s.find(".end method", start)
if start > 0 and "TwoThumbBridge" not in s[start:end]:
    body = ".method public static f()Z\n    .locals 3\n\n    invoke-static {}, Lcom/gamespace/helper/TwoThumbBridge;->isEnabled()Z\n\n    move-result v0\n\n    return v0\n"
    s = s[:start] + body + s[end:]
    open(p, "w", encoding="utf-8").write(s)
    print("GSSwitchManager.f patched -> TwoThumbBridge.isEnabled()")
else:
    print("GSSwitchManager.f: start", start, "already patched?", "TwoThumbBridge" in s[start:end] if start > 0 else "n/a")
