"""Makes the layers of the home scene. gate_layers.py EMPTY_GATE MEN_CUT_OUT OUT
The gate without people is one picture, and every man is his own picture, so they can move apart from it."""
import os
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

gate, men, out = sys.argv[1:4]
WIDTH = 2048
img = Image.open(gate).convert("RGB")
k = WIDTH / img.width
size = (WIDTH, round(img.height * k))
sharp = ImageFilter.UnsharpMask(2.2, 70, 2)
img.resize(size, Image.LANCZOS).filter(sharp).save(os.path.join(out, "gate.jpg"), quality=88)

cut = Image.open(men).convert("RGBA")
alpha = np.asarray(cut)[..., 3]
# every man is one shape of its own; each is filled from a point on his chest
mask = Image.fromarray(((alpha > 90) * 255).astype(np.uint8))
shapes = []
for chest in ((636, 400), (764, 430), (936, 430), (1068, 420)):
    one = mask.copy()
    ImageDraw.floodfill(one, chest, 128)
    shapes.append(np.asarray(one) == 128)
for name, shape in zip(("red", "green", "yellow", "blue"), shapes):
    near = Image.fromarray((shape * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(7))
    one = np.asarray(cut).copy()
    one[..., 3] = np.minimum(one[..., 3], np.asarray(near))
    y, x = np.where(shape)
    box = (int(x.min()) - 4, int(y.min()) - 4, int(x.max()) + 5, int(y.max()) + 5)
    man = Image.fromarray(one).crop(box)
    man = man.resize((round(man.width * k), round(man.height * k)), Image.LANCZOS)
    rgb = man.convert("RGB").filter(sharp)
    rgb.putalpha(man.getchannel("A"))
    rgb.save(os.path.join(out, name + ".png"), optimize=True)
    print(name, *("%.5f" % v for v in (box[0] / cut.width, box[1] / cut.height, box[2] / cut.width, box[3] / cut.height)))
