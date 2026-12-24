package com.marrybye.snowfall.client;

import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;

import com.marrybye.mbui.api.MbConfigCategory;
import com.marrybye.mbui.api.MbConfigScreenBuilder;
import com.marrybye.mbui.api.MbConfigScreenProvider;
import com.marrybye.mbui.ui.UiIcons;
import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.enchantment.EnchantmentTrailblazer;

public class SnowConfigProvider implements MbConfigScreenProvider {

    @Override
    public String getModId() {
        return Snowfall.MODID;
    }

    @Override
    public String getTitleKey() {
        return "config.snowfall.title";
    }

    @Override
    public void build(MbConfigScreenBuilder builder) {
        MbConfigCategory general = builder.category("general", "config.snowfall.category.general", UiIcons.COMPASS);
        builder.bool(
            general,
            "config.snowfall.enabled",
            "config.snowfall.enabled.tooltip",
            () -> Config.enabled,
            value -> Config.enabled = value,
            true);
        builder.bool(
            general,
            "config.snowfall.debugLogging",
            "config.snowfall.debugLogging.tooltip",
            () -> Config.debugLogging,
            value -> Config.debugLogging = value,
            false);
        builder.bool(
            general,
            "config.snowfall.absoluteWinter",
            "config.snowfall.absoluteWinter.tooltip",
            () -> Config.absoluteWinter,
            value -> Config.absoluteWinter = value,
            false);
        builder.bool(
            general,
            "config.snowfall.forceWinterWeather",
            "config.snowfall.forceWinterWeather.tooltip",
            () -> Config.forceWinterWeather,
            value -> Config.forceWinterWeather = value,
            false);
        builder.string(
            general,
            "config.snowfall.absoluteWinterDimensions",
            "config.snowfall.absoluteWinterDimensions.tooltip",
            () -> Config.joinIntList(Config.absoluteWinterDimensions),
            value -> Config.absoluteWinterDimensions = Config.parseIntList(value),
            "0");
        builder.string(
            general,
            "config.snowfall.excludedDimensions",
            "config.snowfall.excludedDimensions.tooltip",
            () -> Config.joinIntList(Config.excludedDimensions),
            value -> Config.excludedDimensions = Config.parseIntList(value),
            "-1, 1");
        builder.string(
            general,
            "config.snowfall.extraSnowyBiomes",
            "config.snowfall.extraSnowyBiomes.tooltip",
            () -> Config.joinList(Config.extraSnowyBiomes),
            value -> Config.extraSnowyBiomes = Config.parseList(value),
            "");
        builder.string(
            general,
            "config.snowfall.excludedBiomes",
            "config.snowfall.excludedBiomes.tooltip",
            () -> Config.joinList(Config.excludedBiomes),
            value -> Config.excludedBiomes = Config.parseList(value),
            "");
        builder.bool(
            general,
            "config.snowfall.snowyLeaves",
            "config.snowfall.snowyLeaves.tooltip",
            () -> Config.snowyLeaves,
            value -> Config.snowyLeaves = value,
            true);
        builder.bool(
            general,
            "config.snowfall.snowyPlants",
            "config.snowfall.snowyPlants.tooltip",
            () -> Config.snowyPlants,
            value -> Config.snowyPlants = value,
            true);
        builder.bool(
            general,
            "config.snowfall.visualSnowCover",
            "config.snowfall.visualSnowCover.tooltip",
            () -> Config.visualSnowCover,
            value -> Config.visualSnowCover = value,
            true);
        builder.bool(
            general,
            "config.snowfall.snowLogging",
            "config.snowfall.snowLogging.tooltip",
            () -> Config.snowLogging,
            value -> Config.snowLogging = value,
            true);
        builder.bool(
            general,
            "config.snowfall.realSnowLogging",
            "config.snowfall.realSnowLogging.tooltip",
            () -> Config.realSnowLogging,
            value -> Config.realSnowLogging = value,
            true);
        builder.string(
            general,
            "config.snowfall.snowlogBlockWhitelist",
            "config.snowfall.snowlogBlockWhitelist.tooltip",
            () -> Config.joinList(Config.snowlogBlockWhitelist),
            value -> Config.snowlogBlockWhitelist = Config.parseList(value),
            "");
        builder.string(
            general,
            "config.snowfall.snowlogBlockBlacklist",
            "config.snowfall.snowlogBlockBlacklist.tooltip",
            () -> Config.joinList(Config.snowlogBlockBlacklist),
            value -> Config.snowlogBlockBlacklist = Config.parseList(value),
            "");
        builder.string(
            general,
            "config.snowfall.plantTintWhitelist",
            "config.snowfall.plantTintWhitelist.tooltip",
            () -> Config.joinList(Config.plantTintWhitelist),
            value -> Config.plantTintWhitelist = Config.parseList(value),
            "");
        builder.string(
            general,
            "config.snowfall.plantTintBlacklist",
            "config.snowfall.plantTintBlacklist.tooltip",
            () -> Config.joinList(Config.plantTintBlacklist),
            value -> Config.plantTintBlacklist = Config.parseList(value),
            "");
        builder.string(
            general,
            "config.snowfall.leafTintWhitelist",
            "config.snowfall.leafTintWhitelist.tooltip",
            () -> Config.joinList(Config.leafTintWhitelist),
            value -> Config.leafTintWhitelist = Config.parseList(value),
            "");
        builder.string(
            general,
            "config.snowfall.leafTintBlacklist",
            "config.snowfall.leafTintBlacklist.tooltip",
            () -> Config.joinList(Config.leafTintBlacklist),
            value -> Config.leafTintBlacklist = Config.parseList(value),
            "");

        MbConfigCategory snow = builder.category("snow", "config.snowfall.category.snow", UiIcons.LEAVES);
        builder.bool(
            snow,
            "config.snowfall.snowAccumulation",
            "config.snowfall.snowAccumulation.tooltip",
            () -> Config.snowAccumulation,
            value -> Config.snowAccumulation = value,
            true);
        builder.integer(
            snow,
            "config.snowfall.snowAccumulationIntervalTicks",
            "config.snowfall.snowAccumulationIntervalTicks.tooltip",
            () -> Config.snowAccumulationIntervalTicks,
            value -> Config.snowAccumulationIntervalTicks = value,
            40,
            1,
            1200,
            20);
        builder.integer(
            snow,
            "config.snowfall.snowAccumulationAttempts",
            "config.snowfall.snowAccumulationAttempts.tooltip",
            () -> Config.snowAccumulationAttempts,
            value -> Config.snowAccumulationAttempts = value,
            8,
            0,
            64);
        builder.integer(
            snow,
            "config.snowfall.snowAccumulationRadius",
            "config.snowfall.snowAccumulationRadius.tooltip",
            () -> Config.snowAccumulationRadius,
            value -> Config.snowAccumulationRadius = value,
            2,
            0,
            8);
        builder.integer(
            snow,
            "config.snowfall.snowMaxLayers",
            "config.snowfall.snowMaxLayers.tooltip",
            () -> Config.snowMaxLayers,
            value -> Config.snowMaxLayers = value,
            4,
            1,
            8);
        builder.integer(
            snow,
            "config.snowfall.snowMaxHeight",
            "config.snowfall.snowMaxHeight.tooltip",
            () -> Config.snowMaxHeight,
            value -> Config.snowMaxHeight = value,
            1,
            1,
            16);
        builder.bool(
            snow,
            "config.snowfall.snowUnderTrees",
            "config.snowfall.snowUnderTrees.tooltip",
            () -> Config.snowUnderTrees,
            value -> Config.snowUnderTrees = value,
            true);
        builder.bool(
            snow,
            "config.snowfall.snowOnLeaves",
            "config.snowfall.snowOnLeaves.tooltip",
            () -> Config.snowOnLeaves,
            value -> Config.snowOnLeaves = value,
            true);
        builder.bool(
            snow,
            "config.snowfall.snowMelting",
            "config.snowfall.snowMelting.tooltip",
            () -> Config.snowMelting,
            value -> Config.snowMelting = value,
            true);
        builder.bool(
            snow,
            "config.snowfall.snowSmoothing",
            "config.snowfall.snowSmoothing.tooltip",
            () -> Config.snowSmoothing,
            value -> Config.snowSmoothing = value,
            false);
        builder.bool(
            snow,
            "config.snowfall.snowWorldgenUnderTrees",
            "config.snowfall.snowWorldgenUnderTrees.tooltip",
            () -> Config.snowWorldgenUnderTrees,
            value -> Config.snowWorldgenUnderTrees = value,
            true);
        builder.bool(
            snow,
            "config.snowfall.snowWorldgenTopLayers",
            "config.snowfall.snowWorldgenTopLayers.tooltip",
            () -> Config.snowWorldgenTopLayers,
            value -> Config.snowWorldgenTopLayers = value,
            true);
        builder.bool(
            snow,
            "config.snowfall.freezeWater",
            "config.snowfall.freezeWater.tooltip",
            () -> Config.freezeWater,
            value -> Config.freezeWater = value,
            true);
        builder.integer(
            snow,
            "config.snowfall.freezeWaterDepth",
            "config.snowfall.freezeWaterDepth.tooltip",
            () -> Config.freezeWaterDepth,
            value -> Config.freezeWaterDepth = value,
            1,
            1,
            16);
        builder.bool(
            snow,
            "config.snowfall.quenchSurfaceLava",
            "config.snowfall.quenchSurfaceLava.tooltip",
            () -> Config.quenchSurfaceLava,
            value -> Config.quenchSurfaceLava = value,
            true);
        builder.bool(
            snow,
            "config.snowfall.retrofitExistingChunks",
            "config.snowfall.retrofitExistingChunks.tooltip",
            () -> Config.retrofitExistingChunks,
            value -> Config.retrofitExistingChunks = value,
            false);

        MbConfigCategory powder = builder.category("powder", "config.snowfall.category.powder", UiIcons.BUCKET_WATER);
        builder.bool(
            powder,
            "config.snowfall.powderSnowWorldgen",
            "config.snowfall.powderSnowWorldgen.tooltip",
            () -> Config.powderSnowWorldgen,
            value -> Config.powderSnowWorldgen = value,
            true);
        builder.bool(
            powder,
            "config.snowfall.powderSnowFreezing",
            "config.snowfall.powderSnowFreezing.tooltip",
            () -> Config.powderSnowFreezing,
            value -> Config.powderSnowFreezing = value,
            true);
        builder.integer(
            powder,
            "config.snowfall.powderSnowDamageInterval",
            "config.snowfall.powderSnowDamageInterval.tooltip",
            () -> Config.powderSnowDamageInterval,
            value -> Config.powderSnowDamageInterval = value,
            40,
            20,
            200,
            10);
        builder.bool(
            powder,
            "config.snowfall.powderSnowLeatherBoots",
            "config.snowfall.powderSnowLeatherBoots.tooltip",
            () -> Config.powderSnowLeatherBoots,
            value -> Config.powderSnowLeatherBoots = value,
            true);
        builder.bool(
            powder,
            "config.snowfall.powderSnowBootsWalk",
            "config.snowfall.powderSnowBootsWalk.tooltip",
            () -> Config.powderSnowBootsWalk,
            value -> Config.powderSnowBootsWalk = value,
            true);
        builder.bool(
            powder,
            "config.snowfall.powderSnowFrostOverlay",
            "config.snowfall.powderSnowFrostOverlay.tooltip",
            () -> Config.powderSnowFrostOverlay,
            value -> Config.powderSnowFrostOverlay = value,
            true);
        builder.integer(
            powder,
            "config.snowfall.trailblazerEnchantmentId",
            "config.snowfall.trailblazerEnchantmentId.tooltip",
            () -> Config.trailblazerEnchantmentId,
            value -> Config.trailblazerEnchantmentId = value,
            EnchantmentTrailblazer.DEFAULT_ID,
            -1,
            Enchantment.enchantmentsList.length - 1);
        builder.bool(
            powder,
            "config.snowfall.powderSnowExtinguishFire",
            "config.snowfall.powderSnowExtinguishFire.tooltip",
            () -> Config.powderSnowExtinguishFire,
            value -> Config.powderSnowExtinguishFire = value,
            true);

        MbConfigCategory gui = builder.category("gui", "config.snowfall.category.gui", UiIcons.PAPER);
        builder.bool(
            gui,
            "config.snowfall.guiSnowfall",
            "config.snowfall.guiSnowfall.tooltip",
            () -> Config.guiSnowfall,
            value -> Config.guiSnowfall = value,
            true);
        builder.bool(
            gui,
            "config.snowfall.guiSnowAccumulation",
            "config.snowfall.guiSnowAccumulation.tooltip",
            () -> Config.guiSnowAccumulation,
            value -> Config.guiSnowAccumulation = value,
            true);
        builder.bool(
            gui,
            "config.snowfall.guiSnowCover",
            "config.snowfall.guiSnowCover.tooltip",
            () -> Config.guiSnowCover,
            value -> Config.guiSnowCover = value,
            true);
        builder.bool(
            gui,
            "config.snowfall.guiHudSnowCover",
            "config.snowfall.guiHudSnowCover.tooltip",
            () -> Config.guiHudSnowCover,
            value -> Config.guiHudSnowCover = value,
            true);
        builder.bool(
            gui,
            "config.snowfall.guiSnowAllScreens",
            "config.snowfall.guiSnowAllScreens.tooltip",
            () -> Config.guiSnowAllScreens,
            value -> Config.guiSnowAllScreens = value,
            true);
        builder.integer(
            gui,
            "config.snowfall.guiSnowIntensity",
            "config.snowfall.guiSnowIntensity.tooltip",
            () -> Config.guiSnowIntensity,
            value -> Config.guiSnowIntensity = value,
            60,
            0,
            200,
            10);
        builder.integer(
            gui,
            "config.snowfall.guiSnowMaxHeightPercent",
            "config.snowfall.guiSnowMaxHeightPercent.tooltip",
            () -> Config.guiSnowMaxHeightPercent,
            value -> Config.guiSnowMaxHeightPercent = value,
            50,
            5,
            80,
            5);
        builder.string(
            gui,
            "config.snowfall.guiSnowScreenBlacklist",
            "config.snowfall.guiSnowScreenBlacklist.tooltip",
            () -> Config.joinList(Config.guiSnowScreenBlacklist),
            value -> Config.guiSnowScreenBlacklist = Config.parseList(value),
            "GuiChat, GuiSleepMP, GuiWinGame, GuiDownloadTerrain, GuiConnecting");

        builder.onSave(SnowConfigProvider::save);
    }

    /** Tints and snow covers are baked into chunk meshes, so an open world has to be rebuilt to show new options. */
    private static void save() {
        Config.save();
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld != null && minecraft.renderGlobal != null) {
            minecraft.renderGlobal.loadRenderers();
        }
    }
}
