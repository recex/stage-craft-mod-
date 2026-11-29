#!/usr/bin/env python3
"""Gera, a partir de UMA fonte de geometria, o Java do renderer (FixtureGeometry),
os modelos de item 3D, blockstates, lang e loot tables.
Rode na raiz do projeto: python3 tools/gen_assets.py"""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = ROOT + '/src/main/resources'
A = RES + '/assets/stagecraft'
D = RES + '/data/stagecraft'
JAVA = ROOT + '/src/main/java/com/stagecraft/rendering/FixtureGeometry.java'
TEX = 'stagecraft:block/stagecraft_palette'
BODY, METAL, LENS, LIGHT, ACCENT = 0, 1, 2, 3, 4

def B(x0, y0, z0, x1, y1, z1, p, e=0):
    return (x0, y0, z0, x1, y1, z1, p, e)

# ---------- geometrias (pixels do bloco, 0..16) ----------
def mover_yoke():
    return [B(2.5,2,6.5,13.5,3.5,9.5,METAL), B(2.5,3.5,6.5,4.5,13,9.5,BODY),
            B(11.5,3.5,6.5,13.5,13,9.5,BODY), B(1.5,9,7,2.5,11,9,LIGHT), B(13.5,9,7,14.5,11,9,LIGHT)]

G = {}
G['moving_head_beam'] = dict(base=[B(3,0,3,13,2,13,BODY)], pan=mover_yoke(), tilt=[
    B(4.75,5.5,5,11.25,14.5,11,BODY), B(5.5,4,5.5,10.5,5.5,10.5,METAL),
    B(4.7,9.6,4.95,11.3,10.4,11.05,ACCENT), B(5,14.5,5.5,11,15.2,10.5,LIGHT),
    B(5.6,15.2,6,10.4,15.6,10,LENS,1)], pivot=(8,10,8), beam=(8,15.6,8))
G['moving_head_spot'] = dict(base=[B(3,0,3,13,2,13,BODY)], pan=mover_yoke(), tilt=[
    B(4.75,5,5,11.25,12.5,11,BODY), B(5.5,3.5,5.5,10.5,5,10.5,METAL),
    B(4.7,8.5,4.95,11.3,9.3,11.05,ACCENT), B(5.4,12.5,5.4,10.6,14.8,10.6,LIGHT),
    B(5.1,14.8,5.1,10.9,15.2,10.9,METAL), B(5.9,15.2,5.9,10.1,15.6,10.1,LENS,1)],
    pivot=(8,10,8), beam=(8,15.6,8))
G['moving_head_wash'] = dict(base=[B(3,0,3,13,2,13,BODY)], pan=mover_yoke(), tilt=[
    B(4.75,5.5,5,11.25,12,11,BODY), B(5.5,4,5.5,10.5,5.5,10.5,METAL),
    B(4.7,8,4.95,11.3,8.8,11.05,ACCENT), B(4.8,12,4.8,11.2,13.4,11.2,LIGHT),
    B(5.2,13.4,5.2,10.8,13.9,10.8,LENS,1)], pivot=(8,10,8), beam=(8,13.9,8))
G['par_led'] = dict(base=[B(3,0,6.5,13,1,9.5,METAL), B(3,1,6.5,4.75,9,9.5,BODY), B(11.25,1,6.5,13,9,9.5,BODY),
    B(2,5,7.2,3,7,8.8,LIGHT), B(13,5,7.2,14,7,8.8,LIGHT)], pan=[], tilt=[
    B(5,2,5,11,10,11,BODY), B(4.9,5.2,4.9,11.1,6.2,11.1,ACCENT), B(5.5,1,5.5,10.5,2,10.5,METAL),
    B(4.75,10,4.75,11.25,10.8,11.25,LIGHT), B(5.5,10.8,5.5,10.5,11.2,10.5,LENS,1)],
    pivot=(8,6,8), beam=(8,11.2,8))
