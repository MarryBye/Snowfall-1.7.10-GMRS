package com.marrybye.snowfall.common.handler;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoublePlant;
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

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Server-side snowlogging interactions. The original block is never replaced: snow depths live in
 * {@link com.marrybye.snowfall.common.world.SnowLoggingData}. Right-clicking with a snow layer adds a visual layer,
 * sneak-right-clicking with a shovel removes one and drops a snowball. Breaking the block drops its snowballs.
 */
public class SnowInteractionHandler {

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

    /** Breaking a snowcovered block drops the snowballs that were stored for it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !Config.enabled || !Config.snowLogging) {
            return;
        }
        EntityPlayer player = event.getPlayer();
        if (player != null && player.capabilities.isCreativeMode) {
            SnowLogging.clear(event.world, event.x, event.y, event.z);
            if (SnowLogging.getLayers(event.world, event.x, event.y + 1, event.z) > 0) {
                SnowLogging.clear(event.world, event.x, event.y + 1, event.z);
            }
            return;
        }
        SnowLogging.dropSnowOnBreak(event.world, event.x, event.y, event.z);
        // The removed block may have been the support of a snowlogged block above it. The fake layer must not stay
        // floating when its support is gone, and the chunk section above has to be rebuilt.
        if (SnowLogging.getLayers(event.world, event.x, event.y + 1, event.z) > 0) {
            SnowLogging.dropSnowOnBreak(event.world, event.x, event.y + 1, event.z);
        }
        event.world.markBlockForUpdate(event.x, event.y + 1, event.z);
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
