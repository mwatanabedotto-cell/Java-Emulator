"""Genera los PNG del juego de ejemplo (sample/src/main/resources)."""
import math
import os
import sys

from PIL import Image, ImageDraw

out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..", "sample", "src", "main", "resources")
os.makedirs(out, exist_ok=True)

# Nave: 2 fotogramas de 16x16 (llama del motor animada)
ship = Image.new("RGBA", (32, 16), (0, 0, 0, 0))
d = ImageDraw.Draw(ship)
for f in range(2):
    ox = f * 16
    d.polygon([(ox + 8, 1), (ox + 14, 12), (ox + 8, 10), (ox + 2, 12)], fill=(90, 200, 255, 255), outline=(20, 60, 140, 255))
    d.rectangle([ox + 7, 5, ox + 9, 8], fill=(255, 255, 255, 255))
    flame = 14 if f == 0 else 15
    d.polygon([(ox + 6, 11), (ox + 10, 11), (ox + 8, flame)], fill=(255, 160, 40, 255))
ship.save(os.path.join(out, "ship.png"))

# Estrella: 4 fotogramas de 12x12 que "brillan"
star = Image.new("RGBA", (48, 12), (0, 0, 0, 0))
d = ImageDraw.Draw(star)
for f in range(4):
    ox = f * 12
    r_out = 5.5 if f % 2 == 0 else 5.0
    pts = []
    for k in range(10):
        r = r_out if k % 2 == 0 else 2.3
        a = -math.pi / 2 + k * math.pi / 5 + f * 0.15
        pts.append((ox + 6 + r * math.cos(a), 6 + r * math.sin(a)))
    d.polygon(pts, fill=(255, 220 - f * 15, 60, 255), outline=(200, 130, 0, 255))
star.save(os.path.join(out, "star.png"))

# Tiles de fondo 16x16: 1 = espacio, 2 = espacio con estrellita
tiles = Image.new("RGBA", (32, 16), (10, 14, 40, 255))
d = ImageDraw.Draw(tiles)
d.point([(20, 4), (27, 11)], fill=(200, 200, 255, 255))
d.point([(23, 7)], fill=(255, 255, 255, 255))
tiles.save(os.path.join(out, "tiles.png"))

# Icono 24x24
icon = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
d = ImageDraw.Draw(icon)
d.ellipse([1, 1, 22, 22], fill=(43, 87, 151, 255))
icon.alpha_composite(star.crop((0, 0, 12, 12)).resize((16, 16), Image.NEAREST), (4, 4))
icon.save(os.path.join(out, "icon.png"))
print("PNG generados en", os.path.abspath(out))
