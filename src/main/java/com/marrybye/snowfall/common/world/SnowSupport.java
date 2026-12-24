package com.marrybye.snowfall.common.world;

import java.util.Locale;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.IShearable;

import com.marrybye.snowfall.Config;

/**
 * Shared snow rules: biome/weather checks, support checks and the column accumulator used by both the tick handler
 * and the world generator.
 */
public final class SnowSupport {

    public static final int LEAF_TINT = 0xEAF4FF;
    public static final int PLANT_TINT = 0xEAF4FF;
    public static final int FLOWER_TINT = 0xE0EEF7;
    public static final float LEAF_FROST_STRENGTH = 0.78F;
    public static final float PLANT_FROST_STRENGTH = 0.78F;
    public static final float FLOWER_FROST_STRENGTH = 0.45F;

    public enum TintKind {
        NONE,
        LEAF,
        PLANT,
        FLOWER
    }

    private static final int COLUMN_BLOCKED = 0;
    private static final int COLUMN_OPEN = 1;
    private static final int COLUMN_SNOW = 2;

    /**
     * Per-biome-ID class that does not depend on the temperature at a position: 0 = unknown, otherwise one of the
     * BIOME_ constants.
     */
    private static volatile byte[] BIOME_SNOWY_CACHE = new byte[256];
    private static final byte BIOME_EXCLUDED = -1;
    private static final byte BIOME_BY_TEMPERATURE = 1;
    private static final byte BIOME_SNOWY = 2;
    /** Listed in extraSnowyBiomes. */
    private static final byte BIOME_FORCED_SNOWY = 3;
    /** Vanilla snow and ice need a block light below this value. */
    private static final int MAX_SNOW_LIGHT = 10;
    private static final ThreadLocal<Boolean> SUPPRESS_BLOCK_TINT = new ThreadLocal<Boolean>();

    private SnowSupport() {}

    /** Clears caches that depend on config values or biome registrations. */
    public static void onConfigChanged() {
        int size = Math.max(256, BiomeGenBase.getBiomeGenArray().length);
        BIOME_SNOWY_CACHE = new byte[size];
    }

    public static void setSuppressBlockTint(boolean suppress) {
        if (suppress) {
            SUPPRESS_BLOCK_TINT.set(Boolean.TRUE);
        } else {
            SUPPRESS_BLOCK_TINT.remove();
        }
    }

    public static boolean isBlockTintSuppressed() {
        return Boolean.TRUE.equals(SUPPRESS_BLOCK_TINT.get());
    }

    public static boolean isExcludedDimension(World world) {
        return world != null && Config.containsInt(Config.excludedDimensions, world.provider.dimensionId);
    }

    /** True when the biome belongs to the Nether/End or is listed in the excluded biomes config. */
    public static boolean isExcludedDimensionBiome(BiomeGenBase biome) {
        return biome == null || biomeClass(biome) == BIOME_EXCLUDED;
    }

    public static boolean isAbsoluteWinter(World world) {
        return world != null && Config.enabled
            && Config.absoluteWinter
            && !isExcludedDimension(world)
            && Config.containsInt(Config.absoluteWinterDimensions, world.provider.dimensionId);
    }

    public static boolean isSnowyBiome(IBlockAccess world, int x, int z) {
        int y = 64;
        if (world instanceof World) {
            int top = ((World) world).getPrecipitationHeight(x, z);
            if (top > 0 && top <= 255) {
                y = top;
            }
        }
        return isSnowyBiome(world, x, y, z);
    }

    public static boolean isSnowyBiome(IBlockAccess world, int x, int y, int z) {
        return isSnowyBiome(world, world instanceof World ? (World) world : null, x, y, z);
    }

    private static boolean isSnowyBiome(IBlockAccess access, World knownWorld, int x, int y, int z) {
        if (!Config.enabled) {
            return false;
        }
        World world = access instanceof World ? (World) access : knownWorld;
        if (world != null) {
            if (isExcludedDimension(world)) {
                return false;
            }
        }
        // IBlockAccess.getBiomeGenForCoords is @SideOnly(CLIENT) and stripped from the dedicated server runtime, so
        // server and World callers must go through World. ChunkCache/WorldSlice fallback only runs on the client.
        BiomeGenBase biome = world != null ? world.getBiomeGenForCoords(x, z) : access.getBiomeGenForCoords(x, z);
        if (biome == null) {
            return false;
        }
        byte type = biomeClass(biome);
        if (type == BIOME_EXCLUDED) {
            return false;
        }
        if (type != BIOME_BY_TEMPERATURE || isAbsoluteWinter(world)) {
            return true;
        }
        return biome.getEnableSnow() || biome.getFloatTemperature(x, y, z) <= 0.15F;
    }

