package ladysnake.mouthminigame.common.item;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.quiz.QuizPaper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MouthItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MouthMinigameMod.MOD_ID);

    public static final DeferredItem<AsmodayArtifactItem> LAMBS_SKIN = ITEMS.register(
        "lambs_skin",
        () -> new AsmodayArtifactItem(AsmodayArtifactItem.Artifact.LAMB_SKIN,
            new Item.Properties().rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AsmodayArtifactItem> BULL_EYES = ITEMS.register(
        "bull_eyes",
        () -> new AsmodayArtifactItem(AsmodayArtifactItem.Artifact.BULL_EYES,
            new Item.Properties().rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AsmodayArtifactItem> ASMODAY_EYES = ITEMS.register(
        "asmoday_eyes",
        () -> new AsmodayArtifactItem(AsmodayArtifactItem.Artifact.ASMODAY_EYES,
            new Item.Properties().rarity(Rarity.EPIC))
    );

    // Temporary visual item held only while the drinking animation is playing.
    public static final DeferredItem<Item> VODKA_SHOT_IN_HAND = ITEMS.register(
        "vodka_shot_in_hand",
        () -> new Item(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<Item> EMPTY_VODKA_SHOT = ITEMS.register(
        "empty_vodka_shot",
        () -> new Item(new Item.Properties().stacksTo(16))
    );

    public static final DeferredItem<Item> GAY_PAPER = ITEMS.register("gay_paper",
            () -> new Item(new Item.Properties())
    );
    public static final DeferredItem<QuizPaperItem> BARNABEI_PAPER = ITEMS.register(
        "barnabei_paper",
        () -> new QuizPaperItem(QuizPaper.BARNABEI, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<QuizPaperItem> PURUSHOTTAM_PAPER = ITEMS.register(
        "purshottam_paper",
        () -> new QuizPaperItem(QuizPaper.PURUSHOTTAM, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<QuizPaperItem> FREDERICH_PAPER = ITEMS.register(
        "frederich_paper",
        () -> new QuizPaperItem(QuizPaper.FREDERICH, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<MaceItem> BAALS_MACE = ITEMS.register(
        "baals_mace",
        () -> new MaceItem(new Item.Properties()
            .rarity(Rarity.EPIC)
            .durability(500)
            .component(DataComponents.TOOL, MaceItem.createToolProperties())
            .attributes(MaceItem.createAttributes()))
    );
    public static final DeferredItem<AsmodaysSpearItem> ASMODAYS_SPEAR = ITEMS.register(
        "asmodays_spear",
        () -> new AsmodaysSpearItem(new Item.Properties()
            .rarity(Rarity.EPIC)
            .durability(900)
            .attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(
                        MouthMinigameMod.id("asmodays_spear_attack_damage"),
                        6.0D,
                        AttributeModifier.Operation.ADD_VALUE
                    ),
                    EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                    new AttributeModifier(
                        MouthMinigameMod.id("asmodays_spear_attack_speed"),
                        -2.8D,
                        AttributeModifier.Operation.ADD_VALUE
                    ),
                    EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE,
                    new AttributeModifier(
                        MouthMinigameMod.id("asmodays_spear_reach"),
                        1.0D,
                        AttributeModifier.Operation.ADD_VALUE
                    ),
                    EquipmentSlotGroup.MAINHAND)
                .build()))
    );
    public static final DeferredItem<TrumpetItem> TRUMPET = ITEMS.register(
        "trumpet",
        () -> new TrumpetItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<PursonsSwordItem> PURSONS_SWORD = ITEMS.register(
        "pursons_sword",
        () -> new PursonsSwordItem(new Item.Properties()
            .rarity(Rarity.EPIC)
            .durability(1800)
            .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 4, -2.2F)))
    );
    public static final DeferredItem<PursonsShieldItem> PURSONS_SHIELD = ITEMS.register(
        "pursons_shield",
        () -> new PursonsShieldItem(new Item.Properties()
            .rarity(Rarity.EPIC)
            .durability(1200))
    );

    private MouthItems() {}
}
