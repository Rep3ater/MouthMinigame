package ladysnake.mouthminigame;

import ladysnake.mouthminigame.client.MouthMinigameClient;
import ladysnake.mouthminigame.common.asmoday.AsmodayArtifacts;
import ladysnake.mouthminigame.common.asmoday.AsmodayRevealNetworking;
import ladysnake.mouthminigame.common.asmoday.AsmodaySequence;
import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.castle.CastleCommand;
import ladysnake.mouthminigame.common.castle.KingsRequiemDebugCommand;
import ladysnake.mouthminigame.common.castle.CastleManagement;
import ladysnake.mouthminigame.common.castle.CastleStructure;
import ladysnake.mouthminigame.common.castle.DialogueNpc;
import ladysnake.mouthminigame.common.castle.MaidCleanupNetworking;
import ladysnake.mouthminigame.common.chase.MouthChaseMinigame;
import ladysnake.mouthminigame.common.command.LingoCommand;
import ladysnake.mouthminigame.common.command.MouthCommand;
import ladysnake.mouthminigame.common.compat.PixelGoreCompat;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.cutscene.CutsceneNetworking;
import ladysnake.mouthminigame.common.dialogue.DialogueNetworking;
import ladysnake.mouthminigame.common.dialogue.LingoDictionary;
import ladysnake.mouthminigame.common.drunk.DrunkHandler;
import ladysnake.mouthminigame.common.drunk.VodkaShotNetworking;
import ladysnake.mouthminigame.common.effect.MouthPotions;
import ladysnake.mouthminigame.common.entity.BeggarEntity;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.entity.PursonEntity;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import ladysnake.mouthminigame.common.identity.UnknownIdentityEffects;
import ladysnake.mouthminigame.common.identity.UnknownIdentityNetworking;
import ladysnake.mouthminigame.common.identity.UnknownIdentitySync;
import ladysnake.mouthminigame.common.item.AsmodaysSpearMomentum;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.quiz.PaperNetworking;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(MouthMinigameMod.MOD_ID)
public final class MouthMinigameMod {
    public static final String MOD_ID = "kingsrequiem";

