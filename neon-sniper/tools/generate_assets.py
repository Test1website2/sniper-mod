#!/usr/bin/env python3
"""
Generates every asset for the Neon Sniper mod:
  - 16x16 palette texture
  - ~55 item models (idle + animation keyframes: fire/bolt, reload, sprint, scope raise)
  - the item definition (items/sniper_rifle.json) that picks a keyframe from custom_model_data[0]

Run from the project root:   python3 tools/generate_assets.py
Tune first-person placement by editing BASE below, then re-run.
"""
import json, math, os, struct, zlib

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
MOD = "neonsniper"
RES = os.path.join(ROOT, "src/main/resources/assets", MOD)
MODEL_DIR = os.path.join(RES, "models/item/sniper_rifle")
os.makedirs(MODEL_DIR, exist_ok=True)
os.makedirs(os.path.join(RES, "textures/item"), exist_ok=True)
os.makedirs(os.path.join(RES, "items"), exist_ok=True)

# ----------------------------------------------------------------- texture
PALETTE = {
    "body":     (0, 0, (0x22, 0x25, 0x2C)),
    "mid":      (1, 0, (0x3B, 0x41, 0x4D)),
    "black":    (2, 0, (0x0B, 0x0C, 0x0F)),
    "steel":    (3, 0, (0x6B, 0x75, 0x85)),
    "cyan":     (0, 1, (0x18, 0xE4, 0xFF)),
    "blue":     (1, 1, (0x2F, 0x80, 0xFF)),
    "white":    (2, 1, (0xE8, 0xFD, 0xFF)),
    "deep":     (3, 1, (0x0C, 0x2F, 0x7A)),
    "lens":     (0, 2, (0x06, 0x20, 0x2C)),
    "lensglow": (1, 2, (0x22, 0xB4, 0xE0)),
    "rubber":   (2, 2, (0x15, 0x16, 0x1A)),
    "panel":    (3, 2, (0x2A, 0x3A, 0x55)),
}

def write_png(path, w, h, rows):
    raw = b"".join(b"\x00" + bytes(c for px in row for c in px) for row in rows)
    def chunk(t, d):
        c = struct.pack(">I", len(d)) + t + d
        return c + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    with open(path, "wb") as f:
        f.write(png)

rows = [[(0, 0, 0, 255)] * 16 for _ in range(16)]
for name, (bx, by, (r_, g_, b_)) in PALETTE.items():
    for y in range(by * 4, by * 4 + 4):
        for x in range(bx * 4, bx * 4 + 4):
            rows[y][x] = (r_, g_, b_, 255)
write_png(os.path.join(RES, "textures/item/sniper_rifle.png"), 16, 16, rows)

def uv(mat):
    bx, by, _ = PALETTE[mat]
    return [bx * 4 + 1, by * 4 + 1, bx * 4 + 3, by * 4 + 3]

# ----------------------------------------------------------------- geometry
# Barrel points along +X, top is +Y, right side of the gun is +Z.  Grip sits at x=8 (model centre).
def cube(frm, to, mat, neon=False):
    faces = {f: {"uv": uv(mat), "texture": "#0"} for f in ("north", "east", "south", "west", "up", "down")}
    e = {"from": [round(v, 3) for v in frm], "to": [round(v, 3) for v in to], "faces": faces}
    if neon:
        e["shade"] = False
        e["light_emission"] = 15
    return e