G['strobe'] = dict(base=[B(0.5,0,6.5,15.5,1,9.5,METAL), B(0.5,1,6.5,2,7,9.5,BODY), B(14,1,6.5,15.5,7,9.5,BODY)],
    pan=[], tilt=[B(2,2,5,14,7,11,BODY), B(2,3.8,4.9,14,4.4,11.1,ACCENT), B(1.8,7,4.8,14.2,7.4,11.2,LIGHT),
    B(2.5,7.4,5.5,7.5,7.8,10.5,LENS,1), B(8.5,7.4,5.5,13.5,7.8,10.5,LENS,1)],
    pivot=(8,4.5,8), beam=(8,7.8,8))
G['laser_rgb'] = dict(base=[B(4,0,4,12,2,12,BODY)], pan=[
    B(5,2,6.5,11,3.5,9.5,METAL), B(4.5,3.5,6.5,6,11,9.5,BODY), B(10,3.5,6.5,11.5,11,9.5,BODY),
    B(3.5,8,7.2,4.5,10,8.8,LIGHT), B(11.5,8,7.2,12.5,10,8.8,LIGHT)], tilt=[
    B(6.25,5.5,6,9.75,12.5,10,BODY), B(6.2,8,5.95,9.8,8.8,10.05,ACCENT), B(6.8,5,6.8,9.2,5.5,9.2,METAL),
    B(6.8,12.5,6.8,9.2,12.9,9.2,LIGHT), B(7.3,12.9,7.3,8.7,13.1,8.7,LENS,1)],
    pivot=(8,9,8), beam=(8,13.1,8))


# ---------- Fase 2b: demais fixtures ----------
def mover(tilt, beam_y):
    return dict(base=[B(3,0,3,13,2,13,BODY)], pan=mover_yoke(), tilt=tilt, pivot=(8,10,8), beam=(8,beam_y,8))
G['moving_head_hybrid'] = mover([
    B(4.75,5,5,11.25,12,11,BODY), B(5.5,3.5,5.5,10.5,5,10.5,METAL), B(4.7,7.5,4.95,11.3,8.1,11.05,ACCENT),
    B(4.7,9,4.95,11.3,9.6,11.05,LIGHT), B(5.3,12,5.3,10.7,14.6,10.7,METAL), B(5,14.6,5,11,15.1,11,LIGHT),
    B(5.8,15.1,5.8,10.2,15.5,10.2,LENS,1)], 15.5)
G['moving_head_profile'] = mover([
    B(4.75,5,5,11.25,11,11,BODY), B(5.5,3.5,5.5,10.5,5,10.5,METAL), B(5.3,11,5.3,10.7,12.5,10.7,LIGHT),
    B(5.6,12.5,5.6,10.4,14.8,10.4,METAL), B(5.2,14.8,5.2,10.8,15.3,10.8,LIGHT),
    B(5.9,15.3,5.9,10.1,15.7,10.1,LENS,1)], 15.7)
G['moving_head_led'] = mover([
    B(4.75,5.5,5,11.25,12,11,BODY), B(5.5,4,5.5,10.5,5.5,10.5,METAL), B(4.8,12,4.8,11.2,13.2,11.2,METAL),
    B(5.2,13.2,5.2,10.8,13.6,10.8,LENS,1), B(7.2,13.6,7.2,8.8,13.7,8.8,LIGHT)], 13.6)
G['moving_head_bsw'] = mover([
    B(4.75,4.5,4.9,11.25,13,11.1,BODY), B(5.5,3,5.5,10.5,4.5,10.5,METAL), B(4.7,6.5,4.85,11.3,7.3,11.15,ACCENT),
    B(4.7,10.5,4.85,11.3,11.2,11.15,ACCENT), B(5.2,13,5.2,10.8,14.6,10.8,LIGHT),
    B(4.9,14.6,4.9,11.1,15.2,11.1,METAL), B(5.5,15.2,5.5,10.5,15.7,10.5,LENS,1)], 15.7)
