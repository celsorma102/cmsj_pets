"""Gera a identidade visual CMSJ (pixel art 64x64, ampliada sem suavizar). Uso: python cmsj_brand.py (precisa de Pillow).
Para um projeto novo: escreva uma função como pets() que desenhe na área y=4..44 e acrescente-a em DESIGNS."""
import io, math, random, zipfile
from pathlib import Path
from PIL import Image

N = 64
img = None

def rgb(h): return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)

def put(x, y, c):
    if 0 <= x < N and 0 <= y < N: img.putpixel((x, y), rgb(c) if isinstance(c, str) else c)

def sprite(rows,pal,ox,oy,outline):
    px={(x,y):pal[c] for y,r in enumerate(rows) for x,c in enumerate(r) if c!='.'}
    for (x,y) in px:
        for dx,dy in ((1,0),(-1,0),(0,1),(0,-1),(1,1),(-1,1),(1,-1),(-1,-1)):
            if (x+dx,y+dy) not in px: put(ox+x+dx,oy+y+dy,outline)
    for (x,y),c in px.items(): put(ox+x,oy+y,c)
def mirror(half): return [r+r[::-1] for r in half]

def background():
    random.seed(7)
    # sky: rings around the middle
    for y in range(N):
        for x in range(N):
            d=math.hypot(x-32,y-30)+((x+y)%2)*1.2
            put(x,y,'2f4a78' if d<14 else '2a406a' if d<21 else '24365e' if d<29 else '1f2e50' if d<37 else '1a2744')
    # grass and dirt
    for y in range(41,N):
        for x in range(N):
            if y<43: c='a4df55' if y==41 else '8fd04a'
            elif y<45: c=random.choice(['7ac142']*5+['6aad36'])
            else: c=random.choice(['7d5434']*5+['6b4529']*2+['94673f','8a5c38'])
            put(x,y,c)
    for x in range(N):
        h=random.choice([0,0,1,1,2])
        for k in range(h): put(x,45+k,'6aad36')
        put(x,45+h,'4a2f20')


def lettering(top=50):
    letters={'C':["..######","########","###..###","###.....","###.....","###.....","###..###","########","..######"],
     'M':["###..###","####.###","########","########","###..###","###..###","###..###","###..###","###..###"],
     'S':[".#######","########","###.....","#######.","########",".....###",".....###","########","#######."],
     'J':[".....###",".....###",".....###",".....###",".....###","###..###","###..###","########",".######."]}
    letters['M']=["##....##","###..###","########","########","##.##.##","##....##","##....##","##....##","##....##"]
    for i,ch in enumerate('CMSJ'):
        rows=letters[ch]; ox=11+i*11
        px={(x,y) for y,r in enumerate(rows) for x,c in enumerate(r) if c=='#'}
        for x,y in px:
            for dx in (-1,0,1):
                for dy in (-1,0,1):
                    if (x+dx,y+dy) not in px: put(ox+x+dx,top+y+dy,'26140a')
        for x,y in px: put(ox+x,top+y,'ffffff' if y<3 else 'ffe9a3' if y<6 else 'ffcf45')

def frame():
    edge='0f1426'
    def inside(x,y,i):
        lo,hi=i,N-1-i
        if not(lo<=x<=hi and lo<=y<=hi): return False
        cx=min(x-lo,hi-x); cy=min(y-lo,hi-y)
        return cx+cy>=3-min(i,1) if (cx<4 and cy<4) else True
    for y in range(N):
        for x in range(N):
            if not inside(x,y,0): img.putpixel((x,y),(0,0,0,0))
            elif not inside(x,y,2): put(x,y,edge)

# Os pets são os do próprio jogo: as faces vêm das texturas vanilla, lidas do cliente que o Gradle baixou.
JAR = next(Path.home().glob('.gradle/caches/fabric-loom/26.4/minecraft-client-only.jar'))

def texture(name):
    with zipfile.ZipFile(JAR) as jar:
        return Image.open(io.BytesIO(jar.read(f'assets/minecraft/textures/entity/{name}.png'))).convert('RGBA')

