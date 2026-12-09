#!/usr/bin/env python3
"""Upstream Power Grid Ponder storyboards -> Create Legacy+ ponder data.

* every upstream schematic (src/main/resources/assets/powergrid/ponder/**.nbt, 1.20 structure format) is converted to the
  Create Legacy+ ponder format (uncompressed NBT: Blocks[{Pos, State{Name, Properties}}]) with 1.20 -> 1.12 block names,
  written to assets/powergrid/ponders/<board>.nbt
* the storyboard Java (ponder/scenes/*.java) is read for: the scene id (title -> lang powergrid.ponder.<id>.*), the wires
  it connects (connect / connectCord / connectLightCord with literal or variable grid positions), where each text points
  and the first kinetic speed; PowerGridPonderScenes.java gives which items show which storyboards
* everything goes to assets/powergrid/ponders/index.json, read by client/PGPonder.java
Run from anywhere: python3 tools/ponder_convert.py
"""
import json, os, re, glob
import nbtlib
from nbtlib import Compound, List, Int, String

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.join(HERE, '..')
UP = os.path.expanduser('~/mc-mods/_create-reference/pg/PowerGrid')
SRC_NBT = os.path.join(REPO, 'src/main/resources/assets/powergrid/ponder')
OUT = os.path.join(REPO, 'src/main/resources/assets/powergrid/ponders')
JAVA = os.path.join(UP, 'src/main/java/org/patryk3211/powergrid')

BLOCKS112 = set(open('/tmp/claude-1000/blocks112.txt').read().split()) if os.path.exists('/tmp/claude-1000/blocks112.txt') else None

# 1.20 -> 1.12 (name, fixed properties)
VANILLA = {
    'snow_block': ('minecraft:snow', {}), 'white_concrete': ('minecraft:concrete', {'color': 'white'}),
    'black_concrete': ('minecraft:concrete', {'color': 'black'}), 'yellow_concrete': ('minecraft:concrete', {'color': 'yellow'}),
    'glass': ('minecraft:glass', {}), 'iron_block': ('minecraft:iron_block', {}), 'coal_block': ('minecraft:coal_block', {}),
    'copper_block': ('minecraft:gold_block', {}), 'grass_block': ('minecraft:grass', {}), 'oak_log': ('minecraft:log', {'variant': 'oak'}),
    'stripped_spruce_log': ('minecraft:log', {'variant': 'spruce'}), 'oak_leaves': ('minecraft:leaves', {'variant': 'oak', 'decayable': 'false'}),
    'spruce_fence': ('minecraft:spruce_fence', {}), 'iron_bars': ('minecraft:iron_bars', {}), 'lever': ('minecraft:lever', {}),
    'redstone_wire': ('minecraft:redstone_wire', {}), 'comparator': ('minecraft:unpowered_comparator', {}),
    'stone_button': ('minecraft:stone_button', {}), 'wheat': ('minecraft:wheat', {}), 'farmland': ('minecraft:farmland', {}),
    'white_wool': ('minecraft:wool', {'color': 'white'}), 'netherrack': ('minecraft:netherrack', {}), 'obsidian': ('minecraft:obsidian', {}),
    'nether_portal': ('minecraft:portal', {}), 'lava': ('minecraft:lava', {}), 'chest': ('minecraft:chest', {}),
    'crimson_nylium': ('minecraft:netherrack', {}), 'lightning_rod': ('minecraft:end_rod', {}), 'barrier': ('minecraft:air', {}),
}
CREATE = {'cogwheel': 'cogwheel_small', 'large_cogwheel': 'cogwheel_large', 'mechanical_bearing': 'bearing', 'belt': None,
          'andesite_encased_shaft': 'shaft', 'secondary_linear_chassis': 'chassis_linear', 'andesite_belt_funnel': None}
KEEP_PROPS = {'axis', 'facing', 'axis_along_first', 'power', 'half', 'type', 'variant', 'age', 'moisture', 'open', 'lit',
              'powered', 'mode', 'bottom', 'top', 'x', 'z', 'north', 'south', 'east', 'west', 'up', 'down', 'along_first_axis'}


def convert_state(name, props):
    ns, path = name.split(':')
    if ns == 'minecraft':
        if path == 'air':
            return None
        m = VANILLA.get(path)
        if m is None:
            return None
        name, fixed = m
        if name == 'minecraft:air':
            return None
        p = {k: v for k, v in props.items() if k in ('axis', 'facing', 'power', 'age', 'moisture')}
        if name == 'minecraft:log':
            p = {'axis': props.get('axis', 'y')}
        if name in ('minecraft:leaves', 'minecraft:snow', 'minecraft:concrete', 'minecraft:wool'):
            p = {}
        if name == 'minecraft:lever':
            p = {}
        p.update(fixed)
        return name, p
    if ns == 'create':
        path = CREATE.get(path, path)
        if path is None:
            return None
        name = 'create:' + path
    if BLOCKS112 is not None and name not in BLOCKS112:
        return None
    return name, {k: v for k, v in props.items() if k in KEEP_PROPS}


