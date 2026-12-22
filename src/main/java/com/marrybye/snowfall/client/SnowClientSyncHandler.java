package com.marrybye.snowfall.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.marrybye.snowfall.Config;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;

/** Clears the client snow map on chunk/world unload and restores the local config after leaving a server. */
public class SnowClientSyncHandler {

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (event.world == null || !event.world.isRemote) {
            return;
        }
        Chunk chunk = event.getChunk();
        if (chunk != null) {
            SnowClientData.clearChunk(chunk.xPosition, chunk.zPosition);
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world != null && event.world.isRemote) {
            // Also posted on every dimension change, so the server configuration has to stay until the disconnect.
            SnowClientData.clear();
            SnowBakedData.clear();
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            Config.restoreLocalConfig();
            return;
        }
        mc.func_152344_a(() -> {
            Config.restoreLocalConfig();
            SnowClientData.clear();
            SnowBakedData.clear();
        });
    }
}
