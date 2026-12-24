"""Makes the many small pictures of the dice and the breaking pieces smaller: 256 colors with soft edges.

python3 squeeze.py picture.png [more.png ...]
"""
import sys
from PIL import Image

for path in sys.argv[1:]:
    picture = Image.open(path)
    if picture.mode != "P":
        picture.convert("RGBA").quantize(256, method=Image.Quantize.FASTOCTREE,
                                         dither=Image.Dither.FLOYDSTEINBERG).save(path, optimize=True)
