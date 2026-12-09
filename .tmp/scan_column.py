import gzip, zlib, os, sys, math
import nbtlib

SAVE = r"C:\Mods developer\MouthMinigame\run\saves\New World"

def read_chunk(region_path, cx, cz):
    x = (cx & 31) << 5
    z = (cz & 31) << 5
    try:
        with open(region_path, "rb") as f:
            f.seek(x * 4)
            off = int.from_bytes(f.read(4), "little")
            f.seek(z * 4)
            ts = int.from_bytes(f.read(4), "little")
            if off == 0:
                return None
            f.seek(off)
            length = int.from_bytes(f.read(4), "little")
            ctype = f.read(1)[0]
            data = f.read(length - 1)
            if ctype == 1:
                data = gzip.decompress(data)
            elif ctype == 2:
                data = zlib.decompress(data)
            elif ctype != 3:
                return None
            return nbtlib.File.parse(__import__('io').BytesIO(data))
    except Exception:
        return None

def find_chunk(px, pz):
    cx = px >> 4
    cz = pz >> 4
    region = os.path.join(SAVE, "region", r"r.%d.%d.mca" % (cx >> 5, cz >> 5))
    return read_chunk(region, cx & 31, cz & 31)

def unpack(data, bits, count):
    out = []
    bitbuf = 0
    nbits = 0
    for long in data:
        bitbuf |= int(long) << nbits
        nbits += 64
        while nbits >= bits and len(out) < count:
            out.append(bitbuf & ((1 << bits) - 1))
            bitbuf >>= bits
            nbits -= bits
    return out

px, py, pz = -18, 68, 395
root = find_chunk(px, pz)
print("chunk", px >> 4, pz >> 4)
if root is None:
    sys.exit()
lx, lz = px & 15, pz & 15
for s in root.get("sections"):
    sy = int(s.get("Y", 0)) << 4
    if not (sy - 4 <= py <= sy + 12):
        continue
    bs = s.get("block_states")
    if bs is None:
        continue
    palette = bs.get("palette", [])
    data = bs.get("data")
    if not palette or data is None:
        continue
    bits = max(1, (len(palette) - 1).bit_length())
    vals = unpack(data, bits, 4096)
    print("section y", sy, "palette", len(palette))
    for dy in range(-4, 13):
        y = sy + (py & 15) + dy
        if y < sy or y >= sy + 16:
            continue
        idx = ((y & 15) * 16 + lz) * 16 + lx
        if idx >= len(vals):
            continue
        p = palette[vals[idx]]
        name = p.get("Name") if hasattr(p, "get") else str(p)
        props = p.get("Properties") if hasattr(p, "get") else None
        extra = ""
        if props:
            try:
                extra = " " + str({k: v for k, v in props.items() if k in ("facing", "half", "shape", "open", "powered")})
            except Exception:
                pass
        print(f"y={y} {name}{extra}")