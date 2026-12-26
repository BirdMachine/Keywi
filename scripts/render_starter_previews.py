from PIL import Image,ImageDraw,ImageFont,ImageOps
import numpy as np
W,H=360,265
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',19)
small=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',10)
suggest=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',13)
labels=[['a','n','i'],['h','o','r'],['t','e','s']]
corners=[['v','l','x'],['k','u','m'],['y','w','f']]
def make(bg,file,kind):
 image=ImageOps.fit(Image.open(bg).convert('RGB'),(W,H),Image.Resampling.LANCZOS)
 d=ImageDraw.Draw(image)
 light=kind=='light'; graphite=kind in ('gray','light')
 if light:
  stops=[[243,245,247],[224,228,234],[210,215,224],[238,240,244]]; border='#838B99'; txt='#20242C'; muted='#545C68'; bar='#E1E5EB'; pill='#F4F5F7'
 elif graphite:
  stops=[[24,27,34],[40,44,52],[57,61,70],[30,34,42]];border='#717783';txt='#F2F3F7';muted='#BCC4D0';bar='#30343D';pill='#252A32'
 else:
  stops=[[9,10,15],[36,38,49],[85,88,102],[30,32,42]];border='#C09640';txt='#F4F1FF';muted='#ACB1D0';bar='#302C44' if kind=='prism' else '#151525';pill='#252631'
 d.rounded_rectangle((5,5,W-5,37),radius=7,fill=bar,outline=border,width=1)
 for i,t in enumerate(['the','Keywi','hello']):
  x=10+i*99;d.rounded_rectangle((x,9,x+94,33),radius=8,fill=pill,outline=border,width=1)
  d.text((x+47,21),t,font=suggest,fill=txt,anchor='mm')
 d.text((W-24,21),'◇',font=font,fill=txt,anchor='mm')
 def key(x,y,w,h,label,corner=''):
  pix=np.stack([np.interp(np.linspace(0,1,h),[0,.34,.67,1],np.array(stops)[:,i]) for i in range(3)],axis=1)
  a=np.broadcast_to(pix[:,None,:],(h,w,3)).astype(np.uint8)
  mask=Image.new('L',(w,h));ImageDraw.Draw(mask).rounded_rectangle((0,0,w-1,h-1),radius=8,fill=255)
  image.paste(Image.fromarray(a),(x,y),mask)
  dr=ImageDraw.Draw(image);dr.rounded_rectangle((x,y,x+w-1,y+h-1),radius=8,outline=border,width=1)
  dr.text((x+w/2,y+h/2),label,font=font,fill=txt,anchor='mm')
  if corner:dr.text((x+w-10,y+h-10),corner,font=small,fill=muted,anchor='mm')
 for row in range(3):
  for col in range(3):
   key(5+col*101,43+row*60,97,56,labels[row][col],corners[row][col])
  key(308,43+row*60,47,56,['☺','123','⌫'][row])
 key(5,223,75,37,'⇧');key(84,223,222,37,'―');key(310,223,45,37,'↵')
 image.save(file,optimize=True,quality=91)
 return image
cards=[
 ('Keywi-Prism-Tide.png','starter_prism_preview.jpg','prism','Prism Tide'),
 ('Keywi-Obsidian-Tide.png','starter_obsidian_preview.jpg','oil','Obsidian Tide'),
 ('Keywi-Graphite-Mist.png','starter_graphite_preview.jpg','gray','Graphite Mist'),
 ('Keywi-Graphite-Pearl.png','starter_graphite_light_preview.jpg','light','Graphite Mist Light'),
]
sheet=Image.new('RGB',(744,608),'#22222b')
d=ImageDraw.Draw(sheet)
for i,(path,out,kind,label) in enumerate(cards):
 im=make(path,out,kind);x=(i%2)*372+6;y=(i//2)*304+7
 sheet.paste(im,(x,y));d.text((x+180,y+280),label,font=font,fill='#ecebf3',anchor='mm')
sheet.save('Starter-Theme-Gallery.jpg',quality=94)
