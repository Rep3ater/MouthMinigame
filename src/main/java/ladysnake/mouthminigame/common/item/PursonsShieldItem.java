package ladysnake.mouthminigame.common.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

/** Purson's heavy tower shield, modeled as a custom 3D item rather than a banner shield. */
public final class PursonsShieldItem extends ShieldItem {
    public PursonsShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return 72000;
    }
}
