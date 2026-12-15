package ladysnake.mouthminigame.common.dialogue;

import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.compat.IronsArtificeCompat;
import ladysnake.mouthminigame.common.item.AsmodaysSpearItem;
import ladysnake.mouthminigame.common.item.MouthItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/**
 * Evaluates any item gifted to any dialogue NPC, producing personality-specific relation deltas,
 * reaction dialogue keys, and equip flags for gear such as swords, shields, and armor.
 */
public final class GiftReactions {
    public enum Category {
        WEAPON, SHIELD, ARMOR, FOOD, DRINK, VALUABLE, FLOWER, TRASH, GENERAL
    }

    public record Reaction(int bondDelta, String key, boolean shouldEquip) {}

    private GiftReactions() {}

    public static Category classify(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Category.GENERAL;
        Item item = stack.getItem();

        if (item instanceof ShieldItem) return Category.SHIELD;
        if (item instanceof ArmorItem) return Category.ARMOR;
        if (item instanceof SwordItem || item instanceof AxeItem || item instanceof MaceItem
            || item instanceof TridentItem || item instanceof BowItem || item instanceof CrossbowItem
            || item instanceof AsmodaysSpearItem || IronsArtificeCompat.isGun(stack)) {
            return Category.WEAPON;
        }
        if (item == Items.ROTTEN_FLESH || item == Items.POISONOUS_POTATO || item == Items.SPIDER_EYE
            || item == Items.DIRT || item == Items.COBBLESTONE || item == Items.GRAVEL
            || item == Items.DEAD_BUSH
            || stack.is(MouthBlocks.LITTER_SCATTER_ITEM.get())
            || stack.is(MouthBlocks.TRASH_BAG_PILE_ITEM.get())) {
            return Category.TRASH;
        }
        if (item instanceof PotionItem || item == Items.HONEY_BOTTLE || item == Items.MILK_BUCKET
            || stack.is(MouthBlocks.VODKA_SHOT_ITEM.get()) || stack.is(MouthItems.TRUMPET.get())) {
            return Category.DRINK;
        }
        if (stack.has(DataComponents.FOOD)) return Category.FOOD;
        if (item == Items.DIAMOND || item == Items.DIAMOND_BLOCK || item == Items.EMERALD
            || item == Items.EMERALD_BLOCK || item == Items.GOLD_INGOT || item == Items.GOLD_BLOCK
            || item == Items.NETHERITE_INGOT || item == Items.IRON_INGOT || item == Items.AMETHYST_SHARD) {
            return Category.VALUABLE;
        }
        if (stack.is(ItemTags.FLOWERS)) return Category.FLOWER;
        return Category.GENERAL;
    }

    public static Reaction evaluate(DialogueProfile profile, ItemStack stack) {
        Category category = classify(stack);
        boolean equip = category == Category.WEAPON || category == Category.SHIELD || category == Category.ARMOR;
        if (profile == null) return new Reaction(1, "gift.court.general", equip);

        return switch (profile) {
            case BEGGAR -> switch (category) {
                case FOOD -> new Reaction(12, "gift.beggar.food", false);
                case VALUABLE -> new Reaction(10, "gift.beggar.valuable", false);
                case WEAPON, SHIELD, ARMOR -> new Reaction(8, "gift.beggar.gear", true);
                case DRINK -> new Reaction(6, "gift.beggar.drink", false);
                case TRASH -> new Reaction(2, "gift.beggar.trash", false);
                case FLOWER, GENERAL -> new Reaction(4, "gift.beggar.general", false);
            };
            case PURSON -> switch (category) {
                case VALUABLE -> new Reaction(10, "gift.purson.valuable", false);
                case WEAPON, SHIELD, ARMOR -> new Reaction(5, "gift.purson.gear", true);
                case FOOD, DRINK -> new Reaction(1, "gift.purson.food", false);
                case TRASH -> new Reaction(-3, "gift.purson.trash", false);
                case FLOWER, GENERAL -> new Reaction(2, "gift.purson.general", false);
            };
            case ASMODAY -> switch (category) {
                case VALUABLE -> new Reaction(8, "gift.asmoday.valuable", false);
                case WEAPON, SHIELD, ARMOR -> new Reaction(7, "gift.asmoday.gear", true);
                case TRASH -> new Reaction(-3, "gift.asmoday.trash", false);
                default -> new Reaction(2, "gift.asmoday.general", false);
            };
            case BELETH -> switch (category) {
                case DRINK, FOOD -> new Reaction(10, "gift.beleth.drink", false);
                case VALUABLE, FLOWER -> new Reaction(6, "gift.beleth.valuable", false);
                case WEAPON, SHIELD, ARMOR -> new Reaction(5, "gift.beleth.gear", true);
                case TRASH -> new Reaction(1, "gift.beleth.trash", false);
                case GENERAL -> new Reaction(3, "gift.beleth.general", false);
            };
            case MAID -> switch (category) {
                case FLOWER, FOOD, DRINK -> new Reaction(8, "gift.maid.kind", false);
                case VALUABLE -> new Reaction(7, "gift.maid.valuable", false);
                case WEAPON, SHIELD, ARMOR -> new Reaction(5, "gift.maid.gear", true);
                case TRASH -> new Reaction(-2, "gift.maid.trash", false);
                case GENERAL -> new Reaction(3, "gift.maid.general", false);
            };
            case KNIGHT -> switch (category) {
                case WEAPON, SHIELD, ARMOR -> new Reaction(10, "gift.knight.gear", true);
                case FOOD, DRINK -> new Reaction(6, "gift.knight.food", false);
                case VALUABLE -> new Reaction(5, "gift.knight.valuable", false);
                case TRASH -> new Reaction(-2, "gift.knight.trash", false);
                case FLOWER, GENERAL -> new Reaction(2, "gift.knight.general", false);
            };
            case BAAL, CITIZEN, COURT_DEMON -> switch (category) {
                case VALUABLE -> new Reaction(8, "gift.court.valuable", false);
                case FOOD, DRINK -> new Reaction(6, "gift.court.food", false);
                case WEAPON, SHIELD, ARMOR -> new Reaction(5, "gift.court.gear", true);
                case TRASH -> new Reaction(-1, "gift.court.trash", false);
                case FLOWER, GENERAL -> new Reaction(3, "gift.court.general", false);
            };
        };
    }
}
