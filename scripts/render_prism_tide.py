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
def wave(t, dark=False):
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
 q=(x/1.4+y+2)*.25 + (.21 if dark else .10)*rx + .065*np.sin(ry*3+x*1.2)
 col=pal(q)
 # Sculpt soft rainbow body and thin brighter caustics.
 body=(.055+.11*(1-nz)+.024*np.sin(h*7)) if dark else (.61+.22*(1-nz)+.065*np.sin(h*7))
 light1=np.exp(-((rx+.31+.12*np.sin(ry*4))/.20)**2)*np.exp(-((ry+.15)/.83)**4)
 light2=np.exp(-((ry-.41+.10*np.cos(rx*3.5))/.125)**2)*np.exp(-((rx-.1)/.85)**4)
 fine1=np.exp(-((rx+.31+.12*np.sin(ry*4))/.045)**2)*np.exp(-((ry+.15)/.78)**4)
 fine2=np.exp(-((ry-.41+.10*np.cos(rx*3.5))/.038)**2)*np.exp(-((rx-.1)/.82)**4)
 # Spectral line highlights follow the actual preset hues with slight spectral separation.
 sp1=pal(q+.14);sp2=pal(q-.13)
 rgb=(np.array([4,3,10])/255 if dark else np.array([26,20,34])/255)+col*body[...,None]
 rgb+=(.26 if dark else .19)*sp1*light1[...,None]+(.27 if dark else .20)*sp2*light2[...,None]
 rgb+=(.44 if dark else .20)*sp1*fine1[...,None]+(.43 if dark else .19)*sp2*fine2[...,None]
 rgb+=(.07 if dark else .12)*(fine1+fine2)[...,None]
 # Gentle vignette and stable fine noise. Avoid flashing or moving grain.
 edge=np.clip(1-.12*(x*x/1.96+y*y),.72,1)
 rgb=rgb*edge[...,None]+grain[...,None]
 rgb=rgb.mean(axis=2,keepdims=True)+(rgb-rgb.mean(axis=2,keepdims=True))*(1.38 if dark else 1.14)
 return Image.fromarray(np.uint8(np.clip(rgb*255,0,255)))
def oil_wave(t):
 # Original perspective ripple field, closer to black oil than glass cells.
 # Use a compressed distant horizon, larger viscous ripples toward the viewer.
 depth=(y+1.0)*.5
 X=x/(.62+.74*depth)
 Y=-2.25*np.log(1.88-depth)
 Q=X+.16*np.sin(Y*2.8+t)
 R=Y+.11*np.sin(X*4.0-t)
 h=.13*np.sin(7.1*Q+9.2*R+t)+.10*np.sin(5.8*Q-10.6*R-t)
 h+=.056*np.sin(13.6*Q+4.4*R+2*t)+.071*np.sin(2.8*Q+13.2*R-2*t)
 h+=.092*np.sin(12.4*np.sqrt((Q+.38)**2+(R+.61)**2+.06)-t)
 hy,hx=np.gradient(h,2/(H-1),2.8/(W-1))
 nx=-hx*.43;ny=-hy*.34;nz=np.ones_like(nx)
 norm=np.sqrt(nx*nx+ny*ny+nz*nz);nx/=norm;ny/=norm;nz/=norm
 # A low grazing viewpoint and elongated reflected panels.
 vx=.08;vy=-.84;vz=.536
 dot=nx*vx+ny*vy+nz*vz
 rx=2*nx*dot-vx;ry=2*ny*dot-vy;rz=2*nz*dot-vz
 # Reflect irregular broad, colored patches rather than tracing thin contour lines.
 film=.5+.5*np.sin(9.4*h+2.6*rx+2.1*ry+1.15*X+.45*np.sin(R*4+t))
 film2=.5+.5*np.cos(7.3*h-2.4*rx+3.1*rz+1.25*R-t)
 c1=pal(film);c2=pal(film2)
 panel1=np.exp(-((rx-.08+.26*np.sin(ry*4.4))/.45)**2-((rz-.10+.12*np.cos(rx*5))/.37)**2)
 panel2=np.exp(-((ry-.68+.10*np.sin(rx*4))/.43)**2-((rz+.37)/.30)**2)
 # Raised lobes reflect wider ribbons; dark troughs remain black.
 grazing=(1-np.clip(dot,0,1))**2
 lobes=np.clip(.18+.77*grazing+.24*np.sin(h*9),0,1)
 rgb=np.array([3,3,9])/255
 rgb=rgb+(.027+.09*lobes[...,None])*c1
 rgb+=.77*c1*(panel1*lobes)[...,None]+.41*c2*(panel2*lobes)[...,None]
 # A blue/mauve soft studio sheen, diffuse and shifting, no white border.
 sheen=np.exp(-((rz-.19)/.29)**2)*np.exp(-((rx+.57)/.23)**2)
 rgb+=.16*pal(.60+.28*np.sin(4*ry+t))*sheen[...,None]
 rgb*=np.clip(.70+.38*depth,.66,1.0)[...,None]
 rgb=rgb.mean(axis=2,keepdims=True)+(rgb-rgb.mean(axis=2,keepdims=True))*1.46
 rgb+=grain[...,None]*.25
 return Image.fromarray(np.uint8(np.clip(rgb*255,0,255)))

def render(name,dark=False):
 frames=[oil_wave(TAU*i/N) if dark else wave(TAU*i/N) for i in range(N)]
 sample=Image.new('RGB',(W,H*8))
 for j,i in enumerate(range(0,N,5)):sample.paste(frames[i],(0,j*H))
 palette=sample.quantize(64,method=Image.Quantize.MEDIANCUT)
 quant=[a.quantize(palette=palette,dither=Image.Dither.NONE) for a in frames]
 quant[0].save(name+'.gif',save_all=True,append_images=quant[1:],duration=100,loop=0,optimize=True,disposal=1)
 frames[0].save(name+'.png')
 return frames

if __name__=='__main__':
 bright=render('Keywi-Prism-Tide')
 dark=render('Keywi-Obsidian-Tide',True)
 grid=Image.new('RGB',(W*3,H*2))
 for j,i in enumerate([0,13,26]):
  grid.paste(bright[i],(j*W,0))
  grid.paste(dark[i],(j*W,H))
 grid.save('prism-sheet.jpg',quality=94)
