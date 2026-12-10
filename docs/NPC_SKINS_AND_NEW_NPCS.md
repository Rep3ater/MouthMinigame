# Adding NPCs and NPC skins

The mod's humanoid dialogue NPCs use `DialogueNpc`. Their player-style renderer now supports a per-entity texture override, so a maid outfit or another skin does not need a new renderer.

## Give an existing NPC a different skin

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
