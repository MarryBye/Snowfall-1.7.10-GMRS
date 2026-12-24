package com.marrybye.snowfall;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.enchantment.Enchantment;
import net.minecraftforge.common.config.Configuration;

import com.marrybye.snowfall.common.enchantment.EnchantmentTrailblazer;
import com.marrybye.snowfall.common.world.SnowSupport;

/**
 * Single Forge configuration facade for Snowfall. All values are read once during preInit and written back by the
 * in-game configuration screen. On a multiplayer client the gameplay values are overridden by the server snapshot and
 * restored when the player leaves the server.
 */
public final class Config {

    private static final String GENERAL = "general";
    private static final String SNOW = "snow";
    private static final String POWDER = "powder_snow";
    private static final String GUI = "gui";

    private static final String[] DEFAULT_GUI_SCREEN_BLACKLIST = { "GuiChat", "GuiSleepMP", "GuiWinGame",
        "GuiDownloadTerrain", "GuiConnecting" };

    private static Configuration configuration;
    /** Read by chunk render workers and both game threads. */
    private static volatile int configVersion;
    private static Snapshot localSnapshot;
    private static Snapshot receivedSnapshot;
    private static boolean serverSyncActive;

    /** Master switch for every feature of the mod. */
    public static boolean enabled = true;
    /** Write diagnostic messages to the log (off by default). */
    public static boolean debugLogging = false;

    // General
    /** Snow and snowfall everywhere, regardless of biome, while the biome itself stays unchanged. */
    public static boolean absoluteWinter = false;
    /** Keep rain/snow weather active while absolute winter is enabled. Off by default: weather cycles normally. */
    public static boolean forceWinterWeather = false;
    /** Tint leaves white in snowy biomes, under snow and on open columns in snowy weather. */
    public static boolean snowyLeaves = true;
    /** Tint flowers and tall grass white in snowy biomes, under snow and on open columns in snowy weather. */
    public static boolean snowyPlants = true;
    /** Deserts get a sandstorm instead of rain. */
    public static boolean desertSandstorm = true;
    /** Dimensions that receive absolute winter. Defaults to the Overworld. */
    public static int[] absoluteWinterDimensions = new int[] { 0 };
    /** Dimensions where Snowfall disables its snow rules entirely. Defaults to the Nether and End. */
    public static int[] excludedDimensions = new int[] { -1, 1 };
    /** Extra biome names or IDs treated as snowy. */
    public static String[] extraSnowyBiomes = new String[0];
    /** Biome names or IDs never treated as snowy. */
    public static String[] excludedBiomes = new String[0];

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
    /** Prefer growing lower neighbouring columns when a column is two or more layers higher. */
    public static boolean snowSmoothing = false;
    /** Generate snow under trees in newly generated chunks. */
    public static boolean snowWorldgenUnderTrees = true;
    /** Generate a top snow layer in newly generated chunks during absolute winter. */
    public static boolean snowWorldgenTopLayers = true;
    /** Freeze exposed water during absolute winter. */
    public static boolean freezeWater = true;
    /** How many water blocks below the surface freeze into ice. 1 = only the top block. */
    public static int freezeWaterDepth = 1;
    /** Quench exposed surface lava during absolute winter. */
    public static boolean quenchSurfaceLava = true;
    /** Cover chunks that were generated before absolute winter was enabled. */
    public static boolean retrofitExistingChunks = false;
    /** Render a decorative snow base under chests and other full blocks with tile entities. */
    public static boolean visualSnowCover = true;
    /** Put snow into the same block as plants, fences, doors, stairs, bottom slabs and anvils. */
    public static boolean snowLogging = true;
    /** Replace supported blocks with real snow. Off draws only a fake snow base and keeps every block usable. */
    public static boolean realSnowLogging = true;
    /** Blocks forced to hold snow. Format: modid:blockname or modid:blockname:meta; * works as a wildcard. */
    public static String[] snowlogBlockWhitelist = new String[0];
    /** Blocks never holding snow. Format: modid:blockname or modid:blockname:meta; * works as a wildcard. */
    public static String[] snowlogBlockBlacklist = new String[0];
    /** Extra plants tinted by frost. Format: modid:blockname or modid:blockname:meta; * works as a wildcard. */
    public static String[] plantTintWhitelist = new String[0];
    /** Plants never tinted by frost. Format: modid:blockname or modid:blockname:meta; * works as a wildcard. */
    public static String[] plantTintBlacklist = new String[0];
    /** Extra leaf blocks tinted by frost. Format: modid:blockname or modid:blockname:meta; * works as a wildcard. */
    public static String[] leafTintWhitelist = new String[0];
    /** Leaf blocks never tinted by frost. Format: modid:blockname or modid:blockname:meta; * works as a wildcard. */
    public static String[] leafTintBlacklist = new String[0];

