import sys,os,io,random
from reportlab.pdfgen import canvas
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib.utils import ImageReader
import pikepdf
from PIL import Image, ImageDraw, ImageFont
out=sys.argv[1]; fonts=sys.argv[2]
p=lambda n: os.path.join(out,n)
A4=(595.276,841.89)
COL=[(0.85,0.2,0.2),(0.2,0.6,0.3),(0.2,0.3,0.8),(0.9,0.6,0.1)]
def page(c,i,size,label):
    w,h=size; c.setPageSize(size)
    c.setFillColorRGB(*COL[i%4]); c.rect(0,h-40,40,40,fill=1,stroke=0)   # marker in the top-left corner
    c.setFillColorRGB(0,0,0); c.setFont("Helvetica-Bold",48); c.drawString(70,h/2,label)
    c.setFont("Times-Roman",11); c.drawString(70,h/2-30,"The quick brown fox jumps over the lazy dog.")
    c.setLineWidth(.25); c.circle(w/2,h/4,50); c.showPage()
def simple(name,n,size=A4):
    c=canvas.Canvas(p(name),invariant=1)
    for i in range(n): page(c,i,size,f"PAGE {i+1}")
    c.save()
simple("one.pdf",1); simple("twelve.pdf",12); simple("hundred.pdf",100); simple("thousand.pdf",1000)
# mixed sizes
c=canvas.Canvas(p("mixed.pdf"),invariant=1)
for i,s in enumerate([A4,(A4[1],A4[0]),(300,300),(200,1200),(1684,2384)]): page(c,i,s,f"PAGE {i+1}")
c.save()
# rotated pages with offset crop box
with pikepdf.open(p("twelve.pdf")) as d:
    while len(d.pages)>4: del d.pages[-1]
    for i,pg in enumerate(d.pages):
        pg.Rotate=i*90; pg.MediaBox=[-20,-10,615.276,851.89]; pg.CropBox=[0,0,595.276,841.89]
    d.save(p("rotated.pdf"))
# attributes inherited from the page tree + bookmarks + metadata
with pikepdf.open(p("twelve.pdf")) as d:
    while len(d.pages)>6: del d.pages[-1]
    for pg in d.pages:
        for k in ("/MediaBox","/Rotate"):
            if k in pg: del pg[k]
    d.Root.Pages.MediaBox=[0,0,400,500]; d.Root.Pages.Rotate=90
    with d.open_outline() as o:
        for i in range(6): o.root.append(pikepdf.OutlineItem(f"Chapter {i+1}",i))
    d.docinfo["/Title"]="Quarterly Report"; d.docinfo["/Author"]="Test Author"
    d.save(p("inherited.pdf"))
# form + highlight annotation
c=canvas.Canvas(p("form.pdf"),invariant=1)
for i in range(2):
    c.drawString(72,760,f"Form page {i+1}")
    c.acroForm.textfield(name=f"field{i+1}",value=f"VALUE{i+1}",x=72,y=650,width=300,height=40,fontSize=24,borderWidth=1)
    c.linkAbsolute("go","dest",(72,500,200,520)) if i==0 else c.bookmarkPage("dest")
    c.showPage()
c.save()
# text in several scripts
pdfmetrics.registerFont(TTFont("Uni",os.path.join(fonts,"NotoSans-Regular.ttf")))
c=canvas.Canvas(p("unicode.pdf"),invariant=1); c.setFont("Uni",20)
for i,l in enumerate(["Crème brûlée, naïve façade","Straße, Größe, Übung","Ελληνικά κείμενα","Русский текст","Tiếng Việt","Łódź, Čeština, Türkçe"]): c.drawString(60,760-i*40,l)
c.showPage(); c.save()
# scan like: picture only
def text_image(lines,font,size,w,h,mode="L"):
    im=Image.new(mode,(w,h),255 if mode=="L" else (255,255,255)); d=ImageDraw.Draw(im); f=ImageFont.truetype(font,size,layout_engine=ImageFont.Layout.RAQM if ImageFont.core.HAVE_RAQM else ImageFont.Layout.BASIC)
    y=200
    for l in lines: d.text((150,y),l,font=f,fill=0 if mode=="L" else (20,20,20)); y+=int(size*1.8)
    return im
