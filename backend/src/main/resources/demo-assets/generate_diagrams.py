"""Generate illustrative math diagrams from real Wikimedia photos for the demo question bank."""
from pathlib import Path
from PIL import Image, ImageFilter, ImageEnhance, ImageOps, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
IMAGES = ROOT / "images"
PHOTO = IMAGES / "ha-long-bay.jpg"
PARABOLA = IMAGES / "quadratic-parabola.png"

FONT_CANDIDATES = [
    "C:/Windows/Fonts/segoeui.ttf",
    "C:/Windows/Fonts/arial.ttf",
    "C:/Windows/Fonts/calibribri.ttf",
]
FONT_PATH = next((p for p in FONT_CANDIDATES if Path(p).exists()), None)


def font(size: int):
    return ImageFont.truetype(FONT_PATH, size) if FONT_PATH else ImageFont.load_default()


def canvas(w=720, h=420, bg=(250, 251, 253)):
    return Image.new("RGB", (w, h), bg)


def axes(draw, ox, oy, w, h):
    draw.line([(30, oy), (w - 30, oy)], fill=(70, 80, 95), width=2)
    draw.line([(ox, 25), (ox, h - 30)], fill=(70, 80, 95), width=2)
    draw.polygon([(w - 30, oy), (w - 40, oy - 5), (w - 40, oy + 5)], fill=(70, 80, 95))
    draw.polygon([(ox, 25), (ox - 5, 35), (ox + 5, 35)], fill=(70, 80, 95))
    draw.text((w - 26, oy + 8), "x", fill=(70, 80, 95), font=font(16))
    draw.text((ox + 8, 22), "y", fill=(70, 80, 95), font=font(16))
    draw.text((ox - 24, oy + 8), "O", fill=(70, 80, 95), font=font(15))


def draw_parabola_and_tangent():
    w, h = 720, 420
    img = canvas(w, h)
    d = ImageDraw.Draw(img)
    ox, oy, scale = 360, 250, 52
    axes(d, ox, oy, w, h)
    pts = [(ox + (x - 1.2) * scale, oy - ((x - 1.2) ** 2 - 1) * scale)
           for x in [i / 40 for i in range(-40, 145)]]
    d.line(pts, fill=(37, 99, 235), width=4)
    tangent = [(ox + (x - 1.2) * scale, oy - (2 * (x - 1.2) - 1) * scale)
               for x in [-1.0, 2.2]]
    d.line(tangent, fill=(220, 38, 38), width=3)
    px, py = ox + (1 - 1.2) * scale, oy - (1 - 1) * scale
    d.ellipse([px - 6, py - 6, px + 6, py + 6], fill=(220, 38, 38))
    d.text((px + 12, py - 22), "T(1; 1)", fill=(185, 28, 28), font=font(17))
    d.text((470, 75), "y = x²", fill=(29, 78, 216), font=font(19))
    d.text((470, 105), "tiếp tuyến tại T", fill=(185, 28, 28), font=font(16))
    img.save(IMAGES / "tangent-derivative.png")


def draw_unit_circle():
    w, h = 640, 460
    img = canvas(w, h)
    d = ImageDraw.Draw(img)
    ox, oy, r = 230, 250, 150
    axes(d, ox, oy, w, h)
    d.ellipse([ox - r, oy - r, ox + r, oy + r], outline=(37, 99, 235), width=3)
    import math
    angle = math.radians(45)
    px, py = ox + r * math.cos(angle), oy - r * math.sin(angle)
    d.line([(ox, oy), (px, py)], fill=(220, 38, 38), width=3)
    d.line([(px, py), (px, oy)], fill=(16, 185, 129), width=3)
    d.line([(ox, oy), (px, oy)], fill=(16, 185, 129), width=3)
    d.arc([ox - 55, oy - 55, ox + 55, oy + 55], start=315, end=360, fill=(124, 58, 237), width=3)
    d.ellipse([px - 6, py - 6, px + 6, py + 6], fill=(220, 38, 38))
    d.text((px + 12, py - 24), "M(cos t; sin t)", fill=(185, 28, 28), font=font(16))
    d.text((ox + 55, oy - 38), "t", fill=(124, 58, 237), font=font(20))
    d.text((px + 10, (py + oy) // 2 - 10), "sin t", fill=(4, 120, 87), font=font(16))
    d.text(((ox + px) // 2, oy + 10), "cos t", fill=(4, 120, 87), font=font(16))
    d.text((430, 90), "Đường tròn đơn vị", fill=(37, 99, 235), font=font(19))
    d.text((430, 122), "x² + y² = 1", fill=(37, 99, 235), font=font(17))
    img.save(IMAGES / "unit-circle.png")


def draw_photo_question(question_text: str, filename: str):
    w, h = 960, 620
    img = canvas(w, h, bg=(255, 255, 255))
    photo = Image.open(PHOTO).convert("RGB")
    photo = ImageOps.fit(photo, (880, 430), method=Image.Resampling.LANCZOS)
    photo = ImageEnhance.Color(photo).enhance(1.05)
    d = ImageDraw.Draw(img)
    d.text((40, 28), question_text, fill=(15, 23, 42), font=font(24))
    img.paste(photo, (40, 85))
    d.rectangle([40, 85, 920, 515], outline=(203, 213, 225), width=2)
    d.text((40, 540), "Ảnh minh họa: Vịnh Hạ Long, Quảng Ninh (Wikimedia Commons)",
           fill=(100, 116, 139), font=font(15))
    img.save(IMAGES / filename, quality=88)


def draw_parabola_question():
    w, h = 900, 560
    img = canvas(w, h, bg=(255, 255, 255))
    src = Image.open(PARABOLA).convert("RGB")
    src.thumbnail((540, 400), Image.Resampling.LANCZOS)
    d = ImageDraw.Draw(img)
    d.text((36, 28), "Đồ thị hàm số y = x² - 3x - 4", fill=(15, 23, 42), font=font(24))
    img.paste(src, (36, 85))
    d.text((610, 120), "Quan sát đồ thị:", fill=(30, 41, 59), font=font(20))
    d.text((610, 160), "• Giao điểm với trục Oy", fill=(71, 85, 105), font=font(17))
    d.text((610, 195), "• Giao điểm với trục Ox", fill=(71, 85, 105), font=font(17))
    d.text((610, 230), "• Đỉnh của parabol", fill=(71, 85, 105), font=font(17))
    d.text((36, 510), "Nguồn ảnh: Wikimedia Commons (CC0)", fill=(100, 116, 139), font=font(14))
    img.save(IMAGES / "parabola-question.png")


def main():
    draw_parabola_and_tangent()
    draw_unit_circle()
    draw_photo_question("Hình ảnh nào dưới đây là Vịnh Hạ Long?", "ha-long-question.jpg")
    draw_parabola_question()
    for p in sorted(IMAGES.iterdir()):
        with Image.open(p) as im:
            print(f"{p.name}: {im.size} {im.format} {p.stat().st_size} bytes")


if __name__ == "__main__":
    main()
