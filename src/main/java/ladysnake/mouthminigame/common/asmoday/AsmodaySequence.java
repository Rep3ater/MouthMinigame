package ladysnake.mouthminigame.common.asmoday;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import ladysnake.mouthminigame.common.castle.CastleReign;
import ladysnake.mouthminigame.common.castle.CastleSecurity;
import ladysnake.mouthminigame.common.chase.MouthArena;
import ladysnake.mouthminigame.common.chase.MouthChaseMinigame;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import ladysnake.mouthminigame.common.entity.pvp.PaperEntity;
import ladysnake.mouthminigame.common.identity.UnknownIdentityEffects;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cinematic /asmodeus sequence: arena, chapter 1 ox fight, darkness, chapter 2 goat
 * countdown, chase start, and the Asmoday finale.
 */
public final class AsmodaySequence {
    private static final int TIMEOUT_TICKS = 400;
    private static final double[][] OFFSETS = {{0.0D, 5.0D}, {5.0D, 0.0D}, {-5.0D, 0.0D}};
    private static final String[] NAMES = {"Purushottam", "Bethany", "Barnabei"};
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private AsmodaySequence() {}

    public static boolean start(CommandSourceStack source, ServerPlayer player) {
        return startInternal(player, null);
    }

    /** Starts the earned challenge while retaining the actual castle throne as the return point. */
    public static boolean startFromAsmoday(ServerPlayer player, AsmodayEntity throneAsmoday) {
        if (player == null || throneAsmoday == null || throneAsmoday.isSpared()
            || player.serverLevel() != throneAsmoday.level()) {
            return false;
        }
        return startInternal(player, throneAsmoday);
    }

    private static boolean startInternal(ServerPlayer player, AsmodayEntity throneAsmoday) {
        stop(player, false);

        ServerLevel returnLevel = player.serverLevel();
        Vec3 returnPosition = player.position();
        float returnYaw = player.getYRot();
        float returnPitch = player.getXRot();
        UUID throneUuid = throneAsmoday == null ? null : throneAsmoday.getUUID();
        BlockPos thronePosition = throneAsmoday == null ? null : throneAsmoday.blockPosition();
        float throneYaw = throneAsmoday == null ? returnYaw : throneAsmoday.getYRot();

        // The arena template is intentionally placed near the bottom of the world. Save the
        // castle checkpoint first, then move the player down before asking MouthArena to place it.
        player.teleportTo(returnLevel, player.getX(), -60.0D, player.getZ(), returnYaw, returnPitch);
        if (!MouthArena.start(player)) {
            player.teleportTo(returnLevel, returnPosition.x, returnPosition.y, returnPosition.z,
                returnYaw, returnPitch);
            return false;
        }

        ServerLevel arenaLevel = player.serverLevel();
        Session session = new Session(
            player.getUUID(), arenaLevel.dimension(), player.blockPosition(),
            returnLevel.dimension(), returnPosition, returnYaw, returnPitch,
            throneUuid, thronePosition, throneYaw
        );
        SESSIONS.put(player.getUUID(), session);

        session.nextMobIndex = 0;
        session.nextSpawnTick = 0;
        Cutscene.start(player, Cutscene.Type.BULL);
        return true;
    }

