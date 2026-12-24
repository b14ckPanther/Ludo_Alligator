"""Finishes all the renders and puts them into the game's resources. pack.py RAW_DIR RESOURCE_DIR"""
import glob, os, sys
import numpy as np
from PIL import Image, ImageDraw
from finish import finish, finish_sprite

raw, res = sys.argv[1:3]
CORNERS = (0.131548, 0.349064, 0.598453, 0.349064, 0.697024, 0.916814, 0.032976, 0.916814)   # printed by scene.py


def only_squares(path, n):
    """The other kinds of squares are only used square by square, so the rest of the picture can go."""
    img = Image.open(path)
    w, h = img.size
    rows, right = [], []
    for (u, v), i in zip(((0, 0), (n, 0), (n, n), (0, n)), range(0, 8, 2)):
        x, y = CORNERS[i] * w, CORNERS[i + 1] * h
        rows += [[u, v, 1, 0, 0, 0, -u * x, -v * x], [0, 0, 0, u, v, 1, -u * y, -v * y]]
        right += [x, y]
    m = np.linalg.solve(np.array(rows), np.array(right))

    def at(u, v):
        k = m[6] * u + m[7] * v + 1
        return (m[0] * u + m[1] * v + m[2]) / k, (m[3] * u + m[4] * v + m[5]) / k

    def area(a, b, c, d):
        return [at(a, b), at(c, b), at(c, d), at(a, d)]
    mask = Image.new("L", img.size, 0)
    draw = ImageDraw.Draw(mask)
    draw.polygon(area(-0.1, -0.1, n + 0.1, n + 0.1), fill=255)
    off = (n - 15) // 2
    for x, y in ((off, off), (off + 9, off), (off, off + 9), (off + 9, off + 9)):
        draw.polygon(area(x + 0.2, y + 0.2, x + 5.8, y + 5.8), fill=0)
    black = Image.new("RGB", img.size)
    black.paste(img, (0, 0), mask)
    black.save(path, quality=86, subsampling=0)

for path in sorted(glob.glob(os.path.join(raw, "board-*.png"))):
    name = os.path.basename(path)[:-4]
    finish(path, path.replace("board-", "ink-"), os.path.join(res, name + ".jpg"), 88)
    if not name.endswith("normal"):
        only_squares(os.path.join(res, name + ".jpg"), int(name.split("-")[1]))
for path in sorted(glob.glob(os.path.join(raw, "*-ink.png"))):
    name = os.path.basename(path)[:-8]
    out = os.path.join(res, name + ".png")
    finish_sprite(os.path.join(raw, name + ".png"), path, out)
print(sum(os.path.getsize(p) for p in glob.glob(os.path.join(res, "*"))) // 1024, "KB")
