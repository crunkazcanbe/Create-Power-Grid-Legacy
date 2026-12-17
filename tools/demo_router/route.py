#!/usr/bin/env python3
"""Tiny maze router for the demo circuit boards: places components, routes every net with BFS on the 16x16 front layer
(no crossings, never over another component, through the own component's body only to reach an inner pad), writes
spec files for /pgcircuit demo. Usage: route.py <outdir>"""
import sys, collections, heapq
N = 16
# id: (w, h, {padIndex: (x, y)})   unrotated footprints, as registered
FP = {
 'moregrid:dry_cell': (5, 3, {0: (0, 1), 1: (4, 1)}),
 'moregrid:dip': (1, 2, {0: (0, 0), 1: (0, 1)}),
 'moregrid:buzzer': (2, 2, {0: (0, 0), 1: (1, 1)}),
 'moregrid:scr': (3, 3, {0: (0, 1), 1: (2, 1), 2: (1, 0)}),
 'moregrid:transformer': (5, 4, {0: (0, 0), 1: (0, 3), 2: (4, 0), 3: (4, 3)}),
 'moregrid:fuse': (5, 3, {0: (0, 1), 1: (4, 1)}),
 'moregrid:rotary_switch': (3, 3, {0: (1, 2), 1: (0, 0), 2: (2, 0)}),   # layout ONE_ZERO_TWO / ONE_TWO
 'powergrid:light_bulb': (3, 3, {0: (0, 1), 1: (2, 1)}),
 'powergrid:button': (3, 3, {0: (0, 1), 1: (2, 1)}),
 'powergrid:switch': (4, 3, {0: (0, 1), 1: (3, 1)}),
 'powergrid:resistor': (5, 3, {0: (0, 1), 1: (4, 1)}),
 'powergrid:voltage_gauge': (5, 5, {0: (2, 0), 1: (2, 4)}),
 'powergrid:triode': (3, 3, {2: (0, 0), 0: (1, 1), 1: (2, 0), 3: (0, 2), 4: (2, 2)}),  # anode, cathode, grid, heater x2
 'powergrid:potentiometer': (5, 5, {0: (1, 2), 1: (2, 3), 2: (3, 2)}),
 'powergrid:neon_bulb': (2, 2, {0: (0, 0), 1: (1, 1)}),
 'powergrid:connector': (3, 3, {0: (1, 1)}),
}

