"""Tạo ảnh đáp án minh họa từ ảnh.subject đã tải về Wikimedia Commons."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent
IMAGES = ROOT / "images"
FONT = "C:/Windows/Fonts/segoeui.ttf" if Path("C:/Windows/Fonts/segoeui.ttf").exists() else None


def font(size):
    return ImageFont.truetype(FONT, size) if FONT else ImageFont.load_default()


def answer_image(filename: str, text: str, source: str, accent):
    img = Image.new("RGB", (640, 260), (255, 255, 255))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([16, 16, 624, 244], radius=14, fill=(248, 250, 252), outline=(203, 213, 225), width=2)
    d.rectangle([16, 16, 26, 244], fill=accent)
    d.text((48, 42), "Đáp án minh họa", fill=(100, 116, 139), font=font(16))
    d.text((48, 88), text, fill=(15, 23, 42), font=font(30))
    d.text((48, 196), source, fill=(100, 116, 139), font=font(14))
    img.save(IMAGES / filename)


def main():
    answer_image("parabola-roots.png", "x = -1 và x = 4",
                 "Đồ thị: Wikimedia Commons (CC0)", (37, 99, 235))
    answer_image("tangent-slope.png", "Hệ số góc = 2",
                 "Tiếp tuyến y = 2x - 1 tại T(1; 1)", (220, 38, 38))
    answer_image("unit-circle-45.png", "sin 45° = √2/2",
                 "Đường tròn đơn vị: x² + y² = 1", (16, 185, 129))
    for p in sorted(IMAGES.iterdir()):
        print(f"{p.name}: {p.stat().st_size} bytes")


if __name__ == "__main__":
    main()
