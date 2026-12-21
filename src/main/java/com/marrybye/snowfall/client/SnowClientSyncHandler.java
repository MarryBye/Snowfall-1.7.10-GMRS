package com.marrybye.snowfall.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowSupport;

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
            SnowClientData.clear();
            SnowBakedData.clear();
            Config.restoreLocalConfig();
            SnowSupport.onConfigChanged();
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            restoreConfig();
            return;
        }
        mc.func_152344_a(() -> {
            restoreConfig();
            SnowClientData.clear();
            SnowBakedData.clear();
        });
    }

    private static void restoreConfig() {
        Config.restoreLocalConfig();
        SnowSupport.onConfigChanged();
    }
}
