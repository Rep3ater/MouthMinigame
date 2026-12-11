"""Derive Fresh Moves skins and blink frames from the supplied NPC textures."""

from pathlib import Path

from PIL import Image

from fresh_moves_skin import add_fresh_moves_eyes, blink_frame


ENTITY_TEXTURES = (
    Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingsrequiem/textures/entity"
)

# Row, eye height, sclera, pupil. A missing color keeps the original eye pairs.
STAFF = {
    "asmoday_player": (12, 1, None, None),
    "beleth": (13, 1, (231, 241, 219), (43, 72, 48)),
    "guarda_asmoday": (13, 1, (35, 29, 43), (158, 101, 242)),
    "guard_purson": (12, 1, (36, 36, 36), (165, 165, 165)),
    "maid": (13, 1, (228, 219, 233), (93, 53, 123)),
    "maid_masculino": (13, 1, (232, 224, 238), (103, 58, 111)),
    "maid_bethany_fem": (13, 1, (208, 195, 207), (136, 30, 62)),
    "maid_masc_beth": (13, 2, (246, 240, 223), (40, 102, 49)),
    "maid_female_purson": (12, 1, (58, 58, 58), (195, 195, 195)),
    "maid_male_purson": (12, 1, (39, 39, 39), (171, 171, 171)),
    "guard_beleth": (12, 1, (46, 36, 40), (123, 207, 109)),
    "guard_baal": (12, 1, (41, 35, 30), (237, 170, 68)),
    "maid_female_baal": (12, 1, (71, 52, 50), (255, 195, 73)),
    "maid_male_baal": (12, 1, (51, 42, 32), (231, 167, 52)),
}

LIVERIES = {
    "guard_purson": ("guard_purson", ((18, 18, 18), (81, 81, 81), (221, 221, 221))),
    "maid_female_purson": ("maid_female_purson", ((17, 17, 17), (92, 92, 92), (236, 236, 236))),
    "maid_male_purson": ("maid_male_purson", ((17, 17, 17), (89, 89, 89), (231, 231, 231))),
    "guard_beleth": ("guard_purson", ((52, 20, 30), (122, 40, 49), (120, 159, 108))),
    "guard_baal": ("guard_purson", ((28, 35, 57), (51, 78, 129), (220, 163, 82))),
    "maid_female_baal": ("maid_female_purson", ((30, 35, 66), (59, 82, 131), (235, 192, 126))),
    "maid_male_baal": ("maid_male_purson", ((26, 35, 58), (53, 80, 120), (227, 173, 93))),
}


def recolor_livery(image, palette):
    low, middle, high = palette
    for y in range(16, 64):
        for x in range(64):
            r, g, b, alpha = image.getpixel((x, y))
            if not alpha:
                continue
            luminance = (r * 3 + g * 6 + b) / 10
            lo, hi = (low, middle) if luminance < 85 else (middle, high)
            t = min(1, luminance / 85 if luminance < 85 else (luminance - 85) / 170)
            rgb = tuple(round(a + (b - a) * t) for a, b in zip(lo, hi))
            image.putpixel((x, y), (*rgb, alpha))


def grayscale_head(image):
    head = image.crop((0, 0, 64, 16))
    gray = head.convert("L")
    image.paste(Image.merge("RGBA", (gray, gray, gray, head.getchannel("A"))), (0, 0))


def convert_staff():
    destination = ENTITY_TEXTURES / "fresh_moves"
    (destination / "blink").mkdir(parents=True, exist_ok=True)

    for name, (face_y, height, sclera, pupil) in STAFF.items():
        named_source = ENTITY_TEXTURES / f"{name}.png"
        authored_livery = name in ("guard_beleth", "guard_baal") and named_source.is_file()
        source = LIVERIES[name][0] if name in LIVERIES and not authored_livery else name
        with Image.open(ENTITY_TEXTURES / f"{source}.png") as png:
            image = png.convert("RGBA")
        if name in LIVERIES and not authored_livery:
            recolor_livery(image, LIVERIES[name][1])
        if name.endswith("_purson"):
            grayscale_head(image)
        if sclera is not None:
            for x, color in zip((9, 10, 13, 14), (sclera, pupil, pupil, sclera)):
                for y in range(face_y, face_y + height):
                    image.putpixel((x, y), (*color, 255))
                    image.putpixel((x + 32, y), (0, 0, 0, 0))
        add_fresh_moves_eyes(image, face_y, height=height)
        image.save(destination / f"{name}.png")
        blink_frame(image, face_y, height=height).save(destination / "blink" / f"{name}.png")

    # Unknown Identity is a real player's skin override, so EMF animates it directly.
    with Image.open(ENTITY_TEXTURES / "unknown_identity/skin.png") as png:
        image = png.convert("RGBA")
    add_fresh_moves_eyes(image, 11).save(destination / "unknown_identity.png")


if __name__ == "__main__":
    convert_staff()
