from PIL import Image, ImageDraw, ImageFont
import glob
S=4  # supersample for smooth edges
def headphones(d, cx, cy, r, w, col):
    # headband arc
    d.arc([cx-r, cy-r, cx+r, cy+r], 180, 360, fill=col, width=w)
    # ear cups
    cw, ch = int(r*0.42), int(r*0.75)
    for sx in (cx-r, cx+r):
        d.rounded_rectangle([sx-cw//2, cy-ch//6, sx+cw//2, cy+ch], radius=cw//3, fill=col)
def icon(size, path):
    W=size*S
    im=Image.new("RGBA",(W,W),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.rounded_rectangle([0,0,W-1,W-1], radius=W//5, fill=(26,33,41,255))
    headphones(d, W//2, int(W*0.5), int(W*0.30), int(W*0.07), (79,163,255,255))
    im.resize((size,size), Image.LANCZOS).save(path)
def banner(path):
    w,h=320*S,180*S
    im=Image.new("RGBA",(w,h),(15,19,24,255)); d=ImageDraw.Draw(im)
    headphones(d, int(h*0.55), int(h*0.45), int(h*0.24), int(h*0.055), (79,163,255,255))
    f=glob.glob("/usr/share/fonts/**/DejaVuSans-Bold.ttf", recursive=True)
    font=ImageFont.truetype(f[0], 34*S) if f else ImageFont.load_default()
    d.text((int(h*1.0), int(h*0.32)), "Audio", font=font, fill=(232,237,242,255))
    d.text((int(h*1.0), int(h*0.55)), "Router", font=font, fill=(232,237,242,255))
    im.resize((320,180), Image.LANCZOS).save(path)
icon(96, "res/mipmap-xhdpi/ic_launcher.png")
banner("res/drawable-xhdpi/banner.png")
