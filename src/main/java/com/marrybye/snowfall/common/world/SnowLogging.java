package com.marrybye.snowfall.common.world;

import java.util.Iterator;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockNetherWart;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockStem;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.network.SnowLayerMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.network.NetworkRegistry;

/**
 * Visual snowlogging with persistent state. 1.7.10 has exactly one block per position, so a real extra snow block
 * cannot coexist with the plant, fence, door, anvil or chest. Instead the original block stays untouched and the snow
 * depth is stored in a per-world map ({@link SnowLoggingData}). The client receives the map over the network and draws
 * a
 * snow layer over the block. This keeps fence connections, door logic, chest inventories, anvils and redstone intact.
 */
public final class SnowLogging {

    public static final int MAX_LAYERS = 8;

    private SnowLogging() {}

    /**
     * Blocks that may carry the visual snow layer. Tile entities are allowed here: the block itself is not replaced.
     */
    public static boolean canHoldSnow(Block block, int metadata) {
        if (block == null || block == Blocks.air) {
            return false;
        }
        if (block instanceof BlockBush) {
            return !(block instanceof BlockCrops || block instanceof BlockStem || block instanceof BlockNetherWart);
        }
        return block instanceof BlockFence || block instanceof BlockFenceGate
            || block instanceof BlockWall
            || block instanceof BlockPane
            || block instanceof BlockDoor
            || block instanceof BlockAnvil
            || block instanceof BlockChest
            || block instanceof BlockEnderChest;
    }

    public static boolean isSnowloggable(Block block) {
        return canHoldSnow(block, 0);
    }

    public static boolean isSnowloggable(Block block, int metadata) {
        return canHoldSnow(block, metadata);
    }

    /** Adds one visual snow layer to the block without a sound. Used by weather and world generation. */
    public static boolean snowlog(World world, int x, int y, int z) {
        return snowlog(world, x, y, z, false);
    }

    /** Adds one visual snow layer to the block. The block itself is never modified. */
    public static boolean snowlog(World world, int x, int y, int z, boolean playSound) {
        if (world.isRemote || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return false;
        }
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (metadata & 8) != 0) {
            return snowlog(world, x, y - 1, z, playSound);
        }
        if (!canHoldSnow(block, metadata)) {
            return false;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        int layers = data.get(x, y, z);
        if (layers >= Math.min(MAX_LAYERS, Config.snowMaxLayers)) {
            return false;
        }
        data.set(x, y, z, layers + 1);
        sync(world, x, y, z);
        if (playSound) {
            Block.SoundType sound = Blocks.snow_layer.stepSound;
            world.playSoundEffect(
                x + 0.5D,
                y + 0.5D,
                z + 0.5D,
                sound.func_150496_b(),
                (sound.getVolume() + 1.0F) / 2.0F,
                sound.getPitch() * 0.8F);
        }
        return true;
    }

    /** Number of visual snow layers at the position; safe on both sides. */
    public static int getLayers(IBlockAccess access, int x, int y, int z) {
        if (access instanceof World) {
            World world = (World) access;
            if (world.isRemote) {
                return SnowClientData.get(x, y, z);
            }
            return SnowLoggingData.get(world)
                .get(x, y, z);
        }
        // Chunk rendering hands RenderBlocks a ChunkCache rather than the World. The client snow map is global, so it
        // can still answer correctly for these read-only lookups.
        if (FMLCommonHandler.instance()
            .getSide()
            .isClient()) {
            return SnowClientData.get(x, y, z);
        }
        return 0;
    }

    /** Removes one layer silently. Used by automatic melting. */
    public static boolean removeLayer(World world, int x, int y, int z) {
        return removeLayer(world, x, y, z, false);
    }

    /** Removes one layer and returns true when a layer was removed. */
    public static boolean removeLayer(World world, int x, int y, int z, boolean playSound) {
        if (world.isRemote) {
            return false;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        int layers = data.get(x, y, z);
        if (layers <= 0) {
            return false;
        }
        if (layers <= 1) {
            data.remove(x, y, z);
        } else {
            data.set(x, y, z, layers - 1);
        }
        sync(world, x, y, z);
        if (playSound) {
            world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.snow", 1.0F, 1.0F);
        }
        return true;
    }

    /** Removes the visual snow entry without dropping snowballs. */
    public static void clear(World world, int x, int y, int z) {
        if (world.isRemote) {
            return;
        }
        SnowLoggingData.get(world)
            .remove(x, y, z);
        sync(world, x, y, z);
    }

    /** Drops snowballs as item entities so they can be picked up. */
    public static void dropSnowball(World world, int x, int y, int z, int count) {
        if (world.isRemote || count <= 0) {
            return;
        }
        EntityItem item = new EntityItem(world, x + 0.5D, y + 0.5D, z + 0.5D, new ItemStack(Items.snowball, count));
        item.delayBeforeCanPickup = 10;
        world.spawnEntityInWorld(item);
    }

    /** Removes all visual snow from a broken block and drops the snowballs it was carrying. */
    public static void dropSnowOnBreak(World world, int x, int y, int z) {
        if (world.isRemote) {
            return;
        }
        int layers = getLayers(world, x, y, z);
        if (layers <= 0) {
            return;
        }
        SnowLoggingData.get(world)
            .remove(x, y, z);
        sync(world, x, y, z);
        dropSnowball(world, x, y, z, layers);
    }

    /** Removes map entries whose block is gone or no longer supported. */
    public static void cleanup(World world) {
        if (world.isRemote) {
            return;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        Iterator<Map.Entry<Long, Integer>> iterator = data.entries()
            .entrySet()
            .iterator();
        while (iterator.hasNext()) {
            long key = iterator.next()
                .getKey();
            int x = xFromKey(key);
            int y = yFromKey(key);
            int z = zFromKey(key);
            if (!world.blockExists(x, y, z)) {
                continue;
            }
            if (!canHoldSnow(world.getBlock(x, y, z), world.getBlockMetadata(x, y, z)) || world.getBlock(x, y - 1, z)
                .getMaterial() == Material.air) {
                iterator.remove();
                data.markDirty();
                sync(world, x, y, z);
            }
        }
    }

    /** Sends the current layer count to nearby clients; chunk watch sends the full chunk state. */
    public static void sync(World world, int x, int y, int z) {
        if (world.isRemote) {
            return;
        }
        SnowfallNetwork.INSTANCE.sendToAllAround(
            new SnowLayerMessage(x, y, z, getLayers(world, x, y, z)),
            new NetworkRegistry.TargetPoint(world.provider.dimensionId, x + 0.5D, y + 0.5D, z + 0.5D, 160.0D));
    }

    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    public static int xFromKey(long key) {
        int x = (int) (key >> 38);
        return x >= 0x2000000 ? x - 0x4000000 : x;
    }

    public static int zFromKey(long key) {
        int z = (int) ((key >> 12) & 0x3FFFFFF);
        return z >= 0x2000000 ? z - 0x4000000 : z;
    }

    public static int yFromKey(long key) {
        return (int) (key & 0xFFF);
    }
}
