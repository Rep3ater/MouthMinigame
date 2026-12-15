package ladysnake.mouthminigame.common.castle;

import java.util.function.Consumer;

import ladysnake.mouthminigame.MouthMinigameMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class CastleManagement {
    private static Consumer<View> clientHandler = view -> {};

    private CastleManagement() {}

    public static void setClientHandler(Consumer<View> handler) {
        clientHandler = handler;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1.0.0");
        registrar.playToClient(View.TYPE, View.CODEC,
            (view, context) -> context.enqueueWork(() -> clientHandler.accept(view)));
        registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) CastleCommand.handle(player, request);
        }));
    }

    static void send(ServerPlayer player, CastleReign.Court court, boolean open, Component feedback) {
        PacketDistributor.sendToPlayer(player, new View(player.level().dimension().location(), court.throne,
            court.rulerName, court.emeralds, court.policy.key, court.color.getName(),
            court.ruler.equals(player.getUUID()) && !player.isSpectator(), open, feedback));
    }

    static void unavailable(ServerPlayer player, Request request, Component feedback) {
        PacketDistributor.sendToPlayer(player, new View(request.dimension, request.throne, "", 0, "", "",
            false, false, feedback));
    }

    public record View(ResourceLocation dimension, BlockPos throne, String ruler, int balance, String policy,
                       String color, boolean editable, boolean open, Component feedback) implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(MouthMinigameMod.id("castle_view"));
        static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
            (buf, view) -> {
                buf.writeResourceLocation(view.dimension);
                buf.writeBlockPos(view.throne);
                buf.writeUtf(view.ruler, 64);
                buf.writeVarInt(view.balance);
                buf.writeUtf(view.policy, 16);
                buf.writeUtf(view.color, 16);
                buf.writeBoolean(view.editable);
                buf.writeBoolean(view.open);
                ComponentSerialization.STREAM_CODEC.encode(buf, view.feedback);
            },
            buf -> new View(buf.readResourceLocation(), buf.readBlockPos(), buf.readUtf(64), buf.readVarInt(),
                buf.readUtf(16), buf.readUtf(16), buf.readBoolean(), buf.readBoolean(),
                ComponentSerialization.STREAM_CODEC.decode(buf))
        );

        @Override
        public Type<View> type() {
            return TYPE;
        }
    }

    public record Request(ResourceLocation dimension, BlockPos throne, String action, String option, int amount)
        implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(MouthMinigameMod.id("castle_action"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
            (buf, request) -> {
                buf.writeResourceLocation(request.dimension);
                buf.writeBlockPos(request.throne);
                buf.writeUtf(request.action, 16);
                buf.writeUtf(request.option, 16);
                buf.writeVarInt(request.amount);
            },
            buf -> new Request(buf.readResourceLocation(), buf.readBlockPos(), buf.readUtf(16), buf.readUtf(16),
                buf.readVarInt())
        );

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }
}
