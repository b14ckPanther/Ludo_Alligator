"""The sound of the slow moment, made from our own slash, slam and shatter: played much slower, and lower."""
import sys, wave
import numpy as np
d,out=sys.argv[1:]
def rd(n):
    w=wave.open(f"{d}/{n}.wav"); return np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(float)/32768
R=44100; N=int(R*2.34); o=np.zeros(N)
def low(x,hz):
    k=np.exp(-2*np.pi*hz/R); y=np.empty_like(x); s=0.0
    for i,v in enumerate(x): s=k*s+(1-k)*v; y[i]=s
    return y
def slower(x,k): return np.interp(np.arange(0,len(x)-1,1/k),np.arange(len(x)),x)
def put(x,t,g):
    a=int(t*R); x=x[:max(0,N-a)]; o[a:a+len(x)]+=x*g
def n(x): return x/np.abs(x).max()
put(n(low(slower(rd("slash"),5),900)),0,0.55)
beat=n(low(slower(rd("slam"),3.2),170))
for t,g in ((0.05,0.8),(0.85,0.55),(1.12,0.4),(1.65,0.65)): put(beat,t,g)
crack=n(rd("shatter")); 
for i,t in enumerate((1.30,1.48,1.62,1.74,1.84,1.90)): put(crack[int(R*0.05*i):][:int(R*0.09)]*np.linspace(1,0,min(int(R*0.09),len(crack)))**2,t,0.12+0.05*i)
t=np.arange(N)/R; o+=0.16*np.sin(2*np.pi*(46*t+4*t*t))*np.clip(t/0.4,0,1)
o*=np.clip((2.32-t)/0.06,0,1); o=np.tanh(o*1.1); o=o/np.abs(o).max()*0.85
w=wave.open(out,"wb"); w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes((o*32767).astype(np.int16).tobytes()); w.close()
