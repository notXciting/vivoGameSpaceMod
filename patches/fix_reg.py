p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\nao\GameInfoNao.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
old = '    move-object v0, p2\n'
new = '    move-object/from16 v0, p2\n'
if old in s:
    s = s.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(s)
    print("fixed to move-object/from16")
else:
    print("pattern not found or already fixed")
