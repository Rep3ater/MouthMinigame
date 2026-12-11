package ladysnake.mouthminigame;

import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.command.MouthCommand;
import ladysnake.mouthminigame.common.entity.MouthChaseMinigame;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.asmodeus.AsmodaySequence;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.item.AsmodaysSpearMomentum;
import ladysnake.mouthminigame.common.network.PaperNetworking;
import ladysnake.mouthminigame.common.network.CutsceneNetworking;
import ladysnake.mouthminigame.common.network.MaidCleanupNetworking;
import ladysnake.mouthminigame.common.network.VodkaShotNetworking;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.effect.UnknownIdentityEffects;
import ladysnake.mouthminigame.common.network.UnknownIdentityNetworking;
import ladysnake.mouthminigame.common.network.UnknownIdentitySync;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import ladysnake.mouthminigame.common.world.CastleStructure;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(MouthMinigameMod.MOD_ID)
public final class MouthMinigameMod {
    public static final String MOD_ID = "kingsrequiem";

    public MouthMinigameMod(IEventBus modEventBus) {
        aliasLegacyIds(MouthBlocks.BLOCKS, MouthBlocks.ITEMS, MouthItems.ITEMS, MouthEntities.ENTITY_TYPES,
            MouthSoundEvents.SOUND_EVENTS, UnknownIdentityEffects.MOB_EFFECTS,
            ladysnake.mouthminigame.common.effect.MouthPotions.POTIONS);
        modEventBus.addListener(DialogueNetworking::register);
        MouthBlocks.BLOCKS.register(modEventBus);
        MouthBlocks.ITEMS.register(modEventBus);
        MouthItems.ITEMS.register(modEventBus);
        MouthEntities.ENTITY_TYPES.register(modEventBus);
        MouthSoundEvents.SOUND_EVENTS.register(modEventBus);
        CastleStructure.register(modEventBus);
        UnknownIdentityEffects.MOB_EFFECTS.register(modEventBus);
        ladysnake.mouthminigame.common.effect.MouthPotions.POTIONS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(ladysnake.mouthminigame.common.effect.MouthPotions::registerBrewing);
        modEventBus.addListener(UnknownIdentityNetworking::registerPayloadHandlers);
        modEventBus.addListener(ladysnake.mouthminigame.common.network.AsmodayRevealNetworking::registerPayloadHandlers);
        // Register vodka-shot networking on integrated and dedicated servers.
        modEventBus.addListener(VodkaShotNetworking::registerPayloadHandlers);
        modEventBus.addListener(MaidCleanupNetworking::registerPayloadHandlers);
        if (FMLEnvironment.dist.isDedicatedServer()) {
            modEventBus.addListener(PaperNetworking::registerPayloadHandlers);
            modEventBus.addListener(CutsceneNetworking::registerPayloadHandlers);
        }

        modEventBus.addListener(MouthMinigameMod::onBuildCreativeTab);
        modEventBus.addListener(MouthMinigameMod::onEntityAttributes);

        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onServerTick);
        NeoForge.EVENT_BUS.addListener(ladysnake.mouthminigame.common.entity.AsmodayArtifacts::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(ladysnake.mouthminigame.common.dialogue.LingoDictionary::onLogin);
        UnknownIdentitySync.register();

        if (FMLEnvironment.dist.isClient()) {
            MouthMinigameClient.init(modEventBus);
        }
    }

    private static void aliasLegacyIds(DeferredRegister<?>... registers) {
        for (DeferredRegister<?> register : registers) {
            for (var entry : register.getEntries()) {
                ResourceLocation current = entry.getId();
                register.addAlias(ResourceLocation.fromNamespaceAndPath("mouthminigame", current.getPath()), current);
            }
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(MouthBlocks.FLOOR_ITEM.get());
            event.accept(MouthBlocks.WALL_ITEM.get());
            event.accept(MouthBlocks.TOP_WALL_ITEM.get());
            event.accept(MouthBlocks.CEILING_ITEM.get());
            event.accept(MouthBlocks.CRISTAL_BALL_ITEM.get());
            event.accept(MouthBlocks.PARTY_CARPET_ITEM.get());
            event.accept(MouthBlocks.UPSIDE_DOWN_IRON_DOOR_ITEM.get());
            event.accept(MouthBlocks.VODKA_SHOT_ITEM.get());
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(MouthItems.BAALS_MACE.get());
            event.accept(MouthItems.ASMODAYS_SPEAR.get());
            event.accept(MouthItems.LAMBS_SKIN.get());
            event.accept(MouthItems.BULL_EYES.get());
            event.accept(MouthItems.ASMODAY_EYES.get());
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(MouthItems.TRUMPET.get());
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(MouthBlocks.BELETH_SPAWN_EGG.get());
            event.accept(MouthBlocks.PURSON_SPAWN_EGG.get());
            event.accept(MouthBlocks.MAID_SPAWN_EGG.get());
            event.accept(MouthBlocks.KNIGHT_SPAWN_EGG.get());
            event.accept(MouthBlocks.BULL_DEMON_SPAWN_EGG.get());
            event.accept(MouthBlocks.SWORD_SHIELD_SPAWN_EGG.get());
            event.accept(MouthBlocks.MACE_PVPER_SPAWN_EGG.get());
        }
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(MouthEntities.ASMODAY.get(), Mob.createMobAttributes()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 666.0D)
            // Asmoday's spear adds +6, for 40 damage per full-strength hit.
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 34.0D)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE, 48.0D)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.18D)
            .build());
        event.put(MouthEntities.BELETH.get(), Mob.createMobAttributes().build());
        event.put(MouthEntities.BAAL.get(), Mob.createMobAttributes().build());
        event.put(MouthEntities.PURSON.get(), Mob.createMobAttributes().build());
        event.put(MouthEntities.BAAL_CITIZEN.get(), Mob.createMobAttributes()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.23D)
            .build());
        event.put(MouthEntities.MAID.get(), Mob.createMobAttributes()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.10D)
            .build());
        event.put(MouthEntities.THRONE_DEMON.get(), Mob.createMobAttributes().build());
        event.put(MouthEntities.KNIGHT.get(), Mob.createMobAttributes()
            .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 28.0D)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.28D)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 6.0D)
            .add(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE, 24.0D)
            .build());
        event.put(MouthEntities.BULL_DEMON.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
        event.put(MouthEntities.SWORD_SHIELD.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
        event.put(MouthEntities.MACE_PVPER.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        DialogueNetworking.tick(event.getServer());
        VodkaShotNetworking.tick(event.getServer());
        ladysnake.mouthminigame.common.drunk.DrunkHandler.tick(event.getServer());
        Cutscene.tick(event.getServer());
        MouthChaseMinigame.tick(event.getServer());
        AsmodaySequence.tick(event.getServer());
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(ladysnake.mouthminigame.common.command.LingoCommand.command());
        event.getDispatcher().register(MouthCommand.mouthCommand());
        event.getDispatcher().register(MouthCommand.asmodaeCommand());
        event.getDispatcher().register(MouthCommand.asmodayDecisionCommand());
    }
}
