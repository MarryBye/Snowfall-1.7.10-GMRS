package com.marrybye.snowfall;

import net.minecraftforge.common.MinecraftForge;

import com.marrybye.snowfall.common.block.ModBlocks;
import com.marrybye.snowfall.common.handler.SnowChunkHandler;
import com.marrybye.snowfall.common.handler.SnowInteractionHandler;
import com.marrybye.snowfall.common.handler.SnowSyncHandler;
import com.marrybye.snowfall.common.handler.SnowTickHandler;
import com.marrybye.snowfall.common.item.ModItems;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.world.SnowWorldGenerator;
import com.marrybye.snowfall.common.world.SnowfallTemperatureModifier;
import com.marrybye.worldclimatecontroller.api.WorldClimate;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.registry.GameRegistry;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.synchronizeConfiguration(event.getSuggestedConfigurationFile());
        SnowfallTemperatureModifier temperatureModifier = new SnowfallTemperatureModifier();
        WorldClimate.registerModifier(temperatureModifier);
        WorldClimate.registerClientModifier(temperatureModifier);
        SnowfallNetwork.init();
        ModBlocks.init();
        ModItems.init();
    }

    public void init(FMLInitializationEvent event) {
        GameRegistry.registerWorldGenerator(new SnowWorldGenerator(), 10000);
        FMLCommonHandler.instance()
            .bus()
            .register(new SnowTickHandler());
        MinecraftForge.EVENT_BUS.register(new SnowChunkHandler());
        MinecraftForge.EVENT_BUS.register(new SnowInteractionHandler());
        MinecraftForge.EVENT_BUS.register(new SnowSyncHandler());
        Snowfall.LOG.info("Snowfall: snow systems registered.");
    }

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {}
}
