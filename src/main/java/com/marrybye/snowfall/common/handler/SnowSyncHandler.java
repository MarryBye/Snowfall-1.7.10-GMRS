package com.marrybye.snowfall.common.handler;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraftforge.event.world.ChunkWatchEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.network.SnowChunkMessage;
import com.marrybye.snowfall.common.network.SnowConfigSyncMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.world.SnowChunkStorage;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;

/** Synchronizes the visual snow map and the server gameplay configuration to clients. */
public class SnowSyncHandler {

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            SnowfallNetwork.INSTANCE.sendTo(new SnowConfigSyncMessage(Config.createSnapshot()), player);
            Snowfall.debug("Sent server configuration snapshot to " + player.getCommandSenderName() + ".");
        }
    }

    @SubscribeEvent
    public void onChunkWatch(ChunkWatchEvent.Watch event) {
        sendChunk(event.player, event.chunk);
    }

    @SubscribeEvent
    public void onChunkUnwatch(ChunkWatchEvent.UnWatch event) {
        if (event.player == null || event.player.worldObj == null) {
            return;
        }
        SnowfallNetwork.INSTANCE
            .sendTo(new SnowChunkMessage(event.chunk.chunkXPos, event.chunk.chunkZPos, null, null), event.player);
    }

    private void sendChunk(EntityPlayerMP player, ChunkCoordIntPair chunk) {
        if (player.worldObj == null) {
            return;
        }
        SnowChunkStorage.ChunkSnow snow = SnowChunkStorage
            .getChunk(player.worldObj.provider.dimensionId, chunk.chunkXPos, chunk.chunkZPos);
        if (snow == null || snow.isEmpty()) {
            return;
        }
        int[] packed = snow.toPackedArray();
        int size = packed.length;
        short[] positions = new short[size];
        byte[] layers = new byte[size];
        for (int i = 0; i < size; i++) {
            int value = packed[i];
            positions[i] = (short) (value >>> 4);
            layers[i] = (byte) (value & 15);
        }
        SnowfallNetwork.INSTANCE
            .sendTo(new SnowChunkMessage(chunk.chunkXPos, chunk.chunkZPos, positions, layers), player);
    }
}
