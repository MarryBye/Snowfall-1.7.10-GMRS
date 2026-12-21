package com.marrybye.snowfall.common.world;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockStem;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.IPlantable;
import net.minecraftforge.common.IShearable;

import com.marrybye.snowfall.Config;

/**
 * Single classifier for snowloggable blocks and tintable plants/leaves. Base rules follow block classes and
 * metadata; the configured whitelist/blacklist entries override them. Caches are rebuilt whenever the config changes.
 */
public final class SnowBlockRegistry {

    private static final int CAP_FIXED = 1;
    private static final int CAP_BUSH = 1 << 1;
    private static final int CAP_PLANTABLE = 1 << 2;
    private static final int CAP_SHEARABLE = 1 << 3;
    private static final int CAP_SLAB = 1 << 4;
    private static final int CAP_STAIRS = 1 << 5;

    private static volatile int cachedVersion = -1;
    private static final IdentityHashMap<Block, Integer> CAPABILITY_CACHE = new IdentityHashMap<Block, Integer>();
    private static final IdentityHashMap<Block, Boolean> LEAF_CACHE = new IdentityHashMap<Block, Boolean>();
    private static List<Rule> snowlogWhitelist = new ArrayList<Rule>();
    private static List<Rule> snowlogBlacklist = new ArrayList<Rule>();
    private static List<Rule> plantWhitelist = new ArrayList<Rule>();
    private static List<Rule> plantBlacklist = new ArrayList<Rule>();
    private static List<Rule> leafWhitelist = new ArrayList<Rule>();
    private static List<Rule> leafBlacklist = new ArrayList<Rule>();

    private SnowBlockRegistry() {}

    private static void ensureFresh() {
        int version = Config.getConfigVersion();
        if (version == cachedVersion) {
            return;
        }
        reload(version);
    }

    private static synchronized void reload(int version) {
        if (version == cachedVersion) {
            return;
        }
        cachedVersion = version;
        CAPABILITY_CACHE.clear();
        LEAF_CACHE.clear();
        snowlogWhitelist = compile(Config.snowlogBlockWhitelist);
        snowlogBlacklist = compile(Config.snowlogBlockBlacklist);
        plantWhitelist = compile(Config.plantTintWhitelist);
        plantBlacklist = compile(Config.plantTintBlacklist);
        leafWhitelist = compile(Config.leafTintWhitelist);
        leafBlacklist = compile(Config.leafTintBlacklist);
    }

    private static List<Rule> compile(String[] entries) {
        List<Rule> rules = new ArrayList<Rule>();
        if (entries == null) {
            return rules;
        }
        for (String entry : entries) {
            Rule rule = Rule.parse(entry);
            if (rule != null) {
                rules.add(rule);
            }
        }
        return rules;
    }

    public static boolean canHoldSnow(Block block, int metadata) {
        ensureFresh();
        if (block == null || block == Blocks.air) {
            return false;
        }
        if (matches(snowlogBlacklist, block, metadata)) {
            return false;
        }
        if (matches(snowlogWhitelist, block, metadata)) {
            return true;
        }
        int caps = capabilities(block);
        if ((caps & CAP_FIXED) != 0) {
            return true;
        }
        if ((caps & CAP_SLAB) != 0) {
            return !block.isOpaqueCube() && (metadata & 8) == 0;
        }
        if ((caps & CAP_STAIRS) != 0) {
            return (metadata & 4) == 0;
        }
        return (caps & (CAP_BUSH | CAP_PLANTABLE | CAP_SHEARABLE)) != 0;
    }

    /** Maximum map snow layers this block can hold. Bottom slabs and straight stairs stop at half height (4). */
    public static int maxLayersForBlock(Block block, int metadata) {
        int limit = Math.max(1, Math.min(SnowLogging.MAX_LAYERS, Config.snowMaxLayers));
        if (block == null) {
            return limit;
        }
        if (block instanceof BlockSlab && !block.isOpaqueCube() && (metadata & 8) == 0) {
            return Math.min(limit, 4);
        }
        if (block instanceof BlockStairs && (metadata & 4) == 0) {
            return Math.min(limit, 4);
        }
        return limit;
    }

    public static boolean isLeafBlock(IBlockAccess world, int x, int y, int z, Block block) {
        if (block == null) {
            return false;
        }
        if (block.getMaterial() == Material.leaves) {
            return true;
        }
        ensureFresh();
        Boolean cached = LEAF_CACHE.get(block);
        if (cached == null) {
            boolean leaf = block.isLeaves(world, x, y, z);
            LEAF_CACHE.put(block, Boolean.valueOf(leaf));
            cached = Boolean.valueOf(leaf);
        }
        return cached.booleanValue();
    }

