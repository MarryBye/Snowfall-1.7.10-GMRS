package com.marrybye.snowfall.common.block;

import net.minecraft.block.Block;

import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

import cpw.mods.fml.common.registry.GameRegistry;

public final class ModBlocks {

    public static Block powderSnow;

    private ModBlocks() {}

    public static void init() {
        powderSnow = new BlockPowderSnow();
        GameRegistry.registerBlock(powderSnow, "powder_snow");

        GameRegistry.registerTileEntity(TileEntitySnowCover.class, "snowfall.snow_cover");
    }
}
