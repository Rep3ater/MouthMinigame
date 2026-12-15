package ladysnake.mouthminigame.common.castle;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile;
import ladysnake.mouthminigame.common.dialogue.ProceduralDialogue;
import ladysnake.mouthminigame.common.dialogue.PartnerHousehold;
import ladysnake.mouthminigame.common.dialogue.DialogueProfile.Tone;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.BeggarEntity;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.entity.PursonEntity;
import ladysnake.mouthminigame.common.item.AsmodayArtifactItem;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class DialogueNpc extends PathfinderMob {
    private static final EntityDataAccessor<Integer> GESTURE =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GESTURE_START =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SKIN =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PREGNANCY_PROGRESS =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> RESTORED_SKIN =
        SynchedEntityData.defineId(DialogueNpc.class, EntityDataSerializers.COMPOUND_TAG);
    private static final String NEXT_OFFER = "kingsrequiem_next_toast";
    private static final String DRUNK_UNTIL = "kingsrequiem_drunk_until";
    private static final long SHOT_DURATION = 1800;
    private int gestureTicks;
    private int nextDrink = 600;
    private static final String HOME_X = "kingsrequiem_home_x";
    private static final String HOME_Y = "kingsrequiem_home_y";
    private static final String HOME_Z = "kingsrequiem_home_z";
    private static final String HOME_YAW = "kingsrequiem_home_yaw";
    private static final int GUARD_RADIUS = 12;
    private static final int CHATTER_RANGE = 8;
    private static final String NEXT_CHATTER = "kingsrequiem_next_staff_chatter";
    private int nextChatterTick;
    private int lastChatterTopic = -1;
    private String duty = "";

    protected boolean hasThroneDuty() {
        return duty.equals("throne");
    }
    private ItemStack workItem = ItemStack.EMPTY;
    private ItemStack previousItem = ItemStack.EMPTY;
    private int nextCastleScan;
    private boolean castlePursuit;
    private int shieldRestUntil;
    private int shieldLowerAt;
    private long partnerGestureUntil;
    private FamilyPregnancy pregnancy;
    private Gender genderOverride = Gender.AUTO;
    private long skinRequest;
    private GameProfile restoredSkinProfile;
    private final List<ItemStack> stolenItems = new ArrayList<>();
    private final SimpleContainer npcInventory = new SimpleContainer(30);
    private UUID mugTargetUuid;
    private UUID mugOwnerPursonUuid;
    private int mugCooldown;
    private int mugResistHits;
    private boolean muggingActive;
    private boolean mugInterrupted;

    enum Gender { AUTO, FEMALE, MALE }
    public enum Gesture {
        IDLE, NOD, POINT, TRUMPET, DRINK, SWEEP, LAUNDRY, GUARD, STRIKE, SERVE, TREMBLE, SPEAR_WALK, SPEAR_STAB, DRAG, SLEEP, INVENTORY, TEND, KISS, HANDSHAKE, HEARTFELT, SALUTE, DRILL, DUET, EXCHANGE, HOLD_HANDS, SLOW_DANCE, SHARE_SNACK, WATCH_SKY,
        ARROGANT_SIT, BEGGAR_SIT_BEG, BEGGAR_SIT_PLEAD, BEGGAR_SIT_SHIVER, BEGGAR_SIT_COUGH, BEGGAR_SIT_SIGN,
        BEGGAR_SLEEP, BEGGAR_SLEEP_CURLED, BEGGAR_SLEEP_KNEES, ROBBER_AIM, GUARD_SPIT, MUG_GRAB
    }
    public static final int SERVE_TICKS = 64;

    public DialogueNpc(EntityType<? extends DialogueNpc> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND, 0);
        setDropChance(EquipmentSlot.OFFHAND, 0);
        goalSelector.addGoal(6, new NpcDailyLife(this));
        if (!(this instanceof PursonEntity)) {
            goalSelector.addGoal(0, new MeleeAttackGoal(this, 1.12D, false) {
                @Override public boolean canUse() {
                    return getTarget() != null && getTarget() == retaliationTarget && super.canUse();
                }

                @Override public boolean canContinueToUse() {
                    return getTarget() != null && getTarget() == retaliationTarget && super.canContinueToUse();
                }
            });
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GESTURE, Gesture.IDLE.ordinal());
        builder.define(GESTURE_START, 0);
        builder.define(SKIN, "");
        builder.define(PREGNANCY_PROGRESS, 0);
        builder.define(RESTORED_SKIN, new CompoundTag());
    }

    public Gesture gesture() {
        return Gesture.values()[entityData.get(GESTURE)];
    }

    public int gestureAge() {
        return Math.max(0, (int) level().getGameTime() - entityData.get(GESTURE_START));
    }

    /** Sets a custom texture for this NPC. The texture path is synchronized to tracking clients. */
    public void setSkin(ResourceLocation texture) {
        clearRestoredSkin();
        entityData.set(SKIN, texture.toString());
    }

    /** Returns the custom texture, or null when this NPC should use its renderer default. */
    public ResourceLocation getCustomSkin() {
        String value = entityData.get(SKIN);
        return value.isEmpty() ? null : ResourceLocation.tryParse(value);
    }

    public void clearSkin() {
        clearRestoredSkin();
        entityData.set(SKIN, "");
    }

    private void clearRestoredSkin() {
        skinRequest++;
        entityData.set(RESTORED_SKIN, new CompoundTag());
    }

    long beginSkinRequest() {
        return ++skinRequest;
    }

    boolean isCurrentSkinRequest(long request) {
        return isAlive() && skinRequest == request;
    }

    void setRestoredSkin(String source, Property texture) {
        CompoundTag skin = new CompoundTag();
        skin.putString("Source", source);
        skin.putString("Value", texture.value());
        if (texture.hasSignature()) skin.putString("Signature", texture.signature());
        entityData.set(RESTORED_SKIN, skin);
    }

    String restoredSkinSource() {
        return entityData.get(RESTORED_SKIN).getString("Source");
    }

    public GameProfile getRestoredSkinProfile() {
        if (restoredSkinProfile == null) {
            CompoundTag skin = entityData.get(RESTORED_SKIN);
            String value = skin.getString("Value");
            if (value.isEmpty()) return null;
            String signature = skin.contains("Signature", Tag.TAG_STRING) ? skin.getString("Signature") : null;
            restoredSkinProfile = new GameProfile(getUUID(), "KingsRequiemNPC");
            restoredSkinProfile.getProperties().put("textures", new Property("textures", value, signature));
        }
        return restoredSkinProfile;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (RESTORED_SKIN.equals(key)) restoredSkinProfile = null;
    }

    Gender genderOverride() {
        return genderOverride;
    }

    void setGenderOverride(Gender gender) {
        genderOverride = gender;
    }

    protected void setFemaleVariant(boolean female) {
        setGenderOverride(female ? Gender.FEMALE : Gender.MALE);
    }

    boolean isFemale() {
        if (genderOverride != Gender.AUTO) return genderOverride == Gender.FEMALE;
        if (!isMaid()) return false;
        ResourceLocation skin = getCustomSkin();
        if (skin == null) return true;
        String path = skin.getPath();
        if (!MouthMinigameMod.MOD_ID.equals(skin.getNamespace()) || !path.startsWith("textures/entity/")) return false;
        return switch (path.substring(path.lastIndexOf('/') + 1)) {
            case "maid.png", "maid_bethany_fem.png", "maid_female_purson.png", "maid_female_baal.png", "baal_maid.png" -> true;
            default -> false;
        };
    }

    public boolean canStartPregnancy() {
        return pregnancy == null && !(this instanceof FamilyChild) && !(this instanceof AsmodayEntity)
            && !isBaby() && isFemale();
    }

    ResourceLocation familySkin() {
        ResourceLocation skin = getCustomSkin();
        if (skin == null) {
            if (getType() == MouthEntities.BAAL_CITIZEN.get()) {
                return MouthMinigameMod.id("textures/entity/fresh_moves/baal_citizen.png");
            }
            if (isKnight()) return MouthMinigameMod.id("textures/entity/fresh_moves/guarda_asmoday.png");
            return MouthMinigameMod.id("textures/entity/fresh_moves/maid.png");
        }
        if (isMaid() && MouthMinigameMod.MOD_ID.equals(skin.getNamespace())
            && skin.getPath().endsWith("/maid_female_baal.png")) {
            return MouthMinigameMod.id("textures/entity/fresh_moves/baal_maid.png");
        }
        return skin;
    }

    public boolean startPregnancy(ServerPlayer coParent) {
        if (!(level() instanceof ServerLevel) || !canStartPregnancy()) return false;
        pregnancy = FamilyPregnancy.begin(coParent.getUUID(), System.currentTimeMillis());
        return true;
    }

    FamilyPregnancy activePregnancy() {
        return pregnancy;
    }

    void setPregnancyAge(long elapsedMillis) {
        long now = System.currentTimeMillis();
        pregnancy = pregnancy.atAge(now, elapsedMillis);
        entityData.set(PREGNANCY_PROGRESS, pregnancy.progress(now));
    }

    void clearPregnancy() {
        pregnancy = null;
        entityData.set(PREGNANCY_PROGRESS, 0);
    }

    boolean finishPregnancy(ServerLevel server) {
        if (getTarget() != null || !deliverChild(server)) return false;
        notifyCoParent(server, "birth_notice");
        clearPregnancy();
        return true;
    }

    public float getPregnancyProgress() {
        return entityData.get(PREGNANCY_PROGRESS) / (float) FamilyPregnancy.FULL_PROGRESS;
    }

    public boolean sharesPregnancyWith(ServerPlayer player) {
        return pregnancy != null && pregnancy.coParent().equals(player.getUUID());
    }

    public Component pregnancyUpdate(ServerPlayer player) {
        String key = DialogueProfile.KEY + "family.";
        if (!sharesPregnancyWith(player)) return Component.translatable(key + "unavailable");
        long left = pregnancy.remaining(System.currentTimeMillis());
        if (pregnancy.laborTicks() >= 0 || left == 0) return Component.translatable(key + "in_labor");
        if (left > TimeUnit.DAYS.toMillis(1)) {
            return Component.translatable(key + "days_left", Math.ceilDiv(left, TimeUnit.DAYS.toMillis(1)));
        }
        if (left <= TimeUnit.HOURS.toMillis(1)) return Component.translatable(key + "hour_left");
        return Component.translatable(key + "hours_left", Math.ceilDiv(left, TimeUnit.HOURS.toMillis(1)));
    }

    @Override
    public void tick() {
        super.tick();
        if (pregnancy != null && isAlive() && level() instanceof ServerLevel server) tickPregnancy(server);
    }

    private void tickPregnancy(ServerLevel server) {
        if (pregnancy.laborTicks() < 0) {
            if (tickCount != 1 && tickCount % 20 != 0) return;
            long now = System.currentTimeMillis();
            entityData.set(PREGNANCY_PROGRESS, pregnancy.progress(now));
            if (pregnancy.remaining(now) > 0) return;
            notifyCoParent(server, "labor_notice");
        }
        if (pregnancy.laborTicks() < FamilyPregnancy.LABOR_TICKS) {
            pregnancy = pregnancy.advanceLabor();
        } else if (tickCount % 20 == 0) {
            finishPregnancy(server);
        }
    }

    private boolean deliverChild(ServerLevel server) {
        if (server.getEntity(pregnancy.child()) instanceof FamilyChild) return true;
        FamilyChild child = MouthEntities.FAMILY_CHILD.get().create(server);
        if (child == null) return false;
        child.setUUID(pregnancy.child());
        child.setParents(this, pregnancy.coParent());
        for (BlockPos pos : BlockPos.withinManhattan(blockPosition(), 2, 1, 2)) {
            if (!server.hasChunkAt(pos)
                || !server.getBlockState(pos.below()).isFaceSturdy(server, pos.below(), Direction.UP)
                || !server.getFluidState(pos).isEmpty()) continue;
            child.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, getYRot(), 0);
            if (!server.noCollision(child)) continue;
            if (!server.addFreshEntity(child)) return false;
            server.sendParticles(ParticleTypes.HEART, child.getX(), child.getEyeY() + 0.3, child.getZ(),
                6, 0.3, 0.2, 0.3, 0.01);
            return true;
        }
        return false;
    }

    private void notifyCoParent(ServerLevel server, String event) {
        ServerPlayer player = server.getServer().getPlayerList().getPlayer(pregnancy.coParent());
        if (player != null) {
            player.sendSystemMessage(Component.translatable(DialogueProfile.KEY + "family." + event, getDisplayName()));
        }
    }

    protected final class LaborRestGoal extends Goal {
        public LaborRestGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return pregnancy != null && pregnancy.laborTicks() >= 0 && getTarget() == null && onGround();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        String skin = entityData.get(SKIN);
        if (!skin.isEmpty()) tag.putString("NpcSkin", skin);
        CompoundTag restored = entityData.get(RESTORED_SKIN);
        if (!restored.isEmpty()) tag.put("NpcRestoredSkin", restored.copy());
        if (!duty.isEmpty()) tag.putString("NpcDuty", duty);
        if (genderOverride != Gender.AUTO) tag.putBoolean("NpcFemale", genderOverride == Gender.FEMALE);
        if (pregnancy != null) tag.put("NpcPregnancy", pregnancy.save());
        if (!stolenItems.isEmpty()) {
            ListTag loot = new ListTag();
            for (ItemStack stack : stolenItems) {
                if (!stack.isEmpty()) loot.add(stack.save(registryAccess()));
            }
            if (!loot.isEmpty()) tag.put("StolenItems", loot);
        }
        ListTag invTag = new ListTag();
        for (int i = 0; i < npcInventory.getContainerSize(); i++) {
            ItemStack stack = npcInventory.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag slotTag = (CompoundTag) stack.save(registryAccess());
                slotTag.putByte("Slot", (byte) i);
                invTag.add(slotTag);
            }
        }
        if (!invTag.isEmpty()) tag.put("NpcInventory", invTag);
        if (!workItem.isEmpty() && getMainHandItem() == workItem) {
            ListTag hands = tag.getList("HandItems", Tag.TAG_COMPOUND);
            if (!hands.isEmpty()) hands.set(0, previousItem.saveOptional(registryAccess()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        skinRequest++;
        entityData.set(SKIN, tag.getString("NpcSkin"));
        entityData.set(RESTORED_SKIN, tag.getCompound("NpcRestoredSkin").copy());
        genderOverride = !tag.contains("NpcFemale", Tag.TAG_BYTE) ? Gender.AUTO
            : tag.getBoolean("NpcFemale") ? Gender.FEMALE : Gender.MALE;
        pregnancy = FamilyPregnancy.load(tag.getCompound("NpcPregnancy"));
        entityData.set(PREGNANCY_PROGRESS, pregnancy == null ? 0 : pregnancy.progress(System.currentTimeMillis()));
        duty = tag.getString("NpcDuty");
        stolenItems.clear();
        if (tag.contains("StolenItems", Tag.TAG_LIST)) {
            ListTag loot = tag.getList("StolenItems", Tag.TAG_COMPOUND);
            for (int i = 0; i < loot.size(); i++) {
                ItemStack.parse(registryAccess(), loot.getCompound(i)).ifPresent(stolenItems::add);
            }
            syncStolenHands();
        }
        npcInventory.clearContent();
        if (tag.contains("NpcInventory", Tag.TAG_LIST)) {
            ListTag invTag = tag.getList("NpcInventory", Tag.TAG_COMPOUND);
            for (int i = 0; i < invTag.size(); i++) {
                CompoundTag slotTag = invTag.getCompound(i);
                int slot = slotTag.getByte("Slot") & 255;
                if (slot < npcInventory.getContainerSize()) {
                    ItemStack.parse(registryAccess(), slotTag).ifPresent(stack -> npcInventory.setItem(slot, stack));
                }
            }
        }
        if (duty.equals("throne") && !(this instanceof AsmodayEntity) && !(this instanceof PursonEntity)) {
            setNoAi(true);
            setPose(Pose.SITTING);
        }
    }

    public boolean isVeryDrunk() {
        return getPersistentData().getLong(DRUNK_UNTIL) - level().getGameTime() >= SHOT_DURATION * 2;
    }

    public boolean offerShots(ServerPlayer player) {
        long time = level().getGameTime();
        if (getType() != MouthEntities.BELETH.get()
            || time < getPersistentData().getLong(NEXT_OFFER)) return false;
        getPersistentData().putLong(NEXT_OFFER, time + 20 * 60 * 5);
        var gift = new ItemStack(MouthBlocks.VODKA_SHOT_ITEM.get(), 2);
        if (!player.getInventory().add(gift)) player.drop(gift, false);
        startGesture(Gesture.TRUMPET, 24);
        return true;
    }

    public void playPartnerGesture(Player player, Gesture gesture, int ticks) {
        getNavigation().stop();
        lookAt(Anchor.EYES, player.getEyePosition());
        if (getPose() != Pose.SITTING) setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        startGesture(gesture, ticks);
        partnerGestureUntil = level().getGameTime() + ticks;
    }

    public boolean hasPartnerGesture() {
        return level().getGameTime() < partnerGestureUntil;
    }

    public void react(Tone tone) {
        if (hasPartnerGesture() || gesture() == Gesture.TRUMPET || gesture() == Gesture.DRINK || getTarget() != null) return;
        startGesture(tone == Tone.HOSTILE ? Gesture.POINT : Gesture.NOD, 18);
    }

    public void startGesture(Gesture gesture, int ticks) {
        entityData.set(GESTURE_START, (int) level().getGameTime());
        entityData.set(GESTURE, gesture.ordinal());
        gestureTicks = ticks;
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide() && isMaid()) {
            double desiredSpeed = (muggingActive || !stolenItems.isEmpty()) ? 0.26D : 0.10D;
            var movement = getAttribute(Attributes.MOVEMENT_SPEED);
            if (movement != null && Math.abs(movement.getBaseValue() - desiredSpeed) > 1.0E-6D) {
                movement.setBaseValue(desiredSpeed);
            }
        }
        if (!level().isClientSide() && mugCooldown > 0) mugCooldown--;
        super.aiStep();
        if (!(level() instanceof ServerLevel server)) return;
        rememberHome();
        if (isCastleCombatant()) tickCombatEquipment();
        if (isKnight()) {
            if (tickCount >= nextCastleScan) {
                nextCastleScan = tickCount + 5;
                Player intruder = CastleSecurity.findVisibleIntruder(this, 18.0D);
                if (intruder != null && intruder != getTarget() && shouldIntercept(intruder)) {
                    CastleSecurity.alertNearbyGuards(this, intruder);
                }
            }
            if (getTarget() != null && !shouldIntercept(getTarget())) {
                setTarget(null);
                castlePursuit = false;
                restrictTo(homePosition(), GUARD_RADIUS);
            } else if (getTarget() == null && castlePursuit) {
                castlePursuit = false;
                restrictTo(homePosition(), GUARD_RADIUS);
            }
            boolean holdingPost = !DialogueNetworking.isSpeaking(this) && !getNavigation().isInProgress()
                && isAtPost();
            boolean guarding = getTarget() != null || holdingPost;
            if (gesture() == Gesture.IDLE && guarding) startGesture(Gesture.GUARD, 0);
            if (gesture() == Gesture.GUARD && !guarding) startGesture(Gesture.IDLE, 0);
        }
        if (getType() == MouthEntities.BELETH.get()) {
            if (getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MouthItems.TRUMPET.get()));
            if (--nextDrink <= 0 && gesture() == Gesture.IDLE
                && server.hasNearbyAlivePlayer(getX(), getY(), getZ(), 12)) {
                nextDrink = 800 + getRandom().nextInt(800);
                startGesture(Gesture.TRUMPET, 24);
            }
        }
        if (isMaid() || isKnight()) tickCastleChatter(server);
        if (gestureTicks <= 0) {
            if (getOffhandItem().is(MouthItems.VODKA_SHOT_IN_HAND.get())) {
                setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
            return;
        }
        if (--gestureTicks != 0) return;
        switch (gesture()) {
            case TRUMPET -> {
                server.playSound(null, blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(),
                    SoundSource.NEUTRAL, 0.65F, 1.26F);
                server.sendParticles(ParticleTypes.NOTE, getX(), getEyeY() + 0.2, getZ(), 3, 0.3, 0.16, 0.3, 0);
                setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(MouthItems.VODKA_SHOT_IN_HAND.get()));
                startGesture(Gesture.DRINK, 24);
            }
            case DRINK -> {
                long now = server.getGameTime();
                long remaining = Math.max(0, getPersistentData().getLong(DRUNK_UNTIL) - now);
                getPersistentData().putLong(DRUNK_UNTIL, now + Math.min(SHOT_DURATION * 4, remaining + SHOT_DURATION));
                server.playSound(null, blockPosition(), MouthSoundEvents.VODKA_SHOT_GULP.get(),
                    SoundSource.NEUTRAL, 0.7F, 1.15F);
                setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                startGesture(Gesture.IDLE, 0);
            }
            default -> startGesture(Gesture.IDLE, 0);
        }
    }

    private void tickCastleChatter(ServerLevel server) {
        if (nextChatterTick == 0) nextChatterTick = tickCount + 100 + random.nextInt(300);
        if (tickCount < nextChatterTick) return;
        nextChatterTick = tickCount + 900 + random.nextInt(601);

        if (!canChatter()) return;

        long now = server.getGameTime();
        var listeners = server.getPlayers(player -> canBeHeardBy(player) && player.isAlive() && !player.isSpectator()
            && player.getPersistentData().getLong(NEXT_CHATTER) <= now
            && !DialogueNetworking.isInDialogue(player)
            && !CastleSecurity.isHidden(player));
        if (listeners.isEmpty()) return;

        var partner = server.getNearestEntity(DialogueNpc.class,
            TargetingConditions.forNonCombat().range(CHATTER_RANGE)
                .selector(entity -> entity instanceof DialogueNpc npc && npc != this
                    && (isMaid() ? npc.isKnight() : npc.isMaid()) && npc.canChatter()
                    && listeners.stream().anyMatch(npc::canBeHeardBy)),
            this, getX(), getY(), getZ(), getBoundingBox().inflate(CHATTER_RANGE));
        lastChatterTopic = ProceduralDialogue.nextAmbientTopic(random, lastChatterTopic);
        Component remark = chatterMessage(ProceduralDialogue.ambient(DialogueProfile.of(this), lastChatterTopic, random));
        Component opening = null;
        Component answer = null;
        if (partner != null) {
            partner.nextChatterTick = partner.tickCount + 900 + random.nextInt(601);
            partner.lastChatterTopic = lastChatterTopic;
            opening = chatterMessage(ProceduralDialogue.staffExchange(lastChatterTopic, isMaid(), true, random));
            answer = partner.chatterMessage(ProceduralDialogue.staffExchange(lastChatterTopic, isMaid(), false, random));
        }
        for (ServerPlayer listener : listeners) {
            listener.getPersistentData().putLong(NEXT_CHATTER, now + 20 * 30);
            if (partner != null && partner.canBeHeardBy(listener)) {
                listener.sendSystemMessage(opening);
                listener.sendSystemMessage(answer);
            } else {
                listener.sendSystemMessage(remark);
            }
        }
    }

    private boolean canBeHeardBy(ServerPlayer listener) {
        return distanceToSqr(listener) <= CHATTER_RANGE * CHATTER_RANGE && hasLineOfSight(listener);
    }

    boolean canChatter() {
        Gesture current = gesture();
        return isAlive() && !isNoAi() && getTarget() == null && !isSleeping() && !hasPartnerGesture()
            && current != Gesture.SLEEP && current != Gesture.TREMBLE && current != Gesture.DRAG
            && !DialogueNetworking.isSpeaking(this);
    }

    private Component chatterMessage(Component line) {
        return Component.translatable(DialogueProfile.KEY + "chatter.message", getDisplayName(), line);
    }

    private void rememberHome() {
        if (!isMaid() && !isKnight()) return;
        if (getPersistentData().contains(HOME_X, Tag.TAG_INT) && hasRestriction()) return;
        BlockPos home = homePosition();
        getPersistentData().putInt(HOME_X, home.getX());
        getPersistentData().putInt(HOME_Y, home.getY());
        getPersistentData().putInt(HOME_Z, home.getZ());
        if (!getPersistentData().contains(HOME_YAW)) getPersistentData().putFloat(HOME_YAW, getYRot());
        restrictTo(home, isKnight() ? (castlePursuit ? 96 : GUARD_RADIUS) : 10);
    }

    protected boolean isMaid() {
        return getType() == MouthEntities.MAID.get();
    }

    protected boolean isKnight() {
        return getType() == MouthEntities.KNIGHT.get();
    }

    public boolean isPursonMaid() {
        if (!isMaid()) return false;
        ResourceLocation skin = getCustomSkin();
        if (skin != null && skin.getPath().contains("purson")) return true;
        return CastleSecurity.findNearbyPurson(this, 48.0D) != null;
    }

    protected void stashStolenItem(ItemStack stolen) {
        if (!stolen.isEmpty()) stolenItems.add(stolen);
    }

    public boolean hasStolenItems() {
        return !stolenItems.isEmpty();
    }

    public boolean isMugging() {
        return muggingActive;
    }

    public void assignMugTarget(ServerPlayer player, PursonEntity purson) {
        if (!isMaid() || !isAlive() || player == null || !player.isAlive()
            || mugCooldown > 0 || !stolenItems.isEmpty()) {
            return;
        }
        if (mugTargetUuid == null) {
            mugTargetUuid = player.getUUID();
            mugOwnerPursonUuid = purson != null ? purson.getUUID() : null;
        }
    }

    public void releaseMugTarget(ServerPlayer player) {
        if (player == null) return;
        if (player.getUUID().equals(mugTargetUuid)) {
            mugTargetUuid = null;
            mugOwnerPursonUuid = null;
            muggingActive = false;
        }
        if (isMaid() && !stolenItems.isEmpty() && level() instanceof ServerLevel) {
            PursonEntity purson = CastleSecurity.findNearbyPurson(this, 48.0D);
            if (purson != null && CastleSecurity.isClearedWithPurson(player, purson)) {
                for (ItemStack stack : stolenItems) {
                    if (!stack.isEmpty()) spawnAtLocation(stack);
                }
                stolenItems.clear();
                syncStolenHands();
            }
        }
    }

    private void syncStolenHands() {
        if (stolenItems.isEmpty()) {
            if (workItem.isEmpty()) {
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }
            return;
        }
        setItemSlot(EquipmentSlot.MAINHAND, stolenItems.get(0).copy());
        setItemSlot(EquipmentSlot.OFFHAND, stolenItems.size() > 1 ? stolenItems.get(1).copy() : ItemStack.EMPTY);
    }

    private LivingEntity retaliationTarget;
    private int nextInjuryResponse;

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !level().isClientSide() && isAlive()
            && source.getEntity() instanceof LivingEntity attacker && attacker != this && canAttack(attacker)
            && (!(this instanceof AsmodayEntity king) || king.canRetaliate())) {
            reactToInjury(attacker);
        }
        if (result && !level().isClientSide() && isMaid() && source.getEntity() instanceof Player attacker) {
            if (muggingActive) mugInterrupted = true;
            if (!stolenItems.isEmpty()) {
                mugResistHits++;
                if (mugResistHits >= 2 || getHealth() <= getMaxHealth() * 0.5F) {
                    mugResistHits = 0;
                    ItemStack recovered = stolenItems.remove(stolenItems.size() - 1);
                    if (!recovered.isEmpty()) spawnAtLocation(recovered);
                    syncStolenHands();
                    if (attacker instanceof ServerPlayer sp) {
                        sp.displayClientMessage(
                            Component.translatable("dialogue.kingsrequiem.purson.maid_mug_recovered"), true);
                    }
                }
            }
        }
        return result;
    }

    boolean isDefendingSelf() {
        return retaliationTarget != null && retaliationTarget.isAlive() && retaliationTarget == getTarget();
    }

    private void reactToInjury(LivingEntity attacker) {
        int rankGap = PixelGoreCompat.socialTier(attacker) - PixelGoreCompat.socialTier(this);
        if (rankGap <= 0 || getTarget() != null || getHealth() < getMaxHealth() * 0.35F && rankGap == 1) {
            retaliationTarget = attacker;
            setTarget(attacker);
            return;
        }
        // A one-rank gap can make a defender back down. Larger gaps favor deference.
        if (rankGap == 1 && random.nextBoolean()) {
            retaliationTarget = attacker;
            setTarget(attacker);
            return;
        }
        if (tickCount >= nextInjuryResponse) {
            nextInjuryResponse = tickCount + 80;
            startGesture(Gesture.TREMBLE, 34);
            if (attacker instanceof ServerPlayer player) {
                player.sendSystemMessage(chatterMessage(Component.translatable(
                    DialogueProfile.KEY + (rankGap >= 3 ? "daily.apology" : "daily.back_down"))));
            }
            var escape = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(this, 6, 3, attacker.position());
            if (escape != null) getNavigation().moveTo(escape.x, escape.y, escape.z, 1.15D);
        }
    }

    public SimpleContainer npcInventory() {
        return npcInventory;
    }

    public void receiveGift(ItemStack stack, boolean shouldEquip) {
        if (stack == null || stack.isEmpty()) return;
        ItemStack gift = stack.copy();
        if (shouldEquip) {
            EquipmentSlot slot;
            if (gift.getItem() instanceof ArmorItem armor) {
                slot = armor.getEquipmentSlot();
            } else if (gift.getItem() instanceof ShieldItem) {
                slot = EquipmentSlot.OFFHAND;
            } else {
                slot = EquipmentSlot.MAINHAND;
            }
            ItemStack previous = getItemBySlot(slot);
            setItemSlot(slot, gift);
            setDropChance(slot, 0.0F);
            if (!previous.isEmpty()) {
                addToNpcInventory(previous);
            }
            return;
        }
        addToNpcInventory(gift);
    }

    private void addToNpcInventory(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack remainder = npcInventory.addItem(stack);
        if (!remainder.isEmpty() && !level().isClientSide()) {
            spawnAtLocation(remainder);
        }
    }

    public void openAdminInventory(ServerPlayer admin) {
        if (admin == null) return;
        final EquipmentSlot[] equipSlots = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        };
        Container view = new Container() {
            @Override
            public int getContainerSize() {
                return 36;
            }

            @Override
            public boolean isEmpty() {
                if (!npcInventory.isEmpty()) return false;
                for (EquipmentSlot slot : equipSlots) {
                    if (!getItemBySlot(slot).isEmpty()) return false;
                }
                return true;
            }

            @Override
            public ItemStack getItem(int index) {
                if (index < 27) return npcInventory.getItem(index);
                if (index < 33) return getItemBySlot(equipSlots[index - 27]);
                return npcInventory.getItem(index - 6);
            }

            @Override
            public ItemStack removeItem(int index, int count) {
                if (index < 27) return npcInventory.removeItem(index, count);
                if (index < 33) {
                    EquipmentSlot slot = equipSlots[index - 27];
                    ItemStack current = getItemBySlot(slot);
                    if (current.isEmpty()) return ItemStack.EMPTY;
                    ItemStack split = current.split(count);
                    setItemSlot(slot, current);
                    return split;
                }
                return npcInventory.removeItem(index - 6, count);
            }

            @Override
            public ItemStack removeItemNoUpdate(int index) {
                if (index < 27) return npcInventory.removeItemNoUpdate(index);
                if (index < 33) {
                    EquipmentSlot slot = equipSlots[index - 27];
                    ItemStack current = getItemBySlot(slot);
                    setItemSlot(slot, ItemStack.EMPTY);
                    return current;
                }
                return npcInventory.removeItemNoUpdate(index - 6);
            }

            @Override
            public void setItem(int index, ItemStack stack) {
                if (index < 27) {
                    npcInventory.setItem(index, stack);
                } else if (index < 33) {
                    EquipmentSlot slot = equipSlots[index - 27];
                    setItemSlot(slot, stack);
                    setDropChance(slot, 0.0F);
                } else {
                    npcInventory.setItem(index - 6, stack);
                }
            }

            @Override
            public void setChanged() {
                npcInventory.setChanged();
            }

            @Override
            public boolean stillValid(Player player) {
                return isAlive() && player.distanceToSqr(DialogueNpc.this) <= 64.0D;
            }

            @Override
            public void clearContent() {
                npcInventory.clearContent();
                for (EquipmentSlot slot : equipSlots) setItemSlot(slot, ItemStack.EMPTY);
            }
        };
        admin.openMenu(new SimpleMenuProvider(
            (id, playerInv, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, playerInv, view, 4),
            Component.translatable("container.kingsrequiem.npc_inventory", getDisplayName())
        ));
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel server, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(server, source, recentlyHit);
        if (!stolenItems.isEmpty()) {
            for (ItemStack stack : stolenItems) {
                if (!stack.isEmpty()) spawnAtLocation(stack);
            }
            stolenItems.clear();
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        for (int i = 0; i < npcInventory.getContainerSize(); i++) {
            ItemStack stack = npcInventory.removeItemNoUpdate(i);
            if (!stack.isEmpty()) spawnAtLocation(stack);
        }
    }

    private boolean isCastleCombatant() {
        return isKnight() || this instanceof AsmodayEntity || getType() == MouthEntities.BAAL.get()
            || getType() == MouthEntities.BELETH.get();
    }

    private boolean canDefendCastle() {
        return isCastleCombatant() && !isNoAi()
            && (!(this instanceof AsmodayEntity king)
                || !king.isSpared() && !king.isSleeping() && !king.isThroneSeated() && !king.isWeakened());
    }

    public void respondToInjury(ServerPlayer attacker) {
        if (!canDefendCastle() || !canAttack(attacker)) return;
        if (isKnight()) receiveCastleAlarm(attacker);
        else setTarget(attacker);
    }

    private void tickCombatEquipment() {
        LivingEntity target = getTarget();
        if (isKnight()) {
            ItemStack weapon = getMainHandItem();
            if (weapon.isEmpty() || weapon.is(Items.IRON_SWORD) || weapon.is(Items.IRON_AXE)) {
                var preferred = target != null && target.isBlocking() ? Items.IRON_AXE : Items.IRON_SWORD;
                if (!weapon.is(preferred)) equipIssuedGear(EquipmentSlot.MAINHAND, preferred);
            }
            equipIfEmpty(EquipmentSlot.HEAD, Items.IRON_HELMET);
            equipIfEmpty(EquipmentSlot.CHEST, Items.CHAINMAIL_CHESTPLATE);
        } else if (getType() == MouthEntities.BAAL.get()) {
            equipIfEmpty(EquipmentSlot.MAINHAND, MouthItems.BAALS_MACE.get());
        }

        boolean threatened = canDefendCastle() && target != null && target.isAlive()
            && distanceToSqr(target) <= 16.0D && getSensing().hasLineOfSight(target);
        if (isUsingItem() && getUseItem().getItem() instanceof ShieldItem) {
            if (!threatened || tickCount >= shieldLowerAt) {
                stopUsingItem();
                shieldRestUntil = tickCount + 28;
            }
        } else if (threatened && !isUsingItem() && tickCount >= shieldRestUntil
            && (gesture() == Gesture.IDLE || gesture() == Gesture.GUARD)) {
            equipIfEmpty(EquipmentSlot.OFFHAND, Items.SHIELD);
            if (getOffhandItem().getItem() instanceof ShieldItem) {
                startUsingItem(InteractionHand.OFF_HAND);
                shieldLowerAt = tickCount + 12;
            }
        }
    }

    private void equipIfEmpty(EquipmentSlot slot, Item item) {
        if (getItemBySlot(slot).isEmpty()) equipIssuedGear(slot, item);
    }

    private void equipIssuedGear(EquipmentSlot slot, Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        setItemSlot(slot, stack);
        setDropChance(slot, 0.0F);
    }

    private boolean shouldIntercept(LivingEntity enemy) {
        if (!enemy.isAlive()) return false;
        if (enemy instanceof Player player) {
            if (!player.isCreative() && !player.isSpectator() && DialogueNetworking.hasRecentInjury(this, player)
                && homePosition().closerToCenterThan(player.position(), 96.0D)) return true;
            return isKnight() && CastleSecurity.isSecurityConcern(this, player)
                && (CastleSecurity.isNearAsmoday(player, 12.0D)
                    || homePosition().closerToCenterThan(player.position(), 96.0D));
        }
        return !(enemy instanceof Creeper)
            && homePosition().closerToCenterThan(enemy.position(), GUARD_RADIUS);
    }

    /** Called by a maid or a fellow guard after a confirmed night-time sighting. */
    void receiveCastleAlarm(Player intruder) {
        if (!isKnight() || !shouldIntercept(intruder)) return;
        castlePursuit = true;
        restrictTo(homePosition(), 96);
        setTarget(intruder);
        if (gesture() == Gesture.IDLE) startGesture(Gesture.GUARD, 0);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
            || isUsingItem() && getUseItem().getItem() instanceof ShieldItem) return false;
        if (isKnight() && getMainHandItem().is(Items.IRON_AXE)
            && target instanceof Player player && player.isBlocking()
            && player.getViewVector(1.0F).dot(position().subtract(player.position())) > 0) {
            swing(InteractionHand.MAIN_HAND);
            startGesture(Gesture.STRIKE, 10);
            player.disableShield();
            return false;
        }
        if (isKnight()) startGesture(Gesture.STRIKE, 10);
        else if (this instanceof AsmodayEntity) startGesture(Gesture.SPEAR_STAB, 24);
        return super.doHurtTarget(target);
    }

    public static AttributeSupplier.Builder createCombatAttributes() {
        return createMobAttributes().add(Attributes.ATTACK_DAMAGE);
    }

    BlockPos homePosition() {
        var data = getPersistentData();
        return data.contains(HOME_X)
            ? new BlockPos(data.getInt(HOME_X), data.getInt(HOME_Y), data.getInt(HOME_Z))
            : blockPosition();
    }

    private boolean isAtPost() {
        return distanceToSqr(Vec3.atBottomCenterOf(homePosition())) <= 1.0D;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new PursonUprising.RecruitGoal(this));
        if (isKnight()) goalSelector.addGoal(0, new PursonUprising.EscortGoal(this));
        goalSelector.addGoal(3, new LaborRestGoal());

        // Any castle NPC who actually sees a drawn weapon joins the defence.
        targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(
            this, Player.class, 10, true, true,
            entity -> entity instanceof Player player
                && CastleSecurity.canSeeArmedIntruder(this, player, 32.0D)
        ));
        if (!isKnight()) {
            goalSelector.addGoal(1, new MeleeAttackGoal(
                this, this instanceof AsmodayEntity ? 1.25D : 1.05D, false
            ));
        }

        goalSelector.addGoal(4, new PartnerHousehold.TaskGoal(this));

        if (isKnight()) {
            targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, true, this::shouldIntercept));
            goalSelector.addGoal(1, new GuardExecuteRobberGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, false) {
                @Override
                public void tick() {
                    super.tick();
                    LivingEntity target = getTarget();
                    if (target instanceof Player player && CastleSecurity.isNight(level())
                        && distanceToSqr(player) <= 9.0D) {
                        // Keep the guard's existing heading at point-blank range. The attack
                        // still runs, but the head does not visibly snap toward the intruder.
                        Vec3 facing = getViewVector(1.0F);
                        Vec3 lookAhead = getEyePosition().add(facing.scale(4.0D));
                        getLookControl().setLookAt(
                            lookAhead.x, lookAhead.y, lookAhead.z, 30.0F, 30.0F
                        );
                    }
                }
            });
            goalSelector.addGoal(5, new ReturnHomeGoal(this, false));
        } else if (isMaid()) {
            goalSelector.addGoal(1, new MaidMugGoal(this));
            goalSelector.addGoal(2, new MaidAlarmGoal(this));
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Monster.class, 6, 1.0D, 1.0D));
            goalSelector.addGoal(4, new MaidCorpseCleanupGoal(this));
            goalSelector.addGoal(5, new ReturnHomeGoal(this, true));
            goalSelector.addGoal(6, new MaidBrushGoal(this));
            goalSelector.addGoal(7, new RandomStrollGoal(this, 1.0D, 100) {
                @Override public boolean canUse() {
                    return level().isDay() && !duty.equals("bar") && !hasStolenItems() && !isMugging()
                        && !DialogueNetworking.isSpeaking(DialogueNpc.this) && super.canUse();
                }
                @Override public boolean canContinueToUse() {
                    return level().isDay() && !hasStolenItems() && !isMugging()
                        && !DialogueNetworking.isSpeaking(DialogueNpc.this) && super.canContinueToUse();
                }
            });
        }

        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8) {
            private boolean closeNightPlayer() {
                return CastleSecurity.isNight(level())
                    && !level().getEntitiesOfClass(
                        Player.class, getBoundingBox().inflate(3.0D),
                        player -> player.isAlive() && !player.isSpectator()
                    ).isEmpty();
            }

            @Override
            public boolean canUse() {
                return !closeNightPlayer() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !closeNightPlayer() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /**
     * A maid does not fight intruders. She walks at her ordinary 0.10 movement speed to the
     * nearest guard post, then raises the castle alarm. The guards handle pursuit and combat.
     */
    private static final class MaidAlarmGoal extends Goal {
        private final DialogueNpc maid;
        private final int scanInterval = 10;
        private int nextScan;
        private int nextAlarm;
        private int ticks;
        private Player intruder;
        private DialogueNpc guard;
        private boolean alerted;

        private MaidAlarmGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!maid.isMaid()
                || maid.hasStolenItems() || maid.isMugging()
                || DialogueNetworking.isSpeaking(maid) || maid.tickCount < nextScan
                || maid.tickCount < nextAlarm) {
                return false;
            }
            nextScan = maid.tickCount + scanInterval;
            intruder = CastleSecurity.findVisibleIntruder(maid, 14.0D);
            if (intruder == null || !(maid.level() instanceof ServerLevel server)) return false;

            guard = server.getEntitiesOfClass(
                DialogueNpc.class, maid.getBoundingBox().inflate(40.0D),
                candidate -> candidate.isAlive() && candidate.getType() == MouthEntities.KNIGHT.get()
            ).stream().min(java.util.Comparator.comparingDouble(maid::distanceToSqr)).orElse(null);
            if (guard == null) return false;
            ticks = 0;
            alerted = false;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !alerted && intruder != null && intruder.isAlive()
                && CastleSecurity.isSecurityConcern(maid, intruder)
                && guard != null && guard.isAlive() && maid.isAlive()
                && ticks < 240;
        }

        @Override
        public void start() {
            maid.setTarget(null);
            nextAlarm = maid.tickCount + 200;
            maid.restrictTo(maid.homePosition(), 48);
            maid.getNavigation().moveTo(guard, 1.0D);
            maid.startGesture(Gesture.POINT, 12);
        }

        @Override
        public void tick() {
            ticks++;
            if (intruder == null || guard == null) return;
            maid.getLookControl().setLookAt(guard, 30.0F, 30.0F);
            if (maid.distanceToSqr(guard) <= 4.0D) {
                CastleSecurity.alertNearbyGuards(maid, intruder);
                alerted = true;
                maid.getNavigation().stop();
                return;
            }
            if (maid.getNavigation().isDone() || ticks % 20 == 0) {
                maid.getNavigation().moveTo(guard, 1.0D);
            }
        }

        @Override
        public void stop() {
            maid.getNavigation().stop();
            maid.restrictTo(maid.homePosition(), 10);
            if (maid.gesture() == Gesture.POINT) maid.startGesture(Gesture.IDLE, 0);
            intruder = null;
            guard = null;
            alerted = false;
            ticks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    private static final class ReturnHomeGoal extends Goal {
        private final DialogueNpc npc;
        private final boolean onlyAtNight;

        private ReturnHomeGoal(DialogueNpc npc, boolean onlyAtNight) {
            this.npc = npc;
            this.onlyAtNight = onlyAtNight;
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean shouldReturn() {
            if (!npc.getPersistentData().contains(HOME_X)) return false;
            if (npc.hasStolenItems() || npc.isMugging()) return false;
            if (DialogueNetworking.isSpeaking(npc)) return false;
            if (onlyAtNight && npc.level().isDay() && !npc.duty.equals("bar")) return false;
            if (!onlyAtNight && npc.getTarget() != null && npc.getTarget().isAlive()) return false;
            return !npc.isAtPost();
        }

        @Override
        public boolean canUse() {
            return shouldReturn();
        }

        @Override
        public boolean canContinueToUse() {
            return shouldReturn() && !npc.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos home = npc.homePosition();
            npc.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 1.0D);
        }

        @Override
        public void tick() {
            if (npc.getNavigation().isDone()) {
                BlockPos home = npc.homePosition();
                npc.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 1.0D);
            }
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
            if (!onlyAtNight && !shouldReturn() && npc.getTarget() == null && !DialogueNetworking.isSpeaking(npc)) {
                npc.setYRot(npc.getPersistentData().getFloat(HOME_YAW));
                npc.setYBodyRot(npc.getYRot());
                npc.setYHeadRot(npc.getYRot());
            }
        }
    }

    /**
     * Maid-only cleanup for the throne scene. PixelGore remains optional: when installed, the
     * maid moves the real ragdoll corpse behind nearby cover and removes it once the viewer
     * cannot see it anymore.
     */
    /**
     * Finds any nearby PixelGore remains, walks over, then dissolves the body with a slow
     * brush-and-acid visual. Cleanup pulses also remove ground stains and active blood on nearby
     * players, mobs and NPCs.
     */
    private static final class MaidCorpseCleanupGoal extends Goal {
        private static final int DISSOLVE_TICKS = 64;
        private static final DustParticleOptions ACID_DUST =
            new DustParticleOptions(new Vector3f(0.42F, 0.92F, 0.16F), 1.0F);

        private final DialogueNpc maid;
        private Entity remains;
        private int nextScan;
        private int ticks;
        private int dissolveTicks;
        private boolean dissolving;
        private Vec3 dissolveCenter;
        private double dissolveRadius;

        private MaidCorpseCleanupGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!maid.isMaid() || !(maid.level() instanceof ServerLevel server)
                || maid.hasStolenItems() || maid.isMugging()
                || DialogueNetworking.isSpeaking(maid)
                || !maid.level().isDay()
                || maid.duty.equals("bar")
                || maid.tickCount < nextScan
                || !PixelGoreCompat.isAvailable()) {
                return false;
            }

            // Re-scan a modest area regularly instead of tying cleanup to a single scripted corpse.
            AABB search = maid.getBoundingBox().inflate(32.0D, 12.0D, 32.0D);
            Entity closest = null;
            double closestDistance = Double.MAX_VALUE;
            for (Entity candidate : server.getEntitiesOfClass(
                Entity.class, search, PixelGoreCompat::isCleanableRemains
            )) {
                double distance = maid.distanceToSqr(candidate);
                if (distance < closestDistance) {
                    closest = candidate;
                    closestDistance = distance;
                }
            }

            nextScan = maid.tickCount + 20;
            if (closest == null) return false;

            remains = closest;
            maid.rememberHome();
            maid.restrictTo(maid.homePosition(), 48);
            ticks = 0;
            dissolveTicks = 0;
            dissolving = false;
            dissolveCenter = null;
            dissolveRadius = 0.0D;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return remains != null
                && PixelGoreCompat.isCleanableRemains(remains)
                && !DialogueNetworking.isSpeaking(maid)
                && maid.level().isDay()
                && maid.isAlive();
        }

        @Override
        public void start() {
            maid.setTarget(null);
            if (remains != null) {
                maid.getLookControl().setLookAt(remains, 30.0F, 30.0F);
                maid.getNavigation().moveTo(remains.getX(), remains.getY(), remains.getZ(), 1.0D);
            }
        }

        private void beginDissolving() {
            if (dissolving) return;
            dissolving = true;
            dissolveTicks = 0;
            maid.getNavigation().stop();
            dissolveCenter = remains.getBoundingBox().getCenter();
            var bodyBounds = remains.getBoundingBox();
            dissolveRadius = Math.max(0.85D, Math.max(
                bodyBounds.getXsize(), Math.max(bodyBounds.getYsize(), bodyBounds.getZsize())
            ) * 1.25D);
            PixelGoreCompat.stopRemainsBleeding(remains);
            PixelGoreCompat.dropLoot(remains);

            maid.previousItem = maid.getMainHandItem().copy();
            maid.workItem = new ItemStack(Items.BRUSH);
            maid.setItemSlot(EquipmentSlot.MAINHAND, maid.workItem);
            maid.setPose(Pose.STANDING);
            maid.startGesture(Gesture.SWEEP, DISSOLVE_TICKS);
        }

        @Override
        public void tick() {
            if (remains == null || !PixelGoreCompat.isCleanableRemains(remains)) {
                stop();
                return;
            }
            ticks++;
            if (!dissolving && ticks > 600) {
                // Do not let an unreachable ragdoll keep the maid's movement goal locked forever.
                remains = null;
                nextScan = maid.tickCount + 60;
                maid.getNavigation().stop();
                return;
            }

            Vec3 center = remains.getBoundingBox().getCenter();
            maid.getLookControl().setLookAt(center.x, center.y, center.z, 30.0F, 30.0F);

            if (!dissolving) {
                if (maid.distanceToSqr(center) > 3.5D) {
                    if (maid.getNavigation().isDone() || ticks % 20 == 0) {
                        maid.getNavigation().moveTo(remains.getX(), remains.getY(), remains.getZ(), 1.0D);
                    }
                    return;
                }
                beginDissolving();
                return;
            }

            dissolveTicks++;
            double dissolveProgress = Math.min(1.0D, dissolveTicks / (double) DISSOLVE_TICKS);
            PixelGoreCompat.dissolveRemains(
                remains, dissolveCenter, Math.max(0.1D, dissolveRadius * dissolveProgress)
            );
            if (remains.isRemoved()) {
                remains = null;
                maid.getNavigation().stop();
                nextScan = maid.tickCount + 20;
                return;
            }

            if (dissolveTicks % 8 == 1) {
                double radius = Math.max(3.5D, Math.min(6.0D, remains.getBbWidth() + 2.5D));
                MaidCleanupNetworking.cleanAround(maid, center, radius);
            }

            if (maid.level() instanceof ServerLevel server) {
                var bounds = remains.getBoundingBox();
                if (dissolveTicks % 4 == 0) {
                    server.sendParticles(ACID_DUST,
                        center.x, center.y, center.z,
                        7, bounds.getXsize() * 0.45D, bounds.getYsize() * 0.35D,
                        bounds.getZsize() * 0.45D, 0.015D);
                    server.sendParticles(ParticleTypes.BUBBLE,
                        center.x, bounds.minY + 0.15D, center.z,
                        3, bounds.getXsize() * 0.35D, 0.08D,
                        bounds.getZsize() * 0.35D, 0.025D);
                }

                if (dissolveTicks >= DISSOLVE_TICKS) {
                    server.sendParticles(ParticleTypes.POOF,
                        center.x, center.y, center.z,
                        18, bounds.getXsize() * 0.45D, bounds.getYsize() * 0.35D,
                        bounds.getZsize() * 0.45D, 0.025D);
                    server.sendParticles(ACID_DUST,
                        center.x, center.y, center.z,
                        28, bounds.getXsize() * 0.55D, bounds.getYsize() * 0.45D,
                        bounds.getZsize() * 0.55D, 0.04D);
                    PixelGoreCompat.discardRemains(remains);
                    remains = null;
                    maid.getNavigation().stop();
                    nextScan = maid.tickCount + 20;
                }
            }
        }

        @Override
        public void stop() {
            maid.getNavigation().stop();
            maid.setPose(Pose.STANDING);
            if (maid.isMaid()) maid.restrictTo(maid.homePosition(), 10);

            if (maid.workItem != ItemStack.EMPTY) {
                if (maid.getMainHandItem() == maid.workItem) {
                    maid.setItemSlot(EquipmentSlot.MAINHAND, maid.previousItem);
                }
                maid.workItem = ItemStack.EMPTY;
                maid.previousItem = ItemStack.EMPTY;
            }
            if (maid.gesture() == Gesture.SWEEP) maid.startGesture(Gesture.IDLE, 0);

            remains = null;
            dissolving = false;
            dissolveTicks = 0;
            dissolveCenter = null;
            dissolveRadius = 0.0D;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    private static final class MaidBrushGoal extends Goal {
        private final DialogueNpc maid;
        private BlockPos brushedBlock;
        private int remaining;
        private int particleCooldown;
        private int nextWork;
        private Gesture task;
        private boolean alternate;

        private MaidBrushGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (maid.tickCount < nextWork || !canWork()) return false;
            task = maid.duty.equals("bar") ? Gesture.SERVE : alternate ? Gesture.INVENTORY : switch (maid.duty) {
                case "laundry" -> Gesture.LAUNDRY;
                case "garden" -> Gesture.TEND;
                case "archive" -> Gesture.INVENTORY;
                default -> Gesture.SWEEP;
            };
            BlockPos feet = maid.blockPosition();
            brushedBlock = task == Gesture.SWEEP ? feet.below() : null;
            if (task == Gesture.SWEEP) {
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos candidate = feet.relative(direction);
                    var state = maid.level().getBlockState(candidate);
                    if (!state.isAir() && state.getFluidState().isEmpty()) {
                        brushedBlock = candidate;
                        break;
                    }
                }
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return remaining > 0 && canWork();
        }

        private boolean canWork() {
            if (maid.hasStolenItems() || maid.isMugging()
                || maid.hasPartnerGesture() || DialogueNetworking.isSpeaking(maid)) return false;
            if (!maid.duty.equals("bar")) return maid.level().isDay() || maid.isAtPost();
            return maid.isAtPost()
                && maid.level().hasNearbyAlivePlayer(maid.getX(), maid.getY(), maid.getZ(), 8);
        }

        @Override
        public void start() {
            maid.previousItem = maid.getMainHandItem().copy();
            boolean bartender = maid.duty.equals("bar");
            maid.workItem = new ItemStack(switch (task) {
                case SERVE, TEND -> Items.GLASS_BOTTLE;
                case LAUNDRY -> Items.WHITE_CARPET;
                case INVENTORY -> Items.WRITABLE_BOOK;
                default -> Items.BRUSH;
            });
            maid.getNavigation().stop();
            maid.setItemSlot(EquipmentSlot.MAINHAND, maid.workItem);
            if (bartender) {
                float yaw = maid.getPersistentData().getFloat(HOME_YAW);
                maid.setYRot(yaw);
                maid.setYHeadRot(yaw);
                maid.setYBodyRot(yaw);
                remaining = SERVE_TICKS;
                maid.startGesture(Gesture.SERVE, 0);
                return;
            }
            remaining = task == Gesture.LAUNDRY ? 92 : 60;
            particleCooldown = 0;
            maid.setPose(Pose.STANDING);
            maid.startGesture(task, 0);
        }

        @Override
        public void tick() {
            remaining--;
            if (task == Gesture.SWEEP && maid.level() instanceof ServerLevel && maid.tickCount % 16 == 0) {
                MaidCleanupNetworking.cleanAround(maid, maid.position(), 3.5D);
            }
            if (--particleCooldown > 0) return;
            particleCooldown = 8;
            if (maid.level() instanceof ServerLevel server && brushedBlock != null) {
                var state = server.getBlockState(brushedBlock);
                if (!state.isAir()) {
                    maid.getLookControl().setLookAt(
                        brushedBlock.getX() + 0.5D, brushedBlock.getY() + 0.5D, brushedBlock.getZ() + 0.5D);
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        brushedBlock.getX() + 0.5D, brushedBlock.getY() + 0.55D, brushedBlock.getZ() + 0.5D,
                        5, 0.22D, 0.18D, 0.22D, 0.04D);
                }
            }
        }

        @Override
        public void stop() {
            if (maid.getMainHandItem() == maid.workItem) maid.setItemSlot(EquipmentSlot.MAINHAND, maid.previousItem);
            maid.workItem = ItemStack.EMPTY;
            maid.previousItem = ItemStack.EMPTY;
            maid.setPose(Pose.STANDING);
            if (maid.gestureTicks == 0) {
                switch (maid.gesture()) {
                    case SWEEP, LAUNDRY, SERVE, INVENTORY, TEND -> maid.startGesture(Gesture.IDLE, 0);
                    default -> { }
                }
            }
            alternate = !alternate;
            nextWork = maid.tickCount + 22 + maid.getRandom().nextInt(30);
            brushedBlock = null;
            remaining = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /**
     * Purson's maids mug un-cleared visitors who get close to Purson, visibly carry the stolen
     * items in their hands, and flee. Players can resist during the grab or strike/kill the maid
     * to recover their belongings.
     */
    private static final class MaidMugGoal extends Goal {
        private static final int GRAB_TICKS = 18;
        private final DialogueNpc maid;
        private ServerPlayer targetPlayer;
        private int grabTicks;
        private int chaseTicks;
        private int nextScan;

        private MaidMugGoal(DialogueNpc maid) {
            this.maid = maid;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!maid.isMaid() || !(maid.level() instanceof ServerLevel server)
                || DialogueNetworking.isSpeaking(maid)) {
                return false;
            }
            if (maid.hasStolenItems()) {
                targetPlayer = server.getPlayers(p -> p.isAlive() && !p.isSpectator()
                    && maid.distanceToSqr(p) <= 20.0D * 20.0D)
                    .stream().min(java.util.Comparator.comparingDouble(maid::distanceToSqr)).orElse(null);
                return targetPlayer != null;
            }
            if (maid.mugCooldown > 0) return false;

            if (maid.mugTargetUuid != null) {
                if (server.getServer().getPlayerList().getPlayer(maid.mugTargetUuid) instanceof ServerPlayer assigned
                    && isValidMugVictim(server, assigned)) {
                    targetPlayer = assigned;
                    return true;
                }
                maid.mugTargetUuid = null;
                maid.mugOwnerPursonUuid = null;
            }
            if (maid.tickCount < nextScan || !maid.isPursonMaid()) return false;
            nextScan = maid.tickCount + 12;

            PursonEntity purson = CastleSecurity.findNearbyPurson(maid, 48.0D);
            if (purson == null) return false;

            targetPlayer = server.getPlayers(p -> isValidMugVictim(server, p)
                    && purson.distanceToSqr(p) <= 14.0D * 14.0D
                    && maid.distanceToSqr(p) <= 32.0D * 32.0D)
                .stream()
                .min(java.util.Comparator.comparingDouble(maid::distanceToSqr))
                .orElse(null);
            if (targetPlayer != null) {
                maid.mugTargetUuid = targetPlayer.getUUID();
                maid.mugOwnerPursonUuid = purson.getUUID();
                return true;
            }
            return false;
        }

        private boolean isValidMugVictim(ServerLevel server, ServerPlayer player) {
            if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                || CastleSecurity.isHidden(player) || player.serverLevel() != server) {
                return false;
            }
            PursonEntity purson = maid.mugOwnerPursonUuid != null
                && server.getEntity(maid.mugOwnerPursonUuid) instanceof PursonEntity found
                ? found : CastleSecurity.findNearbyPurson(maid, 48.0D);
            if (purson == null) return false;
            if (DialogueNetworking.isSpeakingTo(purson, player)) return false;
            return !CastleSecurity.isClearedWithPurson(player, purson);
        }

        @Override
        public boolean canContinueToUse() {
            if (!maid.isAlive() || !(maid.level() instanceof ServerLevel server)
                || DialogueNetworking.isSpeaking(maid)) {
                return false;
            }
            if (maid.hasStolenItems()) {
                return targetPlayer != null && targetPlayer.isAlive() && !targetPlayer.isSpectator()
                    && maid.distanceToSqr(targetPlayer) <= 24.0D * 24.0D
                    && !isPlayerCleared(server, targetPlayer);
            }
            return maid.mugCooldown <= 0 && targetPlayer != null && isValidMugVictim(server, targetPlayer)
                && chaseTicks < 360;
        }

        private boolean isPlayerCleared(ServerLevel server, ServerPlayer player) {
            PursonEntity purson = CastleSecurity.findNearbyPurson(maid, 48.0D);
            return purson != null && CastleSecurity.isClearedWithPurson(player, purson);
        }

        @Override
        public void start() {
            maid.muggingActive = true;
            maid.mugInterrupted = false;
            maid.workItem = ItemStack.EMPTY;
            maid.previousItem = ItemStack.EMPTY;
            maid.rememberHome();
            maid.restrictTo(maid.homePosition(), 48);
            grabTicks = 0;
            chaseTicks = 0;
        }

        @Override
        public void tick() {
            if (targetPlayer == null) return;
            if (maid.hasStolenItems()) {
                if (maid.getNavigation().isDone() || maid.tickCount % 12 == 0) {
                    Vec3 away = DefaultRandomPos.getPosAway(maid, 16, 6, targetPlayer.position());
                    if (away != null) {
                        maid.getNavigation().moveTo(away.x, away.y, away.z, 1.2D);
                    }
                }
                return;
            }

            chaseTicks++;
            double distSqr = maid.distanceToSqr(targetPlayer);
            maid.getLookControl().setLookAt(targetPlayer, 35.0F, 35.0F);

            if (grabTicks == 0) {
                if (distSqr > 2.4D * 2.4D) {
                    if (maid.getNavigation().isDone() || chaseTicks % 10 == 0) {
                        maid.getNavigation().moveTo(targetPlayer, 1.2D);
                    }
                    return;
                }
                grabTicks = 1;
                maid.getNavigation().stop();
                maid.startGesture(Gesture.MUG_GRAB, GRAB_TICKS);
                targetPlayer.displayClientMessage(
                    Component.translatable("dialogue.kingsrequiem.purson.maid_mug_attempt"), true);
                maid.level().playSound(null, maid.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                    SoundSource.NEUTRAL, 0.9F, 1.1F);
                return;
            }

            if (maid.mugInterrupted || distSqr > 3.5D * 3.5D) {
                maid.mugInterrupted = false;
                maid.mugCooldown = 80;
                Vec3 push = maid.position().subtract(targetPlayer.position()).multiply(1, 0, 1);
                if (push.lengthSqr() > 1.0E-4D) {
                    push = push.normalize().scale(0.45D);
                    maid.setDeltaMovement(push.x, 0.15D, push.z);
                }
                targetPlayer.displayClientMessage(
                    Component.translatable("dialogue.kingsrequiem.purson.maid_mug_resisted"), true);
                grabTicks = 0;
                return;
            }

            grabTicks++;
            if (grabTicks >= GRAB_TICKS) {
                ItemStack stolen = stealOneStack(targetPlayer);
                if (!stolen.isEmpty()) {
                    maid.stolenItems.add(stolen);
                    maid.syncStolenHands();
                    maid.level().playSound(null, maid.blockPosition(), SoundEvents.ITEM_PICKUP,
                        SoundSource.NEUTRAL, 0.9F, 0.85F);
                    targetPlayer.displayClientMessage(
                        Component.translatable("dialogue.kingsrequiem.purson.maid_mug_stole", stolen.getHoverName()),
                        false);
                } else {
                    maid.mugCooldown = 120;
                }
                grabTicks = 0;
            }
        }

        private static ItemStack stealOneStack(ServerPlayer player) {
            var inv = player.getInventory();
            for (int i = 0; i < inv.items.size(); i++) {
                int slot = (inv.selected + i) % inv.items.size();
                ItemStack stack = inv.items.get(slot);
                if (stack.isEmpty() || stack.getItem() instanceof AsmodayArtifactItem) continue;
                int take = stack.getMaxStackSize() == 1 ? 1 : Math.min(4, stack.getCount());
                ItemStack stolen = stack.split(take);
                player.inventoryMenu.broadcastChanges();
                return stolen;
            }
            return ItemStack.EMPTY;
        }

        @Override
        public void stop() {
            maid.muggingActive = false;
            maid.mugInterrupted = false;
            maid.mugTargetUuid = null;
            maid.mugOwnerPursonUuid = null;
            maid.getNavigation().stop();
            maid.restrictTo(maid.homePosition(), 10);
            if (maid.gesture() == Gesture.MUG_GRAB) maid.startGesture(Gesture.IDLE, 0);
            targetPlayer = null;
            grabTicks = 0;
            chaseTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /**
     * Guards ruthlessly hunt down armed mendigo robbers, pierce them through, and spit on their
     * corpses to enforce Purson's class hierarchy.
     */
    private static final class GuardExecuteRobberGoal extends Goal {
        private static final DustParticleOptions BLOOD_SPRAY =
            new DustParticleOptions(new Vector3f(0.65F, 0.04F, 0.04F), 1.3F);

        private final DialogueNpc guard;
        private BeggarEntity robber;
        private Vec3 deathPos;
        private int spitTicks;
        private int chaseTicks;
        private int nextScan;
        private boolean executed;

        private GuardExecuteRobberGoal(DialogueNpc guard) {
            this.guard = guard;
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!guard.isKnight() || !(guard.level() instanceof ServerLevel server)
                || guard.tickCount < nextScan) {
                return false;
            }
            nextScan = guard.tickCount + 8;
            robber = server.getEntitiesOfClass(
                    BeggarEntity.class,
                    guard.getBoundingBox().inflate(18.0D),
                    candidate -> candidate.isAlive() && candidate.isRobber()
                ).stream()
                .min(java.util.Comparator.comparingDouble(guard::distanceToSqr))
                .orElse(null);
            return robber != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (!guard.isAlive()) return false;
            if (executed) return spitTicks < 30;
            return robber != null && robber.isAlive() && robber.isRobber() && chaseTicks < 240;
        }

        @Override
        public void start() {
            executed = false;
            spitTicks = 0;
            chaseTicks = 0;
            deathPos = null;
            guard.setTarget(null);
            guard.restrictTo(guard.homePosition(), 48);
            if (robber != null) {
                guard.getNavigation().moveTo(robber, 1.3D);
            }
        }

        @Override
        public void tick() {
            if (!(guard.level() instanceof ServerLevel server)) return;

            if (!executed) {
                if (robber == null || !robber.isAlive()) return;
                chaseTicks++;
                guard.getLookControl().setLookAt(robber, 45.0F, 45.0F);
                double distSqr = guard.distanceToSqr(robber);
                if (distSqr <= 6.76D && guard.hasLineOfSight(robber)) {
                    executeRobber(server);
                    return;
                }
                if (guard.getNavigation().isDone() || chaseTicks % 8 == 0) {
                    guard.getNavigation().moveTo(robber, 1.3D);
                }
                return;
            }

            spitTicks++;
            guard.getNavigation().stop();
            if (deathPos != null) {
                guard.getLookControl().setLookAt(deathPos.x, deathPos.y + 0.2D, deathPos.z, 45.0F, 45.0F);
            }
            if (spitTicks == 8 && deathPos != null) {
                guard.startGesture(Gesture.GUARD_SPIT, 22);
                server.playSound(null, guard.blockPosition(), SoundEvents.LLAMA_SPIT,
                    SoundSource.NEUTRAL, 1.0F, 0.85F);
                Vec3 eye = guard.getEyePosition();
                Vec3 dir = deathPos.subtract(eye).normalize();
                for (int i = 1; i <= 5; i++) {
                    Vec3 p = eye.add(dir.scale(i * 0.35D));
                    server.sendParticles(ParticleTypes.SPIT, p.x, p.y, p.z, 2, 0.04D, 0.04D, 0.04D, 0.02D);
                }
                Component line = Component.translatable(
                    "dialogue.kingsrequiem.chatter.message",
                    guard.getDisplayName(),
                    Component.translatable("dialogue.kingsrequiem.guard.execute_robber." + guard.random.nextInt(3)));
                for (ServerPlayer viewer : server.getPlayers(p -> p.distanceToSqr(guard) <= 16.0D * 16.0D)) {
                    viewer.sendSystemMessage(line);
                }
            }
        }

        private void executeRobber(ServerLevel server) {
            executed = true;
            deathPos = robber.position();
            guard.getNavigation().stop();
            robber.abortRobberyByGuard();

            Vec3 delta = deathPos.subtract(guard.position());
            float yaw = (float) (net.minecraft.util.Mth.atan2(delta.z, delta.x) * (180.0D / Math.PI)) - 90.0F;
            guard.setYRot(yaw);
            guard.setYBodyRot(yaw);
            guard.setYHeadRot(yaw);

            guard.swing(InteractionHand.MAIN_HAND, true);
            guard.startGesture(Gesture.SPEAR_STAB, 20);
            PixelGoreCompat.stabThroughPixels(robber, guard);

            server.sendParticles(ParticleTypes.CRIT, robber.getX(), robber.getEyeY(), robber.getZ(),
                18, 0.25D, 0.25D, 0.25D, 0.12D);
            server.sendParticles(BLOOD_SPRAY, robber.getX(), robber.getY(0.6D), robber.getZ(),
                24, 0.28D, 0.35D, 0.28D, 0.06D);
            server.playSound(null, robber.blockPosition(), SoundEvents.TRIDENT_HIT,
                SoundSource.HOSTILE, 1.1F, 0.72F);
            server.playSound(null, robber.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                SoundSource.HOSTILE, 1.0F, 0.85F);
            server.playSound(null, robber.blockPosition(), SoundEvents.SKELETON_HURT,
                SoundSource.HOSTILE, 1.0F, 0.75F);

            robber.hurt(server.damageSources().mobAttack(guard), robber.getMaxHealth() + 40.0F);
        }

        @Override
        public void stop() {
            guard.getNavigation().stop();
            guard.restrictTo(guard.homePosition(), GUARD_RADIUS);
            robber = null;
            deathPos = null;
            executed = false;
            spitTicks = 0;
            chaseTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            if (serverPlayer.isShiftKeyDown() && serverPlayer.isCreative() && serverPlayer.hasPermissions(2)
                && serverPlayer.getMainHandItem().isEmpty()
                && !(this instanceof AsmodayEntity) && !(this instanceof BaalCitizen)) {
                openAdminInventory(serverPlayer);
                return InteractionResult.sidedSuccess(false);
            }
            if (serverPlayer.isShiftKeyDown()
                && serverPlayer.getMainHandItem().is(ladysnake.mouthminigame.common.block.MouthBlocks.DESTRUA_PURSON.item().get())
                && PursonUprising.offer(serverPlayer, this, DialogueNetworking.friendship(serverPlayer, this))) {
                return InteractionResult.sidedSuccess(false);
            }
            if (DialogueNetworking.canTalk(player, this)) {
                if (isMaid() || isKnight()) getNavigation().stop();
                lookAt(Anchor.EYES, player.getEyePosition());
                setYBodyRot(getYRot());
                setYHeadRot(getYRot());
                DialogueNetworking.open(serverPlayer, this);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }
}
