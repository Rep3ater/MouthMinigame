package ladysnake.mouthminigame.client.wake;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import ladysnake.mouthminigame.common.wake.WakeSurfaceProperties;
import ladysnake.mouthminigame.common.wake.WakeSurfaceResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client-side manager that detects entity movement/falls over wake-reactive blocks,
 * steps the 2D wave simulation across connected blocks, and updates the GPU atlas.
 */
public final class BlockWakeHandler {
    private static final int MAX_FLOOD_DISTANCE = 3;
    private static final int MAX_TRAIL_STEPS = 96;
    private static final Direction[] HORIZONTAL = {
        Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private static final Long2ObjectMap<BlockWakeNode> NODES = new Long2ObjectOpenHashMap<>();
    private static final Map<Integer, EntityWakeState> ENTITY_STATES = new HashMap<>();
    private static final BlockWakeAtlas ATLAS = new BlockWakeAtlas();
    private static ClientLevel activeLevel;
    private static long tickCounter;

    private BlockWakeHandler() {}

    static Collection<BlockWakeNode> activeNodes() {
        return NODES.values();
    }

    static BlockWakeAtlas atlas() {
        return ATLAS;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) {
            if (mc.level == null && activeLevel != null) clear();
            return;
        }
        if (activeLevel != mc.level) {
            clear();
            activeLevel = mc.level;
        }

        tickCounter++;
        sampleEntities(mc.level);
        stepSimulation(mc.level);
    }

    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    public static void clear() {
        NODES.clear();
        ENTITY_STATES.clear();
        ATLAS.resetAll();
        activeLevel = null;
    }

    private static void sampleEntities(ClientLevel level) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        Set<Integer> touchedYs = new HashSet<>(2);

