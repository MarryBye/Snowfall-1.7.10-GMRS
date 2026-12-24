package com.marrybye.snowfall.common.network;

import java.nio.charset.StandardCharsets;

import com.marrybye.snowfall.Config;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

/** Server-to-client snapshot of the gameplay configuration. Client-only options are not part of it. */
public class SnowConfigSyncMessage implements IMessage {

    private Config.Snapshot snapshot;

    public SnowConfigSyncMessage() {
        this.snapshot = new Config.Snapshot();
    }

    public SnowConfigSyncMessage(Config.Snapshot snapshot) {
        this.snapshot = snapshot == null ? new Config.Snapshot() : snapshot;
    }

    public Config.Snapshot getSnapshot() {
        return snapshot;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        Config.Snapshot s = new Config.Snapshot();
        s.enabled = buf.readBoolean();
        s.absoluteWinter = buf.readBoolean();
        s.forceWinterWeather = buf.readBoolean();
        s.snowyLeaves = buf.readBoolean();
        s.snowyPlants = buf.readBoolean();
        s.absoluteWinterDimensions = readIntArray(buf);
        s.excludedDimensions = readIntArray(buf);
        s.extraSnowyBiomes = readStringArray(buf);
        s.excludedBiomes = readStringArray(buf);
        s.snowAccumulation = buf.readBoolean();
        s.snowAccumulationIntervalTicks = buf.readInt();
        s.snowAccumulationAttempts = buf.readInt();
        s.snowAccumulationRadius = buf.readInt();
        s.snowMaxLayers = buf.readInt();
        s.snowMaxHeight = buf.readInt();
        s.snowUnderTrees = buf.readBoolean();
        s.snowOnLeaves = buf.readBoolean();
        s.snowMelting = buf.readBoolean();
        s.snowSmoothing = buf.readBoolean();
        s.snowWorldgenUnderTrees = buf.readBoolean();
        s.snowWorldgenTopLayers = buf.readBoolean();
        s.freezeWater = buf.readBoolean();
        s.freezeWaterDepth = buf.readInt();
        s.quenchSurfaceLava = buf.readBoolean();
        s.retrofitExistingChunks = buf.readBoolean();
        s.visualSnowCover = buf.readBoolean();
        s.snowLogging = buf.readBoolean();
        s.realSnowLogging = buf.readBoolean();
        s.snowlogBlockWhitelist = readStringArray(buf);
        s.snowlogBlockBlacklist = readStringArray(buf);
        s.plantTintWhitelist = readStringArray(buf);
        s.plantTintBlacklist = readStringArray(buf);
        s.leafTintWhitelist = readStringArray(buf);
        s.leafTintBlacklist = readStringArray(buf);
        s.powderSnowWorldgen = buf.readBoolean();
        s.powderSnowFreezing = buf.readBoolean();
        s.powderSnowDamageInterval = buf.readInt();
        s.powderSnowBootsWalk = buf.readBoolean();
        s.powderSnowExtinguishFire = buf.readBoolean();
        // Servers with an older version do not send this value.
        s.desertSandstorm = buf.isReadable() && buf.readBoolean();
        this.snapshot = s;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        Config.Snapshot s = snapshot;
        buf.writeBoolean(s.enabled);
        buf.writeBoolean(s.absoluteWinter);
        buf.writeBoolean(s.forceWinterWeather);
        buf.writeBoolean(s.snowyLeaves);
        buf.writeBoolean(s.snowyPlants);
        writeIntArray(buf, s.absoluteWinterDimensions);
        writeIntArray(buf, s.excludedDimensions);
        writeStringArray(buf, s.extraSnowyBiomes);
        writeStringArray(buf, s.excludedBiomes);
        buf.writeBoolean(s.snowAccumulation);
        buf.writeInt(s.snowAccumulationIntervalTicks);
        buf.writeInt(s.snowAccumulationAttempts);
        buf.writeInt(s.snowAccumulationRadius);
        buf.writeInt(s.snowMaxLayers);
        buf.writeInt(s.snowMaxHeight);
        buf.writeBoolean(s.snowUnderTrees);
        buf.writeBoolean(s.snowOnLeaves);
        buf.writeBoolean(s.snowMelting);
        buf.writeBoolean(s.snowSmoothing);
        buf.writeBoolean(s.snowWorldgenUnderTrees);
        buf.writeBoolean(s.snowWorldgenTopLayers);
        buf.writeBoolean(s.freezeWater);
        buf.writeInt(s.freezeWaterDepth);
        buf.writeBoolean(s.quenchSurfaceLava);
        buf.writeBoolean(s.retrofitExistingChunks);
        buf.writeBoolean(s.visualSnowCover);
        buf.writeBoolean(s.snowLogging);
        buf.writeBoolean(s.realSnowLogging);
        writeStringArray(buf, s.snowlogBlockWhitelist);
        writeStringArray(buf, s.snowlogBlockBlacklist);
        writeStringArray(buf, s.plantTintWhitelist);
        writeStringArray(buf, s.plantTintBlacklist);
        writeStringArray(buf, s.leafTintWhitelist);
        writeStringArray(buf, s.leafTintBlacklist);
        buf.writeBoolean(s.powderSnowWorldgen);
        buf.writeBoolean(s.powderSnowFreezing);
        buf.writeInt(s.powderSnowDamageInterval);
        buf.writeBoolean(s.powderSnowBootsWalk);
        buf.writeBoolean(s.powderSnowExtinguishFire);
        buf.writeBoolean(s.desertSandstorm);
    }

    private static void writeIntArray(ByteBuf buf, int[] values) {
        int[] safe = values == null ? new int[0] : values;
        buf.writeInt(safe.length);
        for (int value : safe) {
            buf.writeInt(value);
        }
    }

    private static int[] readIntArray(ByteBuf buf) {
        int length = Math.min(buf.readInt(), 4096);
        int[] values = new int[length];
        for (int i = 0; i < length; i++) {
            values[i] = buf.readInt();
        }
        return values;
    }

    private static void writeStringArray(ByteBuf buf, String[] values) {
        String[] safe = values == null ? new String[0] : values;
        buf.writeInt(safe.length);
        for (String value : safe) {
            byte[] bytes = (value == null ? "" : value).getBytes(StandardCharsets.UTF_8);
            buf.writeInt(bytes.length);
            buf.writeBytes(bytes);
        }
    }

    private static String[] readStringArray(ByteBuf buf) {
        int length = Math.min(buf.readInt(), 4096);
        String[] values = new String[length];
        for (int i = 0; i < length; i++) {
            int size = Math.min(buf.readInt(), 65536);
            byte[] bytes = new byte[size];
            buf.readBytes(bytes);
            values[i] = new String(bytes, StandardCharsets.UTF_8);
        }
        return values;
    }
}
