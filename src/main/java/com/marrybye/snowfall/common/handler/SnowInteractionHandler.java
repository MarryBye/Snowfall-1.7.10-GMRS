package com.marrybye.snowfall.common.handler;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Server-side snowlogging interactions. The original block is never replaced: snow depths live in
 * {@link com.marrybye.snowfall.common.world.SnowLoggingData}. Right-clicking with a snow layer adds a visual layer,
 * sneak-right-clicking with a shovel removes one and drops a snowball. Breaking a snowcovered block leaves its snow in
 * the world as a real layer.
 */
public class SnowInteractionHandler {

    private static final List<PendingSnow> PENDING = new ArrayList<PendingSnow>();

    private static final class PendingSnow {

        private final World world;
        private final int x;
        private final int y;
        private final int z;
        private final int layers;

        private PendingSnow(World world, int x, int y, int z, int layers) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.layers = layers;
        }
    }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent event) {
        if (event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.world.isRemote || !Config.enabled || !Config.snowLogging) {
            return;
        }
        EntityPlayer player = event.entityPlayer;
        if (player == null) {
            return;
        }
        ItemStack held = player.getCurrentEquippedItem();
        if (held == null) {
            return;
        }
        World world = event.world;
        if (held.getItem() == Item.getItemFromBlock(Blocks.snow_layer)) {
            if (!Config.realSnowLogging) {
                return;
            }
            if (trySnowlog(world, event.x, event.y, event.z, event.face)) {
                consumeHeldItem(player, held);
                event.setCanceled(true);
            }
        } else if (player.isSneaking() && isShovel(held)) {
            // Only sneak-right-click with a shovel clears fake snow. A normal right-click keeps the block usable.
            if (tryScrape(world, event.x, event.y, event.z)) {
                SnowLogging.dropSnowball(world, event.x, event.y, event.z, 1);
                event.setCanceled(true);
            }
        }
    }

    /** Accepts vanilla shovels and modded tools that expose the Forge shovel tool class. */
    private static boolean isShovel(ItemStack stack) {
        if (stack == null) {
            return false;
        }
        if (stack.getItem() instanceof ItemSpade) {
            return true;
        }
        return stack.getItem()
            .getToolClasses(stack)
            .contains("shovel");
    }

    private boolean trySnowlog(World world, int x, int y, int z, int face) {
        Block clicked = world.getBlock(x, y, z);
        int clickedMeta = world.getBlockMetadata(x, y, z);

        // The upper half of a door or double plant is not a separate snowlogging target.
        if ((clicked instanceof BlockDoor || clicked instanceof BlockDoublePlant) && (clickedMeta & 8) != 0) {
            return SnowLogging.snowlog(world, x, y - 1, z, true);
        }
        if (SnowLogging.canHoldSnow(clicked, clickedMeta)) {
            return SnowLogging.snowlog(world, x, y, z, true);
        }

        // Clicking the ground directly below a plant is the common way to snowlog it.
        if (face == 1) {
            Block above = world.getBlock(x, y + 1, z);
            int aboveMeta = world.getBlockMetadata(x, y + 1, z);
            if (SnowLogging.canHoldSnow(above, aboveMeta)) {
                return SnowLogging.snowlog(world, x, y + 1, z, true);
            }
        }
        return false;
    }

    private static boolean tryScrape(World world, int x, int y, int z) {
        if (SnowLogging.getLayers(world, x, y, z) > 0) {
            return SnowLogging.removeLayer(world, x, y, z, true);
        }
        if (SnowLogging.getLayers(world, x, y + 1, z) > 0) {
            return SnowLogging.removeLayer(world, x, y + 1, z, true);
        }
        // Aiming at the upper half of a door or double plant should clear the snow on the lower half.
        Block block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (meta & 8) != 0
            && SnowLogging.getLayers(world, x, y - 1, z) > 0) {
            return SnowLogging.removeLayer(world, x, y - 1, z, true);
        }
        return false;
    }

    /**
     * Player breaks convert snowlogged layers synchronously in {@code MixinItemInWorldManager} to avoid a 1-tick air
     * gap; this listener only triggers a render refresh for the block above.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        // The block above may have been supported by the broken block. Its snow is kept if the block itself stays.
        event.world.markBlockForUpdate(event.x, event.y + 1, event.z);
    }

    /** A block placed in the same position as a real snow layer keeps that snow instead of deleting it. */
    @SubscribeEvent
    public void onPlace(BlockEvent.PlaceEvent event) {
        if (event.world.isRemote || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        Block replaced = event.blockSnapshot.replacedBlock;
        if (replaced != Blocks.snow_layer && replaced != Blocks.snow) {
            return;
        }
        int layers = replaced == Blocks.snow_layer ? (event.blockSnapshot.meta & 7) + 1 : 8;
        int x = event.x;
        int y = event.y;
        int z = event.z;
        Block placed = event.world.getBlock(x, y, z);
        int placedMeta = event.world.getBlockMetadata(x, y, z);
        if (SnowLogging.canHoldSnow(placed, placedMeta)) {
            SnowLogging.setLayers(event.world, x, y, z, layers);
        } else if (SnowSupport.canSupportSnow(event.world, x, y, z)) {
            int meta = Math.max(0, Math.min(7, layers - 1));
            event.world.setBlock(x, y + 1, z, Blocks.snow_layer, meta, 3);
        }
    }

    private static void preserveOnBreak(World world, int x, int y, int z) {
        int layers = SnowLogging.takeLayers(world, x, y, z);
        if (layers > 0) {
            PENDING.add(new PendingSnow(world, x, y, z, layers));
        }
    }

    /** Called by the world tick after the broken block has actually left the world. */
    public static void processPending(World world) {
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<PendingSnow> iterator = PENDING.iterator();
        while (iterator.hasNext()) {
            PendingSnow pending = iterator.next();
            if (pending.world != world) {
                continue;
            }
            iterator.remove();
            Block block = world.getBlock(pending.x, pending.y, pending.z);
            int meta = world.getBlockMetadata(pending.x, pending.y, pending.z);
            if (block.getMaterial() == Material.air) {
                if (!SnowLogging.placeRealSnow(world, pending.x, pending.y, pending.z, pending.layers)) {
                    continue;
                }
            } else if (SnowLogging.canHoldSnow(block, meta)) {
                SnowLogging.setLayers(world, pending.x, pending.y, pending.z, pending.layers);
            } else if (SnowSupport.canSupportSnow(world, pending.x, pending.y, pending.z)) {
                int snowMeta = Math.max(0, Math.min(7, pending.layers - 1));
                world.setBlock(pending.x, pending.y + 1, pending.z, Blocks.snow_layer, snowMeta, 3);
            } else {
                SnowLogging.dropSnowball(world, pending.x, pending.y, pending.z, pending.layers);
            }
        }
    }

    private void consumeHeldItem(EntityPlayer player, ItemStack held) {
        if (player.capabilities.isCreativeMode) {
            return;
        }
        held.stackSize--;
        if (held.stackSize <= 0) {
            player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        }
        player.inventory.markDirty();
        player.openContainer.detectAndSendChanges();
    }
}