def gun(mag_dy=0.0, mag_vis=True, bolt=0.0, lift=0.0):
    E = []
    def add(frm, to, mat, neon=False):
        E.append(cube(frm, to, mat, neon))
    # stock
    add([-10, 5.5, 7.3], [-9, 10.7, 8.7], "rubber")
    add([-9, 6.2, 7.2], [1, 10.2, 8.8], "mid")
    add([-8, 10.2, 7.5], [-2, 11.4, 8.5], "body")
    add([-8.5, 8.2, 8.8], [0, 8.7, 8.9], "cyan", True)
    add([-8.5, 8.2, 7.1], [0, 8.7, 7.2], "cyan", True)
    # receiver + energy core windows
    add([1, 6.5, 6.8], [17, 11, 9.2], "body")
    add([4, 8.2, 9.2], [13, 9.4, 9.3], "blue", True)
    add([4, 8.2, 6.7], [13, 9.4, 6.8], "blue", True)
    add([2, 6.9, 9.2], [16, 7.3, 9.28], "cyan", True)
    add([2, 6.9, 6.72], [16, 7.3, 6.8], "cyan", True)
    add([3, 11, 7.4], [15, 11.6, 8.6], "black")                 # rail
    add([6, 9.5, 9.2], [10, 10.5, 9.3], "black")                # ejection port
    # grip + trigger group
    add([2.5, 1, 7.3], [5.5, 6.5, 8.7], "rubber")
    add([5.5, 5.2, 7.7], [10, 5.8, 8.3], "mid")
    add([9.5, 5.2, 7.7], [10, 6.5, 8.3], "mid")
    add([7, 5.8, 7.85], [7.6, 7, 8.15], "steel")
    # magazine (animated)
    if mag_vis:
        add([10.5, -1.5 + mag_dy, 7.1], [14, 6.6 + mag_dy, 8.9], "panel")
        add([11.2, 0.5 + mag_dy, 8.9], [13.3, 5 + mag_dy, 9.0], "cyan", True)
        add([11.2, 0.5 + mag_dy, 7.0], [13.3, 5 + mag_dy, 7.1], "cyan", True)
    # forend, bipod, suppressor
    add([17, 6.8, 6.9], [24, 10.2, 9.1], "mid")
    add([18, 8.0, 9.1], [23, 8.6, 9.2], "cyan", True)
    add([18, 8.0, 6.8], [23, 8.6, 6.9], "cyan", True)
    add([17, 6.2, 7.6], [24, 6.8, 8.4], "black")
    add([19, 5.2, 7.4], [22, 6.2, 8.6], "steel")
    add([24, 8.0, 7.3], [24.6, 9.4, 8.7], "steel")
    add([24.5, 7.5, 6.9], [32, 10.2, 9.1], "body")
    add([26, 7.4, 6.8], [26.6, 10.3, 9.2], "cyan", True)
    add([29, 7.4, 6.8], [29.6, 10.3, 9.2], "cyan", True)
    add([31.4, 7.9, 7.3], [32.0, 9.8, 8.7], "black")
    # bolt handle (animated: slides back, lifts)
    add([3 - bolt, 8.4, 7.6], [9 - bolt, 9.4, 8.4], "steel")
    add([5 - bolt, 8.6 + lift, 9.2], [7 - bolt, 9.6 + lift, 11.0], "steel")
    add([4.8 - bolt, 8.3 + lift, 11.0], [7.2 - bolt, 9.9 + lift, 12.2], "white", True)
    # scope
    add([5, 11.6, 7.5], [7, 12.4, 8.5], "black")
    add([11, 11.6, 7.5], [13, 12.4, 8.5], "black")
    add([3, 12.2, 6.9], [15, 14.4, 9.1], "body")
    add([14, 11.9, 6.4], [17.5, 14.7, 9.6], "mid")
    add([17.5, 12.3, 7.0], [17.7, 14.3, 9.0], "lens")
    add([17.55, 12.8, 7.5], [17.78, 13.8, 8.5], "lensglow", True)
    add([0.5, 11.9, 6.6], [3, 14.7, 9.4], "mid")
    add([0.3, 12.4, 7.2], [0.5, 14.2, 8.8], "lens")
    add([8, 12.1, 6.8], [8.6, 14.5, 9.2], "cyan", True)
    add([5.2, 12.1, 6.85], [6.8, 14.5, 9.15], "rubber")
    add([8.8, 14.4, 7.5], [10.8, 15.4, 8.5], "steel")
    add([9.2, 15.4, 7.8], [10.4, 15.6, 8.2], "cyan", True)
    add([8.8, 12.8, 9.1], [10.8, 13.8, 10.0], "steel")
    add([9.2, 13.0, 10.0], [10.4, 13.6, 10.2], "cyan", True)
    return E

# ----------------------------------------------------------------- display transforms
def r(v):
    return round(v, 3)

BASE = dict(rx=0.0, ry=90.0, rz=3.0, tx=-3.0, ty=0.0, tz=0.0, s=0.5)   # first-person idle pose
ZERO = dict(rx=0.0, ry=0.0, rz=0.0, tx=0.0, ty=0.0, tz=0.0)

