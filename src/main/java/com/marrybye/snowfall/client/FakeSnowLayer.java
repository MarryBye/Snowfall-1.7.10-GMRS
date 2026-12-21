package com.marrybye.snowfall.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSnow;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;

/**
 * Client-only helper block used to render the fake snow layer. Rendering it through {@link BlockSnow} gives the exact
 * vanilla shape, face culling and ambient occlusion, but using a separate instance keeps the real
 * {@link Blocks#snow_layer} bounds untouched, which matters when Angelica builds chunks on worker threads.
 */
public final class FakeSnowLayer extends BlockSnow {

    public FakeSnowLayer() {
        super();
        // Match the real snow layer, which gets this flag from the vanilla block registry loop because its light
        // opacity is zero. Renderers that inspect the block directly must see the same lighting rules.
        this.useNeighborBrightness = true;
    }

    @Override
    public IIcon getIcon(int side, int meta) {
        return Blocks.snow_layer.getIcon(side, meta & 7);
    }

    @Override
    public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        if (side == 0) {
            // The bottom face is always buried in the supporting block.
            return false;
        }
        double targetTop = -1.0D;
        if (world instanceof SnowRenderUtil.FakeSnowAccess) {
            targetTop = ((SnowRenderUtil.FakeSnowAccess) world).snowfallTargetTop();
        }
        if (side == 1) {
            if (targetTop >= 1.0D - 0.0001D) {
                Block above = world.getBlock(x, y, z);
                if (above != null && above.isOpaqueCube()) {
                    return false;
                }
            }
            return true;
        }
        Block neighbor = world.getBlock(x, y, z);
        if (neighbor == null) {
            return true;
        }
        if (neighbor.isOpaqueCube() || neighbor == Blocks.snow) {
            return false;
        }
        if (neighbor == Blocks.snow_layer) {
            int neighborLayers = (world.getBlockMetadata(x, y, z) & 7) + 1;
            double neighborTop = Math.min(1.0D, neighborLayers * 0.125D);
            if (targetTop < 0.0D || neighborTop >= targetTop - 0.0001D) {
                return false;
            }
        }
        int neighborSnow = SnowLoggingAccess.layers(world, x, y, z);
        if (neighborSnow > 0) {
            double neighborTop = SnowRenderUtil.snowTopHeight(neighbor, world.getBlockMetadata(x, y, z), neighborSnow);
            if (targetTop < 0.0D || neighborTop >= targetTop - 0.0001D) {
                return false;
            }
        }
        return true;
    }

    /** Small indirection so this client-only class does not need to duplicate the map lookup. */
    private static final class SnowLoggingAccess {

        private static int layers(IBlockAccess world, int x, int y, int z) {
            return com.marrybye.snowfall.common.world.SnowLogging.getLayers(world, x, y, z);
        }
    }
}
