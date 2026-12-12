package com.marrybye.snowfall.client;

import net.minecraftforge.event.world.WorldEvent;

import com.marrybye.snowfall.common.world.SnowClientData;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Clears the client snow map when leaving a world or dimension. */
public class SnowClientSyncHandler {

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world.isRemote) {
            SnowClientData.clear();
            SnowBakedData.clear();
        }
    }
}
