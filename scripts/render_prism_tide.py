from PIL import Image,ImageDraw
import numpy as np
from pathlib import Path
W,H=320,224
N=40
TAU=np.pi*2
x,y=np.meshgrid(np.linspace(-1.40,1.40,W,dtype=np.float32),np.linspace(-1,1,H,dtype=np.float32))
colors=np.array([[255,79,163],[255,216,77],[88,245,255],[140,92,255]],dtype=np.float32)/255
base=np.array([22,12,38],dtype=np.float32)/255
rng=np.random.default_rng(1403)
grain=rng.normal(0,.0025,(H,W)).astype(np.float32)
def pal(q):
 q=np.clip(q,0,1)
 z=q*3
 k=np.minimum(z.astype(int),2); f=(z-k)[...,None]
 return colors[k]*(1-f)+colors[k+1]*f
def wave(t):
 # Interference in a partially reflective liquid crystal field. All temporal
 # frequencies integral so both the wave and its derivatives wrap cleanly.
 X=x+0.11*np.sin(y*2.5+t)
 Y=y+0.12*np.cos(x*2.5-t)
 h=.099*np.sin(8.3*X+5.5*Y+t)+.092*np.sin(-5.2*X+9.1*Y-t)+.063*np.sin(13.2*X-2.3*Y+2*t)+.047*np.sin(3.8*X+15.5*Y-2*t)
 h+=.083*np.sin(7.1*np.sqrt((X+.76)**2+(Y-.14)**2+.12)-t)
 hy,hx=np.gradient(h,2/(H-1),2.8/(W-1))
 # Fresnel-inspired light reflection and refracted colored illumination.
 nx=-hx*.68; ny=-hy*.68; nz=np.ones_like(nx)
 ln=np.sqrt(nx*nx+ny*ny+nz*nz);nx/=ln;ny/=ln;nz/=ln
 # Reflected environment coordinates for long, soft studio light panels.
 rx=2*nx*nz; ry=2*ny*nz
 q=(x/1.4+y+2)*.25 + .10*rx + .065*np.sin(ry*3+x*1.2)
 col=pal(q)
 # Sculpt soft rainbow body and thin brighter caustics.
 body=.315+.25*(1-nz)+.063*np.sin(h*7)
 light1=np.exp(-((rx+.31+.12*np.sin(ry*4))/.20)**2)*np.exp(-((ry+.15)/.83)**4)
 light2=np.exp(-((ry-.41+.10*np.cos(rx*3.5))/.125)**2)*np.exp(-((rx-.1)/.85)**4)
 fine1=np.exp(-((rx+.31+.12*np.sin(ry*4))/.045)**2)*np.exp(-((ry+.15)/.78)**4)
 fine2=np.exp(-((ry-.41+.10*np.cos(rx*3.5))/.038)**2)*np.exp(-((rx-.1)/.82)**4)
 # Spectral line highlights follow the actual preset hues with slight spectral separation.
 sp1=pal(q+.14);sp2=pal(q-.13)
 rgb=base+col*body[...,None]
 rgb+=.18*sp1*light1[...,None]+.20*sp2*light2[...,None]
 rgb+=.23*sp1*fine1[...,None]+.21*sp2*fine2[...,None]
 rgb+=.08*(fine1+fine2)[...,None]
 # Gentle vignette and stable fine noise. Avoid flashing or moving grain.
 edge=np.clip(1-.12*(x*x/1.96+y*y),.72,1)
 rgb=rgb*edge[...,None]+grain[...,None]
 rgb=rgb.mean(axis=2,keepdims=True)+(rgb-rgb.mean(axis=2,keepdims=True))*1.29
 return Image.fromarray(np.uint8(np.clip(rgb*255,0,255)))
frames=[wave(TAU*i/N) for i in range(N)]
# Build one consistent palette across the loop (no per-frame palette flicker).
sample=Image.new('RGB',(W,H*8))
for j,i in enumerate(range(0,N,5)):sample.paste(frames[i],(0,j*H))
palette=sample.quantize(64,method=Image.Quantize.MEDIANCUT)
quant=[a.quantize(palette=palette,dither=Image.Dither.NONE) for a in frames]
quant[0].save('Keywi-Prism-Tide.gif',save_all=True,append_images=quant[1:],duration=100,loop=0,optimize=True,disposal=1)
grid=Image.new('RGB',(W*2,H*2))
for j,i in enumerate([0,10,20,30]):grid.paste(frames[i],((j%2)*W,(j//2)*H))
grid.save('prism-sheet.jpg',quality=94)
frames[0].save('Keywi-Prism-Tide.png')
