"""Turns a render into the drawn look: ink lines, harder shadows and a grade. finish.py RENDER INK OUT"""
import sys
import numpy as np
from PIL import Image, ImageFilter


def finish(render, ink, out, quality=90):
    img = Image.open(render).convert("RGB")
    a = np.asarray(img, np.float32) / 255
    drawn = np.asarray(Image.open(ink).convert("RGBA"), np.float32) / 255
    white = max(drawn[..., 0].max(), 1e-6)
    # only the board has lines; everything round it stays as it is
    lines = (1 - drawn[..., 3:] * (1 - drawn[..., :1] / white))
    a *= 0.30 + 0.70 * lines
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    # cel light: brightness gathers in a few steps with soft borders
    steps = 7.0
    k = lum * steps
    f = k - np.floor(k)
    f = np.clip((f - 0.5) / 0.5 + 0.5, 0, 1)
    cel = (np.floor(k) + f) / steps
    a *= (0.45 * lum + 0.55 * cel) / np.maximum(lum, 1e-4)
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    a = lum + (a - lum) * 1.18
    # cold shadows, warm lights
    a += (1 - lum) ** 6 * np.array([-0.004, 0.0, 0.016], np.float32) + lum ** 2 * np.array([0.03, 0.008, -0.03], np.float32)
    a = np.clip(a, 0, 1)
    img = Image.fromarray((a * 255 + 0.5).astype(np.uint8))
    # the light of lanterns and brass spreads a little
    glow = np.asarray(img.filter(ImageFilter.GaussianBlur(img.width / 160)), np.float32) / 255
    glow = np.clip(glow - 0.42, 0, 1) * 0.55
    a = 1 - (1 - a) * (1 - glow)
    Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8)).filter(ImageFilter.UnsharpMask(1.6, 70, 2)).save(out, quality=quality, subsampling=0)


def finish_sprite(render, ink, out):
    """The same look for a cut-out picture (a piece or a die), with a dark line round it."""
    a = np.asarray(Image.open(render).convert("RGBA"), np.float32) / 255
    alpha, a = a[..., 3:], a[..., :3]
    drawn = np.asarray(Image.open(ink).convert("RGBA"), np.float32) / 255
    a *= 1 - 0.8 * drawn[..., 3:] * (1 - drawn[..., :1] / max(drawn[..., 0].max(), 1e-6))
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    k = lum * 6
    f = np.clip((k - np.floor(k) - 0.5) / 0.4 + 0.5, 0, 1)
    a *= (0.4 * lum + 0.6 * (np.floor(k) + f) / 6) / np.maximum(lum, 1e-4)
    lum = (a @ np.array([0.2126, 0.7152, 0.0722], np.float32))[..., None]
    a = np.clip(lum + (a - lum) * 1.25, 0, 1)
    shape = Image.fromarray((alpha[..., 0] * 255).astype(np.uint8))
    line = np.asarray(shape.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(0.8)), np.float32)[..., None] / 255
    whole = np.maximum(line, alpha)
    rgb = a * alpha + np.array([0.02, 0.01, 0.01], np.float32) * (1 - alpha)
    Image.fromarray((np.clip(np.concatenate([rgb, whole], 2), 0, 1) * 255 + 0.5).astype(np.uint8)).save(out)


if __name__ == "__main__":
    (finish_sprite if sys.argv[-1] == "sprite" else finish)(*sys.argv[1:4])