def convert_nbt(src, dst):
    n = nbtlib.load(src)
    pal = [(str(p['Name']), {str(k): str(v) for k, v in p.get('Properties', {}).items()}) for p in n['palette']]
    blocks = List[Compound]()
    for b in n['blocks']:
        st = convert_state(*pal[int(b['state'])])
        if st is None:
            continue
        x, y, z = [int(v) for v in b['pos']]
        state = Compound({'Name': String(st[0])})
        if st[1]:
            state['Properties'] = Compound({k: String(v) for k, v in st[1].items()})
        blocks.append(Compound({'Pos': Compound({'X': Int(x), 'Y': Int(y), 'Z': Int(z)}), 'State': state}))
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    nbtlib.File(Compound({'Blocks': blocks})).save(dst, gzipped=False)
    return [int(v) for v in n['size']]


# ---------------------------------------------------------------- storyboard parsing
DIRS = {'below': (0, -1, 0), 'above': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0)}
FACES = {'UP': (0, 1, 0), 'DOWN': (0, -1, 0), 'NORTH': (0, 0, -1), 'SOUTH': (0, 0, 1), 'EAST': (1, 0, 0), 'WEST': (-1, 0, 0)}


def pos_expr(expr, env):
    expr = expr.strip()
    m = re.match(r'util\.grid\(\)\.at\((-?\d+),\s*(-?\d+),\s*(-?\d+)\)(.*)$', expr)
    if m:
        p = [int(m.group(1)), int(m.group(2)), int(m.group(3))]
        rest = m.group(4)
    else:
        m = re.match(r'(\w+)(.*)$', expr)
        if not m or m.group(1) not in env:
            return None
        p = list(env[m.group(1)])
        rest = m.group(2)
    for d, n in re.findall(r'\.(below|above|north|south|east|west)\((\d*)\)', rest):
        k = int(n) if n else 1
        p = [p[i] + DIRS[d][i] * k for i in range(3)]
    return p


def split_args(s):
    out, depth, cur = [], 0, ''
    for ch in s:
        if ch == ',' and depth == 0:
            out.append(cur); cur = ''
            continue
        if ch in '([':
            depth += 1
        elif ch in ')]':
            depth -= 1
        cur += ch
    out.append(cur)
    return [a.strip() for a in out]


def call_args(body, start):
    """args of the call whose '(' is at body[start]"""
    depth, i = 0, start
    while i < len(body):
        if body[i] == '(':
            depth += 1
        elif body[i] == ')':
            depth -= 1
            if depth == 0:
                return split_args(body[start + 1:i])
        i += 1
    return []


def vec_expr(expr, env):
    expr = expr.strip()
    m = re.match(r'util\.vector\(\)\.(topOf|centerOf|blockSurface|of)\((.*)\)\s*$', expr, re.S)
    if not m:
        return None
    kind, args = m.group(1), split_args(m.group(2))
    if kind == 'of':
        try:
            return [float(a.rstrip('fFdD')) for a in args[:3]]
        except ValueError:
            return None
    p = pos_expr(args[0], env)
    if p is None:
        return None
    c = [p[0] + .5, p[1] + .5, p[2] + .5]
    if kind == 'topOf':
        c[1] += .5
    elif kind == 'blockSurface' and len(args) > 1:
        f = FACES.get(args[1].split('.')[-1])
        if f:
            c = [c[i] + f[i] * .5 for i in range(3)]
    return c


