"""Lays the rendered boards on their painted tables. pack_boards.py RAW_DIR ROOMS_DIR RESOURCES_DAMASCUS

Every board gets one picture of its room, and one of the board for each of the three sizes. The second kind
only holds the part of the room the board covers. ROOMS_DIR: sunset.png and coffeehouse.png.
"""
import os, sys
from PIL import Image, ImageFilter
from finish import finish

raw, rooms, res = sys.argv[1:4]
W, H = 3200, 2000
EDGE = 0.315                                    # where the far edge of the table is for the camera of scene.py
# where it is in the painting, and how much of the left is cut off, so the side panel does not hide the alligator
LOOKS = {"sunset": (0.405, 0.22), "coffeehouse": (0.359, 0)}
PART = (0, 600, 2560, 2000)                     # the part of the picture with the board, as in DamascusArt


def room(name, edge, cut):
    """The painting with the table edge in the right place. The table below it is stretched a little."""
    img = Image.open(os.path.join(rooms, name + ".png")).convert("RGB")
    img = img.crop((round(img.width * cut), 0, img.width, img.height))
    high = round(img.height * W / img.width)
    img = img.resize((W, high), Image.LANCZOS)
    top, want = round(edge * high), round(EDGE * H)
    out = Image.new("RGB", (W, H))
    if top >= want:
        out.paste(img.crop((0, top - want, W, top)), (0, 0))
    else:
        out.paste(img.crop((0, 0, W, top)).resize((W, want), Image.LANCZOS), (0, 0))
    out.paste(img.crop((0, top, W, high)).resize((W, H - want), Image.LANCZOS), (0, want))
    return out


for name, (edge, cut) in LOOKS.items():
    table = room(name, edge, cut)
    table.resize((2400, 1500), Image.LANCZOS).save(os.path.join(res, "room-%s.jpg" % name), quality=86)
    for n, level in ((15, "easy"), (17, "medium"), (19, "hard")):
        path = os.path.join(raw, "%s-%d-normal.png" % (name, n))
        drawn = Image.open(path).convert("RGBA")
        flat, done = path + ".flat.png", path + ".done.png"
        drawn.convert("RGB").save(flat)
        finish(flat, os.path.join(raw, "ink-%s-%d-normal.png" % (name, n)), done)
        whole = table.copy()
        whole.paste(Image.open(done).convert("RGB"), (0, 0), drawn.split()[3])
        whole.crop(PART).save(os.path.join(res, "%s-%d.jpg" % (name, n)), quality=84)
        small = whole.resize((720, 450), Image.LANCZOS).filter(ImageFilter.UnsharpMask(1, 50, 2))
        small.save(os.path.join(res, "setup", "%s-%s.jpg" % (name, level)), quality=82)
        os.remove(flat)
        os.remove(done)
