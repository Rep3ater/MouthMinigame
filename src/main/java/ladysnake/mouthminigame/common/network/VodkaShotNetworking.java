package ladysnake.mouthminigame.common.network;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import ladysnake.mouthminigame.common.drunk.DrunkHandler;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.NonNullList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.DirectionalPayloadHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class VodkaShotNetworking {
    private static final int EMPTY_GLASS_TICK = 20;
    private static final int ANIMATION_END_TICK = 40;
    private static final Map<UUID, Integer> ACTIVE_DRINKS = new HashMap<>();

    // The dedicated server has no client animation handler. The physical client
    // installs it from MouthMinigameClient before payload registration runs.
    private static volatile Consumer<VodkaShotAnimationPayload> clientHandler = payload -> {};
    private static volatile Consumer<DrunkLeanPayload> leanClientHandler = payload -> {};

    private VodkaShotNetworking() {}

    public static void setClientHandler(Consumer<VodkaShotAnimationPayload> handler) {
        clientHandler = Objects.requireNonNull(handler, "handler");
    }

    public static void setLeanClientHandler(Consumer<DrunkLeanPayload> handler) {
        leanClientHandler = Objects.requireNonNull(handler, "handler");
    }

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        // This is the only registration for this payload on either physical side.
        event.registrar("2.0.0").playToClient(
                VodkaShotAnimationPayload.TYPE,
                VodkaShotAnimationPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> clientHandler.accept(payload))
        ).playToServer(
                DrunkRagdollPayload.TYPE,
                DrunkRagdollPayload.STREAM_CODEC,
                DrunkHandler::handleRagdoll
        ).playBidirectional(
                DrunkLeanPayload.TYPE,
                DrunkLeanPayload.STREAM_CODEC,
                new DirectionalPayloadHandler<>(
                        (payload, context) -> context.enqueueWork(() -> leanClientHandler.accept(payload)),
                        DrunkHandler::handleLean
                )
        );
    }

    public static boolean isDrinking(ServerPlayer player) {
        return ACTIVE_DRINKS.containsKey(player.getUUID());
    }

    public static void playGesture(ServerPlayer player, String animation) {
        if (!isDrinking(player)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player, new VodkaShotAnimationPayload(player.getId(), animation));
        }
    }

    public static void startDrink(ServerPlayer player) {
        UUID playerId = player.getUUID();
        if (ACTIVE_DRINKS.containsKey(playerId)) {
            return;
        }

        ACTIVE_DRINKS.put(playerId, ANIMATION_END_TICK);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                MouthSoundEvents.VODKA_SHOT_DRINK.get(), SoundSource.PLAYERS, 0.8F, 1.1F);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new VodkaShotAnimationPayload(player.getId(), "shot")
        );
    }

    /**
     * Runs on the server thread. At one second the held filled shot becomes an
     * empty glass; the empty glass stays in the player's inventory afterward.
     */
    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Integer>> iterator = ACTIVE_DRINKS.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                // Pause the short animation timer while the player is offline.
                continue;
            }

            int ticksRemaining = entry.getValue() - 1;
            if (ticksRemaining == ANIMATION_END_TICK - EMPTY_GLASS_TICK) {
                turnHeldShotEmpty(player);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        MouthSoundEvents.VODKA_SHOT_GULP.get(), SoundSource.PLAYERS,
                        0.9F, 0.8F + player.getRandom().nextFloat() * 0.2F);
                DrunkHandler.addShot(player);
            }

            if (ticksRemaining <= 0) {
                iterator.remove();
            } else {
                entry.setValue(ticksRemaining);
            }
        }
    }

    private static void turnHeldShotEmpty(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        Item filledGlass = MouthItems.VODKA_SHOT_IN_HAND.get();
        Item emptyGlass = MouthItems.EMPTY_VODKA_SHOT.get();

        boolean replaced;
        if (player.getMainHandItem().is(filledGlass)) {
            // Use the equipment setter for the normal case so tracking clients
            // are told that the visible held glass changed.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(emptyGlass));
            replaced = true;
        } else {
            replaced = replaceOne(inventory.items, filledGlass, emptyGlass)
                    || replaceOne(inventory.offhand, filledGlass, emptyGlass);
        }

        // If the player moved or dropped the temporary glass during the gesture,
        // still award the empty glass rather than silently consuming the table shot.
        if (!replaced) {
            ItemStack emptyStack = new ItemStack(emptyGlass);
            if (!inventory.add(emptyStack)) {
                player.drop(emptyStack, false);
            }
        }

        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
    }

    private static boolean replaceOne(NonNullList<ItemStack> stacks, Item from, Item to) {
        for (int slot = 0; slot < stacks.size(); slot++) {
            ItemStack stack = stacks.get(slot);
            if (stack.is(from)) {
                stacks.set(slot, new ItemStack(to, stack.getCount()));
                return true;
            }
        }
        return false;
    }
}
