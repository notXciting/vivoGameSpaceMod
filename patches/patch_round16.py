import re

p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\usage\page\GSUsageFragment.smali"
s = open(p, encoding="utf-8", errors="ignore").read()

new_method = '''.method public final X1()V
    .locals 2

    iget-object v0, p0, Lcom/vivo/gamespace/ui/main/usage/page/GSUsageFragment;->z:Landroid/widget/TextView;

    if-eqz v0, :cond_0

    const/16 v1, 0x8

    invoke-virtual {v0, v1}, Landroid/view/View;->setVisibility(I)V

    :cond_0
    return-void
.end method'''

i = s.find(".method public final X1()V")
j = s.find(".end method", i)
if i < 0 or j < 0:
    print("X1 not found")
elif "Not signed in - local play data" not in s[i:j]:
    print("X1 already patched (no chinese/English string) - skip")
else:
    j = j + len(".end method")
    s = s[:i] + new_method + s[j:]
    open(p, "w", encoding="utf-8").write(s)
    print("patched X1: title TextView hidden (GONE)")
