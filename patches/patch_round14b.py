p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\home\view\spacesetting\StartupView.smali"
s = open(p, encoding="utf-8").read()
hook = "    invoke-static {v1}, Lcom/gamespace/helper/GesturePermsBridge;->attach(Landroid/view/View;)V"
if hook in s:
    print("already hooked")
else:
    anchor = "    iput-object v10, v1, Lcom/vivo/gamespace/ui/main/home/view/spacesetting/StartupView;->v:Lcom/vivo/gamespace/ui/widget/SwitchButton;"
    n = s.count(anchor)
    print("anchor count", n)
    if n == 1:
        s = s.replace(anchor, anchor + "\n\n" + hook, 1)
        open(p, "w", encoding="utf-8").write(s)
        print("hooked")
