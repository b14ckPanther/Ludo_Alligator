"""Small pictures of the three boards for the setup screen. setup_boards.py RESOURCES_DAMASCUS"""
import os
import sys
from PIL import Image, ImageFilter

folder = sys.argv[1]
os.makedirs(os.path.join(folder, "setup"), exist_ok=True)
for side, level in ((15, "easy"), (17, "medium"), (19, "hard")):
    img = Image.open(os.path.join(folder, "board-%d-normal.jpg" % side)).convert("RGB")
    print(level, img.size)
    img = img.resize((720, round(img.height * 720 / img.width)), Image.LANCZOS)
    img.filter(ImageFilter.UnsharpMask(1, 50, 2)).save(os.path.join(folder, "setup", level + ".jpg"), quality=88)
