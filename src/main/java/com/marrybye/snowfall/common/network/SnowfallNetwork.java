package com.marrybye.snowfall.common.network;

import com.marrybye.snowfall.Snowfall;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

public final class SnowfallNetwork {

    public static final SimpleNetworkWrapper INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel("snowfall");

    private SnowfallNetwork() {}

    /** Registers server-side placeholder handlers. Client handlers are registered by the client proxy. */
    public static void registerNoopHandlers() {
        INSTANCE.registerMessage(SnowNoopLayerHandler.class, SnowLayerMessage.class, 0, Side.CLIENT);
        INSTANCE.registerMessage(SnowNoopChunkHandler.class, SnowChunkMessage.class, 1, Side.CLIENT);
        INSTANCE.registerMessage(SnowNoopConfigHandler.class, SnowConfigSyncMessage.class, 2, Side.CLIENT);
        Snowfall.debug("Registered snow network placeholders on the server side.");
    }
}