G['cob_led'] = dict(base=[B(2,0,6.5,14,1,9.5,METAL), B(2,1,6.5,3.5,9.5,9.5,BODY), B(12.5,1,6.5,14,9.5,9.5,BODY),
    B(1,5.5,7.2,2,7.5,8.8,LIGHT), B(14,5.5,7.2,15,7.5,8.8,LIGHT)], pan=[], tilt=[
    B(3.5,2.5,3.5,12.5,9.5,12.5,BODY), B(3.4,5.5,3.4,12.6,6.3,12.6,ACCENT), B(3.5,9.5,3.5,12.5,10.2,12.5,LIGHT),
    B(4.5,10.2,4.5,11.5,10.6,11.5,LENS,1)], pivot=(8,6,8), beam=(8,10.6,8))
G['blinder'] = dict(base=[B(0.5,0,6.5,15.5,1,9.5,METAL), B(0.5,1,6.5,2,8,9.5,BODY), B(14,1,6.5,15.5,8,9.5,BODY)],
    pan=[], tilt=[B(2,2,4.5,14,8,11.5,BODY), B(2,4.5,4.4,14,5.2,11.6,ACCENT), B(1.8,8,4.3,14.2,8.5,11.7,LIGHT),
    B(2.6,8.5,5.2,7.4,8.9,7.8,LENS,1), B(8.6,8.5,5.2,13.4,8.9,7.8,LENS,1),
    B(2.6,8.5,8.2,7.4,8.9,10.8,LENS,1), B(8.6,8.5,8.2,13.4,8.9,10.8,LENS,1)],
    pivot=(8,5,8), beam=(8,8.9,8))
G['atomic_strobe'] = dict(base=[B(0.5,0,6.5,15.5,1,9.5,METAL), B(0.5,1,6.5,2,8,9.5,BODY), B(14,1,6.5,15.5,8,9.5,BODY)],
    pan=[], tilt=[B(2,2,3.5,14,8,12.5,BODY), B(2,4.8,3.4,14,5.4,12.6,ACCENT), B(1.8,8,3.4,14.2,8.6,12.6,LIGHT),
    B(2.6,8.6,4.2,5.2,9,11.8,LENS,1), B(6.7,8.6,4.2,9.3,9,11.8,LENS,1), B(10.8,8.6,4.2,13.4,9,11.8,LENS,1)],
    pivot=(8,5,8), beam=(8,9,8))
G['led_bar'] = dict(base=[B(0,0,6.5,16,1,9.5,METAL), B(0,1,6.5,1.5,6.5,9.5,BODY), B(14.5,1,6.5,16,6.5,9.5,BODY)],
    pan=[], tilt=[B(1.5,2.5,6,14.5,6,10,BODY)] + [B(2+1.5*i,6,6.8,3.2+1.5*i,6.4,9.2,LENS,1) for i in range(8)]
    + [B(1.5,4,5.9,14.5,4.6,10.1,ACCENT)], pivot=(8,4,8), beam=(8,6.4,8))
G['moving_bar'] = dict(base=[B(4,0,4,12,2,12,BODY)], pan=[B(0,2,6.5,16,3.5,9.5,METAL),
    B(0,3.5,6.5,1.2,12,9.5,BODY), B(14.8,3.5,6.5,16,12,9.5,BODY)],
    tilt=[B(1.2,6,6,14.8,12,10,BODY), B(1.2,8.2,5.9,14.8,8.9,10.1,ACCENT)]
    + [B(2+1.5*i,12,6.8,3.2+1.5*i,12.4,9.2,LENS,1) for i in range(8)], pivot=(8,9,8), beam=(8,12.4,8))
