package ladysnake.mouthminigame.mixin;

import ladysnake.mouthminigame.common.castle.CastleFurniture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureTemplate.class)
abstract class StructureTemplateMixin {
    @Inject(method = "placeInWorld", at = @At("HEAD"))
    private void kingsrequiem$enableOptionalBlocks(
        ServerLevelAccessor level, BlockPos origin, BlockPos pivot, StructurePlaceSettings settings,
        RandomSource random, int flags, CallbackInfoReturnable<Boolean> callback
    ) {
        CastleFurniture.addToPlacement(settings);
    }
}
