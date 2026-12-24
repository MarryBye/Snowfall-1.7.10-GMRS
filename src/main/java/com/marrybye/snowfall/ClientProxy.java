package com.marrybye.snowfall;

import net.minecraftforge.common.MinecraftForge;

import com.marrybye.mbui.api.MbUiRegistry;
import com.marrybye.snowfall.client.FrostOverlayHandler;
import com.marrybye.snowfall.client.FrostedLeafIcons;
import com.marrybye.snowfall.client.SandstormRenderer;
import com.marrybye.snowfall.client.SnowClientData;
import com.marrybye.snowfall.client.SnowClientSyncHandler;
import com.marrybye.snowfall.client.SnowConfigProvider;
import com.marrybye.snowfall.client.SnowGuiOverlayHandler;
import com.marrybye.snowfall.client.SnowHudOverlayHandler;
import com.marrybye.snowfall.client.SnowOverlayRenderer;
import com.marrybye.snowfall.client.network.SnowChunkClientHandler;
import com.marrybye.snowfall.client.network.SnowConfigSyncClientHandler;
import com.marrybye.snowfall.client.network.SnowLayerClientHandler;
import com.marrybye.snowfall.common.network.SnowChunkMessage;
import com.marrybye.snowfall.common.network.SnowConfigSyncMessage;
import com.marrybye.snowfall.common.network.SnowLayerMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.world.SnowChunkStorage;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.relauncher.Side;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        MbUiRegistry.register(new SnowConfigProvider());
        MinecraftForge.EVENT_BUS.register(new FrostedLeafIcons());
    }

    @Override
    protected void registerNetworkHandlers() {
        SnowfallNetwork.INSTANCE.registerMessage(SnowLayerClientHandler.class, SnowLayerMessage.class, 0, Side.CLIENT);
        SnowfallNetwork.INSTANCE.registerMessage(SnowChunkClientHandler.class, SnowChunkMessage.class, 1, Side.CLIENT);
        SnowfallNetwork.INSTANCE
            .registerMessage(SnowConfigSyncClientHandler.class, SnowConfigSyncMessage.class, 2, Side.CLIENT);
        Snowfall.debug("Registered snow network handlers on the client side.");
    }

    @Override
    public int getClientSnowLayers(int x, int y, int z) {
        return SnowClientData.get(x, y, z);
    }

    @Override
    public SnowChunkStorage.ChunkSnow getClientSnowChunk(int chunkX, int chunkZ) {
        return SnowClientData.getChunk(chunkX, chunkZ);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        MinecraftForge.EVENT_BUS.register(new SnowOverlayRenderer());
        MinecraftForge.EVENT_BUS.register(new SnowClientSyncHandler());
        FMLCommonHandler.instance()
            .bus()
            .register(new SnowClientSyncHandler());
        MinecraftForge.EVENT_BUS.register(new SnowGuiOverlayHandler());
        MinecraftForge.EVENT_BUS.register(new SnowHudOverlayHandler());
        FrostOverlayHandler frostOverlay = new FrostOverlayHandler();
        MinecraftForge.EVENT_BUS.register(frostOverlay);
        FMLCommonHandler.instance()
            .bus()
            .register(frostOverlay);
        SandstormRenderer sandstorm = new SandstormRenderer();
        MinecraftForge.EVENT_BUS.register(sandstorm);
        FMLCommonHandler.instance()
            .bus()
            .register(sandstorm);
    }
}
