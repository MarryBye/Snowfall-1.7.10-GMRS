package com.marrybye.snowfall.mixins;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Gives the fake snow map a real collision box at the world collision query level instead of inside
 * Block.addCollisionBoxesToList. The world methods visit each coordinate exactly once, so fences, panes, walls and
 * stairs that call super several times never add duplicate boxes, and modded blocks that skip super still collide.
 */
@Mixin(World.class)
public class MixinBlockCollision {

    @Inject(method = "getCollidingBoundingBoxes", at = @At("RETURN"))
    private void snowfall$addSnowCollisions(Entity entity, AxisAlignedBB mask,
        CallbackInfoReturnable<List<AxisAlignedBB>> cir) {
        snowfall$appendSnowBoxes((World) (Object) this, mask, cir.getReturnValue());
    }

    @Inject(method = "func_147461_a", at = @At("RETURN"))
    private void snowfall$addSnowCollisionsNoEntity(AxisAlignedBB mask,
        CallbackInfoReturnable<List<AxisAlignedBB>> cir) {
        snowfall$appendSnowBoxes((World) (Object) this, mask, cir.getReturnValue());
    }

    private static void snowfall$appendSnowBoxes(World world, AxisAlignedBB mask, List<AxisAlignedBB> list) {
        if (world == null || mask == null
            || list == null
            || !Config.enabled
            || !Config.snowLogging
            || !Config.realSnowLogging) {
            return;
        }
        int minX = MathHelper.floor_double(mask.minX);
        int maxX = MathHelper.floor_double(mask.maxX + 1.0D);
        int minZ = MathHelper.floor_double(mask.minZ);
        int maxZ = MathHelper.floor_double(mask.maxZ + 1.0D);
        int minY = Math.max(0, MathHelper.floor_double(mask.minY) - 1);
        int maxY = Math.min(255, MathHelper.floor_double(mask.maxY + 1.0D) - 1);
        if (minY > maxY) {
            return;
        }
        for (int x = minX; x < maxX; x++) {
            for (int z = minZ; z < maxZ; z++) {
                if (!world.blockExists(x, 64, z)) {
                    continue;
                }
                for (int y = minY; y <= maxY; y++) {
                    AxisAlignedBB box = SnowLogging.getCollisionBox(world, x, y, z);
                    if (box != null && mask.intersectsWith(box)) {
                        list.add(box);
                    }
                }
            }
        }
    }
}
