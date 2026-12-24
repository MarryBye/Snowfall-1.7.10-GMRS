package com.marrybye.snowfall;

import net.minecraftforge.common.MinecraftForge;

import com.marrybye.snowfall.common.block.ModBlocks;
import com.marrybye.snowfall.common.enchantment.EnchantmentTrailblazer;
import com.marrybye.snowfall.common.handler.SnowChunkHandler;
import com.marrybye.snowfall.common.handler.SnowInteractionHandler;
import com.marrybye.snowfall.common.handler.SnowSyncHandler;
import com.marrybye.snowfall.common.handler.SnowTickHandler;
import com.marrybye.snowfall.common.item.ModItems;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.common.world.SnowChunkStorage;
import com.marrybye.snowfall.common.world.SnowWorldGenerator;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.registry.GameRegistry;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.synchronizeConfiguration(event.getSuggestedConfigurationFile());
        Snowfall.debug(
            "Configuration loaded: enabled=" + Config.enabled
                + ", absoluteWinter="
                + Config.absoluteWinter
                + ", snowLogging="
                + Config.snowLogging
                + ", realSnowLogging="
                + Config.realSnowLogging);
        EnchantmentTrailblazer.register(Config.trailblazerEnchantmentId);
        registerNetworkHandlers();
        ModBlocks.init();
        ModItems.init();
    }

    /** Registers the message handlers for this physical side. */
    protected void registerNetworkHandlers() {
        SnowfallNetwork.registerNoopHandlers();
    }

    /** Client snow map accessor; the dedicated server has no client map. */
    public int getClientSnowLayers(int x, int y, int z) {
        return 0;
    }

    /** Client snow map of one chunk, or null; the dedicated server has no client map. */
    public SnowChunkStorage.ChunkSnow getClientSnowChunk(int chunkX, int chunkZ) {
        return null;
    }

    public void init(FMLInitializationEvent event) {
        EnchantmentTrailblazer.resolve();
        GameRegistry.registerWorldGenerator(new SnowWorldGenerator(), 10000);
        FMLCommonHandler.instance()
            .bus()
            .register(new SnowTickHandler());
        MinecraftForge.EVENT_BUS.register(new SnowChunkHandler());
        SnowInteractionHandler interactionHandler = new SnowInteractionHandler();
        MinecraftForge.EVENT_BUS.register(interactionHandler);
        MinecraftForge.TERRAIN_GEN_BUS.register(interactionHandler);
        SnowSyncHandler syncHandler = new SnowSyncHandler();
        MinecraftForge.EVENT_BUS.register(syncHandler);
        FMLCommonHandler.instance()
            .bus()
            .register(syncHandler);
        Snowfall.debug("Registered world generator, snow handlers and network channel.");
        Snowfall.LOG.info("Snowfall: snow systems registered.");
    }
}
