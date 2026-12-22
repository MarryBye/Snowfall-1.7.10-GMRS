package com.marrybye.snowfall.common.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * In-memory storage for snowlogging data of loaded server chunks. A chunk entry uses sixteen lazily allocated 4096
 * byte sub-chunk arrays, so lookups are O(1) without boxing. The data is written to the chunk's own NBT tag by the
 * chunk storage handler and dropped again when the chunk unloads.
 */
public final class SnowChunkStorage {

    public static final String NBT_TAG = "SnowfallData";
    public static final String NBT_ENTRIES = "entries";
    public static final String NBT_WINTER_COVERED = "winterCovered";

    private static final Map<Integer, Map<Long, ChunkSnow>> SERVER_CHUNKS = new HashMap<Integer, Map<Long, ChunkSnow>>();
    private static final WeakHashMap<World, Object> LEGACY_LOGGING = new WeakHashMap<World, Object>();
    private static final WeakHashMap<World, Object> LEGACY_CHUNKS = new WeakHashMap<World, Object>();
    private static final Object CHECKED_NONE = new Object();
    /** Chunks that left the world this tick: Forge posts the unload event before the chunk is written to disk. */
    private static final Map<Integer, Map<Long, Chunk>> UNLOADING = new HashMap<Integer, Map<Long, Chunk>>();
    /** Snow of unloaded chunks that Forge may still revive from its dormant chunk cache without reading NBT. */
    private static final Map<Chunk, ChunkSnow> DORMANT = new WeakHashMap<Chunk, ChunkSnow>();

    private SnowChunkStorage() {}

    /** Loaded snow data for one 16x256x16 chunk. */
    public static final class ChunkSnow {

        private final byte[][] subChunks = new byte[16][];
        private int size;
        private boolean winterCovered;

        public synchronized int getLocal(int localX, int y, int localZ) {
            if (y < 0 || y > 255 || localX < 0 || localX > 15 || localZ < 0 || localZ > 15) {
                return 0;
            }
            byte[] sub = subChunks[y >> 4];
            if (sub == null) {
                return 0;
            }
            return sub[localIndex(localX, y, localZ)] & 255;
        }

        public synchronized boolean setLocal(int localX, int y, int localZ, int layers) {
            if (y < 0 || y > 255 || localX < 0 || localX > 15 || localZ < 0 || localZ > 15) {
                return false;
            }
            int value = Math.max(0, Math.min(255, layers));
            int subIndex = y >> 4;
            byte[] sub = subChunks[subIndex];
            int index = localIndex(localX, y, localZ);
            int old = sub == null ? 0 : sub[index] & 255;
            if (old == value) {
                return false;
            }
            if (value == 0) {
                if (sub != null) {
                    sub[index] = 0;
                    if (--size <= 0) {
                        size = 0;
                        subChunks[subIndex] = null;
                    }
                }
                return true;
            }
            if (sub == null) {
                sub = new byte[4096];
                subChunks[subIndex] = sub;
            }
            sub[index] = (byte) value;
            if (old == 0) {
                size++;
            }
            return true;
        }

        public synchronized int size() {
            return size;
        }

        public synchronized boolean isEmpty() {
            return size == 0;
        }

        public synchronized boolean isWinterCovered() {
            return winterCovered;
        }

        public synchronized void setWinterCovered(boolean covered) {
            this.winterCovered = covered;
        }

        /** Merges entries from another copy of the same chunk; existing in-memory entries win. */
        public synchronized void mergeFrom(ChunkSnow other) {
            if (other == null) {
                return;
            }
            if (other.isWinterCovered()) {
                winterCovered = true;
            }
            int[] packed = other.toPackedArray();
            for (int value : packed) {
                int layers = value & 15;
                if (layers <= 0) {
                    continue;
                }
                int localPos = value >>> 4;
                int localX = localPos >>> 12 & 15;
                int localZ = localPos >>> 8 & 15;
                int y = localPos & 255;
                if (getLocal(localX, y, localZ) == 0) {
                    setLocal(localX, y, localZ, layers);
                }
            }
        }

