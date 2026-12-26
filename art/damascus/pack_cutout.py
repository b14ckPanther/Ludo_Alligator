"""Packs a video drawn on flat magenta as a film without a background, for View.ui.Movie.cutOut.

python3 pack_cutout.py in.mp4 out.reel [quality]      (needs numpy and pillow)
Every picture is twice as high: the drawing, and under it in grey how much of it is seen.
"""
import io
import struct
import subprocess
import sys

import numpy as np
from PIL import Image

W, H = 1280, 720
source, target = sys.argv[1:3]
quality = int(sys.argv[3]) if len(sys.argv) > 3 else 72
raw = subprocess.run(["ffmpeg", "-v", "error", "-i", source, "-r", "24", "-vf", f"scale={W}:{H}", "-f", "rawvideo",
                      "-pix_fmt", "rgb24", "-"], check=True, capture_output=True).stdout
pictures = []
for at in range(0, len(raw), W * H * 3):
    rgb = np.frombuffer(raw[at:at + W * H * 3], np.uint8).reshape(H, W, 3).astype(float)
    pink = np.minimum(rgb[..., 0], rgb[..., 2]) - rgb[..., 1]
    seen = 1 - np.clip((pink - 30) / 130, 0, 1)
    # what is left of the magenta at the edges goes
    spill = np.clip(pink, 0, None)
    rgb[..., 0] -= spill
    rgb[..., 2] -= spill
    both = np.zeros((2 * H, W, 3))
    both[:H] = rgb * (seen > 0)[..., None]
    both[H:] = (seen * 255)[..., None]
    out = io.BytesIO()
    Image.fromarray(both.clip(0, 255).astype(np.uint8)).save(out, "JPEG", quality=quality, optimize=True)
    pictures.append(out.getvalue())
with open(target, "wb") as out:
    out.write(struct.pack(">ii", 24, len(pictures)))
    out.write(struct.pack(f">{len(pictures)}i", *map(len, pictures)))
    out.writelines(pictures)
print(len(pictures), "pictures", sum(map(len, pictures)) // 1000, "kB")
