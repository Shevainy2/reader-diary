from PIL import Image, ImageDraw, ImageFont, ImageFilter
from pathlib import Path
import numpy as np, random, math
W,H=400,600
FONTS=Path(r'E:\DEVELOP\Book\app\src\main\res\font')
OUT=Path(r'E:\DEVELOP\Book\app\src\main\assets\covers'); OUT.mkdir(parents=True,exist_ok=True)
def font(name,size): return ImageFont.truetype(str(FONTS/name),size)
def rgb(h): h=h.lstrip('#'); return tuple(int(h[i:i+2],16) for i in (0,2,4))
def lerp(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
def grad(top,bot,mid=None):
    top,bot=rgb(top),rgb(bot); mid=rgb(mid) if mid else lerp(top,bot,.5)
    arr=np.zeros((H,W,3),dtype=np.float32)
    for y in range(H):
        t=y/(H-1); col=lerp(top,mid,t/.5) if t<.5 else lerp(mid,bot,(t-.5)/.5); arr[y,:,:]=col
    rng=np.random.default_rng(4242); arr+=rng.normal(0,2.0,arr.shape)
    return Image.fromarray(np.clip(arr,0,255).astype('uint8'),'RGB').convert('RGBA')
def layer(): return Image.new('RGBA',(W,H),(0,0,0,0))
def glow(im,xy,r,col,alpha=110,blur=0):
    lay=layer(); d=ImageDraw.Draw(lay)
    for i in range(8,-1,-1):
        rr=r*(i+1)/9; a=int(alpha/(i+1)**.45); d.ellipse((xy[0]-rr,xy[1]-rr,xy[0]+rr,xy[1]+rr),fill=rgb(col)+(a,))
    if blur: lay=lay.filter(ImageFilter.GaussianBlur(blur))
    return Image.alpha_composite(im,lay)
def txt(im,text,xy,fnt,fill,anchor='mm',spacing=4):
    d=ImageDraw.Draw(im)
    if '\n' in text: d.multiline_text(xy,text,font=fnt,fill=rgb(fill),anchor=anchor,spacing=spacing,align='center')
    else: d.text(xy,text,font=fnt,fill=rgb(fill),anchor=anchor)
    return im
def cover_text(im,title,author,title_color='#FFF6E5',author_color='#F4E8D1',title_y=66,title_size=36,author_size=15,line_gap=40,shade=True):
    if shade:
        ov=layer(); dd=ImageDraw.Draw(ov)
        for y in range(0,230): dd.line((0,y,W,y),fill=(8,12,16,int(150*(1-y/230))))
        for y in range(455,H): dd.line((0,y,W,y),fill=(8,12,16,int(160*((y-455)/(H-455)))))
        im=Image.alpha_composite(im,ov)
    f=font('lora_bold.ttf',title_size); lines=[]; cur=''
    for word in title.upper().split():
        test=(cur+' '+word).strip()
        if ImageDraw.Draw(im).textlength(test,font=f)<=W-70 or not cur: cur=test
        else: lines.append(cur); cur=word
    if cur: lines.append(cur)
    y=title_y
    for line in lines:
        txt(im,line,(W/2,y),f,title_color); y+=line_gap
    d=ImageDraw.Draw(im); d.line((W/2-28,y+4,W/2+28,y+4),fill=rgb(title_color)+(180,),width=1)
    txt(im,'✦',(W/2,y+21),font('lora_regular.ttf',15),title_color)
    txt(im,author.upper(),(W/2,H-45),font('manrope_semibold.ttf',author_size),author_color)
    d.rectangle((10,10,W-11,H-11),outline=(255,248,225,55),width=1)
    rng=np.random.default_rng(100+len(title)); noise=rng.normal(0,4,(H,W,1)).repeat(3,axis=2)
    arr=np.array(im.convert('RGB'),dtype=np.float32)+noise
    return Image.fromarray(np.clip(arr,0,255).astype('uint8'),'RGB')
def stars(im,n=70,ymax=430,color='#FFE9B0',seed=1):
    rng=random.Random(seed); lay=layer(); d=ImageDraw.Draw(lay)
    for _ in range(n):
        x=rng.randint(15,W-15); y=rng.randint(15,ymax); r=rng.choice([.6,.8,1,1.3,1.7]); a=rng.randint(80,220)
        d.ellipse((x-r,y-r,x+r,y+r),fill=rgb(color)+(a,))
    return Image.alpha_composite(im,lay)
def pine_tree(d,x,base,h,w,col):
    levels=5
    for i in range(levels):
        yy=base-h*(i+0.25)/levels; ww=w*(1-i/levels*.68); top=yy-h/levels*.95
        d.polygon([(x,top),(x-ww/2,yy),(x+ww/2,yy)],fill=col)
    d.rectangle((x-w*.035,base-4,x+w*.035,base+h*.05),fill=col)
def moon(im,xy,r,col='#FFF1C8',alpha=200,blur=2):
    lay=layer(); d=ImageDraw.Draw(lay); d.ellipse((xy[0]-r,xy[1]-r,xy[0]+r,xy[1]+r),fill=rgb(col)+(alpha,)); lay=lay.filter(ImageFilter.GaussianBlur(blur)); return Image.alpha_composite(im,lay)
def save(im,name): im.convert('RGB').save(OUT/name,optimize=True)

# 01 main - forest, moon, lone figure
im=grad('#071C2A','#0D2430','#124A56'); im=glow(im,(200,365),160,'#59C9D6',140,12); im=moon(im,(225,320),52,'#C6F8FA',210,6); im=stars(im,45,260,'#C8F4FF',2)
lay=layer(); d=ImageDraw.Draw(lay)
for x,b,h,w,c in [(25,520,330,120,'#06151E'),(75,520,290,110,'#082431'),(330,520,350,135,'#051D27'),(373,520,280,105,'#071D26'),(120,515,210,85,'#0B3541'),(292,510,230,95,'#0A303C')]: pine_tree(d,x,b,h,w,rgb(c)+(255,))
d.polygon([(0,510),(80,470),(170,495),(240,475),(320,500),(400,480),(400,600),(0,600)],fill=rgb('#061A20')+(255,))
im=Image.alpha_composite(im,lay)
lay=layer(); d=ImageDraw.Draw(lay); d.ellipse((185,394,215,424),fill=rgb('#07151B')+(255,)); d.polygon([(188,422),(213,422),(220,488),(181,488)],fill=rgb('#07151B')+(255,)); d.polygon([(181,432),(195,423),(178,470),(168,484)],fill=rgb('#07151B')+(255,)); d.polygon([(218,432),(204,423),(220,470),(229,484)],fill=rgb('#07151B')+(255,)); d.polygon([(192,488),(208,488),(238,590),(162,590)],fill=rgb('#2A7C86')+(130,))
im=Image.alpha_composite(im,lay); im=glow(im,(200,427),23,'#F6DB9A',100,7)
save(cover_text(im,'Хроники Тихого леса. Книга вторая','Алексей Верещагин',title_y=58,title_size=34,line_gap=39),'seed_01.png')

# 02 heiress of wind
im=grad('#46222C','#A75A4F','#E2A36C'); im=glow(im,(310,170),120,'#FFE1A4',140,15)
lay=layer(); d=ImageDraw.Draw(lay)
for i,col in enumerate(['#F6C895','#EAA078','#D77D70','#F4CDB0']):
    pts=[]
    for x in range(-20,W+20,8):
        y=315+i*28+36*math.sin(x/58+i*.9)+.10*(x-200); pts.append((x,y))
    pts += [(W+20,610),(-20,610)]; d.polygon(pts,fill=rgb(col)+(100 if i%2 else 150,))
im=Image.alpha_composite(im,lay)
lay=layer(); d=ImageDraw.Draw(lay); hair=rgb('#3A1D29')+(255,)
d.ellipse((140,220,260,360),fill=rgb('#EBC1A4')+(255,)); d.ellipse((117,188,280,332),fill=hair)
for k in range(5): d.ellipse((220+k*9,240+k*22,330+k*12,370+k*20),fill=hair)
d.pieslice((120,180,280,345),185,355,fill=hair); d.ellipse((108,355,150,395),fill=rgb('#F5E0C9')+(255,)); d.rectangle((139,380,173,450),fill=rgb('#F5E0C9')+(255,))
d.pieslice((141,207,259,365),270,90,fill=rgb('#EBC1A4')+(255,)); d.pieslice((130,195,270,345),170,205,fill=hair); d.pieslice((130,195,270,345),335,365,fill=hair)
d.polygon([(187,430),(205,448),(225,430),(242,470),(212,458),(180,470)],fill=rgb('#FAE6CF')+(255,)); d.polygon([(155,440),(245,440),(290,600),(110,600)],fill=rgb('#F8EBDA')+(255,)); d.polygon([(155,440),(222,520),(170,600),(120,600)],fill=rgb('#D8B8AE')+(230,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Наследница ветра','Елена Морозова',title_y=45,title_size=40,line_gap=44),'seed_02.png')

# 03 shadows of old city
im=grad('#1E172E','#6B3149','#E18A5A'); im=glow(im,(95,250),105,'#FFD07A',100,20)
rng=random.Random(8); lay=layer(); d=ImageDraw.Draw(lay); d.ellipse((55,190,145,280),fill=rgb('#FFD795')+(225,))
for layer_i,(baseline,col) in enumerate([(460,'#3B243E'),(495,'#24182C'),(535,'#140E1C')]):
    x=-10
    while x<W+20:
        bw=rng.randint(25,55); bh=rng.randint(45,130)+layer_i*10; top=baseline-bh; d.rectangle((x,top,x+bw,baseline+80),fill=rgb(col)+(255,))
        if rng.random()<.55:
            if rng.random()<.5: d.polygon([(x,top),(x+bw/2,top-rng.randint(20,42)),(x+bw,top)],fill=rgb(col)+(255,))
            else:
                d.rectangle((x+bw*.32,top-rng.randint(25,48),x+bw*.68,top),fill=rgb(col)+(255,)); d.polygon([(x+bw*.25,top-22),(x+bw*.5,top-60),(x+bw*.75,top-22)],fill=rgb(col)+(255,))
        for _ in range(rng.randint(2,6)):
            wx=x+rng.randint(4,max(5,int(bw-8))); wy=top+rng.randint(8,max(9,int(bh-12))); rr=rng.choice([1,2])
            if layer_i==0: d.rectangle((wx,wy,wx+rr+1,wy+rr+3),fill=rgb('#FFD580')+(200,))
        x+=bw+rng.randint(-4,8)
im=Image.alpha_composite(im,lay); im=glow(im,(200,500),100,'#FFB964',75,12)
save(cover_text(im,'Тени старого города','Артём Белов',title_y=46,title_size=39,line_gap=43),'seed_03.png')

# 04 star channel
im=grad('#070F2E','#1B2554','#58346E'); im=stars(im,150,500,'#FFE9C2',4); im=glow(im,(300,185),135,'#8C6BFF',100,18); im=moon(im,(300,185),60,'#F0A46D',230,5); im=moon(im,(320,168),52,'#231F45',240,0)
lay=layer(); d=ImageDraw.Draw(lay); d.arc((205,170,395,220),190,355,fill=rgb('#F0BE83')+(220,),width=5); d.arc((205,178,395,228),355,540,fill=rgb('#C68C6E')+(170,),width=3)
d.polygon([(95,400),(195,356),(180,378),(132,412),(110,432)],fill=rgb('#E9D9C4')+(255,)); d.polygon([(195,356),(176,386),(156,390)],fill=rgb('#72C7E8')+(255,)); d.polygon([(132,412),(162,405),(145,427)],fill=rgb('#A64B72')+(255,)); d.line((95,400,36,444),fill=rgb('#FFAF6C')+(210,),width=5); d.line((111,425,70,463),fill=rgb('#7BD4FF')+(150,),width=2)
im=Image.alpha_composite(im,lay); im=glow(im,(60,438),40,'#FF976C',110,8)
save(cover_text(im,'Звёздный фарватер','Никита Орлов',title_y=48,title_size=40,line_gap=44),'seed_04.png')

# 05 letters to the sea
im=grad('#EABF9A','#8FB8BB','#2E6874'); im=glow(im,(270,330),115,'#FFE7B0',145,13); im=moon(im,(270,330),45,'#FFE2A3',235,3)
lay=layer(); d=ImageDraw.Draw(lay)
for y,col,a in [(420,'#5B9BA7',120),(450,'#397988',160),(485,'#286676',200),(530,'#1F5566',235),(575,'#173E51',255)]:
    pts=[(0,y)]
    for x in range(0,W+20,15): pts.append((x,y+11*math.sin(x/27+y*.2)))
    pts+=[(W,H),(0,H)]; d.polygon(pts,fill=rgb(col)+(a,))
d.polygon([(130,485),(205,525),(285,475),(250,470),(205,496)],fill=rgb('#FFF4DE')+(245,)); d.polygon([(200,495),(200,432),(251,468)],fill=rgb('#F6E3C5')+(250,)); d.polygon([(200,495),(157,467),(200,432)],fill=rgb('#FFF8EA')+(255,)); d.line((160,487,280,487),fill=rgb('#C79C7A')+(180,),width=2)
im=Image.alpha_composite(im,lay)
for bx,by in [(88,170),(111,158),(130,174)]:
    d=ImageDraw.Draw(im); d.arc((bx-10,by-6,bx,by+5),200,340,fill=rgb('#525B68')+(220,),width=2); d.arc((bx,by-6,bx+10,by+5),200,340,fill=rgb('#525B68')+(220,),width=2)
save(cover_text(im,'Письма к морю','Анна Лебедева',title_color='#3C3540',author_color='#FFF4E2',title_y=48,title_size=40,line_gap=44),'seed_05.png')

# 06 garden of late asters
im=grad('#1C1B3C','#553D73','#D19BA8'); im=stars(im,60,270,'#FFE8D8',6); im=glow(im,(250,250),130,'#F4D6E6',135,14); im=moon(im,(250,250),68,'#F6E1DF',200,4)
rng=random.Random(12); lay=layer(); d=ImageDraw.Draw(lay)
for k in range(26):
    x=rng.randint(0,W); h=rng.randint(100,265); base=H; sway=rng.randint(-25,25); col=['#2A2344','#392B52','#443159','#241E3B'][k%4]; d.line((x,base,x+sway,base-h),fill=rgb(col)+(255,),width=3 if k%3 else 5)
    for j in range(2):
        yy=base-rng.randint(20,int(h*.7)); lx=x+sway*(base-yy)/h; d.ellipse((lx-15,yy-4,lx,yy+4),fill=rgb(col)+(255,)); d.ellipse((lx,yy-13,lx+15,yy-4),fill=rgb(col)+(255,))
    fx=x+sway; fy=base-h; c=['#E9B2C4','#CAA8DD','#F4D1AB','#B795D1'][k%4]
    for ang in range(0,360,30):
        px=fx+12*math.cos(math.radians(ang)); py=fy+12*math.sin(math.radians(ang)); d.ellipse((px-7,py-5,px+7,py+5),fill=rgb(c)+(235,))
    d.ellipse((fx-5,fy-5,fx+5,fy+5),fill=rgb('#F5D27D')+(255,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Сад поздних астр','Мария Соколова',title_y=49,title_size=40,line_gap=44),'seed_06.png')

# 07 last keeper - lighthouse
im=grad('#0B2538','#215A70','#DB9860'); im=glow(im,(275,210),95,'#FFE39A',135,20)
lay=layer(); d=ImageDraw.Draw(lay); d.polygon([(286,224),(1,95),(1,330)],fill=rgb('#FFE7A6')+(65,)); d.polygon([(286,224),(W,160),(W,305)],fill=rgb('#FFE7A6')+(45,))
for yy,col in [(420,'#1C4A60'),(458,'#143A50'),(500,'#0D2A3D'),(548,'#081D2E')]:
    pts=[(0,yy)]
    for x in range(0,W+16,16): pts.append((x,yy+8*math.sin(x/24+yy)))
    pts += [(W,H),(0,H)]; d.polygon(pts,fill=rgb(col)+(255,))
d.polygon([(0,475),(90,450),(185,474),(212,510),(180,600),(0,600)],fill=rgb('#0A1721')+(255,))
base_y=474; d.polygon([(144,base_y),(154,300),(188,300),(200,base_y)],fill=rgb('#F3E3C7')+(255,))
for yy in [330,395,438]: d.polygon([(145+(yy-300)*.055,yy),(198-(yy-300)*.07,yy),(198-(yy-300)*.075,yy+26),(144+(yy-300)*.058,yy+26)],fill=rgb('#C45E57')+(255,))
d.rectangle((148,276,194,302),fill=rgb('#202B31')+(255,)); d.rectangle((157,232,185,278),fill=rgb('#FFE8A2')+(255,)); d.polygon([(151,234),(171,210),(191,234)],fill=rgb('#24343D')+(255,)); d.rectangle((169,205,175,216),fill=rgb('#24343D')+(255,)); d.rectangle((142,300,200,309),fill=rgb('#132B37')+(255,))
d.polygon([(297,444),(349,444),(335,459),(305,459)],fill=rgb('#0B1720')+(255,)); d.line((321,444,321,407),fill=rgb('#0B1720')+(255,),width=2); d.polygon([(323,410),(345,442),(323,442)],fill=rgb('#D5B98F')+(210,))
im=Image.alpha_composite(im,lay); im=glow(im,(171,250),34,'#FFE199',170,9)
save(cover_text(im,'Последний смотритель','Игорь Соколов',title_y=48,title_size=40,line_gap=44),'seed_07.png')

# 08 quiet waters
im=grad('#D8E4DC','#92BFC0','#3D7882'); im=glow(im,(120,330),140,'#FFF0C9',130,18); im=moon(im,(120,330),43,'#FFF5DA',235,3)
lay=layer(); d=ImageDraw.Draw(lay); d.polygon([(0,405),(65,365),(120,392),(190,355),(280,398),(349,370),(400,395),(400,440),(0,440)],fill=rgb('#58858A')+(150,))
for yy,col,a,amp,phase in [(408,'#7CAEB3',190,7,0),(430,'#5D95A0',205,9,1.3),(462,'#397886',230,11,2.2),(506,'#286575',245,15,3),(552,'#1F5265',255,18,4)]:
    pts=[(0,yy)]
    for x in range(0,W+12,12): pts.append((x,yy+amp*math.sin(x/31+phase)+amp*.35*math.sin(x/11+phase)))
    pts += [(W,H),(0,H)]; d.polygon(pts,fill=rgb(col)+(a,))
for x in [28,42,64,78,350,368]:
    rr=random.Random(x); h=rr.randint(85,135); d.line((x,530,x+rr.randint(-12,12),530-h),fill=rgb('#1D4853')+(255,),width=2); d.ellipse((x-4,530-h-10,x+4,530-h+12),fill=rgb('#2F5A5B')+(255,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Тихие воды','Ольга Ветрова',title_color='#263E43',author_color='#F5ECE0',title_y=48,title_size=42,line_gap=46),'seed_08.png')

# 09 house on edge of autumn
im=grad('#452C33','#9E513E','#E7B16F'); im=glow(im,(285,280),110,'#FFDE9E',145,18); im=moon(im,(285,280),42,'#FFE1A6',230,3)
rng=random.Random(4); lay=layer(); d=ImageDraw.Draw(lay); d.polygon([(0,500),(80,455),(180,440),(260,458),(340,440),(400,470),(400,600),(0,600)],fill=rgb('#3A242D')+(255,))
hx,hy=148,430; d.rectangle((hx,hy,258,502),fill=rgb('#D6A06F')+(255,)); d.polygon([(136,hy),(203,hy-52),(270,hy)],fill=rgb('#4A242C')+(255,)); d.rectangle((231,hy-44,246,hy-12),fill=rgb('#40212A')+(255,))
for wx in [161,216]:
    d.rectangle((wx,hy+15,wx+22,hy+47),fill=rgb('#FFE19D')+(255,)); d.line((wx+11,hy+15,wx+11,hy+47),fill=rgb('#4A242C')+(255,),width=2); d.line((wx,hy+31,wx+22,hy+31),fill=rgb('#4A242C')+(255,),width=2)
d.rectangle((194,465,214,502),fill=rgb('#482A2D')+(255,)); d.polygon([(213,600),(242,503),(256,503),(300,600)],fill=rgb('#C58F61')+(255,))
for k in range(45):
    x=rng.randint(0,W); y=rng.randint(115,560); s=rng.randint(2,5); c=rng.choice(['#F1C36F','#D77A4D','#F8D994','#7A3E36']); d.ellipse((x-s,y-s*.5,x+s,y+s*.6),fill=rgb(c)+(rng.randint(110,220),))
d.line((42,503,50,320),fill=rgb('#2A1923')+(255,),width=9)
for dx,dy,rr in [(-30,-130,55),(15,-170,60),(50,-120,45),(-10,-90,55),(20,-60,40)]: d.ellipse((50+dx-rr,355+dy-rr,50+dx+rr,355+dy+rr),fill=rgb('#793F35')+(235,))
for dx,dy,rr in [(-30,-150,40),(15,-185,42),(45,-130,33)]: d.ellipse((50+dx-rr,355+dy-rr,50+dx+rr,355+dy+rr),fill=rgb('#D2854C')+(200,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Дом на краю осени','Мария Соколова',title_y=47,title_size=40,line_gap=44),'seed_09.png')

# 10 chronicle of north
im=grad('#0A2038','#2B5C78','#C4D6D5'); im=glow(im,(200,377),130,'#E1F2F1',145,15)
lay=layer(); d=ImageDraw.Draw(lay); d.polygon([(0,410),(65,301),(125,355),(190,264),(248,340),(320,278),(400,380),(400,480),(0,480)],fill=rgb('#4E7C94')+(255,))
d.polygon([(120,360),(190,264),(222,315),(197,304),(180,325),(163,306),(146,334)],fill=rgb('#E7F0EC')+(220,)); d.polygon([(278,327),(320,278),(355,318),(327,307),(311,325),(297,309)],fill=rgb('#EDF4F1')+(225,)); d.polygon([(42,330),(65,301),(96,328),(72,318),(64,327),(54,314)],fill=rgb('#DCEBE9')+(200,))
d.polygon([(0,435),(90,415),(165,438),(245,418),(330,435),(400,420),(400,600),(0,600)],fill=rgb('#B9D5D9')+(255,)); d.polygon([(0,488),(110,470),(220,495),(310,476),(400,505),(400,600),(0,600)],fill=rgb('#1C526C')+(255,))
d.polygon([(98,483),(292,483),(270,510),(123,510)],fill=rgb('#3B2425')+(255,)); d.polygon([(132,485),(128,420),(171,443),(175,484)],fill=rgb('#C79A67')+(245,)); d.arc((192,455,272,501),180,360,fill=rgb('#4B2B2C')+(255,),width=7); d.line((270,480,279,447),fill=rgb('#C79A67')+(255,),width=4)
for x in [110,135,155,178,220,246,272]: d.line((x,486,x-3,509),fill=rgb('#C79A67')+(200,),width=1)
im=Image.alpha_composite(im,lay)
for i,g in enumerate('ᛉᚱᛟᚾᛏ'): txt(im,g,(330,155+i*25),font('lora_bold.ttf',17),'#F2E4C3')
save(cover_text(im,'Летопись севера','Михаил Ковалёв',title_y=48,title_size=41,line_gap=45),'seed_10.png')

# 11 song of dawn
im=grad('#3F3655','#AD6C7C','#F7CE9D'); im=glow(im,(200,417),130,'#FFF2C5',150,17); im=moon(im,(200,417),38,'#FFF0C2',235,3)
lay=layer(); d=ImageDraw.Draw(lay)
for y,col,a in [(455,'#E5B49B',120),(487,'#CB8F87',160),(521,'#936A7F',200),(558,'#5B4D71',235),(600,'#3B3657',255)]: d.rectangle((0,y,W,H),fill=rgb(col)+(a,))
for seedx,sign in [(0,1),(400,-1)]:
    rr=random.Random(seedx); sy=130 if sign>0 else 80
    for i in range(4):
        x0=seedx+sign*(i*40); y0=sy+i*52; d.line((x0,y0,x0+sign*rr.randint(85,120),y0+rr.randint(45,75)),fill=rgb('#3D314E')+(230,),width=4)
        for j in range(4):
            lx=x0+sign*(30+j*22); ly=y0+15+j*13; d.ellipse((lx-11,ly-4,lx+11,ly+4),fill=rgb('#4A3A5C')+(220,))
for bx,by in [(161,268),(188,249),(222,272),(243,233),(127,292)]:
    d.arc((bx-11,by-6,bx,by+5),200,340,fill=rgb('#3E344E')+(210,),width=2); d.arc((bx,by-6,bx+11,by+5),200,340,fill=rgb('#3E344E')+(210,),width=2)
rr=random.Random(55)
for _ in range(32):
    x=rr.randint(25,375); y=rr.randint(175,545); s=rr.randint(2,4); d.ellipse((x-s,y-s,x+s,y+s),fill=rgb('#FFE3B7')+(rr.randint(70,180),))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Песнь о рассвете','София Ренье',title_color='#FFF7E8',author_color='#FFF2DE',title_y=45,title_size=40,line_gap=44),'seed_11.png')

# 12 bones of ancient gods
im=grad('#0B2223','#174640','#B2763F'); im=glow(im,(200,340),145,'#FFC875',125,19)
lay=layer(); d=ImageDraw.Draw(lay)
for x in [38,86,291,336]:
    d.rectangle((x,140,x+32,480),fill=rgb('#102A2A')+(255,)); d.rectangle((x-8,128,x+40,156),fill=rgb('#1B3935')+(255,)); d.rectangle((x-6,464,x+38,488),fill=rgb('#1B3935')+(255,))
d.arc((45,75,353,365),180,360,fill=rgb('#0F2728')+(255,),width=42)
d.ellipse((156,284,244,372),fill=rgb('#FFD37F')+(220,)); d.polygon([(200,254),(233,315),(208,377),(178,342)],fill=rgb('#FFE2A3')+(170,)); d.polygon([(200,268),(220,315),(201,355),(184,322)],fill=rgb('#FFF3C4')+(150,))
for cx,cy,r in [(200,358,75),(200,358,100)]: d.arc((cx-r,cy-r*.52,cx+r,cy+r*.52),205,335,fill=rgb('#DCC79E')+(140,),width=4)
for yy in [482,500,522,546,572]: d.rectangle((0,yy,W,yy+8),fill=rgb('#0A1B1C')+(220,))
rr=random.Random(7)
for _ in range(40):
    x=rr.randint(120,280); y=rr.randint(210,480); r=rr.choice([1,1,2]); d.ellipse((x-r,y-r,x+r,y+r),fill=rgb('#FFE0A0')+(rr.randint(80,190),))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Кости древних богов','Роман Громов',title_y=48,title_size=37,line_gap=42),'seed_12.png')

# 13 seventh sky
im=grad('#0E1D4A','#243D7A','#88A5D3'); im=stars(im,85,360,'#FFF0D6',13); im=glow(im,(200,392),165,'#FFE5BA',135,18)
lay=layer(); d=ImageDraw.Draw(lay); rr=random.Random(9)
for yy,col in [(415,'#5579AE'),(455,'#3F6096'),(502,'#294773'),(552,'#182F56')]:
    for k in range(8):
        x=rr.randint(-30,W+30); r=rr.randint(55,100); d.ellipse((x-r,yy+rr.randint(-20,30),x+r,yy+rr.randint(50,90)),fill=rgb(col)+(235,))
    d.rectangle((0,yy+40,W,H),fill=rgb(col)+(235,))
for i in range(9):
    x=170+i*11; y=470-i*28; d.polygon([(x,y),(x+65,y-6),(x+65,y+8),(x,y+14)],fill=rgb('#F2D8AB')+(220,))
for i in range(7):
    sx=100+i*34; sy=248-28*math.sin(i*math.pi/6); d.ellipse((sx-3,sy-3,sx+3,sy+3),fill=rgb('#FFE2A4')+(255,))
d.ellipse((166,300,180,316),fill=rgb('#12264A')+(230,)); d.polygon([(166,315),(181,315),(184,356),(164,356)],fill=rgb('#12264A')+(230,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Седьмое небо','Виктория Сталь',title_y=49,title_size=42,line_gap=46),'seed_13.png')

# 14 shadow on water
im=grad('#071B24','#133E4B','#4A7B80'); im=glow(im,(300,175),90,'#D6E8C9',115,20); im=moon(im,(300,175),33,'#E8EEDA',220,4)
lay=layer(); d=ImageDraw.Draw(lay)
for x in range(-20,W+20,56): d.arc((x,306,x+90,460),180,360,fill=rgb('#07151C')+(255,),width=11)
d.rectangle((0,345,W,365),fill=rgb('#07151C')+(255,)); d.line((0,339,W,339),fill=rgb('#112D37')+(255,),width=6)
for x in range(20,W,55): d.line((x,362,x,490),fill=rgb('#07151C')+(255,),width=10)
d.rectangle((0,420,W,H),fill=rgb('#0B2B35')+(235,))
for x in range(37,W,55): d.polygon([(x,422),(x+7,422),(x+28,600),(x-9,600)],fill=rgb('#194B55')+(90,))
d.line((106,320,106,195),fill=rgb('#07151C')+(255,),width=4); d.ellipse((93,178,119,203),fill=rgb('#FFCF77')+(235,)); im=Image.alpha_composite(im,lay); im=glow(im,(106,191),45,'#FFD480',130,9)
lay=layer(); d=ImageDraw.Draw(lay); d.ellipse((289,411,310,432),fill=rgb('#041116')+(255,)); d.rectangle((284,425,314,431),fill=rgb('#041116')+(255,)); d.polygon([(288,430),(310,430),(321,503),(278,503)],fill=rgb('#041116')+(255,)); d.polygon([(279,503),(322,503),(335,552),(267,552)],fill=rgb('#041116')+(210,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Тень на воде','Павел Зимин',title_y=48,title_size=42,line_gap=46),'seed_14.png')

# 15 winter harbor
im=grad('#293A50','#657C8C','#CDB8A1'); im=glow(im,(292,344),125,'#FFDCA9',120,20); im=moon(im,(292,344),38,'#FFE0AD',190,5)
lay=layer(); d=ImageDraw.Draw(lay)
for yy,a in [(329,50),(378,70),(430,90)]: d.rectangle((0,yy,W,yy+25),fill=rgb('#D1C8C1')+(a,))
d.polygon([(0,471),(90,450),(180,475),(293,452),(400,482),(400,600),(0,600)],fill=rgb('#253848')+(255,)); d.rectangle((0,475,W,H),fill=rgb('#415C70')+(220,))
for x in [67,310]:
    d.line((x,480,x,300),fill=rgb('#182B3A')+(255,),width=6); d.line((x,308,x+86,355),fill=rgb('#182B3A')+(255,),width=5); d.line((x+74,350,x+74,395),fill=rgb('#182B3A')+(255,),width=2); d.line((x-35,325,x+42,298),fill=rgb('#182B3A')+(255,),width=5)
for bx,by,sz in [(152,477,40),(260,497,31)]:
    d.polygon([(bx-sz,by),(bx+sz,by),(bx+sz*.72,by+18),(bx-sz*.72,by+18)],fill=rgb('#152838')+(255,)); d.line((bx,by,bx,by-48),fill=rgb('#152838')+(255,),width=3); d.polygon([(bx+2,by-47),(bx+25,by-8),(bx+2,by-8)],fill=rgb('#D7B794')+(215,))
rr=random.Random(3)
for _ in range(95):
    x=rr.randint(0,W); y=rr.randint(0,520); r=rr.choice([.7,1,1.4,2]); d.ellipse((x-r,y-r,x+r,y+r),fill=rgb('#F8F5EB')+(rr.randint(90,190),))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Зимняя гавань','Елизавета Родина',title_y=48,title_size=41,line_gap=45),'seed_15.png')

# 16 unfinished manuscript
im=grad('#392A24','#7B5C43','#D8BE91')
lay=layer(); d=ImageDraw.Draw(lay); d.rectangle((0,474,W,H),fill=rgb('#34231E')+(255,)); d.line((0,474,W,474),fill=rgb('#AC825C')+(255,),width=3)
paper=Image.new('RGBA',(300,360),(244,228,197,255)); pd=ImageDraw.Draw(paper)
for i in range(12): pd.line((27,48+i*21,273-((i%4)*15),48+i*21),fill=(112,82,63,110),width=2)
paper=paper.rotate(-5,resample=Image.Resampling.BICUBIC,expand=True); lay.alpha_composite(paper,(36,146)); d=ImageDraw.Draw(lay)
for i in range(6): d.arc((84,238+i*29,286-i*9,262+i*29),200,340,fill=rgb('#5E4037')+(130,),width=1)
for i in range(26):
    t=i/25; x=278-t*130+18*math.sin(t*math.pi); y=470-t*270
    if i in [1,5,9,13,17,21]: d.line((x,y,x+30*(1-t*.5),y-22),fill=rgb('#F1DDB8')+(235,),width=2)
    d.ellipse((x-2,y-2,x+2,y+2),fill=rgb('#F6E9CD')+(245,))
d.line((286,449,264,247),fill=rgb('#EFE0BF')+(255,),width=3); d.line((264,247,248,480),fill=rgb('#33262B')+(255,),width=2)
d.ellipse((88,431,166,471),fill=rgb('#1B2228')+(255,)); d.rectangle((94,449,160,496),fill=rgb('#232C34')+(255,)); d.ellipse((103,438,151,461),fill=rgb('#050A0D')+(255,)); d.ellipse((250,458,304,512),fill=rgb('#8B2F2D')+(255,)); d.ellipse((259,467,295,503),outline=rgb('#D36A5D')+(255,),width=2); txt(lay,'R',(277,484),font('lora_bold.ttf',20),'#E69C84')
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Неоконченная рукопись','Глеб Северов',title_color='#FFF1D7',title_y=45,title_size=35,line_gap=40),'seed_16.png')

# 17 seventh station
im=grad('#080E16','#182236','#273A4D'); im=glow(im,(200,310),125,'#FF5A4F',105,22)
lay=layer(); d=ImageDraw.Draw(lay)
for i in range(7):
    t=i/7; wd=320*(1-t*.78); hh=395*(1-t*.78); cx=200; cy=305+20*t
    d.arc((cx-wd/2,cy-hh/2,cx+wd/2,cy+hh/2),180,360,fill=rgb('#425A6A')+(170-i*15,),width=max(2,12-i)); d.line((cx-wd/2,cy,cx-wd/2,cy+hh/2+60),fill=rgb('#33495A')+(180-i*15,),width=max(2,12-i)); d.line((cx+wd/2,cy,cx+wd/2,cy+hh/2+60),fill=rgb('#33495A')+(180-i*15,),width=max(2,12-i))
d.polygon([(0,600),(188,330),(212,330),(400,600)],fill=rgb('#0A121C')+(255,)); d.line((24,600,192,340),fill=rgb('#81909A')+(135,),width=3); d.line((376,600,208,340),fill=rgb('#81909A')+(135,),width=3)
for sx,sy in [(118,360),(282,360)]: d.ellipse((sx-8,sy-8,sx+8,sy+8),fill=rgb('#FF5A49')+(255,))
for sx in [196,204,212]: d.rectangle((sx,420,sx+3,440),fill=rgb('#FFE9B0')+(190,))
im=Image.alpha_composite(im,lay); d=ImageDraw.Draw(im); d.ellipse((162,240,238,316),fill=rgb('#131D2A')+(235,)); txt(im,'7',(200,278),font('lora_bold.ttf',65),'#FF7262')
save(cover_text(im,'Седьмая станция','Кирилл Матвеев',title_y=47,title_size=41,line_gap=45),'seed_17.png')

# 18 book of forgotten names
im=grad('#11132F','#282550','#5B426E'); im=stars(im,45,250,'#F2D991',18); im=glow(im,(200,372),135,'#E5B56B',120,18)
lay=layer(); d=ImageDraw.Draw(lay); d.polygon([(45,410),(196,376),(196,523),(65,545)],fill=rgb('#F1DFBA')+(245,)); d.polygon([(200,376),(355,410),(335,545),(200,523)],fill=rgb('#D9C39C')+(245,)); d.line((198,376,198,523),fill=rgb('#8E704F')+(255,),width=3)
for i in range(7):
    d.arc((75,408+i*14,176,433+i*14),195,335,fill=rgb('#775A43')+(150,),width=1); d.arc((223,408+i*14,327,433+i*14),205,345,fill=rgb('#775A43')+(150,),width=1)
d.line((40,480,40,260),fill=rgb('#0B0D24')+(255,),width=7)
for i in range(5):
    d.line((40,300+i*32,115-i*9,270+i*38),fill=rgb('#0B0D24')+(255,),width=3); d.ellipse((109-i*9-13,264+i*38,109-i*9+14,276+i*38),fill=rgb('#0B0D24')+(255,))
im=Image.alpha_composite(im,lay); rr=random.Random(20)
for _ in range(22):
    ch=rr.choice('АБВГДЕЖЗИКЛМНОПРСТУФХЦЧШЭЮЯ'); x=rr.randint(38,355); y=rr.randint(114,352); size=rr.randint(10,24); col=rr.choice(['#F5D98A','#EBB976','#FFF0BD']); a=rr.randint(105,205)
    temp=Image.new('RGBA',(W,H),(0,0,0,0)); txt(temp,ch,(x,y),font('lora_semibold.ttf',size),col); temp.putalpha(temp.getchannel('A').point(lambda v:int(v*a/255))); im=Image.alpha_composite(im,temp)
save(cover_text(im,'Книга забытых имён','Нина Аверина',title_y=48,title_size=39,line_gap=44),'seed_18.png')

# 19 where whales sing
im=grad('#06162F','#0E365C','#2B758B'); im=stars(im,160,280,'#E8F8FF',19); im=glow(im,(300,155),90,'#C4EDFF',125,18); im=moon(im,(300,155),36,'#DCF4FF',225,4)
lay=layer(); d=ImageDraw.Draw(lay); d.rectangle((0,392,W,H),fill=rgb('#0A2D4C')+(210,))
for i in range(30):
    rr=random.Random(i); x=rr.randint(0,W); y=rr.randint(400,585); w=rr.randint(1,4); d.line((x-w,y,x+w,y),fill=rgb(rr.choice(['#6BBDD5','#BCE7F3','#3F97B5']))+(rr.randint(60,150),),width=1)
d.polygon([(178,430),(218,430),(221,490),(175,490)],fill=rgb('#06192B')+(255,)); d.pieslice((115,335,215,475),185,330,fill=rgb('#06192B')+(255,)); d.pieslice((216,325,335,470),210,355,fill=rgb('#06192B')+(255,)); d.polygon([(159,401),(188,431),(180,437),(150,410)],fill=rgb('#0D2D46')+(255,)); d.ellipse((201,424,225,440),fill=rgb('#1C5773')+(240,))
rr=random.Random(2)
for _ in range(38):
    x=rr.randint(165,248); y=rr.randint(404,468); r=rr.choice([1,1,2,3]); d.ellipse((x-r,y-r,x+r,y+r),fill=rgb('#CBEEF7')+(rr.randint(90,190),))
d.polygon([(84,398),(120,398),(113,405),(91,405)],fill=rgb('#061628')+(255,)); d.line((102,398,102,385),fill=rgb('#061628')+(255,),width=1)
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Там, где поют киты','Лев Березин',title_y=47,title_size=39,line_gap=44),'seed_19.png')

# 20 fog over harbor
im=grad('#1E3340','#58717D','#B9C5C1'); im=glow(im,(230,330),130,'#F5D7A5',125,20)
lay=layer(); d=ImageDraw.Draw(lay)
for yy,a in [(300,55),(353,65),(412,85),(467,130)]: d.rectangle((0,yy,W,yy+30),fill=rgb('#D7DAD3')+(a,))
d.polygon([(0,446),(85,426),(170,448),(257,427),(330,445),(400,429),(400,600),(0,600)],fill=rgb('#304958')+(255,)); d.rectangle((271,345,293,448),fill=rgb('#D7D1BD')+(230,)); d.polygon([(266,347),(282,326),(298,347)],fill=rgb('#334855')+(255,)); d.rectangle((277,352,287,370),fill=rgb('#FFE39A')+(240,))
d.rectangle((0,471,W,H),fill=rgb('#426878')+(225,))
for i in range(18):
    rr=random.Random(i+100); x=rr.randint(0,W); y=rr.randint(478,582); d.arc((x-18,y-5,x+18,y+6),200,340,fill=rgb('#86AAB0')+(90,),width=1)
d.polygon([(120,486),(248,486),(226,510),(142,510)],fill=rgb('#172A37')+(255,)); d.ellipse((174,438,194,461),fill=rgb('#172A37')+(255,)); d.polygon([(165,461),(203,461),(212,488),(156,488)],fill=rgb('#172A37')+(255,)); d.line((207,487,255,447),fill=rgb('#172A37')+(255,),width=3)
for x in [18,34,49,66]:
    rr=random.Random(x+1); h=rr.randint(105,175); d.line((x,568,x+rr.randint(-9,9),568-h),fill=rgb('#1B3541')+(255,),width=3); d.ellipse((x-5,568-h-12,x+5,568-h+10),fill=rgb('#263E46')+(255,))
im=Image.alpha_composite(im,lay)
save(cover_text(im,'Туман над гаванью','Егор Лесков',title_y=48,title_size=40,line_gap=44),'seed_20.png')

print('generated',len(list(OUT.glob('seed_*.png'))),'covers')
files=sorted(OUT.glob('seed_*.png')); sheet=Image.new('RGB',(5*210,4*325),(245,240,230))
for i,p in enumerate(files):
    im=Image.open(p).resize((200,300),Image.Resampling.LANCZOS); sheet.paste(im,((i%5)*210+5,(i//5)*325+5))
Path(r'D:\AI\Work\inspect').mkdir(exist_ok=True); sheet.save(r'D:\AI\Work\inspect\covers_sheet.jpg',quality=90)
