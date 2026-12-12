package com.marrybye.snowfall;

import net.minecraftforge.common.MinecraftForge;

import com.marrybye.configui.api.ConfigUiRegistry;
import com.marrybye.snowfall.client.SnowBaseRenderer;
import com.marrybye.snowfall.client.SnowClientSyncHandler;
import com.marrybye.snowfall.client.SnowConfigProvider;
import com.marrybye.snowfall.client.SnowGuiOverlayHandler;
import com.marrybye.snowfall.client.SnowHudOverlayHandler;
import com.marrybye.snowfall.client.SnowOverlayRenderer;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        ConfigUiRegistry.register(new SnowConfigProvider());
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        MinecraftForge.EVENT_BUS.register(new SnowBaseRenderer());
        MinecraftForge.EVENT_BUS.register(new SnowOverlayRenderer());
        MinecraftForge.EVENT_BUS.register(new SnowClientSyncHandler());
        MinecraftForge.EVENT_BUS.register(new SnowGuiOverlayHandler());
        MinecraftForge.EVENT_BUS.register(new SnowHudOverlayHandler());
    }
}
