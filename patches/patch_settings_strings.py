import os, sys

base = r"C:\Coding\Game Center\extraction\decoded\smali_classes6\com\vivo\gamespace\ui\main\home\settings"

MAP = {
    "·游戏设置": "· Game settings",
    "不支持": "Not supported",
    "专享网络加速已关闭": "Exclusive network boost off",
    "专享网络加速已开启": "Exclusive network boost on",
    "使用中": "In use",
    "保存失败，错误码：": "Save failed, code: ",
    "全部项目": "All items",
    "关": "Off",
    "删除封面": "Remove cover",
    "动图不支持裁切": "GIFs can't be cropped",
    "可放大或拖动图片进行裁切~": "Pinch or drag to crop",
    "图片加载失败，请重试": "Image failed to load, try again",
    "图片加载异常": "Image load error",
    "图片正在加载中，请稍候...": "Loading image...",
    "均衡模式": "Balanced mode",
    "大屏横屏生成失败": "Big screen landscape failed",
    "大屏竖屏生成失败": "Big screen portrait failed",
    "屏蔽三指截屏": "Block 3-finger screenshot",
    "开": "On",
    "手机模式生成失败": "Phone mode failed",
    "省电模式": "Power saving",
    "缩短导航手势触发区域": "Shrink nav gesture area",
    "缩短状态栏触发区域": "Shrink status bar area",
    "缺少存储权限": "Storage permission needed",
    "自定义": "Custom",
    "自定义-确定": "Custom - Apply",
    "设为封面": "Set as cover",
    "该图片已删除！": "This image was deleted!",
}


def esc(s):
    out = []
    for ch in s:
        if ord(ch) > 127:
            out.append("\\u%04x" % ord(ch))
        else:
            out.append(ch)
    return "".join(out)


total = 0
for d, _, fs in os.walk(base):
    for f in fs:
        if not f.endswith(".smali"):
            continue
        p = os.path.join(d, f)
        s = open(p, encoding="utf-8", errors="ignore").read()
        n = 0
        for zh, en in MAP.items():
            a = '"' + esc(zh) + '"'
            b = '"' + en + '"'
            c = s.count(a)
            if c:
                s = s.replace(a, b)
                n += c
        if n:
            open(p, "w", encoding="utf-8").write(s)
            sys.stdout.buffer.write(("%s: %d\n" % (f, n)).encode("utf-8"))
            total += n
print("total replaced:", total)
