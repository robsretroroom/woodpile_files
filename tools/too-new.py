#!/usr/bin/env python3
"""
too-new.py <api-versions.xml> <min sdk> <classes folder or jar>...

Looks through compiled classes for calls that Android doesn't have, or only has in a version newer than Woodpile's oldest. Android's own
check (lint's NewApi) looks only at the app, not at `core`, which is plain Kotlin. Also names calls that are there but never work on
Android. Exit code 1 when there is one.
"""
import heapq, os, struct, sys, zipfile
import xml.etree.ElementTree as X

NEVER = {('java/nio/file/Files', 'getFileStore'): 'always throws a SecurityException on Android', ('java/nio/file/FileSystem', 'getFileStores'): 'always throws a SecurityException on Android'}
# the build tools write these out as ordinary code
DONE_BY_THE_BUILD = ('java/lang/invoke/',)
OURS_TO_CHECK = ('java/', 'javax/', 'android/', 'dalvik/', 'sun/', 'com/sun/', 'jdk/')

def since(e, up=1):
    v = e.get('since'); return int(v.split('.')[0]) if v else up

# Android's list leaves out what these two take over from a class of their own that isn't public. They have been there from the start
BUILDERS = ('java/lang/StringBuilder', 'java/lang/StringBuffer')

class Api:
    def __init__(self, path):
        self.c = {}
        for c in X.parse(path).getroot().iter('class'):
            s = since(c); self.c[c.get('name')] = (s, [(x.get('name'), since(x, s)) for x in c if x.tag in ('extends', 'implements')], {m.get('name'): since(m, s) for m in c if m.tag in ('method', 'field')})
    def member(self, cls, name, field):
        """The first Android version in which [cls] has [name], also from the classes above it. None: never."""
        best = None; todo = [(1, cls)]; seen = set()
        while todo:
            at, c = heapq.heappop(todo) # the oldest way to a class first
            if c in seen or c not in self.c: continue
            seen.add(c); s, up, m = self.c[c]; hits = [v for k, v in m.items() if (k == name if field else k.split(')')[0] == name.split(')')[0])]
            if hits: v = max(at, s, min(hits)); best = v if best is None else min(best, v)
            for u, a in up: heapq.heappush(todo, (max(at, a), u))
        if best is None and cls != 'java/lang/Object': return self.member('java/lang/Object', name, field) if 'java/lang/Object' in self.c and cls in self.c and not field else None
        return best

def refs(b):
    """Everything a class file calls: (class, name with its types, is a field)."""
    n = struct.unpack('>H', b[8:10])[0]; p = 10; pool = [None] * n; i = 1
    while i < n:
        t = b[p]
        if t == 1: k = struct.unpack('>H', b[p + 1:p + 3])[0]; pool[i] = (1, b[p + 3:p + 3 + k].decode('utf-8', 'replace')); p += 3 + k
        elif t in (3, 4): p += 5
        elif t in (5, 6): p += 9; i += 1
        elif t in (7, 8, 16, 19, 20): pool[i] = (t, struct.unpack('>H', b[p + 1:p + 3])[0]); p += 3
        elif t in (9, 10, 11, 12, 17, 18): pool[i] = (t, *struct.unpack('>HH', b[p + 1:p + 5])); p += 5
        elif t == 15: p += 4
        else: raise ValueError(f'constant {t}')
        i += 1
    for e in pool:
        if not e: continue
        if e[0] == 7:
            c = pool[e[1]][1]
            c = c.lstrip('[')[1:-1] if c.startswith('[') and c.endswith(';') else c
            if not c.startswith('['): yield c, None, False
        elif e[0] in (9, 10, 11):
            c = pool[pool[e[1]][1]][1]; nt = pool[e[2]]; name = pool[nt[1]][1]
            if not c.startswith('['): yield c, name if e[0] == 9 else name + pool[nt[2]][1], e[0] == 9

def classes(path):
    if os.path.isdir(path):
        for d, _, fs in os.walk(path):
            for f in fs:
                if f.endswith('.class'): yield os.path.relpath(os.path.join(d, f), path), open(os.path.join(d, f), 'rb').read()
    else:
        with zipfile.ZipFile(path) as z:
            for n in z.namelist():
                if n.endswith('.class') and not n.startswith('META-INF/'): yield n, z.read(n)

api = Api(sys.argv[1]); low = int(sys.argv[2]); bad = set(); n = 0
for path in sys.argv[3:]:
    for f, b in classes(path):
        n += 1
        for c, m, field in refs(b):
            if not c.startswith(OURS_TO_CHECK) or c.startswith(DONE_BY_THE_BUILD): continue
            never = NEVER.get((c, (m or '').split('(')[0]))
            if never: bad.add((f, f'{c}.{m}', never)); continue
            v = api.c[c][0] if c in api.c else None
            if v is None: bad.add((f, c, 'is not in Android')); continue
            if v <= low and m: v = api.member(c, m, field)
            if v is None and c in BUILDERS: continue
            if v is None: bad.add((f, f'{c}.{m}', 'is not in Android'))
            elif v > low: bad.add((f, c if m is None else f'{c}.{m}', f'needs Android API {v}, Woodpile runs from {low} on'))
for f, c, w in sorted(bad): print(f'e: {f}: {c} {w}')
print(f'{n} classes looked at, {len(bad)} calls Android can\'t do')
sys.exit(1 if bad or n == 0 else 0)
