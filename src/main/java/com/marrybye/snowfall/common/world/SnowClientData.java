package com.marrybye.snowfall.common.world;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side mirror of the visual snow map. It is filled by chunk watchers and single-layer updates. */
public final class SnowClientData {

    // Chunk rendering can read this from Angelica's worker threads, so it must be safe for concurrent access.
    private static final Map<Long, Integer> LAYERS = new ConcurrentHashMap<Long, Integer>();

    private SnowClientData() {}

    public static int get(int x, int y, int z) {
        Integer value = LAYERS.get(SnowLogging.key(x, y, z));
        return value == null ? 0 : value;
    }

    public static void set(int x, int y, int z, int layers) {
        if (layers <= 0) {
            LAYERS.remove(SnowLogging.key(x, y, z));
        } else {
            LAYERS.put(SnowLogging.key(x, y, z), layers);
        }
    }

    public static void clear() {
        LAYERS.clear();
    }

    public static void clearChunk(int chunkX, int chunkZ) {
        Iterator<Long> iterator = LAYERS.keySet()
            .iterator();
        while (iterator.hasNext()) {
            long key = iterator.next();
            int x = SnowLogging.xFromKey(key);
            int z = SnowLogging.zFromKey(key);
            if ((x >> 4) == chunkX && (z >> 4) == chunkZ) {
                iterator.remove();
            }
        }
    }

    public static Map<Long, Integer> entries() {
        return LAYERS;
    }
}