G['fresnel'] = dict(base=[B(3,0,6.5,13,1,9.5,METAL), B(3,1,6.5,4.5,9,9.5,BODY), B(11.5,1,6.5,13,9,9.5,BODY),
    B(2,5,7.2,3,7,8.8,LIGHT), B(13,5,7.2,14,7,8.8,LIGHT)], pan=[], tilt=[
    B(4.6,2,4.6,11.4,9,11.4,BODY), B(4.55,5.5,4.55,11.45,6.3,11.45,ACCENT), B(4.7,9,4.7,11.3,10.2,11.3,LIGHT),
    B(5.2,10.2,5.2,10.8,10.8,10.8,METAL), B(5.6,10.8,5.6,10.4,11.2,10.4,LENS,1),
    B(5,10.2,4.2,11,11.8,4.5,METAL), B(5,10.2,11.5,11,11.8,11.8,METAL),
    B(4.2,10.2,5,4.5,11.8,11,METAL), B(11.5,10.2,5,11.8,11.8,11,METAL)], pivot=(8,6,8), beam=(8,11.2,8))
G['ellipsoidal'] = dict(base=[B(3,0,6.5,13,1,9.5,METAL), B(3,1,6.5,4.75,8,9.5,BODY), B(11.25,1,6.5,13,8,9.5,BODY),
    B(2,4.5,7.2,3,6.5,8.8,LIGHT), B(13,4.5,7.2,14,6.5,8.8,LIGHT)], pan=[], tilt=[
    B(5,2,5,11,8,11,BODY), B(4.95,4.5,4.95,11.05,5.3,11.05,ACCENT), B(5.5,8,5.5,10.5,12,10.5,METAL),
    B(5.2,12,5.2,10.8,12.6,10.8,LIGHT), B(5.7,12.6,5.7,10.3,13,10.3,LENS,1)], pivot=(8,5,8), beam=(8,13,8))
G['follow_spot'] = dict(base=[B(3,0,3,13,1.5,13,BODY), B(6.8,1.5,6.8,9.2,5,9.2,METAL)], pan=[
    B(4.5,5,6.5,11.5,6,9.5,METAL), B(4.5,6,6.5,6.1,13,9.5,BODY), B(9.9,6,6.5,11.5,13,9.5,BODY),
    B(3.5,9,7.2,4.5,11,8.8,LIGHT), B(11.5,9,7.2,12.5,11,8.8,LIGHT)], tilt=[
    B(6.2,6.5,5.2,9.8,13.5,10.8,BODY), B(5.8,13.5,5.8,10.2,15,10.2,METAL), B(6.2,15,6.2,9.8,15.4,9.8,LENS,1),
    B(7.5,6.5,10.8,8.5,7.5,13.5,LIGHT), B(6.1,9,5.1,9.9,9.8,10.9,ACCENT)], pivot=(8,10,8), beam=(8,15.4,8))
G['led_screen'] = dict(base=[B(0,0,13,16,16,15.8,BODY), B(0.8,0.8,15.8,15.2,15.2,16,LENS,1)],
    pan=[], tilt=[], pivot=(8,8,8), beam=(8,8,16))
G['led_matrix'] = dict(base=[B(0,0,13,16,16,15.8,BODY)] +
    [B(0.8+3.7*i,0.8+3.7*j,15.8,3.9+3.7*i,3.9+3.7*j,16,LENS,1) for i in range(4) for j in range(4)],
    pan=[], tilt=[], pivot=(8,8,8), beam=(8,8,16))

# ---------- Java ----------
def jrows(rows):
    return 'new float[][]{' + ','.join('{' + ','.join(f'{float(v)}f' for v in r) + '}' for r in rows) + '}'
def jvec(v):
    return 'new float[]{' + ','.join(f'{float(x)}f' for x in v) + '}'

out = ['package com.stagecraft.rendering;', '',
       'import java.util.HashMap;', 'import java.util.Map;', '',
       '/** GERADO por tools/gen_assets.py - não edite à mão. Caixas: {x0,y0,z0,x1,y1,z1,paleta,emissiva}. */',
       'public final class FixtureGeometry {',
       '    public record Geometry(float[][] base, float[][] pan, float[][] tilt, float[] pivot, float[] beam) {}', '',
       '    private static final Map<String, Geometry> MAP = new HashMap<>();', '', '    static {']
