package com.marrybye.snowfall.common.item;

import net.minecraft.item.Item;

import cpw.mods.fml.common.registry.GameRegistry;

public final class ModItems {

    public static Item powderSnowBucket;

    private ModItems() {}

    public static void init() {
        powderSnowBucket = new ItemPowderSnowBucket();
        GameRegistry.registerItem(powderSnowBucket, "powder_snow_bucket");
    }
}
