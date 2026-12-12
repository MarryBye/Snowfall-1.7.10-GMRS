package com.marrybye.snowfall.common.handler;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Covers already generated chunks when they are loaded. Worldgen handles new chunks; this makes existing worlds
 * become snowy as soon as absolute winter is enabled and the terrain is visited.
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
            return;
        }

        int baseX = chunk.xPosition << 4;
        int baseZ = chunk.zPosition << 4;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                SnowSupport.coverColumn(world, baseX + x, baseZ + z);
            }
        }
    }
}
