"""Writes the empty 17x9x17 room of the game tests."""
import gzip, os, struct
X, Y, Z = 17, 9, 17
s = lambda t: struct.pack('>H', len(t)) + t.encode()
tag = lambda k, n: bytes([k]) + s(n)
ints = lambda *v: b'\3' + struct.pack('>i', len(v)) + b''.join(struct.pack('>i', q) for q in v)
blocks = b''.join(tag(9, 'pos') + ints(x, y, z) + tag(3, 'state') + struct.pack('>i', 0) + b'\0' for y in range(Y) for x in range(X) for z in range(Z))
d = b'\n\0\0' + tag(3, 'DataVersion') + struct.pack('>i', 3465) + tag(9, 'size') + ints(X, Y, Z) + tag(9, 'entities') + b'\n\0\0\0\0' + \
    tag(9, 'palette') + b'\n' + struct.pack('>i', 1) + tag(8, 'Name') + s('minecraft:air') + b'\0' + tag(9, 'blocks') + b'\n' + struct.pack('>i', X * Y * Z) + blocks + b'\0'
open(os.path.dirname(os.path.abspath(__file__)) + '/../src/gametest/resources/data/deadlywildlife/structures/arena.nbt', 'wb').write(gzip.compress(d, mtime=0))
