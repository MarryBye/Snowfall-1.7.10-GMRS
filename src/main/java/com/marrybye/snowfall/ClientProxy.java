package com.marrybye.snowfall;

import net.minecraftforge.common.MinecraftForge;

import com.marrybye.configui.api.ConfigUiRegistry;
import com.marrybye.snowfall.client.SnowBaseRenderer;
import com.marrybye.snowfall.client.SnowConfigProvider;
import com.marrybye.snowfall.client.SnowGuiOverlayHandler;
import com.marrybye.snowfall.client.render.SnowCoverRenderer;
import com.marrybye.snowfall.common.block.ModBlocks;

import cpw.mods.fml.client.registry.RenderingRegistry;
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
        ModBlocks.snowCoverRenderId = RenderingRegistry.getNextAvailableRenderId();
        RenderingRegistry.registerBlockHandler(new SnowCoverRenderer(ModBlocks.snowCoverRenderId));
        MinecraftForge.EVENT_BUS.register(new SnowBaseRenderer());
        MinecraftForge.EVENT_BUS.register(new SnowGuiOverlayHandler());
    }
}
