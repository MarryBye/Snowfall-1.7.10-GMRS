package com.marrybye.snowfall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

import cpw.mods.fml.common.FMLCommonHandler;

/**
 * Loads the Biomes O' Plenty compatibility mixin only at the late mixin phase, after FML has made the optional mod jars
 * available to the class loader. Loading it as an early pseudo mixin made BOP's own classes fail to define during
 * pre-initialization.
 */
@LateMixin
public class SnowfallLateMixins implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.snowfall.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        if (!FMLCommonHandler.instance()
            .getSide()
            .isClient() || loadedMods == null || !loadedMods.contains("BiomesOPlenty")) {
            return Collections.emptyList();
        }
        List<String> mixins = new ArrayList<String>();
        mixins.add("MixinBopPlantColor");
        return mixins;
    }
}
