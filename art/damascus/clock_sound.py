"""The sound of time turning back: ticks that get faster, air that is sucked in, and one stroke of a brass bell.

python clock_sound.py OUT.wav
"""
import sys
import wave

import numpy as np

RATE = 44100
SECONDS = 3.0
rng = np.random.default_rng(29)
t = np.arange(int(RATE * SECONDS)) / RATE
out = np.zeros((len(t), 2))


def add(at, sound, gain, pan=0.0):
    a = int(at * RATE)
    n = min(len(sound), len(out) - a)
    out[a:a + n, 0] += sound[:n] * gain * (1 - max(0, pan))
    out[a:a + n, 1] += sound[:n] * gain * (1 + min(0, pan))


def tick(pitch):
    n = np.arange(int(RATE * 0.06)) / RATE
    wood = np.sin(2 * np.pi * pitch * n) * np.exp(-n * 95)
    metal = np.sin(2 * np.pi * pitch * 2.76 * n) * np.exp(-n * 140) * 0.5
    snap = rng.standard_normal(len(n)) * np.exp(-n * 900) * 0.6
    return wood + metal + snap


at, gap, i = 0.10, 0.21, 0
while at < 2.0:
    add(at, tick(1900 if i % 2 else 1450), 0.32, 0.35 if i % 2 else -0.35)
    at += gap
    gap = max(0.05, gap * 0.88)
    i += 1

air = np.fft.rfft(rng.standard_normal(len(t)))
hz = np.fft.rfftfreq(len(t), 1 / RATE)
low, high = (np.fft.irfft(air * np.exp(-((np.log(hz + 1) - np.log(c)) / 0.55) ** 2), len(t)) for c in (320, 1500))
rise = np.clip((t - 0.35) / 1.65, 0, 1)
swell = np.where(t < 2.0, rise ** 2.4, np.exp(-(t - 2.0) * 26))
wind = low / np.abs(low).max() * (1 - rise) + high / np.abs(high).max() * rise
add(0, wind * swell, 0.5)

n = np.arange(int(RATE * 1.0)) / RATE
bell = sum(a * np.sin(2 * np.pi * f * n) * np.exp(-n * d)
           for f, a, d in ((392, 1, 3.2), (784, 0.5, 4.5), (1082, 0.35, 6), (1568, 0.2, 8)))
add(2.0, bell * np.minimum(1, n * 400), 0.30)
out *= np.minimum(1, (SECONDS - t) / 0.12)[:, None]
out *= 0.8 / np.abs(out).max()
with wave.open(sys.argv[1], "wb") as f:
    f.setnchannels(2)
    f.setsampwidth(2)
    f.setframerate(RATE)
    f.writeframes((out * 32767).astype("<i2").tobytes())