    // Powder snow
    /** Generate powder snow patches on snowy mountain slopes. */
    public static boolean powderSnowWorldgen = true;
    /** Apply freezing damage while an entity is inside powder snow. */
    public static boolean powderSnowFreezing = true;
    /** Ticks between freezing damage hits. 20 ticks = 1 second. */
    public static int powderSnowDamageInterval = 40;
    /** Leather boots protect against freezing damage. */
    /** Leather boots carry their wearer on top of powder snow. */
    public static boolean powderSnowBootsWalk = true;
    /** Frost on the edges of the screen while the player freezes. Client only. */
    public static boolean powderSnowFrostOverlay = true;
    /** Id of the Trailblazer enchantment, -1 turns it off. */
    public static int trailblazerEnchantmentId = EnchantmentTrailblazer.DEFAULT_ID;
    /** Powder snow extinguishes burning entities. */
    public static boolean powderSnowExtinguishFire = true;

    // Interface
    /** Falling snow in screens. */
    public static boolean guiSnowfall = true;
    /** Snow piles up along the bottom edge while a screen stays open. */
    public static boolean guiSnowAccumulation = true;
    /** Draw a snow cap over buttons, panels and text fields in screens. */
    public static boolean guiSnowCover = true;
    /** Draw snow caps on the hotbar, experience bar and supported HUD overlays. */
    public static boolean guiHudSnowCover = true;
    /** Apply the snow overlay to every screen, not only container screens. */
    public static boolean guiSnowAllScreens = true;
    /** Number of falling flakes, 0-200. */
    public static int guiSnowIntensity = 60;
    /** Maximum height of the accumulated snow bank as a percentage of the screen height. */
    public static int guiSnowMaxHeightPercent = 50;
    /** Screen class name substrings that receive no GUI snow at all. */
    public static String[] guiSnowScreenBlacklist = DEFAULT_GUI_SCREEN_BLACKLIST.clone();

    private Config() {}

