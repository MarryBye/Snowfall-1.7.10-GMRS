package com.marrybye.snowfall.common.handler;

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
        if (event.player == null || event.player.worldObj == null || event.player.worldObj.provider.dimensionId != 0) {
            return;
        }
        SnowLoggingData data = SnowLoggingData.get(event.player.worldObj);
        if (data.getChunkEntries(event.chunk.chunkXPos, event.chunk.chunkZPos)
            .isEmpty()) {
            return;
        }
        SnowfallNetwork.INSTANCE.sendTo(
            new SnowChunkMessage(event.chunk.chunkXPos, event.chunk.chunkZPos, null, null, null, null),
            event.player);
    }

    private void sendChunk(EntityPlayerMP player, ChunkCoordIntPair chunk) {
        if (player.worldObj == null || player.worldObj.provider.dimensionId != 0) {
            return;
        }
        SnowLoggingData data = SnowLoggingData.get(player.worldObj);
        Map<Long, Integer> entries = data.getChunkEntries(chunk.chunkXPos, chunk.chunkZPos);
        int size = entries.size();
        if (size == 0) {
            return;
        }
        int[] xs = new int[size];
        int[] ys = new int[size];
        int[] zs = new int[size];
        int[] layers = new int[size];
        int i = 0;
        for (Map.Entry<Long, Integer> entry : entries.entrySet()) {
            long key = entry.getKey();
            xs[i] = SnowLogging.xFromKey(key);
            ys[i] = SnowLogging.yFromKey(key);
            zs[i] = SnowLogging.zFromKey(key);
            layers[i] = entry.getValue();
            i++;
        }
        SnowfallNetwork.INSTANCE
            .sendTo(new SnowChunkMessage(chunk.chunkXPos, chunk.chunkZPos, xs, ys, zs, layers), player);
    }
}
