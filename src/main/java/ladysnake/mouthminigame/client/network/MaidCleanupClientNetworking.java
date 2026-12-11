package ladysnake.mouthminigame.client.network;

import ladysnake.mouthminigame.client.compat.PixelGoreClientCompat;
import ladysnake.mouthminigame.common.network.MaidCleanupPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Client-side implementation for maid cleanup pulses. */
public final class MaidCleanupClientNetworking {
    private MaidCleanupClientNetworking() {}

    public static void handle(MaidCleanupPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        PixelGoreClientCompat.cleanArea(
            minecraft.level,
            new Vec3(payload.x(), payload.y(), payload.z()),
            payload.radius()
        );
    }
}