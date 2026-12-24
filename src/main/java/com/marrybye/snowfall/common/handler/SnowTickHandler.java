package com.marrybye.snowfall.common.handler;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldInfo;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowChunkStorage;
import com.marrybye.snowfall.common.world.SnowLegacyMigration;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Server-side accumulation and weather driver. */
public class SnowTickHandler {

    private final Set<Long> uniqueChunks = new HashSet<Long>();

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world == null || event.world.isRemote) {
            return;
        }
        World world = event.world;
        SnowChunkStorage.dropUnloaded(world);
        SnowSyncHandler.flushResends(world);
        if (!Config.enabled || SnowSupport.isExcludedDimension(world)) {
            return;
        }
        if (SnowLegacyMigration.hasPending()) {
            SnowLegacyMigration.migratePending(world);
        }
        if (world.getTotalWorldTime() % 20L == 0L) {
            SnowChunkHandler.processPendingRetrofit(world);
            SnowLogging.cleanup(world);
        }

        if (SnowSupport.isAbsoluteWinter(world) && Config.forceWinterWeather) {
            WorldInfo info = world.getWorldInfo();
            if (!info.isRaining()) {
                info.setRaining(true);
                info.setRainTime(12000);
            }
            if (info.isThundering()) {
                info.setThundering(false);
            }
        }

        if (!Config.snowAccumulation) {
            return;
        }
        int interval = Math.max(1, Config.snowAccumulationIntervalTicks);
        int radius = Math.max(0, Config.snowAccumulationRadius);
        int attempts = Math.max(0, Config.snowAccumulationAttempts);
        if (attempts == 0) {
            return;
        }

        uniqueChunks.clear();
        for (EntityPlayer player : world.playerEntities) {
            int centerX = ((int) Math.floor(player.posX)) >> 4;
            int centerZ = ((int) Math.floor(player.posZ)) >> 4;
            for (int chunkX = centerX - radius; chunkX <= centerX + radius; chunkX++) {
                for (int chunkZ = centerZ - radius; chunkZ <= centerZ + radius; chunkZ++) {
                    // Every chunk is visited once per interval, but on its own tick, so the work is spread out instead
                    // of hitting one tick for all players.
                    if (Math.floorMod(world.getTotalWorldTime() + chunkX * 7L + chunkZ * 17L, (long) interval) != 0L
                        || !world.getChunkProvider()
                            .chunkExists(chunkX, chunkZ)) {
                        continue;
                    }
                    uniqueChunks.add(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)));
                }
            }
        }
        for (Long keyObj : uniqueChunks) {
            long key = keyObj.longValue();
            int chunkX = SnowLogging.chunkXFromKey(key);
            int chunkZ = SnowLogging.chunkZFromKey(key);
            for (int attempt = 0; attempt < attempts; attempt++) {
                int x = (chunkX << 4) + world.rand.nextInt(16);
                int z = (chunkZ << 4) + world.rand.nextInt(16);
                if (SnowSupport.isSnowingAt(world, x, z)) {
                    SnowSupport.accumulateColumn(world, x, z);
                    if (Config.snowMelting) {
                        SnowSupport.meltByLight(world, x, z);
                    }
                } else if (Config.snowMelting) {
                    SnowSupport.meltColumn(world, x, z);
                }
            }
        }
    }
}
