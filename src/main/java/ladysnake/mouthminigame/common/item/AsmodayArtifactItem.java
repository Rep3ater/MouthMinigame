package ladysnake.mouthminigame.common.item;

import ladysnake.mouthminigame.common.asmoday.AsmodayArtifacts;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * A unique part of Asmoday. It uses the normal eating animation but deliberately has no
 * FoodData component: PixelGore's ordinary diet filter therefore does not mistake this
 * supernatural progression item for an ordinary food.
 */
public final class AsmodayArtifactItem extends Item {
    public enum Artifact {
        LAMB_SKIN(1, "Lamb's skin"),
        BULL_EYES(2, "Bull's eyes"),
        ASMODAY_EYES(4, "Asmodeus's cracked horn");

        private final int bit;
        private final String displayName;

        Artifact(int bit, String displayName) {
            this.bit = bit;
            this.displayName = displayName;
        }

        public int bit() {
            return bit;
        }

        public String displayName() {
            return displayName;
        }
    }

    private final Artifact artifact;

    public AsmodayArtifactItem(Artifact artifact, Properties properties) {
        super(properties.stacksTo(1));
        this.artifact = artifact;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!AsmodayArtifacts.canConsume(player, artifact)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                    Component.literal(AsmodayArtifacts.failureReason(player, artifact)), true
                );
            }
            return InteractionResultHolder.fail(stack);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || level.isClientSide()) {
            return stack;
        }

        if (!AsmodayArtifacts.consume(player, artifact)) {
            player.displayClientMessage(
                Component.literal(AsmodayArtifacts.failureReason(player, artifact)), true
            );
            return stack;
        }

        if (!player.isCreative()) {
            stack.shrink(1);
        }
        FoodData food = player.getFoodData();
        food.eat(1, 0.1F);
        return stack;
    }
}
