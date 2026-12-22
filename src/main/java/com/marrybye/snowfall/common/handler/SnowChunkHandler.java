package com.marrybye.snowfall.common.handler;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.world.SnowChunkStorage;
import com.marrybye.snowfall.common.world.SnowLegacyMigration;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Persists the snow map and the absolute-winter chunk flag in each chunk's own NBT tag, drops unloaded chunks from
 * memory and performs the one-time retrofit of existing chunks when explicitly enabled.
 */
public class SnowChunkHandler {

    /** Time one retrofit pass may take; the rest of the queue waits for the next pass. */
    private static final long RETROFIT_BUDGET_NANOS = 10_000_000L;
    private static final WeakHashMap<World, Set<Long>> PENDING_RETROFIT = new WeakHashMap<World, Set<Long>>();

    @SubscribeEvent
    public void onChunkDataLoad(ChunkDataEvent.Load event) {
        World world = event.world;
        Chunk chunk = event.getChunk();
        if (world == null || world.isRemote || chunk == null) {
            return;
        }
        NBTTagCompound data = levelTag(event.getData());
        SnowChunkStorage.ChunkSnow snow = null;
        if (data != null && data.hasKey(SnowChunkStorage.NBT_TAG)) {
            snow = SnowChunkStorage.readFromNBT(data.getCompoundTag(SnowChunkStorage.NBT_TAG));
        }
        if (snow == null) {
            snow = new SnowChunkStorage.ChunkSnow();
        }
        int chunkX = chunk.xPosition;
        int chunkZ = chunk.zPosition;
        SnowChunkStorage.ChunkSnow existing = SnowChunkStorage.getChunk(world.provider.dimensionId, chunkX, chunkZ);
        if (existing != null) {
            // Data may already exist from world generation window writes before this chunk's load event.
            existing.mergeFrom(snow);
        } else {
            existing = snow;
        }
        boolean migrated = SnowChunkStorage.migrateLegacy(world, chunkX, chunkZ, existing);
        if (!existing.isEmpty() || existing.isWinterCovered()) {
            SnowChunkStorage.putChunk(world.provider.dimensionId, chunkX, chunkZ, existing);
        }
        if (migrated) {
            // The chunk is not registered in the provider yet, so it has to be marked directly.
            chunk.setChunkModified();
            Snowfall.debug("Migrated legacy snow data for chunk " + chunkX + ", " + chunkZ + ".");
        }
        if (!existing.isEmpty()) {
            Snowfall.debug(
                "Loaded chunk snow data " + chunkX
                    + ", "
                    + chunkZ
                    + ": entries="
                    + existing.size()
                    + ", covered="
                    + existing.isWinterCovered()
                    + ".");
        }
    }

    @SubscribeEvent
    public void onChunkDataSave(ChunkDataEvent.Save event) {
        World world = event.world;
        Chunk chunk = event.getChunk();
        if (world == null || world.isRemote || chunk == null) {
            return;
        }
        NBTTagCompound data = levelTag(event.getData());
        if (data == null) {
            return;
        }
        SnowChunkStorage.ChunkSnow snow = SnowChunkStorage
            .getChunk(world.provider.dimensionId, chunk.xPosition, chunk.zPosition);
        if (snow == null || snow.isEmpty() && !snow.isWinterCovered()) {
            data.removeTag(SnowChunkStorage.NBT_TAG);
        } else {
            data.setTag(SnowChunkStorage.NBT_TAG, SnowChunkStorage.writeToNBT(snow));
            if (!snow.isEmpty()) {
                Snowfall.debug(
                    "Saved chunk snow data " + chunk.xPosition
                        + ", "
                        + chunk.zPosition
                        + ": entries="
                        + snow.size()
                        + ", covered="
                        + snow.isWinterCovered()
                        + ".");
            }
        }
    }

