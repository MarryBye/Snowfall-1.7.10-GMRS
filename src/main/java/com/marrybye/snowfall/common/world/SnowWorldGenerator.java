package com.marrybye.snowfall.common.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.NoiseGeneratorPerlin;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.block.ModBlocks;

import cpw.mods.fml.common.IWorldGenerator;

/**
 * Applies absolute winter while a chunk is generated: freezes surface water, quenches surface lava, adds the top snow
 * layer and the snow under tree canopies. Normal worlds only get the under-tree snow in snowy biomes and the powder
 * snow patches. The powder snow thresholds mirror the 26.4 powder_snow_surface and powder_snow_under_surface rules.
 */
public class SnowWorldGenerator implements IWorldGenerator {

    private static final double POWDER_SURFACE_MIN = 0.35D;
    private static final double POWDER_SURFACE_MAX = 0.60D;
    private static final double POWDER_UNDER_SURFACE_MIN = 0.45D;
    private static final double POWDER_UNDER_SURFACE_MAX = 0.58D;

    private long noiseSeed;
    private NoiseGeneratorPerlin powderNoise;

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider chunkGenerator,
        IChunkProvider chunkProvider) {
        if (!Config.enabled || world.provider.dimensionId != 0) {
            return;
        }

        // Cover the standard 1.7.10 +8/+8 population window so trees, plants, and lakes placed by vanilla or modded
        // chunk decorators are already present and all writes stay strictly inside the guaranteed-loaded 2x2 chunks.
        int baseX = (chunkX << 4) + 8;
        int baseZ = (chunkZ << 4) + 8;
        boolean winter = SnowSupport.isAbsoluteWinter(world);

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int worldX = baseX + x;
                int worldZ = baseZ + z;
                int surfaceY = world.getPrecipitationHeight(worldX, worldZ);
                boolean snowy = SnowSupport.isSnowyBiome(world, worldX, surfaceY > 0 ? surfaceY : 64, worldZ);

                if (winter && Config.freezeWater) {
                    SnowSupport.freezeColumn(world, worldX, worldZ);
                }

                if (winter && (Config.snowWorldgenTopLayers || Config.snowWorldgenUnderTrees)) {
                    SnowSupport.coverColumn(world, worldX, worldZ, true);
                } else if (snowy && Config.snowWorldgenUnderTrees && SnowSupport.hasCanopy(world, worldX, worldZ)) {
                    SnowSupport.accumulateColumn(world, worldX, worldZ, true);
                }

                if (snowy && Config.powderSnowWorldgen) {
                    placePowderSnow(world, worldX, worldZ);
                }
            }
        }

        if (winter) {
            SnowChunkData.get(world)
                .markCovered(chunkX, chunkZ);
        }
    }

    private void placePowderSnow(World world, int x, int z) {
        NoiseGeneratorPerlin noise = noise(world);
        double value = noise.func_151601_a(x / 64.0D, z / 64.0D) * 0.94D;

        if (value < POWDER_SURFACE_MIN || value > POWDER_SURFACE_MAX) {
            return;
        }

        int surface = world.getTopSolidOrLiquidBlock(x, z) - 1;
        if (surface < 1 || surface >= 255) {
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

        world.setBlock(x, surface, z, ModBlocks.powderSnow, 0, 2);
        if (above == Blocks.snow_layer) {
            world.setBlockToAir(x, surface + 1, z);
        }

        if (value >= POWDER_UNDER_SURFACE_MIN && value <= POWDER_UNDER_SURFACE_MAX) {
            Block under = world.getBlock(x, surface - 1, z);
            if (isGround(under)) {
                world.setBlock(x, surface - 1, z, ModBlocks.powderSnow, 0, 2);
            }
        }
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
