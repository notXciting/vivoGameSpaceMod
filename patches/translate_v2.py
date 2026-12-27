import os, re, shutil, sys, glob

res = r"C:\Coding\Game Center\extraction\decoded\res"

# 1) remove zh resource dirs so the English default values are used
for d in sorted(os.listdir(res)):
    if d.startswith("values-zh") or d in ("values-zh",):
        p = os.path.join(res, d)
        if os.path.isdir(p):
            shutil.rmtree(p)
            print("removed", d)

# 2) extra translations
extra = {
    "disagree_exit": "Disagree and exit",
    "game_appointment_confirm_nologin_text": "You are not signed in. Sign in to get pre-register gifts and see every game pre-registered on this account.",
    "game_calendar": "Calendar",
    "game_calendar_detail": "Reminders for game launches and gift events.",
    "game_enclosure": "Nearby devices",
    "game_enclosure_detail": "Used to connect game controllers over Bluetooth.",
    "game_permission_use": "Permission info",
    "game_privacy_dialog_choice_permission": "Optional permissions:",
    "game_privacy_dialog_content_first": "vivo Games offers services inside and outside games. To keep your game secure and smooth, this app needs phone identifier, SMS, storage and Bluetooth permissions:",
    "game_privacy_dialog_content_middle": "SMS: send messages for SMS account sign-in. Phone identifier: identify the device. Storage: cache browsable video and images. Bluetooth: connect game controllers.",
    "game_privacy_dialog_permission_choice": "While using apps and games we need location, contacts, SMS, storage and calendar permissions.",
    "game_privacy_dialog_phone_permission": "Phone (device identifier): used to identify the device.",
    "game_privacy_necessary_phone_permission": "Required permissions:",
    "game_space_wzry_no_game": "No recent matches found",
    "game_space_wzry_no_game_new": "No recent matches found",
    "game_space_wzry_tip": "Tap to see your Honor of Kings records here",
    "game_storage": "Storage",
    "game_storage_detail": "Used to cache browsable video and images, and to auto-download pre-registered games.",
    "game_use_apply": "Requested while in use",
    "joystick_dead_zone_label": "Dead zone",
    "joystick_dpad_oblique_lock": "D-pad diagonal lock",
    "joystick_left_dead_zone": "Left stick dead zone",
    "joystick_left_original": "Left stick raw range",
    "joystick_left_swap_dpad": "Swap left stick and D-pad",
    "joystick_reverse_dead_zone_label": "Inverse dead zone",
    "joystick_right_dead_zone": "Right stick dead zone",
    "joystick_right_original": "Right stick raw range",
    "key_setting_layout_title": "Custom key layout",
    "key_setting_mapping_title": "Key mapping",
    "lighting_brightness": "Brightness",
    "lighting_effect_setting": "Lighting effects",
    "lighting_home_color": "Home button colour",
    "lighting_home_section": "Home lighting",
    "lighting_hue": "Colour",
    "lighting_left_strip": "Left light strip",
    "lighting_right_strip": "Right light strip",
    "lighting_saturation": "Saturation",
    "lighting_speed": "Speed",
    "lighting_strip_section": "Light strip settings",
    "lighting_sync_colors": "Sync left and right colours",
    "trigger_quick_left": "Left quick trigger",
    "trigger_quick_right": "Right quick trigger",
    "trigger_quick_section": "Quick trigger",
    "game_time_hour": "h",
    "game_time_minute": "min",
    "game_time_second": "s",
    "game_time_month": "mo",
    "date_hours": "%1$s h ago",
    "date_days": "%1$s d ago",
    "fotmat_h_m_s": "%1$dh %2$dm %3$.1fs",
    "game_space_usage_no_data": "No data yet. Games you play will be recorded here",
    "game_space_privacy_dialog_content_full": "Permissions: location, contacts, SMS, app list and floating ball are used for local mall, sharing, quick sign-in, floating ball display and account services.",
    "game_space_wzry_authorization": "Authorize to see your Honor of Kings records here",
    "game_space_wzry_no_game": "No recent matches found",
    "game_space_wzry_no_game_new": "No recent matches found",
    "game_space_wzry_tip": "Tap to see your Honor of Kings records here",
}

cjk = re.compile(r"[\u4e00-\u9fff]")

def load(p):
    return open(p, encoding="utf-8", errors="ignore").read()

def unquote(v):
    v = v.strip()
    if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
        return v[1:-1]
    return v

def esc(v):
    v = v.replace("&", "&amp;")
    # keep <u> ... </u>
    v = v.replace("<u>", "\u0001").replace("</u>", "\u0002")
    v = v.replace("<", "&lt;").replace(">", "&gt;")
    v = v.replace("\u0001", "<u>").replace("\u0002", "</u>")
    return v

def apply_to_file(path, extra):
    s = load(path)
    n = [0]
    def repl(m):
        attrs, raw = m.group(1), m.group(2)
        name = re.search(r'name="([^"]+)"', attrs)
        nm = name.group(1) if name else None
        val = unquote(raw)
        if nm in extra:
            n[0] += 1
            return '<string%s>%s</string>' % (attrs, esc(extra[nm]))
        return m.group(0)
    new = re.sub(r'<string(\s[^>]*?)>(.*?)</string>', repl, s, flags=re.S)
    if new != s:
        open(path, "w", encoding="utf-8").write(new)
    return n[0], new != s

total = 0
for f in glob.glob(os.path.join(res, "values*", "strings.xml")):
    cnt, ch = apply_to_file(f, extra)
    total += cnt
    if cnt:
        print("updated", os.path.basename(os.path.dirname(f)), "entries", cnt)
print("total entries replaced:", total)

# 3) final stats: CJK strings remaining in default strings
s = load(os.path.join(res, "values", "strings.xml"))
items = re.findall(r'<string name="([^"]+)"[^>]*>(.*?)</string>', s, re.S)
rem = [(n, v) for n, v in items if cjk.search(v)]
print("remaining CJK default strings:", len(rem))