    public static synchronized void synchronizeConfiguration(File configFile) {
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
            "Snow and snowfall in every dimension listed in absoluteWinterDimensions. Biomes keep their identity. Enable before creating a world; generated chunks are frozen and snowy.");
        forceWinterWeather = configuration.getBoolean(
            "keepSnowWeather",
            GENERAL,
            forceWinterWeather,
            "Keep rain/snow weather active while absolute winter is enabled. Off: weather cycles normally.");
        snowyLeaves = configuration.getBoolean(
            "snowyLeaves",
            GENERAL,
            snowyLeaves,
            "Tint leaves white in snowy biomes, under snow and on open columns in snowy weather.");
        snowyPlants = configuration.getBoolean(
            "snowyPlants",
            GENERAL,
            snowyPlants,
            "Tint flowers and tall grass white in snowy biomes, under snow and on open columns in snowy weather.");
        desertSandstorm = configuration.getBoolean(
            "desertSandstorm",
            GENERAL,
            desertSandstorm,
            "Sandstorms blow in deserts during bad weather. No rain falls there.");
        absoluteWinterDimensions = parseIntList(
            configuration.getStringList(
                "absoluteWinterDimensions",
                GENERAL,
                new String[] { "0" },
                "Dimensions that receive absolute winter. Defaults to the Overworld (0)."));
        excludedDimensions = parseIntList(
            configuration.getStringList(
                "excludedDimensions",
                GENERAL,
                new String[] { "-1", "1" },
                "Dimensions where Snowfall disables its snow rules. Defaults to the Nether (-1) and End (1)."));
        extraSnowyBiomes = sanitizeList(
            configuration.getStringList(
                "extraSnowyBiomes",
                GENERAL,
                new String[0],
                "Extra biome names or numeric IDs treated as snowy."));
        excludedBiomes = sanitizeList(
            configuration.getStringList(
                "excludedBiomes",
                GENERAL,
                new String[0],
                "Biome names or numeric IDs never treated as snowy."));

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
        snowSmoothing = configuration.getBoolean(
            "snowSmoothing",
            SNOW,
            snowSmoothing,
            "Prefer growing lower neighbouring columns when one column is two or more layers higher.");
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
        quenchSurfaceLava = configuration
            .getBoolean("quenchSurfaceLava", SNOW, quenchSurfaceLava, "Quench surface lava during absolute winter.");
        retrofitExistingChunks = configuration.getBoolean(
            "retrofitExistingChunks",
            SNOW,
            retrofitExistingChunks,
            "Cover chunks generated before absolute winter was enabled. Off by default: existing chunks are left alone.");
        visualSnowCover = configuration
            .getBoolean("visualSnowCover", SNOW, visualSnowCover, "Draw the automatic snow base in visual mode only.");
        snowLogging = configuration.getBoolean("snowLogging", SNOW, snowLogging, "Master switch for snowlogging.");
        realSnowLogging = configuration.getBoolean(
            "realSnowLogging",
            SNOW,
            realSnowLogging,
            "Add diggable snow over supported blocks without replacing them. Off is automatic visual only.");
        snowlogBlockWhitelist = sanitizeList(
            configuration.getStringList(
                "snowlogBlockWhitelist",
                SNOW,
                new String[0],
                "Blocks forced to hold snow. Format: modid:blockname or modid:blockname:meta; * is a wildcard."));
        snowlogBlockBlacklist = sanitizeList(
            configuration.getStringList(
                "snowlogBlockBlacklist",
                SNOW,
                new String[0],
                "Blocks never holding snow. Format: modid:blockname or modid:blockname:meta; * is a wildcard."));
        plantTintWhitelist = sanitizeList(
            configuration.getStringList(
                "plantTintWhitelist",
                SNOW,
                new String[0],
                "Extra plants tinted by frost. Format: modid:blockname or modid:blockname:meta; * is a wildcard."));
        plantTintBlacklist = sanitizeList(
            configuration.getStringList(
                "plantTintBlacklist",
                SNOW,
                new String[0],
                "Plants never tinted by frost. Format: modid:blockname or modid:blockname:meta; * is a wildcard."));
        leafTintWhitelist = sanitizeList(
            configuration.getStringList(
                "leafTintWhitelist",
                SNOW,
                new String[0],
                "Extra leaf blocks tinted by frost. Format: modid:blockname or modid:blockname:meta; * is a wildcard."));
        leafTintBlacklist = sanitizeList(
            configuration.getStringList(
                "leafTintBlacklist",
                SNOW,
                new String[0],
                "Leaf blocks never tinted by frost. Format: modid:blockname or modid:blockname:meta; * is a wildcard."));

