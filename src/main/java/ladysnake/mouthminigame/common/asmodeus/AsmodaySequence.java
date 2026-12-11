package ladysnake.mouthminigame.common.asmodeus;

import ladysnake.mouthminigame.common.arena.MouthArena;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.AsmodayArtifacts;
import ladysnake.mouthminigame.common.entity.MouthChaseMinigame;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import ladysnake.mouthminigame.common.entity.pvp.PaperEntity;
import ladysnake.mouthminigame.common.effect.UnknownIdentityEffects;
import net.minecraft.commands.CommandSourceStack;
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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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
        stop(player, false);
        ServerLevel level = player.serverLevel();
        if (!MouthArena.start(player)) {
            return false;
        }

        Session session = new Session(player.getUUID(), level.dimension(), player.blockPosition());
        SESSIONS.put(player.getUUID(), session);

        session.nextMobIndex = 0;
        session.nextSpawnTick = 0;
        Cutscene.start(player, Cutscene.Type.BULL);
        return true;
    }

    public static boolean stop(ServerPlayer player, boolean notify) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null) {
            return false;
        }
        Cutscene.clear(player);
        Cutscene.close(player);
        ServerLevel level = player.serverLevel();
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
        for (PaperEntity paper : level.getEntitiesOfClass(
            PaperEntity.class,
            player.getBoundingBox().inflate(128.0D)
        )) {
            Entity owner = paper.getOwnerMob();
            if (owner != null && containsUuid(session.mobs, owner.getUUID())) {
                paper.discard();
            }
        }
        player.removeEffect(MobEffects.DARKNESS);
        player.removeEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY);
        MouthChaseMinigame.stopQuietly(player);
        if (notify) {
            player.sendSystemMessage(Component.literal("Asmoday sequence stopped."));
        }
        return true;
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
        showTitle(player, Component.literal("Asmoday"), 10, 100, 20);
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
        final net.minecraft.core.BlockPos center;
        final UUID[] mobs = new UUID[3];
        int nextMobIndex;
        int ticks;
        int nextSpawnTick;
        int countdownTick;
        boolean melohiPlayed;
        boolean chaseStarted;
        boolean asmodaySpawned;
        UUID asmodayUuid;
        Phase phase = Phase.CHAPTER1;

        Session(UUID playerUuid, net.minecraft.resources.ResourceKey<Level> dimension, net.minecraft.core.BlockPos center) {
            this.playerUuid = playerUuid;
            this.dimension = dimension;
            this.center = center;
        }
    }
}
