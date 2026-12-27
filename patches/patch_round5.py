import os, re, sys, glob

base = r"C:\Coding\Game Center\extraction\decoded"

# ---------- 1) strings.xml translations (Game data / usage / widget usage) ----------
extra = {
    "game_widget_usage_total_lately7days": "Last 7 days total",
    "game_widget_usage_comment_afternoon": "Relaxing afternoon",
    "game_widget_usage_comment_evening": "Clear moonlit night",
    "game_widget_usage_comment_midday": "Bright midday",
    "game_widget_usage_comment_late": "Night owl",
    "game_widget_usage_comment_moring": "Morning light",
    "game_widget_usage_comment_freq_content": "Played %d times this week",
    "game_widget_usage_comment_freq_less": "Casual player",
    "game_widget_usage_comment_freq_middle": "Veteran player",
    "game_widget_usage_comment_freq_max": "Game master",
    "game_widget_usage_comment_cate_adventure": "Big adventurer",
    "game_widget_usage_comment_cate_business": "Tycoon",
    "game_widget_usage_comment_cate_cards": "Lucky star",
    "game_widget_usage_comment_cate_flyshoot": "Sharpshooter",
    "game_widget_usage_comment_cate_leisure": "Mastermind",
    "game_widget_usage_comment_cate_rpg": "Legend",
    "game_widget_usage_comment_cate_sport": "Speedster",
    "mod_my_page_usage_every_game_usage_segment_all_days": "Total",
    "game_widget_acc_downloading_text1": "Downloading, %s%%",
    "game_widget_acc_game_expand": "Expand",
    "game_widget_acc_game_shrink": "Collapse",
    "game_widget_union_all_widgets_title": "All home widgets",
    "game_widget_union_btn_add": "Add widget",
    "game_widget_union_btn_added": "Added",
    "game_widget_union_explain_title": "How to add",
    "game_widget_union_explain_desc_default": "Tap to add the widget to an empty home screen page. On older systems, long-press the Game Center icon on the home screen, choose Widgets and drag it into place.",
    "game_widget_union_page_title": "Game Space widgets",
    "game_widget_data_err_and_try_again_later": "No match data yet, try later",
    "game_widget_login_to_acquire_game_record_list": "Open the game, then try again",
    "game_widget_sgame_data_acquire_err": "Honor of Kings data error, try later",
    "game_widget_sgame_match_list_acquire_err": "Match list error, try later",
    "game_hour": "%1dh",

}

def unquote(v):
    v = v.strip()
    if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
        return v[1:-1]
    return v

def esc(v):
    v = v.replace("&", "&amp;")
    v = v.replace("<u>", "\u0001").replace("</u>", "\u0002")
    v = v.replace("<", "&lt;").replace(">", "&gt;").replace("'", "\\'")
    v = v.replace("\u0001", "<u>").replace("\u0002", "</u>")
    return v

p = os.path.join(base, "res", "values", "strings.xml")
s = open(p, encoding="utf-8", errors="ignore").read()
cnt = [0]
def repl(m):
    attrs, raw = m.group(1), m.group(2)
    nm = re.search(r'name="([^"]+)"', attrs)
    n = nm.group(1) if nm else None
    if n in extra:
        cnt[0] += 1
        return '<string%s>%s</string>' % (attrs, esc(extra[n]))
    return m.group(0)
new = re.sub(r'<string(\s[^>]*?)>(.*?)</string>', repl, s, flags=re.S)
# escape apostrophes in any remaining strings (aapt2 requires)
open(p, "w", encoding="utf-8").write(new)
print("strings translated:", cnt[0])

# ---------- 2) smali literals in GSUsageFragment / GSUsageGameTab ----------
def esc_uni(s):
    out = []
    for ch in s:
        if ord(ch) > 127:
            out.append("\\u%04x" % ord(ch))
        else:
            out.append(ch)
    return "".join(out)

MAP = [
    ("（未登录，查看本机游玩数据）", " (Not signed in - local play data)"),
    ("未登录", "Not signed in"),
    ("权限申请", "Permission request"),
    ("已禁止游戏空间“使用情况访问权限”。可在“设置”>“安全与隐私”>“更多安全设置”>“有权查看使用情况的应用”",
     "Usage access for Game Space is blocked. Enable it in Settings > Security & privacy > More security settings > Apps with usage access."),
    ("设置", "Settings"),
    ("取消", "Cancel"),
    ("分钟", "min"),
    ("小时", "h"),
]
targets = [
    r"smali_classes6\com\vivo\gamespace\ui\main\usage\page\GSUsageFragment.smali",
    r"smali_classes6\com\vivo\gamespace\ui\main\usage\component\GSUsageGameTab.smali",
]
for rel in targets:
    q = os.path.join(base, rel)
    if not os.path.exists(q):
        print("missing", rel)
        continue
    t = open(q, encoding="utf-8", errors="ignore").read()
    n = 0
    for zh, en in MAP:
        a = '"' + esc_uni(zh) + '"'
        b = '"' + en + '"'
        c = t.count(a)
        if c:
            t = t.replace(a, b)
            n += c
        # also plain (non-escaped) form
        a2 = '"' + zh + '"'
        c2 = t.count(a2)
        if c2:
            t = t.replace(a2, b)
            n += c2
    if n:
        open(q, "w", encoding="utf-8").write(t)
    print(os.path.basename(rel), "literals replaced:", n)

# ---------- 3) rename Career tab label -> Game data ----------
for lp in glob.glob(os.path.join(base, "res", "layout*", "gs_my_game_fragment_tab_new.xml")):
    t = open(lp, encoding="utf-8", errors="ignore").read()
    if 'android:text="Career"' in t:
        t = t.replace('android:text="Career"', 'android:text="Game data"')
        open(lp, "w", encoding="utf-8").write(t)
        print("renamed Career label in", os.path.relpath(lp, base))
    elif 'android:text="Game data"' in t:
        print("already renamed", os.path.relpath(lp, base))
    else:
        print("Career label not found in", os.path.relpath(lp, base))
