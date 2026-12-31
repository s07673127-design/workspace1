import sys, zlib
from concurrent.futures import ProcessPoolExecutor
from PIL import Image, ImageDraw
from species import SPECIES
from shapes import BUILDERS
from paint import paint, preview


def one(s):
    m = BUILDERS[s['shape']](**s['args']); img, W, H = paint(m, s['skin'], zlib.crc32(s['id'].encode()) % 9999)
    p = preview(m, img, yaw=float(__import__('os').environ.get('YAW', '-.7')), pitch=float(__import__('os').environ.get('PITCH', '.45'))); ImageDraw.Draw(p).text((4, 4), f"{s['id']} {W}x{H}", fill=(255, 255, 255)); return p


if __name__ == '__main__':
    pick = [s for s in SPECIES if not sys.argv[2:] or s['id'] in sys.argv[2:]]
    with ProcessPoolExecutor() as e: r = list(e.map(one, pick))
    n = min(7, len(r)); out = Image.new('RGB', (n * 240, -(-len(r) // n) * 240))
    for i, p in enumerate(r): out.paste(p, (i % n * 240, i // n * 240))
    out.save(sys.argv[1])
