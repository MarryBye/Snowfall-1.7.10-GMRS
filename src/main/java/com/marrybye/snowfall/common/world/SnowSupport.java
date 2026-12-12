package com.marrybye.snowfall.common.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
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
import com.marrybye.snowfall.common.block.ModBlocks;

/**
 * Shared snow rules: biome/weather checks, support checks and the column accumulator used by both the tick handler
 * and the world generator.
 */
public final class SnowSupport {

    public static final int LEAF_TINT = 0xEAF4FF;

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

    /** True when snow should fall at this column right now. */
    public static boolean isSnowingAt(World world, int x, int z) {
        if (!Config.enabled) {
            return false;
        }
        if (isAbsoluteWinter(world)) {
            return Config.forceWinterWeather || world.isRaining();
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
        return box != null && box.maxY >= 0.999D && box.maxY <= 1.001D;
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

        boolean hasCanopy = false;
        boolean placedGround = false;
        int leafPlacements = 0;

        for (int y = top; y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            Block below = world.getBlock(x, y - 1, z);

            if (Config.snowLogging && SnowLogging.canSnowlog(block) && canSupportSnow(world, x, y - 1, z)) {
                if (SnowLogging.snowlog(world, x, y, z)) {
                    return;
                }
            }

            if (block == Blocks.snow_layer) {
                if (!canSupportSnow(world, x, y - 1, z)) {
                    continue;
                }
                boolean leaves = below.getMaterial() == Material.leaves;
                if (leaves) {
                    hasCanopy = true;
                    if (Config.snowOnLeaves && leafPlacements < 2) {
                        leafPlacements++;
                        raiseSnow(world, x, y, z);
                    }
                } else if (!hasCanopy) {
                    raiseSnow(world, x, y, z);
                    break;
                } else if (Config.snowUnderTrees && !placedGround && below.getMaterial() != Material.wood) {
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
                    hasCanopy = true;
                    if (Config.snowOnLeaves && leafPlacements < 2) {
                        leafPlacements++;
                        placeSnow(world, x, y, z);
                    }
                } else if (!hasCanopy) {
                    placeSnow(world, x, y, z);
                    break;
                } else if (Config.snowUnderTrees && !placedGround && below.getMaterial() != Material.wood) {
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
        int layers = world.getBlockMetadata(x, y, z) & 7;
        if (layers < Config.snowMaxLayers - 1) {
            world.setBlockMetadataWithNotify(x, y, z, layers + 1, 3);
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
            if (world.getBlock(x, y, z) != Blocks.snow_layer) {
                continue;
            }
            boolean warm = !isSnowyBiome(world, x, z);
            boolean bright = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z) > 11;
            if (warm || bright) {
                int layers = world.getBlockMetadata(x, y, z) & 7;
                if (layers > 0) {
                    world.setBlockMetadataWithNotify(x, y, z, layers - 1, 3);
                } else {
                    world.setBlockToAir(x, y, z);
                }
            }
            return;
        }
    }

    public static boolean shouldTintLeaves(IBlockAccess world, int x, int y, int z) {
        if (!Config.enabled || !Config.snowyLeaves) {
            return false;
        }
        if (world instanceof World && isAbsoluteWinter((World) world)) {
            return true;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (biome.getEnableSnow() || biome.getFloatTemperature(x, y, z) <= 0.15F) {
            return true;
        }
        if (world instanceof World) {
            World realWorld = (World) world;
            return realWorld.isRaining() && realWorld.canBlockSeeTheSky(x, y + 1, z);
        }
        return false;
    }

    public static boolean shouldShowSnowBase(World world, int x, int y, int z) {
        if (!Config.enabled || !Config.snowUnderPlants) {
            return false;
        }
        if (isAbsoluteWinter(world)) {
            return true;
        }
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (biome.getEnableSnow() || biome.getFloatTemperature(x, y, z) <= 0.15F) {
            return true;
        }
        return world.isRaining() && world.canBlockSeeTheSky(x, y + 1, z);
    }

    public static boolean isPlantOrFence(Block block) {
        if (block == ModBlocks.snowyPlant || block == ModBlocks.snowyFence) {
            return false;
        }
        Material material = block.getMaterial();
        if (material == Material.plants || material == Material.vine) {
            return true;
        }
        return block instanceof BlockFence || block instanceof BlockFenceGate;
    }

    public static boolean hasCanopy(World world, int x, int z) {
        int top = world.getHeightValue(x, z) + 1;
        if (top <= 0) {
            return false;
        }
        int floor = Math.max(1, top - 40);
        for (int y = top; y >= floor; y--) {
            if (world.getBlock(x, y, z)
                .getMaterial() == Material.leaves) {
                return true;
            }
        }
        return false;
    }

    public static void placeTopSnow(World world, int x, int z) {
        int top = world.getHeightValue(x, z) + 1;
        if (top > 0 && top < 256) {
            placeSnow(world, x, top, z);
        }
    }

    /** Covers one column with a top layer and, when there is a canopy, with ground snow below it. */
    public static void coverColumn(World world, int x, int z) {
        if (!Config.enabled) {
            return;
        }
        if (Config.snowLogging) {
            int top = world.getHeightValue(x, z) + 1;
            if (top > 0) {
                int floor = Math.max(1, top - 2);
                for (int y = top; y >= floor; y--) {
                    Block block = world.getBlock(x, y, z);
                    if (SnowLogging.canSnowlog(block) && canSupportSnow(world, x, y - 1, z)) {
                        if (SnowLogging.snowlog(world, x, y, z)) {
                            return;
                        }
                    }
                }
            }
        }
        if (Config.snowUnderTrees && hasCanopy(world, x, z)) {
            accumulateColumn(world, x, z);
        } else if (Config.snowWorldgenTopLayers) {
            placeTopSnow(world, x, z);
        }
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
