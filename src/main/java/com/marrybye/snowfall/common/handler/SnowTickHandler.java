package com.marrybye.snowfall.common.handler;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldInfo;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.world.SnowLegacyMigration;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Server-side accumulation and weather driver. */
public class SnowTickHandler {

    private static final Set<World> SWEPT_WORLDS = Collections.newSetFromMap(new WeakHashMap<World, Boolean>());

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world == null || event.world.isRemote) {
            return;
        }
        World world = event.world;
        if (world.getTotalWorldTime() % 20L == 0L) {
            SnowLegacyMigration.migrate(world);
        }
        if (world.getTotalWorldTime() % 200L == 0L) {
            SnowLogging.cleanup(world);
        }
        if (!Config.enabled || world.provider.dimensionId != 0) {
            return;
        }

        if (Config.absoluteWinter && Config.forceWinterWeather) {
            WorldInfo info = world.getWorldInfo();
            if (!info.isRaining()) {
                info.setRaining(true);
                info.setRainTime(12000);
            }
            if (info.isThundering()) {
                info.setThundering(false);
            }
        }

        if (!Config.absoluteWinter) {
            SWEPT_WORLDS.clear();
        } else if (!SWEPT_WORLDS.contains(world) && !world.playerEntities.isEmpty()) {
            SnowSupport.coverLoadedChunks(world, 8);
            SWEPT_WORLDS.add(world);
            Snowfall.LOG.info("Snowfall: covered loaded chunks for absolute winter.");
        }

        if (!Config.snowAccumulation) {
            return;
        }
        int interval = Math.max(1, Config.snowAccumulationIntervalTicks);
        if (world.getTotalWorldTime() % interval != 0L) {
            return;
        }

        int radius = Math.max(0, Config.snowAccumulationRadius);
        int attempts = Math.max(0, Config.snowAccumulationAttempts);
        if (attempts == 0) {
            return;
        }

        for (EntityPlayer player : world.playerEntities) {
            int centerX = ((int) Math.floor(player.posX)) >> 4;
            int centerZ = ((int) Math.floor(player.posZ)) >> 4;
            for (int chunkX = centerX - radius; chunkX <= centerX + radius; chunkX++) {
                for (int chunkZ = centerZ - radius; chunkZ <= centerZ + radius; chunkZ++) {
                    if (!world.getChunkProvider()
                        .chunkExists(chunkX, chunkZ)) {
                        continue;
                    }
                    for (int attempt = 0; attempt < attempts; attempt++) {
                        int x = (chunkX << 4) + world.rand.nextInt(16);
                        int z = (chunkZ << 4) + world.rand.nextInt(16);
                        if (SnowSupport.isSnowingAt(world, x, z)) {
                            SnowSupport.accumulateColumn(world, x, z);
                        } else if (Config.snowMelting) {
                            SnowSupport.meltColumn(world, x, z);
                        }
                    }
                }
            }
        }
    }
}
