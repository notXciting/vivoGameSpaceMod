p = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\nao\GameInfoNao.smali"
s = open(p, encoding="utf-8", errors="ignore").read()
sig = ".method public final a(Ljava/util/ArrayList;Landroid/content/Context;Lcom/vivo/gamespace/nao/GameInfoNao$LoadGamesInfoCallback;)V"
i = s.find(sig)
assert i >= 0, "method not found"
j = s.find(".end method", i)
stub = """.method public final a(Ljava/util/ArrayList;Landroid/content/Context;Lcom/vivo/gamespace/nao/GameInfoNao$LoadGamesInfoCallback;)V
    .locals 2

    new-instance v0, Lcom/vivo/gamespace/nao/GameInfoNao$1;

    invoke-direct {v0, p0, p3}, Lcom/vivo/gamespace/nao/GameInfoNao$1;-><init>(Lcom/vivo/gamespace/nao/GameInfoNao;Lcom/vivo/gamespace/nao/GameInfoNao$LoadGamesInfoCallback;)V

    invoke-static {p2, v0}, Lcom/gamespace/helper/LocalGameList;->deliver(Landroid/content/Context;Ljava/lang/Object;)V

    return-void
.end method"""
s = s[:i] + stub + s[j + len(".end method"):]
open(p, "w", encoding="utf-8").write(s)
print("GameInfoNao.a replaced with clean stub")
