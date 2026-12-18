package com.marrybye.snowfall.common.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import com.marrybye.snowfall.Config;

/**
 * Shared snow rules: biome/weather checks, support checks and the column accumulator used by both the tick handler
 * and the world generator.
 */
public final class SnowSupport {

    public static final int LEAF_TINT = 0xEAF4FF;
    public static final int PLANT_TINT = 0xEAF4FF;
    public static final int FLOWER_TINT = 0xE0EEF7;

    private static final int COLUMN_BLOCKED = 0;
    private static final int COLUMN_OPEN = 1;
    private static final int COLUMN_SNOW = 2;

    /**
     * Static per-biome-ID cache for non-temperature-varying snowy tags/names (0 = unknown, 1 = not static snowy,
     * 2 = always snowy, -1 = non-overworld/never snowy). Avoids per-block BiomeDictionary + toLowerCase allocations
     * during chunk meshing.
     */
    private static final byte[] BIOME_SNOWY_CACHE = new byte[256];
    private static final ThreadLocal<Boolean> SUPPRESS_BLOCK_TINT = new ThreadLocal<Boolean>();

    private SnowSupport() {}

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

    public static boolean isExcludedDimensionBiome(BiomeGenBase biome) {
        if (biome == null) {
            return true;
        }
        if (biome == BiomeGenBase.hell || biome == BiomeGenBase.sky) {
            return true;
        }
        if (biome.biomeName != null) {
            String lower = biome.biomeName.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("nether") || lower.contains("hell")
                || lower.contains("sky")
                || lower.contains("end")
                || lower.contains("velmorra")) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAbsoluteWinter(World world) {
        return Config.enabled && Config.absoluteWinter && world.provider.dimensionId == 0 && !world.provider.hasNoSky;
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
            if (world.provider.dimensionId != 0 || world.provider.hasNoSky) {
                return false;
            }
            if (isAbsoluteWinter(world)) {
                return true;
            }
        }
        // IBlockAccess.getBiomeGenForCoords is @SideOnly(CLIENT) and stripped from the dedicated server runtime, so
        // server and World callers must go through World. ChunkCache/WorldSlice fallback only runs on the client.
        BiomeGenBase biome = world != null ? world.getBiomeGenForCoords(x, z) : access.getBiomeGenForCoords(x, z);
        if (biome == null) {
            return false;
        }
        int id = biome.biomeID;
        byte cached = (id >= 0 && id < BIOME_SNOWY_CACHE.length) ? BIOME_SNOWY_CACHE[id] : 0;
        if (cached == 0) {
            cached = classifyBiomeStatic(biome);
            if (id >= 0 && id < BIOME_SNOWY_CACHE.length) {
                BIOME_SNOWY_CACHE[id] = cached;
            }
        }
        if (cached == -1) {
            return false;
        }
        if (cached == 2) {
            return true;
        }
        return biome.getEnableSnow() || biome.getFloatTemperature(x, y, z) <= 0.15F;
    }

