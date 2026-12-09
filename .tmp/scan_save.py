import gzip, zlib, os, sys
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
    except Exception as e:
        return None

# player data
pd = os.path.join(SAVE, "playerdata")
for fn in os.listdir(pd):
    if fn.endswith(".dat"):
        with open(os.path.join(pd, fn), 'rb') as f:
            root = nbtlib.File.parse(__import__('io').BytesIO(gzip.decompress(f.read())))
        pos = root.get("Pos")
        print("PLAYER", fn, "Pos:", list(pos) if pos is not None else None)
        print("  Dimension:", root.get("Dimension"))
        print("  Health:", root.get("Health"))

# scan chunks
found = {}
for fn in sorted(os.listdir(os.path.join(SAVE, "region"))):
    if not fn.endswith(".mca"):
        continue
    path = os.path.join(SAVE, "region", fn)
    with open(path, "rb") as f:
        f.seek(0, os.SEEK_END)
        size = f.tell()
    # each chunk 4KB header; max 1024 chunks per region
    for idx in range(1024):
        x = (idx % 32) * 16
        z = (idx // 32) * 16
        root = read_chunk(path, x, z)
        if root is None:
            continue
        ents = root.get("entities")
        if ents is None:
            continue
        for e in ents:
            eid = str(e.get("id", ""))
            if "asmoday" in eid.lower() or "mouth" in eid.lower():
                pos = e.get("Pos")
                key = eid
                found.setdefault(key, []).append((fn, x, z, list(pos) if pos is not None else None))

print("ENTITIES:")
for k, v in found.items():
    print(k, v)
if not found:
    print("none")