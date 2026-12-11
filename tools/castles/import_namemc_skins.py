"""Install supplied NameMC skin PNGs into the sixteen generic castle posts.

Pass a JSON array with court, file (relative to the JSON), source (NameMC
skin page), and optional slim, eye_row, and eye_height fields per skin.
Supply PNGs you have permission to include with the mod.
"""

import argparse
import json
from pathlib import Path
import re
from urllib.parse import urlsplit

from PIL import Image

from fresh_moves_skin import add_fresh_moves_eyes, blink_frame
from staff import GUARDS, IMPORTED_ROSTER, SKINS


def import_skins(manifest):
    entries = json.loads(manifest.read_text(encoding='utf-8'))
    if not isinstance(entries, list) or not entries:
        raise ValueError('Expected a nonempty array of skin entries')
    roster = {court: [] for court in GUARDS}
    prepared = []
    sources = set()
    for entry in entries:
        court, filename, source = (entry[key] for key in ('court', 'file', 'source'))
        if court not in roster or len(roster[court]) >= len(GUARDS[court][1]) - 1:
            raise ValueError(f'Unknown court or too many skins assigned to {court}')
        url = urlsplit(source)
        if (url.scheme != 'https' or url.hostname not in ('namemc.com', 'www.namemc.com')
                or not re.fullmatch(r'/skin/[0-9a-f]{16}', url.path)):
            raise ValueError(f'Expected a NameMC skin-page URL for {filename}')
        if url.path in sources:
            raise ValueError(f'Duplicate skin page: {source}')
        sources.add(url.path)

        with Image.open(manifest.parent / filename) as png:
            if png.format != 'PNG' or png.size != (64, 64):
                raise ValueError(f'{filename} must be a 64×64 PNG')
            image = png.convert('RGBA')
        if court == 'purson':
            gray = image.convert('L')
            image = Image.merge('RGBA', (gray, gray, gray, image.getchannel('A')))
        eye_row = entry.get('eye_row', 12)
        eye_height = entry.get('eye_height', 1)
        add_fresh_moves_eyes(image, eye_row, height=eye_height)
        closed = blink_frame(image, eye_row, height=eye_height)
        model = 'slim' if entry.get('slim', False) else 'wide'
        texture = f'namemc/{model}/{court}_{url.path.rsplit("/", 1)[-1]}'
        roster[court].append({'texture': texture, 'source': source})
        prepared.append((texture, image, closed))

    for texture, image, closed in prepared:
        for relative, frame in ((texture, image), (f'blink/{texture}', closed)):
            output = SKINS / f'{relative}.png'
            output.parent.mkdir(parents=True, exist_ok=True)
            frame.save(output)
    IMPORTED_ROSTER.write_text(json.dumps(roster, indent=2) + '\n', encoding='utf-8')
    return len(prepared)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('manifest', type=Path)
    args = parser.parse_args()
    print(f'Imported {import_skins(args.manifest)} skins. Run generate.py to place them in castles.')
