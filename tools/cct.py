#!/usr/bin/env python3
"""ClaudeCraft helpers for the Power Grid play-tests - talks ONLY to the game running in "PowerGrid Test"
(port found by tools/port.sh, which checks /proc/PID/cwd). Use: import cct; cct.c('setblock ...')."""
import socket, subprocess, os, time, sys

HERE = os.path.dirname(os.path.abspath(__file__))


def port():
    p = subprocess.run([os.path.join(HERE, 'port.sh')], capture_output=True, text=True).stdout.strip()
    if not p:
        raise SystemExit('PowerGrid Test is not running')
    return int(p)


_P = None


def cc(cmd, timeout=60):
    global _P
    if _P is None:
        _P = port()
    with socket.create_connection(('127.0.0.1', _P), timeout=10) as s:
        s.sendall((cmd + '\n').encode())
        s.settimeout(timeout)
        d = b''
        while b'\n' not in d:
            ch = s.recv(65536)
            if not ch:
                break
            d += ch
    return d.decode(errors='replace').strip()


def c(x, quiet=True):
    r = cc('cmd /' + x)
    time.sleep(0.03)
    if not quiet:
        print(x, '->', r)
    return r


def log(n=8):
    return cc('log %d' % n)


if __name__ == '__main__':
    print(cc(' '.join(sys.argv[1:])))


def shot(name):
    """screenshot into ~/Pictures/PowerGrid/<name>.png"""
    import shutil
    cc('shot')
    src = os.path.expanduser('~/.local/share/PrismLauncher/instances/PowerGrid Test/minecraft/screenshots/claudecraft.png')
    dst = os.path.expanduser('~/Pictures/PowerGrid/%s.png' % name)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copy(src, dst)
    return dst


def cannon_id(near):
    """entity id of the mounted cannon nearest to (x, y, z)"""
    x, y, z = near
    r = cc('entities 64')
    best = None
    for part in r.split(';'):
        if 'Mounted Cannon' not in part:
            continue
        tok = part.split()
        eid = int(tok[0])
        px, py, pz = [float(v) for v in tok[-2].split(',')] if ',' in tok[-2] else (0, 0, 0)
        d = (px - x) ** 2 + (py - y) ** 2 + (pz - z) ** 2
        if best is None or d < best[0]:
            best = (d, eid)
    return None if best is None else best[1]


def load(eid, items, stand):
    """right-click the assembled cannon entity with each item in turn (gives them first); returns the chat log"""
    c('gamemode 1')
    c('tp @p %s' % stand)
    time.sleep(0.6)
    out = []
    for it in items:
        c('clear @p')
        c('give @p ' + it)
        time.sleep(0.15)
        cc('slot 0')
        cc('lookent %d' % eid)
        out.append(cc('useent %d' % eid))
        time.sleep(0.25)
    c('clear @p')
    return out


def shot2(name):
    """screenshot into ~/Pictures/PowerGridComplete/<name>.png (completion pass)"""
    import shutil
    cc('shot')
    time.sleep(0.5)
    src = os.path.expanduser('~/.local/share/PrismLauncher/instances/PowerGrid Test/minecraft/screenshots/claudecraft.png')
    dst = os.path.expanduser('~/Pictures/PowerGridComplete/%s.png' % name)
    shutil.copy(src, dst)
    return dst
