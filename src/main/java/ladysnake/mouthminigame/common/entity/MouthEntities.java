package ladysnake.mouthminigame.common.entity;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.castle.BaalCitizen;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.castle.FamilyChild;
import ladysnake.mouthminigame.common.entity.pvp.BullDemonEntity;
import ladysnake.mouthminigame.common.entity.pvp.MacePvperEntity;
import ladysnake.mouthminigame.common.entity.pvp.PaperEntity;
import ladysnake.mouthminigame.common.entity.pvp.SwordShieldEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MouthEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
        DeferredRegister.create(Registries.ENTITY_TYPE, MouthMinigameMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<MouthEntity>> MOUTH = ENTITY_TYPES.register(
        "mouth",
        () -> EntityType.Builder.<MouthEntity>of(MouthEntity::new, MobCategory.MISC)
            .sized(13.0F, 19.2F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("mouth").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<BullDemonEntity>> BULL_DEMON = ENTITY_TYPES.register(
        "bull_demon",
        () -> EntityType.Builder.of(BullDemonEntity::new, MobCategory.MONSTER)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("bull_demon").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<SwordShieldEntity>> SWORD_SHIELD = ENTITY_TYPES.register(
        "sword_shield",
        () -> EntityType.Builder.of(SwordShieldEntity::new, MobCategory.MONSTER)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("sword_shield").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<MacePvperEntity>> MACE_PVPER = ENTITY_TYPES.register(
        "mace_pvper",
        () -> EntityType.Builder.of(MacePvperEntity::new, MobCategory.MONSTER)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("mace_pvper").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<PaperEntity>> PAPER = ENTITY_TYPES.register(
        "paper",
        () -> EntityType.Builder.of(PaperEntity::new, MobCategory.MISC)
            .sized(0.75F, 0.9F)
            .clientTrackingRange(4)
            .build(MouthMinigameMod.id("paper").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<AsmodayEntity>> ASMODAY = ENTITY_TYPES.register(
        "asmoday",
        () -> EntityType.Builder.of(AsmodayEntity::new, MobCategory.MISC)
            .sized(0.65F, 1.9F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("asmoday").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<SlidingShotEntity>> SLIDING_SHOT = ENTITY_TYPES.register(
        "sliding_shot",
        () -> EntityType.Builder.<SlidingShotEntity>of(SlidingShotEntity::new, MobCategory.MISC)
            .sized(0.4F, 0.6F)
            .noSave()
            .noSummon()
            .clientTrackingRange(8)
            .updateInterval(20)
            .build(MouthMinigameMod.id("sliding_shot").toString())
    );

    public static final DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> BELETH = registerNpc("beleth");
    public static final DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> BAAL = registerNpc("baal");
    public static final DeferredHolder<EntityType<?>, EntityType<PursonEntity>> PURSON = ENTITY_TYPES.register(
        "purson", () -> EntityType.Builder.of(PursonEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("purson").toString())
    );
    public static final DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> MAID = registerNpc("maid");
    public static final DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> KNIGHT = registerNpc("knight");
    public static final DeferredHolder<EntityType<?>, EntityType<BeggarEntity>> BEGGAR = ENTITY_TYPES.register(
        "beggar", () -> EntityType.Builder.of(BeggarEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("beggar").toString())
    );
    public static final DeferredHolder<EntityType<?>, EntityType<BaalCitizen>> BAAL_CITIZEN = ENTITY_TYPES.register(
        "baal_citizen", () -> EntityType.Builder.of(BaalCitizen::new, MobCategory.MISC)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("baal_citizen").toString())
    );
    public static final DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> THRONE_DEMON = registerNpc("throne_demon");
    public static final DeferredHolder<EntityType<?>, EntityType<FamilyChild>> FAMILY_CHILD = ENTITY_TYPES.register(
        "family_child", () -> EntityType.Builder.of(FamilyChild::new, MobCategory.MISC)
            .sized(0.36F, 0.94F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id("family_child").toString())
    );

    private static DeferredHolder<EntityType<?>, EntityType<DialogueNpc>> registerNpc(String name) {
        return ENTITY_TYPES.register(name, () -> EntityType.Builder.of(DialogueNpc::new, MobCategory.MISC)
            .sized(0.6F, 1.8F)
            .clientTrackingRange(10)
            .build(MouthMinigameMod.id(name).toString()));
    }

    private MouthEntities() {}
}