        for (Entity entity : level.entitiesForRendering()) {
            if (entity.isRemoved() || entity.isSpectator()) continue;

            EntityWakeState state = ENTITY_STATES.computeIfAbsent(entity.getId(), id -> new EntityWakeState());
            state.seenTick = tickCounter;

            AABB box = entity.getBoundingBox();
            int minX = Mth.floor(box.minX + 0.05D);
            int maxX = Mth.floor(box.maxX - 0.05D);
            int minZ = Mth.floor(box.minZ + 0.05D);
            int maxZ = Mth.floor(box.maxZ - 0.05D);
            int minY = Mth.floor(box.minY - 0.15D);
            int maxY = Mth.floor(box.minY + 0.35D);

            touchedYs.clear();
            WakeSurfaceProperties primaryProps = null;

            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        cursor.set(x, y, z);
                        WakeSurfaceProperties props = WakeSurfaceResolver.resolve(level, cursor, level.getBlockState(cursor));
                        if (props == null) continue;
                        double surfaceY = y + props.surfaceHeight();
                        if (box.minY <= surfaceY + 0.30D && box.maxY >= surfaceY - 0.50D) {
                            touchedYs.add(y);
                            if (primaryProps == null) primaryProps = props;
                        }
                    }
                }
            }

            boolean onSurface = !touchedYs.isEmpty();
            if (onSurface) {
                boolean landingSplash = (!state.wasOnSurface && (state.lastDeltaY < -0.12D || state.lastFallDistance > 0.25F))
                    || (entity.onGround() && !state.wasOnGround && state.lastFallDistance > 0.25F);

                if (landingSplash && primaryProps.splashOnFall()) {
                    float impact = Mth.clamp(
                        (float) Math.max(-state.lastDeltaY * 3.0D, Math.sqrt(Math.max(0.25F, state.lastFallDistance))) * 3.5F,
                        2.5F,
                        14.0F
                    );
                    for (int y : touchedYs) {
                        placeFallSplash(level, box, y, impact);
                    }
                }

                if (state.hasLastPos) {
                    double dx = entity.getX() - state.lastX;
                    double dz = entity.getZ() - state.lastZ;
                    double distSq = dx * dx + dz * dz;
                    if (distSq > 0.015D * 0.015D && distSq < 16.0D) {
                        float speed = (float) Math.sqrt(distSq);
                        for (int y : touchedYs) {
                            placeWakeTrail(level, state.lastX, state.lastZ, entity.getX(), entity.getZ(), y, entity.getBbWidth(), speed);
                        }
                    }
                }
            }

            state.wasOnSurface = onSurface;
            state.wasOnGround = entity.onGround();
            state.lastX = entity.getX();
            state.lastZ = entity.getZ();
            state.hasLastPos = true;
            state.lastDeltaY = entity.getDeltaMovement().y;
            state.lastFallDistance = entity.fallDistance;
        }

        ENTITY_STATES.entrySet().removeIf(entry -> entry.getValue().seenTick != tickCounter);
    }

    private static void placeFallSplash(ClientLevel level, AABB box, int surfaceY, float strength) {
        double cx = (box.minX + box.maxX) * 0.5D;
        double cz = (box.minZ + box.maxZ) * 0.5D;
        float radiusBlocks = Mth.clamp((float) Math.max(box.getXsize(), box.getZsize()) * 0.65F, 0.35F, 1.25F);
        float radiusTexels = radiusBlocks * WakeSimulation.RES;

        int minX = Mth.floor(cx - radiusBlocks);
        int maxX = Mth.floor(cx + radiusBlocks);
        int minZ = Mth.floor(cz - radiusBlocks);
        int maxZ = Mth.floor(cz + radiusBlocks);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                pos.set(bx, surfaceY, bz);
                WakeSurfaceProperties props = WakeSurfaceResolver.resolve(level, pos, level.getBlockState(pos));
                if (props == null || !props.splashOnFall()) continue;

                BlockWakeNode node = getOrCreateNode(pos, props, 0);
                if (node == null) continue;
                node.revive();
                float localX = (float) (cx - bx);
                float localZ = (float) (cz - bz);
                node.simulation().addDiscImpulse(localX, localZ, radiusTexels, strength * props.waveStrength());
            }
        }
    }

    private static void placeWakeTrail(ClientLevel level, double x0, double z0, double x1, double z1,
                                       int surfaceY, float entityWidth, float speed) {
        int tx0 = Mth.floor(x0 * WakeSimulation.RES);
        int tz0 = Mth.floor(z0 * WakeSimulation.RES);
        int tx1 = Mth.floor(x1 * WakeSimulation.RES);
        int tz1 = Mth.floor(z1 * WakeSimulation.RES);

        int radiusTexels = Mth.clamp(Math.round(entityWidth * 3.5F), 1, 5);
        float impulse = -Mth.clamp(speed * 11.0F, 1.8F, 9.0F);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        int dx = Math.abs(tx1 - tx0);
        int dz = Math.abs(tz1 - tz0);
        int sx = tx0 < tx1 ? 1 : -1;
        int sz = tz0 < tz1 ? 1 : -1;
        int err = dx - dz;
        int x = tx0;
        int z = tz0;
        int steps = 0;

        while (steps++ < MAX_TRAIL_STEPS) {
            for (int ox = -radiusTexels; ox <= radiusTexels; ox++) {
                for (int oz = -radiusTexels; oz <= radiusTexels; oz++) {
                    if (ox * ox + oz * oz > radiusTexels * radiusTexels) continue;
                    int gx = x + ox;
                    int gz = z + oz;
                    int bx = Math.floorDiv(gx, WakeSimulation.RES);
                    int bz = Math.floorDiv(gz, WakeSimulation.RES);
                    pos.set(bx, surfaceY, bz);
                    WakeSurfaceProperties props = WakeSurfaceResolver.resolve(level, pos, level.getBlockState(pos));
                    if (props == null || !props.rippleOnMove()) continue;

                    BlockWakeNode node = getOrCreateNode(pos, props, 0);
                    if (node == null) continue;
                    node.revive();
                    node.simulation().addImpulse(
                        Math.floorMod(gx, WakeSimulation.RES),
                        Math.floorMod(gz, WakeSimulation.RES),
                        impulse * props.waveStrength()
                    );
                }
            }

            if (x == tx1 && z == tz1) break;
            int e2 = 2 * err;
            if (e2 > -dz) {
                err -= dz;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                z += sz;
            }
        }
    }

    private static void stepSimulation(ClientLevel level) {
        if (NODES.isEmpty()) return;

        List<BlockWakeNode> floodCandidates = null;
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();

        for (BlockWakeNode node : NODES.values()) {
            BlockPos pos = node.pos();
            node.north = NODES.get(BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ() - 1));
            node.south = NODES.get(BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ() + 1));
            node.east = NODES.get(BlockPos.asLong(pos.getX() + 1, pos.getY(), pos.getZ()));
            node.west = NODES.get(BlockPos.asLong(pos.getX() - 1, pos.getY(), pos.getZ()));

            if (node.age() >= BlockWakeNode.FLOOD_FILL_DELAY && node.floodFillLevel() < MAX_FLOOD_DISTANCE) {
                for (Direction dir : HORIZONTAL) {
                    neighborPos.setWithOffset(pos, dir);
                    if (!NODES.containsKey(neighborPos.asLong())) {
                        WakeSurfaceProperties props = WakeSurfaceResolver.resolve(level, neighborPos, level.getBlockState(neighborPos));
                        if (props != null) {
                            if (floodCandidates == null) floodCandidates = new ArrayList<>();
                            floodCandidates.add(new BlockWakeNode(neighborPos, props, -1, node.floodFillLevel() + 1));
                        }
                    }
                }
            }
        }

        if (floodCandidates != null) {
            for (BlockWakeNode candidate : floodCandidates) {
                getOrCreateNode(candidate.pos(), candidate.properties(), candidate.floodFillLevel());
            }
            for (BlockWakeNode node : NODES.values()) {
                BlockPos pos = node.pos();
                node.north = NODES.get(BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ() - 1));
                node.south = NODES.get(BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ() + 1));
                node.east = NODES.get(BlockPos.asLong(pos.getX() + 1, pos.getY(), pos.getZ()));
                node.west = NODES.get(BlockPos.asLong(pos.getX() - 1, pos.getY(), pos.getZ()));
            }
        }

        for (BlockWakeNode node : NODES.values()) {
            node.copyBorders();
        }

        Iterator<Long2ObjectMap.Entry<BlockWakeNode>> it = NODES.long2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            BlockWakeNode node = it.next().getValue();
            WakeSurfaceProperties liveProps = WakeSurfaceResolver.resolve(level, node.pos(), level.getBlockState(node.pos()));
            if (liveProps == null || !node.tick()) {
                ATLAS.releaseSlot(node.atlasSlot());
                it.remove();
            } else {
                node.updateProperties(liveProps);
                node.writeToAtlas(ATLAS);
            }
        }

        ATLAS.uploadIfDirty();
    }

    @Nullable
    private static BlockWakeNode getOrCreateNode(BlockPos pos, WakeSurfaceProperties props, int floodFillLevel) {
        long key = pos.asLong();
        BlockWakeNode existing = NODES.get(key);
        if (existing != null) {
            existing.updateProperties(props);
            return existing;
        }
        int slot = ATLAS.allocateSlot();
        if (slot < 0) return null;
        BlockWakeNode created = new BlockWakeNode(pos, props, slot, floodFillLevel);
        NODES.put(key, created);
        return created;
    }

    private static final class EntityWakeState {
        long seenTick;
        boolean hasLastPos;
        boolean wasOnSurface;
        boolean wasOnGround;
        double lastX;
        double lastZ;
        double lastDeltaY;
        float lastFallDistance;
    }
}