STATIC_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 90], "translation": [0, 1.0, 2.5], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_lefthand":  {"rotation": [0, -90, -90], "translation": [0, 1.0, 2.5], "scale": [0.5, 0.5, 0.5]},
    "gui":     {"rotation": [15, -30, 0], "translation": [-1, 0, 0], "scale": [0.35, 0.35, 0.35]},
    "ground":  {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.35, 0.35, 0.35]},
    "fixed":   {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "head":    {"rotation": [0, 180, 0], "translation": [0, 8, 0], "scale": [0.5, 0.5, 0.5]},
}

def fp_display(delta):
    p = {k: BASE[k] + delta.get(k, 0.0) for k in ("rx", "ry", "rz", "tx", "ty", "tz")}
    s = BASE["s"]
    return {
        "firstperson_righthand": {"rotation": [r(p["rx"]), r(p["ry"]), r(p["rz"])],
                                  "translation": [r(p["tx"]), r(p["ty"]), r(p["tz"])], "scale": [s, s, s]},
        "firstperson_lefthand": {"rotation": [r(p["rx"]), r(-p["ry"]), r(-p["rz"])],
                                 "translation": [r(p["tx"]), r(p["ty"]), r(p["tz"])], "scale": [s, s, s]},
    }

def write_model(frame_id, delta, mag_dy=0.0, mag_vis=True, bolt=0.0, lift=0.0):
    display = dict(STATIC_DISPLAY)
    display.update(fp_display(delta))
    model = {
        "gui_light": "side",
        "textures": {"0": f"{MOD}:item/sniper_rifle", "particle": f"{MOD}:item/sniper_rifle"},
        "elements": gun(mag_dy, mag_vis, bolt, lift),
        "display": display,
    }
    with open(os.path.join(MODEL_DIR, f"f{frame_id:03d}.json"), "w") as f:
        json.dump(model, f, separators=(",", ":"))

# ----------------------------------------------------------------- animation helpers
def lerp(a, b, t):
    return a + (b - a) * t

def smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)

def keys_interp(keys, t):
    if t <= keys[0][0]:
        return dict(keys[0][1])
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t <= t1:
            u = smooth((t - t0) / (t1 - t0)) if t1 > t0 else 1.0
            return {k: lerp(v0[k], v1[k], u) for k in v0}
    return dict(keys[-1][1])

def scalar_interp(keys, t):
    return keys_interp([(a, {"v": b}) for a, b in keys], t)["v"]

def D(**kw):
    d = dict(ZERO)
    d.update(kw)
    return d

FRAMES = []   # (id, delta, mag_dy, mag_vis, bolt, lift)

# 0 : idle
FRAMES.append((0, D(), 0.0, True, 0.0, 0.0))

# 1..16 : shot kick + bolt cycle (one frame per tick)
impulse = [0.6, 1.0, 0.85, 0.65, 0.45, 0.30, 0.20, 0.12, 0.06, 0, 0, 0, 0, 0, 0, 0]
bolt_x  = [0, 0, 0, 0, 0, 0, 1.5, 4, 5, 5, 4, 2, 0.5, 0, 0, 0]
lift_y  = [0, 0, 0, 0, 0, 1.5, 2, 2, 2, 2, 2, 2, 2, 1, 0, 0]
for i in range(16):
    sway = 1.0 if 5 <= i <= 12 else 0.0
    FRAMES.append((1 + i, D(ry=3.0 * sway, rz=5.5 * impulse[i], ty=0.5 * impulse[i],
                            tz=2.2 * impulse[i] + 0.4 * sway), 0.0, True, bolt_x[i], lift_y[i]))

