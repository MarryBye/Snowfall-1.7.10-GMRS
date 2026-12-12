package com.marrybye.snowfall.common.world;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * Persistent per-dimension map of visual snow depths. It is deliberately not a tile entity: the original block stays in
 * the world, so fences, doors, chests and anvils keep their normal logic.
 */
public class SnowLoggingData extends WorldSavedData {

    public static final String ID = "snowfall_snowlogging";

    private final Map<Long, Integer> layers = new HashMap<Long, Integer>();

    public SnowLoggingData() {
        super(ID);
    }

    public SnowLoggingData(String id) {
        super(id);
    }

    public static SnowLoggingData get(World world) {
        SnowLoggingData data = (SnowLoggingData) world.mapStorage.loadData(SnowLoggingData.class, ID);
        if (data == null) {
            data = new SnowLoggingData();
            world.mapStorage.setData(ID, data);
        }
        return data;
    }

    public int get(int x, int y, int z) {
        Integer value = layers.get(SnowLogging.key(x, y, z));
        return value == null ? 0 : value;
    }

    public void set(int x, int y, int z, int count) {
        layers.put(SnowLogging.key(x, y, z), count);
        markDirty();
    }

    public void remove(int x, int y, int z) {
        if (layers.remove(SnowLogging.key(x, y, z)) != null) {
            markDirty();
        }
    }

    public Map<Long, Integer> entries() {
        return layers;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        layers.clear();
        NBTTagList list = tag.getTagList("layers", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            int x = entry.getInteger("x");
            int y = entry.getInteger("y");
            int z = entry.getInteger("z");
            int count = entry.getByte("layers") & 255;
            if (count > 0) {
                layers.put(SnowLogging.key(x, y, z), count);
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<Long, Integer> entry : layers.entrySet()) {
            NBTTagCompound item = new NBTTagCompound();
            long key = entry.getKey();
            item.setInteger("x", SnowLogging.xFromKey(key));
            item.setInteger("y", SnowLogging.yFromKey(key));
            item.setInteger("z", SnowLogging.zFromKey(key));
            item.setByte("layers", (byte) (int) entry.getValue());
            list.appendTag(item);
        }
        tag.setTag("layers", list);
    }
}