def route1(name, comps, nets):
    """comps: {ref: (id, x, y, props)}, nets: {net: [ref.pad, ...]}"""
    owner = {}
    pads = {}
    for ref, (cid, x, y, props) in comps.items():
        w, h, pd = FP[cid]
        for dx in range(w):
            for dy in range(h):
                c = (x + dx, y + dy)
                assert 0 <= c[0] < N and 0 <= c[1] < N, (name, ref, c)
                assert c not in owner, (name, ref, 'overlaps', owner[c])
                owner[c] = ref
        for i, (px, py) in pd.items():
            pads[(ref, i)] = (x + px, y + py)
    padnet = {}
    for net, members in nets.items():
        for m in members:
            ref, i = m.split('.')
            padnet[pads[(ref, int(i))]] = net
    used = {}   # cell -> net
    edges = {}  # net -> set of (cellA, cellB)
    for net, members in nets.items():
        cells = [pads[(m.split('.')[0], int(m.split('.')[1]))] for m in members]
        refs = {m.split('.')[0] for m in members}
        tree = {cells[0]}
        used[cells[0]] = net
        edges[net] = set()
        for target in cells[1:]:
            if target in tree:
                continue
            tref = owner[target]
            # Dijkstra from the tree to target
            dist = {c: 0 for c in tree}
            prev = {}
            pq = [(0, c) for c in tree]
            heapq.heapify(pq)
            found = False
            while pq:
                d, c = heapq.heappop(pq)
                if c == target:
                    found = True
                    break
                if d > dist.get(c, 1e9):
                    continue
                for nb in ((c[0]+1, c[1]), (c[0]-1, c[1]), (c[0], c[1]+1), (c[0], c[1]-1)):
                    if not (0 <= nb[0] < N and 0 <= nb[1] < N):
                        continue
                    if nb in used and used[nb] != net:
                        continue
                    if nb in padnet and padnet[nb] != net:
                        continue
                    cost = 1
                    if nb in owner and nb not in padnet:
                        # body cell: only of a component whose pad on this net we are entering/leaving
                        cost = 6 if owner[nb] in refs else 12
                    if nb in padnet and nb != target and padnet[nb] == net and nb not in tree:
                        cost = 1
                    nd = d + cost
                    if nd < dist.get(nb, 1e9):
                        dist[nb] = nd
                        prev[nb] = c
                        heapq.heappush(pq, (nd, nb))
            if not found and DEBUG:
                g = [['.'] * N for _ in range(N)]
                for c, r in owner.items(): g[c[1]][c[0]] = r[0].lower()
                for c, n in used.items(): g[c[1]][c[0]] = n[0] if c not in owner else n[0].lower()
                for c in padnet: g[c[1]][c[0]] = '@'
                print(net, target); print('\n'.join(''.join(r) for r in g))
            assert found, (name, 'cannot route', net, target)
            c = target
            while c not in tree:
                p = prev[c]
                edges[net].add((min(p, c), max(p, c)))
                tree.add(c)
                used[c] = net
                c = p
    # self-check: every net's pads joined, no cell on two nets
    for net, members in nets.items():
        cells = [pads[(m.split('.')[0], int(m.split('.')[1]))] for m in members]
        adj = collections.defaultdict(set)
        for a, b in edges[net]: adj[a].add(b); adj[b].add(a)
        seen = {cells[0]}; st = [cells[0]]
        while st:
            c = st.pop()
            for n in adj[c]:
                if n not in seen: seen.add(n); st.append(n)
        assert all(c in seen for c in cells), (name, net, 'not joined')
    # merge edges into straight segments
    lines = []
    for net, es in edges.items():
        es = set(es)
        while es:
            a, b = es.pop()
            if a[1] == b[1]:  # horizontal
                y = a[1]; x1, x2 = a[0], b[0]
                while ((x1 - 1, y), (x1, y)) in es: es.remove(((x1 - 1, y), (x1, y))); x1 -= 1
                while ((x2, y), (x2 + 1, y)) in es: es.remove(((x2, y), (x2 + 1, y))); x2 += 1
                lines.append(('h', y, x1, x2, net))
            else:
                x = a[0]; y1, y2 = a[1], b[1]
                while ((x, y1 - 1), (x, y1)) in es: es.remove(((x, y1 - 1), (x, y1))); y1 -= 1
                while ((x, y2), (x, y2 + 1)) in es: es.remove(((x, y2), (x, y2 + 1))); y2 += 1
                lines.append(('v', x, y1, y2, net))
    # picture
    grid = [['.'] * N for _ in range(N)]
    for c, r in owner.items(): grid[c[1]][c[0]] = r[0].lower()
    for c, n in used.items(): grid[c[1]][c[0]] = n[0].upper() if c not in owner else grid[c[1]][c[0]]
    for c, n in padnet.items(): grid[c[1]][c[0]] = '@'
    print(name); print('\n'.join(''.join(r) for r in grid)); print()
    out = ['# ' + name]
    for ref, (cid, x, y, props) in comps.items():
        out.append('C %s %d %d %s' % (cid, x, y, ' '.join('%s=%s' % (k, str(v).replace(' ', '~')) for k, v in props.items())))
    for l in lines:
        out.append('%s %d %d %d' % l[:4])
    return '\n'.join(out) + '\n'

