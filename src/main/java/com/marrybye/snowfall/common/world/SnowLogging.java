package com.marrybye.snowfall.common.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.Material;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.block.ModBlocks;
import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

/** Converts plants and fences into snow-covered blocks that keep the original block in a tile entity. */
public final class SnowLogging {

    private SnowLogging() {}

    public static boolean canSnowlog(Block block) {
        if (block == ModBlocks.snowyPlant || block == ModBlocks.snowyFence) {
            return true;
        }
        if (block.hasTileEntity()) {
            return false;
        }
        if (block instanceof BlockFence) {
            return true;
        }
        if (block instanceof BlockCrops || block instanceof BlockStem
            || block instanceof BlockCocoa
            || block instanceof BlockDoublePlant) {
            return false;
        }
        if (block instanceof BlockBush || block.getRenderType() == 1) {
            return true;
        }
        Material material = block.getMaterial();
        return material == Material.plants || material == Material.vine;
    }

    public static boolean snowlog(World world, int x, int y, int z) {
        if (!Config.enabled || !Config.snowLogging) {
            return false;
        }
        Block block = world.getBlock(x, y, z);
        if (block == ModBlocks.snowyPlant || block == ModBlocks.snowyFence) {
            TileEntitySnowCover cover = tile(world, x, y, z);
            if (cover != null) {
                cover.addLayer();
                world.markBlockForUpdate(x, y, z);
                return true;
            }
            return false;
        }
        if (!canSnowlog(block) || !SnowSupport.canSupportSnow(world, x, y - 1, z)) {
            return false;
        }

        int meta = world.getBlockMetadata(x, y, z) & 15;
        Block wrapper = block instanceof BlockFence ? ModBlocks.snowyFence : ModBlocks.snowyPlant;
        if (!world.setBlock(x, y, z, wrapper, meta, 3)) {
            return false;
        }
        TileEntitySnowCover cover = tile(world, x, y, z);
        if (cover == null) {
            cover = new TileEntitySnowCover();
            cover.xCoord = x;
            cover.yCoord = y;
            cover.zCoord = z;
            world.setTileEntity(x, y, z, cover);
        }
        cover.setOriginal(block, meta);
        cover.setLayers(1);
        world.markBlockForUpdate(x, y, z);
        return true;
    }

    public static boolean isSnowlogged(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return block == ModBlocks.snowyPlant || block == ModBlocks.snowyFence;
    }

    private static TileEntitySnowCover tile(World world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof TileEntitySnowCover ? (TileEntitySnowCover) tile : null;
    }
}
