import re, sys

p = r"C:\Coding\Game Center\extraction\decoded\res\values\strings.xml"
s = open(p, encoding="utf-8", errors="ignore").read()

repl = {
    "app_disable_success_dialog_title": "“%1$s” icon hidden from the Home screen",
    "app_disable_success_dialog_sub_title": "While the icon is hidden, you can open the game from Game Space. Enjoy your game time.",
    "app_disable_open_dialog_tips": "Tip: you can show the icon again from the game menu in Game Space.",
    "app_disable_open_dialog_tips_space": "Tip: you can show the icon again from the game menu in Game Space (Game library).",
    "app_disable_dialog_tips_title": "Game icon hidden",
    "app_disable_from_outside_with_multi_game": "Hidden icons are not supported for cloned apps",
    "app_disable_multi_open_dialog_content": "Cloned apps do not support hiding the Home screen icon. The %1$s icon was restored automatically.",
    "app_disable_push_game_not_support_content": "%1$s does not support hiding its icon",
    "app_disable_push_title": "Hidden icon no longer applies",
    "app_disable_open_dialog_title": "The icon shows again while the game is open and hides when you close it",
    "app_disable_content": "Hide Home screen icon",
    "app_enable_content": "Show Home screen icon",
}

done = 0
for name, val in repl.items():
    # find element by name
    pat = re.compile(r'(<string name="' + re.escape(name) + r'"[^>]*>)(.*?)(</string>)', re.S)
    m = pat.search(s)
    if not m:
        sys.stdout.buffer.write(("MISSING " + name + "\n").encode("utf-8"))
        continue
    esc = val.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'")
    s = s[:m.start(2)] + esc + s[m.end(2):]
    done += 1
    sys.stdout.buffer.write(("ok " + name + " = " + val[:70] + "\n").encode("utf-8"))
open(p, "w", encoding="utf-8").write(s)
print("replaced", done)