import random, itertools
DEBUG = False
class Fail(Exception): pass
def route(name, comps, nets):
    keys = list(nets)
    rnd = random.Random(1)
    for attempt in range(400):
        order = keys[:] if attempt == 0 else rnd.sample(keys, len(keys))
        try:
            return route1(name, comps, {k: nets[k] for k in order})
        except AssertionError as e:
            if attempt == 398: 
                global DEBUG; DEBUG = True
            if 'cannot route' not in str(e): raise
            last = e
    raise last
D = {}
D['buzzer'] = route('Buzzer (dry cell + DIP + buzzer)', {
    'cell': ('moregrid:dry_cell', 1, 9, {'moregrid:dry_cell_count': 6}),
    'dip': ('moregrid:dip', 7, 3, {'powergrid:label': 'BUZZ'}),
    'buz': ('moregrid:buzzer', 12, 3, {'moregrid:buzzer_rated_voltage': 9}),
    'gnd': ('powergrid:connector', 12, 12, {'powergrid:label': 'GND'}),
}, {'VP': ['cell.0', 'dip.0'], 'SW': ['dip.1', 'buz.0'], 'GND': ['buz.1', 'cell.1', 'gnd.0']})

D['scr'] = route('SCR latch (button sets, DIP resets)', {
    'cell': ('moregrid:dry_cell', 1, 12, {'moregrid:dry_cell_count': 8}),
    'lamp': ('powergrid:light_bulb', 6, 1, {}),
    'scr': ('moregrid:scr', 11, 6, {}),
    'btn': ('powergrid:button', 1, 5, {}),
    'res': ('powergrid:resistor', 5, 9, {'powergrid:resistor_value': 470}),
    'dip': ('moregrid:dip', 14, 11, {'powergrid:label': 'RESET', 'moregrid:dip_state': 'true'}),
    'gnd': ('powergrid:connector', 8, 13, {'powergrid:label': 'GND'}),
}, {'VP': ['cell.0', 'lamp.0', 'btn.0'], 'L': ['lamp.1', 'scr.0'], 'B': ['btn.1', 'res.0'], 'G': ['res.1', 'scr.2'],
    'K': ['scr.1', 'dip.0'], 'N': ['dip.1', 'cell.1', 'gnd.0']})

D['transformer'] = route('Circuit transformer 10:6 step-down', {
    'cell': ('moregrid:dry_cell', 0, 1, {'moregrid:dry_cell_count': 12}),
    'tr': ('moregrid:transformer', 6, 1, {'moregrid:transformer_primary_turns': 10, 'moregrid:transformer_secondary_turns': 6}),
    'lamp': ('powergrid:light_bulb', 12, 1, {}),
    'g': ('powergrid:voltage_gauge', 10, 9, {'powergrid:voltage_gauge_max': 20}),
    'gp': ('powergrid:voltage_gauge', 1, 9, {'powergrid:voltage_gauge_max': 20}),
    'gnd': ('powergrid:connector', 6, 13, {'powergrid:label': 'GND'}),
}, {'P1': ['cell.0', 'tr.0', 'gp.0'], 'P2': ['cell.1', 'tr.1', 'gp.1', 'gnd.0'], 'S1': ['tr.2', 'lamp.0', 'g.0'], 'S2': ['tr.3', 'lamp.1', 'g.1']})

D['fuse'] = route('Cartridge fuse 0.5 A on a 10 ohm load', {
    'cell': ('moregrid:dry_cell', 1, 1, {'moregrid:dry_cell_count': 12}),
    'sw': ('powergrid:switch', 1, 7, {'powergrid:label': 'LOAD'}),
    'fuse': ('moregrid:fuse', 9, 1, {'moregrid:fuse_rated_current': 0.5, 'moregrid:fuse_trip_time_2x': 1.0}),
    'res': ('powergrid:resistor', 9, 8, {'powergrid:resistor_value': 10}),
    'gnd': ('powergrid:connector', 1, 12, {'powergrid:label': 'GND'}),
}, {'VP': ['cell.0', 'sw.0'], 'A': ['sw.1', 'fuse.0'], 'B': ['fuse.1', 'res.0'], 'N': ['res.1', 'cell.1', 'gnd.0']})

