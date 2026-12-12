package com.marrybye.snowfall.common.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockStem;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.tile.TileEntitySnowCover;

/**
 * Snow that shares a block with a plant, fence, door or anvil. The original block is never replaced: its snow depth
 * lives in a {@link TileEntitySnowCover}, so doors still open, anvils still repair and fences still connect. Digging
 * the snow with a shovel removes layers and drops snowballs.
 */
public final class SnowLogging {

    private SnowLogging() {}

    /** Blocks that can hold snow in the same position. Tile-entity blocks are excluded on purpose. */
    public static boolean isSnowloggable(Block block) {
        if (block instanceof ITileEntityProvider) {
            return false;
        }
        if (block instanceof BlockCrops || block instanceof BlockStem || block instanceof BlockNetherWart) {
            return false;
        }
        return block instanceof BlockBush || block instanceof BlockFence
            || block instanceof BlockFenceGate
            || block instanceof BlockDoor
            || block instanceof BlockAnvil;
    }

    /** Adds one snow layer to the block at this position. Returns false when it is already full. */
    public static boolean snowlog(World world, int x, int y, int z) {
        if (!Config.enabled || !Config.snowLogging || world.isRemote) {
            return false;
        }
        Block block = world.getBlock(x, y, z);
        if (!isSnowloggable(block) || !SnowSupport.canSupportSnow(world, x, y - 1, z)) {
            return false;
        }
        TileEntitySnowCover cover = getOrCreate(world, x, y, z);
        if (cover == null || cover.getLayers() >= Config.snowMaxLayers) {
            return false;
        }
        cover.addLayer();
        absorbSnowAbove(world, x, y, z, cover);
        sync(world, x, y, z);
        return true;
    }

    /**
     * Snow that already sits above a plant is folded into the block instead of floating over it. This also cleans up
     * worlds where snow layers accumulated before the plant was snowlogged.
     */
    private static void absorbSnowAbove(World world, int x, int y, int z, TileEntitySnowCover cover) {
        for (int above = y + 1; above < 256 && cover.getLayers() < Config.snowMaxLayers; above++) {
            if (world.getBlock(x, above, z) != Blocks.snow_layer) {
                return;
            }
            int layers = (world.getBlockMetadata(x, above, z) & 7) + 1;
            int space = Config.snowMaxLayers - cover.getLayers();
            int taken = Math.min(layers, space);
            cover.setLayers(cover.getLayers() + taken);
            if (taken >= layers) {
                world.setBlockToAir(x, above, z);
            } else {
                world.setBlockMetadataWithNotify(x, above, z, layers - taken - 1, 2);
                return;
            }
        }
    }

    /**
     * Removes all snow and drops it as snowballs when a player breaks the block. Called before the block is removed.
     */
    public static void dropSnowOnBreak(World world, int x, int y, int z, Block block) {
        if (world.isRemote) {
            return;
        }
        dropSnowAt(world, x, y, z);
        if (block instanceof BlockDoor || block instanceof BlockDoublePlant) {
            int otherY = (world.getBlockMetadata(x, y, z) & 8) != 0 ? y - 1 : y + 1;
            if (world.getBlock(x, otherY, z) == block) {
                dropSnowAt(world, x, otherY, z);
            }
        }
    }

    private static void dropSnowAt(World world, int x, int y, int z) {
        TileEntitySnowCover cover = snowAt(world, x, y, z);
        if (cover == null || cover.getLayers() <= 0) {
            return;
        }
        int layers = cover.getLayers();
        cover.setLayers(0);
        EntityItem item = new EntityItem(world, x + 0.5D, y + 0.5D, z + 0.5D, new ItemStack(Items.snowball, layers));
        item.delayBeforeCanPickup = 10;
        world.spawnEntityInWorld(item);
    }

    /** Removes up to {@code count} layers and returns how many were actually removed. */
    public static int removeLayers(World world, int x, int y, int z, int count) {
        if (world.isRemote) {
            return 0;
        }
        TileEntitySnowCover cover = snowAt(world, x, y, z);
        if (cover == null) {
            return 0;
        }
        int removed = cover.removeLayers(count);
        if (removed > 0) {
            sync(world, x, y, z);
        }
        return removed;
    }

    public static int getLayers(IBlockAccess access, int x, int y, int z) {
        TileEntitySnowCover cover = snowAt(access, x, y, z);
        return cover == null ? 0 : cover.getLayers();
    }

    /** Reads the snow tile entity without creating one. Safe on both sides. */
    public static TileEntitySnowCover snowAt(IBlockAccess access, int x, int y, int z) {
        if (!(access instanceof World)) {
            return null;
        }
        World world = (World) access;
        if (y < 0 || y > 255 || !world.blockExists(x, y, z)) {
            return null;
        }
        Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        if (chunk == null) {
            return null;
        }
        TileEntity tile = chunk.getTileEntityUnsafe(x & 15, y, z & 15);
        return tile instanceof TileEntitySnowCover ? (TileEntitySnowCover) tile : null;
    }

    public static boolean isSnowlogged(World world, int x, int y, int z) {
        return getLayers(world, x, y, z) > 0;
    }

    private static TileEntitySnowCover getOrCreate(World world, int x, int y, int z) {
        TileEntitySnowCover cover = snowAt(world, x, y, z);
        if (cover != null) {
            return cover;
        }
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile instanceof TileEntitySnowCover) {
            return (TileEntitySnowCover) tile;
        }
        if (tile != null) {
            return null;
        }
        TileEntitySnowCover created = new TileEntitySnowCover();
        world.setTileEntity(x, y, z, created);
        return snowAt(world, x, y, z);
    }

    private static void sync(World world, int x, int y, int z) {
        world.markBlockForUpdate(x, y, z);
    }
}