    public MouthMinigameMod(IEventBus modEventBus) {
        aliasLegacyIds(MouthBlocks.BLOCKS, MouthBlocks.ITEMS, MouthItems.ITEMS, MouthEntities.ENTITY_TYPES,
            MouthSoundEvents.SOUND_EVENTS, UnknownIdentityEffects.MOB_EFFECTS,
            MouthPotions.POTIONS);
        modEventBus.addListener(DialogueNetworking::register);
        MouthBlocks.BLOCKS.register(modEventBus);
        ladysnake.mouthminigame.common.block.RawConcreteBlock.BLOCK_ENTITIES.register(modEventBus);
        MouthBlocks.ITEMS.register(modEventBus);
        MouthItems.ITEMS.register(modEventBus);
        MouthEntities.ENTITY_TYPES.register(modEventBus);
        MouthSoundEvents.SOUND_EVENTS.register(modEventBus);
        CastleStructure.register(modEventBus);
        UnknownIdentityEffects.MOB_EFFECTS.register(modEventBus);
        MouthPotions.POTIONS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(MouthPotions::registerBrewing);
        modEventBus.addListener(UnknownIdentityNetworking::registerPayloadHandlers);
        modEventBus.addListener(AsmodayRevealNetworking::registerPayloadHandlers);
        // Register vodka-shot networking on integrated and dedicated servers.
        modEventBus.addListener(VodkaShotNetworking::registerPayloadHandlers);
        modEventBus.addListener(MaidCleanupNetworking::registerPayloadHandlers);
        modEventBus.addListener(CastleManagement::register);
        if (FMLEnvironment.dist.isDedicatedServer()) {
            modEventBus.addListener(PaperNetworking::registerPayloadHandlers);
            modEventBus.addListener(CutsceneNetworking::registerPayloadHandlers);
        }

        modEventBus.addListener(MouthMinigameMod::onBuildCreativeTab);
        modEventBus.addListener(MouthMinigameMod::onEntityAttributes);

        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onServerTick);
        NeoForge.EVENT_BUS.addListener(ladysnake.mouthminigame.common.castle.PursonUprising::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(DialogueNetworking::rememberInjury);
        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(AsmodayArtifacts::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(PixelGoreCompat::onLivingDamagePre);
        NeoForge.EVENT_BUS.addListener(PixelGoreCompat::onRemainsJoin);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(AsmodaysSpearMomentum::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(LingoDictionary::onLogin);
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
            event.accept(MouthBlocks.RAW_CONCRETE_ITEM.get());
            MouthBlocks.ART_POSTERS.forEach(poster -> event.accept(poster.item().get()));
            event.accept(MouthBlocks.FLOOR_ITEM.get());
            event.accept(MouthBlocks.WALL_ITEM.get());
            event.accept(MouthBlocks.TOP_WALL_ITEM.get());
            event.accept(MouthBlocks.CEILING_ITEM.get());
            event.accept(MouthBlocks.CRISTAL_BALL_ITEM.get());
            event.accept(MouthBlocks.PARTY_CARPET_ITEM.get());
            event.accept(MouthBlocks.UPSIDE_DOWN_IRON_DOOR_ITEM.get());
            event.accept(MouthBlocks.VODKA_SHOT_ITEM.get());
            event.accept(MouthBlocks.RIPPLE_FLOOR_ITEM.get());
            event.accept(MouthBlocks.CARDBOARD_BED_ITEM.get());
            event.accept(MouthBlocks.CARDBOARD_BOX_PILE_ITEM.get());
            event.accept(MouthBlocks.BEGGAR_TIN_CUP_ITEM.get());
            event.accept(MouthBlocks.BEGGAR_SIGN_ITEM.get());
            event.accept(MouthBlocks.TRASH_BAG_PILE_ITEM.get());
            event.accept(MouthBlocks.BURN_BARREL_ITEM.get());
            event.accept(MouthBlocks.DIRTY_MATTRESS_ITEM.get());
            event.accept(MouthBlocks.BROKEN_SHOPPING_CART_ITEM.get());
            event.accept(MouthBlocks.SCRAP_TARP_SHELTER_ITEM.get());
            event.accept(MouthBlocks.LITTER_SCATTER_ITEM.get());
            event.accept(MouthBlocks.EVICTION_NOTICE_BOARD_ITEM.get());
            event.accept(MouthBlocks.MILK_CRATE_SEAT_ITEM.get());
            event.accept(MouthBlocks.STAINED_CONCRETE_ITEM.get());
            event.accept(MouthBlocks.CRACKED_SLUM_CONCRETE_ITEM.get());
            event.accept(MouthBlocks.EXPOSED_BAIANO_BRICK_ITEM.get());
            event.accept(MouthBlocks.CORRUGATED_ZINC_BLOCK_ITEM.get());
            event.accept(MouthBlocks.PIXACAO_GRAFFITI_ITEM.get());
            event.accept(MouthBlocks.STREET_GRIME_DECAL_ITEM.get());
            event.accept(MouthBlocks.POSTER_LAMBE_DECAL_ITEM.get());
            event.accept(MouthBlocks.SEWER_GRATE_DECAL_ITEM.get());
            event.accept(MouthBlocks.TANGLED_WIRES_ITEM.get());
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(MouthItems.BAALS_MACE.get());
            event.accept(MouthItems.ASMODAYS_SPEAR.get());
            event.accept(MouthItems.PURSONS_SWORD.get());
            event.accept(MouthItems.PURSONS_SHIELD.get());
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
            event.accept(MouthBlocks.BEGGAR_SPAWN_EGG.get());
            event.accept(MouthBlocks.BULL_DEMON_SPAWN_EGG.get());
            event.accept(MouthBlocks.SWORD_SHIELD_SPAWN_EGG.get());
            event.accept(MouthBlocks.MACE_PVPER_SPAWN_EGG.get());
        }
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(MouthEntities.ASMODAY.get(), DialogueNpc.createCombatAttributes()
            .add(Attributes.MAX_HEALTH, 666.0D)
            // Asmoday's spear adds +6, for 40 damage per full-strength hit.
            .add(Attributes.ATTACK_DAMAGE, 34.0D)
            .add(Attributes.FOLLOW_RANGE, 48.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.18D)
            .build());
        event.put(MouthEntities.BELETH.get(), DialogueNpc.createCombatAttributes().build());
        event.put(MouthEntities.BAAL.get(), DialogueNpc.createCombatAttributes().build());
        event.put(MouthEntities.PURSON.get(), PursonEntity.createPursonAttributes().build());
        event.put(MouthEntities.BAAL_CITIZEN.get(), DialogueNpc.createCombatAttributes()
            .add(Attributes.MOVEMENT_SPEED, 0.23D)
            .build());
        event.put(MouthEntities.MAID.get(), DialogueNpc.createCombatAttributes()
            .add(Attributes.MOVEMENT_SPEED, 0.10D)
            .build());
        event.put(MouthEntities.THRONE_DEMON.get(), DialogueNpc.createCombatAttributes().build());
        event.put(MouthEntities.FAMILY_CHILD.get(), DialogueNpc.createCombatAttributes()
            .add(Attributes.MAX_HEALTH, 12.0D)
            .add(Attributes.ATTACK_DAMAGE, 1.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.19D)
            .build());
        event.put(MouthEntities.KNIGHT.get(), DialogueNpc.createCombatAttributes()
            .add(Attributes.MAX_HEALTH, 28.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.28D)
            .add(Attributes.ATTACK_DAMAGE, 6.0D)
            .add(Attributes.FOLLOW_RANGE, 24.0D)
            .build());
        event.put(MouthEntities.BEGGAR.get(), BeggarEntity.createBeggarAttributes().build());
        event.put(MouthEntities.BULL_DEMON.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
        event.put(MouthEntities.SWORD_SHIELD.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
        event.put(MouthEntities.MACE_PVPER.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        DialogueNetworking.tick(event.getServer());
        VodkaShotNetworking.tick(event.getServer());
        DrunkHandler.tick(event.getServer());
        Cutscene.tick(event.getServer());
        MouthChaseMinigame.tick(event.getServer());
        AsmodaySequence.tick(event.getServer());
    }

    private static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DialogueNetworking.onLogout(player);
            AsmodaySequence.onLogout(player);
            MouthChaseMinigame.stopQuietly(player);
            Cutscene.clear(player);
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(AsmodayArtifacts.resetCommand());
        event.getDispatcher().register(CastleCommand.command());
        event.getDispatcher().register(ladysnake.mouthminigame.common.entity.MuggerCommand.command());
        event.getDispatcher().register(KingsRequiemDebugCommand.command());
        event.getDispatcher().register(LingoCommand.command());
        event.getDispatcher().register(MouthCommand.mouthCommand());
        event.getDispatcher().register(MouthCommand.asmodaeCommand());
        event.getDispatcher().register(MouthCommand.asmodayDecisionCommand());
    }
}