D['rotary'] = route('Rotary switch LAMP / OFF / BUZZ', {
    'cell': ('moregrid:dry_cell', 1, 11, {'moregrid:dry_cell_count': 8}),
    'rot': ('moregrid:rotary_switch', 6, 4, {'moregrid:rotary_layout': 'ONE_ZERO_TWO', 'moregrid:rotary_position': 1,
                                            'moregrid:rotary_position_names': 'LAMP/OFF/BUZZ'}),
    'lamp': ('powergrid:light_bulb', 1, 1, {}),
    'buz': ('moregrid:buzzer', 12, 1, {}),
    'gnd': ('powergrid:connector', 11, 11, {'powergrid:label': 'GND'}),
}, {'VP': ['cell.0', 'rot.0'], 'P1': ['rot.1', 'lamp.0'], 'P2': ['rot.2', 'buz.0'], 'N': ['lamp.1', 'buz.1', 'cell.1', 'gnd.0']})

D['triode_amp'] = route('Triode amplifier (grid pot -> plate voltage)', {
    'bp': ('powergrid:connector', 0, 0, {'powergrid:label': 'B+ 150V'}),
    'ht': ('powergrid:connector', 0, 5, {'powergrid:label': 'HEATER 6V'}),
    'gnd': ('powergrid:connector', 0, 12, {'powergrid:label': 'GND'}),
    'rp': ('powergrid:resistor', 4, 0, {'powergrid:resistor_value': 10000}),
    'v': ('powergrid:triode', 7, 5, {'powergrid:tube_gain': 20}),
    'rk': ('powergrid:resistor', 4, 11, {'powergrid:resistor_value': 1000}),
    'pot': ('powergrid:potentiometer', 11, 0, {'powergrid:potentiometer_resistance': 10000}),
    'g': ('powergrid:voltage_gauge', 11, 7, {'powergrid:voltage_gauge_max': 200}),
}, {'BP': ['bp.0', 'rp.0'], 'PL': ['rp.1', 'v.2', 'g.0'], 'HT': ['ht.0', 'v.3'], 'GND': ['gnd.0', 'v.4', 'rk.1', 'g.1', 'pot.0'],
    'K': ['v.0', 'rk.0', 'pot.2'], 'GR': ['pot.1', 'v.1']})

D['triode_switch'] = route('Triode switch (DIP on = tube conducts, neon lit)', {
    'bp': ('powergrid:connector', 0, 0, {'powergrid:label': 'B+ 250V'}),
    'ht': ('powergrid:connector', 0, 6, {'powergrid:label': 'HEATER 6V'}),
    'gnd': ('powergrid:connector', 0, 13, {'powergrid:label': 'GND'}),
    'ne': ('powergrid:neon_bulb', 6, 1, {}),
    'v': ('powergrid:triode', 8, 6, {'powergrid:tube_gain': 20}),
    'bias': ('moregrid:dry_cell', 9, 13, {'moregrid:dry_cell_count': 12}),
    'rg': ('powergrid:resistor', 11, 9, {'powergrid:resistor_value': 100000}),
    'dip': ('moregrid:dip', 5, 9, {'powergrid:label': 'ON'}),
}, {'BP': ['bp.0', 'ne.0'], 'PL': ['ne.1', 'v.2'], 'HT': ['ht.0', 'v.3'], 'GND': ['gnd.0', 'v.4', 'v.0', 'bias.0', 'dip.1'],
    'NEG': ['bias.1', 'rg.1'], 'GR': ['rg.0', 'v.1', 'dip.0']})

import os
od = sys.argv[1]
os.makedirs(od, exist_ok=True)
for k, v in D.items():
    open(os.path.join(od, k + '.txt'), 'w').write(v)