def face(tex, u, v, w, h):
    """O retângulo (u, v, w, h) da textura, como pixels {(x, y): cor}."""
    return {(x, y): tex.getpixel((u + x, v + y)) for y in range(h) for x in range(w) if tex.getpixel((u + x, v + y))[3] > 0}

def pet(layers, ox, oy, scale, outline):
    """Sobrepõe as camadas (pixels, x, y em texels), amplia e contorna."""
    px = {}
    for pixels, lx, ly in layers:
        for (x, y), c in pixels.items():
            for i in range(scale):
                for j in range(scale):
                    px[((lx + x) * scale + i, (ly + y) * scale + j)] = c
    for (x, y) in px:
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if (x + dx, y + dy) not in px: put(ox + x + dx, oy + y + dy, outline)
    for (x, y), c in px.items(): put(ox + x, oy + y, c)

def shade(pixels, factor=0.82):
    return {k: (int(c[0] * factor), int(c[1] * factor), int(c[2] * factor), 255) for k, c in pixels.items()}

def gap(chest, columns):
    """O vão escuro entre as patas da frente."""
    return shade({(x, y): c for (x, y), c in chest.items() if x in columns})

def monster(tex, ox, oy, scale, band, outline):
    """Um mob hostil de frente: cabeça 8x8, coleira com a medalha e o começo do corpo."""
    collar = {(x, 0): rgb(band) for x in range(8)}
    tag = {(0, 0): rgb('ffd84a'), (1, 0): rgb('ffd84a')}
    body_rows = (44 - oy) // scale - 9                      # até a grama
    pet([(face(tex, 20, 20, 8, body_rows), 0, 9), (face(tex, 8, 8, 8, 8), 0, 0), (collar, 0, 8), (tag, 3, 9)],
        ox, oy, scale, outline)

def pets():
    monster(texture('zombie/zombie'), 5, 20, 2, 'e0433d', '10200e')
    monster(texture('skeleton/skeleton'), 43, 20, 2, '3f8ee8', '1c1c22')
    monster(texture('creeper/creeper'), 20, 8, 3, 'e0433d', '0c2a0c')   # na frente, no centro
    up = ["..A..", ".AAA.", "AAAAA", ".BBB.", ".BBB."]
    for x in (8, 51):
        sprite(up, {'A': rgb('b6ffad'), 'B': rgb('3ddc68')}, x, 9, '0c3320')
    for x, y in ((16, 5), (48, 5)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)): put(x + dx, y + dy, 'fff2a8' if (dx, dy) == (0, 0) else 'ffd84a')

def mark():
    """O avatar da marca: um bloco de grama flutuando, com as estrelas."""
    px = {}
    for x in range(32):                      # bloco isométrico: 32 de largura, topo em losango 2:1
        edge = min(x, 31 - x) // 2           # meia altura do losango nesta coluna
        for y in range(7 - edge, 9 + edge):
            px[(x, y)] = '8fd04a' if (x * 7 + y * 3) % 11 else 'a4df55'
        fringe = 2 + (1 if x % 5 in (1, 2) else 0) + (1 if x % 7 == 3 else 0)
        for k, y in enumerate(range(9 + edge, 25 + edge)):
            left = x < 16
            if k < fringe: px[(x, y)] = '6aad36' if left else '578f2c'
            elif (x * 5 + y * 7) % 13 == 0: px[(x, y)] = '6b4529' if left else '533520'
            else: px[(x, y)] = '8a5c38' if left else '6b4529'
    for (x, y) in px:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + dx, y + dy) not in px: put(16 + x + dx, 6 + y + dy, '26140a')
    for (x, y), c in px.items(): put(16 + x, 6 + y, c)
    for x, y in ((9, 12), (54, 10), (10, 34), (53, 32)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)): put(x + dx, y + dy, 'fff2a8' if (dx, dy) == (0, 0) else 'ffd84a')

DESIGNS = {'cmsj-template': None, 'cmsj-pets': pets, 'cmsj-avatar': mark}

for name, content in DESIGNS.items():
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    background()
    if content: content()
    lettering()
    frame()
    img.resize((1024, 1024), Image.NEAREST).save(Path(__file__).with_name(name + '.png'))
    print(name)
