from PIL import Image,ImageDraw,ImageFilter,ImageFont
import numpy as np
from pathlib import Path
rng=np.random.default_rng(2401)
W,H=640,448
yy,xx=np.meshgrid(np.linspace(0,1,H),np.linspace(0,1,W),indexing='ij')
fine=rng.uniform(1.0,4.0,(H,W))
cloud=rng.normal(0,1,(14,20))
coarse=np.asarray(Image.fromarray((np.clip(cloud,-2.5,2.5)*35+128).astype(np.uint8)).resize((W,H),Image.Resampling.BICUBIC),dtype=float)
shade=2.5*(.5-yy)+.8*np.cos((xx-.25)*np.pi)+fine+(coarse-128)*.014
rgb=np.uint8(np.clip(np.array([48,52,61],dtype=float)[None,None,:]+shade[...,None],0,255))
im=Image.fromarray(rgb)
im.save('Keywi-Graphite-Mist.png',optimize=True)
# Light tool-page counterpart uses the same subtle grain field.
light_rgb=np.uint8(np.clip(np.array([225,229,235],dtype=float)[None,None,:] + (shade-3.4)[...,None],0,255))
Image.fromarray(light_rgb).save('Keywi-Graphite-Pearl.png',optimize=True)
