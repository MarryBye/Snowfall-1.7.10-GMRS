package com.marrybye.snowfall.common.world;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.handler.SnowSyncHandler;
import com.marrybye.snowfall.common.network.SnowLayerMessage;
import com.marrybye.snowfall.common.network.SnowfallNetwork;
import com.marrybye.snowfall.compat.oceansandcaves.OceansSnowBridge;

/**
 * Visual snowlogging with persistent state. 1.7.10 has exactly one block per position, so a real extra snow block
 * cannot coexist with the plant, fence, slab, stair, door, anvil or chest. Instead the original block stays untouched
 * and the snow depth is stored in the loaded chunk's compact {@link SnowChunkStorage} entry, serialized to the chunk's
 * own NBT tag. The client receives the map over the network and draws a snow layer over the block. This keeps fence
 * connections, door logic, chest inventories, anvils and redstone intact.
 */
public final class SnowLogging {

    public static final int MAX_LAYERS = 8;
    private static final int CLEANUP_CHUNKS_PER_PASS = 16;
    private static final Map<Integer, Integer> CLEANUP_CURSORS = new HashMap<Integer, Integer>();

    private SnowLogging() {}

    /**
     * Blocks that may carry the visual snow layer. Tile entities are allowed here: the block itself is not replaced.
     */
    public static boolean canHoldSnow(Block block, int metadata) {
        return SnowBlockRegistry.canHoldSnow(block, metadata);
    }

    public static int maxLayersForBlock(Block block, int metadata) {
        return SnowBlockRegistry.maxLayersForBlock(block, metadata);
    }

    /** Adds one visual snow layer to the block. The block itself is never modified. */
    public static boolean snowlog(World world, int x, int y, int z, boolean playSound) {
        return snowlog(world, x, y, z, playSound, true);
    }

    /**
     * Adds one visual snow layer to the block. Without the immediate sync (for worldgen) the whole chunk is queued
     * instead, for the players that already hold it.
     */
    public static boolean snowlog(World world, int x, int y, int z, boolean playSound, boolean sendSync) {
        if (world.isRemote || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return false;
        }
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (metadata & 8) != 0) {
            return snowlog(world, x, y - 1, z, playSound, sendSync);
        }
        if (!canHoldSnow(block, metadata) || OceansSnowBridge.isWaterlogged(world, x, y, z)) {
            return false;
        }
        int layers = SnowChunkStorage.getLayers(world.provider.dimensionId, x, y, z);
        if (layers >= maxLayersForBlock(block, metadata)) {
            return false;
        }
        if (!SnowChunkStorage.setLayers(world, x, y, z, layers + 1)) {
            return false;
        }
        if (sendSync) {
            sync(world, x, y, z);
        } else {
            SnowSyncHandler.queueResend(world, x >> 4, z >> 4);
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
        Block block = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        int max = maxLayersForBlock(block, metadata);
        int clamped = Math.max(0, Math.min(max, layers));
        SnowChunkStorage.setLayers(world, x, y, z, clamped);
        sync(world, x, y, z);
    }

    /** Number of visual snow layers at the position; safe on both sides. */
    public static int getLayers(IBlockAccess access, int x, int y, int z) {
        if (access instanceof World) {
            World world = (World) access;
            if (world.isRemote) {
                return Snowfall.proxy.getClientSnowLayers(x, y, z);
            }
            return SnowChunkStorage.getLayers(world.provider.dimensionId, x, y, z);
        }
        // Chunk rendering hands RenderBlocks a ChunkCache rather than the World. The client snow map is global, so it
        // can still answer correctly for these read-only lookups; the server proxy returns zero.
        return Snowfall.proxy.getClientSnowLayers(x, y, z);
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
        int layers = SnowChunkStorage.getLayers(world.provider.dimensionId, x, y, z);
        if (layers <= 0) {
            return false;
        }
        SnowChunkStorage.setLayers(world, x, y, z, layers - 1);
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
     * Removes a broken block's visual snow without immediately syncing 0 to clients, allowing the caller to place a
     * real snow layer in the same tick without a 1-tick empty flash.
     */
    public static int takeLayersSilent(World world, int x, int y, int z) {
        if (world.isRemote) {
            return 0;
        }
        int layers = SnowChunkStorage.getLayers(world.provider.dimensionId, x, y, z);
        if (layers > 0) {
            SnowChunkStorage.setLayers(world, x, y, z, 0);
        }
        return layers;
    }

    /**
     * Clears the snow around a sapling or mushroom that is about to grow. A snow layer left behind by the removed
     * plant would occupy the trunk position and make every growth attempt fail.
     */
    public static void clearForGrowth(World world, int x, int y, int z) {
        if (world.isRemote) {
            return;
        }
        Block plant = world.getBlock(x, y, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (world.getBlock(x + dx, y, z + dz) == plant && takeLayersSilent(world, x + dx, y, z + dz) > 0) {
                    sync(world, x + dx, y, z + dz);
                }
            }
        }
    }

