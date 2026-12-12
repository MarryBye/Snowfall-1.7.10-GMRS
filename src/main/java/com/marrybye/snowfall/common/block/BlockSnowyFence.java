package com.marrybye.snowfall.common.block;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.block.BlockFence;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.tile.TileEntitySnowCover;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A wooden fence with snow on top of it, stored in the same block. */
public class BlockSnowyFence extends BlockFence {

    public BlockSnowyFence() {
        super("snowfall:snowy_fence", Material.wood);
        setBlockName("snowfall.snowy_fence");
        setHardness(2.0F);
        setResistance(5.0F);
        setStepSound(soundTypeWood);
        setLightOpacity(0);
        setTickRandomly(true);
    }

    @Override
    public boolean hasTileEntity(int meta) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, int meta) {
        return new TileEntitySnowCover();
    }

    @Override
    public int getRenderType() {
        return ModBlocks.snowCoverRenderId;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon("planks_oak");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return Blocks.fence.getIcon(side, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
        TileEntitySnowCover cover = tile(world, x, y, z);
        if (cover != null && cover.getOriginal() != null) {
            return cover.getOriginal()
                .getIcon(world, x, y, z, side);
        }
        return super.getIcon(world, x, y, z, side);
    }

    @Override
    public Item getItemDropped(int meta, Random random, int fortune) {
        return null;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
        ArrayList<ItemStack> drops = new ArrayList<ItemStack>();
        TileEntitySnowCover cover = tile(world, x, y, z);
        if (cover != null) {
            Item item = Item.getItemFromBlock(cover.getOriginal());
            if (item != null) {
                drops.add(new ItemStack(item, 1, cover.getOriginalMeta()));
            }
            if (cover.getLayers() > 0) {
                drops.add(new ItemStack(Items.snowball, cover.getLayers()));
            }
        }
        return drops;
    }

    @Override
    public ItemStack getPickBlock(MovingObjectPosition target, World world, int x, int y, int z) {
        TileEntitySnowCover cover = tile(world, x, y, z);
        if (cover != null) {
            Item item = Item.getItemFromBlock(cover.getOriginal());
            if (item != null) {
                return new ItemStack(item, 1, cover.getOriginalMeta());
            }
        }
        return null;
    }

    @Override
    public void updateTick(World world, int x, int y, int z, Random random) {
        if (!Config.snowMelting || world.isRemote) {
            return;
        }
        boolean bright = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11;
        boolean warm = !SnowSupport.isSnowyBiome(world, x, z);
        if (!bright && !warm) {
            return;
        }
        TileEntitySnowCover cover = tile(world, x, y, z);
        if (cover == null) {
            world.setBlockToAir(x, y, z);
            return;
        }
        if (cover.removeLayer()) {
            world.markBlockForUpdate(x, y, z);
        } else {
            world.setBlock(x, y, z, cover.getOriginal(), cover.getOriginalMeta(), 3);
        }
    }

    private TileEntitySnowCover tile(IBlockAccess world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof TileEntitySnowCover ? (TileEntitySnowCover) tile : null;
    }
}
