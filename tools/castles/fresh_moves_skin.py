"""Author 64x64 Fresh Moves eye pixels and optional NPC blink frames."""

def add_fresh_moves_eyes(image, face_y=12, *, height=1):
    """Copy two eye pairs at x=9..10 and x=13..14 into unused head UVs."""
    if image.mode != "RGBA" or image.size != (64, 64):
        raise ValueError("Fresh Moves skins require a 64x64 RGBA image")
    if face_y not in range(11, 15) or height not in (1, 2):
        raise ValueError("Unsupported Fresh Moves eye size or face row")

    # The JEM provides four vertical registrations for each size. Unused opaque
    # pixels can select multiple eyes on exported skins with filled UV gutters.
    for x0 in (0, 24, 32, 56):
        image.paste((0, 0, 0, 0), (x0, 0, x0 + 8, 8))

    row = 14 - face_y
    if height == 1:
        x0, lid_y = 4, 2 * (3 - row)
    else:
        x0 = 24 if row < 2 else 28
        lid_y = 5 - 3 * (row % 2)
    for i, x in enumerate((9, 10, 13, 14)):
        for offset in range(-1, height):
            image.putpixel((x0 + i, lid_y + offset + 1), image.getpixel((x, face_y + offset)))
    return image


def blink_frame(image, face_y=12, *, height=1):
    """Cover the two eye pairs with their eyelid row for custom mob renderers."""
    closed = image.copy()
    for x in (9, 10, 13, 14):
        lid = image.getpixel((x, face_y - 1))
        for offset in range(height):
            closed.putpixel((x, face_y + offset), lid)
    return closed
