package com.marrybye.snowfall.mixins;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.common.tile.TileEntitySnowCover;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Gives plants, fences, fence gates, doors and anvils a tile entity without replacing them. The snow depth is stored in
 * {@link TileEntitySnowCover}, so the original block keeps all of its behaviour.
 */
@Mixin(Block.class)
public class MixinBlockSnowTile {

    @Inject(method = "hasTileEntity(I)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void snowfall$hasTileEntity(int metadata, CallbackInfoReturnable<Boolean> cir) {
        if (SnowLogging.isSnowloggable((Block) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "createTileEntity", at = @At("HEAD"), cancellable = true, remap = false)
    private void snowfall$createTileEntity(World world, int metadata, CallbackInfoReturnable<TileEntity> cir) {
        if (SnowLogging.isSnowloggable((Block) (Object) this)) {
            cir.setReturnValue(new TileEntitySnowCover());
        }
    }
}
