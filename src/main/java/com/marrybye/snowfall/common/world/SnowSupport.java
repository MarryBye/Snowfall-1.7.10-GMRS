package com.marrybye.snowfall.common.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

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

    private SnowSupport() {}

    public static boolean isAbsoluteWinter(World world) {
        return Config.enabled && Config.absoluteWinter && world.provider.dimensionId == 0 && !world.provider.hasNoSky;
    }

    public static boolean isSnowyBiome(IBlockAccess world, int x, int z) {
        if (!Config.enabled) {
            return false;
        }
        if (world instanceof World && isAbsoluteWinter((World) world)) {
            return true;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        return biome.getEnableSnow() || biome.getFloatTemperature(x, 64, z) <= 0.15F;
    }

    /**
     * True when snow should fall at this column right now. Absolute winter counts as snowfall even while the weather
     * is clear so that accumulation, leaf tint and plant tint stay consistent with the winter state.
     */
    public static boolean isSnowingAt(World world, int x, int z) {
        if (!Config.enabled) {
            return false;
        }
        if (isAbsoluteWinter(world)) {
            return true;
        }
        return world.isRaining() && world.provider.dimensionId == 0 && isSnowyBiome(world, x, z);
    }

    /** Vanilla snow support plus leaves, slabs and stairs with a full top face. */
    public static boolean canSupportSnow(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.ice || block == Blocks.packed_ice) {
            return false;
        }
        if (block.getMaterial() == Material.leaves) {
            return true;
        }
        if (block == Blocks.snow_layer) {
            return (world.getBlockMetadata(x, y, z) & 7) == 7;
        }
        AxisAlignedBB box = block.getCollisionBoundingBoxFromPool(world, x, y, z);
        return box != null && box.maxY >= y + 0.999D && box.maxY <= y + 1.001D;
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
        if (!Config.enabled) {
            return;
        }
        int top = world.getHeightValue(x, z) + 1;
        if (top <= 0 || top > 255) {
            return;
        }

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
                if (SnowLogging.snowlog(world, x, y, z)) {
                    return;
                }
            }

            // Snowlogging wins over a new layer above the block, otherwise fences, doors and anvils would never get
            // snow inside their own block and a plant would never be found under an existing snow layer.
            if (Config.snowLogging && open
                && y > 1
                && SnowLogging.isSnowloggable(below)
                && canSupportSnow(world, x, y - 2, z)) {
                if (SnowLogging.snowlog(world, x, y - 1, z)) {
                    return;
                }
            }

            if (block == Blocks.snow_layer) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    continue;
                }
                boolean leaves = below.getMaterial() == Material.leaves;
                if (leaves) {
                    if (Config.snowOnLeaves && leafPlacements < 2) {
                        leafPlacements++;
                        raiseSnow(world, x, y, z);
                    }
                } else if (!canopy) {
                    raiseSnow(world, x, y, z);
                    break;
                } else if (!placedGround && below.getMaterial() != Material.wood) {
                    placedGround = true;
                    raiseSnow(world, x, y, z);
                    break;
                }
                continue;
            }

            if (block.getMaterial() == Material.air) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    continue;
                }
                boolean leaves = below.getMaterial() == Material.leaves;
                if (leaves) {
                    if (Config.snowOnLeaves && leafPlacements < 2) {
                        leafPlacements++;
                        placeSnow(world, x, y, z);
                    }
                } else if (!canopy) {
                    placeSnow(world, x, y, z);
                    break;
                } else if (!placedGround && below.getMaterial() != Material.wood) {
                    placedGround = true;
                    placeSnow(world, x, y, z);
                    break;
                }
            }
        }

        if (Config.freezeWater && isAbsoluteWinter(world) && world.rand.nextInt(8) == 0) {
            freezeSurfaceWater(world, x, z);
        }
    }

    private static void placeSnow(World world, int x, int y, int z) {
        if (Config.snowLogging && SnowLogging.isSnowloggable(world.getBlock(x, y - 1, z))) {
            return;
        }
        if (!canPlaceSnowAt(world, x, y, z)) {
            return;
        }
        Block block = world.getBlock(x, y, z);
        if (block == Blocks.snow_layer) {
            raiseSnow(world, x, y, z);
        } else {
            world.setBlock(x, y, z, Blocks.snow_layer, 0, 3);
        }
    }

    private static void raiseSnow(World world, int x, int y, int z) {
        int meta = world.getBlockMetadata(x, y, z);
        int layers = meta & 7;
        if (layers < Config.snowMaxLayers - 1) {
            // Preserve the snowlogged marker so a plant kept inside the snow is not lost.
            world.setBlockMetadataWithNotify(x, y, z, (meta & 8) | (layers + 1), 3);
        }
    }

    /** Slowly removes snow in warm biomes or under bright light. */
    public static void meltColumn(World world, int x, int z) {
        if (!Config.enabled || !Config.snowMelting) {
            return;
        }
        int top = world.getHeightValue(x, z) + 1;
        if (top <= 0 || top > 255) {
            return;
        }
        int floor = Math.max(1, top - 40);
        for (int y = top; y >= floor; y--) {
            int snowlogged = SnowLogging.getLayers(world, x, y, z);
            if (snowlogged > 0) {
                boolean warm = !isSnowyBiome(world, x, z);
                boolean bright = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11;
                if (warm || bright) {
                    SnowLogging.removeLayer(world, x, y, z);
                }
                return;
            }
            if (world.getBlock(x, y, z) != Blocks.snow_layer) {
                continue;
            }
            boolean warm = !isSnowyBiome(world, x, z);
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

    /** True when a leaf block is covered by snow or snow is falling on an exposed canopy. */
    public static boolean shouldTintLeaves(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyLeaves) {
            return false;
        }
        int state = columnSnowState(access, x, y, z);
        if (state == COLUMN_SNOW) {
            return true;
        }
        return state == COLUMN_OPEN && weatherWorld != null && isSnowingAt(weatherWorld, x, z);
    }

    /** True when a plant carries a snowlog layer or is exposed to snowfall. */
    public static boolean shouldTintPlants(IBlockAccess access, World weatherWorld, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyPlants) {
            return false;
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
        int state = columnSnowState(access, x, y, z);
        if (state == COLUMN_SNOW) {
            return true;
        }
        return state == COLUMN_OPEN && weatherWorld != null && isSnowingAt(weatherWorld, x, z);
    }

    /**
     * Looks upward through air, leaves and plants. Snow directly above means a snowy canopy; a hard block stops the
     * search so indoor foliage stays green.
     */
    private static int columnSnowState(IBlockAccess access, int x, int y, int z) {
        int max = Math.min(access.getHeight(), y + 40);
        for (int yy = y + 1; yy < max; yy++) {
            Block block = access.getBlock(x, yy, z);
            if (block == Blocks.snow || block == Blocks.snow_layer) {
                return COLUMN_SNOW;
            }
            Material material = block.getMaterial();
            if (material == Material.air || material == Material.leaves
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
                int top = world.getHeightValue(columnX, columnZ) + 1;
                if (top <= 0 || top > 255) {
                    continue;
                }
                for (int y = top; y >= floor; y--) {
                    if (world.getBlock(columnX, y, columnZ)
                        .getMaterial() == Material.leaves) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Covers one column with a top layer and, when there is a canopy, with ground snow below it. */
    public static void coverColumn(World world, int x, int z) {
        if (!Config.enabled) {
            return;
        }
        if (Config.snowWorldgenTopLayers || (Config.snowWorldgenUnderTrees && hasCanopy(world, x, z))) {
            accumulateColumn(world, x, z);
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

    /** One-time sweep around players so an existing world becomes snowy when absolute winter is enabled. */
    public static void coverLoadedChunks(World world, int radius) {
        if (!Config.enabled || !Config.absoluteWinter) {
            return;
        }
        for (EntityPlayer player : world.playerEntities) {
            int centerX = ((int) Math.floor(player.posX)) >> 4;
            int centerZ = ((int) Math.floor(player.posZ)) >> 4;
            for (int chunkX = centerX - radius; chunkX <= centerX + radius; chunkX++) {
                for (int chunkZ = centerZ - radius; chunkZ <= centerZ + radius; chunkZ++) {
                    if (!world.getChunkProvider()
                        .chunkExists(chunkX, chunkZ)) {
                        continue;
                    }
                    Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
                    if (chunk == null || !chunk.isTerrainPopulated) {
                        continue;
                    }
                    int baseX = chunkX << 4;
                    int baseZ = chunkZ << 4;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            coverColumn(world, baseX + x, baseZ + z);
                        }
                    }
                }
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
                .getMaterial() != Material.water) {
                world.setBlock(x, y, z, Blocks.ice, 0, 2);
                return;
            }
        }
    }
}
