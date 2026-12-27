import os
from PIL import Image, ImageDraw, ImageFont

base = r"C:\Coding\Game Center\extraction\decoded\res"
out_dir = os.path.join(base, "drawable-xxhdpi")
os.makedirs(out_dir, exist_ok=True)
fontpath = r"C:\Windows\Fonts\arialbd.ttf"


def hgrad(w, h, stops):
    """stops: list of (pos 0..1, (r,g,b,a))"""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for x in range(w):
        t = x / max(1, w - 1)
        # find segment
        prev = stops[0]
        col = prev[1]
        for pos, c in stops:
            if t <= pos:
                p0, c0 = prev
                if pos == p0:
                    col = c
                else:
                    f = (t - p0) / (pos - p0)
                    col = tuple(int(c0[i] + (c[i] - c0[i]) * f) for i in range(4))
                break
            prev = (pos, c)
        else:
            col = stops[-1][1]
        for y in range(h):
            px[x, y] = col
    return img


def make(name, w, h, stops, text, color, size_factor=0.52):
    scale = 3  # xxhdpi
    W, H = w * scale, h * scale
    bg = hgrad(W, H, stops)
    dr = ImageDraw.Draw(bg)
    fs = max(8, int(H * size_factor))
    font = ImageFont.truetype(fontpath, fs)
    # fit width
    while fs > 8:
        font = ImageFont.truetype(fontpath, fs)
        bb = dr.textbbox((0, 0), text, font=font)
        if bb[2] - bb[0] <= W - int(W * 0.12):
            break
        fs -= 1
    bb = dr.textbbox((0, 0), text, font=font)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    tx = (W - tw) // 2 - bb[0]
    ty = (H - th) // 2 - bb[1]
    dr.text((tx, ty), text, font=font, fill=color)
    outp = os.path.join(out_dir, name + ".png")
    bg.save(outp)
    # remove the vector drawable and its gradient helper files
    for cand in [os.path.join(base, "drawable", name + ".xml"),
                 os.path.join(base, "drawable", "$" + name + "__0.xml"),
                 os.path.join(base, "drawable", "$" + name + "__1.xml")]:
        if os.path.exists(cand):
            os.remove(cand)
            print("removed", cand)
    print("wrote", outp, bg.size, "font", fs)


# "In use" badge over the active cover thumbnail (74x17dp, red gradient, cream text)
make("gs_bg_using", 74, 17,
     [(0.0, (0xce, 0x21, 0x1a, 0)), (0.341, (0xce, 0x21, 0x1a, 255)),
      (0.779, (0xce, 0x21, 0x1a, 255)), (1.0, (0xce, 0x21, 0x1a, 0))],
     "In use", (0xff, 0xf0, 0xd9, 255), 0.50)

# "Recently added" rail tag on game icons (64x16dp, orange gradient, white text)
make("gs_game_recent_downloads", 64, 16,
     [(0.0, (0xd9, 0x49, 0x1e, 0)), (0.341, (0xd9, 0x49, 0x1e, 255)),
      (0.779, (0xd9, 0x49, 0x1e, 255)), (1.0, (0xff, 0x56, 0x23, 0))],
     "Recent", (0xff, 0xff, 0xff, 255), 0.55)
