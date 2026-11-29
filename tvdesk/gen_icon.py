import os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "res")
BASE = 512


def lerp(c1, c2, t):
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))


def make_icon(size):
    img = Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # 背景：圆角矩形 + 竖直渐变
    r = int(BASE * 0.22)
    bg = Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bg)
    top = (44, 58, 92)
    bottom = (11, 14, 20)
    for y in range(BASE):
        bd.line([(0, y), (BASE, y)], fill=lerp(top, bottom, y / (BASE - 1)) + (255,))
    mask = Image.new("L", (BASE, BASE), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, BASE - 1, BASE - 1], radius=r, fill=255)
    img.paste(bg, (0, 0), mask)

    # 顶部蓝色光晕
    glow = Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for i in range(140, 0, -2):
        a = int(1.6 * (140 - i) / 140 * 90)
        gd.ellipse([BASE * 0.5 - i * 2.4, -i * 1.9, BASE * 0.5 + i * 2.4, i * 1.9],
                   fill=(58, 110, 230, a))
    img = Image.alpha_composite(img, Image.composite(glow, Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0)), mask))
    d = ImageDraw.Draw(img)

    # 翻页卡片
    cw, chh = int(BASE * 0.56), int(BASE * 0.52)
    cx, cy = (BASE - cw) // 2, (BASE - chh) // 2
    card = Image.new("RGBA", (BASE, BASE), (0, 0, 0, 0))
    cd = ImageDraw.Draw(card)
    c1, c2 = (46, 52, 64), (13, 16, 21)
    for y in range(cy, cy + chh):
        t = (y - cy) / (chh - 1)
        cd.line([(cx, y), (cx + cw, y)], fill=lerp(c1, c2, t) + (255,))
    cmask = Image.new("L", (BASE, BASE), 0)
    ImageDraw.Draw(cmask).rounded_rectangle([cx, cy, cx + cw, cy + chh], radius=int(cw * 0.13), fill=255)
    img.paste(card, (0, 0), cmask)
    d = ImageDraw.Draw(img)

    # 数字 12
    font = None
    for path in ("C:/Windows/Fonts/arialbd.ttf", "C:/Windows/Fonts/seguisb.ttf"):
        if os.path.exists(path):
            font = ImageFont.truetype(path, int(chh * 0.80))
            break
    if font is None:
        font = ImageFont.load_default()
    text = "12"
    bbox = d.textbbox((0, 0), text, font=font)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    tx = cx + (cw - tw) / 2 - bbox[0]
    ty = cy + (chh - th) / 2 - bbox[1]
    d.text((tx, ty), text, font=font, fill=(245, 248, 253, 255))

    # 中缝
    mid = cy + chh // 2
    d.rectangle([cx + int(cw * 0.03), mid - 2, cx + cw - int(cw * 0.03), mid + 2], fill=(6, 7, 9, 235))
    d.rectangle([cx + int(cw * 0.03), mid - 3, cx + cw - int(cw * 0.03), mid - 2], fill=(255, 255, 255, 26))

    # 底部蓝色指示条
    bw = int(BASE * 0.16)
    d.rounded_rectangle([(BASE - bw) // 2, cy + chh + int(BASE * 0.055),
                         (BASE + bw) // 2, cy + chh + int(BASE * 0.055) + int(BASE * 0.016)],
                        radius=8, fill=(90, 147, 255, 255))

    return img.resize((size, size), Image.LANCZOS)


targets = {
    "drawable-mdpi": 48,
    "drawable-hdpi": 72,
    "drawable-xhdpi": 96,
    "drawable-xxhdpi": 144,
}
for folder, px in targets.items():
    path = os.path.join(OUT, folder, "ic_launcher.png")
    make_icon(px).save(path)
    print("wrote", path, px)

big = make_icon(512)
big.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), "icon-512.png"))
print("done")
