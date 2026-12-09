#!/usr/bin/env python3
"""Upstream 1.20 JSON lang -> 1.12 .lang (block.powergrid.x -> tile.powergrid.x.name, item.powergrid.x -> item.powergrid.x.name).
Also keeps the original keys so Lang lookups ("powergrid.<key>") work."""
import json, os, glob
U = os.path.expanduser('~/mc-mods/_create-reference/pg/PowerGrid')
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/powergrid/lang')
EXTRA = os.path.expanduser('~/mc-mods/powergrid-1122/tools/lang_extra.json')
os.makedirs(OUT, exist_ok=True)
def conv(d):
    out = {}
    for k, v in d.items():
        v = v.replace('\n', '\\n')
        if k.startswith('block.powergrid.') and k.count('.') == 2:
            out['tile.powergrid.' + k[16:] + '.name'] = v
        elif k.startswith('item.powergrid.') and k.count('.') == 2:
            # only the .name key: with both "item.powergrid.x" and "item.powergrid.x.name" present the pack showed
            # item names as "X.name" (the bare key got translated inside the .name key)
            out['item.powergrid.' + k[15:] + '.name'] = v
            continue
        elif k.startswith('block.powerchip.') or k.startswith('item.powerchip.'):
            pass
        out[k] = v
    return out
base = json.load(open(U + '/forge/src/main/generated/assets/powergrid/lang/en_us.json', encoding='utf-8'))
extra = {}
for ef in sorted(glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'lang_extra*.json'))):
    extra.update(json.load(open(ef, encoding='utf-8')))
files = {'en_us': base}
for f in glob.glob(U + '/src/main/resources/assets/powergrid/lang/*.json'):
    files[os.path.basename(f)[:-5]] = json.load(open(f, encoding='utf-8'))
for name, d in files.items():
    merged = dict(d)
    if name == 'en_us': merged.update(extra)
    c = conv(merged)
    with open(os.path.join(OUT, name + '.lang'), 'w', encoding='utf-8') as fh:
        for k in sorted(c): fh.write(k + '=' + c[k] + '\n')
print(len(files), 'lang files,', len(conv(base)), 'en keys')
