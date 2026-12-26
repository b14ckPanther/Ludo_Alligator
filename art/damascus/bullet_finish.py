"""Makes the pictures of the slow moment ready for the game. bullet_finish.py RENDERS OUT
The same look as the smash (smash_finish.py); every picture of a piece has its own 255 colors, so the files stay small."""
import glob
import os
import sys
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from PIL import Image, ImageFilter


def cel(a, steps, color):
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    k = lum * steps
    f = np.clip((k - np.floor(k) - 0.5) / 0.4 + 0.5, 0, 1)
    a = a * (0.45 * lum + 0.55 * (np.floor(k) + f) / steps) / np.maximum(lum, 1e-4)
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    return np.clip(lum + (a - lum) * color, 0, 1)


def finish(job):
    file, out = job
    name, number = os.path.basename(file)[:-4].rsplit("-", 1)
    name = f"{name}-{int(number)}"
    if name.startswith("back"):
        a = cel(np.asarray(Image.open(file).convert("RGB"), np.float32) / 255, 8, 1.1) * 0.8
        Image.fromarray((a * 255).astype(np.uint8)).save(os.path.join(out, name + ".jpg"), quality=84)
        return None
    a = np.asarray(Image.open(file).convert("RGBA"), np.float32) / 255
    alpha, rgb = a[..., 3:], cel(np.clip(a[..., :3] * 1.25, 0, 1), 6, 1.3)
    shape = Image.fromarray((alpha[..., 0] * 255).astype(np.uint8))
    line = np.asarray(shape.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(0.8)), np.float32)[..., None] / 255
    rgb = rgb * alpha + 0.012 * (1 - alpha)
    im = Image.fromarray((np.clip(np.concatenate([rgb, np.maximum(line, alpha)], 2), 0, 1) * 255 + 0.5).astype(np.uint8))
    box = Image.fromarray((np.asarray(im)[..., 3] > 6).astype(np.uint8) * 255).getbbox()
    im.crop(box).quantize(255, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(os.path.join(out, name + ".png"), optimize=True)
    return f"{name}={box[0]},{box[1]}"


if __name__ == "__main__":
    src, out = sys.argv[1:3]
    os.makedirs(out, exist_ok=True)
    with ProcessPoolExecutor(4) as pool:
        places = [p for p in pool.map(finish, [(f, out) for f in sorted(glob.glob(os.path.join(src, "*.png")))]) if p]
    with open(os.path.join(out, "places.properties"), "w") as file:
        file.write("# where each picture lies in the scene: left,top\n" + "\n".join(sorted(places)) + "\n")
