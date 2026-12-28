"""The sound of the opening flight, made of filtered noise: python3 flight_sound.py out.wav"""
import sys
import wave

import numpy as np

RATE, SECONDS = 44100, 4.5
N = int(RATE * SECONDS)
t = np.arange(N) / RATE
noise = np.random.default_rng(7)


def band(low, high):
    """Noise between two pitches, with soft borders."""
    f = np.fft.rfftfreq(N, 1 / RATE)
    s = np.fft.rfft(noise.standard_normal(N))
    s *= 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4) / np.sqrt(np.maximum(f, 40))
    x = np.fft.irfft(s, N)
    return x / np.abs(x).max()


def bump(at, before, after):
    """Louder until a moment, then quieter: something goes past."""
    d = t - at
    return np.exp(-(d / np.where(d < 0, before, after)) ** 2)


wind = band(90, 500) * (0.30 + 0.10 * np.sin(2 * np.pi * 0.7 * t)) * bump(2.0, 2.2, 1.6)
out = wind
# when something goes past the camera, how near it is, how bright it sounds: lantern, blue pieces, yellow piece, the way up
for at, near, low, high in ((0.52, 0.75, 180, 1500), (1.40, 0.70, 250, 2300), (2.45, 1.0, 220, 2000), (3.2, 0.55, 120, 900)):
    slow = 2.0 if at > 3 else 1
    out = out + near * band(low, high) * bump(at, 0.20 * slow, 0.13 * slow)
    out = out + near * 0.35 * band(high, high * 2.2) * bump(at, 0.08 * slow, 0.06 * slow)
# the camera comes to rest over the wooden table
d = np.maximum(t - 4.12, 0)
out = out + (t >= 4.12) * 0.30 * np.exp(-d * 16) * (np.sin(2 * np.pi * 92 * d) + 0.4 * np.sin(2 * np.pi * 171 * d))
out *= np.clip(t / 0.15, 0, 1) * np.clip((SECONDS - t) / 0.12, 0, 1)
out *= 0.6 / np.abs(out).max()
with wave.open(sys.argv[1], "wb") as f:
    f.setparams((1, 2, RATE, 0, "NONE", ""))
    f.writeframes((out * 32767).astype("<i2").tobytes())