        /** Packs entries as (localPos << 4) | layers, localPos = (lx << 12) | (lz << 8) | y. */
        public synchronized int[] toPackedArray() {
            if (size == 0) {
                return new int[0];
            }
            int[] result = new int[size];
            int out = 0;
            for (int subIndex = 0; subIndex < 16; subIndex++) {
                byte[] sub = subChunks[subIndex];
                if (sub == null) {
                    continue;
                }
                int baseY = subIndex << 4;
                for (int index = 0; index < 4096; index++) {
                    int layers = sub[index] & 255;
                    if (layers != 0) {
                        int localY = index >> 8;
                        int localZ = index >> 4 & 15;
                        int localX = index & 15;
                        int localPos = localX << 12 | localZ << 8 | baseY + localY;
                        result[out++] = localPos << 4 | layers & 15;
                    }
                }
            }
            if (out != result.length) {
                int[] trimmed = new int[out];
                System.arraycopy(result, 0, trimmed, 0, out);
                return trimmed;
            }
            return result;
        }

        public static ChunkSnow fromPackedArray(int[] packed, boolean covered) {
            ChunkSnow chunk = new ChunkSnow();
            chunk.winterCovered = covered;
            if (packed != null) {
                for (int value : packed) {
                    int layers = value & 15;
                    if (layers <= 0) {
                        continue;
                    }
                    int localPos = value >>> 4;
                    int localX = localPos >>> 12 & 15;
                    int localZ = localPos >>> 8 & 15;
                    int y = localPos & 255;
                    chunk.setLocal(localX, y, localZ, layers);
                }
            }
            return chunk;
        }

        private static int localIndex(int localX, int y, int localZ) {
            return (y & 15) << 8 | (localZ & 15) << 4 | (localX & 15);
        }
    }

