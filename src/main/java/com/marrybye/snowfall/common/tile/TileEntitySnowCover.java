package com.marrybye.snowfall.common.tile;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * The block hidden inside a snowlogged snow layer. A snowlogged position is a real {@code Blocks.snow_layer} block, so
 * the snow is visible, diggable and obeys vanilla snow rules; the plant, fence, door or anvil that it replaces is kept
 * here and rendered from this tile entity. Breaking or fully digging out the snow restores the stored block.
 *
 * <p>
 * Doors and double plants occupy two blocks. Only the lower half is turned into snow: the lower metadata is stored in
 * {@link #containedMeta} and the upper half metadata in {@link #upperMeta}. The upper block is removed from the world
 * and restored together with the lower half.
 */
public class TileEntitySnowCover extends TileEntity {

    private static final String BLOCK = "block";
    private static final String META = "meta";
    private static final String UPPER_META = "upperMeta";

    private Block containedBlock = Blocks.air;
    private int containedMeta;
    private int upperMeta = -1;

    public Block getContainedBlock() {
        return containedBlock;
    }

    public int getContainedMeta() {
        return containedMeta;
    }

    public int getUpperMeta() {
        return upperMeta;
    }

    public boolean hasUpperPart() {
        return upperMeta >= 0;
    }

    public void setContained(Block block, int meta, int upper) {
        containedBlock = block == null ? Blocks.air : block;
        containedMeta = meta & 15;
        upperMeta = upper < 0 ? -1 : upper & 15;
        markDirty();
    }

    /** The state is already in the world metadata; only the contained block has to be synchronized. */
    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeContained(tag);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 1, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
        readContained(packet.func_148857_g());
        if (worldObj != null) {
            worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
        }
    }

    private void writeContained(NBTTagCompound tag) {
        if (containedBlock == null || containedBlock == Blocks.air) {
            return;
        }
        String name = Block.blockRegistry.getNameForObject(containedBlock);
        if (name == null) {
            return;
        }
        tag.setString(BLOCK, name);
        tag.setByte(META, (byte) containedMeta);
        if (upperMeta >= 0) {
            tag.setByte(UPPER_META, (byte) upperMeta);
        }
    }

    private void readContained(NBTTagCompound tag) {
        containedBlock = Blocks.air;
        containedMeta = 0;
        upperMeta = -1;
        if (!tag.hasKey(BLOCK)) {
            return;
        }
        Block block = Block.getBlockFromName(tag.getString(BLOCK));
        if (block != null) {
            containedBlock = block;
            containedMeta = tag.getByte(META) & 15;
            upperMeta = tag.hasKey(UPPER_META) ? tag.getByte(UPPER_META) & 15 : -1;
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeContained(tag);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readContained(tag);
    }

    /**
     * 1.7.10 calls this on every metadata change. Snow depth lives in the snow layer metadata and must not destroy the
     * stored block; only a real block change (the snow being replaced or removed) does.
     */
    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
        int z) {
        return oldBlock != newBlock;
    }

    /** The hidden plant, fence or door can be taller than the snow block; do not cull it at chunk edges. */
    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        double height = hasUpperPart() ? 2.0D : 1.5D;
        return AxisAlignedBB.getBoundingBox(xCoord, yCoord, zCoord, xCoord + 1.0D, yCoord + height, zCoord + 1.0D);
    }
}