for k, g in G.items():
    out.append(f'        MAP.put("{k}", new Geometry({jrows(g["base"])}, {jrows(g["pan"])}, {jrows(g["tilt"])}, '
               f'{jvec(g["pivot"])}, {jvec(g["beam"])}));')
out += ['    }', '', '    public static Geometry get(String id) {', '        return MAP.get(id);', '    }', '',
        '    private FixtureGeometry() {}', '}', '']
open(JAVA, 'w').write('\n'.join(out))

# ---------- JSON ----------
def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=1)

def element(b):
    face = {'uv': [b[6], 0, b[6] + 1, 1], 'texture': '#0'}
    return {'from': list(b[:3]), 'to': list(b[3:6]), 'faces': {k: face for k in ['north','south','east','west','up','down']}}

def model(boxes):
    return {'parent': 'minecraft:block/block', 'textures': {'0': TEX, 'particle': TEX},
            'elements': [element(b) for b in boxes]}

w(A + '/models/block/fixture_particle.json', {'textures': {'particle': TEX}})
for k, g in G.items():
    w(A + f'/models/item/{k}.json', model(g['base'] + g['pan'] + g['tilt']))
    variants = {f'facing={f},hanging={h}': {'model': 'stagecraft:block/fixture_particle'}
                for f in ['north','south','east','west'] for h in ['true','false']}
    w(A + f'/blockstates/{k}.json', {'variants': variants})

# truss: eixo canônico Y, permutado para X e Z
def truss():
    t = []
    for x in (0, 14):
        for z in (0, 14):
            t.append((x, 0, z, x + 2, 16, z + 2, METAL))
    for y0, y1 in ((0, 2), (14, 16), (7.5, 8.5)):
        for z in (0, 14): t.append((0, y0, z, 16, y1, z + 2, METAL))
        for x in (0, 14): t.append((x, y0, 0, x + 2, y1, 16, METAL))
    return t
def perm(b, axis):
    x0, y0, z0, x1, y1, z1, p = b
    if axis == 'x': return (y0, x0, z0, y1, x1, z1, p)
    if axis == 'z': return (x0, z0, y0, x1, z1, y1, p)
    return b
for ax in 'xyz':
    w(A + f'/models/block/truss_{ax}.json', model([perm(b, ax) for b in truss()]))
w(A + '/models/item/truss_square.json', {'parent': 'stagecraft:block/truss_y'})
w(A + '/blockstates/truss_square.json', {'variants': {f'axis={a}': {'model': f'stagecraft:block/truss_{a}'} for a in 'xyz'}})

# máquina de fumaça (frente = norte)
smoke = [B(2,0,3,14,6,13,BODY), B(6,2,0,10,5,3,LIGHT), B(2,6,4,6,6.8,8,METAL), B(10,6,5,12,7,7,ACCENT),
         B(3,0,3.5,5,1,5.5,METAL), B(11,0,10.5,13,1,12.5,METAL)]
w(A + '/models/block/smoke_machine.json', model(smoke))
w(A + '/models/item/smoke_machine.json', {'parent': 'stagecraft:block/smoke_machine'})
rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
sv = {}
for f, y in rot.items():
    for a in ('true', 'false'):
        for p in ('true', 'false'):
            e = {'model': 'stagecraft:block/smoke_machine'}
            if y: e['y'] = y
            sv[f'active={a},facing={f},powered={p}'] = e
w(A + '/blockstates/smoke_machine.json', {'variants': sv})


# truss triangular (corrente central no lugar das diagonais) e circular (octógono)
def truss_tri():
    t = [(0,0,0,2,16,2,METAL), (14,0,0,16,16,2,METAL), (7,0,14,9,16,16,METAL)]
    for y0, y1 in ((0,2),(14,16),(7.5,8.5)):
        t.append((0,y0,0,16,y1,2,METAL))      # barra de base
        t.append((7,y0,0,9,y1,16,METAL))      # barra central até o vértice
    return t
