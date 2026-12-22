package com.marrybye.snowfall.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.marrybye.snowfall.common.world.SnowChunkStorage;
import com.marrybye.snowfall.common.world.SnowLogging;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client-side mirror of the visual snow map, indexed by chunk for O(1) chunk unloads and stored in the same compact
 * sub-chunk arrays as the server map. Chunk rendering reads this from Angelica's worker threads, so the chunk map is
 * concurrent and the chunk arrays publish their own updates.
 */
@SideOnly(Side.CLIENT)
public final class SnowClientData {

    private static final Map<Long, SnowChunkStorage.ChunkSnow> BY_CHUNK = new ConcurrentHashMap<Long, SnowChunkStorage.ChunkSnow>();

    private SnowClientData() {}

    public static SnowChunkStorage.ChunkSnow getChunk(int chunkX, int chunkZ) {
        return BY_CHUNK.get(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)));
    }

    public static int get(int x, int y, int z) {
        SnowChunkStorage.ChunkSnow chunk = BY_CHUNK.get(Long.valueOf(SnowLogging.chunkKey(x >> 4, z >> 4)));
        if (chunk == null) {
            return 0;
        }
        return chunk.getLocal(x & 15, y, z & 15);
    }

    public static void set(int x, int y, int z, int layers) {
        long chunkKey = SnowLogging.chunkKey(x >> 4, z >> 4);
        Long keyObject = Long.valueOf(chunkKey);
        if (layers <= 0) {
            SnowChunkStorage.ChunkSnow chunk = BY_CHUNK.get(keyObject);
            if (chunk != null) {
                chunk.setLocal(x & 15, y, z & 15, 0);
                if (chunk.isEmpty()) {
                    BY_CHUNK.remove(keyObject, chunk);
                }
            }
            SnowBakedData.clearPosition(x, y, z);
            return;
        }
        SnowChunkStorage.ChunkSnow chunk = BY_CHUNK.get(keyObject);
        if (chunk == null) {
            SnowChunkStorage.ChunkSnow created = new SnowChunkStorage.ChunkSnow();
            SnowChunkStorage.ChunkSnow existing = BY_CHUNK.putIfAbsent(keyObject, created);
            chunk = existing != null ? existing : created;
        }
        chunk.setLocal(x & 15, y, z & 15, layers);
        SnowBakedData.markUnbaked(x, y, z);
    }

    public static void clear() {
        BY_CHUNK.clear();
        SnowBakedData.clear();
    }

    public static void clearChunk(int chunkX, int chunkZ) {
        BY_CHUNK.remove(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)));
        SnowBakedData.clearChunk(chunkX, chunkZ);
    }
}
