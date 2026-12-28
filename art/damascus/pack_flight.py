"""Packs the pictures of flight.py as one film for View.ui.Movie: python3 pack_flight.py FOLDER out.reel [quality]"""
import io
import pathlib
import struct
import sys

from PIL import Image

folder, target = sys.argv[1:3]
quality = int(sys.argv[3]) if len(sys.argv) > 3 else 65
pictures = []
for p in sorted(pathlib.Path(folder).glob("*.png")):
    out = io.BytesIO()
    Image.open(p).convert("RGB").save(out, "JPEG", quality=quality, optimize=True)
    pictures.append(out.getvalue())
with open(target, "wb") as out:
    out.write(struct.pack(">ii", 24, len(pictures)))
    out.write(struct.pack(f">{len(pictures)}i", *map(len, pictures)))
    out.writelines(pictures)
print(len(pictures), "pictures,", sum(map(len, pictures)) // 1024, "KB")
