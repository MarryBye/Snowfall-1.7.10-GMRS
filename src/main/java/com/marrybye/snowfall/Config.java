package com.marrybye.snowfall;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

/**
 * Single Forge configuration facade for Snowfall. All values are read once during preInit and written back by the
 * in-game configuration screen.
 */
public final class Config {

    private static final String GENERAL = "general";
    private static final String SNOW = "snow";
    private static final String POWDER = "powder_snow";
    private static final String GUI = "gui";

    public static Configuration configuration;

    /** Master switch for every feature of the mod. */
    public static boolean enabled = true;
    /** Write diagnostic messages to the log (off by default). */
    public static boolean debugLogging = false;

    // General
    /** Snow and snowfall everywhere, regardless of biome, while the biome itself stays unchanged. */
    public static boolean absoluteWinter = false;
    /** Keep rain/snow weather active while absolute winter is enabled. Off by default: weather cycles normally. */
    public static boolean forceWinterWeather = false;
    /** Tint leaves white in snowy biomes, under snow and while it snows. */
    public static boolean snowyLeaves = true;
    /** Tint flowers and tall grass white in snowy biomes, under snow and while it snows. */
    public static boolean snowyPlants = true;

    // Accumulation
    /** Let snow layers build up during snowfall. */
    public static boolean snowAccumulation = true;
    /** Ticks between accumulation passes. 20 ticks = 1 second. */
    public static int snowAccumulationIntervalTicks = 40;
    /** Random columns tried per loaded chunk during one accumulation pass. */
    public static int snowAccumulationAttempts = 8;
    /** Chunk radius around each player that receives accumulation attempts. */
    public static int snowAccumulationRadius = 2;
    /** Maximum snow layer height, 1-8. 8 is a full snow block. */
    public static int snowMaxLayers = 4;
    /** Maximum number of snow blocks stacked vertically above the ground. 1 = only one block high. */
    public static int snowMaxHeight = 1;
    /** Place snow under tree canopies. */
    public static boolean snowUnderTrees = true;
    /** Place snow on top of leaves. */
    public static boolean snowOnLeaves = true;
    /** Let snow melt from light and warm biomes. */
    public static boolean snowMelting = true;
    /** Generate snow under trees in newly generated chunks. */
    public static boolean snowWorldgenUnderTrees = true;
    /** Generate a top snow layer in newly generated chunks during absolute winter. */
    public static boolean snowWorldgenTopLayers = true;
    /** Freeze exposed water during absolute winter. */
    public static boolean freezeWater = true;
    /** How many water blocks below the surface freeze into ice. 1 = only the top block. */
    public static int freezeWaterDepth = 1;
    /** Render a decorative snow base under chests and other full blocks with tile entities. */
    public static boolean visualSnowCover = true;
    /** Put snow into the same block as plants, fences, doors and anvils. */
    public static boolean snowLogging = true;
    /** Replace supported blocks with real snow. Off draws only a fake snow base and keeps every block usable. */
    public static boolean realSnowLogging = true;

    // Powder snow
    /** Generate powder snow patches in snowy biomes. */
    public static boolean powderSnowWorldgen = true;
    /** Apply freezing damage while an entity is inside powder snow. */
    public static boolean powderSnowFreezing = true;
    /** Ticks between freezing damage hits. 20 ticks = 1 second. */
    public static int powderSnowDamageInterval = 40;
    /** Leather boots protect against freezing damage. */
    public static boolean powderSnowLeatherBoots = true;
    /** Powder snow extinguishes burning entities. */
    public static boolean powderSnowExtinguishFire = true;

    // Interface
    /** Falling snow in screens. */
    public static boolean guiSnowfall = true;
    /** Snow piles up along the bottom edge while a screen stays open. */
    public static boolean guiSnowAccumulation = true;
    /** Draw a snow cap over buttons, panels and text fields in screens. */
    public static boolean guiSnowCover = true;
    /** Apply the snow overlay to every screen, not only container screens. */
    public static boolean guiSnowAllScreens = true;
    /** Number of falling flakes, 0-200. */
    public static int guiSnowIntensity = 60;
    /** Maximum height of the accumulated snow bank as a percentage of the screen height. */
    public static int guiSnowMaxHeightPercent = 50;

    private Config() {}

