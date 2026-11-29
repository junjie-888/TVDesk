"""按 APK 内的绘制参数生成界面预览图（非真机截图，仅用于预览设计效果）"""
import os
from PIL import Image, ImageDraw, ImageFont

S = 2  # 960x540dp -> 1920x1080px
W, H = 960 * S, 540 * S

FONT_B = "C:/Windows/Fonts/arialbd.ttf"
CJK_B = "C:/Windows/Fonts/msyhbd.ttc"
CJK_R = "C:/Windows/Fonts/msyh.ttc"


def f(path, size):
    return ImageFont.truetype(path, max(6, int(size)))


def lerp(c1, c2, t):
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))


def vgrad(size, stops):
    img = Image.new("RGB", size)
    d = ImageDraw.Draw(img)
    h = size[1]
    for y in range(h):
        t = y / max(1, h - 1)
        col = stops[-1][1]
        for i in range(len(stops) - 1):
            p0, c0 = stops[i]
            p1, c1 = stops[i + 1]
            if p0 <= t <= p1:
                col = lerp(c0, c1, (t - p0) / max(1e-6, p1 - p0))
                break
        d.line([(0, y), (size[0], y)], fill=col)
    return img


def radial_glow(base, cx, cy, radius, color, alpha_max=90):
    glow = Image.new("RGBA", base.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    steps = 60
    for i in range(steps, 0, -1):
        r = radius * i / steps
        a = int(alpha_max * (1 - i / steps) ** 1.6)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color + (a,))
    return Image.alpha_composite(base.convert("RGBA"), glow)


def draw_card(canvas, x, y, w, h, r, digit, font):
    card = vgrad((int(w), int(h)), [(0.0, (43, 48, 58)), (0.52, (27, 31, 38)), (1.0, (16, 19, 23))])
    mask = Image.new("L", card.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, card.size[0] - 1, card.size[1] - 1], radius=r, fill=255)
    canvas.paste(card, (int(x), int(y)), mask)
    d = ImageDraw.Draw(canvas)
    d.text((x + w / 2, y + h / 2 + h * 0.015), digit, font=font, fill=(245, 248, 253), anchor="mm")


