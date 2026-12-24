"""Packs a short video as one file of JPEG pictures, for View.ui.Movie.

python3 pack_movie.py in.mp4 out.reel [width] [quality]
The file: frames per second, number of pictures, the size of each, then the pictures.
"""
import pathlib
import struct
import subprocess
import sys
import tempfile

source, target = sys.argv[1:3]
width = sys.argv[3] if len(sys.argv) > 3 else "1280"
quality = sys.argv[4] if len(sys.argv) > 4 else "6"
with tempfile.TemporaryDirectory() as folder:
    subprocess.run(["ffmpeg", "-v", "error", "-i", source, "-r", "24", "-vf", f"scale={width}:-2",
                    "-q:v", quality, f"{folder}/%04d.jpg"], check=True)
    pictures = [p.read_bytes() for p in sorted(pathlib.Path(folder).glob("*.jpg"))]
with open(target, "wb") as out:
    out.write(struct.pack(">ii", 24, len(pictures)))
    out.write(struct.pack(f">{len(pictures)}i", *map(len, pictures)))
    out.writelines(pictures)
print(len(pictures), "pictures")
