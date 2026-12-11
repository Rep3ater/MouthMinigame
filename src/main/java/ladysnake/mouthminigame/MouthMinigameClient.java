package ladysnake.mouthminigame;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import ladysnake.mouthminigame.client.drunk.DrunkClientEffects;
import ladysnake.mouthminigame.client.gui.DialogueScreen;
import ladysnake.mouthminigame.client.render.entity.DialogueNpcRenderer;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.client.drunk.DrunkShaderRenderer;
import ladysnake.mouthminigame.client.render.entity.SlidingShotRenderer;
import ladysnake.mouthminigame.client.network.PaperClientNetworking;
import ladysnake.mouthminigame.client.network.CutsceneClientNetworking;
import ladysnake.mouthminigame.client.render.MouthChaseClientEffects;
import ladysnake.mouthminigame.client.render.entity.MouthRenderer;
import ladysnake.mouthminigame.client.render.entity.PaperEntityRenderer;
import ladysnake.mouthminigame.client.render.entity.PvpPlayerRenderer;
import ladysnake.mouthminigame.client.network.UnknownIdentityClientNetworking;
import ladysnake.mouthminigame.client.render.entity.AsmodayRenderer;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.network.VodkaShotNetworking;
import ladysnake.mouthminigame.client.network.VodkaShotClientNetworking;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class MouthMinigameClient {
    private MouthMinigameClient() {}

    public static void init(IEventBus modEventBus) {
        DialogueNetworking.setClientHandler(DialogueScreen::receive);
        VodkaShotNetworking.setClientHandler(VodkaShotClientNetworking::handle);
        modEventBus.addListener(MouthMinigameClient::onClientSetup);
        modEventBus.addListener(UnknownIdentityClientNetworking::registerPayloadHandlers);
        modEventBus.addListener(PaperClientNetworking::registerPayloadHandlers);
        modEventBus.addListener(CutsceneClientNetworking::registerPayloadHandlers);
        modEventBus.addListener(MouthMinigameClient::onRegisterRenderers);
        NeoForge.EVENT_BUS.addListener(MouthMinigameClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(MouthChaseClientEffects::onComputeFov);
        NeoForge.EVENT_BUS.addListener(MouthChaseClientEffects::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(MouthChaseClientEffects::onRenderFog);
        NeoForge.EVENT_BUS.addListener(DrunkClientEffects::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(DrunkClientEffects::onMovementInput);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, DrunkClientEffects::onRenderPlayerPre);
        NeoForge.EVENT_BUS.addListener(DrunkClientEffects::onRenderPlayerPost);
        NeoForge.EVENT_BUS.addListener(DrunkShaderRenderer::onRenderGuiPre);
        NeoForge.EVENT_BUS.addListener(DialogueScreen::hideHud);
        modEventBus.addListener(DrunkClientEffects::registerGuiLayers);
        modEventBus.addListener(DrunkShaderRenderer::registerReloadListener);
        VodkaShotNetworking.setLeanClientHandler(DrunkClientEffects::handleRemoteLean);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
            MouthMinigameMod.id("vodka_shot_layer"),
            1500,
            player -> {
                PlayerAnimationController controller = new PlayerAnimationController(
                    player,
                    (animationController, state, animationSetter) -> PlayState.STOP
                );

                // PAL defaults to NONE, which leaves the vanilla first-person hand untouched.
                // Render the animated player arm in first person so the drinking motion is visible.
                controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
                controller.setFirstPersonConfiguration(
                    new FirstPersonConfiguration()
                        .setShowRightArm(true)
                        .setShowRightItem(true)
                );
                controller.setFirstPersonFollowsCamera(true);
                controller.setFirstPersonTransitionLength(4);

                return controller;
            }
        ));
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MouthEntities.MOUTH.get(), MouthRenderer::new);
        event.registerEntityRenderer(MouthEntities.PAPER.get(), PaperEntityRenderer::new);
        event.registerEntityRenderer(MouthEntities.BELETH.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/beleth.png")));
        event.registerEntityRenderer(MouthEntities.PURSON.get(), ctx -> new DialogueNpcRenderer(ctx, "kai"));
        event.registerEntityRenderer(MouthEntities.MAID.get(), ctx -> new DialogueNpcRenderer(ctx, "kai"));
        event.registerEntityRenderer(MouthEntities.KNIGHT.get(), ctx -> new DialogueNpcRenderer(ctx, "kai"));
        event.registerEntityRenderer(MouthEntities.THRONE_DEMON.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/pvp/bull_demon.png")));
        event.registerEntityRenderer(MouthEntities.ASMODAY.get(), AsmodayRenderer::new);
        event.registerEntityRenderer(MouthEntities.SLIDING_SHOT.get(), SlidingShotRenderer::new);
        event.registerEntityRenderer(
            MouthEntities.BULL_DEMON.get(),
            ctx -> new PvpPlayerRenderer(ctx, MouthMinigameMod.id("textures/entity/pvp/bull_demon.png"))
        );
        event.registerEntityRenderer(
            MouthEntities.SWORD_SHIELD.get(),
            ctx -> new PvpPlayerRenderer(ctx, MouthMinigameMod.id("textures/entity/pvp/sword_shield.png"))
        );
        event.registerEntityRenderer(
            MouthEntities.MACE_PVPER.get(),
            ctx -> new PvpPlayerRenderer(ctx, MouthMinigameMod.id("textures/entity/pvp/mace_pvper.png"))
        );
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        MouthChaseClientEffects.tick(Minecraft.getInstance());
        DrunkClientEffects.tick(Minecraft.getInstance());
    }
}
