# Adding NPCs and NPC skins

The mod's humanoid dialogue NPCs use `DialogueNpc`. Their player-style renderer now supports a per-entity texture override, so a maid outfit or another skin does not need a new renderer.

## In-game debug commands

Operators can use `/krdebug` and Tab to discover subcommands. Supply one NPC per command. This example targets the nearest maid and sets her gameplay gender to female while keeping her current skin.

```mcfunction
/krdebug npc @n[type=kingsrequiem:maid] gender female
```

Use `gender male` to set the male override, or `gender auto` to restore the built-in defaults. The override saves with the NPC. An active pregnancy continues if you change the override.

| Command path | Controls |
| --- | --- |
| `npc <entity>` | Inspect gender, skin, health, AI, pregnancy and current gesture. |
| `npc <entity> skin` / `name` | Set or reset the texture or display name. Use `skin restorer` to fetch a skin through Skin Restorer. |
| `npc <entity> gesture <name> [ticks]` | Play a synced NPC gesture. |
| `npc <entity> ai <enabled>` / `glow <enabled>` / `heal` / `clear_target` | Change AI, outline, health or the current combat target. |
| `npc <entity> relationship <player>` | Inspect the relationship, set `bond <score>` or `type <none\|friendship\|romance>`, or use `marry` and `separate`. Marriage uses the normal relationship requirements. |
| `npc <entity> pregnancy` | Inspect the pregnancy or use `start <co_parent>`, `age <0–168>` in real-world hours, `labor`, `deliver` or `cancel`. Debug start bypasses the bond requirement. |
| `player <player>` | Inspect castle security and drunkenness, set `trust <true\|false>` or apply `shots <count>`. |
| `mouth <entity>` | Inspect a mouth entity or set `jaw <0–1>`, `scale <0.1–4>` or `auto <true\|false>`. |

## Give an existing NPC a different skin

### Fetch a skin with Skin Restorer

Install [Skin Restorer for NeoForge 1.21.1](https://modrinth.com/mod/skinrestorer/version/VW4OYPBP) on the server, or in the game instance hosting a single-player world. Operators can apply a skin from an enabled provider to a humanoid Kings Requiem NPC.

```mcfunction
/krdebug npc @n[type=kingsrequiem:maid] skin restorer mojang jeb_
/krdebug npc @n[type=kingsrequiem:maid] skin restorer web "https://example.com/skin.png" slim
/krdebug npc @n[type=kingsrequiem:maid] skin reset
```

Use Tab to see the providers enabled in Skin Restorer. The `web` provider uses `classic` by default and also accepts `slim`. Mojang skins use the model from the player profile. The provider must return a texture supported by Minecraft's built-in skin loader.

The NPC saves its downloaded skin profile and shares it with tracking clients. Remote clients only need Kings Requiem to display it. The local texture is used while the client loads the new skin, or if loading fails. Use `skin set` to replace the restored skin with a local texture, or `skin reset` to restore the NPC's default appearance.

### Use a local PNG texture

Put the PNG texture in:

```
src/main/resources/assets/kingsrequiem/textures/entity/maid.png
```

The texture should be a Minecraft player skin (64x64, with the usual skin layout). Then summon an existing NPC with the override:

```mcfunction
/summon kingsrequiem:beleth ~ ~ ~ {NpcSkin:"kingsrequiem:textures/entity/maid.png"}
```

You can use the same NBT on Purson. The custom texture is saved with the entity and synchronized to clients. If the tag is omitted, the renderer's normal texture is used.

From Java, set or clear the texture like this:

```java
npc.setSkin(MouthMinigameMod.id("textures/entity/maid.png"));
npc.clearSkin();
```

This changes only the appearance; the NPC keeps its original dialogue profile and behavior.

## Register a new humanoid NPC type

For a new NPC that needs its own entity ID:

1. Add a type in `MouthEntities.java` using the existing helper:
   `public static final DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> MAID = registerNpc("maid");`
2. Add its attributes in `MouthMinigameMod.onEntityAttributes`:
   `event.put(MouthEntities.MAID.get(), Mob.createMobAttributes().build());`
3. Register its renderer in `MouthMinigameClient.onRegisterRenderers`, passing its default texture:
   `event.registerEntityRenderer(MouthEntities.MAID.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/maid.png")));`
4. If it should have a spawn egg, register a `DeferredSpawnEggItem` in `MouthBlocks.java` and add it to the Spawn Eggs creative tab in `MouthMinigameMod.onBuildCreativeTab`.
5. Add a dedicated `DialogueProfile` and dialogue data for it. `DialogueProfile.of` currently knows Asmoday, Beleth, and Purson; simply registering an entity does not automatically create a new dialogue personality.

Use a separate entity class only when the NPC needs unique logic, synchronized states, or animations. For ordinary humanoid characters, reusing `DialogueNpc` is enough.


## Maid NPC

The Maid is a separate entity and dialogue profile. Spawn her with:

```mcfunction
/summon kingsrequiem:maid ~ ~ ~ {NpcSkin:"kingsrequiem:textures/entity/maid.png"}
```

Place a 64x64 player skin at `src/main/resources/assets/kingsrequiem/textures/entity/maid.png`. You can also use `/summon kingsrequiem:maid ~ ~ ~` and apply the skin later with Java using `maid.setSkin(MouthMinigameMod.id("textures/entity/maid.png"));`. The skin is stored on the entity and synchronized to tracking clients. The default appearance currently uses the fallback player skin until you provide a custom texture.

Maid has her own dialogue profile, friendship progression, and lore lines in both `en_us.json` and `pt_br.json`; her conversations focus on maintaining the castle, her work, and finding time to rest. Spawn egg: `kingsrequiem:maid_spawn_egg`.


## Knight NPC

The Knight is a separate dialogue NPC with an honor-focused personality, independent friendship progression, and a ten-part backstory. Spawn with a custom 64x64 player skin:

```mcfunction
/summon kingsrequiem:knight ~ ~ ~ {NpcSkin:"kingsrequiem:textures/entity/knight.png"}
```

Place the texture at `src/main/resources/assets/kingsrequiem/textures/entity/knight.png`. You can omit `NpcSkin` to use the fallback player skin, or set it later with `knight.setSkin(MouthMinigameMod.id("textures/entity/knight.png"));`. Spawn egg: `kingsrequiem:knight_spawn_egg`.