def truss_circ():
    import math
    t = []
    for k in range(8):
        a = math.radians(45*k)
        cx, cz = 8 + 6*math.cos(a), 8 + 6*math.sin(a)
        t.append((round(cx-1,2),0,round(cz-1,2),round(cx+1,2),16,round(cz+1,2),METAL))
    for y0, y1 in ((0,2),(14,16),(7.5,8.5)):
        t.append((2,y0,7,14,y1,9,METAL)); t.append((7,y0,2,9,y1,14,METAL))
    return t
for name, fn in (('truss_triangular', truss_tri), ('truss_circular', truss_circ)):
    for ax in 'xyz':
        w(A + f'/models/block/{name}_{ax}.json', model([perm(b, ax) for b in fn()]))
    w(A + f'/models/item/{name}.json', {'parent': f'stagecraft:block/{name}_y'})
    w(A + f'/blockstates/{name}.json', {'variants': {f'axis={a}': {'model': f'stagecraft:block/{name}_{a}'} for a in 'xyz'}})

# estruturas estáticas (uma variante, sem rotação)
def static_block(name, boxes):
    w(A + f'/models/block/{name}.json', model(boxes))
    w(A + f'/models/item/{name}.json', {'parent': f'stagecraft:block/{name}'})
    w(A + f'/blockstates/{name}.json', {'variants': {'': {'model': f'stagecraft:block/{name}'}}})

static_block('stage_platform', [B(0,0,0,16,7,16,BODY), B(0,7,0,16,8,16,METAL),
    B(0,3,0,1,5,1,ACCENT), B(15,3,0,16,5,1,ACCENT), B(0,3,15,1,5,16,ACCENT), B(15,3,15,16,5,16,ACCENT)])
static_block('road_case', [B(0.5,0,0.5,15.5,14,15.5,BODY), B(0,0,0,2,14,2,METAL), B(14,0,0,16,14,2,METAL),
    B(0,0,14,2,14,16,METAL), B(14,0,14,16,14,16,METAL), B(0.3,10,0.3,15.7,10.8,15.7,ACCENT),
    B(6,6,0.2,10,8.5,0.5,LIGHT), B(6,6,15.5,10,8.5,15.8,LIGHT)])
static_block('light_tower', [B(0,0,0,2.5,16,2.5,METAL), B(13.5,0,0,16,16,2.5,METAL), B(0,0,13.5,2.5,16,16,METAL),
    B(13.5,0,13.5,16,16,16,METAL), B(0,0,0,16,1.5,16,BODY), B(0,5,0,16,6.5,2.5,METAL), B(0,5,13.5,16,6.5,16,METAL),
    B(0,5,0,2.5,6.5,16,METAL), B(13.5,5,0,16,6.5,16,METAL), B(0,10.5,0,16,12,2.5,METAL), B(0,10.5,13.5,16,12,16,METAL),
    B(0,10.5,0,2.5,12,16,METAL), B(13.5,10.5,0,16,12,16,METAL), B(0,14.5,0,16,16,16,BODY),
    B(1,14,1,2,14.5,2,ACCENT), B(14,14,1,15,14.5,2,ACCENT), B(1,14,14,2,14.5,15,ACCENT), B(14,14,14,15,14.5,15,ACCENT)])
static_block('truss_base', [B(1,0,1,15,1.5,15,METAL), B(1,1.5,1,3,2,3,ACCENT), B(13,1.5,1,15,2,3,ACCENT),
    B(1,1.5,13,3,2,15,ACCENT), B(13,1.5,13,15,2,15,ACCENT), B(6,1.5,6,10,16,10,METAL),
    B(5,1.5,7,6,6,9,BODY), B(10,1.5,7,11,6,9,BODY), B(7,1.5,5,9,6,6,BODY), B(7,1.5,10,9,6,11,BODY)])
static_block('truss_corner', [B(2,2,2,14,14,14,METAL), B(5,0,5,11,2,11,LIGHT), B(5,14,5,11,16,11,LIGHT),
    B(0,5,5,2,11,11,LIGHT), B(14,5,5,16,11,11,LIGHT), B(5,5,0,11,11,2,LIGHT), B(5,5,14,11,11,16,LIGHT),
    B(1.8,1.8,1.8,14.2,2.4,14.2,ACCENT)])

