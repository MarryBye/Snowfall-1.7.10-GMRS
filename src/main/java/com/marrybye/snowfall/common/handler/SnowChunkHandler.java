package com.marrybye.snowfall.common.handler;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowChunkData;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Covers chunks that were generated before absolute winter was applied, once. New chunks are already covered by the
 * world generator and marked there, so this handler skips them and never turns into a per-load snow sweep.
 */
public class SnowChunkHandler {

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (!Config.enabled || !Config.absoluteWinter) {
            return;
        }
        World world = event.world;
        if (world == null || world.isRemote || world.provider.dimensionId != 0) {
            return;
        }
        Chunk chunk = event.getChunk();
        if (chunk == null || !chunk.isTerrainPopulated) {
            // A new chunk is still being generated; the world generator covers and marks it after population.
            return;
        }
        SnowChunkData data = SnowChunkData.get(world);
        int chunkX = chunk.xPosition;
        int chunkZ = chunk.zPosition;
        if (data.isCovered(chunkX, chunkZ)) {
            return;
        }
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = baseX + x;
                int worldZ = baseZ + z;
                if (Config.freezeWater) {
                    SnowSupport.freezeColumn(world, worldX, worldZ);
                }
                SnowSupport.coverColumn(world, worldX, worldZ, true);
            }
        }
        data.markCovered(chunkX, chunkZ);
    }
}
