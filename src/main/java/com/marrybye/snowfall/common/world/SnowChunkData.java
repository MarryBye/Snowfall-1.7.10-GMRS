package com.marrybye.snowfall.common.world;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * Per-world marker of chunks that were already covered by absolute winter. New chunks are marked by the world
 * generator; old chunks get one coverage pass when they load and are marked afterwards. This keeps the retrofit
 * one-time instead of re-snowing a chunk on every load.
 */
public class SnowChunkData extends WorldSavedData {

    private static final String DATA_NAME = "snowfall_chunks";

    private final Set<Long> covered = new HashSet<Long>();

    public SnowChunkData() {
        super(DATA_NAME);
    }

    public SnowChunkData(String name) {
        super(name);
    }

    public static SnowChunkData get(World world) {
        SnowChunkData data = (SnowChunkData) world.perWorldStorage.loadData(SnowChunkData.class, DATA_NAME);
        if (data == null) {
            data = new SnowChunkData();
            world.perWorldStorage.setData(DATA_NAME, data);
        }
        return data;
    }

    public boolean isCovered(int chunkX, int chunkZ) {
        return covered.contains(key(chunkX, chunkZ));
    }

    public void markCovered(int chunkX, int chunkZ) {
        if (covered.add(key(chunkX, chunkZ))) {
            markDirty();
        }
    }

    private static long key(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ (chunkZ & 0xFFFFFFFFL);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        covered.clear();
        NBTTagList chunks = tag.getTagList("chunks", 10);
        for (int i = 0; i < chunks.tagCount(); i++) {
            NBTTagCompound chunk = chunks.getCompoundTagAt(i);
            covered.add(key(chunk.getInteger("x"), chunk.getInteger("z")));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList chunks = new NBTTagList();
        for (long key : covered) {
            NBTTagCompound chunk = new NBTTagCompound();
            chunk.setInteger("x", (int) (key >> 32));
            chunk.setInteger("z", (int) key);
            chunks.appendTag(chunk);
        }
        tag.setTag("chunks", chunks);
    }
}
