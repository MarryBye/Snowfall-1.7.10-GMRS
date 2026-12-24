package com.marrybye.snowfall;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.marrybye.snowfall.common.world.SnowChunkStorage;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;

@Mod(
    modid = Snowfall.MODID,
    version = Tags.VERSION,
    name = Snowfall.NAME,
    guiFactory = "com.marrybye.snowfall.client.SnowConfigScreenFactory",
    acceptedMinecraftVersions = "[1.7.10]",
    dependencies = "required-after:mbui@[2.1.1,);required-after:unimixins;after:passableleaves")
public class Snowfall {

    public static final String MODID = "snowfall";
    public static final String NAME = "Snowfall";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(clientSide = "com.marrybye.snowfall.ClientProxy", serverSide = "com.marrybye.snowfall.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        SnowChunkStorage.clearAll();
    }

    /** Writes a diagnostic message only when debugLogging is enabled in the config. */
    public static void debug(String message) {
        if (Config.debugLogging) {
            LOG.info("[debug] {}", message);
        }
    }
}
