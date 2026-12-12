package ladysnake.mouthminigame.common.chase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.entity.MouthEntity;
import ladysnake.mouthminigame.common.identity.UnknownIdentityEffects;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Infinite-corridor chase minigame for {@link MouthEntity}.
 *
 * <p>Uses {@code data/requiem/structure/mouth_corridor.nbt} where {@code minecraft:magenta_concrete}
 * marks the start and end connector points of each corridor segment. As the player sprints down
 * the hallway, new segments seamlessly generate ahead while the giant mouth pursues from behind.</p>
 */
public final class MouthChaseMinigame {
    private static final ResourceLocation CORRIDOR_TEMPLATE_ID = MouthMinigameMod.id("mouth_corridor");
    private static final int SEGMENT_STRIDE_Z = 32;
    private static final int INITIAL_SEGMENTS_AHEAD = 3;
    private static final int INITIAL_SEGMENTS_BEHIND = 1;
    private static final int GENERATE_AHEAD_SEGMENTS = 3;
    private static final int CLEANUP_BEHIND_SEGMENTS = 3;
    private static final double MOUTH_SCALE = 1.25D;
    private static final double MOUTH_Y_OFFSET = -9.5D;
    private static final double CORRIDOR_CENTER_X_OFFSET = 9.5D;
    private static final double CATCH_DISTANCE = 5.2D;

    private static final int TOTAL_CORRIDOR_SEGMENTS = 6;
    private static final int BATHROOM_LENGTH_Z = 20;
    private static final double MIN_OBSTACLE_DISTANCE = 10.0D;
    private static final int MAX_OBSTACLE_EXTRA_DISTANCE = 8;
    private static final int OBSTACLE_SPAWN_Y_OFFSET = 5;

    private static final Map<UUID, ChaseSession> SESSIONS = new HashMap<>();

    private MouthChaseMinigame() {}

    public static boolean isRunning(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    public static boolean start(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Optional<StructureTemplate> optTemplate = level.getStructureManager().get(CORRIDOR_TEMPLATE_ID);
        if (optTemplate.isEmpty()) {
            player.sendSystemMessage(Component.literal("Missing corridor structure: " + CORRIDOR_TEMPLATE_ID));
            return false;
        }
        StructureTemplate template = optTemplate.get();

        // Clean up any existing session for this player first
        stop(player, false);

        // Find magenta concrete start/end markers in the template
        List<StructureTemplate.StructureBlockInfo> markers = template.filterBlocks(
            BlockPos.ZERO, new StructurePlaceSettings(), Blocks.MAGENTA_CONCRETE, false);
        BlockPos startMarker = new BlockPos(8, 8, 0);
        BlockPos endMarker = new BlockPos(8, 8, SEGMENT_STRIDE_Z - 1);
        if (markers.size() >= 2) {
            markers.sort((a, b) -> Integer.compare(a.pos().getZ(), b.pos().getZ()));
            startMarker = markers.get(0).pos();
            endMarker = markers.get(markers.size() - 1).pos();
        }
        int strideZ = Math.max(16, (endMarker.getZ() - startMarker.getZ()) + 1);
        Vec3i size = template.getSize();
        int width = size.getX() > 0 ? size.getX() : 19;
        int height = size.getY() > 0 ? size.getY() : 9;

        // Place corridor high enough above current terrain or right around player's Z/X at a clean Y
        int originX = Mth.floor(player.getX()) - startMarker.getX();
        int originY = Mth.clamp(Mth.floor(player.getY()), level.getMinBuildHeight() + 8, level.getMaxBuildHeight() - 32);
        int originZ = Mth.floor(player.getZ()) - 8;
        BlockPos origin = new BlockPos(originX, originY, originZ);

        ChaseSession session = new ChaseSession(
            player.getUUID(),
            level.dimension(),
            origin,
            startMarker,
            endMarker,
            strideZ,
            width,
            height
        );

        for (int seg = -INITIAL_SEGMENTS_BEHIND; seg <= INITIAL_SEGMENTS_AHEAD; seg++) {
            placeSegment(level, template, session, seg);
        }
        session.oldestSegment = -INITIAL_SEGMENTS_BEHIND;
        session.furthestSegment = INITIAL_SEGMENTS_AHEAD;

        double centerX = origin.getX() + CORRIDOR_CENTER_X_OFFSET;
        double floorY = origin.getY() + 1.0D;
        double playerZ = origin.getZ() + 12.0D;

        player.teleportTo(level, centerX, floorY, playerZ, 0.0F, 0.0F);
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);

        MouthEntity mouth = MouthEntities.MOUTH.get().create(level);
        if (mouth == null) {
            return false;
        }
        mouth.setPos(centerX, floorY + MOUTH_Y_OFFSET, playerZ - 22.0D);
        mouth.setYRot(0.0F); // faces +Z (towards the running player's back)
        mouth.setYHeadRot(0.0F);
        mouth.noPhysics = true;
        mouth.setNoGravity(true);
        mouth.setMouthScale((float) MOUTH_SCALE);
        mouth.setJawOpenImmediate(1.0F);
        level.addFreshEntity(mouth);

        session.mouthUuid = mouth.getUUID();
        SESSIONS.put(player.getUUID(), session);
        applyPlayerEffects(player);

        level.playSound(null, centerX, floorY + 3.0D, playerZ - 14.0D,
            MouthSoundEvents.ENTITY_MOUTH_OPEN.get(), SoundSource.HOSTILE, 2.5F, 0.68F);
        return true;
    }