# 20..47 : reload, 28 frames (every 2 ticks of a 56 tick reload)
UP = D(rz=26, tz=1.6, ty=-1.2, tx=0.5, ry=6)
POSE_KEYS = [
    (0.00, D()),
    (0.10, UP),
    (0.62, UP),
    (0.66, D(rz=24, tz=2.1, ty=-1.7, tx=0.5, ry=6)),     # jolt as the mag seats
    (0.72, UP),
    (0.80, D(rz=12, tz=0.8, ty=-0.6, ry=9)),
    (0.96, D(rz=2, ry=2)),
    (1.00, D()),
]
MAG_KEYS = [(0.00, 0.0), (0.14, 0.0), (0.28, -13.0), (1.00, -13.0)]       # old mag falls out
NEWMAG_KEYS = [(0.40, -13.0), (0.58, 0.0), (1.00, 0.0)]                    # new mag rises in
BOLT_KEYS = [(0.80, 0.0), (0.88, 5.0), (0.91, 5.0), (0.96, 0.0), (1.0, 0.0)]
LIFT_KEYS = [(0.76, 0.0), (0.82, 2.0), (0.95, 2.0), (1.0, 0.0)]
N = 28
for i in range(N):
    t = i / (N - 1)
    if t < 0.30:
        mag_dy, vis = scalar_interp(MAG_KEYS, t), True
    elif t < 0.40:
        mag_dy, vis = 0.0, False
    else:
        mag_dy, vis = scalar_interp(NEWMAG_KEYS, t), True
    bolt = scalar_interp(BOLT_KEYS, t) if t >= 0.80 else 0.0
    lift = scalar_interp(LIFT_KEYS, t) if t >= 0.76 else 0.0
    FRAMES.append((20 + i, keys_interp(POSE_KEYS, t), mag_dy, vis, bolt, lift))

# 60..63 : sprint carry with sway
for i in range(4):
    a = 2 * math.pi * i / 4
    FRAMES.append((60 + i, D(ry=22, rz=-16 + 2.5 * math.sin(a), tx=1.0, ty=-3.0 + 0.5 * math.cos(a),
                             tz=0.5 + 0.7 * math.sin(a)), 0.0, True, 0.0, 0.0))

# 80..84 : raise the rifle to the eye (also played in reverse when un-scoping)
for prog in range(1, 6):
    e = smooth(prog / 5.0)
    FRAMES.append((79 + prog, D(rz=-3.0 * e, tx=-7.0 * e, ty=8.0 * e, tz=1.0 * e), 0.0, True, 0.0, 0.0))

for fid, delta, mag_dy, vis, bolt, lift in FRAMES:
    write_model(fid, delta, mag_dy, vis, bolt, lift)

# ----------------------------------------------------------------- item definition
def m(fid):
    return {"type": "minecraft:model", "model": f"{MOD}:item/sniper_rifle/f{fid:03d}"}

entries = []
def entry(th, model):
    entries.append({"threshold": float(th), "model": model})

entry(0, m(0))
for fid in range(1, 17):
    entry(fid, m(fid))
entry(17, m(0))
for fid in range(20, 48):
    entry(fid, m(fid))
entry(48, m(0))
for fid in range(60, 64):
    entry(fid, m(fid))
entry(64, m(0))
for fid in range(80, 85):
    entry(fid, m(fid))
# 85 = fully scoped: hide the rifle in first person only, everyone else still sees it
entry(85, {
    "type": "minecraft:select",
    "property": "minecraft:display_context",
    "cases": [{"when": ["firstperson_righthand", "firstperson_lefthand"], "model": {"type": "minecraft:empty"}}],
    "fallback": m(0),
})
entry(86, m(0))

definition = {"model": {"type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data",
                        "index": 0, "entries": entries, "fallback": m(0)}}
with open(os.path.join(RES, "items/sniper_rifle.json"), "w") as f:
    json.dump(definition, f, indent=1)

# ----------------------------------------------------------------- lang
lang = {
    "item.neonsniper.sniper_rifle": "NS-700 Neon Sniper",
    "itemGroup.neonsniper": "Neon Sniper",
    "key.category.neonsniper.controls": "Neon Sniper",
    "key.neonsniper.reload": "Reload Sniper",
    "key.neonsniper.prone": "Prone / Crawl",
    "key.neonsniper.zoom_in": "Scope Zoom In",
    "key.neonsniper.zoom_out": "Scope Zoom Out",
}
os.makedirs(os.path.join(RES, "lang"), exist_ok=True)
with open(os.path.join(RES, "lang/en_us.json"), "w") as f:
    json.dump(lang, f, indent=2)

print(f"wrote {len(FRAMES)} models")
