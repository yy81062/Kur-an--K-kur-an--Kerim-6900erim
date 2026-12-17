from PIL import Image, ImageDraw
import os, shutil, math

RES = "android/app/src/main/res"
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
BG_DARK = (9, 22, 38, 255)
BG_INNER = (15, 36, 62, 255)
GOLD = (229, 189, 88, 255)
GOLD_LIGHT = (255, 236, 179, 255)
CREAM = (250, 246, 236, 255)
EMERALD = (20, 78, 72, 255)
RESAMPLE = getattr(Image, "Resampling", Image).LANCZOS

def draw_star8(d, cx, cy, r_out, r_in, fill, outline=None, width=1):
    pts = []
    for i in range(16):
        ang = math.radians(i * 22.5 - 90)
        r = r_out if i % 2 == 0 else r_in
        pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
    d.polygon(pts, fill=fill, outline=outline)

def draw(sz, round_=False):
    k = 6
    big = sz * k
    im = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    pad = int(big * 0.02)
    if round_:
        d.ellipse([pad, pad, big - 1 - pad, big - 1 - pad], fill=BG_DARK, outline=GOLD, width=max(2, big // 36))
    else:
        d.rounded_rectangle([pad, pad, big - 1 - pad, big - 1 - pad], radius=int(big * 0.22), fill=BG_DARK, outline=GOLD, width=max(2, big // 36))
    c = big * 0.50
    draw_star8(d, c, c, big * 0.42, big * 0.30, fill=BG_INNER, outline=GOLD)
    draw_star8(d, c, c, big * 0.38, big * 0.27, fill=EMERALD, outline=GOLD_LIGHT)
    bw = big * 0.22
    bh = big * 0.15
    by = c + big * 0.04
    left_page = [(c, by - bh * 0.72), (c - bw, by - bh * 0.95), (c - bw * 1.06, by + bh * 0.55), (c, by + bh * 0.78)]
    right_page = [(c, by - bh * 0.72), (c + bw, by - bh * 0.95), (c + bw * 1.06, by + bh * 0.55), (c, by + bh * 0.78)]
    d.polygon(left_page, fill=CREAM, outline=GOLD)
    d.polygon(right_page, fill=CREAM, outline=GOLD)
    lw = max(1, big // 96)
    d.line([(c, by - bh * 0.72), (c, by + bh * 0.78)], fill=GOLD, width=lw * 2)
    for row in (-0.32, -0.02, 0.28):
        y1 = by + bh * row
        d.line([(c - bw * 0.80, y1 - bh * 0.12), (c - bw * 0.20, y1)], fill=(180, 150, 95, 200), width=lw)
        d.line([(c + bw * 0.20, y1), (c + bw * 0.80, y1 - bh * 0.12)], fill=(180, 150, 95, 200), width=lw)
    mcx, mcy = c, c - big * 0.17
    mr = big * 0.085
    d.ellipse([mcx - mr, mcy - mr, mcx + mr, mcy + mr], fill=GOLD_LIGHT)
    d.ellipse([mcx - mr * 0.62, mcy - mr * 1.08, mcx + mr * 1.18, mcy + mr * 0.72], fill=EMERALD)
    sr = big * 0.024
    sx, sy = mcx + mr * 0.45, mcy - mr * 0.18
    d.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=GOLD_LIGHT)
    return im.resize((sz, sz), RESAMPLE)

adaptive = os.path.join(RES, "mipmap-anydpi-v26")
if os.path.isdir(adaptive):
    shutil.rmtree(adaptive)
for name, sz in SIZES.items():
    d = os.path.join(RES, "mipmap-" + name)
    os.makedirs(d, exist_ok=True)
    draw(sz).save(os.path.join(d, "ic_launcher.png"))
    draw(sz, True).save(os.path.join(d, "ic_launcher_round.png"))
    draw(sz).save(os.path.join(d, "ic_launcher_foreground.png"))
print("simgeler hazir")
for root, _, files in os.walk(RES):
    for fn in files:
        if fn == "splash.png":
            pth = os.path.join(root, fn)
            try:
                im = Image.open(pth)
                Image.new("RGB", im.size, (0, 0, 0)).save(pth)
            except Exception as e:
                print("splash atlandi", pth, e)
print("acilis ekrani hazir")
