package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Draws fake snow layers through the vanilla {@link RenderBlocks} snow layer renderer. When this runs inside the chunk
 * renderer it is encoded by Angelica/Celeritas together with the terrain, so ambient occlusion, face shading and the
 * lightmap match a real snow layer exactly.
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
        render(OVERLAY_RENDERERS.get(), world, x, y, z, layers, 0.0D);
    }

    /** Overlay path with a vertical base offset, used for the snow cap on chests and anvils. */
    public static void render(IBlockAccess world, int x, int y, int z, int layers, double baseOffset) {
        render(OVERLAY_RENDERERS.get(), world, x, y, z, layers, baseOffset);
    }

    /**
     * Chunk-mesh path: reuses the renderer that is already rendering the covered block, so Angelica applies the same
     * Celeritas smooth lighting that the terrain receives. A drawing batch must already be started.
     */
    public static void render(RenderBlocks renderer, IBlockAccess world, int x, int y, int z, int layers) {
        render(renderer, world, x, y, z, layers, 0.0D);
    }

    public static void render(RenderBlocks renderer, IBlockAccess world, int x, int y, int z, int layers,
        double baseOffset) {
        int clamped = Math.max(1, Math.min(8, layers));
        FakeSnowAccess access = ACCESSES.get();
        access.setTarget(world, x, y, z, clamped - 1, FAKE);

        IBlockAccess previousAccess = renderer.blockAccess;
        renderer.blockAccess = access;
        double height = Math.min(1.0D, clamped * LAYER_HEIGHT);
        if (baseOffset > 0.0D) {
            // A snow cap on a chest or anvil is always one thin layer, regardless of the stored layer count.
            height = Math.min(height, LAYER_HEIGHT);
        }
        if (height <= 0.0D) {
            renderer.blockAccess = previousAccess;
            return;
        }
        renderer.overrideBlockBounds(INSET, baseOffset, INSET, 1.0D - INSET, baseOffset + height, 1.0D - INSET);
        renderer.renderStandardBlock(FAKE, x, y, z);
        renderer.unlockBlockBounds();
        renderer.blockAccess = previousAccess;
    }

    /**
     * Presents one position as a real snow layer with the requested metadata while every other position is read from
     * the world. All snowloggable blocks are non-opaque, so the light sampled at the block position matches a real snow
     * layer placed in the same spot.
     */
    private static final class FakeSnowAccess implements IBlockAccess {

        private IBlockAccess world;
        private int targetX;
        private int targetY;
        private int targetZ;
        private int targetMeta;
        private Block targetBlock;

        private void setTarget(IBlockAccess world, int x, int y, int z, int meta, Block targetBlock) {
            this.world = world;
            this.targetX = x;
            this.targetY = y;
            this.targetZ = z;
            this.targetMeta = meta;
            this.targetBlock = targetBlock;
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
