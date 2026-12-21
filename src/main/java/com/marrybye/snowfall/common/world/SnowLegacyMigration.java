package com.marrybye.snowfall.common.world;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

/**
 * One-way migration for worlds created by the old block-replacing implementation. It puts the stored block back and
 * converts the old snow layer into one layer in the new visual snow map. The check only looks at the chunk that is
 * being loaded and queues the actual work for the next server tick; there is no per-tick scan of all tile entities.
 */
public final class SnowLegacyMigration {

    private static final WeakHashMap<World, List<PendingCover>> PENDING = new WeakHashMap<World, List<PendingCover>>();

    private SnowLegacyMigration() {}

    /** Inspects one freshly loaded chunk for legacy cover tile entities and queues them for migration. */
    public static void scheduleFromChunk(World world, Chunk chunk) {
        if (world == null || world.isRemote
            || chunk == null
            || chunk.chunkTileEntityMap == null
            || chunk.chunkTileEntityMap.isEmpty()) {
            return;
        }
        List<PendingCover> queued = null;
        for (Object value : chunk.chunkTileEntityMap.values()) {
            if (value instanceof TileEntitySnowCover) {
                TileEntitySnowCover cover = (TileEntitySnowCover) value;
                if (queued == null) {
                    queued = PENDING.get(world);
                    if (queued == null) {
                        queued = new ArrayList<PendingCover>();
                        PENDING.put(world, queued);
                    }
                }
                queued.add(new PendingCover(cover.xCoord, cover.yCoord, cover.zCoord));
            }
        }
    }

    public static boolean hasPending() {
        return !PENDING.isEmpty();
    }

    /** Executes queued legacy migrations for one world on the next server tick. */
    public static void migratePending(World world) {
        if (world == null) {
            return;
        }
        List<PendingCover> queued = PENDING.remove(world);
        if (queued == null || queued.isEmpty()) {
            return;
        }
        for (PendingCover pending : queued) {
            migrateOne(world, pending.x, pending.y, pending.z);
        }
    }

    public static void clearPending(World world) {
        PENDING.remove(world);
    }

    private static void migrateOne(World world, int x, int y, int z) {
        Object tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof TileEntitySnowCover)) {
            return;
        }
        TileEntitySnowCover cover = (TileEntitySnowCover) tile;
        Block block = cover.getContainedBlock();
        if (block == null || block == Blocks.air) {
            world.removeTileEntity(x, y, z);
            return;
        }
        int meta = cover.getContainedMeta();
        int upper = cover.getUpperMeta();
        world.removeTileEntity(x, y, z);
        if (upper >= 0 && world.isAirBlock(x, y + 1, z)) {
            world.setBlock(x, y + 1, z, block, upper, 0);
            world.markBlockForUpdate(x, y + 1, z);
        }
        world.setBlock(x, y, z, block, meta, 3);
        SnowChunkStorage.setLayers(world, x, y, z, 1);
        SnowLogging.sync(world, x, y, z);
    }

    private static final class PendingCover {

        private final int x;
        private final int y;
        private final int z;

        private PendingCover(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}