    /**
     * Collision box of the visual snow layer at a snowlogged position, or null when the position adds no collision.
     * Open doors, open fence gates and rails never block passage, and one snow layer has no collision (matching
     * vanilla).
     */
    public static AxisAlignedBB getCollisionBox(World world, int x, int y, int z, int layers) {
        if (layers <= 1) {
            return null;
        }
        Block block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        if (!canHoldSnow(block, meta)) {
            return null;
        }
        if (block instanceof BlockDoor && ((BlockDoor) block).func_150015_f(world, x, y, z)) {
            return null;
        }
        if (block instanceof BlockFenceGate && BlockFenceGate.isFenceGateOpen(meta)) {
            return null;
        }
        // Minecarts move through the collision boxes ahead of them, so snow on a track must never be solid.
        if (block instanceof BlockRailBase) {
            return null;
        }
        double base = SnowBlockRegistry.hasHalfBase(block, meta) ? 0.5D : 0.0D;
        double top = Math.min(base > 0.0D ? 1.0D : 0.875D, base + Math.max(0, layers - 1) * 0.125D);
        if (top <= base + 0.0001D) {
            return null;
        }
        return AxisAlignedBB.getBoundingBox(x, y + base, z, x + 1.0D, y + top, z + 1.0D);
    }

    /** Removes map entries whose block is gone, converting the snow into a real layer where possible. */
    public static void cleanup(World world) {
        if (world.isRemote || !Config.enabled || !Config.snowLogging) {
            return;
        }
        int dimensionId = world.provider.dimensionId;
        List<Long> keys = SnowChunkStorage.snowyChunkKeys(dimensionId);
        int total = keys.size();
        if (total == 0) {
            CLEANUP_CURSORS.put(Integer.valueOf(dimensionId), Integer.valueOf(0));
            return;
        }
        Integer cursorObj = CLEANUP_CURSORS.get(Integer.valueOf(dimensionId));
        int cursor = cursorObj == null ? 0 : cursorObj.intValue();
        if (cursor < 0 || cursor >= total) {
            cursor = 0;
        }
        int scanned = 0;
        int checked = 0;
        while (scanned < total && checked < CLEANUP_CHUNKS_PER_PASS) {
            int index = (cursor + scanned) % total;
            scanned++;
            long chunkKey = keys.get(index)
                .longValue();
            int chunkX = chunkXFromKey(chunkKey);
            int chunkZ = chunkZFromKey(chunkKey);
            if (!world.getChunkProvider()
                .chunkExists(chunkX, chunkZ)) {
                continue;
            }
            checked++;
            SnowChunkStorage.ChunkSnow chunk = SnowChunkStorage.getChunk(dimensionId, chunkX, chunkZ);
            if (chunk == null || chunk.isEmpty()) {
                continue;
            }
            int[] packed = chunk.toPackedArray();
            for (int value : packed) {
                int layers = value & 15;
                if (layers <= 0) {
                    continue;
                }
                int localPos = value >>> 4;
                int localX = localPos >>> 12 & 15;
                int localZ = localPos >>> 8 & 15;
                int y = localPos & 255;
                int x = chunkX << 4 | localX;
                int z = chunkZ << 4 | localZ;
                Block block = world.getBlock(x, y, z);
                int meta = world.getBlockMetadata(x, y, z);
                boolean flooded = OceansSnowBridge.isWaterlogged(world, x, y, z);
                if (canHoldSnow(block, meta) && !flooded) {
                    continue;
                }
                SnowChunkStorage.setLayers(world, x, y, z, 0);
                sync(world, x, y, z);
                if (flooded) {
                    dropSnowball(world, x, y, z, layers);
                } else if (block.getMaterial() == Material.air) {
                    placeRealSnow(world, x, y, z, layers);
                } else if (SnowSupport.canSupportSnow(world, x, y, z)) {
                    placeRealSnow(world, x, y + 1, z, layers);
                } else {
                    dropSnowball(world, x, y, z, layers);
                }
            }
        }
        CLEANUP_CURSORS.put(Integer.valueOf(dimensionId), Integer.valueOf((cursor + scanned) % total));
    }

    /** Sends the current layer count to nearby clients; chunk watch sends the full chunk state. */
    public static void sync(World world, int x, int y, int z) {
        if (world.isRemote) {
            return;
        }
        if (!(world instanceof WorldServer)) {
            return;
        }
        // Only players that already hold the chunk: anyone else gets the full state when the chunk is sent, and an
        // update for an unknown chunk would stay on that client as ghost snow.
        PlayerManager manager = ((WorldServer) world).getPlayerManager();
        SnowLayerMessage message = null;
        for (EntityPlayer player : world.playerEntities) {
            if (!(player instanceof EntityPlayerMP)
                || !manager.isPlayerWatchingChunk((EntityPlayerMP) player, x >> 4, z >> 4)) {
                continue;
            }
            if (message == null) {
                message = new SnowLayerMessage(x, y, z, getLayers(world, x, y, z));
            }
            SnowfallNetwork.INSTANCE.sendTo(message, (EntityPlayerMP) player);
        }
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