# máquinas (frente = norte) -> fumaça e haze
def machine(name, boxes):
    w(A + f'/models/block/{name}.json', model(boxes))
    w(A + f'/models/item/{name}.json', {'parent': f'stagecraft:block/{name}'})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    sv = {}
    for f, y in rot.items():
        for a in ('true', 'false'):
            for p in ('true', 'false'):
                e = {'model': f'stagecraft:block/{name}'}
                if y: e['y'] = y
                sv[f'active={a},facing={f},powered={p}'] = e
    w(A + f'/blockstates/{name}.json', {'variants': sv})

machine('smoke_machine', [B(2,0,3,14,6,13,BODY), B(6,2,0,10,5,3,LIGHT), B(2,6,4,6,6.8,8,METAL), B(10,6,5,12,7,7,ACCENT),
    B(3,0,3.5,5,1,5.5,METAL), B(11,0,10.5,13,1,12.5,METAL)])
machine('haze_machine', [B(3,0,2,13,7,14,BODY), B(7,3,0,9,5,2,LIGHT), B(4,7,4,12,7.6,12,METAL),
    B(3,2,1.9,13,2.8,2,ACCENT), B(10,7,10,12,7.8,12,ACCENT)])


# mesa de iluminação (frente = norte) e controle portátil
def facing_block(name, boxes):
    w(A + f'/models/block/{name}.json', model(boxes))
    w(A + f'/models/item/{name}.json', {'parent': f'stagecraft:block/{name}'})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    v = {}
    for f, y in rot.items():
        e = {'model': f'stagecraft:block/{name}'}
        if y: e['y'] = y
        v[f'facing={f}'] = e
    w(A + f'/blockstates/{name}.json', {'variants': v})

console = [B(0,0,0,16,8,16,BODY), B(0,8,0,16,9,6,METAL), B(0,8,6,16,10,16,BODY),
           B(1.5,10,6,14.5,14,7.2,LIGHT), B(2,10.5,5.8,14,13.5,6,LENS)]
for i in range(8):
    x = 1.5 + 1.75 * i
    console.append(B(x, 9, 1.5, x + 1, 9.6, 4.5, LIGHT))
    console.append(B(x - 0.3, 9.6, 2 + (i % 3), x + 1.3, 10.4, 3 + (i % 3), ACCENT))
facing_block('lighting_console', console)

import zlib, struct
def png16(rows):
    raw = b''.join(b'\x00' + b''.join(bytes(px) for px in r) for r in rows)
    def ch(t, d):
        c = struct.pack('>I', len(d)) + t + d
        return c + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)
    return b'\x89PNG\r\n\x1a\n' + ch(b'IHDR', struct.pack('>IIBBBBB', 16, 16, 8, 6, 0, 0, 0)) + ch(b'IDAT', zlib.compress(raw)) + ch(b'IEND', b'')
T = (0, 0, 0, 0); BO = (40, 43, 52, 255); ED = (80, 86, 100, 255); SC = (34, 199, 184, 255)
BT = [(196, 24, 44, 255), (255, 179, 71, 255), (60, 200, 90, 255), (60, 140, 255, 255)]
g = [[T] * 16 for _ in range(16)]
for y in range(1, 15):
    for x in range(4, 12):
        g[y][x] = ED if (y in (1, 14) or x in (4, 11)) else BO
for y in range(3, 7):
    for x in range(5, 11): g[y][x] = SC
for k in range(4):
    g[9][5 + k * 2 - (1 if k > 2 else 0) if False else 5 + (k if k < 3 else 3) * 2 - (0)] = BT[k]
for k in range(4):
    g[11][5 + k * 2 if k < 3 else 10] = BT[(k + 1) % 4]