def draw_flip_clock(canvas, vx, vy, vw, vh, hh, mm, colon=True):
    card_h = vh * 0.96
    card_w = card_h * 0.70
    gap = card_w * 0.11
    colon_w = card_w * 0.42
    total = card_w * 4 + gap * 4 + colon_w
    if total > vw:
        k = vw / total
        card_h *= k
        card_w *= k
        gap *= k
        colon_w *= k
    total = card_w * 4 + gap * 4 + colon_w
    x = vx + (vw - total) / 2
    y = vy + (vh - card_h) / 2
    r = card_w * 0.13
    font = f(FONT_B, card_h * 0.72)
    digits = [hh // 10, hh % 10, mm // 10, mm % 10]
    d = ImageDraw.Draw(canvas)

    for i in range(4):
        draw_card(canvas, x, y, card_w, card_h, r, str(digits[i]), font)
        mid = y + card_h / 2
        lh = max(1.5, card_h * 0.008)
        inset = max(1.5, r * 0.08)
        d.rectangle([x + inset, mid - lh / 2, x + card_w - inset, mid + lh / 2], fill=(6, 7, 9))
        d.line([x + inset, mid - lh * 1.8, x + card_w - inset, mid - lh * 1.8], fill=(58, 63, 72), width=1)
        x += card_w + gap
        if i == 1:
            if colon:
                cxp = x + colon_w / 2
                cyp = y + card_h / 2
                rr = card_w * 0.052
                d.ellipse([cxp - rr, cyp - card_w * 0.16 - rr, cxp + rr, cyp - card_w * 0.16 + rr], fill=(90, 147, 255))
                d.ellipse([cxp - rr, cyp + card_w * 0.16 - rr, cxp + rr, cyp + card_w * 0.16 + rr], fill=(90, 147, 255))
            x += colon_w + gap


def make_home():
    base = vgrad((W, H), [(0.0, (20, 26, 38)), (1.0, (5, 7, 10))])
    base = radial_glow(base, W * 0.12, H * 0.05, H * 0.9, (42, 85, 168), 70)
    img = base.convert("RGBA")
    d = ImageDraw.Draw(img)

    padL, padT = 44 * S, 26 * S
    d.text((padL, padT + 4), "TV DESK", font=f(FONT_B, 14 * S), fill=(110, 126, 153))
    d.line([padL + 118, padT + 4, padL + 118, padT + 30], fill=(70, 78, 92), width=1)
    d.text((padL + 132, padT + 4), "10月22日", font=f(CJK_R, 14 * S), fill=(110, 126, 153))
    d.text((W - padL - 262, padT + 2), "14:32:07", font=f(FONT_B, 18 * S), fill=(220, 229, 245))
    bx, by = W - padL - 88, padT - 2
    d.rounded_rectangle([bx, by, bx + 88, by + 40], radius=24, fill=(40, 46, 58))
    d.text((bx + 44, by + 20), "设置", font=f(CJK_R, 14 * S), fill=(203, 215, 234), anchor="mm")

    lx = padL
    ly = padT + 62 * S
    draw_flip_clock(img, lx, ly, 292 * S, 118 * S, 14, 32)
    d.text((lx, ly + 118 * S + 18 * S), "10月22日", font=f(CJK_R, 19 * S), fill=(227, 234, 246))
    d.text((lx, ly + 118 * S + 52 * S), "星期四", font=f(CJK_R, 15 * S), fill=(124, 138, 161))
    d.rectangle([lx, ly + 118 * S + 92 * S, lx + 68, ly + 118 * S + 96 * S], fill=(90, 147, 255))
    d.text((lx, ly + 118 * S + 110 * S), "共 24 个应用", font=f(CJK_R, 13 * S), fill=(104, 118, 140))

    gx = lx + 292 * S + 26 * S
    d.text((gx, ly - 30), "全部应用", font=f(CJK_R, 13 * S), fill=(139, 153, 175))

    cols = 5
    cell_w = (W - padL - gx) / cols
    row_h = 190
    names = ["直播电视", "影视点播", "应用市场", "设置", "浏览器", "本地媒体", "游戏中心", "文件管理", "投屏", "音乐"]
    colors = [(232, 93, 76), (86, 141, 245), (72, 187, 142), (150, 122, 232),
              (240, 168, 66), (74, 174, 214), (214, 96, 160), (120, 132, 152),
              (86, 141, 245), (232, 93, 76)]
    top = ly + 8
    icon = 54 * S
    boxes = []
    # 先画聚焦框（列表选择器在内容下层）
    fcx = gx + cell_w * 0.5
    fcy = top + icon / 2 + 8
    d.rounded_rectangle([fcx - cell_w / 2 + 8, fcy - icon / 2 - 14, fcx + cell_w / 2 - 8, fcy + icon / 2 + 46],
                        radius=28, outline=(90, 147, 255), width=4, fill=(38, 52, 79))
    for i, name in enumerate(names):
        col = i % cols
        row = i // cols
        cx = gx + cell_w * (col + 0.5)
        cy = top + row * row_h + icon / 2 + 8
        boxes.append((cx, cy))
        d.rounded_rectangle([cx - icon / 2, cy - icon / 2, cx + icon / 2, cy + icon / 2],
                            radius=icon * 0.26, fill=colors[i])
        d.rounded_rectangle([cx - icon / 2 + 14, cy - icon / 2 + 14, cx + icon / 2 - 14, cy + icon / 2 - 14],
                            radius=icon * 0.18, fill=lerp(colors[i], (255, 255, 255), 0.35))
        d.text((cx, cy + icon / 2 + 14), name, font=f(CJK_R, 12 * S), fill=(211, 220, 236), anchor="ma")

    cx, cy = boxes[0]
    fy = H - 44 * S
    d.text((padL, fy), "OK 打开应用        MENU 菜单        BACK 返回", font=f(CJK_R, 12 * S), fill=(78, 90, 110))
    d.text((W - padL - 216, fy), "空闲 3 分钟后进入屏保", font=f(CJK_R, 12 * S), fill=(62, 73, 89))
    return img.convert("RGB")


def make_screen():
    base = Image.new("RGB", (W, H), (0, 0, 0))
    base = radial_glow(base, W * 0.5, H * 0.45, H * 0.75, (20, 40, 76), 60)
    img = base.convert("RGBA")
    d = ImageDraw.Draw(img)

    clock_h = 252 * S
    clock_w = W - 96 * S * 2
    top = H * 0.5 - clock_h * 0.62
    draw_flip_clock(img, 96 * S, top, clock_w, clock_h, 14, 32)

    y = top + clock_h + 24 * S
    txt, wtxt = "2026年10月22日", "星期四"
    f1, f2 = f(CJK_R, 23 * S), f(CJK_R, 19 * S)
    w1 = d.textlength(txt, font=f1)
    w2 = d.textlength(wtxt, font=f2)
    total = w1 + 28 * S + w2
    sx = (W - total) / 2
    d.text((sx, y), txt, font=f1, fill=(167, 182, 204))
    d.line([sx + w1 + 14 * S, y + 8, sx + w1 + 14 * S, y + 28 * S], fill=(80, 86, 100), width=1)
    d.text((sx + w1 + 28 * S, y + 4), wtxt, font=f2, fill=(110, 126, 150))
    d.text((W / 2, y + 50 * S), "07 秒", font=f(CJK_R, 14 * S), fill=(59, 71, 87), anchor="ma")
    d.text((W / 2, y + 112 * S), "按任意键返回桌面", font=f(CJK_R, 13 * S), fill=(62, 73, 89), anchor="ma")
    d.text((40 * S, H - 44 * S), "TV DESK", font=f(FONT_B, 12 * S), fill=(30, 40, 54))
    return img.convert("RGB")


out = os.path.dirname(os.path.abspath(__file__))
make_home().save(os.path.join(out, "preview-home.png"))
make_screen().save(os.path.join(out, "preview-screensaver.png"))
print("ok")