        powderSnowWorldgen = configuration.getBoolean(
            "powderSnowWorldgen",
            POWDER,
            powderSnowWorldgen,
            "Generate powder snow patches on snowy mountain slopes.");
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
        powderSnowBootsWalk = configuration.getBoolean(
            "powderSnowBootsWalk",
            POWDER,
            powderSnowBootsWalk,
            "Leather boots carry their wearer on top of powder snow. Sneaking or a long fall still goes through.");
        powderSnowFrostOverlay = configuration.getBoolean(
            "powderSnowFrostOverlay",
            POWDER,
            powderSnowFrostOverlay,
            "Show frost on the edges of the screen while freezing in powder snow.");
        trailblazerEnchantmentId = configuration.getInt(
            "trailblazerEnchantmentId",
            POWDER,
            trailblazerEnchantmentId,
            -1,
            Enchantment.enchantmentsList.length - 1,
            "Id of the Trailblazer enchantment, needs a restart. -1 = off. A taken id is replaced by a free one. Must be the same on the server and its clients. With Passable Leaves installed its option counts.");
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
        guiHudSnowCover = configuration.getBoolean(
            "guiHudSnowCover",
            GUI,
            guiHudSnowCover,
            "Draw snow caps on the hotbar, experience bar and supported HUD overlays.");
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
        guiSnowScreenBlacklist = sanitizeList(
            configuration.getStringList(
                "guiSnowScreenBlacklist",
                GUI,
                DEFAULT_GUI_SCREEN_BLACKLIST,
                "Screen class name substrings that receive no GUI snow at all."));

