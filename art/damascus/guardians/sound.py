"""The sounds of the guardians, made from our own sounds, wind and fire. sound.py SOUNDS OUT WHO (phoenix, shark, dragon, fox or brief)"""
import sys, wave
import numpy as np
d, out, who = sys.argv[1:]; R = 44100; N = int(R*2.8); o = np.zeros(N); rnd = np.random.default_rng(4); t = np.arange(N)/R
def rd(n):
    w = wave.open(f"{d}/{n}.wav"); return np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(float)/32768
def band(x, lo, hi):
    f = np.fft.rfft(x); h = np.fft.rfftfreq(len(x), 1/R); return np.fft.irfft(f/(1+(h/hi)**4)/(1+(lo/np.maximum(h, 1))**4), len(x))
def n(x): return x/np.abs(x).max()
def slower(x, k): return np.interp(np.arange(0, len(x)-1, 1/k), np.arange(len(x)), x)
def put(x, at, g): a = int(at*R); x = x[:N-a]; o[a:a+len(x)] += x*g
noise = rnd.standard_normal(N)
def sweep(m, w, g, lo, hi): o[:] += n(band(noise, lo, hi)*np.exp(-((t-m)/w)**2))*g
def hit(at, g, k=2.2): put(n(band(slower(rd("cutin/slam"), k), 30, 240)), at, g)
def glass(at, g, k=1.35): put(n(band(slower(rd("cutin/shatter"), k), 900, 7000)), at, g)
def drops(at, long, many, g):
    for a in at + rnd.random(many)**1.6*long:
        f = rnd.uniform(700, 2600); L = int(R*rnd.uniform(.02, .06)); x = np.arange(L)/R; put(np.sin(2*np.pi*(f*x + f*4*x*x))*np.hanning(L), a, rnd.uniform(.3, 1)*g)
def roar(at, g, k, lo, hi): x = n(band(slower(rd("hunt/roar"), k), lo, hi)); put(x*np.clip((1.15*R-np.arange(len(x)))/(.4*R), 0, 1), at, g)
if who == "shark":
    hit(.10, .8); sweep(.22, .12, .60, 300, 3500); sweep(.45, .30, .35, 120, 900); drops(.18, .9, 40, .05)
    roar(1.02, .42, 1.25, 45, 700); hit(2.10, 1.0, 1.8); sweep(2.18, .13, .85, 250, 4500); sweep(2.38, .20, .40, 100, 900); drops(2.15, .5, 50, .06)
elif who == "phoenix":
    put(n(band(slower(rd("cutin/slam"), 2.2), 30, 240)), .08, .9)
    sweep(.24, .16, .45, 180, 1100); sweep(.72, .17, .60, 250, 1900); sweep(.80, .22, .45, 90, 420); sweep(1.42, .20, .20, 160, 800); sweep(2.25, .24, .42, 400, 3200)
    fire = band(noise, 60, 420)*np.clip(t/.25, 0, 1); o += n(fire)*.16
    for a in rnd.uniform(.1, 2.5, 46): put(rnd.standard_normal(int(R*.004))*np.linspace(1, 0, int(R*.004)), a, rnd.uniform(.02, .07))
    put(n(band(slower(rd("cutin/shatter"), 1.35), 900, 7000))*1.0, 2.04, .28)
elif who == "brief":
    hit(.04, .55); sweep(.22, .13, .6, 220, 1700); sweep(.62, .16, .4, 400, 3200); glass(.72, .14)
    for i, f in enumerate((523.25, 783.99)): x = np.arange(int(R*.6))/R; put(np.sin(2*np.pi*f*x)*np.exp(-x*6)*np.clip(x/.01, 0, 1), .30+.05*i, .10)
    N = int(R*1.1); o = o[:N]*np.clip((1.08-t[:N])/.2, 0, 1); t = t[:N]
elif who == "dragon":
    hit(.06, .8, 2.6); o[:] += n(band(noise, 50, 260)*np.clip(t/.2, 0, 1)*np.clip((1.3-t)/.4, 0, 1))*.45
    for i in range(16): glass(.10+.068*i, .05+.004*i, .8)
    roar(1.12, .95, 1.12, 40, 2600); sweep(2.12, .22, .60, 140, 1700); sweep(2.45, .20, .35, 300, 2600)
else:
    hit(.08, .7); sweep(.20, .14, .40, 200, 1500)
    for i in range(5): sweep(.46+.09*i, .055, .22+.03*i, 350+90*i, 2600)
    for i, f in enumerate((523.25, 622.25, 783.99)): x = np.arange(int(R*1.1))/R; put(np.sin(2*np.pi*f*x)*np.exp(-x*3.4)*np.clip(x/.01, 0, 1), 1.38+.05*i, .10)
    glass(2.04, .28); sweep(2.24, .24, .45, 500, 3600)
o = o*np.clip(t/.01, 0, 1)*np.clip((2.78-t)/.30, 0, 1); o = np.tanh(o*1.1); o = o/np.abs(o).max()*.85
w = wave.open(out, "wb"); w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes((o*32767).astype(np.int16).tobytes()); w.close()
