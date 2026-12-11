"""Draw original 64×64 court-demon skins with Fresh Moves eye pixels."""

from pathlib import Path
from random import Random

from PIL import Image, ImageDraw

from fresh_moves_skin import add_fresh_moves_eyes, blink_frame


OUTPUT = (Path(__file__).resolve().parents[2] /
          'src/main/resources/assets/kingsrequiem/textures/entity/fresh_moves/demons')
COURTS = {
    'asmoday': ('#292831', '#705291', '#c1acd8'),
    'purson': ('#323438', '#74777b', '#e1e1dd'),
    'beleth': ('#423331', '#864450', '#aabb7f'),
    'baal': ('#463c38', '#ad8149', '#edca83'),
}
FACES = [
    ('#a76661', '#ebce9d', '#411d2d'),
    ('#857981', '#d1dae9', '#2d2936'),
    ('#6a7066', '#ded4ba', '#2f4231'),
    ('#bd978a', '#eed6aa', '#583039'),
]


def tone(color, step):
    if isinstance(color, str):
        color = tuple(bytes.fromhex(color[1:]))
    return tuple(max(0, min(255, v + step)) for v in color)


def box(draw, x, y, width, depth, height, color, rng):
    # Skin UV net: top and bottom above the four side faces.
    for dx, dy, w, h, shade in (
        (depth, 0, width, depth, 12), (depth + width, 0, width, depth, -12),
        (0, depth, depth, height, -13), (depth, depth, width, height, 2),
        (depth + width, depth, depth, height, -7),
        (2 * depth + width, depth, width, height, -17),
    ):
        for px in range(x + dx, x + dx + w):
            for py in range(y + dy, y + dy + h):
                draw.point((px, py), fill=tone(color, shade + rng.choice((-3, 0, 0, 2))))


def skin(court, variant):
    dark, trim, bright = COURTS[court]
    face, horn, shadow = FACES[variant]
    rng = Random(f'{court}:{variant}')
    image = Image.new('RGBA', (64, 64))
    d = ImageDraw.Draw(image)
    box(d, 0, 0, 8, 8, 8, face, rng)
    box(d, 16, 16, 8, 4, 12, dark, rng)
    for uv in ((40, 16), (32, 48), (0, 16), (16, 48)):
        box(d, *uv, 4, 4, 12, dark, rng)
        x, y = uv
        d.rectangle((x, y+11, x+15, y+12), fill=trim)
        d.line((x, y+15, x+15, y+15), fill=shadow)
    d.rectangle((20, 20, 27, 21), fill=trim)
    d.line((20, 28, 27, 28), fill=trim)
    for i in range(4):
        d.point((21+i, 22+i), fill=bright)
        d.point((26-i, 22+i), fill=bright)
    d.line((10, 14, 13, 14), fill=shadow)
    d.point((12, 13), fill=tone(face, 15))
    d.line((9, 11, 10, 11), fill=shadow)
    d.line((13, 11, 14, 11), fill=shadow)
    for white, iris in ((9, 10), (14, 13)):
        d.point((white, 12), fill='#f2e9d4')
        d.point((iris, 12), fill=bright)
    for i, hx in enumerate((41, 46)):
        if variant == 3 and i == 1:
            continue
        d.line((hx, 8, hx, 10 + (variant % 2)), fill=horn, width=2)
        d.point((hx + i, 8), fill=tone(horn, 22))
        d.point((hx, 11), fill=shadow)
    if variant in (1, 3):
        d.line((43, 9, 44, 10), fill=bright)
        d.line((43, 13, 44, 13), fill=shadow)
    else:
        d.point((10, 15), fill=horn)
        d.point((13, 15), fill=horn)
    if court == 'purson':
        alpha = image.getchannel('A')
        image = image.convert('L').convert('RGBA')
        image.putalpha(alpha)
    return add_fresh_moves_eyes(image)


if __name__ == '__main__':
    OUTPUT.mkdir(parents=True, exist_ok=True)
    blink_output = OUTPUT.parent / 'blink' / 'demons'
    blink_output.mkdir(parents=True, exist_ok=True)
    for court in COURTS:
        for variant in range(len(FACES)):
            image = skin(court, variant)
            name = f'{court}_{variant + 1}'
            image.save(OUTPUT / f'{name}.png')
            blink_frame(image).save(blink_output / f'{name}.png')
