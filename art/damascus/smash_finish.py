"""Makes the pictures of the smash ready for the game. smash_finish.py RENDERS OUT
The empty sides are cut off; places.properties holds where each picture lies in the scene."""
import glob
import os
import sys
import numpy as np
from PIL import Image, ImageFilter

src, out = sys.argv[1:3]
os.makedirs(out, exist_ok=True)
places = []


def cel(a, steps, color):
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    k = lum * steps
    f = np.clip((k - np.floor(k) - 0.5) / 0.4 + 0.5, 0, 1)
    a = a * (0.45 * lum + 0.55 * (np.floor(k) + f) / steps) / np.maximum(lum, 1e-4)
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    return np.clip(lum + (a - lum) * color, 0, 1)


for file in sorted(glob.glob(os.path.join(src, "*.png"))):
    name = os.path.basename(file)[:-4]
    if name == "back":
        a = cel(np.asarray(Image.open(file).convert("RGB"), np.float32) / 255, 8, 1.1) * 0.8
        Image.fromarray((a * 255).astype(np.uint8)).save(os.path.join(out, "back.jpg"), quality=88)
        continue
    if name.startswith("break"):
        name = name[:-2] + str(int(name[-2:]))
    im = Image.open(file).convert("RGBA")
    a = np.asarray(im, np.float32) / 255
    alpha, rgb = a[..., 3:], cel(np.clip(a[..., :3] * 1.25, 0, 1), 6, 1.3)
    shape = Image.fromarray((alpha[..., 0] * 255).astype(np.uint8))
    line = np.asarray(shape.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(0.8)), np.float32)[..., None] / 255
    whole = np.maximum(line, alpha)
    rgb = rgb * alpha + 0.012 * (1 - alpha)
    im = Image.fromarray((np.clip(np.concatenate([rgb, whole], 2), 0, 1) * 255 + 0.5).astype(np.uint8))
    x0, y0, x1, y1 = Image.fromarray((np.asarray(im)[..., 3] > 6).astype(np.uint8) * 255).getbbox()
    cut = Image.new("RGBA", (x1 - x0, y1 - y0 + 1))
    cut.paste(im.crop((x0, y0, x1, y1)), (0, 1))
    places.append(f"{name}={x0},{y0}")
    cut.save(os.path.join(out, name + ".png"), optimize=True)

with open(os.path.join(out, "places.properties"), "w") as file:
    file.write("# where each picture lies in the smash scene: left,top\n" + "\n".join(sorted(places)) + "\n")
