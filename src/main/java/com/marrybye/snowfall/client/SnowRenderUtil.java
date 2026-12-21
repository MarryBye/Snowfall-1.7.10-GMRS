package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;

import com.marrybye.snowfall.common.world.SnowLogging;

/**
 * Draws fake snow layers through the vanilla {@link RenderBlocks} snow layer renderer. When this runs inside the chunk
 * renderer it is encoded by Angelica/Celeritas together with the terrain, so face shading and the lightmap match a
 * real snow layer. Ambient occlusion is intentionally skipped because the original plant or fence occupies the same
 * cell and nearby solid blocks would paint dark corners onto the flat snow surface. Bottom slabs and straight stairs
 * get the layer on their lower step surface from y + 0.5 to y + min(1.0, 0.5 + layers * 0.125).
 */
public final class SnowRenderUtil {

    private static final double INSET = 0.0D;
    private static final double LAYER_HEIGHT = 0.125D;

    // Read-only helper block; renderStandardBlock only reads its icon and side visibility.
    private static final FakeSnowLayer FAKE = new FakeSnowLayer();

    // The per-frame overlay is not inside the chunk renderer, so it needs its own renderer state per thread.
    private static final ThreadLocal<RenderBlocks> OVERLAY_RENDERERS = new ThreadLocal<RenderBlocks>() {

        @Override
        protected RenderBlocks initialValue() {
            return new RenderBlocks();
        }
    };
    private static final ThreadLocal<FakeSnowAccess> ACCESSES = new ThreadLocal<FakeSnowAccess>() {

        @Override
        protected FakeSnowAccess initialValue() {
            return new FakeSnowAccess();
        }
    };

    private SnowRenderUtil() {}

    /** Overlay path: uses a private renderer. */
    public static void render(IBlockAccess world, int x, int y, int z, int layers) {
        render(OVERLAY_RENDERERS.get(), world, x, y, z, layers);
    }

    /**
     * Chunk-mesh path: reuses the renderer that is already rendering the covered block, so Angelica applies the same
     * Celeritas smooth lighting that the terrain receives. A drawing batch must already be started.
     */
    public static void render(RenderBlocks renderer, IBlockAccess world, int x, int y, int z, int layers) {
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        int clamped = Math.max(1, Math.min(8, layers));
        int max = SnowLogging.maxLayersForBlock(block, metadata);
        if (max > 0) {
            clamped = Math.min(clamped, max);
        }
        boolean halfBase = usesHalfBase(block, metadata);
        double minY = halfBase ? 0.5D : 0.0D;
        double top = snowTopHeight(block, metadata, clamped);

        FakeSnowAccess access = ACCESSES.get();
        access.setTarget(world, x, y, z, clamped - 1, FAKE, top);

        IBlockAccess previousAccess = renderer.blockAccess;
        boolean previousAllFaces = renderer.renderAllFaces;
        boolean previousEnableAO = renderer.enableAO;
        renderer.blockAccess = access;
        renderer.renderAllFaces = false;
        renderer.overrideBlockBounds(INSET, minY, INSET, 1.0D - INSET, top, 1.0D - INSET);
        // Do not run ambient occlusion on the fake layer. The original plant or fence occupies the same cell and
        // neighbouring solid blocks produce dark corner gradients on the snow that do not exist on the flat snow
        // surface around it. Color-multiplier rendering keeps the world lightmap and directional face shading.
        renderer.renderStandardBlockWithColorMultiplier(FAKE, x, y, z, 1.0F, 1.0F, 1.0F);
        renderer.unlockBlockBounds();
        renderer.enableAO = previousEnableAO;
        renderer.renderAllFaces = previousAllFaces;
        renderer.blockAccess = previousAccess;
    }

    /** True when the covered block has its snow surface on top of a lower half-step at y + 0.5. */
    static boolean usesHalfBase(Block block, int metadata) {
        if (block == null) {
            return false;
        }
        if (block instanceof BlockSlab && !block.isOpaqueCube() && (metadata & 8) == 0) {
            return true;
        }
        return block instanceof BlockStairs && (metadata & 4) == 0;
    }

    /** Relative top height of a snow layer drawn over the given block. */
    static double snowTopHeight(Block block, int metadata, int layers) {
        int clamped = Math.max(1, Math.min(8, layers));
        if (usesHalfBase(block, metadata)) {
            return Math.min(1.0D, 0.5D + clamped * LAYER_HEIGHT);
        }
        return Math.min(1.0D, clamped * LAYER_HEIGHT);
    }

    /**
     * Presents one position as a real snow layer with the requested metadata while every other position is read from
     * the world. All snowloggable blocks are non-opaque, so the light sampled at the block position matches a real snow
     * layer placed in the same spot.
     */
    static final class FakeSnowAccess implements IBlockAccess {

        private IBlockAccess world;
        private int targetX;
        private int targetY;
        private int targetZ;
        private int targetMeta;
        private Block targetBlock;
        private double targetTop;

        private void setTarget(IBlockAccess world, int x, int y, int z, int meta, Block targetBlock, double top) {
            this.world = world;
            this.targetX = x;
            this.targetY = y;
            this.targetZ = z;
            this.targetMeta = meta;
            this.targetBlock = targetBlock;
            this.targetTop = top;
        }

        double snowfallTargetTop() {
            return targetTop;
        }

        private boolean isTarget(int x, int y, int z) {
            return x == targetX && y == targetY && z == targetZ;
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            if (isTarget(x, y, z)) {
                return targetBlock;
            }
            return world.getBlock(x, y, z);
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            if (isTarget(x, y, z)) {
                return null;
            }
            return world.getTileEntity(x, y, z);
        }

        @Override
        public int getLightBrightnessForSkyBlocks(int x, int y, int z, int blockLight) {
            return world.getLightBrightnessForSkyBlocks(x, y, z, blockLight);
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            if (isTarget(x, y, z)) {
                return targetMeta;
            }
            return world.getBlockMetadata(x, y, z);
        }

        @Override
        public int isBlockProvidingPowerTo(int x, int y, int z, int direction) {
            return world.isBlockProvidingPowerTo(x, y, z, direction);
        }

        @Override
        public boolean isAirBlock(int x, int y, int z) {
            if (isTarget(x, y, z)) {
                return false;
            }
            return world.isAirBlock(x, y, z);
        }

        @Override
        public BiomeGenBase getBiomeGenForCoords(int x, int z) {
            return world.getBiomeGenForCoords(x, z);
        }

        @Override
        public int getHeight() {
            return world.getHeight();
        }

        @Override
        public boolean extendedLevelsInChunkCache() {
            return world.extendedLevelsInChunkCache();
        }

        @Override
        public boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean _default) {
            if (isTarget(x, y, z)) {
                return false;
            }
            return world.isSideSolid(x, y, z, side, _default);
        }
    }
}
