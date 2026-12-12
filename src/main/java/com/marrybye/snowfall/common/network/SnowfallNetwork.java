package com.marrybye.snowfall.common.network;

import com.marrybye.snowfall.client.network.SnowChunkClientHandler;
import com.marrybye.snowfall.client.network.SnowLayerClientHandler;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

public final class SnowfallNetwork {

    public static final SimpleNetworkWrapper INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel("snowfall");

    private SnowfallNetwork() {}

    public static void init() {
        if (FMLCommonHandler.instance()
            .getSide()
            .isClient()) {
            INSTANCE.registerMessage(SnowLayerClientHandler.class, SnowLayerMessage.class, 0, Side.CLIENT);
            INSTANCE.registerMessage(SnowChunkClientHandler.class, SnowChunkMessage.class, 1, Side.CLIENT);
        } else {
            INSTANCE.registerMessage(SnowNoopLayerHandler.class, SnowLayerMessage.class, 0, Side.CLIENT);
            INSTANCE.registerMessage(SnowNoopChunkHandler.class, SnowChunkMessage.class, 1, Side.CLIENT);
        }
    }
}
