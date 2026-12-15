package ladysnake.mouthminigame.common.item;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;

/** Purson's gilded obsidian blade, carried by the aristocrat demon and usable by players. */
public final class PursonsSwordItem extends SwordItem {
    public PursonsSwordItem(Properties properties) {
        super(Tiers.NETHERITE, properties);
    }
}
