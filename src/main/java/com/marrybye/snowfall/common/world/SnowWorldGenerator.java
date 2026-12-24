package com.marrybye.snowfall.common.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraftforge.common.BiomeDictionary;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.block.ModBlocks;

import cpw.mods.fml.common.IWorldGenerator;

/**
 * Applies absolute winter while a chunk is generated: freezes surface water, quenches surface lava, adds the top snow
 * layer and the snow under tree canopies. In snowy biomes normal worlds get the under-tree snow, snow on the plants in
 * the open. Snowy mountain slopes get the powder snow patches. The powder snow thresholds mirror the 26.4
 * powder_snow_surface and
 * powder_snow_under_surface rules.
 */
public class SnowWorldGenerator implements IWorldGenerator {

    private static final double POWDER_SURFACE_MIN = 0.35D;
    private static final double POWDER_SURFACE_MAX = 0.60D;
    private static final double POWDER_UNDER_SURFACE_MIN = 0.45D;
    private static final double POWDER_UNDER_SURFACE_MAX = 0.58D;
    /** Height above the sea from which any open snowy land counts as a mountain slope. */
    private static final int SLOPE_HEIGHT = 32;

    private long noiseSeed;
    private NoiseGeneratorPerlin powderNoise;

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider chunkGenerator,
        IChunkProvider chunkProvider) {
        if (!Config.enabled || SnowSupport.isExcludedDimension(world)) {
            return;
        }

        // Cover the standard 1.7.10 +8/+8 population window so trees, plants, and lakes placed by vanilla or modded
        // chunk decorators are already present and all writes stay strictly inside the guaranteed-loaded 2x2 chunks.
        int baseX = (chunkX << 4) + 8;
        int baseZ = (chunkZ << 4) + 8;
        boolean winter = SnowSupport.isAbsoluteWinter(world);
        boolean underTreeCanopy = Config.snowUnderTrees && Config.snowWorldgenUnderTrees;

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = baseX + x;
                int worldZ = baseZ + z;
                int surfaceY = world.getPrecipitationHeight(worldX, worldZ);
                boolean snowy = SnowSupport.isSnowyBiome(world, worldX, surfaceY > 0 ? surfaceY : 64, worldZ);

                if (winter && snowy && (Config.freezeWater || Config.quenchSurfaceLava)) {
                    SnowSupport.freezeColumn(world, worldX, worldZ);
                }

                boolean needsCanopy = underTreeCanopy && snowy;
                Boolean canopy = needsCanopy ? Boolean.valueOf(SnowSupport.hasCanopy(world, worldX, worldZ))
                    : Boolean.FALSE;
                if (winter && snowy) {
                    if (Config.snowWorldgenTopLayers || Config.snowWorldgenUnderTrees && canopy.booleanValue()) {
                        SnowSupport.coverColumn(world, worldX, worldZ, true, canopy);
                    }
                } else if (snowy && Config.snowWorldgenUnderTrees && canopy.booleanValue()) {
                    SnowSupport.accumulateColumn(world, worldX, worldZ, true, canopy);
                } else if (snowy) {
                    SnowSupport.coverOpenPlant(world, worldX, worldZ);
                }

                if (snowy && Config.powderSnowWorldgen) {
                    placePowderSnow(world, worldX, worldZ);
                }
            }
        }

        if (winter) {
            patchNeighbourWindows(world, chunkX, chunkZ);
            // Three quarters of this chunk belong to the windows of its western and northern neighbours. Leave the mark
            // to the retrofit when one of them was generated before the winter, or a strip would stay bare forever.
            if (!generatedBeforeWinter(world, chunkX - 1, chunkZ) && !generatedBeforeWinter(world, chunkX, chunkZ - 1)
                && !generatedBeforeWinter(world, chunkX - 1, chunkZ - 1)) {
                SnowChunkStorage.setWinterCovered(world, chunkX, chunkZ, true);
            }
            if (Config.debugLogging) {
                int snowlogged = 0;
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        SnowChunkStorage.ChunkSnow snow = SnowChunkStorage
                            .getChunk(world.provider.dimensionId, chunkX + dx, chunkZ + dz);
                        if (snow != null) {
                            snowlogged += snow.size();
                        }
                    }
                }
                Snowfall.debug(
                    "Applied absolute winter while generating chunk " + chunkX
                        + ", "
                        + chunkZ
                        + " (snowlogged map layers in window chunks: "
                        + snowlogged
                        + ").");
            }
        }
    }

    /**
     * Lakes and tree crowns of this chunk may reach into windows that were covered earlier and leave open water or bare
     * leaves there. Only such bare columns are covered again, and only inside the loaded 2x2 chunks.
     */
    private static void patchNeighbourWindows(World world, int chunkX, int chunkZ) {
        for (int offsetX = 0; offsetX < 32; offsetX++) {
            for (int offsetZ = 0; offsetZ < 32; offsetZ++) {
                int ownerX = offsetX - 8 >> 4;
                int ownerZ = offsetZ - 8 >> 4;
                if (ownerX == 0 && ownerZ == 0
                    || !SnowChunkStorage.isWinterCovered(world, chunkX + ownerX, chunkZ + ownerZ)) {
                    continue;
                }
                int x = (chunkX << 4) + offsetX;
                int z = (chunkZ << 4) + offsetZ;
                int y = world.getPrecipitationHeight(x, z);
                if (y <= 1 || y > 255
                    || isWintry(world, x, y, z)
                    || isWintry(world, x, y - 1, z)
                    || !SnowSupport.isSnowyBiome(world, x, y, z)) {
                    continue;
                }
                SnowSupport.freezeColumn(world, x, z);
                SnowSupport.coverColumn(world, x, z, true);
            }
        }
    }

    private static boolean isWintry(World world, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        return block == Blocks.snow_layer || block == Blocks.ice
            || block == ModBlocks.powderSnow
            || SnowLogging.getLayers(world, x, y, z) > 0;
    }

    private static boolean generatedBeforeWinter(World world, int chunkX, int chunkZ) {
        return world.getChunkProvider()
            .chunkExists(chunkX, chunkZ) && world.getChunkFromChunkCoords(chunkX, chunkZ).isTerrainPopulated
            && !SnowChunkStorage.isWinterCovered(world, chunkX, chunkZ);
    }

    private void placePowderSnow(World world, int x, int z) {
        NoiseGeneratorPerlin noise = noise(world);
        double value = noise.func_151601_a(x / 64.0D, z / 64.0D) * 0.94D;

        if (value < POWDER_SURFACE_MIN || value > POWDER_SURFACE_MAX) {
            return;
        }

        int surface = world.getTopSolidOrLiquidBlock(x, z) - 1;
        if (surface < 2 || surface >= 255) {
            return;
        }

        Block surfaceBlock = world.getBlock(x, surface, z);
        if (!isGround(surfaceBlock)) {
            return;
        }
        Block above = world.getBlock(x, surface + 1, z);
        if (above.getMaterial() != Material.air && above != Blocks.snow_layer) {
            return;
        }

        if (!world.getBlock(x, surface - 1, z)
            .isOpaqueCube() || !isMountainSlope(world, x, surface, z) || SnowSupport.hasCanopy(world, x, z)) {
            return;
        }

        world.setBlock(x, surface, z, ModBlocks.powderSnow, 0, 2);
        if (above == Blocks.snow_layer) {
            world.setBlock(x, surface + 1, z, Blocks.air, 0, 2);
        }

        if (value >= POWDER_UNDER_SURFACE_MIN && value <= POWDER_UNDER_SURFACE_MAX) {
            if (isGround(world.getBlock(x, surface - 1, z)) && world.getBlock(x, surface - 2, z)
                .isOpaqueCube()) {
                world.setBlock(x, surface - 1, z, ModBlocks.powderSnow, 0, 2);
            }
        }
    }

    /** Modern Minecraft keeps powder snow to mountain slopes, so plains and forests stay walkable. */
    private static boolean isMountainSlope(World world, int x, int surface, int z) {
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.FOREST)) {
            return false;
        }
        return BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.MOUNTAIN)
            || surface >= world.provider.getAverageGroundLevel() + SLOPE_HEIGHT;
    }

    private boolean isGround(Block block) {
        return block == Blocks.grass || block == Blocks.dirt
            || block == Blocks.stone
            || block == Blocks.snow
            || block == Blocks.snow_layer;
    }

    private NoiseGeneratorPerlin noise(World world) {
        long seed = world.getSeed();
        if (powderNoise == null || noiseSeed != seed) {
            noiseSeed = seed;
            powderNoise = new NoiseGeneratorPerlin(new Random(seed ^ 0x5DEECE66DL), 4);
        }
        return powderNoise;
    }
}
