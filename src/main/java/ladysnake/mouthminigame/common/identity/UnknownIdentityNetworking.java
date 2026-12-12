package ladysnake.mouthminigame.common.identity;

import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class UnknownIdentityNetworking {
    private UnknownIdentityNetworking() {}

    public static void registerPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1.0.0");
        if (FMLEnvironment.dist.isDedicatedServer()) {
            registrar.playToClient(
                UnknownIdentitySyncPayload.TYPE,
                UnknownIdentitySyncPayload.STREAM_CODEC,
                (payload, context) -> {}
            );
        }
    }
}