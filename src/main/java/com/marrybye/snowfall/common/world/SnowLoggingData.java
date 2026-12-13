package com.marrybye.snowfall.common.world;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * Persistent per-dimension map of visual snow depths, indexed by chunk for O(1) chunk synchronization and amortized
 * cleanup. It is deliberately not a tile entity: the original block stays in the world, so fences, doors, chests and
 * anvils keep their normal logic.
 */
public class SnowLoggingData extends WorldSavedData {

    public static final String ID = "snowfall_snowlogging";

    private final Map<Long, Map<Long, Integer>> byChunk = new HashMap<Long, Map<Long, Integer>>();

    public SnowLoggingData() {
        super(ID);
    }

    public SnowLoggingData(String id) {
        super(id);
    }

    public static SnowLoggingData get(World world) {
        SnowLoggingData data = (SnowLoggingData) world.perWorldStorage.loadData(SnowLoggingData.class, ID);
        if (data == null) {
            data = new SnowLoggingData();
            world.perWorldStorage.setData(ID, data);
        }
        return data;
    }

    public int get(int x, int y, int z) {
        Map<Long, Integer> chunk = byChunk.get(SnowLogging.chunkKey(x >> 4, z >> 4));
        if (chunk == null) {
            return 0;
        }
        Integer value = chunk.get(SnowLogging.key(x, y, z));
        return value == null ? 0 : value;
    }

    public void set(int x, int y, int z, int count) {
        long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
        Map<Long, Integer> chunk = byChunk.get(cKey);
        if (chunk == null) {
            chunk = new HashMap<Long, Integer>();
            byChunk.put(cKey, chunk);
        }
        chunk.put(SnowLogging.key(x, y, z), count);
        markDirty();
    }

    public void remove(int x, int y, int z) {
        long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
        Map<Long, Integer> chunk = byChunk.get(cKey);
        if (chunk == null) {
            return;
        }
        if (chunk.remove(SnowLogging.key(x, y, z)) != null) {
            if (chunk.isEmpty()) {
                byChunk.remove(cKey);
            }
            markDirty();
        }
    }

    public Map<Long, Integer> getChunkEntries(int chunkX, int chunkZ) {
        Map<Long, Integer> chunk = byChunk.get(SnowLogging.chunkKey(chunkX, chunkZ));
        return chunk == null ? Collections.<Long, Integer>emptyMap() : chunk;
    }

    public Map<Long, Integer> getChunkEntriesByKey(long chunkKey) {
        return byChunk.get(chunkKey);
    }

    public Set<Long> chunkKeys() {
        return byChunk.keySet();
    }

    public void removeEmptyChunk(long chunkKey) {
        Map<Long, Integer> chunk = byChunk.get(chunkKey);
        if (chunk != null && chunk.isEmpty()) {
            byChunk.remove(chunkKey);
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        byChunk.clear();
        NBTTagList list = tag.getTagList("layers", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int x = entry.getInteger("x");
            int y = entry.getInteger("y");
            int z = entry.getInteger("z");
            int count = entry.getByte("layers") & 255;
            if (count > 0) {
                long cKey = SnowLogging.chunkKey(x >> 4, z >> 4);
                Map<Long, Integer> chunk = byChunk.get(cKey);
                if (chunk == null) {
                    chunk = new HashMap<Long, Integer>();
                    byChunk.put(cKey, chunk);
                }
                chunk.put(SnowLogging.key(x, y, z), count);
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Map<Long, Integer> chunk : byChunk.values()) {
            for (Map.Entry<Long, Integer> entry : chunk.entrySet()) {
                NBTTagCompound item = new NBTTagCompound();
                long key = entry.getKey();
                item.setInteger("x", SnowLogging.xFromKey(key));
                item.setInteger("y", SnowLogging.yFromKey(key));
                item.setInteger("z", SnowLogging.zFromKey(key));
                item.setByte("layers", (byte) (int) entry.getValue());
                list.appendTag(item);
            }
        }
        tag.setTag("layers", list);
    }
}
