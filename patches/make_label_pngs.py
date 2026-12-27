import os, sys, glob
from PIL import Image, ImageDraw, ImageFont

base = r"C:\Coding\Game Center\extraction\decoded\res"
xx = os.path.join(base, "drawable-xxhdpi")
os.makedirs(xx, exist_ok=True)

labels = {
    "gs_home_recently_downlaod_label": ("Recently added", 54),
    "gs_home_recently_downlaod_label_large": ("Recently added", 63),
    "gs_home_recently_play_label": ("Recently played", 54),
    "gs_home_recently_play_label_large": ("Recently played", 63),
    "gs_home_no_in_phone_label": ("Not on this phone", 54),
    "gs_home_no_in_phone_label_large": ("Not on this phone", 63),
    "gs_home_first_publish_label": ("New release", 54),
    "gs_home_first_publish_label_large": ("New release", 63),
    "gs_home_recently_hybrid_label": ("Recently played", 54),
    "gs_home_recently_hybrid_label_large": ("Recently played", 63),
}

fontpath = r"C:\Windows\Fonts\arialbd.ttf"
for name, (text, h) in labels.items():
    fsize = int(h * 0.52)
    font = ImageFont.truetype(fontpath, fsize)
    tmp = Image.new("RGBA", (10, 10))
    d = ImageDraw.Draw(tmp)
    bbox = d.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    th = bbox[3] - bbox[1]
    pad_x = int(h * 0.30)
    w = tw + pad_x * 2 + int(h * 0.20)
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    r = int(h * 0.28)
    dr.rounded_rectangle([0, 0, w - 1, h - 1], radius=r, fill=(26, 14, 10, 255))
    # accent bar on the right like the original label
    dr.rounded_rectangle([w - int(h * 0.18), 0, w - 1, h - 1], radius=r, fill=(255, 90, 42, 255))
    ty = (h - th) // 2 - bbox[1]
    dr.text((pad_x - bbox[0], ty), text, font=font, fill=(255, 236, 230, 255))
    out = os.path.join(xx, name + ".png")
    img.save(out)
    # remove the vector xml and its gradient helper
    for x in [os.path.join(base, "drawable", name + ".xml"), os.path.join(base, "drawable", "$" + name + "__0.xml")]:
        if os.path.exists(x):
            os.remove(x)
    print("wrote", name, img.size)