    private static byte classifyBiomeStatic(BiomeGenBase biome) {
        if (isExcludedDimensionBiome(biome)) {
            return -1;
        }
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.SNOWY)) {
            return 2;
        }
        // Some modded cold biomes place snow during generation without setting enableSnow or dropping base temperature
        // below 0.15F. Treat explicitly icy/frozen cold biomes as snowy so their snow does not melt.
        if (biome.temperature <= 0.35F && biome.biomeName != null) {
            String name = biome.biomeName.toLowerCase(java.util.Locale.ROOT);
            if (name.contains("ice") || name.contains("frozen")
                || name.contains("snow")
                || name.contains("glacier")
                || name.contains("tundra")
                || name.contains("arctic")
                || name.contains("polar")) {
                return 2;
            }
        }
        return 1;
    }

    /** True when snow is falling at this column right now. Absolute winter only changes rain into snow. */
    public static boolean isSnowingAt(World world, int x, int z) {
        if (!Config.enabled) {
            return false;
        }
        if (isAbsoluteWinter(world)) {
            return world.isRaining();
        }
        if (!world.isRaining() || world.provider.dimensionId != 0) {
            return false;
        }
        int top = snowTop(world, x, z);
        int y = top > 0 ? top : 64;
        return isSnowyBiome(world, x, y, z);
    }

    public static boolean isLeafBlock(IBlockAccess world, int x, int y, int z, Block block) {
        return block != null && (block.getMaterial() == Material.leaves || block.isLeaves(world, x, y, z));
    }

    public static boolean isWoodBlock(IBlockAccess world, int x, int y, int z, Block block) {
        return block != null && (block.getMaterial() == Material.wood || block.isWood(world, x, y, z));
    }

    /**
     * Vanilla snow support plus leaves and top slabs with a full flat top face. Shaped blocks such as stairs are not
     * valid support: their collision box is a full cube, but their top face is not flat.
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
            return false;
        }
        if (block instanceof BlockSlab) {
            // A double slab is a full cube. A single slab is support only when it is the top half, whose flat face is
            // exactly at y + 1. A bottom slab ends at y + 0.5 and cannot carry a layer at the block top.
            if (block.isOpaqueCube()) {
                return true;
            }
            return (world.getBlockMetadata(x, y, z) & 8) != 0;
        }
        if (!block.isOpaqueCube()) {
            return false;
        }
        AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
        return box != null && box.minX <= x + 0.001D
            && box.maxX >= x + 0.999D
            && box.minZ <= z + 0.001D
            && box.maxZ >= z + 0.999D
            && box.maxY >= y + 0.999D
            && box.maxY <= y + 1.001D;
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
        if (!Config.enabled) {
            return;
        }
        int top = snowTop(world, x, z);
        if (top <= 0 || top > 255) {
            return;
        }
        int existingSnowBlocks = countSnowBlocks(world, x, z, top);

        boolean canopy = Config.snowUnderTrees && hasCanopy(world, x, z);
        boolean placedGround = false;
        int leafPlacements = 0;

        for (int y = top; y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            Block below = world.getBlock(x, y - 1, z);
            boolean open = block.getMaterial() == Material.air || block == Blocks.snow_layer;

            // A door half or an anvil is snowloggable even when the position above is not open.
            if (Config.snowLogging && y > 1
                && SnowLogging.isSnowloggable(block)
                && canSupportSnow(world, x, y - 1, z)) {
                if (SnowLogging.snowlog(world, x, y, z, false, !worldgen)) {
                    return;
                }
            }

            // Snowlogging wins over a new layer above the block, otherwise fences, doors and anvils would never get
            // snow inside their own block and a plant would never be found under an existing snow layer.
            if (Config.snowLogging && open
                && y > 1
                && SnowLogging.isSnowloggable(below)
                && canSupportSnow(world, x, y - 2, z)) {
                if (SnowLogging.snowlog(world, x, y - 1, z, false, !worldgen)) {
                    return;
                }
            }

            if (block == Blocks.snow_layer) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    // Remove real layers left by older versions on stairs and other non-flat shapes. Keep the
                    // snowlogged marker (meta 8), which belongs to a plant kept inside a snow layer.
                    if ((world.getBlockMetadata(x, y, z) & 8) == 0) {
                        world.setBlock(x, y, z, Blocks.air, 0, worldgen ? 2 : 3);
                    }
                    continue;
                }
                boolean leaves = isLeafBlock(world, x, y - 1, z, below) || snowRestsOnLeaves(world, x, y, z);
                if (leaves) {
                    if (Config.snowOnLeaves) {
                        raiseSnow(world, x, y, z, worldgen);
                    }
                } else if (!canopy) {
                    raiseSnow(world, x, y, z, worldgen);
                    break;
                } else if (!placedGround && !isWoodBlock(world, x, y - 1, z, below)) {
                    placedGround = true;
                    raiseSnow(world, x, y, z, worldgen);
                    break;
                }
                continue;
            }

            if (block.getMaterial() == Material.air) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    continue;
                }
                boolean leafStack = (below == Blocks.snow_layer || below == Blocks.snow)
                    && snowRestsOnLeaves(world, x, y - 1, z);
                boolean leaves = isLeafBlock(world, x, y - 1, z, below);
                if (leaves || leafStack) {
                    if (Config.snowOnLeaves && leafPlacements < 2
                        && canAddSnowBlock(world, x, y, z, existingSnowBlocks)) {
                        leafPlacements++;
                        placeSnow(world, x, y, z, worldgen);
                    }
                } else if (!canopy) {
                    if (!canAddSnowBlock(world, x, y, z, existingSnowBlocks)) {
                        break;
                    }
                    placeSnow(world, x, y, z, worldgen);
                    break;
                } else if (!placedGround && !isWoodBlock(world, x, y - 1, z, below)) {
                    if (!canAddSnowBlock(world, x, y, z, existingSnowBlocks)) {
                        placedGround = true;
                        break;
                    }
                    placedGround = true;
                    placeSnow(world, x, y, z, worldgen);
                    break;
                }
                continue;
            }

            // Without a canopy there is nothing below the first solid block that could receive snow. Stop there so a
            // frozen ocean or a closed roof does not make the accumulator scan down to bedrock. Snowloggable blocks are
            // skipped so the lower half of a double plant or door is still reached.
            if (!canopy) {
                if (!SnowLogging.isSnowloggable(block)) {
                    break;
                }
            } else {
                Material material = block.getMaterial();
                if (!isLeafBlock(world, x, y, z, block) && !isWoodBlock(world, x, y, z, block)
                    && material != Material.plants
                    && material != Material.vine
                    && !SnowLogging.isSnowloggable(block)) {
                    break;
                }
            }
        }

        if (!worldgen && Config.freezeWater && isAbsoluteWinter(world) && world.rand.nextInt(8) == 0) {
            freezeSurfaceWater(world, x, z);
        }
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
            if (block == Blocks.snow_layer || block == Blocks.snow) {
                y++;
                continue;
            }
            break;
        }
        return y > 255 ? 0 : y;
    }

    /** Number of snow positions in the contiguous stack below the given top air position. */
    private static int countSnowBlocks(World world, int x, int z, int top) {
        int count = 0;
        for (int y = top - 1; y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.snow_layer || block == Blocks.snow) {
                count++;
                continue;
            }
            break;
        }
        return count;
    }

    /** True when the contiguous snow stack starting at the given snow position rests on leaves. */
    private static boolean snowRestsOnLeaves(World world, int x, int snowY, int z) {
        for (int y = snowY - 1; y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.snow_layer || block == Blocks.snow) {
                continue;
            }
            return isLeafBlock(world, x, y, z, block);
        }
        return false;
    }

    /** A new snow block may only start on top of a full stack when the configured height is not reached yet. */
    private static boolean canAddSnowBlock(World world, int x, int y, int z, int existingSnowBlocks) {
        Block below = world.getBlock(x, y - 1, z);
        if (below != Blocks.snow_layer && below != Blocks.snow) {
            return true;
        }
        return existingSnowBlocks < Math.max(1, Config.snowMaxHeight);
    }

    private static void placeSnow(World world, int x, int y, int z, boolean worldgen) {
        if (Config.snowLogging && SnowLogging.isSnowloggable(world.getBlock(x, y - 1, z))) {
            return;
        }
        if (!canPlaceSnowAt(world, x, y, z)) {
            return;
        }
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.snow_layer) {
            raiseSnow(world, x, y, z, worldgen);
        } else {
            world.setBlock(x, y, z, Blocks.snow_layer, 0, worldgen ? 2 : 3);
        }
    }

    private static void raiseSnow(World world, int x, int y, int z, boolean worldgen) {
        int meta = world.getBlockMetadata(x, y, z);
        int layers = meta & 7;
        if (layers < Config.snowMaxLayers - 1) {
            // Preserve the snowlogged marker so a plant kept inside the snow is not lost.
            world.setBlockMetadataWithNotify(x, y, z, (meta & 8) | (layers + 1), worldgen ? 2 : 3);
        }
    }

    /** Slowly removes snow in warm biomes or under bright light. */
    public static void meltColumn(World world, int x, int z) {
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
            if (snowlogged > 0) {
                boolean warm = !isSnowyBiome(world, x, y, z);
                boolean bright = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11;
                if (warm || bright) {
                    SnowLogging.removeLayer(world, x, y, z);
                }
                return;
            }
            if (world.getBlock(x, y, z) != Blocks.snow_layer) {
                continue;
            }
            boolean warm = !isSnowyBiome(world, x, y, z);
            boolean bright = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11;
            if (warm || bright) {
                int meta = world.getBlockMetadata(x, y, z);
                int layers = meta & 7;
                if (layers > 0) {
                    world.setBlockMetadataWithNotify(x, y, z, (meta & 8) | (layers - 1), 3);
                } else {
                    world.setBlockToAir(x, y, z);
                }
            }
            return;
        }
    }

    /** True when a leaf block is covered by snow or sits in a snowy biome. */
    public static boolean shouldTintLeaves(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyLeaves || isBlockTintSuppressed()) {
            return false;
        }
        return isSnowyAt(access, weatherWorld, x, y, z) || columnSnowState(access, x, y, z) == COLUMN_SNOW;
    }

    /** True when a plant carries a snowlog layer, has snow above it or sits in a snowy biome. */
    public static boolean shouldTintPlants(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyPlants || isBlockTintSuppressed()) {
            return false;
        }
        if (isSnowyAt(access, weatherWorld, x, y, z)) {
            return true;
        }
        if (SnowLogging.getLayers(access, x, y, z) > 0) {
            return true;
        }
        Block block = access.getBlock(x, y, z);
        int meta = access.getBlockMetadata(x, y, z);
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (meta & 8) != 0
            && SnowLogging.getLayers(access, x, y - 1, z) > 0) {
            return true;
        }
        return columnSnowState(access, x, y, z) == COLUMN_SNOW;
    }

    private static boolean isSnowyAt(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (weatherWorld != null) {
            if (weatherWorld.provider.dimensionId != 0 || weatherWorld.provider.hasNoSky) {
                return false;
            }
            if (isAbsoluteWinter(weatherWorld)) {
                return true;
            }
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
     * search so indoor foliage stays green.
     */
    private static int columnSnowState(IBlockAccess access, int x, int y, int z) {
        // IBlockAccess.getHeight is @SideOnly(CLIENT); World.getHeight exists on both sides.
        int height = access instanceof World ? ((World) access).getHeight() : access.getHeight();
        int max = Math.min(height, y + 40);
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
        if (!Config.enabled) {
            return;
        }
        if (Config.snowWorldgenTopLayers || (Config.snowWorldgenUnderTrees && hasCanopy(world, x, z))) {
            accumulateColumn(world, x, z, worldgen);
        }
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
        int height = world.getPrecipitationHeight(x, z);
        if (height <= 0 || height > 255) {
            return;
        }
        for (int depth = 0; depth < Math.max(1, Config.freezeWaterDepth); depth++) {
            int y = height - 1 - depth;
            if (y <= 0) {
                return;
            }
            Block block = world.getBlock(x, y, z);
            if (block == Blocks.water || block == Blocks.flowing_water) {
                if (world.getBlockMetadata(x, y, z) != 0) {
                    return;
                }
                world.setBlock(x, y, z, Blocks.ice, 0, 2);
            } else if (block == Blocks.lava || block == Blocks.flowing_lava) {
                if (world.getBlockMetadata(x, y, z) != 0) {
                    return;
                }
                world.setBlock(x, y, z, Blocks.obsidian, 0, 2);
            } else {
                return;
            }
        }
    }

    private static void freezeSurfaceWater(World world, int x, int z) {
        int top = world.getHeightValue(x, z) + 1;
        if (top <= 0 || top > 255) {
            return;
        }
        int floor = Math.max(1, top - 24);
        for (int y = top; y >= floor; y--) {
            Block block = world.getBlock(x, y, z);
            if (block.getMaterial() != Material.water || world.getBlockMetadata(x, y, z) != 0) {
                continue;
            }
            if (world.getBlock(x, y + 1, z)
                .getMaterial() != Material.air) {
                continue;
            }
            for (int depth = 0; depth < Math.max(1, Config.freezeWaterDepth); depth++) {
                int freezeY = y - depth;
                if (freezeY <= 0) {
                    return;
                }
                Block freezeBlock = world.getBlock(x, freezeY, z);
                if (freezeBlock.getMaterial() != Material.water || world.getBlockMetadata(x, freezeY, z) != 0) {
                    return;
                }
                world.setBlock(x, freezeY, z, Blocks.ice, 0, 2);
            }
            return;
        }
    }
}
