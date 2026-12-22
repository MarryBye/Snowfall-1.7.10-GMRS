package com.marrybye.snowfall.common.handler;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerManager;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.ChunkWatchEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.network.SnowChunkMessage;
import com.marrybye.snowfall.common.network.SnowConfigSyncMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.world.SnowChunkStorage;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Synchronizes the visual snow map and the server gameplay configuration to clients. */
public class SnowSyncHandler {

    private int sentConfigVersion = -1;

    /** Players on a LAN world follow option changes made by the host. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        int version = Config.getConfigVersion();
        if (version == sentConfigVersion) {
            return;
        }
        sentConfigVersion = version;
        SnowfallNetwork.INSTANCE.sendToAll(new SnowConfigSyncMessage(Config.createSnapshot()));
    }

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
        SnowChunkStorage.ChunkSnow snow = SnowChunkStorage
            .getChunk(event.player.worldObj.provider.dimensionId, event.chunk.chunkXPos, event.chunk.chunkZPos);
        if (snow == null || snow.isEmpty()) {
            return;
        }
        SnowfallNetwork.INSTANCE
            .sendTo(new SnowChunkMessage(event.chunk.chunkXPos, event.chunk.chunkZPos, null, null), event.player);
    }

    /** Sends the whole snow map of a chunk to everyone who already has it, after a silent bulk change. */
    public static void resendChunk(World world, int chunkX, int chunkZ) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        PlayerManager manager = ((WorldServer) world).getPlayerManager();
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP
                && manager.isPlayerWatchingChunk((EntityPlayerMP) player, chunkX, chunkZ)) {
                sendChunk((EntityPlayerMP) player, new ChunkCoordIntPair(chunkX, chunkZ));
            }
        }
    }

    private static void sendChunk(EntityPlayerMP player, ChunkCoordIntPair chunk) {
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
