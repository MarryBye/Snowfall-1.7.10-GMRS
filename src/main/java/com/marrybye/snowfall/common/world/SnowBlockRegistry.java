package com.marrybye.snowfall.common.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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

    /** Layers that fill the upper half of a bottom slab or a straight stair. */
    public static final int HALF_BLOCK_LAYERS = 4;

    private static final int CAP_FIXED = 1;
    private static final int CAP_BUSH = 1 << 1;
    private static final int CAP_PLANTABLE = 1 << 2;
    private static final int CAP_SHEARABLE = 1 << 3;
    private static final int CAP_SLAB = 1 << 4;
    private static final int CAP_STAIRS = 1 << 5;

    private static final int METADATA_VALUES = 16;

    /** Replaced as a whole on every config change, so chunk workers and both game threads never see a partial state. */
    private static volatile Cache cache;

    private SnowBlockRegistry() {}

    private static Cache cache() {
        Cache current = cache;
        int version = Config.getConfigVersion();
        if (current == null || current.version != version) {
            current = new Cache(version);
            cache = current;
        }
        return current;
    }

    /** Compiled rules and per-block answers of one config version. */
    private static final class Cache {

        private final int version;
        private final List<Rule> snowlogWhitelist = compile(Config.snowlogBlockWhitelist);
        private final List<Rule> snowlogBlacklist = compile(Config.snowlogBlockBlacklist);
        private final List<Rule> plantWhitelist = compile(Config.plantTintWhitelist);
        private final List<Rule> plantBlacklist = compile(Config.plantTintBlacklist);
        private final List<Rule> leafWhitelist = compile(Config.leafTintWhitelist);
        private final List<Rule> leafBlacklist = compile(Config.leafTintBlacklist);
        private final Map<Block, BlockInfo> blocks = new ConcurrentHashMap<Block, BlockInfo>();
        private final Map<Block, Boolean> leaves = new ConcurrentHashMap<Block, Boolean>();

        private Cache(int version) {
            this.version = version;
        }

        private BlockInfo info(Block block) {
            BlockInfo info = blocks.get(block);
            if (info == null) {
                info = new BlockInfo(this, block);
                blocks.put(block, info);
            }
            return info;
        }
    }

    /** Answers for the sixteen vanilla metadata values, one bit each. */
    private static final class BlockInfo {

        private int holdsSnow;
        private int plantWhitelisted;
        private int plantBlacklisted;
        private int leafWhitelisted;
        private int leafBlacklisted;

        private BlockInfo(Cache cache, Block block) {
            int caps = capabilities(block);
            for (int meta = 0; meta < METADATA_VALUES; meta++) {
                int bit = 1 << meta;
                holdsSnow |= computeCanHoldSnow(cache, block, caps, meta) ? bit : 0;
                plantWhitelisted |= matches(cache.plantWhitelist, block, meta) ? bit : 0;
                plantBlacklisted |= matches(cache.plantBlacklist, block, meta) ? bit : 0;
                leafWhitelisted |= matches(cache.leafWhitelist, block, meta) ? bit : 0;
                leafBlacklisted |= matches(cache.leafBlacklist, block, meta) ? bit : 0;
            }
        }
    }

    private static boolean isCached(int metadata) {
        return metadata >= 0 && metadata < METADATA_VALUES;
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
        if (block == null || block == Blocks.air) {
            return false;
        }
        Cache current = cache();
        if (isCached(metadata)) {
            return (current.info(block).holdsSnow >> metadata & 1) != 0;
        }
        return computeCanHoldSnow(current, block, capabilities(block), metadata);
    }

    private static boolean computeCanHoldSnow(Cache cache, Block block, int caps, int metadata) {
        if (matches(cache.snowlogBlacklist, block, metadata)) {
            return false;
        }
        if (matches(cache.snowlogWhitelist, block, metadata)) {
            return true;
        }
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

    /** True for blocks with a half-height step whose snow rises from y + 0.5 to the top of the block. */
    public static boolean hasHalfBase(Block block, int metadata) {
        return block instanceof BlockSlab && !block.isOpaqueCube() && (metadata & 8) == 0
            || block instanceof BlockStairs && (metadata & 4) == 0;
    }

    /** Maximum map snow layers this block can hold. Bottom slabs and straight stairs stop at half height (4). */
    public static int maxLayersForBlock(Block block, int metadata) {
        int limit = Math.max(1, Math.min(SnowLogging.MAX_LAYERS, Config.snowMaxLayers));
        if (block == null) {
            return limit;
        }
        return hasHalfBase(block, metadata) ? Math.min(limit, HALF_BLOCK_LAYERS) : limit;
    }

    public static boolean isLeafBlock(IBlockAccess world, int x, int y, int z, Block block) {
        if (block == null) {
            return false;
        }
        if (block.getMaterial() == Material.leaves) {
            return true;
        }
        Map<Block, Boolean> leaves = cache().leaves;
        Boolean cached = leaves.get(block);
        if (cached == null) {
            cached = Boolean.valueOf(block.isLeaves(world, x, y, z));
            leaves.put(block, cached);
        }
        return cached.booleanValue();
    }

    public static boolean isPlantTintBlacklisted(Block block, int metadata) {
        Cache current = cache();
        if (current.plantBlacklist.isEmpty() || block == null) {
            return false;
        }
        return isCached(metadata) ? (current.info(block).plantBlacklisted >> metadata & 1) != 0
            : matches(current.plantBlacklist, block, metadata);
    }

    public static boolean isPlantTintWhitelisted(Block block, int metadata) {
        Cache current = cache();
        if (current.plantWhitelist.isEmpty() || block == null) {
            return false;
        }
        return isCached(metadata) ? (current.info(block).plantWhitelisted >> metadata & 1) != 0
            : matches(current.plantWhitelist, block, metadata);
    }

    public static boolean isLeafTintBlacklisted(Block block, int metadata) {
        Cache current = cache();
        if (current.leafBlacklist.isEmpty() || block == null) {
            return false;
        }
        return isCached(metadata) ? (current.info(block).leafBlacklisted >> metadata & 1) != 0
            : matches(current.leafBlacklist, block, metadata);
    }

    public static boolean isLeafTintWhitelisted(Block block, int metadata) {
        Cache current = cache();
        if (current.leafWhitelist.isEmpty() || block == null) {
            return false;
        }
        return isCached(metadata) ? (current.info(block).leafWhitelisted >> metadata & 1) != 0
            : matches(current.leafWhitelist, block, metadata);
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
        // Water plants such as seagrass share IShearable with land plants, but snow cannot lie under water.
        boolean excluded = block.getMaterial() == Material.water || block instanceof BlockCrops
            || block instanceof BlockStem
            || block instanceof BlockNetherWart;
        if (!excluded) {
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
