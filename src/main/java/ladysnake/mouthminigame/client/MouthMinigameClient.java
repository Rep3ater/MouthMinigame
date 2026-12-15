package ladysnake.mouthminigame.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import ladysnake.mouthminigame.MouthMinigameMod;
import ladysnake.mouthminigame.client.castle.MaidCleanupClientNetworking;
import ladysnake.mouthminigame.client.castle.CastleScreen;
import ladysnake.mouthminigame.client.chase.MouthChaseClientEffects;
import ladysnake.mouthminigame.client.cutscene.CutsceneClientNetworking;
import ladysnake.mouthminigame.client.dialogue.DialogueScreen;
import ladysnake.mouthminigame.client.drunk.DrunkClientEffects;
import ladysnake.mouthminigame.client.drunk.DrunkShaderRenderer;
import ladysnake.mouthminigame.client.drunk.VodkaShotClientNetworking;
import ladysnake.mouthminigame.client.identity.UnknownIdentityClientNetworking;
import ladysnake.mouthminigame.client.quiz.PaperClientNetworking;
import ladysnake.mouthminigame.client.render.entity.AsmodayRenderer;
import ladysnake.mouthminigame.client.render.entity.DialogueNpcRenderer;
import ladysnake.mouthminigame.client.render.entity.MouthRenderer;
import ladysnake.mouthminigame.client.render.entity.PaperEntityRenderer;
import ladysnake.mouthminigame.client.render.entity.PvpPlayerRenderer;
import ladysnake.mouthminigame.client.render.entity.SlidingShotRenderer;
import ladysnake.mouthminigame.client.wake.BlockWakeHandler;
import ladysnake.mouthminigame.client.wake.BlockWakeRenderer;
import ladysnake.mouthminigame.common.asmoday.AsmodayRevealPayload;
import ladysnake.mouthminigame.common.castle.MaidCleanupNetworking;
import ladysnake.mouthminigame.common.castle.CastleManagement;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.drunk.VodkaShotNetworking;
import ladysnake.mouthminigame.common.entity.AsmodayEntity;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.block.RawConcreteBlock;
import net.minecraft.world.item.component.DyedItemColor;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.item.MouthItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public final class MouthMinigameClient {
    private static final Map<UUID, Long> LAST_ASMODAY_REVEAL = new HashMap<>();
    private static ClientLevel revealLevel;

    private MouthMinigameClient() {}

    private static void onBlockColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, layer) ->
            level != null && pos != null && level.getBlockEntity(pos) instanceof RawConcreteBlock.Tint tint
                ? tint.rgb() : RawConcreteBlock.DEFAULT_COLOR, MouthBlocks.RAW_CONCRETE.get());
    }

    private static void onItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> DyedItemColor.getOrDefault(stack, RawConcreteBlock.DEFAULT_COLOR),
            MouthBlocks.RAW_CONCRETE_ITEM.get());
    }

    public static void init(IEventBus modEventBus) {
        DialogueNetworking.setClientHandler(DialogueScreen::receive);
        VodkaShotNetworking.setClientHandler(VodkaShotClientNetworking::handle);
        MaidCleanupNetworking.setClientHandler(MaidCleanupClientNetworking::handle);
        CastleManagement.setClientHandler(CastleScreen::receive);
        modEventBus.addListener(MouthMinigameClient::onClientSetup);
        modEventBus.addListener(UnknownIdentityClientNetworking::registerPayloadHandlers);
        modEventBus.addListener(PaperClientNetworking::registerPayloadHandlers);
        modEventBus.addListener(CutsceneClientNetworking::registerPayloadHandlers);
        modEventBus.addListener(MouthMinigameClient::onRegisterRenderers);
        modEventBus.addListener(MouthMinigameClient::onBlockColors);
        modEventBus.addListener(MouthMinigameClient::onItemColors);
        NeoForge.EVENT_BUS.addListener(MouthMinigameClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(MouthMinigameClient::onRenderLivingPre);
        NeoForge.EVENT_BUS.addListener(MouthChaseClientEffects::onComputeFov);
        NeoForge.EVENT_BUS.addListener(MouthChaseClientEffects::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(MouthChaseClientEffects::onRenderFog);
        NeoForge.EVENT_BUS.addListener(DrunkClientEffects::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(DrunkClientEffects::onMovementInput);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DrunkClientEffects::onRenderPlayerPre);
        NeoForge.EVENT_BUS.addListener(DrunkClientEffects::onRenderPlayerPost);
        NeoForge.EVENT_BUS.addListener(DrunkShaderRenderer::onRenderGuiPre);
        NeoForge.EVENT_BUS.addListener(DialogueScreen::hideHud);
        NeoForge.EVENT_BUS.addListener(BlockWakeRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearClientEffects::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(BlockWakeHandler::onLogout);
        modEventBus.addListener(DrunkClientEffects::registerGuiLayers);
        modEventBus.addListener(DrunkShaderRenderer::registerReloadListener);
        VodkaShotNetworking.setLeanClientHandler(DrunkClientEffects::handleRemoteLean);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(
                MouthItems.PURSONS_SHIELD.get(),
                ResourceLocation.withDefaultNamespace("blocking"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack
                    ? 1.0F : 0.0F
            );
            PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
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
            );
        });
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MouthEntities.MOUTH.get(), MouthRenderer::new);
        event.registerEntityRenderer(MouthEntities.PAPER.get(), PaperEntityRenderer::new);
        event.registerEntityRenderer(MouthEntities.BELETH.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/beleth.png")));
        event.registerEntityRenderer(MouthEntities.PURSON.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/purson.png"), false));
        event.registerEntityRenderer(MouthEntities.MAID.get(), ctx -> new DialogueNpcRenderer(ctx, "kai"));
        event.registerEntityRenderer(MouthEntities.FAMILY_CHILD.get(), ctx -> new DialogueNpcRenderer(
            ctx, MouthMinigameMod.id("textures/entity/fresh_moves/maid.png")));
        event.registerEntityRenderer(MouthEntities.BAAL_CITIZEN.get(), ctx -> new DialogueNpcRenderer(
            ctx, MouthMinigameMod.id("textures/entity/fresh_moves/baal_citizen.png")));
        event.registerEntityRenderer(MouthEntities.KNIGHT.get(), ctx -> new DialogueNpcRenderer(ctx, "kai"));
        event.registerEntityRenderer(MouthEntities.BEGGAR.get(), ctx -> new DialogueNpcRenderer(
            ctx, MouthMinigameMod.id("textures/entity/fresh_moves/beggar_1.png"), false));
        event.registerEntityRenderer(MouthEntities.BAAL.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/fresh_moves/guard_baal.png")));
        event.registerEntityRenderer(MouthEntities.THRONE_DEMON.get(), ctx -> new DialogueNpcRenderer(ctx, MouthMinigameMod.id("textures/entity/fresh_moves/demons/asmoday_1.png")));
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

    /**
     * RenderLivingEvent fires only for entities the client renderer actually attempts to draw.
     * The player's own line-of-sight ray excludes entities hidden behind solid blocks.
     */
    private static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof AsmodayEntity asmoday) {
            onAsmodayRendered(asmoday);
        }
    }

    public static void onAsmodayRendered(AsmodayEntity asmoday) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || asmoday.level() != mc.level) return;

        if (revealLevel != mc.level) {
            revealLevel = mc.level;
            LAST_ASMODAY_REVEAL.clear();
        }

        UUID id = asmoday.getUUID();
        long now = mc.level.getGameTime();
        long last = LAST_ASMODAY_REVEAL.getOrDefault(id, Long.MIN_VALUE / 2);

        // Use the active camera rather than the player's body position, so third-person views
        // count too. Check more than one point so a visible head/torso edge still reveals him.
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        Vec3[] targets = {
            asmoday.getEyePosition(),
            asmoday.position().add(0.0D, asmoday.getBbHeight() * 0.5D, 0.0D)
        };
        for (Vec3 target : targets) {
            if (target.subtract(camera).normalize().dot(new Vec3(mc.gameRenderer.getMainCamera().getLookVector())) < 0.35D) continue;
            if (mc.level.clip(new ClipContext(
                camera, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player
            )).getType() == HitResult.Type.MISS) {
                LAST_ASMODAY_REVEAL.put(id, now);
                if (now - last >= 8L) {
                    PacketDistributor.sendToServer(new AsmodayRevealPayload(asmoday.getId()));
                }
                return;
            }
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            LAST_ASMODAY_REVEAL.clear();
            revealLevel = null;
        }
        MouthChaseClientEffects.tick(mc);
        DrunkClientEffects.tick(mc);
        BlockWakeHandler.tick(mc);
        AsmodaysSpearClientEffects.tick(mc);
    }
}
