package ladysnake.mouthminigame;

import ladysnake.mouthminigame.common.block.MouthBlocks;
import ladysnake.mouthminigame.common.command.MouthCommand;
import ladysnake.mouthminigame.common.entity.MouthChaseMinigame;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import ladysnake.mouthminigame.common.asmodeus.AsmodaySequence;
import ladysnake.mouthminigame.common.entity.pvp.AbstractPvpPlayerMob;
import ladysnake.mouthminigame.common.item.MouthItems;
import ladysnake.mouthminigame.common.network.PaperNetworking;
import ladysnake.mouthminigame.common.network.CutsceneNetworking;
import ladysnake.mouthminigame.common.network.VodkaShotNetworking;
import ladysnake.mouthminigame.common.cutscene.Cutscene;
import ladysnake.mouthminigame.common.effect.UnknownIdentityEffects;
import ladysnake.mouthminigame.common.network.UnknownIdentityNetworking;
import ladysnake.mouthminigame.common.network.UnknownIdentitySync;
import ladysnake.mouthminigame.common.sound.MouthSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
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
    public static final String MOD_ID = "mouthminigame";

    public MouthMinigameMod(IEventBus modEventBus) {
        MouthBlocks.BLOCKS.register(modEventBus);
        MouthBlocks.ITEMS.register(modEventBus);
        MouthItems.ITEMS.register(modEventBus);
        MouthEntities.ENTITY_TYPES.register(modEventBus);
        MouthSoundEvents.SOUND_EVENTS.register(modEventBus);
        UnknownIdentityEffects.MOB_EFFECTS.register(modEventBus);
        modEventBus.addListener(UnknownIdentityNetworking::registerPayloadHandlers);
        // Register vodka-shot networking on integrated and dedicated servers.
        modEventBus.addListener(VodkaShotNetworking::registerPayloadHandlers);
        if (FMLEnvironment.dist.isDedicatedServer()) {
            modEventBus.addListener(PaperNetworking::registerPayloadHandlers);
            modEventBus.addListener(CutsceneNetworking::registerPayloadHandlers);
        }

        modEventBus.addListener(MouthMinigameMod::onBuildCreativeTab);
        modEventBus.addListener(MouthMinigameMod::onEntityAttributes);

        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onServerTick);
        NeoForge.EVENT_BUS.addListener(MouthMinigameMod::onRegisterCommands);
        UnknownIdentitySync.register();

        if (FMLEnvironment.dist.isClient()) {
            MouthMinigameClient.init(modEventBus);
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
            event.accept(MouthBlocks.UPSIDE_DOWN_IRON_DOOR_ITEM.get());
            event.accept(MouthBlocks.VODKA_SHOT_ITEM.get());
        } else if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(MouthBlocks.BULL_DEMON_SPAWN_EGG.get());
            event.accept(MouthBlocks.SWORD_SHIELD_SPAWN_EGG.get());
            event.accept(MouthBlocks.MACE_PVPER_SPAWN_EGG.get());
        }
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(MouthEntities.BULL_DEMON.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
        event.put(MouthEntities.SWORD_SHIELD.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
        event.put(MouthEntities.MACE_PVPER.get(), AbstractPvpPlayerMob.createBasePvpAttributes().build());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        VodkaShotNetworking.tick(event.getServer());
        Cutscene.tick(event.getServer());
        MouthChaseMinigame.tick(event.getServer());
        AsmodaySequence.tick(event.getServer());
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(MouthCommand.mouthCommand());
        event.getDispatcher().register(MouthCommand.asmodaeCommand());
    }
}