    /** Opens the two ending choices when the player right-clicks their own finale Asmoday. */
    public static boolean offerEndingChoice(ServerPlayer player, AsmodayEntity asmoday) {
        Session session = player == null ? null : SESSIONS.get(player.getUUID());
        if (session == null || session.phase != Phase.FINAL || !session.asmodaySpawned
            || session.asmodayUuid == null || !session.asmodayUuid.equals(asmoday.getUUID())
            || asmoday.level() != player.level() || !asmoday.isAlive()
            || player.distanceToSqr(asmoday) > 7.0D * 7.0D) {
            return false;
        }

        if (session.endingPending) {
            player.sendSystemMessage(Component.literal("Your decision is already being carried out."));
            return true;
        }
        if (session.ticks - session.lastEndingPromptTick < 20) return true;
        session.lastEndingPromptTick = session.ticks;

        Component spare = Component.literal("[Extend your hand]")
            .withStyle(style -> style.withColor(net.minecraft.ChatFormatting.GREEN)
                .withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                    net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/asmodaydecision spare")));
        Component kill = Component.literal("[Finish his tyranny]")
            .withStyle(style -> style.withColor(net.minecraft.ChatFormatting.RED)
                .withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                    net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/asmodaydecision kill")));

        player.sendSystemMessage(Component.literal("Asmoday awaits your decision."));
        player.sendSystemMessage(Component.empty().append(spare).append(Component.literal("   ")).append(kill));
        return true;
    }

    /** Called by the two clickable chat choices; validation remains server-side. */
    public static boolean chooseEnding(ServerPlayer player, boolean spare) {
        Session session = player == null ? null : SESSIONS.get(player.getUUID());
        if (session == null || session.phase != Phase.FINAL || !session.asmodaySpawned
            || session.endingPending || session.asmodayUuid == null
            || player.serverLevel().dimension() != session.dimension) {
            return false;
        }

        Entity found = player.serverLevel().getEntity(session.asmodayUuid);
        if (!(found instanceof AsmodayEntity asmoday) || !asmoday.isAlive()
            || player.distanceToSqr(asmoday) > 7.0D * 7.0D) {
            return false;
        }

        session.endingPending = true;
        asmoday.setTarget(null);
        asmoday.setNoAi(true);
        Cutscene.start(player, spare ? Cutscene.Type.SPARE : Cutscene.Type.KILL);
        return true;
    }

    public static boolean stop(ServerPlayer player, boolean notify) {
        return stop(player, notify, true);
    }

    public static void onLogout(ServerPlayer player) {
        stop(player, false, false);
    }

    private static boolean stop(ServerPlayer player, boolean notify, boolean closeClientScreen) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null) {
            return false;
        }
        if (closeClientScreen) {
            Cutscene.close(player);
        }
        Cutscene.clear(player);
        ServerLevel level = player.server.getLevel(session.dimension);
        if (level != null) {
            if (level == player.serverLevel()) {
                for (PaperEntity paper : level.getEntitiesOfClass(
                    PaperEntity.class, player.getBoundingBox().inflate(128.0D)
                )) {
                    Entity owner = paper.getOwnerMob();
                    if (owner != null && containsUuid(session.mobs, owner.getUUID())) {
                        paper.discard();
                    }
                }
            }
            discardEncounterEntities(level, session);
        }
        player.removeEffect(MobEffects.DARKNESS);
        player.removeEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY);
        MouthChaseMinigame.stopQuietly(player);
        if (notify) {
            player.sendSystemMessage(Component.literal("Asmoday sequence stopped."));
        }
        return true;
    }

    private static void discardEncounterEntities(ServerLevel level, Session session) {
        for (UUID id : session.mobs) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                entity.discard();
            }
        }
        if (session.asmodayUuid != null) {
            Entity entity = level.getEntity(session.asmodayUuid);
            if (entity != null) {
                entity.discard();
            }
        }
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Session> entry : new ArrayList<>(SESSIONS.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                Session session = entry.getValue();
                ServerLevel level = server.getLevel(session.dimension);
                if (level != null) {
                    discardEncounterEntities(level, session);
                }
                SESSIONS.remove(entry.getKey());
                continue;
            }

            Session session = entry.getValue();
            if (!player.isAlive() || player.serverLevel().dimension() != session.dimension) {
                stop(player, false);
                continue;
            }

            Cutscene.Type completed = Cutscene.finish(player);
            if (completed != null) {
                player.setDeltaMovement(Vec3.ZERO);
                if (completed == Cutscene.Type.BULL) {
                    beginChapter1(player, session);
                } else if (completed == Cutscene.Type.SHEEP) {
                    beginChase(player, session);
                } else if (completed == Cutscene.Type.SPARE) {
                    completeEnding(player, server, session, true);
                } else if (completed == Cutscene.Type.KILL) {
                    completeEnding(player, server, session, false);
                }
                continue;
            }
            if (Cutscene.isActive(player)) {
                // Freeze the whole sequence while the full-screen cutscene is playing.
                player.setDeltaMovement(Vec3.ZERO);
                continue;
            }

            session.ticks++;
            if (session.phase == Phase.CHAPTER1) {
                tickChapter1(player, session);
            } else if (session.phase == Phase.CHAPTER2) {
                tickChapter2(player, session);
            } else {
                tickFinal(player, session);
            }
            updateEffect(player, session);
        }
    }

    private static void tickChapter1(ServerPlayer player, Session session) {
        if (session.nextMobIndex >= 3) {
            enterChapter2(player, session);
            return;
        }

        if (!session.melohiPlayed) {
            Entity first = session.mobs[0] == null ? null : player.serverLevel().getEntity(session.mobs[0]);
            if (first != null && player.distanceToSqr(first) < 144.0D) {
                session.melohiPlayed = true;
                playDisc(player, SoundEvents.MUSIC_DISC_MELLOHI.value());
            }
        }

        int index = session.nextMobIndex;
        if (session.mobs[index] == null) {
            if (session.ticks < session.nextSpawnTick) {
                return;
            }
            spawnMob(session, index, player);
            return;
        }

        Entity current = player.serverLevel().getEntity(session.mobs[index]);
        if (current == null || !current.isAlive()) {
            session.nextMobIndex++;
            if (session.nextMobIndex >= 3) {
                enterChapter2(player, session);
            } else {
                spawnMob(session, session.nextMobIndex, player);
            }
        }
    }

    private static void tickChapter2(ServerPlayer player, Session session) {
        if (session.countdownTick == 20) {
            showTitle(player, Component.literal("3"), 5, 20, 5);
        } else if (session.countdownTick == 40) {
            showTitle(player, Component.literal("2"), 5, 20, 5);
        } else if (session.countdownTick == 60) {
            showTitle(player, Component.literal("1"), 5, 20, 5);
        } else if (session.countdownTick == 80) {
            Cutscene.start(player, Cutscene.Type.SHEEP);
            return;
        }
        session.countdownTick++;
    }

    private static void beginChapter1(ServerPlayer player, Session session) {
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.COW_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.45F);
        showTitle(player, Component.literal("Chapter 1: The Head of a Ox"), 10, 100, 20);
        playDisc(player, SoundEvents.MUSIC_DISC_WARD.value());

        session.nextMobIndex = 0;
        session.nextSpawnTick = 0;
        spawnMob(session, 0, player);
    }

    private static void beginChase(ServerPlayer player, Session session) {
        session.phase = Phase.FINAL;
        session.ticks = 0;
        session.chaseStarted = MouthChaseMinigame.start(player);
        playDisc(player, SoundEvents.MUSIC_DISC_MALL.value());
    }

    private static void tickFinal(ServerPlayer player, Session session) {
        if (session.chaseStarted && !session.asmodaySpawned && !MouthChaseMinigame.isRunning(player)) {
            spawnAsmoday(player, session);
        }
    }

    private static void updateEffect(ServerPlayer player, Session session) {
        if (!session.chaseStarted) {
            return;
        }
        if (session.asmodaySpawned) {
            Entity asmoday = player.serverLevel().getEntity(session.asmodayUuid);
            if (asmoday == null || !asmoday.isAlive()) {
                player.removeEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY);
                return;
            }
        }
        player.addEffect(new MobEffectInstance(
            UnknownIdentityEffects.UNKNOWN_IDENTITY,
            Integer.MAX_VALUE,
            0,
            false,
            false,
            false
        ));
    }

    private static void showTitle(ServerPlayer player, Component title, int fadeIn, int stay, int fadeOut) {
        player.connection.send(new ClientboundSetTitleTextPacket(title));
        player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
    }

    private static void enterChapter2(ServerPlayer player, Session session) {
        session.phase = Phase.CHAPTER2;
        session.ticks = 0;
        session.countdownTick = 0;
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 1000000, 0, true, false, false));
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.GOAT_SCREAMING_AMBIENT, SoundSource.HOSTILE, 1.5F, 0.65F);
        showTitle(player, Component.literal("Chapter 2: The head of a goat"), 10, 100, 20);
    }

    private static void spawnMob(Session session, int index, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        EntityType<? extends AbstractPvpPlayerMob> type = switch (index) {
            case 0 -> MouthEntities.SWORD_SHIELD.get();
            case 1 -> MouthEntities.BULL_DEMON.get();
            default -> MouthEntities.MACE_PVPER.get();
        };
        AbstractPvpPlayerMob mob = type.create(level);
        if (mob == null) {
            return;
        }
        double x = session.center.getX() + OFFSETS[index][0] + 0.5D;
        double z = session.center.getZ() + OFFSETS[index][1] + 0.5D;
        double y = player.getY() + 1.0D;
        mob.setPos(x, y, z);
        mob.setCustomName(Component.literal(NAMES[index]));
        mob.setCustomNameVisible(true);
        level.addFreshEntity(mob);
        mob.prepareSpawn();
        session.mobs[index] = mob.getUUID();
        session.nextSpawnTick = session.ticks + TIMEOUT_TICKS;
    }

    private static void spawnAsmoday(ServerPlayer player, Session session) {
        if (session.asmodaySpawned) {
            return;
        }
        ServerLevel level = player.serverLevel();
        AsmodayEntity asmoday = MouthEntities.ASMODAY.get().create(level);
        if (asmoday == null) {
            return;
        }
        asmoday.setFinaleForm(true);
        // A player who earned all three artifacts carries the weakened state into the final
        // Asmoday model that the sequence spawns, not just the sleeping castle instance.
        if (AsmodayArtifacts.hasAll(player)) asmoday.setWeakened(true);
        double x = player.getX() + player.getLookAngle().x * 2.5D;
        double z = player.getZ() + player.getLookAngle().z * 2.5D;
        double y = player.getY();
        net.minecraft.core.BlockPos feet = net.minecraft.core.BlockPos.containing(x, y, z);
        if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.below()).isSolid()) {
            x = player.getX() + 0.5D;
            z = player.getZ() + 0.5D;
            y = player.getY() + 2.0D;
        }
        asmoday.setPos(x, y, z);
        asmoday.setYRot(player.getYRot() + 180.0F);
        level.addFreshEntity(asmoday);
        session.asmodayUuid = asmoday.getUUID();
        session.asmodaySpawned = true;
        player.sendSystemMessage(Component.literal("Asmoday has arrived"));
        showTitle(player, Component.literal("Chapter 3: Asmoday"), 10, 100, 20);
    }

    private static void completeEnding(
        ServerPlayer player,
        MinecraftServer server,
        Session session,
        boolean spare
    ) {
        ServerLevel returnLevel = server.getLevel(session.returnDimension);
        if (returnLevel == null) returnLevel = player.serverLevel();

        AsmodayEntity throneAsmoday = findThroneAsmoday(returnLevel, session);
        if (spare) {
            CastleSecurity.trustPlayer(player);
            if (throneAsmoday != null) throneAsmoday.setSpared(true);
            player.sendSystemMessage(Component.literal(
                "You extended your hand. Asmoday will spare others, and you are trusted in his castle."
            ));
        } else if (throneAsmoday != null && throneAsmoday.isAlive() && !throneAsmoday.isSpared()) {
            boolean crowned = CastleReign.crown(returnLevel, session.thronePosition, player);
            spawnThroneMacePvper(returnLevel, player, session);
            throneAsmoday.discard();
            player.sendSystemMessage(Component.translatable(crowned ? "command.kingsrequiem.castle.crowned"
                : "command.kingsrequiem.castle.throne_challenger"));
        } else if (session.throneAsmodayUuid == null) {
            spawnThroneMacePvper(returnLevel, player, session);
            player.sendSystemMessage(Component.literal(
                "You ended Asmoday's tyranny. A challenger now guards the throne."
            ));
        } else {
            player.sendSystemMessage(Component.translatable("command.kingsrequiem.castle.succession_closed"));
        }

        // Remove the temporary arena copy and its mobs before returning to the saved castle
        // checkpoint. This also clears the unknown-identity effect and challenge music state.
        stop(player, false);
        player.teleportTo(returnLevel,
            session.returnPosition.x, session.returnPosition.y, session.returnPosition.z,
            session.returnYaw, session.returnPitch);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static AsmodayEntity findThroneAsmoday(ServerLevel level, Session session) {
        if (session.throneAsmodayUuid == null) return null;
        Entity entity = level.getEntity(session.throneAsmodayUuid);
        if (entity instanceof AsmodayEntity asmoday) return asmoday;

        // The player may have spent long enough in the hidden arena for the throne chunk to unload.
        if (session.thronePosition != null) {
            level.getChunkAt(session.thronePosition);
            entity = level.getEntity(session.throneAsmodayUuid);
            if (entity instanceof AsmodayEntity asmoday) return asmoday;
        }
        return null;
    }

    private static void spawnThroneMacePvper(ServerLevel level, ServerPlayer target, Session session) {
        AbstractPvpPlayerMob challenger = MouthEntities.MACE_PVPER.get().create(level);
        if (challenger == null) return;

        Vec3 origin = session.thronePosition == null
            ? session.returnPosition
            : Vec3.atBottomCenterOf(session.thronePosition);
        float yaw = session.throneAsmodayUuid == null ? session.returnYaw : session.throneYaw;
        Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 side = new Vec3(-forward.z, 0.0D, forward.x);

        double chosenX = origin.x + forward.x * 3.0D;
        double chosenY = origin.y;
        double chosenZ = origin.z + forward.z * 3.0D;
        boolean foundSpot = false;
        double[] distances = {3.0D, 4.0D, 2.0D, 5.0D};
        double[] lateral = {0.0D, 1.0D, -1.0D, 2.0D, -2.0D};
        for (double distance : distances) {
            for (double offset : lateral) {
                double x = origin.x + forward.x * distance + side.x * offset;
                double z = origin.z + forward.z * distance + side.z * offset;
                BlockPos feet = BlockPos.containing(x, origin.y, z);
                if (!level.getBlockState(feet).isAir()
                    || !level.getBlockState(feet.above()).isAir()
                    || !level.getBlockState(feet.below()).isSolid()) {
                    continue;
                }
                double spawnX = feet.getX() + 0.5D;
                double spawnY = feet.getY();
                double spawnZ = feet.getZ() + 0.5D;
                AABB bounds = AABB.ofSize(
                    new Vec3(spawnX, spawnY + challenger.getBbHeight() * 0.5D, spawnZ),
                    challenger.getBbWidth(), challenger.getBbHeight(), challenger.getBbWidth()
                );
                if (!level.noCollision(challenger, bounds)) continue;
                chosenX = spawnX;
                chosenY = spawnY;
                chosenZ = spawnZ;
                foundSpot = true;
                break;
            }
            if (foundSpot) break;
        }

        challenger.moveTo(chosenX, chosenY, chosenZ, yaw + 180.0F, 0.0F);
        challenger.setPersistenceRequired();
        if (!level.addFreshEntity(challenger)) {
            challenger.discard();
            return;
        }
        challenger.prepareSpawn();
        challenger.startFight(target);
    }

    private static void playDisc(ServerPlayer player, SoundEvent sound) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
            sound, SoundSource.RECORDS, 1.0F, 1.0F);
    }

    private static boolean containsUuid(UUID[] ids, UUID id) {
        return Arrays.stream(ids).anyMatch(id::equals);
    }

    private enum Phase {
        CHAPTER1,
        CHAPTER2,
        FINAL
    }

    private static final class Session {
        final UUID playerUuid;
        final net.minecraft.resources.ResourceKey<Level> dimension;
        final BlockPos center;
        final net.minecraft.resources.ResourceKey<Level> returnDimension;
        final Vec3 returnPosition;
        final float returnYaw;
        final float returnPitch;
        final UUID throneAsmodayUuid;
        final BlockPos thronePosition;
        final float throneYaw;
        final UUID[] mobs = new UUID[3];
        int nextMobIndex;
        int ticks;
        int nextSpawnTick;
        int countdownTick;
        boolean melohiPlayed;
        boolean chaseStarted;
        boolean asmodaySpawned;
        UUID asmodayUuid;
        boolean endingPending;
        int lastEndingPromptTick = -20;
        Phase phase = Phase.CHAPTER1;

        Session(
            UUID playerUuid,
            net.minecraft.resources.ResourceKey<Level> dimension,
            BlockPos center,
            net.minecraft.resources.ResourceKey<Level> returnDimension,
            Vec3 returnPosition,
            float returnYaw,
            float returnPitch,
            UUID throneAsmodayUuid,
            BlockPos thronePosition,
            float throneYaw
        ) {
            this.playerUuid = playerUuid;
            this.dimension = dimension;
            this.center = center;
            this.returnDimension = returnDimension;
            this.returnPosition = returnPosition;
            this.returnYaw = returnYaw;
            this.returnPitch = returnPitch;
            this.throneAsmodayUuid = throneAsmodayUuid;
            this.thronePosition = thronePosition;
            this.throneYaw = throneYaw;
        }
    }
}
