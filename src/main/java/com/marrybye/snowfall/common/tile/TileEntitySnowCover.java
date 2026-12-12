package com.marrybye.snowfall.common.tile;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * Stores the snow depth of a snowlogged block. 1.7.10 holds one block per position, so the snow shares the block with
 * the original plant, fence, door or anvil and the block itself stays untouched. A depth of zero means "no snow".
 */
public class TileEntitySnowCover extends TileEntity {

    public static final int MAX_LAYERS = 8;

    private static final String LAYERS = "layers";

    private int layers;

    public int getLayers() {
        return layers;
    }

    public void setLayers(int layers) {
        this.layers = Math.max(0, Math.min(MAX_LAYERS, layers));
    }

    public void addLayer() {
        setLayers(layers + 1);
    }

    public int removeLayers(int count) {
        int removed = Math.min(Math.max(0, count), layers);
        setLayers(layers - removed);
        return removed;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setByte(LAYERS, (byte) layers);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        setLayers(tag.getByte(LAYERS));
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

    /**
     * Metadata changes (a door opening, an anvil taking damage) must keep the snow. Only a real block change removes
     * the tile entity.
     */
    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
        int z) {
        return oldBlock != newBlock;
    }
}