    private static byte biomeClass(BiomeGenBase biome) {
        int id = biome.biomeID;
        byte[] cache = BIOME_SNOWY_CACHE;
        boolean cacheable = id >= 0 && id < cache.length;
        byte type = cacheable ? cache[id] : 0;
        if (type == 0) {
            type = classifyBiomeStatic(biome);
            if (cacheable) {
                cache[id] = type;
            }
        }
        return type;
    }

    /**
     * Temperature for the vanilla freezing check. Only absolute winter and biomes the user listed as snowy freeze water
     * that would stay open otherwise; every other biome keeps its own temperature, so the open patches that Oceans And
     * Caves leaves in a frozen ocean or the raised snow line of Tectonic Continents stay as they are.
     */
    public static float freezeTemperature(World world, int x, int z, float original) {
        if (!Config.enabled || isExcludedDimension(world)) {
            return original;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        byte type = biome == null ? BIOME_EXCLUDED : biomeClass(biome);
        if (type == BIOME_EXCLUDED) {
            return original;
        }
        boolean forced = isAbsoluteWinter(world) ? Config.freezeWater : type == BIOME_FORCED_SNOWY;
        return forced ? -1.0F : original;
    }

    /** Temperature for the drawn weather: columns where snow settles get snowfall even in a biome too warm for it. */
    public static float weatherTemperature(World world, int x, int z, float original) {
        return original >= 0.15F && world != null && isSnowyBiome(world, x, z) ? 0.0F : original;
    }

    private static boolean matchesBiomeList(BiomeGenBase biome, String[] entries) {
        if (entries == null || entries.length == 0) {
            return false;
        }
        String id = String.valueOf(biome.biomeID);
        String name = biome.biomeName;
        for (String entry : entries) {
            if (entry == null) {
                continue;
            }
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.equals(id) || name != null && trimmed.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    private static byte classifyBiomeStatic(BiomeGenBase biome) {
        if (biome == BiomeGenBase.hell || biome == BiomeGenBase.sky
            || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.NETHER)
            || BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.END)
            || matchesBiomeList(biome, Config.excludedBiomes)) {
            return BIOME_EXCLUDED;
        }
        if (matchesBiomeList(biome, Config.extraSnowyBiomes)) {
            return BIOME_FORCED_SNOWY;
        }
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)) {
            return BIOME_SNOWY;
        }
        // Some modded cold biomes place snow during generation without setting enableSnow or dropping base temperature
        // below 0.15F. Treat explicitly icy/frozen cold biomes as snowy so their snow does not melt.
        if (biome.temperature <= 0.35F && biome.biomeName != null) {
            String name = biome.biomeName.toLowerCase(Locale.ROOT);
            if (name.contains("ice") || name.contains("frozen")
                || name.contains("snow")
                || name.contains("glacier")
                || name.contains("tundra")
                || name.contains("arctic")
                || name.contains("polar")) {
                return BIOME_SNOWY;
            }
        }
        return BIOME_BY_TEMPERATURE;
    }

    /** True when snow is falling at this column right now. Absolute winter only changes rain into snow. */
    public static boolean isSnowingAt(World world, int x, int z) {
        if (world == null || !Config.enabled || isExcludedDimension(world)) {
            return false;
        }
        if (!world.isRaining()) {
            return false;
        }
        if (isAbsoluteWinter(world)) {
            return isSnowyBiome(world, x, 64, z);
        }
        int top = snowTop(world, x, z);
        int y = top > 0 ? top : 64;
        return isSnowyBiome(world, x, y, z);
    }

    public static boolean isLeafBlock(IBlockAccess world, int x, int y, int z, Block block) {
        return SnowBlockRegistry.isLeafBlock(world, x, y, z, block);
    }

    /** True for tree logs (vanilla and modded blocks that report isWood), never for wooden planks or roofs. */
    public static boolean isTreeTrunk(IBlockAccess world, int x, int y, int z, Block block) {
        return block != null && (block instanceof BlockLog || block.isWood(world, x, y, z));
    }

    /**
     * Vanilla snow support plus leaves, inverted stairs, fully snowed bottom slabs/straight stairs and top slabs with
     * a full flat top face.
     */
    public static boolean canSupportSnow(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.ice || block == Blocks.packed_ice) {
            return false;
        }
        if (isLeafBlock(world, x, y, z, block)) {
            return true;
        }
        if (block == Blocks.snow_layer) {
            return (world.getBlockMetadata(x, y, z) & 7) == 7;
        }
        if (block instanceof BlockStairs) {
            int meta = world.getBlockMetadata(x, y, z);
            return (meta & 4) != 0 || isFilledHalfBlock(world, x, y, z, block, meta);
        }
        if (block instanceof BlockSlab) {
            if (block.isOpaqueCube()) {
                return true;
            }
            int meta = world.getBlockMetadata(x, y, z);
            return (meta & 8) != 0 || isFilledHalfBlock(world, x, y, z, block, meta);
        }
        // Same rule as vanilla BlockSnow, so snow that vanilla allows is never removed.
        return block.isOpaqueCube() && block.getMaterial()
            .blocksMovement();
    }

    /** Snow filled the open half of a bottom slab or straight stair up to the top of the block. */
    private static boolean isFilledHalfBlock(World world, int x, int y, int z, Block block, int meta) {
        return Config.snowLogging && SnowLogging.canHoldSnow(block, meta)
            && SnowLogging.getLayers(world, x, y, z) >= SnowBlockRegistry.HALF_BLOCK_LAYERS;
    }

    /** Snow never settles next to a light source; without this check it would be placed and melted over and over. */
    private static boolean isTooBright(World world, int x, int y, int z) {
        return world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) >= MAX_SNOW_LIGHT;
    }

    public static boolean canPlaceSnowAt(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        if (block.getMaterial() != Material.air && block != Blocks.snow_layer) {
            return false;
        }
        return canSupportSnow(world, x, y - 1, z);
    }

    /**
     * Tries to add one snow layer to a column. The top support is always considered; when it is a leaf block and
     * {@code snowUnderTrees} is enabled, the first solid ground below the canopy is covered as well.
     */
    public static void accumulateColumn(World world, int x, int z) {
        accumulateColumn(world, x, z, false);
    }

    /**
     * Tries to add one snow layer to a column. When {@code worldgen} is true, writes use block flag 2 and suppress
     * per-block network sync packets to avoid neighbor chunk-loading cascades and packet floods during generation.
     */
    public static void accumulateColumn(World world, int x, int z, boolean worldgen) {
        accumulateColumn(world, x, z, worldgen, null);
    }

    /** Accumulates a column with a canopy value that the caller already computed, if any. */
    public static void accumulateColumn(World world, int x, int z, boolean worldgen, Boolean knownCanopy) {
        accumulateColumnInternal(world, x, z, worldgen, knownCanopy, true);
    }

    private static boolean accumulateColumnInternal(World world, int x, int z, boolean worldgen, Boolean knownCanopy,
        boolean allowSmoothing) {
        if (!Config.enabled) {
            return false;
        }
        if (allowSmoothing && Config.snowSmoothing
            && Config.snowMaxLayers > 1
            && trySmoothNeighbor(world, x, z, worldgen)) {
            return true;
        }
        int top = snowTop(world, x, z);
        if (top <= 0 || top > 255) {
            return false;
        }

        boolean canopy = knownCanopy != null ? knownCanopy.booleanValue()
            : Config.snowUnderTrees && hasCanopy(world, x, z);
        boolean placedAnything = false;
        boolean placedGround = false;
        boolean skipNext = false;

        for (int y = top; y > 0; y--) {
            if (skipNext) {
                skipNext = false;
                continue;
            }
            Block block = world.getBlock(x, y, z);
            Block below = world.getBlock(x, y - 1, z);
            int meta = world.getBlockMetadata(x, y, z);
            boolean open = block.getMaterial() == Material.air || block == Blocks.snow_layer;

            // A door half, plant, fence or anvil can hold snow in its own position.
            if (Config.snowLogging && y > 1
                && SnowLogging.canHoldSnow(block, meta)
                && canSupportSnow(world, x, y - 1, z)) {
                if (!isTooBright(world, x, y, z) && SnowLogging.snowlog(world, x, y, z, false, !worldgen)) {
                    placedAnything = true;
                    if (!canopy || isGroundAnchored(world, x, y, z, below)) {
                        return true;
                    }
                    continue;
                }
            }

            // Snowlogging wins over a new layer above the block, otherwise fences, doors and anvils would never get
            // snow inside their own block and a plant would never be found under an existing snow layer.
            if (Config.snowLogging && open && y > 1) {
                int belowMeta = world.getBlockMetadata(x, y - 1, z);
                if (SnowLogging.canHoldSnow(below, belowMeta) && canSupportSnow(world, x, y - 2, z)) {
                    if (!isTooBright(world, x, y - 1, z) && SnowLogging.snowlog(world, x, y - 1, z, false, !worldgen)) {
                        placedAnything = true;
                        boolean groundAnchored = isGroundAnchored(world, x, y - 1, z, world.getBlock(x, y - 2, z));
                        if (!canopy || groundAnchored) {
                            return true;
                        }
                        skipNext = true;
                        continue;
                    }
                }
            }

            if (block == Blocks.snow_layer) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    world.setBlock(x, y, z, Blocks.air, 0, worldgen ? 2 : 3);
                    continue;
                }
                boolean leaves = isLeafBlock(world, x, y - 1, z, below) || snowRestsOnLeaves(world, x, y, z);
                if (leaves) {
                    if (Config.snowOnLeaves && raiseSnow(world, x, y, z, worldgen)) {
                        placedAnything = true;
                    }
                    continue;
                }
                if (!canopy) {
                    if (raiseSnow(world, x, y, z, worldgen)) {
                        placedAnything = true;
                    }
                    break;
                }
                if (!placedGround && !isTreeTrunk(world, x, y - 1, z, below)) {
                    placedGround = true;
                    if (raiseSnow(world, x, y, z, worldgen)) {
                        placedAnything = true;
                    }
                    break;
                }
                continue;
            }

            if (block.getMaterial() == Material.air) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    continue;
                }
                boolean leafStack = below == Blocks.snow_layer && snowRestsOnLeaves(world, x, y, z);
                boolean leaves = isLeafBlock(world, x, y - 1, z, below) || leafStack;
                if (leaves) {
                    if (Config.snowOnLeaves && canAddSnowBlock(world, x, y, z)) {
                        if (placeSnow(world, x, y, z, worldgen)) {
                            placedAnything = true;
                        }
                    }
                    continue;
                }
                if (!canopy) {
                    if (!canAddSnowBlock(world, x, y, z)) {
                        break;
                    }
                    if (placeSnow(world, x, y, z, worldgen)) {
                        placedAnything = true;
                    }
                    break;
                }
                if (!placedGround && !isTreeTrunk(world, x, y - 1, z, below)) {
                    placedGround = true;
                    if (canAddSnowBlock(world, x, y, z) && placeSnow(world, x, y, z, worldgen)) {
                        placedAnything = true;
                    }
                    break;
                }
                continue;
            }

            // Without a canopy there is nothing below the first solid block that could receive snow. Stop there so a
            // frozen ocean or a closed roof does not make the accumulator scan down to bedrock. Snowloggable blocks are
            // skipped so the lower half of a double plant or door is still reached.
            if (!canopy) {
                if (!SnowLogging.canHoldSnow(block, meta)) {
                    break;
                }
            } else {
                Material material = block.getMaterial();
                if (!isLeafBlock(world, x, y, z, block) && !isTreeTrunk(world, x, y, z, block)
                    && material != Material.plants
                    && material != Material.vine
                    && !SnowLogging.canHoldSnow(block, meta)) {
                    break;
                }
            }
        }

        if (!worldgen && Config.freezeWater && isAbsoluteWinter(world) && world.rand.nextInt(8) == 0) {
            freezeColumn(world, x, z, false);
        }
        return placedAnything;
    }

    private static boolean isGroundAnchored(IBlockAccess world, int x, int y, int z, Block below) {
        if (below == null || below.getMaterial() == Material.air) {
            return false;
        }
        if (isLeafBlock(world, x, y - 1, z, below) || isTreeTrunk(world, x, y - 1, z, below)) {
            return false;
        }
        return true;
    }

    private static boolean trySmoothNeighbor(World world, int x, int z, boolean worldgen) {
        int currentHeight = snowStackHeight(world, x, z);
        if (currentHeight <= 0) {
            return false;
        }
        int[] dx = new int[] { -1, 1, 0, 0 };
        int[] dz = new int[] { 0, 0, -1, 1 };
        for (int i = 0; i < 4; i++) {
            int nx = x + dx[i];
            int nz = z + dz[i];
            if (!world.getChunkProvider()
                .chunkExists(nx >> 4, nz >> 4)) {
                continue;
            }
            int neighborHeight = snowStackHeight(world, nx, nz);
            if (currentHeight >= neighborHeight + 2) {
                if (accumulateColumnInternal(world, nx, nz, worldgen, null, false)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Visual snow layers of the contiguous snow stack at the top of a column. */
    private static int snowStackHeight(World world, int x, int z) {
        int top = snowTop(world, x, z);
        if (top <= 0 || top > 255) {
            return 0;
        }
        int height = 0;
        for (int y = top - 1; y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.snow_layer) {
                height += (world.getBlockMetadata(x, y, z) & 7) + 1;
            } else {
                break;
            }
        }
        return height;
    }

    /**
     * Returns the first Y above the contiguous snow stack of a column. The height map ignores snow layers because they
     * are not opaque, so a multi-block snow pile has to be walked explicitly.
     */
    private static int snowTop(World world, int x, int z) {
        int y = world.getPrecipitationHeight(x, z);
        if (y <= 0 || y > 255) {
            return 0;
        }
        while (y <= 255) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.snow_layer) {
                y++;
                continue;
            }
            break;
        }
        return y > 255 ? 0 : y;
    }

    /**
     * Number of contiguous snow layer blocks directly below the given air position. Accumulation never makes full snow
     * blocks, so those are terrain or a build and count as ground.
     */
    private static int countSnowBlocksBelow(World world, int x, int z, int y) {
        int count = 0;
        for (int yy = y - 1; yy > 0; yy--) {
            Block block = world.getBlock(x, yy, z);
            if (block == Blocks.snow_layer) {
                count++;
            } else {
                break;
            }
        }
        return count;
    }

    /** True when the contiguous snow stack starting at the given snow position rests on leaves. */
    private static boolean snowRestsOnLeaves(World world, int x, int snowY, int z) {
        for (int y = snowY - 1; y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.snow_layer) {
                continue;
            }
            return isLeafBlock(world, x, y, z, block);
        }
        return false;
    }

    /** A new snow block may only start on top of a full stack when the configured height is not reached yet. */
    private static boolean canAddSnowBlock(World world, int x, int y, int z) {
        Block below = world.getBlock(x, y - 1, z);
        if (below != Blocks.snow_layer) {
            return true;
        }
        int stack = countSnowBlocksBelow(world, x, z, y);
        if (snowRestsOnLeaves(world, x, y, z)) {
            return stack < 1;
        }
        return stack < Math.max(1, Config.snowMaxHeight);
    }

    private static boolean placeSnow(World world, int x, int y, int z, boolean worldgen) {
        Block below = world.getBlock(x, y - 1, z);
        int belowMeta = world.getBlockMetadata(x, y - 1, z);
        if (Config.snowLogging && SnowLogging.canHoldSnow(below, belowMeta)
            && !SnowBlockRegistry.hasHalfBase(below, belowMeta)) {
            return false;
        }
        if (isTooBright(world, x, y, z) || !canPlaceSnowAt(world, x, y, z)) {
            return false;
        }
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.snow_layer) {
            return raiseSnow(world, x, y, z, worldgen);
        }
        world.setBlock(x, y, z, Blocks.snow_layer, 0, worldgen ? 2 : 3);
        return true;
    }

    private static boolean raiseSnow(World world, int x, int y, int z, boolean worldgen) {
        int meta = world.getBlockMetadata(x, y, z);
        int index = meta & 7;
        int belowBlocks = countSnowBlocksBelow(world, x, z, y);
        boolean leafStack = snowRestsOnLeaves(world, x, y, z);
        int maxLayers;
        if (leafStack) {
            maxLayers = Math.max(1, Math.min(8, Config.snowMaxLayers));
        } else if (belowBlocks < Math.max(1, Config.snowMaxHeight) - 1) {
            maxLayers = 8;
        } else {
            maxLayers = Math.max(1, Math.min(8, Config.snowMaxLayers));
        }
        if (index + 1 < maxLayers && !isTooBright(world, x, y, z)) {
            world.setBlockMetadataWithNotify(x, y, z, index + 1, worldgen ? 2 : 3);
            return true;
        }
        return false;
    }

    /** Slowly removes snow in warm biomes or under bright light. */
    public static void meltColumn(World world, int x, int z) {
        melt(world, x, z, true);
    }

    /** Removes one snow layer near a warm light source even while snow is falling. */
    public static void meltByLight(World world, int x, int z) {
        melt(world, x, z, false);
    }

    private static void melt(World world, int x, int z, boolean allowWarm) {
        if (!Config.enabled || !Config.snowMelting) {
            return;
        }
        int top = snowTop(world, x, z);
        if (top <= 0 || top > 255) {
            return;
        }
        int floor = Math.max(1, top - 40);
        for (int y = top; y >= floor; y--) {
            int snowlogged = SnowLogging.getLayers(world, x, y, z);
            boolean bright = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11;
            if (snowlogged > 0) {
                boolean warm = allowWarm && !isSnowyBiome(world, x, y, z);
                if (warm || bright) {
                    SnowLogging.removeLayer(world, x, y, z);
                    return;
                }
            }
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.snow_layer) {
                boolean warm = allowWarm && !isSnowyBiome(world, x, y, z);
                if (warm || bright) {
                    int meta = world.getBlockMetadata(x, y, z);
                    int layers = meta & 7;
                    if (layers > 0) {
                        world.setBlockMetadataWithNotify(x, y, z, layers - 1, 3);
                    } else {
                        world.setBlockToAir(x, y, z);
                    }
                    return;
                }
                continue;
            }
            if (snowlogged == 0 && block.isOpaqueCube() && !isTreeTrunk(world, x, y, z, block)) {
                break;
            }
        }
    }

    /** Blends a base colour toward a frost tint, preserving the base hue variation. */
    public static int blendFrostColor(int baseColor, int targetTint, float strength) {
        float s = Math.max(0.0F, Math.min(1.0F, strength));
        int br = baseColor >> 16 & 255;
        int bg = baseColor >> 8 & 255;
        int bb = baseColor & 255;
        int tr = targetTint >> 16 & 255;
        int tg = targetTint >> 8 & 255;
        int tb = targetTint & 255;
        int r = Math.round(br * (1.0F - s) + tr * s);
        int g = Math.round(bg * (1.0F - s) + tg * s);
        int b = Math.round(bb * (1.0F - s) + tb * s);
        return (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }

    public static int applyTint(int baseColor, TintKind kind) {
        if (kind == TintKind.LEAF) {
            return blendFrostColor(baseColor, LEAF_TINT, LEAF_FROST_STRENGTH);
        }
        if (kind == TintKind.FLOWER) {
            return blendFrostColor(baseColor, FLOWER_TINT, FLOWER_FROST_STRENGTH);
        }
        if (kind == TintKind.PLANT) {
            return blendFrostColor(baseColor, PLANT_TINT, PLANT_FROST_STRENGTH);
        }
        return baseColor;
    }

    /** Reads the unmodified colour from a block while suppressing our own colour hooks. */
    public static int baseColor(Block block, IBlockAccess world, int x, int y, int z) {
        setSuppressBlockTint(true);
        try {
            return block.colorMultiplier(world, x, y, z);
        } finally {
            setSuppressBlockTint(false);
        }
    }

    /** Central plant/leaf tint classification including the configured whitelist and blacklist. */
    public static TintKind classifyTintablePlant(IBlockAccess world, int x, int y, int z, Block block, int metadata) {
        if (block == null || !Config.enabled) {
            return TintKind.NONE;
        }
        if (block instanceof net.minecraft.block.BlockCrops || block instanceof net.minecraft.block.BlockStem
            || block instanceof net.minecraft.block.BlockNetherWart) {
            return TintKind.NONE;
        }
        if (isLeafBlock(world, x, y, z, block)) {
            if (SnowBlockRegistry.isLeafTintBlacklisted(block, metadata)) {
                return TintKind.NONE;
            }
            return TintKind.LEAF;
        }
        if (SnowBlockRegistry.isLeafTintWhitelisted(block, metadata)
            && !SnowBlockRegistry.isLeafTintBlacklisted(block, metadata)) {
            return TintKind.LEAF;
        }
        if (SnowBlockRegistry.isPlantTintBlacklisted(block, metadata)) {
            return TintKind.NONE;
        }
        boolean basePlant = block instanceof BlockFlower || block instanceof net.minecraft.block.BlockBush
            || ((block.getMaterial() == Material.plants || block.getMaterial() == Material.vine)
                && !block.isOpaqueCube())
            || (block instanceof IShearable && !block.isOpaqueCube() && block.getMaterial() != Material.leaves);
        if (!basePlant) {
            if (SnowBlockRegistry.isPlantTintWhitelisted(block, metadata)) {
                return TintKind.PLANT;
            }
            return TintKind.NONE;
        }
        if (block instanceof BlockDoublePlant) {
            int type = metadata & 7;
            if ((metadata & 8) != 0 && world != null) {
                type = world.getBlockMetadata(x, y - 1, z) & 7;
            }
            return type == 2 || type == 3 ? TintKind.PLANT : TintKind.FLOWER;
        }
        if (block instanceof BlockFlower) {
            return TintKind.FLOWER;
        }
        return TintKind.PLANT;
    }

    /** True when a leaf block is covered by snow or sits on an open snowy column. */
    public static boolean shouldTintLeaves(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyLeaves || isBlockTintSuppressed()) {
            return false;
        }
        Block block = access.getBlock(x, y, z);
        int meta = access.getBlockMetadata(x, y, z);
        if (SnowBlockRegistry.isLeafTintBlacklisted(block, meta)) {
            return false;
        }
        int state = columnSnowState(access, weatherWorld, x, y, z);
        if (state == COLUMN_BLOCKED) {
            return false;
        }
        if (state == COLUMN_SNOW) {
            return true;
        }
        return isSnowyAt(access, weatherWorld, x, y, z);
    }

    /** True when a plant carries a snowlog layer, has snow above it or sits on an open snowy column. */
    public static boolean shouldTintPlants(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyPlants || isBlockTintSuppressed()) {
            return false;
        }
        Block block = access.getBlock(x, y, z);
        int meta = access.getBlockMetadata(x, y, z);
        if (SnowBlockRegistry.isPlantTintBlacklisted(block, meta)) {
            return false;
        }
        if (SnowLogging.getLayers(access, x, y, z) > 0) {
            return true;
        }
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (meta & 8) != 0
            && SnowLogging.getLayers(access, x, y - 1, z) > 0) {
            return true;
        }
        int state = columnSnowState(access, weatherWorld, x, y, z);
        if (state == COLUMN_BLOCKED) {
            return false;
        }
        if (state == COLUMN_SNOW) {
            return true;
        }
        return isSnowyAt(access, weatherWorld, x, y, z);
    }

    private static boolean isSnowyAt(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled) {
            return false;
        }
        if (weatherWorld != null && isExcludedDimension(weatherWorld)) {
            return false;
        }
        if (isSnowyBiome(access, weatherWorld, x, y, z)) {
            return true;
        }
        // A tree standing on a biome border used to have one half frosted and the other half green because every
        // leaf looked only at its own column. Treat a column touching a snowy biome as snowy too so the transition
        // is continuous.
        return isSnowyBiome(access, weatherWorld, x - 1, y, z) || isSnowyBiome(access, weatherWorld, x + 1, y, z)
            || isSnowyBiome(access, weatherWorld, x, y, z - 1)
            || isSnowyBiome(access, weatherWorld, x, y, z + 1);
    }

    /**
     * Looks upward through air, leaves and plants. Snow directly above means a snowy canopy; a hard block stops the
     * search so indoor foliage stays green. The search reaches the highest filled section of the chunk, otherwise
     * plants under a very high cave ceiling would count as standing in the open.
     */
    private static int columnSnowState(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        // IBlockAccess.getHeight is @SideOnly(CLIENT); World.getHeight exists on both sides.
        int height = access instanceof World ? ((World) access).getHeight() : access.getHeight();
        int max = weatherWorld == null ? Math.min(height, y + 40)
            : Math.min(
                height,
                weatherWorld.getChunkFromBlockCoords(x, z)
                    .getTopFilledSegment() + 16);
        for (int yy = y + 1; yy < max; yy++) {
            Block block = access.getBlock(x, yy, z);
            if (block == Blocks.snow || block == Blocks.snow_layer) {
                return COLUMN_SNOW;
            }
            Material material = block.getMaterial();
            if (material == Material.air || isLeafBlock(access, x, yy, z, block)
                || material == Material.plants
                || material == Material.vine) {
                continue;
            }
            return COLUMN_BLOCKED;
        }
        return COLUMN_OPEN;
    }

    /** True when any of the nine columns around this position carries a tree canopy above its ground. */
    public static boolean hasCanopy(World world, int x, int z) {
        int surface = world.getTopSolidOrLiquidBlock(x, z);
        if (surface <= 0) {
            return false;
        }
        int floor = Math.max(1, surface - 2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int columnX = x + dx;
                int columnZ = z + dz;
                if (!world.getChunkProvider()
                    .chunkExists(columnX >> 4, columnZ >> 4)) {
                    continue;
                }
                int top = Math
                    .max(world.getPrecipitationHeight(columnX, columnZ), world.getHeightValue(columnX, columnZ));
                if (top <= 0 || top > 255) {
                    continue;
                }
                for (int y = top; y >= floor; y--) {
                    Block block = world.getBlock(columnX, y, columnZ);
                    if (isLeafBlock(world, columnX, y, columnZ, block)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Covers one column with a top layer and, when there is a canopy, with ground snow below it. */
    public static void coverColumn(World world, int x, int z) {
        coverColumn(world, x, z, false);
    }

    public static void coverColumn(World world, int x, int z, boolean worldgen) {
        coverColumn(world, x, z, worldgen, null);
    }

    public static void coverColumn(World world, int x, int z, boolean worldgen, Boolean knownCanopy) {
        if (!Config.enabled) {
            return;
        }
        boolean canopy = knownCanopy != null ? knownCanopy.booleanValue()
            : Config.snowUnderTrees && hasCanopy(world, x, z);
        if (Config.snowWorldgenTopLayers || (Config.snowWorldgenUnderTrees && canopy)) {
            accumulateColumn(world, x, z, worldgen, Boolean.valueOf(canopy));
        }
    }

    /** The game only puts snow on free ground while a chunk is generated, so plants in the open would stay bare. */
    static void coverOpenPlant(World world, int x, int z) {
        int y = world.getPrecipitationHeight(x, z);
        if (y <= 0 || y > 255 || SnowLogging.getLayers(world, x, y, z) > 0) {
            return;
        }
        if (world.getBlock(x, y, z) != Blocks.snow_layer && canSupportSnow(world, x, y - 1, z)
            && !isTooBright(world, x, y, z)) {
            SnowLogging.snowlog(world, x, y, z, false, false);
        }
    }

    /**
     * True when the automatic visual snow base belongs on this block in visual mode: it is supported by the snow map
     * rules, rests on a non-air block and all four horizontal neighbours carry snow.
     */
    public static boolean shouldRenderVisualBase(IBlockAccess world, Block block, int x, int y, int z, int metadata) {
        if (!Config.enabled || !Config.snowLogging || !Config.visualSnowCover) {
            return false;
        }
        if (block == null || block.getMaterial() == Material.air
            || block == Blocks.snow_layer
            || block == Blocks.snow) {
            return false;
        }
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (metadata & 8) != 0) {
            return false;
        }
        boolean supported = SnowLogging.canHoldSnow(block, metadata)
            || block.hasTileEntity(metadata) && (block.isOpaqueCube() || block.renderAsNormalBlock());
        if (!supported) {
            return false;
        }
        if (world.getBlock(x, y - 1, z)
            .getMaterial() == Material.air) {
            return false;
        }
        return hasSnowAround(world, x, y, z);
    }

    /** True when all four horizontal neighbours of a block carry snow. Used for the decorative snow under chests. */
    public static boolean hasSnowAround(IBlockAccess world, int x, int y, int z) {
        return isSnowAt(world, x - 1, y, z) && isSnowAt(world, x + 1, y, z)
            && isSnowAt(world, x, y, z - 1)
            && isSnowAt(world, x, y, z + 1);
    }

    private static boolean isSnowAt(IBlockAccess world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.snow || block == Blocks.snow_layer) {
            return true;
        }
        return SnowLogging.getLayers(world, x, y, z) > 0;
    }

    /**
     * Freezes the surface water and quenches the surface lava of one column while a chunk is generated or retrofitted.
     */
    public static void freezeColumn(World world, int x, int z) {
        freezeColumn(world, x, z, true);
    }

    /**
     * Freezes the exposed liquid of one column. Tree canopies are looked through, but a roof or a cave ceiling stops
     * the search. Outside of generation lava stays untouched and light keeps water open, as in vanilla.
     */
    private static void freezeColumn(World world, int x, int z, boolean generation) {
        int surface = exposedSurface(world, x, z);
        if (surface <= 0 || !generation && isTooBright(world, x, surface, z)) {
            return;
        }
        for (int y = surface; y > Math.max(0, surface - Math.max(1, Config.freezeWaterDepth)); y--) {
            if (world.getBlockMetadata(x, y, z) != 0) {
                return;
            }
            Block block = world.getBlock(x, y, z);
            if (Config.freezeWater && (block == Blocks.water || block == Blocks.flowing_water)) {
                world.setBlock(x, y, z, Blocks.ice, 0, 2);
            } else
                if (generation && Config.quenchSurfaceLava && (block == Blocks.lava || block == Blocks.flowing_lava)) {
                    world.setBlock(x, y, z, Blocks.obsidian, 0, 2);
                } else {
                    return;
                }
        }
    }

    /** Highest block of a column that is not air, snow, foliage or a plant; 0 when there is none. */
    private static int exposedSurface(World world, int x, int z) {
        for (int y = Math.min(255, world.getPrecipitationHeight(x, z) - 1); y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            Material material = block.getMaterial();
            if (material != Material.air && material != Material.plants
                && material != Material.vine
                && block != Blocks.snow_layer
                && !isLeafBlock(world, x, y, z, block)) {
                return y;
            }
        }
        return 0;
    }
}
