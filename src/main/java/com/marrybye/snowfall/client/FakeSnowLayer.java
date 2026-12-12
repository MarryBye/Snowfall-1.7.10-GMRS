package com.marrybye.snowfall.client;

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
        // Always add the top and sides. Vanilla culls a side when the neighbouring block reports itself as opaque,
        // which
        // left a see-through hole when a real snow layer or snow block was placed beside the covered block.
        return true;
    }
}
