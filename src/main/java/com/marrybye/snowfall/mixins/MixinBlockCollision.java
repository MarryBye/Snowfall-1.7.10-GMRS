package com.marrybye.snowfall.mixins;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.world.SnowChunkStorage;
import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Gives the fake snow map a real collision box at the world collision query level instead of inside
 * Block.addCollisionBoxesToList. The world methods visit each coordinate exactly once, so fences, panes, walls and
 * stairs that call super several times never add duplicate boxes, and modded blocks that skip super still collide. The
 * whole method is wrapped because optimisation mods such as Hydrogenium cancel it at HEAD, which skips RETURN hooks.
 */
@Mixin(World.class)
public class MixinBlockCollision {

    @WrapMethod(method = "getCollidingBoundingBoxes")
    private List<AxisAlignedBB> snowfall$addSnowCollisions(Entity entity, AxisAlignedBB mask,
        Operation<List<AxisAlignedBB>> original) {
        List<AxisAlignedBB> boxes = original.call(entity, mask);
        snowfall$appendSnowBoxes((World) (Object) this, mask, boxes);
        return boxes;
    }

    @WrapMethod(method = "func_147461_a")
    private List<AxisAlignedBB> snowfall$addSnowCollisionsNoEntity(AxisAlignedBB mask,
        Operation<List<AxisAlignedBB>> original) {
        List<AxisAlignedBB> boxes = original.call(mask);
        snowfall$appendSnowBoxes((World) (Object) this, mask, boxes);
        return boxes;
    }

    /** Looks at the snow map first: most queries touch no snowy chunk and end after one or two map lookups. */
    @Unique
    private static void snowfall$appendSnowBoxes(World world, AxisAlignedBB mask, List<AxisAlignedBB> list) {
        if (mask == null || list == null || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        int minX = MathHelper.floor_double(mask.minX);
        int maxX = MathHelper.floor_double(mask.maxX);
        int minZ = MathHelper.floor_double(mask.minZ);
        int maxZ = MathHelper.floor_double(mask.maxZ);
        int minY = Math.max(0, MathHelper.floor_double(mask.minY));
        int maxY = Math.min(255, MathHelper.floor_double(mask.maxY));
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                SnowChunkStorage.ChunkSnow snow = world.isRemote ? Snowfall.proxy.getClientSnowChunk(chunkX, chunkZ)
                    : SnowChunkStorage.getChunk(world.provider.dimensionId, chunkX, chunkZ);
                if (snow == null || snow.isEmpty() || !world.blockExists(chunkX << 4, 64, chunkZ << 4)) {
                    continue;
                }
                for (int x = Math.max(minX, chunkX << 4); x <= Math.min(maxX, (chunkX << 4) + 15); x++) {
                    for (int z = Math.max(minZ, chunkZ << 4); z <= Math.min(maxZ, (chunkZ << 4) + 15); z++) {
                        for (int y = minY; y <= maxY; y++) {
                            int layers = snow.getLocal(x & 15, y, z & 15);
                            AxisAlignedBB box = layers > 1 ? SnowLogging.getCollisionBox(world, x, y, z, layers) : null;
                            if (box != null && mask.intersectsWith(box)) {
                                list.add(box);
                            }
                        }
                    }
                }
            }
        }
    }
}