    public static ChunkSnow getChunk(int dimensionId, int chunkX, int chunkZ) {
        Map<Long, ChunkSnow> dimension = SERVER_CHUNKS.get(Integer.valueOf(dimensionId));
        if (dimension == null) {
            return null;
        }
        return dimension.get(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)));
    }

    public static ChunkSnow getOrCreateChunk(int dimensionId, int chunkX, int chunkZ) {
        Map<Long, ChunkSnow> dimension = SERVER_CHUNKS.get(Integer.valueOf(dimensionId));
        if (dimension == null) {
            dimension = new HashMap<Long, ChunkSnow>();
            SERVER_CHUNKS.put(Integer.valueOf(dimensionId), dimension);
        }
        long key = SnowLogging.chunkKey(chunkX, chunkZ);
        ChunkSnow chunk = dimension.get(Long.valueOf(key));
        if (chunk == null) {
            chunk = new ChunkSnow();
            dimension.put(Long.valueOf(key), chunk);
        }
        return chunk;
    }

    public static void putChunk(int dimensionId, int chunkX, int chunkZ, ChunkSnow chunk) {
        Map<Long, ChunkSnow> dimension = SERVER_CHUNKS.get(Integer.valueOf(dimensionId));
        if (dimension == null) {
            dimension = new HashMap<Long, ChunkSnow>();
            SERVER_CHUNKS.put(Integer.valueOf(dimensionId), dimension);
        }
        dimension.put(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)), chunk);
    }

    public static void removeChunk(int dimensionId, int chunkX, int chunkZ) {
        Map<Long, ChunkSnow> dimension = SERVER_CHUNKS.get(Integer.valueOf(dimensionId));
        if (dimension == null) {
            return;
        }
        dimension.remove(Long.valueOf(SnowLogging.chunkKey(chunkX, chunkZ)));
        if (dimension.isEmpty()) {
            SERVER_CHUNKS.remove(Integer.valueOf(dimensionId));
        }
    }

    public static void clearDimension(int dimensionId) {
        SERVER_CHUNKS.remove(Integer.valueOf(dimensionId));
        UNLOADING.remove(Integer.valueOf(dimensionId));
    }

    /** Drops everything when the server stops, so a crashed session cannot leak snow into the next world. */
    public static void clearAll() {
        SERVER_CHUNKS.clear();
        UNLOADING.clear();
        DORMANT.clear();
        LEGACY_LOGGING.clear();
        LEGACY_CHUNKS.clear();
    }

    /**
     * Schedules the snow of an unloading chunk for removal. The chunk is saved right after its unload event, so the
     * data has to stay available until {@link #dropUnloaded(World)} runs at the end of the tick.
     */
    public static void scheduleUnload(World world, Chunk chunk) {
        Integer dimensionId = Integer.valueOf(world.provider.dimensionId);
        if (getChunk(dimensionId.intValue(), chunk.xPosition, chunk.zPosition) == null) {
            return;
        }
        Map<Long, Chunk> unloading = UNLOADING.get(dimensionId);
        if (unloading == null) {
            unloading = new HashMap<Long, Chunk>();
            UNLOADING.put(dimensionId, unloading);
        }
        unloading.put(Long.valueOf(SnowLogging.chunkKey(chunk.xPosition, chunk.zPosition)), chunk);
    }

    /** Forgets the snow of chunks that were unloaded and saved during this tick and did not come back. */
    public static void dropUnloaded(World world) {
        int dimensionId = world.provider.dimensionId;
        Map<Long, Chunk> unloading = UNLOADING.remove(Integer.valueOf(dimensionId));
        if (unloading == null) {
            return;
        }
        for (Chunk chunk : unloading.values()) {
            if (world.getChunkProvider()
                .chunkExists(chunk.xPosition, chunk.zPosition)) {
                continue;
            }
            ChunkSnow snow = getChunk(dimensionId, chunk.xPosition, chunk.zPosition);
            if (snow != null) {
                DORMANT.put(chunk, snow);
                removeChunk(dimensionId, chunk.xPosition, chunk.zPosition);
            }
        }
    }

    /** Gives a chunk revived from Forge's dormant cache its snow back. */
    public static void restoreDormant(World world, Chunk chunk) {
        ChunkSnow snow = DORMANT.remove(chunk);
        int dimensionId = world.provider.dimensionId;
        if (snow != null && getChunk(dimensionId, chunk.xPosition, chunk.zPosition) == null) {
            putChunk(dimensionId, chunk.xPosition, chunk.zPosition, snow);
        }
    }

    public static int getLayers(int dimensionId, int x, int y, int z) {
        ChunkSnow chunk = getChunk(dimensionId, x >> 4, z >> 4);
        if (chunk == null) {
            return 0;
        }
        return chunk.getLocal(x & 15, y, z & 15);
    }

    public static boolean setLayers(World world, int x, int y, int z, int layers) {
        if (world == null || world.isRemote) {
            return false;
        }
        int clamped = Math.max(0, Math.min(255, layers));
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        ChunkSnow chunk = clamped > 0 ? getOrCreateChunk(world.provider.dimensionId, chunkX, chunkZ)
            : getChunk(world.provider.dimensionId, chunkX, chunkZ);
        if (chunk == null) {
            return false;
        }
        boolean changed = chunk.setLocal(x & 15, y, z & 15, clamped);
        if (changed) {
            if (chunk.isEmpty() && !chunk.isWinterCovered()) {
                removeChunk(world.provider.dimensionId, chunkX, chunkZ);
            }
            markChunkDirty(world, chunkX, chunkZ);
        }
        return changed;
    }

    public static boolean isWinterCovered(World world, int chunkX, int chunkZ) {
        if (world == null) {
            return false;
        }
        ChunkSnow chunk = getChunk(world.provider.dimensionId, chunkX, chunkZ);
        return chunk != null && chunk.isWinterCovered();
    }

    public static void setWinterCovered(World world, int chunkX, int chunkZ, boolean covered) {
        if (world == null || world.isRemote) {
            return;
        }
        ChunkSnow chunk = getChunk(world.provider.dimensionId, chunkX, chunkZ);
        if (chunk == null) {
            if (!covered) {
                return;
            }
            chunk = getOrCreateChunk(world.provider.dimensionId, chunkX, chunkZ);
        }
        if (chunk.isWinterCovered() != covered) {
            chunk.setWinterCovered(covered);
            markChunkDirty(world, chunkX, chunkZ);
        }
    }

    public static List<Long> snowyChunkKeys(int dimensionId) {
        Map<Long, ChunkSnow> dimension = SERVER_CHUNKS.get(Integer.valueOf(dimensionId));
        if (dimension == null || dimension.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> keys = new ArrayList<Long>();
        for (Map.Entry<Long, ChunkSnow> entry : dimension.entrySet()) {
            if (!entry.getValue()
                .isEmpty()) {
                keys.add(entry.getKey());
            }
        }
        return keys;
    }

    public static void markChunkDirty(World world, int chunkX, int chunkZ) {
        if (world == null || world.isRemote) {
            return;
        }
        if (world.getChunkProvider()
            .chunkExists(chunkX, chunkZ)) {
            Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
            if (chunk != null) {
                chunk.setChunkModified();
            }
        }
    }

    public static NBTTagCompound writeToNBT(ChunkSnow chunk) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setIntArray(NBT_ENTRIES, chunk.toPackedArray());
        tag.setBoolean(NBT_WINTER_COVERED, chunk.isWinterCovered());
        return tag;
    }

    public static ChunkSnow readFromNBT(NBTTagCompound tag) {
        if (tag == null) {
            return null;
        }
        int[] entries = tag.getIntArray(NBT_ENTRIES);
        boolean covered = tag.getBoolean(NBT_WINTER_COVERED);
        if ((entries == null || entries.length == 0) && !covered) {
            return new ChunkSnow();
        }
        return ChunkSnow.fromPackedArray(entries, covered);
    }

    /**
     * One-time migration of legacy WorldSavedData entries for a loaded chunk. Returns true when anything was migrated.
     */
    public static boolean migrateLegacy(World world, int chunkX, int chunkZ, ChunkSnow chunk) {
        if (world == null || world.isRemote) {
            return false;
        }
        boolean changed = false;
        SnowLoggingData legacyLogging = legacyLogging(world);
        if (legacyLogging != null) {
            Map<Long, Integer> oldEntries = legacyLogging.takeChunkEntries(chunkX, chunkZ);
            if (oldEntries != null && !oldEntries.isEmpty()) {
                for (Map.Entry<Long, Integer> entry : oldEntries.entrySet()) {
                    if (entry.getValue() == null || entry.getValue()
                        .intValue() <= 0) {
                        continue;
                    }
                    long key = entry.getKey()
                        .longValue();
                    int x = SnowLogging.xFromKey(key);
                    int y = SnowLogging.yFromKey(key);
                    int z = SnowLogging.zFromKey(key);
                    chunk.setLocal(
                        x & 15,
                        y,
                        z & 15,
                        entry.getValue()
                            .intValue());
                    changed = true;
                }
            }
        }
        SnowChunkData legacyChunks = legacyChunks(world);
        if (legacyChunks != null) {
            if (legacyChunks.takeCovered(chunkX, chunkZ)) {
                chunk.setWinterCovered(true);
                changed = true;
            }
        }
        return changed;
    }

    private static SnowLoggingData legacyLogging(World world) {
        Object cached = LEGACY_LOGGING.get(world);
        if (cached == null) {
            SnowLoggingData data = (SnowLoggingData) world.perWorldStorage
                .loadData(SnowLoggingData.class, SnowLoggingData.ID);
            cached = data == null ? CHECKED_NONE : data;
            LEGACY_LOGGING.put(world, cached);
        }
        return cached == CHECKED_NONE ? null : (SnowLoggingData) cached;
    }

    private static SnowChunkData legacyChunks(World world) {
        Object cached = LEGACY_CHUNKS.get(world);
        if (cached == null) {
            SnowChunkData data = (SnowChunkData) world.perWorldStorage.loadData(SnowChunkData.class, SnowChunkData.ID);
            cached = data == null ? CHECKED_NONE : data;
            LEGACY_CHUNKS.put(world, cached);
        }
        return cached == CHECKED_NONE ? null : (SnowChunkData) cached;
    }
}
