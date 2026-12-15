package ladysnake.mouthminigame.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class RawConcreteBlock extends Block implements EntityBlock {
    public static final int DEFAULT_COLOR = 0xA9A5A0;
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "kingsrequiem");
    private static final Supplier<BlockEntityType<Tint>> TYPE = BLOCK_ENTITIES.register(
        "raw_concrete", () -> BlockEntityType.Builder.of(Tint::new, MouthBlocks.RAW_CONCRETE.get()).build(null));

    public RawConcreteBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Tint(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Tint tint) {
            tint.rgb = DyedItemColor.getOrDefault(stack, DEFAULT_COLOR);
            tint.setChanged();
            level.sendBlockUpdated(pos, state, state, UPDATE_CLIENTS);
        }
    }

    public static final class Tint extends BlockEntity {
        private int rgb = DEFAULT_COLOR;

        Tint(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        public int rgb() {
            return rgb;
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            rgb = tag.contains("Color") ? tag.getInt("Color") & 0xFFFFFF : DEFAULT_COLOR;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putInt("Color", rgb);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet,
                                 HolderLookup.Provider registries) {
            super.onDataPacket(connection, packet, registries);
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), UPDATE_CLIENTS);
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder components) {
            super.collectImplicitComponents(components);
            components.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
        }

        @Override
        protected void applyImplicitComponents(DataComponentInput components) {
            super.applyImplicitComponents(components);
            rgb = components.getOrDefault(DataComponents.DYED_COLOR, new DyedItemColor(DEFAULT_COLOR, true)).rgb();
        }

        @Override
        public void removeComponentsFromTag(CompoundTag tag) {
            tag.remove("Color");
        }
    }
}
