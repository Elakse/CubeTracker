"""Renders the rank pictures into assets/ranks/. See README.md.
   python render.py preview gold gold:rusty        quick look at piece and banner, into ./out/preview
   python render.py still [ids…]                   final pieces, normal and rusty
   python render.py banner [ids…]                  final banners, normal and rusty
   python render.py empty [ids…]                   the banner without the piece's shadow and light, for the unlock
   python render.py sway [ids…]                    the front, 35 frames: a card's own movement
   python render.py turn [ids…]                    the way round behind it, 30 frames: with sway, one full turn for the unlock
   python render.py rusty [ids…]                   the 13 stiff frames of a rusty piece
Finished frames are kept in ./out and skipped next time: delete one to redo it."""
import math, os, sys
import cv2, numpy as np
from PIL import Image
import looks_light, looks_fine, banners
from looks_light import *
from post import post
HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.join(HERE, 'out'); ASSETS = os.path.join(HERE, '..', '..', 'assets', 'ranks')
ALL = 'clay stone bronze steel gold ember obsidian sapphire prism aurora nebula eclipse'.split()
SAMPLES = dict(aurora=160, prism=200, sapphire=160)           # everything else 110
SWAY_SAMPLES = dict(aurora=64, prism=72, sapphire=64, nebula=24)         # everything else 48
FRAMES, COLS, YAW, PITCH = 35, 6, 26, 8                       # keep FRAMES and COLS equal to the ones in assets/rank-cards.js
TURN, RUSTY, RUSTY_COLS, RUSTY_YAW, RUSTY_PITCH = 30, 13, 5, 15, 5   # TURN: see BACK in assets/reward-ranks.js; RUSTY: see rank-cards.js
FINE = ('obsidian', 'steel', 'nebula')
LOOKS = {name: getattr(looks_fine, name) if name in FINE else globals()[name] for name in ALL}
LOOKS['gold'] = lambda e, rusty: looks_fine.gold(e, 1) if rusty else gold(e)
banners.steel, banners.nebula = looks_fine.ban.steel, looks_fine.ban.nebula

def webp(image, name, quality):
    os.makedirs(ASSETS, exist_ok=True); code = cv2.COLOR_BGRA2RGBA if image.shape[2] == 4 else cv2.COLOR_BGR2RGB
    Image.fromarray(cv2.cvtColor(image, code)).save(os.path.join(ASSETS, name + '.webp'), 'WEBP', quality=quality, alpha_quality=92, method=5)
def target(*parts):
    path = os.path.join(OUT, *parts); os.makedirs(os.path.dirname(path), exist_ok=True); return path
def suffix(rusty): return '-rusty' if rusty else ''
def build(name, rusty, size, samples):
    reset(size, samples); e = rig(); LOOKS[name](e, rusty); return e
def shoot(e, name, rusty, path, yaw=0, pitch=0, phase=0):
    pose(e, yaw, pitch); render(path, name in LIGHT); post(name, rusty, path, phase); return path
def still(name, rusty, size=760, samples=None, folder='still'):
    path = target(folder, name + suffix(rusty) + '.png')
    if folder == 'preview' or not os.path.exists(path):
        shoot(build(name, rusty, size, samples or SAMPLES.get(name, 110)), name, rusty, path)
    return path
def banner(name, rusty, size=560, samples=64, folder='banner'):
    path = target(folder, name + '-banner' + suffix(rusty) + '.png')
    if folder == 'preview' or not os.path.exists(path): banners.stage(size, samples); getattr(banners, name)(rusty); render(path)
    return path
def empty(name):
    path = target('banner', name + '-empty.png')
    if not os.path.exists(path): banners.EMPTY[0] = 1; banners.stage(560, 48); getattr(banners, name)(0); render(path); banners.EMPTY[0] = 0
    webp(cv2.imread(path), name + '-empty', 84)
def sway(name):
    e = None; paths = []
    for i in range(FRAMES):
        path = target(name, f'{i:02d}.png'); paths.append(path)
        if os.path.exists(path): continue
        u = i / (FRAMES - 1) * 2 - 1
        if e is None: e = build(name, 0, 480, SWAY_SAMPLES.get(name, 48))
        shoot(e, name, 0, path, u * YAW, u * PITCH, u * 3)
    sheet(paths, COLS, name + '-sway', 70 if name in ('aurora', 'nebula', 'eclipse') else 80)
def sheet(paths, cols, name, quality):
    f = [cv2.imread(p, -1) for p in paths]; f += [f[0] * 0] * (-len(f) % cols)
    webp(np.vstack([np.hstack(f[i:i + cols]) for i in range(0, len(f), cols)]), name, quality)
def behind(i):
    """yaw and pitch of frame i of the turn: from 26 to 334 degrees, slow at both ends, on the same curve as the sway"""
    s = (i + 1) / (TURN + 1) * 2 - 1; yaw = 180 + 154 * (.9 * (1.5 * s - .5 * s ** 3) + .1 * s); return yaw, 18.25 * math.sin(math.radians(yaw))
def turn(name):
    e = None; paths = []; samples = dict(aurora=56, prism=64, sapphire=56, nebula=20).get(name, 40)
    for i in range(TURN):
        path = target('turn', name, f'{i:02d}.png'); paths.append(path)
        if os.path.exists(path): continue
        yaw, pitch = behind(i)
        if e is None: e = build(name, 0, 480, samples)
        bpy.context.scene.cycles.samples = samples if min(i, TURN - 1 - i) < 5 else samples // 2      # the middle flies by
        shoot(e, name, 0, path, yaw, pitch, yaw / 26 * 3)
    sheet(paths, COLS, name + '-turn', 64 if name in ('aurora', 'nebula', 'eclipse') else 74)
def rusty(name):
    e = None; paths = []
    for i in range(RUSTY):
        path = target('rusty', name, f'{i:02d}.png'); paths.append(path); u = i / (RUSTY - 1) * 2 - 1
        if os.path.exists(path): continue
        if e is None: e = build(name, 1, 480, dict(aurora=56, prism=64, sapphire=56, nebula=20).get(name, 44))
        shoot(e, name, 1, path, u * RUSTY_YAW, u * RUSTY_PITCH)
    sheet(paths, RUSTY_COLS, name + '-rusty-sway', 70 if name in ('aurora', 'nebula', 'eclipse') else 80)

if __name__ == '__main__':
    mode, *ids = sys.argv[1:] or ['help']
    if mode == 'preview':
        for a in ids or ALL: n, _, r = a.partition(':'); print(still(n, int(bool(r)), 420, 48, 'preview'), banner(n, int(bool(r)), 300, 40, 'preview'))
    elif mode == 'still':
        for n in ids or ALL:
            for r in (0, 1): webp(cv2.imread(still(n, r), -1), n + suffix(r), 88)
    elif mode == 'banner':
        for n in ids or ALL:
            for r in (0, 1): webp(cv2.imread(banner(n, r)), n + '-banner' + suffix(r), 84)
    elif mode in ('empty', 'sway', 'turn', 'rusty'):
        for n in ids or ALL: globals()[mode](n)
    else: print(__doc__)
