package com.marrybye.snowfall.common.block;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;

import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

import cpw.mods.fml.common.registry.GameRegistry;

public final class ModBlocks {

    public static Block powderSnow;
    public static Block snowyPlant;
    public static Block snowyFence;
    public static int snowCoverRenderId = -1;

    private ModBlocks() {}

    public static void init() {
        powderSnow = new BlockPowderSnow();
        GameRegistry.registerBlock(powderSnow, "powder_snow");

        snowyPlant = new BlockSnowyPlant();
        GameRegistry.registerBlock(snowyPlant, (Class<? extends ItemBlock>) null, "snowy_plant");

        snowyFence = new BlockSnowyFence();
        GameRegistry.registerBlock(snowyFence, (Class<? extends ItemBlock>) null, "snowy_fence");

        GameRegistry.registerTileEntity(TileEntitySnowCover.class, "snowfall.snow_cover");
    }
}
