package ladysnake.mouthminigame.common.item;

import ladysnake.mouthminigame.common.entity.SlidingShotEntity;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class TrumpetItem extends Item {
    /** Ticks to "load" the trumpet, same as a fully drawn bow. */
    private static final int LOAD_TICKS = 20;
    /** 5 minutes. */
    private static final int COOLDOWN_TICKS = 5 * 60 * 20;

    public TrumpetItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return LOAD_TICKS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player player)) return stack;
        // Creative players never get a cooldown.
        if (!player.getAbilities().instabuild) {
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }

        if (level instanceof ServerLevel serverLevel) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), SoundSource.PLAYERS, 1.0F, 1.2F);

            Vec3 look = player.getLookAngle();
            Vec3 eye = player.getEyePosition();
            serverLevel.sendParticles(ParticleTypes.NOTE,
                eye.x + look.x, eye.y + look.y, eye.z + look.z, 1, 0, 0, 0, 0);

            BlockPos target = findAirInFront(level, player);
            if (target != null) {
                // Slide the glass from the player's feet to the target block.
                Vec3 flat = flatLook(player);
                Vec3 start = new Vec3(player.getX() + flat.x * 0.6, target.getY(), player.getZ() + flat.z * 0.6);
                level.addFreshEntity(SlidingShotEntity.create(level, start, target));
                level.playSound(null, start.x, start.y, start.z,
                    MouthSoundEvents.VODKA_SHOT_SLIDE.get(), SoundSource.BLOCKS, 0.8F, 1.6F);
            }
        }
        return stack;
    }

    private static Vec3 flatLook(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1.0E-4) flat = Vec3.directionFromRotation(0, player.getYRot());
        return flat.normalize();
    }

    private static BlockPos findAirInFront(Level level, Player player) {
        Vec3 flat = flatLook(player);
        for (int dist = 1; dist <= 4; dist++) {
            BlockPos base = BlockPos.containing(player.position().add(flat.scale(dist)));
            for (int dy : new int[]{0, 1, -1, 2}) {
                BlockPos pos = base.offset(0, dy, 0);
                if (level.getBlockState(pos).isAir()) return pos;
            }
        }
        return null;
    }
}