print("raqm",bool(ImageFont.core.HAVE_RAQM))
eng=text_image(["Invoice number 48213","The total amount is due","within thirty days."],"/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf" if os.path.exists("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf") else os.path.join(fonts,"NotoSans-Regular.ttf"),60,1240,1754)
photo=text_image(["This Agreement is made on 14 March 2026","between Northfield Consulting Ltd. and the Client.","Either party may end it with 60 days written notice.","Total amount due: $12,847.50 (incl. tax).","Call +1 (415) 555-0132 or write to us."],os.path.join(fonts,"NotoSans-Regular.ttf"),40,1240,1754)
import numpy as np
from PIL import ImageFilter
np.random.seed(3); a=np.asarray(photo.rotate(1.2,Image.BICUBIC,fillcolor=250).filter(ImageFilter.GaussianBlur(.8)),dtype=np.float32)
a=a*np.linspace(.45,1,1240)[None,:]*np.linspace(1,.75,1754)[:,None]+np.random.normal(0,6,a.shape); photo=Image.fromarray(np.clip(a,0,255).astype("uint8"))
c=canvas.Canvas(p("scan.pdf"),invariant=1)
for im in (eng,photo): c.drawImage(ImageReader(im),0,0,*A4); c.showPage()
c.save(); eng.convert("RGB").save(p("scan_en.jpg"),quality=90); photo.save(p("scan_photo.jpg"),quality=75)
# photo-heavy
random.seed(1); import numpy as np
yy,xx=np.mgrid[0:2400,0:1800]; rng=np.random.default_rng(1)
a=np.stack([127+100*np.sin(xx/90),127+100*np.cos(yy/120),127+80*np.sin((xx+yy)/150)],-1)+rng.normal(0,10,(2400,1800,3))
photo=Image.fromarray(a.clip(0,255).astype("uint8")); photo.save(p("photo.jpg"),quality=95)
c=canvas.Canvas(p("photos.pdf"),invariant=1); page(c,0,A4,"PAGE 1"); c.drawImage(p("photo.jpg"),50,100,360,480); c.showPage(); c.drawImage(p("photo.jpg"),50,100,360,480); c.drawString(50,750,"Same picture again"); c.showPage(); c.save()
# EXIF rotated photo with GPS, four coloured quadrants
im=Image.new("RGB",(400,200)); d=ImageDraw.Draw(im); d.rectangle((0,0,199,99),fill=(255,0,0)); d.rectangle((200,0,399,99),fill=(0,255,0)); d.rectangle((0,100,199,199),fill=(0,0,255)); d.rectangle((200,100,399,199),fill=(255,255,0))
ex=Image.Exif(); ex[0x0112]=6; ex[0x010e]="SECRETLOCATION"; im.save(p("exif6.jpg"),quality=95,exif=ex); im.save(p("quad.png"))
# encrypted
with pikepdf.open(p("twelve.pdf")) as d:
    d.save(p("locked.pdf"),encryption=pikepdf.Encryption(user="open123",owner="owner123",R=6))
    d.save(p("restricted.pdf"),encryption=pikepdf.Encryption(user="",owner="owner123",R=4,allow=pikepdf.Permissions(modify_other=False,modify_assembly=False,modify_annotation=False,modify_form=False,extract=False)))
b=open(p("twelve.pdf"),"rb").read(); open(p("corrupt.pdf"),"wb").write(b[:900]+bytes(random.randrange(256) for _ in range(3000)))
open(p("notpdf.pdf"),"wb").write(b"hello, this is no pdf"*20); open(p("empty.pdf"),"wb").close()
# a file whose xref is broken but recoverable
open(p("badxref.pdf"),"wb").write(b.replace(b"startxref\n",b"startxref\n9"))