        localSnapshot = captureLocalSnapshot();
        serverSyncActive = false;
        if (configuration.hasChanged()) {
            configuration.save();
        }
        markConfigChanged();
    }

    public static synchronized void save() {
        if (configuration == null) {
            return;
        }
        // On a remote server the gameplay fields hold that server's rules. Only the client options are the player's own
        // there, so the local gameplay values are written back instead of being replaced by the server's.
        Snapshot serverRules = serverSyncActive ? receivedSnapshot : null;
        if (serverRules != null) {
            applySnapshot(localSnapshot);
        }

        configuration.get(GENERAL, "enabled", true, "Master switch for Snowfall.")
            .set(enabled);
        configuration.get(GENERAL, "debugLogging", false, "Write diagnostic messages to the log.")
            .set(debugLogging);
        configuration
            .get(GENERAL, "absoluteWinter", false, "Snow in every dimension listed in absoluteWinterDimensions.")
            .set(absoluteWinter);
        configuration.get(GENERAL, "keepSnowWeather", false, "Keep snow weather active in absolute winter.")
            .set(forceWinterWeather);
        configuration.get(GENERAL, "snowyLeaves", true, "White leaves in snowy biomes.")
            .set(snowyLeaves);
        configuration.get(GENERAL, "snowyPlants", true, "White flowers and tall grass in snow.")
            .set(snowyPlants);
        configuration.get(GENERAL, "desertSandstorm", true, "Sandstorms instead of rain in deserts.")
            .set(desertSandstorm);
        configuration
            .get(GENERAL, "absoluteWinterDimensions", new String[] { "0" }, "Dimensions that receive absolute winter.")
            .set(toStringArray(absoluteWinterDimensions));
        configuration
            .get(GENERAL, "excludedDimensions", new String[] { "-1", "1" }, "Dimensions where Snowfall is disabled.")
            .set(toStringArray(excludedDimensions));
        configuration.get(GENERAL, "extraSnowyBiomes", new String[0], "Extra biome names or IDs treated as snowy.")
            .set(extraSnowyBiomes);
        configuration.get(GENERAL, "excludedBiomes", new String[0], "Biome names or IDs never treated as snowy.")
            .set(excludedBiomes);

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
        configuration
            .get(SNOW, "snowSmoothing", false, "Off by default. Smooth tall columns by growing lower neighbours.")
            .set(snowSmoothing);
        configuration.get(SNOW, "snowWorldgenUnderTrees", true, "Worldgen snow under trees.")
            .set(snowWorldgenUnderTrees);
        configuration.get(SNOW, "snowWorldgenTopLayers", true, "Worldgen top snow in absolute winter.")
            .set(snowWorldgenTopLayers);
        configuration.get(SNOW, "freezeWater", true, "Freeze water in absolute winter.")
            .set(freezeWater);
        configuration.get(SNOW, "freezeWaterDepth", 1, "How many surface water blocks freeze.")
            .set(freezeWaterDepth);
        configuration.get(SNOW, "quenchSurfaceLava", true, "Quench surface lava in absolute winter.")
            .set(quenchSurfaceLava);
        configuration.get(SNOW, "retrofitExistingChunks", false, "Cover existing chunks for absolute winter.")
            .set(retrofitExistingChunks);
        configuration.get(SNOW, "visualSnowCover", true, "Automatic snow base in visual mode.")
            .set(visualSnowCover);
        configuration.get(SNOW, "snowLogging", true, "Master switch for snowlogging.")
            .set(snowLogging);
        configuration.get(SNOW, "realSnowLogging", true, "Diggable snow map instead of automatic visual bases.")
            .set(realSnowLogging);
        configuration.get(SNOW, "snowlogBlockWhitelist", new String[0], "Blocks forced to hold snow.")
            .set(snowlogBlockWhitelist);
        configuration.get(SNOW, "snowlogBlockBlacklist", new String[0], "Blocks never holding snow.")
            .set(snowlogBlockBlacklist);
        configuration.get(SNOW, "plantTintWhitelist", new String[0], "Extra plants tinted by frost.")
            .set(plantTintWhitelist);
        configuration.get(SNOW, "plantTintBlacklist", new String[0], "Plants never tinted by frost.")
            .set(plantTintBlacklist);
        configuration.get(SNOW, "leafTintWhitelist", new String[0], "Extra leaf blocks tinted by frost.")
            .set(leafTintWhitelist);
        configuration.get(SNOW, "leafTintBlacklist", new String[0], "Leaf blocks never tinted by frost.")
            .set(leafTintBlacklist);

        configuration.get(POWDER, "powderSnowWorldgen", true, "Powder snow worldgen.")
            .set(powderSnowWorldgen);
        configuration.get(POWDER, "powderSnowFreezing", true, "Powder snow freezing damage.")
            .set(powderSnowFreezing);
        configuration.get(POWDER, "powderSnowDamageInterval", 40, "Ticks between freezing hits.")
            .set(powderSnowDamageInterval);
        configuration.get(POWDER, "powderSnowBootsWalk", true, "Leather boots walk on powder snow.")
            .set(powderSnowBootsWalk);
        configuration.get(POWDER, "powderSnowFrostOverlay", true, "Frost on the screen while freezing.")
            .set(powderSnowFrostOverlay);
        configuration
            .get(
                POWDER,
                "trailblazerEnchantmentId",
                EnchantmentTrailblazer.DEFAULT_ID,
                "Id of the Trailblazer enchantment.")
            .set(trailblazerEnchantmentId);
        configuration.get(POWDER, "powderSnowExtinguishFire", true, "Powder snow extinguishes fire.")
            .set(powderSnowExtinguishFire);

        configuration.get(GUI, "guiSnowfall", true, "Falling snow in screens.")
            .set(guiSnowfall);
        configuration.get(GUI, "guiSnowAccumulation", true, "Snow accumulates at the bottom of screens.")
            .set(guiSnowAccumulation);
        configuration.get(GUI, "guiSnowCover", true, "Snow caps over buttons, panels and text fields.")
            .set(guiSnowCover);
        configuration.get(GUI, "guiHudSnowCover", true, "Snow caps on the hotbar, experience bar and HUD overlays.")
            .set(guiHudSnowCover);
        configuration.get(GUI, "guiSnowAllScreens", true, "Snow on all screens.")
            .set(guiSnowAllScreens);
        configuration.get(GUI, "guiSnowIntensity", 60, "Falling flake count.")
            .set(guiSnowIntensity);
        configuration.get(GUI, "guiSnowMaxHeightPercent", 50, "Maximum snow bank height in percent of the screen.")
            .set(guiSnowMaxHeightPercent);
        configuration
            .get(
                GUI,
                "guiSnowScreenBlacklist",
                DEFAULT_GUI_SCREEN_BLACKLIST,
                "Screen class name substrings without GUI snow.")
            .set(guiSnowScreenBlacklist);

        configuration.save();
        if (serverRules != null) {
            applySnapshot(serverRules);
        } else {
            localSnapshot = captureLocalSnapshot();
        }
        markConfigChanged();
        if (debugLogging) {
            Snowfall.debug("Configuration saved.");
        }
    }

    /** Applies the gameplay values received from a dedicated or integrated server. */
    public static synchronized void applyServerSync(Snapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        if (!serverSyncActive) {
            localSnapshot = captureLocalSnapshot();
            serverSyncActive = true;
        }
        receivedSnapshot = snapshot;
        applySnapshot(snapshot);
        markConfigChanged();
    }

    /** Restores the player's local configuration after leaving a server. */
    public static synchronized void restoreLocalConfig() {
        if (!serverSyncActive) {
            return;
        }
        if (localSnapshot != null) {
            applySnapshot(localSnapshot);
        }
        serverSyncActive = false;
        receivedSnapshot = null;
        markConfigChanged();
    }

    public static synchronized boolean isServerSyncActive() {
        return serverSyncActive;
    }

    public static int getConfigVersion() {
        return configVersion;
    }

    private static void markConfigChanged() {
        SnowSupport.onConfigChanged();
        configVersion++;
    }

    public static String[] parseList(String value) {
        if (value == null || value.trim()
            .isEmpty()) {
            return new String[0];
        }
        String[] parts = value.split("[,;\\n]");
        List<String> result = new ArrayList<String>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result.toArray(new String[result.size()]);
    }

    public static String joinList(String[] values) {
        if (values == null || values.length == 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(values[i]);
        }
        return builder.toString();
    }

    public static int[] parseIntList(String[] values) {
        if (values == null || values.length == 0) {
            return new int[0];
        }
        List<Integer> result = new ArrayList<Integer>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            for (String part : value.split("[,;\\s]+")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    result.add(Integer.valueOf(Integer.parseInt(trimmed)));
                } catch (NumberFormatException ignored) {
                    // Ignore malformed entries instead of rejecting the whole list.
                }
            }
        }
        int[] array = new int[result.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = result.get(i)
                .intValue();
        }
        return array;
    }

    public static int[] parseIntList(String value) {
        return parseIntList(parseList(value));
    }

    public static String joinIntList(int[] values) {
        if (values == null || values.length == 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(values[i]);
        }
        return builder.toString();
    }

    private static String[] toStringArray(int[] values) {
        String[] result = new String[values == null ? 0 : values.length];
        for (int i = 0; i < result.length; i++) {
            result[i] = Integer.toString(values[i]);
        }
        return result;
    }

    public static boolean containsInt(int[] values, int value) {
        if (values == null) {
            return false;
        }
        for (int entry : values) {
            if (entry == value) {
                return true;
            }
        }
        return false;
    }

    /** True when the screen class name contains any configured blacklist substring. */
    public static boolean isScreenBlacklisted(String className) {
        if (className == null || guiSnowScreenBlacklist == null) {
            return false;
        }
        for (String entry : guiSnowScreenBlacklist) {
            if (entry != null && !entry.isEmpty() && className.contains(entry)) {
                return true;
            }
        }
        return false;
    }

    private static String[] sanitizeList(String[] values) {
        if (values == null) {
            return new String[0];
        }
        List<String> result = new ArrayList<String>();
        for (String value : values) {
            if (value != null && !value.trim()
                .isEmpty()) {
                result.add(value.trim());
            }
        }
        return result.toArray(new String[result.size()]);
    }

    /** Creates a gameplay snapshot to send from the server to a joining player. */
    public static Snapshot createSnapshot() {
        return captureLocalSnapshot();
    }

    private static Snapshot captureLocalSnapshot() {
        Snapshot s = new Snapshot();
        s.enabled = enabled;
        s.absoluteWinter = absoluteWinter;
        s.forceWinterWeather = forceWinterWeather;
        s.snowyLeaves = snowyLeaves;
        s.snowyPlants = snowyPlants;
        s.desertSandstorm = desertSandstorm;
        s.absoluteWinterDimensions = absoluteWinterDimensions == null ? new int[0] : absoluteWinterDimensions.clone();
        s.excludedDimensions = excludedDimensions == null ? new int[0] : excludedDimensions.clone();
        s.extraSnowyBiomes = extraSnowyBiomes == null ? new String[0] : extraSnowyBiomes.clone();
        s.excludedBiomes = excludedBiomes == null ? new String[0] : excludedBiomes.clone();
        s.snowAccumulation = snowAccumulation;
        s.snowAccumulationIntervalTicks = snowAccumulationIntervalTicks;
        s.snowAccumulationAttempts = snowAccumulationAttempts;
        s.snowAccumulationRadius = snowAccumulationRadius;
        s.snowMaxLayers = snowMaxLayers;
        s.snowMaxHeight = snowMaxHeight;
        s.snowUnderTrees = snowUnderTrees;
        s.snowOnLeaves = snowOnLeaves;
        s.snowMelting = snowMelting;
        s.snowSmoothing = snowSmoothing;
        s.snowWorldgenUnderTrees = snowWorldgenUnderTrees;
        s.snowWorldgenTopLayers = snowWorldgenTopLayers;
        s.freezeWater = freezeWater;
        s.freezeWaterDepth = freezeWaterDepth;
        s.quenchSurfaceLava = quenchSurfaceLava;
        s.retrofitExistingChunks = retrofitExistingChunks;
        s.visualSnowCover = visualSnowCover;
        s.snowLogging = snowLogging;
        s.realSnowLogging = realSnowLogging;
        s.snowlogBlockWhitelist = snowlogBlockWhitelist == null ? new String[0] : snowlogBlockWhitelist.clone();
        s.snowlogBlockBlacklist = snowlogBlockBlacklist == null ? new String[0] : snowlogBlockBlacklist.clone();
        s.plantTintWhitelist = plantTintWhitelist == null ? new String[0] : plantTintWhitelist.clone();
        s.plantTintBlacklist = plantTintBlacklist == null ? new String[0] : plantTintBlacklist.clone();
        s.leafTintWhitelist = leafTintWhitelist == null ? new String[0] : leafTintWhitelist.clone();
        s.leafTintBlacklist = leafTintBlacklist == null ? new String[0] : leafTintBlacklist.clone();
        s.powderSnowWorldgen = powderSnowWorldgen;
        s.powderSnowFreezing = powderSnowFreezing;
        s.powderSnowDamageInterval = powderSnowDamageInterval;
        s.powderSnowBootsWalk = powderSnowBootsWalk;
        s.powderSnowExtinguishFire = powderSnowExtinguishFire;
        return s;
    }

    private static void applySnapshot(Snapshot s) {
        enabled = s.enabled;
        absoluteWinter = s.absoluteWinter;
        forceWinterWeather = s.forceWinterWeather;
        snowyLeaves = s.snowyLeaves;
        snowyPlants = s.snowyPlants;
        desertSandstorm = s.desertSandstorm;
        absoluteWinterDimensions = s.absoluteWinterDimensions == null ? new int[0] : s.absoluteWinterDimensions.clone();
        excludedDimensions = s.excludedDimensions == null ? new int[0] : s.excludedDimensions.clone();
        extraSnowyBiomes = s.extraSnowyBiomes == null ? new String[0] : s.extraSnowyBiomes.clone();
        excludedBiomes = s.excludedBiomes == null ? new String[0] : s.excludedBiomes.clone();
        snowAccumulation = s.snowAccumulation;
        snowAccumulationIntervalTicks = s.snowAccumulationIntervalTicks;
        snowAccumulationAttempts = s.snowAccumulationAttempts;
        snowAccumulationRadius = s.snowAccumulationRadius;
        snowMaxLayers = s.snowMaxLayers;
        snowMaxHeight = s.snowMaxHeight;
        snowUnderTrees = s.snowUnderTrees;
        snowOnLeaves = s.snowOnLeaves;
        snowMelting = s.snowMelting;
        snowSmoothing = s.snowSmoothing;
        snowWorldgenUnderTrees = s.snowWorldgenUnderTrees;
        snowWorldgenTopLayers = s.snowWorldgenTopLayers;
        freezeWater = s.freezeWater;
        freezeWaterDepth = s.freezeWaterDepth;
        quenchSurfaceLava = s.quenchSurfaceLava;
        retrofitExistingChunks = s.retrofitExistingChunks;
        visualSnowCover = s.visualSnowCover;
        snowLogging = s.snowLogging;
        realSnowLogging = s.realSnowLogging;
        snowlogBlockWhitelist = s.snowlogBlockWhitelist == null ? new String[0] : s.snowlogBlockWhitelist.clone();
        snowlogBlockBlacklist = s.snowlogBlockBlacklist == null ? new String[0] : s.snowlogBlockBlacklist.clone();
        plantTintWhitelist = s.plantTintWhitelist == null ? new String[0] : s.plantTintWhitelist.clone();
        plantTintBlacklist = s.plantTintBlacklist == null ? new String[0] : s.plantTintBlacklist.clone();
        leafTintWhitelist = s.leafTintWhitelist == null ? new String[0] : s.leafTintWhitelist.clone();
        leafTintBlacklist = s.leafTintBlacklist == null ? new String[0] : s.leafTintBlacklist.clone();
        powderSnowWorldgen = s.powderSnowWorldgen;
        powderSnowFreezing = s.powderSnowFreezing;
        powderSnowDamageInterval = s.powderSnowDamageInterval;
        powderSnowBootsWalk = s.powderSnowBootsWalk;
        powderSnowExtinguishFire = s.powderSnowExtinguishFire;
    }

    /** Immutable snapshot of the gameplay options, used for server-to-client synchronization. */
    public static final class Snapshot {

        public boolean enabled;
        public boolean absoluteWinter;
        public boolean forceWinterWeather;
        public boolean snowyLeaves;
        public boolean snowyPlants;
        public boolean desertSandstorm;
        public int[] absoluteWinterDimensions;
        public int[] excludedDimensions;
        public String[] extraSnowyBiomes;
        public String[] excludedBiomes;
        public boolean snowAccumulation;
        public int snowAccumulationIntervalTicks;
        public int snowAccumulationAttempts;
        public int snowAccumulationRadius;
        public int snowMaxLayers;
        public int snowMaxHeight;
        public boolean snowUnderTrees;
        public boolean snowOnLeaves;
        public boolean snowMelting;
        public boolean snowSmoothing;
        public boolean snowWorldgenUnderTrees;
        public boolean snowWorldgenTopLayers;
        public boolean freezeWater;
        public int freezeWaterDepth;
        public boolean quenchSurfaceLava;
        public boolean retrofitExistingChunks;
        public boolean visualSnowCover;
        public boolean snowLogging;
        public boolean realSnowLogging;
        public String[] snowlogBlockWhitelist;
        public String[] snowlogBlockBlacklist;
        public String[] plantTintWhitelist;
        public String[] plantTintBlacklist;
        public String[] leafTintWhitelist;
        public String[] leafTintBlacklist;
        public boolean powderSnowWorldgen;
        public boolean powderSnowFreezing;
        public int powderSnowDamageInterval;
        public boolean powderSnowBootsWalk;
        public boolean powderSnowExtinguishFire;

    }
}