    public static boolean stop(ServerPlayer player) {
        return stop(player, true);
    }

    public static boolean stopQuietly(ServerPlayer player) {
        return stop(player, false);
    }

    private static boolean stop(ServerPlayer player, boolean notify) {
        ChaseSession session = SESSIONS.remove(player.getUUID());
        if (session == null) {
            return false;
        }
        ServerLevel level = player.server.getLevel(session.dimension);
        if (level != null) {
            if (session.mouthUuid != null) {
                Entity entity = level.getEntity(session.mouthUuid);
                if (entity != null) {
                    entity.discard();
                }
            }
            discardFallingObstacles(level, session);
        }
        player.removeEffect(MobEffects.MOVEMENT_SPEED);
        player.removeEffect(MobEffects.DIG_SLOWDOWN);
        player.removeEffect(MobEffects.DARKNESS);
        player.removeEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY);
        if (notify) {
            player.sendSystemMessage(Component.literal("Mouth chase minigame stopped."));
        }
        return true;
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ChaseSession>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ChaseSession> entry = it.next();
            ChaseSession session = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(session.playerUuid);
            if (player == null || !player.isAlive() || player.serverLevel().dimension() != session.dimension) {
                cleanupSession(server, session);
                it.remove();
                continue;
            }

            ServerLevel level = player.serverLevel();
            Entity mouthEntity = session.mouthUuid != null ? level.getEntity(session.mouthUuid) : null;
            if (!(mouthEntity instanceof MouthEntity mouth) || !mouth.isAlive()) {
                player.removeEffect(MobEffects.MOVEMENT_SPEED);
                player.removeEffect(MobEffects.DIG_SLOWDOWN);
                player.removeEffect(MobEffects.DARKNESS);
                it.remove();
                continue;
            }

