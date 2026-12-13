package com.marrybye.snowfall.common.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.marrybye.snowfall.client.SnowBakedData;

/**
 * Client-side mirror of the visual snow map, indexed by chunk for O(1) chunk unloads. Chunk rendering reads this from
 * Angelica's worker threads, so all maps are concurrent.
 */
public final class SnowClientData {

    private static final Map<Long, Map<Long, Integer>> BY_CHUNK = new ConcurrentHashMap<Long, Map<Long, Integer>>();

    private SnowClientData() {}

    public static int get(int x, int y, int z) {
        Map<Long, Integer> chunk = BY_CHUNK.get(SnowLogging.chunkKey(x >> 4, z >> 4));
        if (chunk == null) {
            return 0;
        }
        Integer value = chunk.get(SnowLogging.key(x, y, z));
        return value == null ? 0 : value;
    }

    public static void set(int x, int y, int z, int layers) {
        long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
        long bKey = SnowLogging.key(x, y, z);
        if (layers <= 0) {
            Map<Long, Integer> chunk = BY_CHUNK.get(cKey);
            if (chunk != null) {
                chunk.remove(bKey);
                if (chunk.isEmpty()) {
                    BY_CHUNK.remove(cKey);
                }
            }
            SnowBakedData.clearPosition(x, y, z);
        } else {
            Map<Long, Integer> chunk = BY_CHUNK.get(cKey);
            if (chunk == null) {
                chunk = new ConcurrentHashMap<Long, Integer>();
                Map<Long, Integer> existing = BY_CHUNK.putIfAbsent(cKey, chunk);
                if (existing != null) {
                    chunk = existing;
                }
            }
            chunk.put(bKey, layers);
            SnowBakedData.markUnbaked(x, y, z);
        }
    }

    public static void clear() {
        BY_CHUNK.clear();
        SnowBakedData.clear();
    }

    public static void clearChunk(int chunkX, int chunkZ) {
        BY_CHUNK.remove(SnowLogging.chunkKey(chunkX, chunkZ));
        SnowBakedData.clearChunk(chunkX, chunkZ);
    }

    public static boolean isEmpty() {
        return BY_CHUNK.isEmpty();
    }
}
