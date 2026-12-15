"""Generate 64x64 beggar and beggar-robber skins plus Fresh Moves eye & blink frames (pure stdlib)."""

from pathlib import Path
import struct
import zlib

ENTITY_DIR = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingsrequiem/textures/entity"


def write_png(path: Path, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    height = len(pixels)
    width = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for r, g, b, a in row:
            raw.extend((r, g, b, a))

    def chunk(tag: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(raw), level=9)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b""))


def blank() -> list[list[tuple[int, int, int, int]]]:
    return [[(0, 0, 0, 0) for _ in range(64)] for _ in range(64)]


def fill(img, x0, y0, w, h, color):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            img[y][x] = color


def noise_fill(img, x0, y0, w, h, base, alt, mod=5):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            img[y][x] = alt if (x * 7 + y * 13) % mod == 0 else base


def add_fresh_moves_eyes_y12(img):
    for x0 in (0, 24, 32, 56):
        fill(img, x0, 0, 8, 8, (0, 0, 0, 0))
    for i, x in enumerate((9, 10, 13, 14)):
        img[2][4 + i] = img[11][x]
        img[3][4 + i] = img[12][x]


def make_blink(img):
    closed = [row[:] for row in img]
    for x in (9, 10, 13, 14):
        closed[12][x] = closed[11][x]
    return closed


def draw_beggar(skin_tone, hair, shirt, patch, pants, shoes, sclera, pupil, *, mask=None, hood=None):
    img = blank()
    # Head (0,0)-(32,16)
    noise_fill(img, 0, 0, 32, 16, skin_tone, (max(0, skin_tone[0] - 10), max(0, skin_tone[1] - 10), max(0, skin_tone[2] - 10), 255), 7)
    fill(img, 0, 0, 8, 8, (0, 0, 0, 0))
    fill(img, 24, 0, 8, 8, (0, 0, 0, 0))
    # Hair on top, back, sides, and messy bangs
    noise_fill(img, 8, 0, 8, 8, hair, (max(0, hair[0] - 10), max(0, hair[1] - 10), max(0, hair[2] - 10), 255), 4)
    fill(img, 0, 8, 8, 4, hair)
    fill(img, 16, 8, 8, 4, hair)
    fill(img, 24, 8, 8, 8, hair)
    fill(img, 8, 8, 8, 2, hair)
    img[10][8] = hair
    img[10][15] = hair
    # Dark under-eye exhaustion + eyes at y=12
    lid = (max(0, skin_tone[0] - 22), max(0, skin_tone[1] - 22), max(0, skin_tone[2] - 22), 255)
    for x in (9, 10, 13, 14):
        img[11][x] = lid
        img[13][x] = lid
    img[12][9] = sclera
    img[12][10] = pupil
    img[12][13] = pupil
    img[12][14] = sclera
    # Stubble / mouth or bandana mask
    if mask is not None:
        noise_fill(img, 8, 13, 8, 3, mask, (max(0, mask[0] - 12), max(0, mask[1] - 12), max(0, mask[2] - 12), 255), 3)
        fill(img, 0, 13, 8, 3, mask)
        fill(img, 16, 13, 8, 3, mask)
        fill(img, 24, 13, 8, 3, mask)
    else:
        stubble = (max(0, skin_tone[0] - 32), max(0, skin_tone[1] - 30), max(0, skin_tone[2] - 28), 255)
        fill(img, 10, 14, 4, 2, stubble)
        img[14][11] = lid
        img[14][12] = lid
    if hood is not None:
        # Outer hood layer (32,0)-(64,16)
        noise_fill(img, 40, 0, 8, 8, hood, (max(0, hood[0] - 10), max(0, hood[1] - 10), max(0, hood[2] - 10), 255), 4)
        fill(img, 32, 8, 8, 8, hood)
        fill(img, 48, 8, 8, 8, hood)
        fill(img, 56, 8, 8, 8, hood)
        fill(img, 40, 8, 8, 2, hood)

    # Torso (16,16)-(40,32)
    noise_fill(img, 16, 16, 24, 16, shirt, patch, 6)
    # Ragged belt/rope
    fill(img, 16, 28, 24, 2, (48, 45, 42, 255))
    # Torn patches on torso overlay (16,32)-(40,48)
    fill(img, 21, 38, 3, 4, patch)
    fill(img, 32, 36, 4, 3, patch)

    # Right & Left Arms (40,16)-(56,32) and (32,48)-(48,64)
    for ax, ay in ((40, 16), (32, 48)):
        noise_fill(img, ax, ay, 16, 12, shirt, patch, 5)
        # Exposed dirty hands at bottom of sleeve
        fill(img, ax, ay + 12, 16, 4, skin_tone)
        fill(img, ax + 4, ay, 4, 4, shirt)

    # Right & Left Legs (0,16)-(16,32) and (16,48)-(32,64)
    for lx, ly in ((0, 16), (16, 48)):
        noise_fill(img, lx, ly, 16, 13, pants, patch, 6)
        fill(img, lx, ly + 13, 16, 3, shoes)

    return img


def main():
    skins = {
        "beggar_1": draw_beggar(
            skin_tone=(168, 152, 138, 255),
            hair=(62, 58, 54, 255),
            shirt=(92, 88, 82, 255),
            patch=(64, 62, 58, 255),
            pants=(54, 54, 56, 255),
            shoes=(36, 35, 34, 255),
            sclera=(212, 210, 206, 255),
            pupil=(68, 72, 74, 255),
        ),
        "beggar_2": draw_beggar(
            skin_tone=(156, 146, 138, 255),
            hair=(48, 46, 46, 255),
            shirt=(78, 82, 84, 255),
            patch=(112, 110, 104, 255),
            pants=(46, 48, 52, 255),
            shoes=(28, 28, 30, 255),
            sclera=(205, 205, 205, 255),
            pupil=(52, 58, 62, 255),
        ),
        "beggar_3": draw_beggar(
            skin_tone=(146, 134, 124, 255),
            hair=(104, 102, 98, 255),
            shirt=(108, 102, 92, 255),
            patch=(76, 74, 70, 255),
            pants=(64, 64, 66, 255),
            shoes=(38, 36, 36, 255),
            sclera=(208, 206, 200, 255),
            pupil=(78, 72, 68, 255),
        ),
        "beggar_robber": draw_beggar(
            skin_tone=(148, 138, 130, 255),
            hair=(34, 34, 36, 255),
            shirt=(42, 44, 48, 255),
            patch=(68, 70, 74, 255),
            pants=(30, 32, 36, 255),
            shoes=(20, 20, 22, 255),
            sclera=(216, 216, 218, 255),
            pupil=(44, 48, 52, 255),
            mask=(58, 56, 58, 255),
            hood=(34, 36, 40, 255),
        ),
    }

    for name, img in skins.items():
        write_png(ENTITY_DIR / f"{name}.png", img)
        fm = [row[:] for row in img]
        add_fresh_moves_eyes_y12(fm)
        write_png(ENTITY_DIR / "fresh_moves" / f"{name}.png", fm)
        write_png(ENTITY_DIR / "fresh_moves" / "blink" / f"{name}.png", make_blink(fm))
        print("Generated", name)


if __name__ == "__main__":
    main()
