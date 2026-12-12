package com.marrybye.snowfall.common.block;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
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

/**
 * A flower, grass or sapling with snow in the same block. The original block is stored in the tile entity and is
 * rendered by the custom block renderer.
 */
public class BlockSnowyPlant extends Block {

    public BlockSnowyPlant() {
        super(Material.plants);
        setBlockName("snowfall.snowy_plant");
        setHardness(0.0F);
        setStepSound(soundTypeGrass);
        setLightOpacity(0);
        setTickRandomly(true);
        setBlockBounds(0.1F, 0.0F, 0.1F, 0.9F, 0.8F, 0.9F);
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
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        blockIcon = register.registerIcon("tallgrass");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return Blocks.tallgrass.getIcon(side, meta);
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

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
        if (world.isRemote) {
            return;
        }
        if (SnowSupport.canSupportSnow(world, x, y - 1, z)) {
            return;
        }
        TileEntitySnowCover cover = tile(world, x, y, z);
        if (cover != null) {
            Item item = Item.getItemFromBlock(cover.getOriginal());
            if (item != null) {
                dropBlockAsItem(world, x, y, z, new ItemStack(item, 1, cover.getOriginalMeta()));
            }
            if (cover.getLayers() > 0) {
                dropBlockAsItem(world, x, y, z, new ItemStack(Items.snowball, cover.getLayers()));
            }
        }
        world.setBlockToAir(x, y, z);
    }

    private TileEntitySnowCover tile(IBlockAccess world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof TileEntitySnowCover ? (TileEntitySnowCover) tile : null;
    }
}
