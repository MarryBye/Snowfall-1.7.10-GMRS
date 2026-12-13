package com.marrybye.snowfall.common.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

/**
 * One-way migration for worlds created by the old block-replacing implementation. It puts the stored block back and
 * converts the old snow layer into one layer in the new visual snow map.
 */
public final class SnowLegacyMigration {

    private SnowLegacyMigration() {}

    public static void migrate(World world) {
        if (world.isRemote || world.loadedTileEntityList.isEmpty()) {
            return;
        }
        List<TileEntitySnowCover> legacy = null;
        for (int i = 0; i < world.loadedTileEntityList.size(); i++) {
            Object obj = world.loadedTileEntityList.get(i);
            if (obj instanceof TileEntitySnowCover) {
                if (legacy == null) {
                    legacy = new ArrayList<TileEntitySnowCover>();
                }
                legacy.add((TileEntitySnowCover) obj);
            }
        }
        if (legacy == null) {
            return;
        }
        for (TileEntitySnowCover cover : legacy) {
            int x = cover.xCoord;
            int y = cover.yCoord;
            int z = cover.zCoord;
            Block block = cover.getContainedBlock();
            if (block == null || block == Blocks.air) {
                world.removeTileEntity(x, y, z);
                continue;
            }
            int meta = cover.getContainedMeta();
            int upper = cover.getUpperMeta();
            world.removeTileEntity(x, y, z);
            if (upper >= 0 && world.isAirBlock(x, y + 1, z)) {
                world.setBlock(x, y + 1, z, block, upper, 0);
                world.markBlockForUpdate(x, y + 1, z);
            }
            world.setBlock(x, y, z, block, meta, 3);
            SnowLoggingData.get(world)
                .set(x, y, z, 1);
            SnowLogging.sync(world, x, y, z);
        }
    }
}