def parse_methods():
    boards = {}
    for f in glob.glob(os.path.join(JAVA, 'ponder/scenes/*.java')):
        src = open(f).read()
        cls = os.path.basename(f)[:-5]
        for m in re.finditer(r'public static void (\w+)\(SceneBuilder[^)]*\)\s*\{', src):
            # body up to the next top-level method
            start = m.end()
            depth, i = 1, start
            while depth and i < len(src):
                depth += {'{': 1, '}': -1}.get(src[i], 0)
                i += 1
            body = src[start:i]
            t = re.search(r'title\("([a-z0-9_]+)"', body)
            if not t:
                continue
            env, wires, texts, speed = {}, [], [], None
            for vm in re.finditer(r'(?:var|BlockPos)\s+(\w+)\s*=\s*(util\.grid\(\)\.at\([^;]*?\)(?:\.\w+\(\d*\))*)\s*;', body):
                p = pos_expr(vm.group(2), env)
                if p:
                    env[vm.group(1)] = p
            for cm in re.finditer(r'electric\(\)\.(connect|connectCord|connectLightCord)\(', body):
                a = call_args(body, cm.end() - 1)
                if cm.group(1) == 'connect' and len(a) >= 4:
                    pa, pb = pos_expr(a[0], env), pos_expr(a[2], env)
                    if pa and pb and a[1].isdigit() and a[3].isdigit():
                        wires.append(pa + [int(a[1])] + pb + [int(a[3])] + [0])
                elif len(a) >= 2:
                    pa, pb = pos_expr(a[0], env), pos_expr(a[1], env)
                    if pa and pb:
                        kind = 2 if cm.group(1) == 'connectLightCord' else 1
                        wires.append(pa + [0] + pb + [0] + [kind])
                        wires.append(pa + [1] + pb + [1] + [kind])
            for sm in re.finditer(r'showText\((\d+)\)', body):
                seg = body[sm.end():sm.end() + 600]
                pm = re.search(r'pointAt\(', seg)
                vec = None
                if pm:
                    a = call_args(seg, pm.end() - 1)
                    if a:
                        vec = vec_expr(a[0], env)
                texts.append(vec)
            km = re.search(r'setKineticSpeed\(', body)
            if km:
                a = call_args(body, km.end() - 1)
                try:
                    speed = int(float(a[-1].rstrip('fF')))
                except (ValueError, IndexError):
                    speed = 32
            boards[cls + '::' + m.group(1)] = {'id': t.group(1), 'wires': wires, 'texts': texts, 'speed': speed}
    return boards


def constants():
    ids = {}
    for f, kind in (('collections/ModdedBlocks.java', 'block'), ('collections/ModdedItems.java', 'item')):
        src = open(os.path.join(JAVA, f)).read()
        for m in re.finditer(r'(\w+)\s*=\s*REGISTRATE\s*\.\s*(?:block|item)\("([a-z0-9_]+)"', src):
            ids['Modded' + ('Blocks' if kind == 'block' else 'Items') + '.' + m.group(1)] = 'powergrid:' + m.group(2)
        for m in re.finditer(r'(\w+)\s*=\s*\w+\("([a-z0-9_]+)"', src):
            ids.setdefault('Modded' + ('Blocks' if kind == 'block' else 'Items') + '.' + m.group(1), 'powergrid:' + m.group(2))
    return ids


def main():
    boards = parse_methods()
    ids = constants()
    reg = open(os.path.join(JAVA, 'ponder/PowerGridPonderScenes.java')).read()
    items = {}
    lang = {}
    for line in open(os.path.join(REPO, 'src/main/resources/assets/powergrid/lang/en_us.lang'), encoding='utf-8'):
        if '=' in line:
            k, v = line.rstrip('\n').split('=', 1)
            lang[k] = v

    def add(item_consts, path, ref):
        cls, meth = ref.split('::')
        b = boards.get(cls + '::' + meth)
        if b is None or not os.path.exists(os.path.join(SRC_NBT, path + '.nbt')):
            return
        for c in item_consts:
            item = ids.get(c.strip())
            if item:
                items.setdefault(item, [])
                if path + '|' + b['id'] not in [x['nbt'] + '|' + x['id'] for x in items[item]]:
                    items[item].append(dict(b, nbt=path))

    for m in re.finditer(r'HELPER\.addStoryBoard\(([\w.]+),\s*"([^"]+)",\s*(\w+)::(\w+)', reg):
        add([m.group(1)], m.group(2), m.group(3) + '::' + m.group(4))
    for m in re.finditer(r'HELPER\.forComponents\(([^)]*)\)((?:\s*\.addStoryBoard\("[^"]+",\s*\w+::\w+[^)]*\))+)', reg):
        consts = m.group(1).split(',')
        for sb in re.finditer(r'addStoryBoard\("([^"]+)",\s*(\w+)::(\w+)', m.group(2)):
            add(consts, sb.group(1), sb.group(2) + '::' + sb.group(3))

    sizes = {}
    used = sorted({b['nbt'] for l in items.values() for b in l})
    for path in used:
        sizes[path] = convert_nbt(os.path.join(SRC_NBT, path + '.nbt'), os.path.join(OUT, path.replace('/', '_') + '.nbt'))
    out = []
    for item, bl in sorted(items.items()):
        entries = []
        for b in bl:
            n = sum(1 for k in lang if k.startswith('powergrid.ponder.%s.text_' % b['id']))
            entries.append({'id': b['id'], 'nbt': b['nbt'].replace('/', '_'), 'size': sizes[b['nbt']], 'wires': b['wires'],
                            'texts': [t for t in b['texts']][:max(n, 0)] + [None] * max(0, n - len(b['texts'])), 'speed': b['speed']})
        out.append({'item': item, 'boards': entries})
    json.dump(out, open(os.path.join(OUT, 'index.json'), 'w'), indent=1)
    print('items', len(out), 'boards', len(used), 'scene ids', len({b['id'] for l in items.values() for b in l}))


if __name__ == '__main__':
    main()
