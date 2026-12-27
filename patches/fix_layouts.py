import io
for n in [r"C:\Coding\Game Center\extraction\decoded\res\layout\vigour_preference_dialog_layout.xml", r"C:\Coding\Game Center\extraction\decoded\res\layout\vigour_preference_dialog_layout_custom.xml"]:
    s = open(n, encoding="utf-8").read()
    s = s.replace("@android:id/end", "@+id/vigour_dialog_root_end")
    open(n, "w", encoding="utf-8").write(s)
print("patched layout ids")
