"""Packs the pictures of a guardian for the game. finish.py PICTURES OUT COLOR"""
import os, sys
from PIL import Image
pictures, out, color = sys.argv[1:]
for i, f in enumerate(sorted(f for f in os.listdir(pictures) if f.endswith(".png"))):
    Image.open(os.path.join(pictures, f)).convert("RGB").save(os.path.join(out, "%s-%d.jpg" % (color, i)), quality=80, optimize=True)
