package com.marrybye.snowfall.common.world;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
import net.minecraftforge.common.IPlantable;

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
    private static final int CLEANUP_CHUNKS_PER_PASS = 16;
    private static int cleanupCursor;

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
        if (block instanceof IPlantable && block.getMaterial() == Material.plants && !block.isOpaqueCube()) {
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
        return snowlog(world, x, y, z, false, true);
    }

    /** Adds one visual snow layer to the block. The block itself is never modified. */
    public static boolean snowlog(World world, int x, int y, int z, boolean playSound) {
        return snowlog(world, x, y, z, playSound, true);
    }

    /** Adds one visual snow layer to the block, optionally suppressing immediate network sync (for worldgen). */
    public static boolean snowlog(World world, int x, int y, int z, boolean playSound, boolean sendSync) {
        if (world.isRemote || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return false;
        }
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (metadata & 8) != 0) {
            return snowlog(world, x, y - 1, z, playSound, sendSync);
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
        if (sendSync) {
            sync(world, x, y, z);
        }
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

    /** Sets the visual snow layer count without a sound. */
    public static void setLayers(World world, int x, int y, int z, int layers) {
        if (world.isRemote) {
            return;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        int clamped = Math.max(0, Math.min(Math.min(MAX_LAYERS, Config.snowMaxLayers), layers));
        if (clamped <= 0) {
            data.remove(x, y, z);
        } else {
            data.set(x, y, z, clamped);
        }
        sync(world, x, y, z);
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

    /** Drops snowballs as item entities so they can be picked up. */
    public static void dropSnowball(World world, int x, int y, int z, int count) {
        if (world.isRemote || count <= 0) {
            return;
        }
        EntityItem item = new EntityItem(world, x + 0.5D, y + 0.5D, z + 0.5D, new ItemStack(Items.snowball, count));
        item.delayBeforeCanPickup = 10;
        world.spawnEntityInWorld(item);
    }

    /** Converts a map entry into a real snow layer when its block is gone. Returns true when it was converted. */
    public static boolean placeRealSnow(World world, int x, int y, int z, int layers) {
        if (world.isRemote || layers <= 0) {
            return false;
        }
        if (!SnowSupport.canPlaceSnowAt(world, x, y, z)) {
            dropSnowball(world, x, y, z, layers);
            return false;
        }
        int meta = Math.max(0, Math.min(7, layers - 1));
        world.setBlock(x, y, z, Blocks.snow_layer, meta, 3);
        return true;
    }

    /**
     * Removes a broken block's visual snow. The caller can turn the returned layer count into a real snow layer after
     * the broken block has actually left the world.
     */
    public static int takeLayers(World world, int x, int y, int z) {
        if (world.isRemote) {
            return 0;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        int layers = data.get(x, y, z);
        if (layers > 0) {
            data.remove(x, y, z);
            sync(world, x, y, z);
        }
        return layers;
    }

    /**
     * Removes a broken block's visual snow without immediately syncing 0 to clients, allowing the caller to place a
     * real snow layer in the same tick without a 1-tick empty flash.
     */
    public static int takeLayersSilent(World world, int x, int y, int z) {
        if (world.isRemote) {
            return 0;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        int layers = data.get(x, y, z);
        if (layers > 0) {
            data.remove(x, y, z);
        }
        return layers;
    }

    /** Removes map entries whose block is gone, converting the snow into a real layer where possible. */
    public static void cleanup(World world) {
        if (world.isRemote) {
            return;
        }
        SnowLoggingData data = SnowLoggingData.get(world);
        if (data.chunkKeys()
            .isEmpty()) {
            return;
        }
        List<Long> keys = new ArrayList<Long>(data.chunkKeys());
        int total = keys.size();
        int checked = 0;
        if (cleanupCursor >= total) {
            cleanupCursor = 0;
        }
        int limit = Math.min(total, CLEANUP_CHUNKS_PER_PASS);
        for (int scanned = 0; scanned < total && checked < limit; scanned++) {
            int idx = (cleanupCursor + scanned) % total;
            long cKey = keys.get(idx);
            int chunkX = chunkXFromKey(cKey);
            int chunkZ = chunkZFromKey(cKey);
            if (!world.getChunkProvider()
                .chunkExists(chunkX, chunkZ)) {
                continue;
            }
            checked++;
            Map<Long, Integer> chunk = data.getChunkEntriesByKey(cKey);
            if (chunk == null || chunk.isEmpty()) {
                data.removeEmptyChunk(cKey);
                continue;
            }
            Iterator<Map.Entry<Long, Integer>> iterator = chunk.entrySet()
                .iterator();
            while (iterator.hasNext()) {
                Map.Entry<Long, Integer> entry = iterator.next();
                long key = entry.getKey();
                int x = xFromKey(key);
                int y = yFromKey(key);
                int z = zFromKey(key);
                Block block = world.getBlock(x, y, z);
                int meta = world.getBlockMetadata(x, y, z);
                if (canHoldSnow(block, meta)) {
                    continue;
                }
                int layers = entry.getValue();
                iterator.remove();
                data.markDirty();
                sync(world, x, y, z);
                if (block.getMaterial() == Material.air) {
                    placeRealSnow(world, x, y, z, layers);
                } else if (SnowSupport.canSupportSnow(world, x, y, z)) {
                    placeRealSnow(world, x, y + 1, z, layers);
                } else if (layers > 0) {
                    dropSnowball(world, x, y, z, layers);
                }
            }
            if (chunk.isEmpty()) {
                data.removeEmptyChunk(cKey);
            }
        }
        cleanupCursor = (cleanupCursor + limit) % Math.max(1, total);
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

    public static long chunkKey(int chunkX, int chunkZ) {
        return (((long) chunkX) << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public static int chunkXFromKey(long chunkKey) {
        return (int) (chunkKey >> 32);
    }

    public static int chunkZFromKey(long chunkKey) {
        return (int) chunkKey;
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
