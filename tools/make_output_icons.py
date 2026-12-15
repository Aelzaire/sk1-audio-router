from PIL import Image, ImageDraw
S=4; N=128; W=N*S
WH=(255,255,255,255)
def canvas():
    im=Image.new("RGBA",(W,W),(0,0,0,0)); return im, ImageDraw.Draw(im)
def u(v): return int(v*W/100)
def save(im,name): im.resize((N,N),Image.LANCZOS).save(f"res/drawable-nodpi/ic_out_{name}.png")
lw=u(7)
# speaker
im,d=canvas()
d.polygon([(u(12),u(38)),(u(30),u(38)),(u(52),u(18)),(u(52),u(82)),(u(30),u(62)),(u(12),u(62))],fill=WH)
d.arc([u(46),u(30),u(74),u(70)],-55,55,fill=WH,width=lw)
d.arc([u(46),u(14),u(94),u(86)],-55,55,fill=WH,width=lw)
save(im,"speaker")
# headphones
im,d=canvas()
d.arc([u(14),u(14),u(86),u(86)],180,360,fill=WH,width=u(8))
d.rounded_rectangle([u(8),u(46),u(28),u(86)],radius=u(7),fill=WH)
d.rounded_rectangle([u(72),u(46),u(92),u(86)],radius=u(7),fill=WH)
save(im,"headphones")
# hdmi port
im,d=canvas()
pts=[(u(8),u(30)),(u(92),u(30)),(u(92),u(54)),(u(78),u(70)),(u(22),u(70)),(u(8),u(54))]
d.line(pts+[pts[0]],fill=WH,width=lw,joint="curve")
for i in range(7):
    x=u(22)+i*u(9.3); d.rectangle([x,u(42),x+u(4.5),u(52)],fill=WH)
save(im,"hdmi")
# optical (toslink) port
im,d=canvas()
pts=[(u(26),u(14)),(u(74),u(14)),(u(88),u(28)),(u(88),u(86)),(u(12),u(86)),(u(12),u(28))]
d.line(pts+[pts[0]],fill=WH,width=lw,joint="curve")
d.ellipse([u(38),u(40),u(62),u(64)],fill=WH)
save(im,"optical")
# home theater: two towers + center receiver
im,d=canvas()
for x0 in (u(4),u(74)):
    d.rounded_rectangle([x0,u(14),x0+u(22),u(88)],radius=u(4),outline=WH,width=u(5))
    d.ellipse([x0+u(6),u(24),x0+u(16),u(34)],fill=WH)
    d.ellipse([x0+u(3),u(50),x0+u(19),u(66)],outline=WH,width=u(4))
d.rounded_rectangle([u(32),u(60),u(68),u(88)],radius=u(4),outline=WH,width=u(5))
d.ellipse([u(54),u(68),u(62),u(76)],fill=WH)
d.rectangle([u(38),u(70),u(49),u(74)],fill=WH)
save(im,"hometheater")
# tv
im,d=canvas()
d.rounded_rectangle([u(8),u(16),u(92),u(70)],radius=u(6),outline=WH,width=lw)
d.rectangle([u(44),u(70),u(56),u(80)],fill=WH)
d.rounded_rectangle([u(28),u(80),u(72),u(87)],radius=u(3),fill=WH)
save(im,"tv")
# soundbar
im,d=canvas()
d.rounded_rectangle([u(4),u(52),u(96),u(72)],radius=u(8),fill=WH)
for i in range(9):
    x=u(14)+i*u(9); d.ellipse([x,u(59),x+u(5),u(64)],fill=(0,0,0,0))
d.arc([u(36),u(26),u(64),u(54)],220,320,fill=WH,width=u(5))
d.arc([u(26),u(14),u(74),u(62)],220,320,fill=WH,width=u(5))
save(im,"soundbar")
# earbuds
im,d=canvas()
for cx in (u(30),u(70)):
    d.ellipse([cx-u(17),u(18),cx+u(17),u(52)],fill=WH)
    d.rounded_rectangle([cx-u(5),u(44),cx+u(5),u(86)],radius=u(5),fill=WH)
save(im,"earbuds")
# contact sheet
sheet=Image.new("RGBA",(N*8+90,N+20),(26,33,41,255))
import glob
names=["speaker","headphones","hdmi","optical","hometheater","tv","soundbar","earbuds"]
for i,n in enumerate(names):
    ic=Image.open(f"res/drawable-nodpi/ic_out_{n}.png"); sheet.paste(ic,(10+i*(N+10),10),ic)
sheet.save("tools/icons_preview.png")
