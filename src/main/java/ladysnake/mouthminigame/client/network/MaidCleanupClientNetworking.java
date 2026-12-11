package ladysnake.mouthminigame.client.network;

import ladysnake.mouthminigame.client.compat.PixelGoreClientCompat;
import ladysnake.mouthminigame.common.network.MaidCleanupPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Receives maid cleanup pulses and removes local PixelGore blood visuals. */
public final class MaidCleanupClientNetworking {
    private MaidCleanupClientNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        event.registrar("1.0.0").playToClient(
            MaidCleanupPayload.TYPE,
            MaidCleanupPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.level == null) return;
                PixelGoreClientCompat.cleanArea(
                    minecraft.level,
                    new Vec3(payload.x(), payload.y(), payload.z()),
                    payload.radius()
                );
            })
        );
    }
}