            session.ticks++;
            double centerX = session.origin.getX() + CORRIDOR_CENTER_X_OFFSET;
            double floorY = session.origin.getY() + 1.0D;
            double distZ = player.getZ() - mouth.getZ();
            applyPlayerEffects(player);
            if (distZ < 28.0D) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
            }

            // Keep corridors generated ahead of the player up to the bathroom ending
            int playerSegment = Math.floorDiv(Mth.floor(player.getZ()) - session.origin.getZ(), session.strideZ);
            int targetSegment = Math.min(playerSegment + GENERATE_AHEAD_SEGMENTS, TOTAL_CORRIDOR_SEGMENTS - 1);
            if (targetSegment > session.furthestSegment) {
                Optional<StructureTemplate> opt = level.getStructureManager().get(CORRIDOR_TEMPLATE_ID);
                if (opt.isPresent()) {
                    StructureTemplate template = opt.get();
                    while (session.furthestSegment < targetSegment) {
                        session.furthestSegment++;
                        placeSegment(level, template, session, session.furthestSegment);
                    }
                }
            }

            double bathroomEntryZ = session.origin.getZ() + (double) (TOTAL_CORRIDOR_SEGMENTS * session.strideZ);
            if (!session.bathroomPlaced && playerSegment + GENERATE_AHEAD_SEGMENTS >= TOTAL_CORRIDOR_SEGMENTS) {
                placeBathroomEnding(level, session);
                session.bathroomPlaced = true;
            }

            // School-themed falling obstacles ahead of the player (strictly >= 10 blocks away)
            pruneFallingObstacles(level, session);
            if (!session.bathroomPlaced || player.getZ() < bathroomEntryZ - 14.0D) {
                if (session.obstacleCooldown > 0) {
                    session.obstacleCooldown--;
                } else {
                    spawnSchoolObstacle(level, session, player, bathroomEntryZ);
                    session.obstacleCooldown = 12 + level.getRandom().nextInt(9);
                }
            }

            // Victory check when player enters the bathroom
            if (session.bathroomPlaced && player.getZ() >= bathroomEntryZ + 2.0D) {
                if (hasAsmoday(player) && !session.bathroomCutsceneStarted) {
                    session.bathroomCutsceneStarted = true;
                    Cutscene.start(player, Cutscene.Type.MENINO);
                    freezeFallingBlocks(level, session);
                    continue;
                }
                if (session.bathroomCutsceneStarted) {
                    if (Cutscene.isFinished(player)) {
                        Cutscene.clear(player);
                        unfreezeFallingBlocks(level, session);
                        finishBathroom(player, level, server, session);
                        it.remove();
                    }
                    continue;
                }
                finishBathroom(player, level, server, session);
                it.remove();
                continue;
            }

            // Clean up far-behind segments behind the mouth
            int mouthSegment = Math.floorDiv(Mth.floor(mouth.getZ()) - session.origin.getZ(), session.strideZ);
            while (session.oldestSegment < mouthSegment - CLEANUP_BEHIND_SEGMENTS) {
                clearSegment(level, session, session.oldestSegment);
                session.oldestSegment++;
            }

            // Keep mouth centered on the corridor and advancing along +Z toward the player

            // Base speed slightly challenges Speed III sprinting (~0.36-0.44 blocks/tick) with slight rubber-banding
            double speed;
            if (distZ > 30.0D) {
                speed = 0.56D;
            } else if (distZ > 18.0D) {
                speed = 0.42D;
            } else if (distZ > 9.0D) {
                speed = 0.37D;
            } else {
                speed = 0.34D;
            }

            // Lunge forward slightly when jaw snaps shut
            double lunge = (!mouth.isAutoAnimating() && mouth.getJawOpen() < 0.35F) ? 0.08D : 0.0D;
            double nextZ = mouth.getZ() + speed + lunge;
            mouth.setPos(centerX, floorY + MOUTH_Y_OFFSET, nextZ);
            mouth.setYRot(0.0F);
            mouth.setYHeadRot(0.0F);

            // Periodic menacing jaw snaps & wide openings
            if (session.biteCooldown > 0) {
                session.biteCooldown--;
            } else {
                if (distZ < 11.5D && mouth.getJawOpen() > 0.75F) {
                    mouth.setJawOpen(0.0F);
                    session.biteCooldown = 34;
                } else if (mouth.getJawOpen() < 0.2F && session.ticks % 35 == 0) {
                    mouth.setJawOpen(1.0F);
                    session.biteCooldown = 28;
                } else if (session.ticks % 70 == 0) {
                    mouth.setJawOpen(0.0F);
                    session.biteCooldown = 26;
                } else if (session.ticks % 70 == 30) {
                    mouth.setJawOpen(1.0F);
                }
            }

            // Catch check
            double horizDist = Math.abs(player.getZ() - mouth.getZ());
            if (horizDist <= CATCH_DISTANCE && Math.abs(player.getX() - centerX) < 6.0D) {
                mouth.setJawOpen(0.0F);
                player.hurt(level.damageSources().source(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK, mouth), 100.0F);
                if (!player.isAlive()) {
                    cleanupSession(server, session);
                    it.remove();
                }
            }
        }
    }

    private static boolean hasAsmoday(ServerPlayer player) {
        return !player.serverLevel().getEntitiesOfClass(AsmodayEntity.class,
            player.getBoundingBox().inflate(512.0D)).isEmpty();
    }

    private static void freezeFallingBlocks(ServerLevel level, ChaseSession session) {
        for (UUID id : session.fallingObstacles) {
            Entity entity = level.getEntity(id);
            if (entity instanceof FallingBlockEntity falling) {
                falling.setNoGravity(true);
            }
        }
    }

    private static void unfreezeFallingBlocks(ServerLevel level, ChaseSession session) {
        for (UUID id : session.fallingObstacles) {
            Entity entity = level.getEntity(id);
            if (entity instanceof FallingBlockEntity falling) {
                falling.setNoGravity(false);
            }
        }
    }

    private static void finishBathroom(ServerPlayer player, ServerLevel level, MinecraftServer server, ChaseSession session) {
        sealBathroomDoor(level, session);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.2F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendSystemMessage(Component.literal("You made it to the bathroom! You escaped the mouth."));
        cleanupSession(server, session);
    }

    private static void applyPlayerEffects(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 2, true, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 4, true, false, false));
        player.addEffect(new MobEffectInstance(
            UnknownIdentityEffects.UNKNOWN_IDENTITY,
            Integer.MAX_VALUE,
            0,
            false,
            false,
            false
        ));
    }

    private static void placeSegment(ServerLevel level, StructureTemplate template, ChaseSession session, int segIndex) {
        BlockPos pos = session.origin.offset(0, 0, segIndex * session.strideZ);
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
        template.placeInWorld(level, pos, pos, settings, level.getRandom(), Block.UPDATE_CLIENTS);

        // Replace the magenta_concrete start/end marker blocks with the neighboring ceiling block
        replaceMarker(level, pos.offset(session.startMarker));
        replaceMarker(level, pos.offset(session.endMarker));
    }

    private static void replaceMarker(ServerLevel level, BlockPos markerPos) {
        if (level.getBlockState(markerPos).is(Blocks.MAGENTA_CONCRETE)) {
            BlockState neighbor = level.getBlockState(markerPos.west());
            if (neighbor.isAir() || neighbor.is(Blocks.MAGENTA_CONCRETE)) {
                neighbor = level.getBlockState(markerPos.east());
            }
            level.setBlock(markerPos, neighbor.isAir() ? Blocks.AIR.defaultBlockState() : neighbor, Block.UPDATE_CLIENTS);
        }
    }

    private static void clearSegment(ServerLevel level, ChaseSession session, int segIndex) {
        BlockPos base = session.origin.offset(0, 0, segIndex * session.strideZ);
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < session.width; x++) {
            for (int y = 0; y < session.height; y++) {
                for (int z = 0; z < session.strideZ; z++) {
                    BlockPos p = base.offset(x, y, z);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static void spawnSchoolObstacle(ServerLevel level, ChaseSession session, ServerPlayer player, double bathroomEntryZ) {
        RandomSource random = level.getRandom();
        int spawnZ = Mth.floor(player.getZ() + MIN_OBSTACLE_DISTANCE + 2.0D + random.nextInt(MAX_OBSTACLE_EXTRA_DISTANCE));
        if ((spawnZ - 1 + 0.5D) - player.getZ() < MIN_OBSTACLE_DISTANCE || spawnZ >= bathroomEntryZ - 4.0D) {
            return;
        }

        int lane = random.nextInt(4);
        if (lane == session.lastObstacleLane) {
            lane = (lane + 1 + random.nextInt(3)) % 4;
        }
        session.lastObstacleLane = lane;

        int originX = session.origin.getX();
        int baseY = session.origin.getY() + OBSTACLE_SPAWN_Y_OFFSET;

        SoundEvent sound;
        float volume = 1.0F;
        float pitch = 1.0F;
        double soundX;

        if (lane == 3) {
            // Side pinch: symmetrical 3-wide school structures on both walls, leaving center (x = 6..12) open
            boolean lockers = random.nextBoolean();
            int[] startXs = {originX + 3, originX + 13};
            for (int sx : startXs) {
                for (int dx = 0; dx < 3; dx++) {
                    if (lockers) {
                        spawnFallingBlock(level, session, new BlockPos(sx + dx, baseY, spawnZ), Blocks.POLISHED_ANDESITE.defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(sx + dx, baseY + 1, spawnZ),
                            (dx == 1 ? Blocks.IRON_BLOCK : Blocks.LIGHT_GRAY_CONCRETE).defaultBlockState());
                    } else {
                        spawnFallingBlock(level, session, new BlockPos(sx + dx, baseY, spawnZ),
                            (dx == 1 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF).defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(sx + dx, baseY + 1, spawnZ), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    }
                }
            }
            sound = lockers ? SoundEvents.ANVIL_LAND : SoundEvents.WOOD_BREAK;
            if (lockers) {
                volume = 0.75F;
                pitch = 1.15F;
            }
            soundX = originX + CORRIDOR_CENTER_X_OFFSET;
        } else {
            int startX = switch (lane) {
                case 0 -> originX + 3;  // Left lane (x = 3..7)
                case 1 -> originX + 10; // Right lane (x = 10..14)
                default -> originX + 7; // Center lane (x = 7..11)
            };
            soundX = startX + 2.5D;

            int pattern = random.nextInt(5);
            switch (pattern) {
                case 0 -> {
                    // Collapsed Library Bookcase Wall (5 wide x 3 tall x 2 deep)
                    for (int dx = 0; dx < 5; dx++) {
                        boolean pillar = dx == 0 || dx == 4;
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY, spawnZ),
                            (pillar ? Blocks.DARK_OAK_LOG : Blocks.BOOKSHELF).defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 1, spawnZ),
                            (pillar ? Blocks.DARK_OAK_LOG : (dx == 2 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF)).defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 2, spawnZ),
                            (pillar ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS).defaultBlockState());
                    }
                    spawnFallingBlock(level, session, new BlockPos(startX + 1, baseY, spawnZ - 1), Blocks.BOOKSHELF.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 2, baseY, spawnZ - 1), Blocks.DARK_OAK_SLAB.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 3, baseY, spawnZ - 1), Blocks.BOOKSHELF.defaultBlockState());
                    sound = SoundEvents.WOOD_BREAK;
                }
                case 1 -> {
                    // Overturned Classroom Desk Row (5 wide x 2 tall x 2 deep)
                    for (int dx = 0; dx < 5; dx++) {
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY, spawnZ), Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                    spawnFallingBlock(level, session, new BlockPos(startX, baseY + 1, spawnZ), Blocks.SPRUCE_SLAB.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 2, baseY + 1, spawnZ), Blocks.LECTERN.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 4, baseY + 1, spawnZ), Blocks.SPRUCE_SLAB.defaultBlockState());
                    BlockState chair = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
                    spawnFallingBlock(level, session, new BlockPos(startX, baseY, spawnZ - 1), chair);
                    spawnFallingBlock(level, session, new BlockPos(startX + 2, baseY, spawnZ - 1), chair);
                    spawnFallingBlock(level, session, new BlockPos(startX + 4, baseY, spawnZ - 1), chair);
                    sound = SoundEvents.WOOD_BREAK;
                }
                case 2 -> {
                    // Toppled Hallway Locker Bank (5 wide x 3 tall x 2 deep)
                    for (int dx = 0; dx < 5; dx++) {
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY, spawnZ), Blocks.POLISHED_ANDESITE.defaultBlockState());
                        BlockState body = switch (dx) {
                            case 1, 3 -> Blocks.BARREL.defaultBlockState();
                            case 2 -> Blocks.IRON_BLOCK.defaultBlockState();
                            default -> Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
                        };
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 1, spawnZ), body);
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 2, spawnZ), Blocks.POLISHED_ANDESITE.defaultBlockState());
                    }
                    spawnFallingBlock(level, session, new BlockPos(startX + 1, baseY, spawnZ - 1), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 2, baseY, spawnZ - 1), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
                    sound = SoundEvents.ANVIL_LAND;
                    volume = 0.7F;
                    pitch = 1.15F;
                }
                case 3 -> {
                    // Fallen Framed Chalkboard & Podium (5 wide x 3 tall x 2 deep)
                    for (int dx = 0; dx < 5; dx++) {
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY, spawnZ), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 1, spawnZ),
                            (dx == 0 || dx == 4 ? Blocks.DARK_OAK_PLANKS : Blocks.GREEN_CONCRETE).defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 2, spawnZ), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    }
                    spawnFallingBlock(level, session, new BlockPos(startX + 2, baseY, spawnZ - 1), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 2, baseY + 1, spawnZ - 1), Blocks.LECTERN.defaultBlockState());
                    sound = SoundEvents.WOOD_BREAK;
                }
                default -> {
                    // Collapsed Ceiling Beam & Fluorescent Lights (5 wide x 2 tall x 2 deep)
                    for (int dx = 0; dx < 5; dx++) {
                        boolean outer = dx == 0 || dx == 4;
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY, spawnZ),
                            (outer ? Blocks.QUARTZ_BLOCK : Blocks.SEA_LANTERN).defaultBlockState());
                        spawnFallingBlock(level, session, new BlockPos(startX + dx, baseY + 1, spawnZ),
                            (outer ? Blocks.QUARTZ_BLOCK : Blocks.POLISHED_DIORITE).defaultBlockState());
                    }
                    spawnFallingBlock(level, session, new BlockPos(startX + 1, baseY, spawnZ - 1), Blocks.QUARTZ_BLOCK.defaultBlockState());
                    spawnFallingBlock(level, session, new BlockPos(startX + 3, baseY, spawnZ - 1), Blocks.QUARTZ_BLOCK.defaultBlockState());
                    sound = SoundEvents.GLASS_BREAK;
                }
            }
        }

        level.playSound(null, soundX, baseY + 1.0D, spawnZ + 0.5D, sound, SoundSource.BLOCKS, volume, pitch);
        level.sendParticles(ParticleTypes.CLOUD, soundX, baseY + 1.0D, spawnZ + 0.5D, 20, 2.0D, 0.5D, 0.6D, 0.02D);
    }

    private static void spawnFallingBlock(ServerLevel level, ChaseSession session, BlockPos pos, BlockState state) {
        if (!level.getBlockState(pos).isAir()) {
            return;
        }
        FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, state);
        falling.dropItem = false;
        falling.setHurtsEntities(2.0F, 6);
        session.fallingObstacles.add(falling.getUUID());
    }

    private static void pruneFallingObstacles(ServerLevel level, ChaseSession session) {
        session.fallingObstacles.removeIf(uuid -> {
            Entity e = level.getEntity(uuid);
            return e == null || !e.isAlive();
        });
    }

    private static void discardFallingObstacles(ServerLevel level, ChaseSession session) {
        for (UUID uuid : session.fallingObstacles) {
            Entity e = level.getEntity(uuid);
            if (e != null) {
                e.discard();
            }
        }
        session.fallingObstacles.clear();
    }

    private static void placeBathroomEnding(ServerLevel level, ChaseSession session) {
        BlockPos base = session.origin.offset(0, 0, TOTAL_CORRIDOR_SEGMENTS * session.strideZ);
        int width = session.width;
        int height = session.height;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState whiteConcrete = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState lightBlueConcrete = Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();
        BlockState quartz = Blocks.QUARTZ_BLOCK.defaultBlockState();
        BlockState trim = Blocks.LIGHT_BLUE_TERRACOTTA.defaultBlockState();
        BlockState seaLantern = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState andesite = Blocks.POLISHED_ANDESITE.defaultBlockState();

        // Clear interior & build floor, ceiling, and outer walls
        for (int z = 0; z < BATHROOM_LENGTH_Z; z++) {
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    BlockPos p = base.offset(x, y, z);
                    if (y == 0) {
                        BlockState tile = ((x + z) & 1) == 0 ? whiteConcrete : lightBlueConcrete;
                        level.setBlock(p, tile, Block.UPDATE_CLIENTS);
                    } else if (y == height - 1) {
                        level.setBlock(p, whiteConcrete, Block.UPDATE_CLIENTS);
                    } else if (x <= 2 || x >= width - 3 || z == 0 || z == BATHROOM_LENGTH_Z - 1) {
                        BlockState wall;
                        if (y <= 2) {
                            wall = quartz;
                        } else if (y == 3) {
                            wall = trim;
                        } else {
                            wall = whiteConcrete;
                        }
                        level.setBlock(p, wall, Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(p, air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // Ceiling lights
        int[] lightX = {6, 12};
        int[] lightZ = {5, 13};
        for (int lx : lightX) {
            for (int lz : lightZ) {
                level.setBlock(base.offset(lx, height - 1, lz), seaLantern, Block.UPDATE_CLIENTS);
            }
        }

        // Glowing entrance doorway at z = 0 (x = 8..10, y = 1..3)
        for (int x = 8; x <= 10; x++) {
            for (int y = 1; y <= 3; y++) {
                level.setBlock(base.offset(x, y, 0), air, Block.UPDATE_CLIENTS);
            }
            level.setBlock(base.offset(x, 4, 0), lightBlueConcrete, Block.UPDATE_CLIENTS);
        }
        for (int y = 1; y <= 4; y++) {
            level.setBlock(base.offset(7, y, 0), lightBlueConcrete, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(11, y, 0), lightBlueConcrete, Block.UPDATE_CLIENTS);
        }
        level.setBlock(base.offset(9, 5, 0), seaLantern, Block.UPDATE_CLIENTS);

        // Left side stalls (x = 3..6) at z = 3..6, 8..11, 13..16
        int[] partitionZ = {3, 7, 12, 16};
        for (int pz : partitionZ) {
            for (int x = 3; x <= 6; x++) {
                for (int y = 1; y <= 3; y++) {
                    level.setBlock(base.offset(x, y, pz), andesite, Block.UPDATE_CLIENTS);
                }
            }
        }
        int[] stallCentersZ = {5, 10, 15};
        for (int sz : stallCentersZ) {
            // Front divider leaving 1-block doorway at sz
            for (int y = 1; y <= 3; y++) {
                level.setBlock(base.offset(6, y, sz - 1), andesite, Block.UPDATE_CLIENTS);
            }
            // Toilet: white tank + flush button + quartz seat
            level.setBlock(base.offset(3, 1, sz), whiteConcrete, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(3, 2, sz), whiteConcrete, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(4, 2, sz), Blocks.STONE_BUTTON.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(4, 1, sz),
                Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
        }

        // Right side sinks & mirrors (x = 15, z = 4..14)
        for (int z = 4; z <= 14; z++) {
            level.setBlock(base.offset(15, 1, z), andesite, Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(15, 3, z), Blocks.LIGHT_BLUE_STAINED_GLASS_PANE.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(15, 4, z), Blocks.LIGHT_BLUE_STAINED_GLASS_PANE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        int[] sinkZ = {5, 9, 13};
        for (int sz : sinkZ) {
            level.setBlock(base.offset(15, 1, sz),
                Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3), Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(15, 2, sz),
                Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, Direction.WEST), Block.UPDATE_CLIENTS);
        }

        // Back wall details (z = 18)
        level.setBlock(base.offset(13, 1, 18), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(11, 2, 18), whiteConcrete, Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(11, 2, 17), Blocks.STONE_BUTTON.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void sealBathroomDoor(ServerLevel level, ChaseSession session) {
        BlockPos base = session.origin.offset(0, 0, TOTAL_CORRIDOR_SEGMENTS * session.strideZ);
        BlockState doorBlock = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        for (int x = 8; x <= 10; x++) {
            for (int y = 1; y <= 3; y++) {
                level.setBlock(base.offset(x, y, 0), doorBlock, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void cleanupSession(MinecraftServer server, ChaseSession session) {
        ServerLevel level = server.getLevel(session.dimension);
        if (level != null) {
            if (session.mouthUuid != null) {
                Entity e = level.getEntity(session.mouthUuid);
                if (e != null) {
                    e.discard();
                }
            }
            discardFallingObstacles(level, session);
        }
        ServerPlayer player = server.getPlayerList().getPlayer(session.playerUuid);
        if (player != null) {
            player.removeEffect(MobEffects.MOVEMENT_SPEED);
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
            player.removeEffect(MobEffects.DARKNESS);
            player.removeEffect(UnknownIdentityEffects.UNKNOWN_IDENTITY);
        }
    }

    private static final class ChaseSession {
        final UUID playerUuid;
        final ResourceKey<Level> dimension;
        final BlockPos origin;
        final BlockPos startMarker;
        final BlockPos endMarker;
        final int strideZ;
        final int width;
        final int height;
        UUID mouthUuid;
        int oldestSegment;
        int furthestSegment;
        int biteCooldown;
        int ticks;
        boolean bathroomPlaced;
        int obstacleCooldown = 15;
        int lastObstacleLane = -1;
        boolean bathroomCutsceneStarted;
        final List<UUID> fallingObstacles = new ArrayList<>();

        ChaseSession(UUID playerUuid, ResourceKey<Level> dimension, BlockPos origin,
                     BlockPos startMarker, BlockPos endMarker, int strideZ, int width, int height) {
            this.playerUuid = playerUuid;
            this.dimension = dimension;
            this.origin = origin;
            this.startMarker = startMarker;
            this.endMarker = endMarker;
            this.strideZ = strideZ;
            this.width = width;
            this.height = height;
        }
    }
}
