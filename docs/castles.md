# Castle templates

KingsRequiem ships reusable castle templates under `data/kingsrequiem/structure`. The four original keeps are `asmoday_castle`, `purson_castle`, `beleth_castle`, and `baal_castle`. The additional `gothic_castle` is a separate, editable Gothic keep built around a furnished throne hall.

## Generate or regenerate the Gothic keep

The castle source is `tools/castles/gothic.py`. It uses the same coordinate helpers and NBT writer as the other castle designs. Edit that Python file to change rooms, furniture, block palettes, towers, or the courtyard, then regenerate the resource files from the repository root:

```powershell
py -3 tools/castles/generate.py gothic
```

Python 3.11 or newer is required; no third-party Python packages are used. The command writes the NBT template, its world-generation definition, its biome tag, and updates the shared `royal_castles` structure set. Rebuild the mod afterward with `./gradlew runClient` (use `./gradlew.bat runClient` on Windows).

## Place castles in a creative world

The vanilla `/place template` command places a template directly. Stand on the ground where you want the castle floor, then use:

```mcfunction
/place template kingsrequiem:gothic_castle ~ ~-13 ~
```

The template includes a twelve-block foundation below its floor. The `~-13` offset accounts for the player's feet being one block above the ground. The same placement offset works for the four original keeps:

```mcfunction
/place template kingsrequiem:asmoday_castle ~120 ~-13 ~
/place template kingsrequiem:purson_castle ~240 ~-13 ~
/place template kingsrequiem:beleth_castle ~360 ~-13 ~
/place template kingsrequiem:baal_castle ~480 ~-13 ~
```

The example offsets arrange the castles in a line with room between them. Run the commands in a new Creative world with cheats enabled. `/place template` works in an existing world too; it does not depend on natural structure generation.

## Customize and save variants

You can edit the placed castle normally in Creative mode: replace blocks, remove rooms, change banners, or add your own NPCs. For repeatable design changes, edit `tools/castles/gothic.py` and rerun the generator. The `Castle.furniture(...)` markers intentionally carry optional `refurbished_furniture` block IDs while keeping vanilla fallbacks, so the design remains usable without that furniture mod.

Structure blocks can load and save smaller sections of a castle. Java's structure-block size limit means the entire Gothic keep is too large for one structure-block selection; use `/place template` to load the complete keep, then use structure blocks for rooms, towers, or other sections. A saved structure-block variant is stored with that world's generated structures and can be loaded again in that world.

Natural generation is also enabled through the `royal_castles` structure set. Like other world-generation changes, it affects newly generated chunks; use `/place template` to add the castle to already explored areas.


## Make a paused castle workshop

An optional Java 1.21.1 datapack is included at `datapacks/CastleWorkshop`. Copy its `CastleWorkshop` folder into a world's `datapacks` folder, open the world with cheats enabled, and stand where you want the Gothic Keep's entrance. Run:

```mcfunction
/reload
/function kingsrequiem:castle_workshop/setup
/tick freeze
```

The function places all five castle templates in a row, 128 blocks apart, fixes the time and weather, and disables natural mob spawning, fire tick, and mob griefing. `/tick freeze` then pauses world simulation, including NPC AI, while players can still move and edit. Use `/tick unfreeze` to resume or `/tick step 1s` to advance one second at a time.