os.makedirs(A + '/textures/item', exist_ok=True)
open(A + '/textures/item/lighting_remote.png', 'wb').write(png16(g))
w(A + '/models/item/lighting_remote.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'stagecraft:item/lighting_remote'}})

# ícone do editor de palco: grade com um ponto de mira
E = [[T] * 16 for _ in range(16)]
for y in range(2, 14):
    for x in range(2, 14): E[y][x] = BO
for k in (5, 8, 11):
    for t in range(2, 14):
        E[k][t] = SC
        E[t][k] = SC
for (yy, xx) in ((7, 7), (7, 8), (8, 7), (8, 8)): E[yy][xx] = (255, 179, 71, 255)
open(A + '/textures/item/stage_editor.png', 'wb').write(png16(E))
w(A + '/models/item/stage_editor.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'stagecraft:item/stage_editor'}})
# lang + loot
en = {'moving_head_beam': 'Moving Head Beam', 'moving_head_spot': 'Moving Head Spot', 'moving_head_wash': 'Moving Head Wash',
      'moving_head_hybrid': 'Moving Head Hybrid', 'moving_head_profile': 'Moving Head Profile',
      'moving_head_led': 'Moving Head LED', 'moving_head_bsw': 'Moving Head BSW', 'par_led': 'Par LED',
      'cob_led': 'COB LED', 'strobe': 'Strobe', 'blinder': 'Blinder', 'atomic_strobe': 'Atomic Strobe',
      'laser_rgb': 'Laser RGB', 'led_bar': 'LED Bar', 'moving_bar': 'Moving Bar', 'fresnel': 'Fresnel',
      'ellipsoidal': 'Ellipsoidal', 'follow_spot': 'Follow Spot', 'led_screen': 'LED Screen',
      'led_matrix': 'LED Matrix Panel', 'truss_square': 'Square Truss', 'truss_triangular': 'Triangular Truss',
      'truss_circular': 'Circular Truss', 'truss_base': 'Truss Base', 'truss_corner': 'Truss Corner Connector',
      'light_tower': 'Lighting Tower', 'stage_platform': 'Stage Platform', 'road_case': 'Equipment Road Case',
      'smoke_machine': 'Smoke Machine', 'haze_machine': 'Haze Machine',
      'lighting_console': 'Lighting Console'}
pt = dict(en)
pt.update({'led_bar': 'Barra LED', 'led_screen': 'Telão LED', 'led_matrix': 'Painel de Matriz LED',
           'truss_square': 'Truss Quadrado', 'truss_triangular': 'Truss Triangular', 'truss_circular': 'Truss Circular',
           'truss_base': 'Base de Truss', 'truss_corner': 'Conector de Truss (Canto)', 'light_tower': 'Torre de Iluminação',
           'stage_platform': 'Plataforma de Palco', 'road_case': 'Case de Equipamento',
           'smoke_machine': 'Máquina de Fumaça', 'haze_machine': 'Máquina de Haze',
           'lighting_console': 'Mesa de Iluminação'})
for fname, d in (('en_us', en), ('pt_br', pt)):
    lang = {'itemGroup.stagecraft': 'STAGECRAFT 3D'}
    lang.update({f'block.stagecraft.{k}': v for k, v in d.items()})
    if fname == 'pt_br':
        lang['item.stagecraft.lighting_remote'] = 'Controle de Iluminação'
        lang['item.stagecraft.stage_editor'] = 'Editor de Palco'
        lang['message.stagecraft.no_permission'] = 'Você precisa ser operador ou estar no modo criativo para usar a controladora.'
    else:
        lang['item.stagecraft.lighting_remote'] = 'Lighting Remote'
        lang['item.stagecraft.stage_editor'] = 'Stage Editor'
        lang['message.stagecraft.no_permission'] = 'You must be an operator or in creative mode to use the console.'
    w(A + f'/lang/{fname}.json', lang)
for k in en:
    w(D + f'/loot_tables/blocks/{k}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1,
        'entries': [{'type': 'minecraft:item', 'name': f'stagecraft:{k}'}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
print('gerado:', len(G), 'fixtures +', len(en) - len(G), 'blocos de estrutura/máquinas')