    public static void synchronizeConfiguration(File configFile) {
        configuration = new Configuration(configFile);

        enabled = configuration.getBoolean("enabled", GENERAL, enabled, "Master switch for Snowfall.");
        debugLogging = configuration.getBoolean(
            "debugLogging",
            GENERAL,
            debugLogging,
            "Write diagnostic messages to the log (off by default).");

        absoluteWinter = configuration.getBoolean(
            "absoluteWinter",
            GENERAL,
            absoluteWinter,
            "Snow and snowfall in every overworld biome. Enable before creating a world; generated chunks are frozen and snowy.");
        forceWinterWeather = configuration.getBoolean(
            "keepSnowWeather",
            GENERAL,
            forceWinterWeather,
            "Keep rain/snow weather active while absolute winter is enabled. Off: weather cycles normally.");
        snowyLeaves = configuration.getBoolean(
            "snowyLeaves",
            GENERAL,
            snowyLeaves,
            "Tint leaves white in snowy biomes, under snow and while it snows.");
        snowyPlants = configuration.getBoolean(
            "snowyPlants",
            GENERAL,
            snowyPlants,
            "Tint flowers and tall grass white in snowy biomes, under snow and while it snows.");

        snowAccumulation = configuration
            .getBoolean("snowAccumulation", SNOW, snowAccumulation, "Let snow layers build up during snowfall.");
        snowAccumulationIntervalTicks = configuration.getInt(
            "snowAccumulationIntervalTicks",
            SNOW,
            snowAccumulationIntervalTicks,
            1,
            1200,
            "Ticks between accumulation passes. 20 ticks = 1 second.");
        snowAccumulationAttempts = configuration.getInt(
            "snowAccumulationAttempts",
            SNOW,
            snowAccumulationAttempts,
            0,
            64,
            "Random columns tried per loaded chunk during one accumulation pass.");
        snowAccumulationRadius = configuration.getInt(
            "snowAccumulationRadius",
            SNOW,
            snowAccumulationRadius,
            0,
            8,
            "Chunk radius around each player that receives accumulation attempts.");
        snowMaxLayers = configuration.getInt(
            "snowMaxLayers",
            SNOW,
            snowMaxLayers,
            1,
            8,
            "Maximum snow layer height, 1-8. 8 is a full snow block.");
        snowMaxHeight = configuration.getInt(
            "snowMaxHeight",
            SNOW,
            snowMaxHeight,
            1,
            16,
            "Maximum number of snow blocks stacked above the ground. 1 = one block high.");
        snowUnderTrees = configuration
            .getBoolean("snowUnderTrees", SNOW, snowUnderTrees, "Place snow under tree canopies.");
        snowOnLeaves = configuration.getBoolean("snowOnLeaves", SNOW, snowOnLeaves, "Place snow on top of leaves.");
        snowMelting = configuration
            .getBoolean("snowMelting", SNOW, snowMelting, "Let snow melt from light and warm biomes.");
        snowWorldgenUnderTrees = configuration.getBoolean(
            "snowWorldgenUnderTrees",
            SNOW,
            snowWorldgenUnderTrees,
            "Generate snow under trees in newly generated chunks.");
        snowWorldgenTopLayers = configuration.getBoolean(
            "snowWorldgenTopLayers",
            SNOW,
            snowWorldgenTopLayers,
            "Generate a top snow layer in newly generated chunks during absolute winter.");
        freezeWater = configuration
            .getBoolean("freezeWater", SNOW, freezeWater, "Freeze exposed water during absolute winter.");
        freezeWaterDepth = configuration.getInt(
            "freezeWaterDepth",
            SNOW,
            freezeWaterDepth,
            1,
            16,
            "How many water blocks below the surface freeze into ice. 1 = only the top block.");
        visualSnowCover = configuration
            .getBoolean("visualSnowCover", SNOW, visualSnowCover, "Draw the automatic snow base in visual mode only.");
        snowLogging = configuration.getBoolean("snowLogging", SNOW, snowLogging, "Master switch for snowlogging.");
        realSnowLogging = configuration.getBoolean(
            "realSnowLogging",
            SNOW,
            realSnowLogging,
            "Add diggable snow over supported blocks without replacing them. Off is automatic visual only.");

        powderSnowWorldgen = configuration.getBoolean(
            "powderSnowWorldgen",
            POWDER,
            powderSnowWorldgen,
            "Generate powder snow patches in snowy biomes.");
        powderSnowFreezing = configuration.getBoolean(
            "powderSnowFreezing",
            POWDER,
            powderSnowFreezing,
            "Apply freezing damage while an entity is inside powder snow.");
        powderSnowDamageInterval = configuration.getInt(
            "powderSnowDamageInterval",
            POWDER,
            powderSnowDamageInterval,
            20,
            200,
            "Ticks between freezing damage hits. 20 ticks = 1 second.");
        powderSnowLeatherBoots = configuration.getBoolean(
            "powderSnowLeatherBoots",
            POWDER,
            powderSnowLeatherBoots,
            "Leather boots protect against freezing damage.");
        powderSnowExtinguishFire = configuration.getBoolean(
            "powderSnowExtinguishFire",
            POWDER,
            powderSnowExtinguishFire,
            "Powder snow extinguishes burning entities.");

        guiSnowfall = configuration.getBoolean("guiSnowfall", GUI, guiSnowfall, "Falling snow in screens.");
        guiSnowAccumulation = configuration.getBoolean(
            "guiSnowAccumulation",
            GUI,
            guiSnowAccumulation,
            "Snow piles up at the bottom of open screens.");
        guiSnowCover = configuration.getBoolean(
            "guiSnowCover",
            GUI,
            guiSnowCover,
            "Draw snow caps over buttons, panels and text fields in screens.");
        guiSnowAllScreens = configuration
            .getBoolean("guiSnowAllScreens", GUI, guiSnowAllScreens, "Apply the snow overlay to every screen.");
        guiSnowIntensity = configuration
            .getInt("guiSnowIntensity", GUI, guiSnowIntensity, 0, 200, "Number of falling snow flakes in screens.");
        guiSnowMaxHeightPercent = configuration.getInt(
            "guiSnowMaxHeightPercent",
            GUI,
            guiSnowMaxHeightPercent,
            5,
            80,
            "Maximum height of the snow bank in percent of the screen height.");

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    public static void save() {
        if (configuration == null) {
            return;
        }

        configuration.get(GENERAL, "enabled", true, "Master switch for Snowfall.")
            .set(enabled);
        configuration.get(GENERAL, "debugLogging", false, "Write diagnostic messages to the log.")
            .set(debugLogging);
        configuration
            .get(GENERAL, "absoluteWinter", false, "Snow in every overworld biome; applies to generated chunks.")
            .set(absoluteWinter);
        configuration.get(GENERAL, "keepSnowWeather", false, "Keep snow weather active in absolute winter.")
            .set(forceWinterWeather);
        configuration.get(GENERAL, "snowyLeaves", true, "White leaves in snowy biomes.")
            .set(snowyLeaves);
        configuration.get(GENERAL, "snowyPlants", true, "White flowers and tall grass in snow.")
            .set(snowyPlants);

        configuration.get(SNOW, "snowAccumulation", true, "Accumulate snow during snowfall.")
            .set(snowAccumulation);
        configuration.get(SNOW, "snowAccumulationIntervalTicks", 40, "Ticks between accumulation passes.")
            .set(snowAccumulationIntervalTicks);
        configuration.get(SNOW, "snowAccumulationAttempts", 8, "Attempts per chunk.")
            .set(snowAccumulationAttempts);
        configuration.get(SNOW, "snowAccumulationRadius", 2, "Chunk radius around players.")
            .set(snowAccumulationRadius);
        configuration.get(SNOW, "snowMaxLayers", 4, "Maximum snow layers.")
            .set(snowMaxLayers);
        configuration.get(SNOW, "snowMaxHeight", 1, "Maximum snow blocks stacked above the ground.")
            .set(snowMaxHeight);
        configuration.get(SNOW, "snowUnderTrees", true, "Snow under tree canopies.")
            .set(snowUnderTrees);
        configuration.get(SNOW, "snowOnLeaves", true, "Snow on leaves.")
            .set(snowOnLeaves);
        configuration.get(SNOW, "snowMelting", true, "Snow melts from light and heat.")
            .set(snowMelting);
        configuration.get(SNOW, "snowWorldgenUnderTrees", true, "Worldgen snow under trees.")
            .set(snowWorldgenUnderTrees);
        configuration.get(SNOW, "snowWorldgenTopLayers", true, "Worldgen top snow in absolute winter.")
            .set(snowWorldgenTopLayers);
        configuration.get(SNOW, "freezeWater", true, "Freeze water in absolute winter.")
            .set(freezeWater);
        configuration.get(SNOW, "freezeWaterDepth", 1, "How many surface water blocks freeze.")
            .set(freezeWaterDepth);
        configuration.get(SNOW, "visualSnowCover", true, "Automatic snow base in visual mode.")
            .set(visualSnowCover);
        configuration.get(SNOW, "snowLogging", true, "Master switch for snowlogging.")
            .set(snowLogging);
        configuration.get(SNOW, "realSnowLogging", true, "Diggable snow map instead of automatic visual bases.")
            .set(realSnowLogging);

        configuration.get(POWDER, "powderSnowWorldgen", true, "Powder snow worldgen.")
            .set(powderSnowWorldgen);
        configuration.get(POWDER, "powderSnowFreezing", true, "Powder snow freezing damage.")
            .set(powderSnowFreezing);
        configuration.get(POWDER, "powderSnowDamageInterval", 40, "Ticks between freezing hits.")
            .set(powderSnowDamageInterval);
        configuration.get(POWDER, "powderSnowLeatherBoots", true, "Leather boots protect from freezing.")
            .set(powderSnowLeatherBoots);
        configuration.get(POWDER, "powderSnowExtinguishFire", true, "Powder snow extinguishes fire.")
            .set(powderSnowExtinguishFire);

        configuration.get(GUI, "guiSnowfall", true, "Falling snow in screens.")
            .set(guiSnowfall);
        configuration.get(GUI, "guiSnowAccumulation", true, "Snow accumulates at the bottom of screens.")
            .set(guiSnowAccumulation);
        configuration.get(GUI, "guiSnowCover", true, "Snow caps over buttons, panels and text fields.")
            .set(guiSnowCover);
        configuration.get(GUI, "guiSnowAllScreens", true, "Snow on all screens.")
            .set(guiSnowAllScreens);
        configuration.get(GUI, "guiSnowIntensity", 60, "Falling flake count.")
            .set(guiSnowIntensity);
        configuration.get(GUI, "guiSnowMaxHeightPercent", 50, "Maximum snow bank height in percent of the screen.")
            .set(guiSnowMaxHeightPercent);

        configuration.save();
    }
}
