package com.marrybye.snowfall.common.tile;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;

import com.marrybye.snowfall.Config;

/** Stores the plant or fence hidden inside a snow-covered block and the current snow depth. */
public class TileEntitySnowCover extends TileEntity {

    private static final String ORIGINAL = "original";
    private static final String ORIGINAL_META = "originalMeta";
    private static final String LAYERS = "layers";

    private Block original = Blocks.tallgrass;
    private int originalMeta;
    private int layers = 1;

    public Block getOriginal() {
        return original;
    }

    public int getOriginalMeta() {
        return originalMeta;
    }

    public void setOriginal(Block original, int originalMeta) {
        this.original = original;
        this.originalMeta = originalMeta & 15;
    }

    public int getLayers() {
        return layers;
    }

    public void setLayers(int layers) {
        this.layers = Math.max(0, Math.min(Config.snowMaxLayers, layers));
    }

    public void addLayer() {
        setLayers(layers + 1);
    }

    public boolean removeLayer() {
        if (layers > 0) {
            layers--;
        }
        return layers > 0;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        String name = Block.blockRegistry.getNameForObject(original);
        tag.setString(ORIGINAL, name == null ? "" : name);
        tag.setInteger(ORIGINAL_META, originalMeta);
        tag.setByte(LAYERS, (byte) layers);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        String name = tag.getString(ORIGINAL);
        Block block = name.isEmpty() ? null : Block.getBlockFromName(name);
        original = block == null ? Blocks.tallgrass : block;
        originalMeta = tag.getInteger(ORIGINAL_META) & 15;
        layers = Math.max(1, Math.min(Config.snowMaxLayers, tag.getByte(LAYERS)));
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeToNBT(tag);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 1, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
        readFromNBT(packet.func_148857_g());
        if (worldObj != null) {
            worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
        }
    }
}
