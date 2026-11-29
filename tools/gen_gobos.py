#!/usr/bin/env python3
"""Gera o atlas de gobos: 4x4 tiles de 48px. Linhas 0-1 = padrões nítidos (gobos 0..7),
linhas 2-3 = os mesmos padrões desfocados (usados quando o foco está baixo).
Máscara no canal vermelho. Rode na raiz: python3 tools/gen_gobos.py"""
import math, os, struct, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = ROOT + '/src/main/resources/assets/stagecraft/textures/gobo/atlas.png'
T = 48

def pattern(i, x, y):
    r = math.hypot(x, y); th = math.atan2(y, x)
    if r > 0.97: return 0.0
    if i == 0: return 1.0                                           # aberto
    if i == 1:                                                      # pontos
        fx = ((x + 1) / 0.5) % 1 - 0.5; fy = ((y + 1) / 0.5) % 1 - 0.5
        return 1.0 if math.hypot(fx, fy) < 0.28 else 0.0
    if i == 2: return 1.0 if r < 0.55 + 0.4 * math.cos(5 * (th + math.pi / 2)) else 0.0   # estrela
    if i == 3: return 1.0 if math.sin((y + 1) * math.pi * 2.5) > 0.15 else 0.0            # listras
    if i == 4: return 1.0 if 0.55 < r < 0.85 else 0.0                                      # anel
    if i == 5:                                                                             # triângulo
        def sgn(ax, ay, bx, by, cx, cy): return (ax - cx) * (by - cy) - (bx - cx) * (ay - cy)
        v1, v2, v3 = (0, 0.8), (-0.7, -0.5), (0.7, -0.5)
        d1, d2, d3 = sgn(x, y, *v1, *v2), sgn(x, y, *v2, *v3), sgn(x, y, *v3, *v1)
        neg = d1 < 0 or d2 < 0 or d3 < 0; pos = d1 > 0 or d2 > 0 or d3 > 0
        return 0.0 if (neg and pos) else 1.0
    if i == 6: return 1.0 if (abs(x) < 0.2 or abs(y) < 0.2) else 0.0                       # cruz
    n = math.sin(7 * x + 3 * y) * math.sin(5 * y - 2 * x) + math.sin(11 * x) * math.sin(9 * y)
    return 1.0 if n > 0.15 else 0.0                                                        # breakup

def tile(i):
    sub = [(-0.25, -0.25), (0.25, -0.25), (-0.25, 0.25), (0.25, 0.25)]  # 2x2 supersampling
    g = [[0.0] * T for _ in range(T)]
    for py in range(T):
        for px in range(T):
            acc = 0.0
            for ox, oy in sub:
                x = ((px + 0.5 + ox) / T) * 2 - 1
                y = 1 - ((py + 0.5 + oy) / T) * 2
                acc += pattern(i, x, y)
            g[py][px] = acc / 4
    return g

def blur(g, passes=3):
    for _ in range(passes):
        n = [[0.0] * T for _ in range(T)]
        for y in range(T):
            for x in range(T):
                s = c = 0
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        xx, yy = x + dx, y + dy
                        if 0 <= xx < T and 0 <= yy < T:
                            s += g[yy][xx]; c += 1
                n[y][x] = s / c
        g = n
    return g

W = 4 * T
img = [[0] * W for _ in range(W)]
for i in range(8):
    sharp = tile(i); soft = blur(sharp)
    for (g, row) in ((sharp, i // 4), (soft, i // 4 + 2)):
        for y in range(T):
            for x in range(T):
                img[row * T + y][(i % 4) * T + x] = int(max(0.0, min(1.0, g[y][x])) * 255)

raw = b''
for y in range(W):
    raw += b'\x00' + b''.join(bytes((v, v, v, 255)) for v in img[y])
def chunk(t, d):
    c = struct.pack('>I', len(d)) + t + d
    return c + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', W, W, 8, 6, 0, 0, 0)) \
      + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
os.makedirs(os.path.dirname(OUT), exist_ok=True)
open(OUT, 'wb').write(png)
print('atlas', W, 'x', W, '->', OUT)