    private static NBTTagCompound levelTag(NBTTagCompound eventData) {
        if (eventData == null) {
            return null;
        }
        if (eventData.hasKey("Level", 10)) {
            return eventData.getCompoundTag("Level");
        }
        return eventData;
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        World world = event.world;
        if (world == null || world.isRemote) {
            return;
        }
        Chunk chunk = event.getChunk();
        if (chunk == null) {
            return;
        }
        SnowChunkStorage.restoreDormant(world, chunk);
        if (Config.enabled) {
            SnowLegacyMigration.scheduleFromChunk(world, chunk);
        }
        if (!Config.enabled || !Config.retrofitExistingChunks || !SnowSupport.isAbsoluteWinter(world)) {
            return;
        }
        if (chunk.isTerrainPopulated) {
            Set<Long> pending = PENDING_RETROFIT.get(world);
            if (pending == null) {
                pending = new HashSet<Long>();
                PENDING_RETROFIT.put(world, pending);
            }
            pending.add(Long.valueOf(SnowLogging.chunkKey(chunk.xPosition, chunk.zPosition)));
        }
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        World world = event.world;
        if (world == null || world.isRemote) {
            return;
        }
        Chunk chunk = event.getChunk();
        if (chunk != null) {
            SnowChunkStorage.scheduleUnload(world, chunk);
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        World world = event.world;
        if (world == null || world.isRemote) {
            return;
        }
        SnowChunkStorage.clearDimension(world.provider.dimensionId);
        SnowLegacyMigration.clearPending(world);
        PENDING_RETROFIT.remove(world);
    }

    /** Covers queued existing chunks once their neighbours are loaded. Called from the server world tick. */
    public static void processPendingRetrofit(World world) {
        if (world == null || world.isRemote) {
            return;
        }
        Set<Long> pending = PENDING_RETROFIT.get(world);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        if (!Config.enabled || !Config.retrofitExistingChunks || !SnowSupport.isAbsoluteWinter(world)) {
            PENDING_RETROFIT.remove(world);
            return;
        }
        long deadline = System.nanoTime() + RETROFIT_BUDGET_NANOS;
        Iterator<Long> iterator = pending.iterator();
        while (iterator.hasNext() && System.nanoTime() < deadline) {
            long chunkKey = iterator.next()
                .longValue();
            int chunkX = SnowLogging.chunkXFromKey(chunkKey);
            int chunkZ = SnowLogging.chunkZFromKey(chunkKey);
            // An unloaded chunk is queued again by its next load event.
            if (SnowChunkStorage.isWinterCovered(world, chunkX, chunkZ) || !world.getChunkProvider()
                .chunkExists(chunkX, chunkZ)) {
                iterator.remove();
                continue;
            }
            if (!neighborsLoaded(world, chunkX, chunkZ)) {
                continue;
            }
            Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
            if (chunk == null || !chunk.isTerrainPopulated) {
                continue;
            }
            int baseX = chunkX << 4;
            int baseZ = chunkZ << 4;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    int worldX = baseX + x;
                    int worldZ = baseZ + z;
                    if (Config.freezeWater || Config.quenchSurfaceLava) {
                        SnowSupport.freezeColumn(world, worldX, worldZ);
                    }
                    if (SnowSupport.isSnowyBiome(world, worldX, worldZ)) {
                        SnowSupport.coverColumn(world, worldX, worldZ, true);
                    }
                }
            }
            SnowChunkStorage.setWinterCovered(world, chunkX, chunkZ, true);
            SnowSyncHandler.resendChunk(world, chunkX, chunkZ);
            Snowfall.debug("Covered existing chunk " + chunkX + ", " + chunkZ + " for absolute winter.");
            iterator.remove();
        }
        if (pending.isEmpty()) {
            PENDING_RETROFIT.remove(world);
        }
    }

    private static boolean neighborsLoaded(World world, int chunkX, int chunkZ) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                if (!world.getChunkProvider()
                    .chunkExists(chunkX + dx, chunkZ + dz)) {
                    return false;
                }
            }
        }
        return true;
    }
}