    public static boolean isPlantTintBlacklisted(Block block, int metadata) {
        ensureFresh();
        return matches(plantBlacklist, block, metadata);
    }

    public static boolean isPlantTintWhitelisted(Block block, int metadata) {
        ensureFresh();
        return matches(plantWhitelist, block, metadata);
    }

    public static boolean isLeafTintBlacklisted(Block block, int metadata) {
        ensureFresh();
        return matches(leafBlacklist, block, metadata);
    }

    public static boolean isLeafTintWhitelisted(Block block, int metadata) {
        ensureFresh();
        return matches(leafWhitelist, block, metadata);
    }

    private static boolean matches(List<Rule> rules, Block block, int metadata) {
        if (rules.isEmpty() || block == null) {
            return false;
        }
        String id = null;
        for (Rule rule : rules) {
            if (id == null) {
                id = Block.blockRegistry.getNameForObject(block);
                if (id == null) {
                    return false;
                }
            }
            if (rule.matches(id, metadata)) {
                return true;
            }
        }
        return false;
    }

    private static int capabilities(Block block) {
        Integer cached = CAPABILITY_CACHE.get(block);
        if (cached != null) {
            return cached.intValue();
        }
        int caps = 0;
        if (block instanceof BlockFence || block instanceof BlockFenceGate
            || block instanceof BlockWall
            || block instanceof BlockPane
            || block instanceof BlockDoor
            || block instanceof BlockAnvil
            || block instanceof BlockChest
            || block instanceof BlockEnderChest
            || block instanceof BlockFlowerPot
            || block instanceof BlockSign
            || block instanceof BlockBrewingStand
            || block instanceof BlockRailBase) {
            caps |= CAP_FIXED;
        }
        if (block instanceof BlockSlab) {
            caps |= CAP_SLAB;
        }
        if (block instanceof BlockStairs) {
            caps |= CAP_STAIRS;
        }
        boolean excludedCrop = block instanceof BlockCrops || block instanceof BlockStem
            || block instanceof BlockNetherWart;
        if (!excludedCrop) {
            if (block instanceof BlockBush) {
                caps |= CAP_BUSH;
            }
            if (block instanceof IPlantable && block.getMaterial() == Material.plants && !block.isOpaqueCube()) {
                caps |= CAP_PLANTABLE;
            }
            if (block instanceof IShearable && !block.isOpaqueCube() && block.getMaterial() != Material.leaves) {
                caps |= CAP_SHEARABLE;
            }
        }
        CAPABILITY_CACHE.put(block, Integer.valueOf(caps));
        return caps;
    }

    /** One whitelist/blacklist entry: modid:blockname[:meta], wildcard * allowed in every part. */
    private static final class Rule {

        private final String modId;
        private final String blockName;
        private final int metadata;

        private Rule(String modId, String blockName, int metadata) {
            this.modId = modId;
            this.blockName = blockName;
            this.metadata = metadata;
        }

        static Rule parse(String raw) {
            if (raw == null) {
                return null;
            }
            String text = raw.trim();
            if (text.isEmpty()) {
                return null;
            }
            String[] parts = text.split(":");
            String mod = "*";
            String name;
            int meta = -1;
            if (parts.length >= 2) {
                mod = parts[0].trim();
                name = parts[1].trim();
                if (parts.length >= 3) {
                    meta = parseMeta(parts[2].trim());
                }
            } else {
                name = parts[0].trim();
            }
            if (mod.isEmpty() || name.isEmpty()) {
                return null;
            }
            return new Rule(mod, name, meta);
        }

        private static int parseMeta(String text) {
            if ("*".equals(text) || text.isEmpty()) {
                return -1;
            }
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
                return -1;
            }
        }

        boolean matches(String registryId, int meta) {
            int colon = registryId.indexOf(':');
            String idMod = colon >= 0 ? registryId.substring(0, colon) : "minecraft";
            String idName = colon >= 0 ? registryId.substring(colon + 1) : registryId;
            if (!matchesPart(modId, idMod) || !matchesPart(blockName, idName)) {
                return false;
            }
            return metadata < 0 || metadata == meta;
        }

        private static boolean matchesPart(String pattern, String value) {
            if ("*".equals(pattern)) {
                return true;
            }
            return pattern.equalsIgnoreCase(value);
        }
    }
}
