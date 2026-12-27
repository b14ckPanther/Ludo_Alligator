"""The sounds of the weather, made of noise: rain and wind that go on without an end, and two thunders.

python weather_sound.py <folder of the sounds>
"""
import sys
import wave

import numpy as np

RATE = 44100
OUT = sys.argv[1]


def band(x, low, high):
    """Only the tones between low and high, with soft ends."""
    f = np.maximum(np.fft.rfftfreq(len(x), 1 / RATE), 1e-6)
    keep = 1 / np.sqrt(1 + (low / f) ** 4) / np.sqrt(1 + (f / high) ** 4)
    return np.fft.irfft(np.fft.rfft(x) * keep, len(x))


def slow(rng, n, seconds):
    """A line that wanders between 0 and 1, one new goal every so many seconds."""
    points = rng.random(int(n / RATE / seconds) + 3)
    at = np.arange(n) / RATE / seconds
    i = at.astype(int)
    k = at - i
    k = k * k * (3 - 2 * k)
    return points[i] * (1 - k) + points[i + 1] * k


def save(name, x, peak):
    x = x / np.abs(x).max() * peak
    with wave.open(f"{OUT}/{name}.wav", "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(RATE)
        f.writeframes((x * 32767).astype("<i2").tobytes())


def carpet(x, fade=1.5):
    """Ends soft on both sides: played one over the other they sound like one long sound."""
    n = int(fade * RATE)
    ramp = np.sin(np.linspace(0, np.pi / 2, n))
    x[:n] *= ramp
    x[-n:] *= ramp[::-1]
    return x


def rain(rng, seconds=9):
    n = int(seconds * RATE)
    x = band(rng.normal(size=n), 500, 7000) * 0.5 + band(rng.normal(size=n), 150, 700) * 0.35
    # single drops on the stone
    for _ in range(int(seconds * 45)):
        at = rng.integers(0, n - 2000)
        t = np.arange(1500) / RATE
        x[at:at + 1500] += np.sin(2 * np.pi * rng.uniform(1400, 4200) * t) * np.exp(-t * 260) * rng.uniform(0.1, 0.6)
    return carpet(x * (0.85 + 0.15 * slow(rng, n, 1.5)))


def wind(rng, low, high, hiss, seconds=9):
    n = int(seconds * RATE)
    gust = 0.35 + 0.65 * slow(rng, n, 1.4)
    x = band(rng.normal(size=n), low, high) * gust + band(rng.normal(size=n), 2500, 8000) * hiss * gust ** 2
    return carpet(x)


def thunder(rng, near, seconds=5.5):
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    x = band(rng.normal(size=n), 28, 140) * np.exp(-t * 0.9) * (0.4 + slow(rng, n, 0.22)) * np.minimum(1, t / 0.05)
    if near:
        x += band(rng.normal(size=n), 200, 3000) * np.exp(-t * 9) * 0.5 * (0.3 + slow(rng, n, 0.03))
    return x * np.minimum(1, (seconds - t) / 1.2)


save("rain", rain(np.random.default_rng(1)), 0.5)
save("wind", wind(np.random.default_rng(2), 90, 480, 0.02), 0.5)
save("sand", wind(np.random.default_rng(3), 140, 800, 0.16), 0.5)
save("thunder-0", thunder(np.random.default_rng(4), True), 0.9)
save("thunder-1", thunder(np.random.default_rng(5), False), 0.9)
