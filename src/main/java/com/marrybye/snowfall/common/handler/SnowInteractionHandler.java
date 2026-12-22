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
import net.minecraftforge.event.terraingen.SaplingGrowTreeEvent;
import net.minecraftforge.event.world.BlockEvent;

import com.marrybye.snowfall.Config;
import com.marrybye.snowfall.Snowfall;
import com.marrybye.snowfall.common.world.SnowLogging;
import com.marrybye.snowfall.common.world.SnowSupport;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Server-side snowlogging interactions. The original block is never replaced: snow depths live in the chunk storage.
 * Right-clicking with a snow layer adds a visual layer, sneak-right-clicking with a shovel removes one and drops a
 * snowball. Breaking a snowcovered block leaves its snow in the world as a real layer.
 */
public class SnowInteractionHandler {

    /** Runs last, so protection mods can cancel the interaction first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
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
        if (held == null || !player.canPlayerEdit(event.x, event.y, event.z, event.face, held)) {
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
                Snowfall.debug(
                    "Player " + player.getCommandSenderName()
                        + " snowlogged a block at "
                        + event.x
                        + ", "
                        + event.y
                        + ", "
                        + event.z
                        + ".");
            }
        } else if (player.isSneaking() && isShovel(held)) {
            // Only sneak-right-click with a shovel clears fake snow. A normal right-click keeps the block usable.
            ScrapeResult scraped = tryScrape(world, event.x, event.y, event.z);
            if (scraped != null) {
                if (!player.capabilities.isCreativeMode) {
                    SnowLogging.dropSnowball(world, scraped.x, scraped.y, scraped.z, 1);
                    if (held.getItem()
                        .isDamageable()) {
                        held.damageItem(1, player);
                    }
                }
                event.setCanceled(true);
                Snowfall.debug(
                    "Player " + player.getCommandSenderName()
                        + " scraped snow at "
                        + scraped.x
                        + ", "
                        + scraped.y
                        + ", "
                        + scraped.z
                        + ".");
            }
        }
    }

    /** A sapling shakes off its snow before it grows; see {@link SnowLogging#clearForGrowth}. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSaplingGrow(SaplingGrowTreeEvent event) {
        if (event.getResult() != Event.Result.DENY) {
            SnowLogging.clearForGrowth(event.world, event.x, event.y, event.z);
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

    private static ScrapeResult tryScrape(World world, int x, int y, int z) {
        if (SnowLogging.getLayers(world, x, y, z) > 0) {
            if (SnowLogging.removeLayer(world, x, y, z, true)) {
                return new ScrapeResult(x, y, z);
            }
            return null;
        }
        if (SnowLogging.getLayers(world, x, y + 1, z) > 0) {
            if (SnowLogging.removeLayer(world, x, y + 1, z, true)) {
                return new ScrapeResult(x, y + 1, z);
            }
            return null;
        }
        // Aiming at the upper half of a door or double plant should clear the snow on the lower half.
        Block block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        if ((block instanceof BlockDoor || block instanceof BlockDoublePlant) && (meta & 8) != 0
            && SnowLogging.getLayers(world, x, y - 1, z) > 0) {
            if (SnowLogging.removeLayer(world, x, y - 1, z, true)) {
                return new ScrapeResult(x, y - 1, z);
            }
        }
        return null;
    }

    /**
     * Player breaks convert snowlogged layers synchronously in {@code MixinItemInWorldManager} to avoid a 1-tick air
     * gap; this listener only triggers a render refresh for the block above when it actually depends on the broken
     * block.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !Config.enabled || !Config.snowLogging || !Config.realSnowLogging) {
            return;
        }
        World world = event.world;
        int aboveY = event.y + 1;
        int aboveLayers = SnowLogging.getLayers(world, event.x, aboveY, event.z);
        Block above = world.getBlock(event.x, aboveY, event.z);
        int aboveMeta = world.getBlockMetadata(event.x, aboveY, event.z);
        if (aboveLayers > 0 || SnowLogging.canHoldSnow(above, aboveMeta)) {
            world.markBlockForUpdate(event.x, aboveY, event.z);
        }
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
            int max = SnowLogging.maxLayersForBlock(placed, placedMeta);
            SnowLogging.setLayers(event.world, x, y, z, Math.min(layers, max));
        } else if (SnowSupport.canPlaceSnowAt(event.world, x, y + 1, z)) {
            int meta = Math.max(0, Math.min(7, layers - 1));
            event.world.setBlock(x, y + 1, z, Blocks.snow_layer, meta, 3);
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

    private static final class ScrapeResult {

        private final int x;
        private final int y;
        private final int z;

        private ScrapeResult(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }
}
