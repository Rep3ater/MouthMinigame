package ladysnake.mouthminigame.mixin.client;

import ladysnake.mouthminigame.client.identity.UnknownIdentityClientState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void mouthminigame$applyUnknownIdentitySkin(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (UnknownIdentityClientState.hasOverride(self)) {
            cir.setReturnValue(UnknownIdentityClientState.resolveOverrideSkin(self, cir.getReturnValue()));
        }
    }
}