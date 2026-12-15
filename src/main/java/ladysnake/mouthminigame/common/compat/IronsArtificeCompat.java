package ladysnake.mouthminigame.common.compat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Optional soft-dependency integration for Iron's Arms 'n Artifice ({@code irons_artifice}).
 * Arms rare mendigo robbers with real Iron's Arms 'n Artifice blackpowder firearms when installed,
 * and falls back cleanly when the mod is absent.
 */
public final class IronsArtificeCompat {
    public static final String MOD_ID = "irons_artifice";
    public static final TagKey<Item> GUNS_TAG =
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MOD_ID, "guns"));

    private static final List<String> PREFERRED_GUN_IDS = List.of(
        "flintlock",
        "blunderbuss",
        "blackpowder_revolver",
        "musket",
        "six_shooter",
        "arquebus",
        "clockwork_rifle"
    );

    private static final Class<?> GUN_ITEM_CLASS;
    private static final Method TRY_FIRE_METHOD;

    static {
        Class<?> gunItem = null;
        Method tryFire = null;
        try {
            ClassLoader loader = IronsArtificeCompat.class.getClassLoader();
            gunItem = Class.forName("io.redspace.irons_artifice.item.GunItem", false, loader);
            Class<?> gunplayManager = Class.forName("io.redspace.irons_artifice.item.GunplayManager", false, loader);
            tryFire = gunplayManager.getMethod("tryFire", LivingEntity.class, Vec3.class);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            gunItem = null;
            tryFire = null;
        }
        GUN_ITEM_CLASS = gunItem;
        TRY_FIRE_METHOD = tryFire;
    }

    private IronsArtificeCompat() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    public static boolean isGun(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(GUNS_TAG)) return true;
        if (GUN_ITEM_CLASS != null && GUN_ITEM_CLASS.isInstance(stack.getItem())) return true;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return MOD_ID.equals(key.getNamespace()) && PREFERRED_GUN_IDS.contains(key.getPath());
    }

    public static ItemStack createRobberWeapon(RandomSource random) {
        if (isLoaded()) {
            List<Item> candidates = new ArrayList<>();
            for (String path : PREFERRED_GUN_IDS) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
                if (BuiltInRegistries.ITEM.containsKey(id)) {
                    Item item = BuiltInRegistries.ITEM.get(id);
                    if (item != Items.AIR) candidates.add(item);
                }
            }
            if (candidates.isEmpty()) {
                BuiltInRegistries.ITEM.getTag(GUNS_TAG).ifPresent(tag ->
                    tag.forEach(holder -> candidates.add(holder.value()))
                );
            }
            if (!candidates.isEmpty()) {
                Item chosen = candidates.get(random.nextInt(candidates.size()));
                ItemStack stack = new ItemStack(chosen);
                stack.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
                return stack;
            }
        }
        ItemStack fallback = new ItemStack(Items.CROSSBOW);
        fallback.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        fallback.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.ARROW)));
        return fallback;
    }

    /**
     * Fires the robber's held firearm via {@code GunplayManager.tryFire} when available, or emits
     * a blackpowder/crossbow shot fallback so robbers remain lethal even without ammo inventories.
     */
    public static boolean fireRobberShot(ServerLevel level, LivingEntity shooter, LivingEntity target) {
        if (shooter == null || target == null || !target.isAlive()) return false;
        Vec3 muzzle = shooter.getEyePosition();
        Vec3 targetCenter = target.getEyePosition().subtract(0.0D, 0.25D, 0.0D);
        Vec3 delta = targetCenter.subtract(muzzle);
        if (delta.lengthSqr() < 1.0E-4D) return false;
        Vec3 aim = delta.normalize();

        ItemStack mainHand = shooter.getMainHandItem();
        if (isLoaded() && TRY_FIRE_METHOD != null && isGun(mainHand)) {
            try {
                Object outcome = TRY_FIRE_METHOD.invoke(null, shooter, aim);
                if (outcome != null && outcome.toString().equalsIgnoreCase("SUCCESS")) {
                    shooter.swing(InteractionHand.MAIN_HAND, true);
                    return true;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                // Fall back to direct blackpowder shot below if GunplayManager rejects mob ammo state.
            }
        }

        // Blackpowder / Crossbow fallback shot
        boolean hasGun = isGun(mainHand);
        shooter.swing(InteractionHand.MAIN_HAND, true);
        if (hasGun) {
            level.playSound(null, shooter.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                SoundSource.HOSTILE, 1.3F, 0.55F + shooter.getRandom().nextFloat() * 0.15F);
            level.playSound(null, shooter.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.HOSTILE, 0.45F, 1.75F);
        } else {
            level.playSound(null, shooter.blockPosition(), SoundEvents.CROSSBOW_SHOOT,
                SoundSource.HOSTILE, 1.1F, 0.95F);
        }

        Vec3 flashPos = muzzle.add(aim.scale(0.65D));
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
            flashPos.x, flashPos.y, flashPos.z, 7, 0.12D, 0.12D, 0.12D, 0.02D);
        if (hasGun) {
            level.sendParticles(ParticleTypes.FLAME,
                flashPos.x, flashPos.y, flashPos.z, 5, 0.08D, 0.08D, 0.08D, 0.04D);
        }

        double distance = Math.min(18.0D, delta.length());
        for (double step = 1.0D; step < distance; step += 1.25D) {
            Vec3 p = muzzle.add(aim.scale(step));
            level.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 1, 0.02D, 0.02D, 0.02D, 0.0D);
        }

        if (shooter.hasLineOfSight(target) && shooter.distanceToSqr(target) <= 18.0D * 18.0D) {
            float damage = hasGun ? 8.5F : 6.5F;
            boolean hit = target.hurt(level.damageSources().mobAttack(shooter), damage);
            if (hit) {
                target.knockback(0.35D, -aim.x, -aim.z);
            }
            return hit;
        }
        return false;
    }
}
