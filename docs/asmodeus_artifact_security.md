# Asmoday artifacts and castle security

## Night-time castle rules

- Asmoday enters the supplied sleep pose while it is night and no throne scene is running. The server owns the sleeping flag; the normal player-model renderer plays the matching Player Animation Library clip and the finale GeoEntity controller also knows the sleep clip.
- Guards and maids only detect players at night. A sighting requires a living, non-spectator player in the NPC's forward view and a clear block ray. The invisibility effect (and other invisible entity state) bypasses detection.
- Guards scan within 18 blocks. A confirmed sighting broadcasts an alarm to loaded guards within 96 blocks. Alerted guards may pursue up to 96 blocks from their post; they return to their normal 12-block post radius after the target is no longer valid.
- Maids scan within 14 blocks. A maid walks to the nearest guard within 40 blocks at her existing 0.10 movement-speed base value, then sends the same alarm. Maids do not attack the intruder.
- NPC head tracking is suppressed for players within 3 blocks at night. Guards can still swing and deal damage at this range.

The main tuning values are in `CastleSecurity` and `DialogueNpc`.

## Artifacts and ranks

The three unique, single-stack items are:

1. `kingsrequiem:lambs_skin`
2. `kingsrequiem:bull_eyes`
3. `kingsrequiem:asmoday_eyes`

They use the vanilla eating animation and complete after 32 ticks. The server rechecks that the player is within 8 blocks of a living, sleeping Asmoday when eating completes. The consumed-artifact bitmask is stored in the player's persistent data and copied on death.

Each newly consumed artifact advances the PixelGore Goetic rank by one step, independent of the order the three items are eaten: Knight, President, then Count. The optional PixelGore bridge uses reflection; this mod still loads without PixelGore. A rank higher than the reward is never downgraded.

The Asmoday castle chest loot table includes a separate roll that awards one of the three artifacts. All three are also in the Combat creative tab for testing.

## Weakened encounter

After all three unique artifacts have been consumed, the sleeping castle Asmoday becomes weakened and glows. A main-hand right-click by a player with all three artifacts teleports that player to Y=-60 and starts the existing `AsmodaySequence.start` implementation directly. That is the same routine invoked by `/asmodeus`, but called directly so the earned player does not need operator permission. The finale-form Asmoday spawned by the sequence inherits the weakened/glowing flag.

## Animation assets

The sleep pose is adapted to both the Player Animation Library skeleton and the Asmoday Geo model. The normal Asmoday texture keeps using the repository's existing open-eye and blink textures.

The sheep and bull cutscenes now support five authored frames at these paths:

- `assets/kingsrequiem/textures/cutscene/sheep/frame_0.png` through `frame_4.png`
- `assets/kingsrequiem/textures/cutscene/bull/frame_0.png` through `frame_4.png`

The current repository only has frames 0-2 for each sequence. Until unique frames 3 and 4 are supplied, the renderer safely falls back to a five-beat ping-pong cadence (0, 1, 2, 1, 0). Add the missing PNGs at the listed paths and they will be picked up automatically without another code change.
