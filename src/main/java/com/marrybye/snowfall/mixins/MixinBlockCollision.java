package com.marrybye.snowfall.mixins;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Gives the fake snow map a real collision box. Without it a player cannot walk up onto several layers of snow lying
 * over a plant, because the plant itself has no collision.
 */
@Mixin(Block.class)
public class MixinBlockCollision {

    @Inject(method = "addCollisionBoxesToList", at = @At("HEAD"))
    private void snowfall$addSnowCollision(World world, int x, int y, int z, AxisAlignedBB mask,
        List<AxisAlignedBB> list, Entity collider, CallbackInfo ci) {
        if (!Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        if (!SnowLogging.canHoldSnow((Block) (Object) this, world.getBlockMetadata(x, y, z))) {
            return;
        }
        int layers = SnowLogging.getLayers(world, x, y, z);
        if (layers <= 0) {
            return;
        }
        Block block = (Block) (Object) this;
        double base = SnowLogging.snowCapOffset(block);
        double height = base > 0.0D ? 0.125D : Math.min(1.0D, layers * 0.125D);
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(x, y + base, z, x + 1.0D, y + base + height, z + 1.0D);
        if (mask.intersectsWith(box)) {
            list.add(box);
        }
    }
}
