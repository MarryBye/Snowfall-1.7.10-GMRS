package com.marrybye.snowfall.common.handler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraftforge.event.world.ChunkWatchEvent;

import com.marrybye.snowfall.common.network.SnowChunkMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowLoggingData;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Synchronizes the visual snow map to clients. */
public class SnowSyncHandler {

    @SubscribeEvent
    public void onChunkWatch(ChunkWatchEvent.Watch event) {
        sendChunk(event.player, event.chunk);
    }

    @SubscribeEvent
    public void onChunkUnwatch(ChunkWatchEvent.UnWatch event) {
        SnowfallNetwork.INSTANCE.sendTo(
            new SnowChunkMessage(event.chunk.chunkXPos, event.chunk.chunkZPos, null, null, null, null),
            event.player);
    }

    private void sendChunk(EntityPlayerMP player, ChunkCoordIntPair chunk) {
        SnowLoggingData data = SnowLoggingData.get(player.worldObj);
        List<int[]> entries = new ArrayList<int[]>();
        for (Map.Entry<Long, Integer> entry : data.entries()
            .entrySet()) {
            long key = entry.getKey();
            int x = SnowLogging.xFromKey(key);
            int z = SnowLogging.zFromKey(key);
            if ((x >> 4) == chunk.chunkXPos && (z >> 4) == chunk.chunkZPos) {
                entries.add(new int[] { x, SnowLogging.yFromKey(key), z, entry.getValue() });
            }
        }
        int[] xs = new int[entries.size()];
        int[] ys = new int[entries.size()];
        int[] zs = new int[entries.size()];
        int[] layers = new int[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            int[] entry = entries.get(i);
            xs[i] = entry[0];
            ys[i] = entry[1];
            zs[i] = entry[2];
            layers[i] = entry[3];
        }
        SnowfallNetwork.INSTANCE
            .sendTo(new SnowChunkMessage(chunk.chunkXPos, chunk.chunkZPos, xs, ys, zs, layers), player);
    }
}
